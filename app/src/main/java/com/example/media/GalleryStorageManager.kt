package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Properties

data class SavedGalleryResult(
    val mediaUri: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val thumbnailPath: String
)

data class RecoverableDraftInfo(
    val filePath: String,
    val resolutionLabel: String,
    val isLandscape: Boolean,
    val durationMs: Long,
    val micUsed: String,
    val scriptTitle: String,
    val defaultTitle: String,
    val createdAt: Long
)

class GalleryStorageManager(private val context: Context) {

    /**
     * Durable internal storage directory (never wiped by Android cache cleaner!).
     * Holds unreviewed recordings and raw recovery files until the user explicitly
     * saves to the public Gallery or discards them.
     */
    private val recoveryDir: File
        get() = File(context.filesDir, "recordings_recovery").apply { mkdirs() }

    private val legacyCacheDraftsDir: File
        get() = File(context.cacheDir, "drafts")

    private val thumbsDir: File
        get() = File(context.filesDir, "thumbs").apply { mkdirs() }

    fun createRawVideoFile(timestamp: Long = System.currentTimeMillis()): File {
        return File(recoveryDir, "raw_video_$timestamp.mp4")
    }

    fun createRawAudioFile(timestamp: Long = System.currentTimeMillis()): File {
        return File(recoveryDir, "raw_audio_$timestamp.m4a")
    }

    fun createDraftVideoFile(timestamp: Long = System.currentTimeMillis()): File {
        return File(recoveryDir, "focoscript_draft_$timestamp.mp4")
    }

    fun writeDraftMetadata(info: RecoverableDraftInfo) {
        runCatching {
            val videoFile = File(info.filePath)
            val metaFile = File(videoFile.parentFile, "${videoFile.name}.meta")
            val props = Properties().apply {
                setProperty("resolution", info.resolutionLabel)
                setProperty("isLandscape", info.isLandscape.toString())
                setProperty("durationMs", info.durationMs.toString())
                setProperty("micUsed", info.micUsed)
                setProperty("scriptTitle", info.scriptTitle)
                setProperty("defaultTitle", info.defaultTitle)
                setProperty("createdAt", info.createdAt.toString())
            }
            FileOutputStream(metaFile).use { out ->
                props.store(out, "FocoScript recovery metadata")
            }
        }
    }

    /**
     * Scans both durable recoveryDir and legacy cacheDir/drafts for any playable video
     * left unsaved (e.g. after app crash, accidental exit, or interrupted muxing).
     */
    suspend fun loadRecoverableDrafts(excludePaths: Set<String> = emptySet()): List<RecoverableDraftInfo> =
        withContext(Dispatchers.IO) {
            val candidates = mutableListOf<File>()
            recoveryDir.listFiles()?.forEach { file ->
                if (file.extension.equals("mp4", ignoreCase = true) &&
                    file.length() > 16_384L &&
                    file.absolutePath !in excludePaths
                ) {
                    candidates.add(file)
                }
            }
            if (legacyCacheDraftsDir.exists()) {
                legacyCacheDraftsDir.listFiles()?.forEach { file ->
                    if (file.extension.equals("mp4", ignoreCase = true) &&
                        file.length() > 16_384L &&
                        file.absolutePath !in excludePaths
                    ) {
                        candidates.add(file)
                    }
                }
            }

            candidates.sortedByDescending { it.lastModified() }.map { file ->
                val metaFile = File(file.parentFile, "${file.name}.meta")
                val props = Properties()
                if (metaFile.exists()) {
                    runCatching {
                        FileInputStream(metaFile).use { props.load(it) }
                    }
                }
                val duration = props.getProperty("durationMs")?.toLongOrNull()
                    ?.takeIf { it > 0L }
                    ?: extractVideoDurationMs(file.absolutePath)
                val isLand = props.getProperty("isLandscape")?.toBooleanStrictOrNull()
                    ?: inferIsLandscape(file.absolutePath)
                val resolution = props.getProperty("resolution")?.takeIf { it.isNotBlank() }
                    ?: inferResolutionLabel(file.absolutePath)
                val scriptTitle = props.getProperty("scriptTitle").orEmpty()
                val defaultTitle = props.getProperty("defaultTitle")?.takeIf { it.isNotBlank() }
                    ?: "Recuperado ${FormatUtils.formatShortDate(file.lastModified()).replace("/", "")}"
                val micUsed = props.getProperty("micUsed")?.takeIf { it.isNotBlank() }
                    ?: if (file.name.startsWith("raw_video_")) "Vídeo recuperado" else "Áudio do estúdio"
                val createdAt = props.getProperty("createdAt")?.toLongOrNull() ?: file.lastModified()

                RecoverableDraftInfo(
                    filePath = file.absolutePath,
                    resolutionLabel = resolution,
                    isLandscape = isLand,
                    durationMs = duration,
                    micUsed = micUsed,
                    scriptTitle = scriptTitle,
                    defaultTitle = defaultTitle,
                    createdAt = createdAt
                )
            }
        }

    fun deleteDraft(path: String) {
        if (path.isBlank()) return
        runCatching {
            val file = File(path)
            val allowed = file.absolutePath.startsWith(recoveryDir.absolutePath) ||
                file.absolutePath.startsWith(legacyCacheDraftsDir.absolutePath)
            if (allowed) {
                if (file.exists()) file.delete()
                val metaFile = File(file.parentFile, "${file.name}.meta")
                if (metaFile.exists()) metaFile.delete()
            }
        }
    }

    suspend fun saveDraftToGallery(
        draftPath: String,
        displayTitle: String
    ): Result<SavedGalleryResult> = withContext(Dispatchers.IO) {
        runCatching {
            val draftFile = File(draftPath)
            require(draftFile.exists() && draftFile.length() > 0L) {
                "Arquivo de vídeo não encontrado."
            }

            val safeTitle = sanitizeFilename(displayTitle).ifBlank {
                "FocoScript_${System.currentTimeMillis()}"
            }
            val fileName = "$safeTitle.mp4"
            val durationMs = extractVideoDurationMs(draftFile.absolutePath)
            val thumbnailPath = generateThumbnail(
                draftFile.absolutePath,
                "thumb_${System.currentTimeMillis()}.jpg"
            )

            val resultUri: Uri
            var storedFilePath = ""
            val copyBufferSize = 64 * 1024

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/FocoScript")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Não foi possível criar entrada na galeria.")

                try {
                    resolver.openOutputStream(uri)?.use { rawOut ->
                        BufferedOutputStream(rawOut, copyBufferSize).use { out ->
                            BufferedInputStream(FileInputStream(draftFile), copyBufferSize).use { input ->
                                input.copyTo(out, copyBufferSize)
                                out.flush()
                            }
                        }
                    } ?: error("Não foi possível abrir fluxo de saída na galeria.")

                    val finalizeValues = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    resolver.update(uri, finalizeValues, null, null)
                    resultUri = uri
                } catch (t: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw t
                }
            } else {
                val targetDir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_MOVIES),
                    "FocoScript"
                ).apply { mkdirs() }
                val destFile = File(targetDir, fileName)
                BufferedOutputStream(FileOutputStream(destFile), copyBufferSize).use { out ->
                    BufferedInputStream(FileInputStream(draftFile), copyBufferSize).use { input ->
                        input.copyTo(out, copyBufferSize)
                        out.flush()
                    }
                }
                storedFilePath = destFile.absolutePath
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(destFile.absolutePath),
                    arrayOf("video/mp4"),
                    null
                )
                resultUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    destFile
                )
            }

            val sizeBytes = draftFile.length()
            // Only remove durable draft + metadata sidecar AFTER verified save to gallery
            deleteDraft(draftFile.absolutePath)

            SavedGalleryResult(
                mediaUri = resultUri.toString(),
                filePath = storedFilePath,
                fileSizeBytes = sizeBytes,
                durationMs = durationMs,
                thumbnailPath = thumbnailPath
            )
        }
    }

    suspend fun deleteSavedVideo(mediaUri: String, filePath: String, thumbnailPath: String) =
        withContext(Dispatchers.IO) {
            runCatching {
                if (mediaUri.startsWith("content://")) {
                    context.contentResolver.delete(Uri.parse(mediaUri), null, null)
                }
            }
            if (filePath.isNotBlank()) {
                runCatching { File(filePath).delete() }
            }
            if (thumbnailPath.isNotBlank()) {
                runCatching { File(thumbnailPath).delete() }
            }
        }

    fun buildShareIntent(mediaUri: String, title: String): Intent {
        val uri = Uri.parse(mediaUri)
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun extractVideoDurationMs(path: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun inferIsLandscape(path: String): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val displayW = if (rot == 90 || rot == 270) h else w
            val displayH = if (rot == 90 || rot == 270) w else h
            displayW >= displayH
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun inferResolutionLabel(path: String): String {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val maxDim = maxOf(w, h)
            when {
                maxDim >= 3000 -> "4K"
                maxDim >= 1700 -> "1080p"
                maxDim >= 1000 -> "720p"
                else -> "480p"
            }
        } catch (_: Throwable) {
            "1080p"
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun generateThumbnail(videoPath: String, thumbFileName: String): String {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoPath)
            val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
                ?: return ""
            val maxDim = 480
            val scale = if (frame.width >= frame.height) {
                maxDim.toFloat() / frame.width.coerceAtLeast(1)
            } else {
                maxDim.toFloat() / frame.height.coerceAtLeast(1)
            }
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    frame,
                    (frame.width * scale).toInt().coerceAtLeast(1),
                    (frame.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                frame
            }
            val outFile = File(thumbsDir, thumbFileName)
            FileOutputStream(outFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            if (scaled !== frame) scaled.recycle()
            frame.recycle()
            outFile.absolutePath
        } catch (_: Throwable) {
            ""
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun sanitizeFilename(raw: String): String {
        return raw.trim()
            .replace(Regex("[^a-zA-Z0-9À-ÿ _-]"), "")
            .replace(Regex("\\s+"), "_")
            .take(48)
    }
}
