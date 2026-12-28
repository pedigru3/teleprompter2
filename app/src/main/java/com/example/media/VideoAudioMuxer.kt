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

    private const val INITIAL_COPY_BUFFER_BYTES = 4 * 1024 * 1024 // 4 MB safe for long 4K keyframes

    /**
     * Losslessly merges a video-only MP4 (from CameraX) with an AAC audio M4A/MP4 track
     * while preserving exact video rotation metadata (portrait / landscape).
     * Automatically grows the sample buffer for large 4K IDR frames.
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
            require(videoFile.exists() && videoFile.length() > 16_384L) {
                "Vídeo temporário inválido."
            }
            require(audioFile.exists() && audioFile.length() > 0L) {
                "Áudio temporário inválido."
            }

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

            val initialSize = maxOf(
                INITIAL_COPY_BUFFER_BYTES,
                safeMaxInputSize(videoFormat, INITIAL_COPY_BUFFER_BYTES),
                safeMaxInputSize(audioFormat, 512 * 1024)
            )
            var copyBuffer = ByteBuffer.allocateDirect(initialSize)
            val info = MediaCodec.BufferInfo()

            copyBuffer = copyTrack(videoExtractor, muxer, dstVideoTrack, copyBuffer, info)
            copyTrack(audioExtractor, muxer, dstAudioTrack, copyBuffer, info)

            require(outputFile.exists() && outputFile.length() > 16_384L) {
                "Arquivo final mesclado ficou vazio."
            }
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
        initialBuffer: ByteBuffer,
        info: MediaCodec.BufferInfo
    ): ByteBuffer {
        var buffer = initialBuffer
        var firstPtsUs = -1L
        var lastWrittenPtsUs = -1L
        while (true) {
            buffer.clear()
            var sampleSize = try {
                extractor.readSampleData(buffer, 0)
            } catch (_: IllegalArgumentException) {
                // Grow buffer dynamically if a huge 4K keyframe exceeds current capacity
                val nextSize = (buffer.capacity() * 2).coerceAtMost(24 * 1024 * 1024)
                if (nextSize <= buffer.capacity()) break
                buffer = ByteBuffer.allocateDirect(nextSize)
                extractor.readSampleData(buffer, 0)
            }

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
        return buffer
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
