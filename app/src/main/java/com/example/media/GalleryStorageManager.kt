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
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class SavedGalleryResult(
    val mediaUri: String,
    val filePath: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val thumbnailPath: String
)

class GalleryStorageManager(private val context: Context) {

    private val draftsDir: File
        get() = File(context.cacheDir, "drafts").apply { mkdirs() }

    private val thumbsDir: File
        get() = File(context.cacheDir, "thumbs").apply { mkdirs() }

    fun createDraftVideoFile(): File {
        val filename = "focoscript_draft_${System.currentTimeMillis()}.mp4"
        return File(draftsDir, filename)
    }

    fun deleteDraft(path: String) {
        if (path.isBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.absolutePath.startsWith(draftsDir.absolutePath)) {
                file.delete()
            }
        }
    }

    fun clearStaleDrafts(excludePath: String = "") {
        runCatching {
            draftsDir.listFiles()?.forEach { file ->
                if (file.absolutePath != excludePath) {
                    file.delete()
                }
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
                "Arquivo de vídeo temporário não encontrado."
            }

            val safeTitle = sanitizeFilename(displayTitle).ifBlank {
                "FocoScript_${System.currentTimeMillis()}"
            }
            val fileName = "$safeTitle.mp4"
            val durationMs = extractVideoDurationMs(draftFile.absolutePath)
            val thumbnailPath = generateThumbnail(draftFile.absolutePath, "thumb_${System.currentTimeMillis()}.jpg")

            val resultUri: Uri
            var storedFilePath = ""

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
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(draftFile).use { input ->
                            input.copyTo(out)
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
                FileInputStream(draftFile).use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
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
            // Remove temporary draft after verified save
            runCatching { draftFile.delete() }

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
