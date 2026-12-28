package com.example.media

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

object VideoAudioMuxer {

    /**
     * Losslessly merges a video-only MP4 (from CameraX) with an AAC audio M4A/MP4 track
     * while preserving exact video rotation metadata (portrait / landscape).
     */
    suspend fun merge(
        videoFile: File,
        audioFile: File,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        runCatching {
            require(videoFile.exists() && videoFile.length() > 0L) {
                "Vídeo temporário inválido."
            }
            require(audioFile.exists() && audioFile.length() > 0L) {
                "Áudio temporário inválido."
            }

            // Preserve original video rotation hint so vertical videos stay vertical
            val rotationDegrees = extractRotationDegrees(videoFile)

            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val srcVideoTrack = findTrackIndex(videoExtractor, "video/")
                ?: error("Faixa de vídeo não encontrada.")
            val srcAudioTrack = findTrackIndex(audioExtractor, "audio/")
                ?: error("Faixa de áudio não encontrada.")

            videoExtractor.selectTrack(srcVideoTrack)
            audioExtractor.selectTrack(srcAudioTrack)

            val videoFormat = videoExtractor.getTrackFormat(srcVideoTrack)
            val audioFormat = audioExtractor.getTrackFormat(srcAudioTrack)

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4).apply {
                if (rotationDegrees != 0) {
                    setOrientationHint(rotationDegrees)
                }
            }

            val dstVideoTrack = muxer.addTrack(videoFormat)
            val dstAudioTrack = muxer.addTrack(audioFormat)
            muxer.start()
            muxerStarted = true

            val maxVideoInput = safeMaxInputSize(videoFormat, 1024 * 1024)
            val maxAudioInput = safeMaxInputSize(audioFormat, 256 * 1024)
            val copyBuffer = ByteBuffer.allocate(maxOf(maxVideoInput, maxAudioInput))
            val info = MediaCodec.BufferInfo()

            // Copy all video frames verbatim (zero re-encoding!)
            copyTrack(videoExtractor, muxer, dstVideoTrack, copyBuffer, info)

            // Copy all audio frames verbatim
            copyTrack(audioExtractor, muxer, dstAudioTrack, copyBuffer, info)

            outputFile
        }.also {
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }
    }

    private fun copyTrack(
        extractor: MediaExtractor,
        muxer: MediaMuxer,
        dstTrack: Int,
        buffer: ByteBuffer,
        info: MediaCodec.BufferInfo
    ) {
        var firstPtsUs = -1L
        var lastWrittenPtsUs = -1L
        while (true) {
            buffer.clear()
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break

            val rawPts = extractor.sampleTime
            if (rawPts < 0L) {
                extractor.advance()
                continue
            }
            if (firstPtsUs < 0L) firstPtsUs = rawPts
            var normalizedPts = (rawPts - firstPtsUs).coerceAtLeast(0L)
            if (normalizedPts <= lastWrittenPtsUs) {
                normalizedPts = lastWrittenPtsUs + 1L
            }
            lastWrittenPtsUs = normalizedPts

            val sampleFlags = extractor.sampleFlags
            var bufferFlags = 0
            if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                bufferFlags = bufferFlags or MediaCodec.BUFFER_FLAG_KEY_FRAME
            }

            info.set(0, sampleSize, normalizedPts, bufferFlags)
            muxer.writeSampleData(dstTrack, buffer, info)
            extractor.advance()
        }
    }

    private fun findTrackIndex(extractor: MediaExtractor, mimePrefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith(mimePrefix)) return i
        }
        return null
    }

    private fun safeMaxInputSize(format: MediaFormat, fallback: Int): Int {
        return if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
            runCatching { format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }
                .getOrDefault(fallback)
                .coerceAtLeast(fallback)
        } else {
            fallback
        }
    }

    private fun extractRotationDegrees(file: File): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
        } catch (_: Throwable) {
            0
        } finally {
            runCatching { retriever.release() }
        }
    }
}
