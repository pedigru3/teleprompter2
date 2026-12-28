package com.example.media

import android.annotation.SuppressLint
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

data class AudioRecordingResult(
    val file: File?,
    val hasSamples: Boolean,
    val errorMessage: String? = null
)

/**
 * Dedicated AAC audio recorder using AudioRecord(AudioSource.MIC) + MediaCodec + MediaMuxer.
 * Unlike CameraX Recorder (which hardcodes AudioSource.CAMCORDER and ignores external/USB/lapel
 * mic routing on many phones), this explicitly honors setPreferredDevice(selectedMic) and
 * drives the live recording VU meter from the exact PCM buffer being encoded.
 */
class StudioAudioRecorder {

    private val isPaused = AtomicBoolean(false)
    private val isStopping = AtomicBoolean(false)

    @Volatile
    private var outputFile: File? = null

    @Volatile
    private var wroteAnySample = false

    @Volatile
    private var lastError: String? = null

    private var recordJob: Job? = null

    @SuppressLint("MissingPermission")
    fun start(
        scope: CoroutineScope,
        targetFile: File,
        preferredDevice: AudioDeviceInfo?,
        useCommunicationSource: Boolean,
        onAmplitude: (Float) -> Unit
    ) {
        stopImmediate()
        isPaused.set(false)
        isStopping.set(false)
        wroteAnySample = false
        lastError = null
        outputFile = targetFile

        recordJob = scope.launch(Dispatchers.IO) {
            var sampleRate = 48_000
            var minBuffer = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuffer <= 0) {
                sampleRate = 44_100
                minBuffer = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
            }
            if (minBuffer <= 0) {
                lastError = "Taxa de áudio não suportada pelo aparelho."
                return@launch
            }

            val bufferSize = (minBuffer * 2).coerceAtLeast(4096)
            val audioSource = if (useCommunicationSource) {
                MediaRecorder.AudioSource.VOICE_COMMUNICATION
            } else {
                MediaRecorder.AudioSource.MIC
            }

            var audioRecord: AudioRecord? = null
            var codec: MediaCodec? = null
            var muxer: MediaMuxer? = null
            var muxerStarted = false
            var audioTrackIndex = -1

            try {
                audioRecord = runCatching {
                    AudioRecord(
                        audioSource,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferSize
                    )
                }.getOrNull()

                if (audioRecord == null || audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                    audioRecord?.release()
                    // Fallback to standard MIC source if VOICE_COMMUNICATION failed
                    audioRecord = AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferSize
                    )
                }

                if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                    lastError = "Não foi possível inicializar o microfone."
                    return@launch
                }

                // Route explicitly to user's chosen microphone (wired P2, USB, BT, or built-in)
                if (preferredDevice != null) {
                    runCatching { audioRecord.setPreferredDevice(preferredDevice) }
                }

                val format = MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC,
                    sampleRate,
                    1
                ).apply {
                    setInteger(
                        MediaFormat.KEY_AAC_PROFILE,
                        MediaCodecInfo.CodecProfileLevel.AACObjectLC
                    )
                    setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, bufferSize)
                }

                codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                    configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }

                muxer = MediaMuxer(targetFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

                audioRecord.startRecording()

                val pcmBuffer = ByteArray(bufferSize / 2)
                val bufferInfo = MediaCodec.BufferInfo()
                var totalFramesWritten = 0L
                var smoothedLevel = 0f

                fun drainEncoder(endOfStream: Boolean) {
                    val activeCodec = codec ?: return
                    val activeMuxer = muxer ?: return
                    var spinAttempts = 0
                    while (true) {
                        val outIndex = activeCodec.dequeueOutputBuffer(bufferInfo, 5_000L)
                        when {
                            outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                                if (!endOfStream || ++spinAttempts > 8) return
                            }
                            outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                if (!muxerStarted) {
                                    audioTrackIndex = activeMuxer.addTrack(activeCodec.outputFormat)
                                    activeMuxer.start()
                                    muxerStarted = true
                                }
                            }
                            outIndex >= 0 -> {
                                val encodedData: ByteBuffer? = activeCodec.getOutputBuffer(outIndex)
                                if (encodedData != null &&
                                    bufferInfo.size > 0 &&
                                    muxerStarted &&
                                    (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                                ) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    activeMuxer.writeSampleData(audioTrackIndex, encodedData, bufferInfo)
                                    wroteAnySample = true
                                }
                                activeCodec.releaseOutputBuffer(outIndex, false)
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    return
                                }
                            }
                        }
                    }
                }

                while (isActive && !isStopping.get()) {
                    val readBytes = audioRecord.read(pcmBuffer, 0, pcmBuffer.size)
                    if (readBytes <= 0) {
                        continue
                    }

                    // Calculate live VU amplitude even while paused so UI reflects reality
                    var peak = 0
                    var i = 0
                    while (i + 1 < readBytes) {
                        val low = pcmBuffer[i].toInt() and 0xFF
                        val high = pcmBuffer[i + 1].toInt()
                        val sample = (high shl 8) or low
                        val a = abs(sample)
                        if (a > peak) peak = a
                        i += 2
                    }
                    val normalized = (peak / 18_000f).coerceIn(0f, 1f)
                    smoothedLevel = smoothedLevel * 0.4f + normalized * 0.6f

                    if (isPaused.get()) {
                        onAmplitude(0f)
                        continue
                    }
                    onAmplitude(smoothedLevel)

                    val activeCodec = codec
                    var offset = 0
                    while (offset < readBytes && isActive && !isStopping.get()) {
                        val inIndex = activeCodec.dequeueInputBuffer(10_000L)
                        if (inIndex >= 0) {
                            val inputBuf = activeCodec.getInputBuffer(inIndex) ?: break
                            inputBuf.clear()
                            val chunkSize = (readBytes - offset).coerceAtMost(inputBuf.remaining())
                            inputBuf.put(pcmBuffer, offset, chunkSize)
                            val ptsUs = (totalFramesWritten * 1_000_000L) / sampleRate
                            activeCodec.queueInputBuffer(inIndex, 0, chunkSize, ptsUs, 0)
                            totalFramesWritten += (chunkSize / 2)
                            offset += chunkSize
                        }
                        drainEncoder(endOfStream = false)
                    }
                }

                // Signal end of stream cleanly so final AAC frames flush
                val eosIndex = codec.dequeueInputBuffer(10_000L)
                if (eosIndex >= 0) {
                    val ptsUs = (totalFramesWritten * 1_000_000L) / sampleRate
                    codec.queueInputBuffer(
                        eosIndex,
                        0,
                        0,
                        ptsUs,
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                    )
                }
                drainEncoder(endOfStream = true)
            } catch (t: Throwable) {
                lastError = t.localizedMessage ?: "Erro ao captar áudio."
            } finally {
                onAmplitude(0f)
                runCatching { audioRecord?.stop() }
                runCatching { audioRecord?.release() }
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                if (muxerStarted) {
                    runCatching { muxer?.stop() }
                }
                runCatching { muxer?.release() }
            }
        }
    }

    fun pause() {
        isPaused.set(true)
    }

    fun resume() {
        isPaused.set(false)
    }

    suspend fun stopAndAwait(): AudioRecordingResult = withContext(Dispatchers.IO) {
        isStopping.set(true)
        val job = recordJob
        recordJob = null
        runCatching { job?.join() }

        val file = outputFile
        outputFile = null
        val ok = file != null && file.exists() && file.length() > 0L && wroteAnySample
        if (!ok && file != null && file.exists()) {
            runCatching { file.delete() }
        }
        AudioRecordingResult(
            file = if (ok) file else null,
            hasSamples = ok,
            errorMessage = lastError
        )
    }

    fun stopImmediate() {
        isStopping.set(true)
        val job = recordJob
        recordJob = null
        job?.cancel()
        val file = outputFile
        outputFile = null
        if (file != null && file.exists()) {
            runCatching { file.delete() }
        }
    }
}
