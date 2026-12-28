package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class MicKind {
    AUTO, BUILT_IN, WIRED, USB, BLUETOOTH
}

data class MicInputOption(
    val id: Int, // -1 for Auto
    val label: String,
    val detail: String,
    val kind: MicKind
)

class AudioInputManager(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _availableMics = MutableStateFlow(listOf(autoMicOption()))
    val availableMics: StateFlow<List<MicInputOption>> = _availableMics.asStateFlow()

    private val _selectedMicId = MutableStateFlow(-1)
    val selectedMicId: StateFlow<Int> = _selectedMicId.asStateFlow()

    private val _activeMicLabel = MutableStateFlow("Automático")
    val activeMicLabel: StateFlow<String> = _activeMicLabel.asStateFlow()

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private var meterJob: Job? = null
    private var isCallbackRegistered = false

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }
    }

    fun startMonitoringDevices() {
        if (!isCallbackRegistered) {
            audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
            isCallbackRegistered = true
        }
        refreshDevices()
    }

    fun stopMonitoringDevices() {
        stopLevelMeter()
        if (isCallbackRegistered) {
            runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
            isCallbackRegistered = false
        }
        clearRouting()
    }

    fun refreshDevices() {
        val inputs = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        }.getOrDefault(emptyArray())

        val options = mutableListOf(autoMicOption())
        val seenKeys = mutableSetOf<String>()

        inputs.forEach { info ->
            val kind = mapDeviceKind(info.type) ?: return@forEach
            val product = info.productName?.toString()?.trim().orEmpty()
            val label = when (kind) {
                MicKind.WIRED -> if (product.isNotBlank()) product else "Microfone com fio / P2"
                MicKind.USB -> if (product.isNotBlank()) product else "Microfone USB"
                MicKind.BLUETOOTH -> if (product.isNotBlank()) product else "Microfone Bluetooth"
                MicKind.BUILT_IN -> {
                    val addressHint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        info.address.takeIf { it.isNotBlank() && it != "bottom" }?.let { " ($it)" } ?: ""
                    } else ""
                    "Microfone interno$addressHint"
                }
                MicKind.AUTO -> "Automático"
            }
            val detail = when (kind) {
                MicKind.WIRED -> "Entrada P2 / fone com microfone"
                MicKind.USB -> "Áudio digital externo USB"
                MicKind.BLUETOOTH -> "Áudio sem fio Bluetooth"
                MicKind.BUILT_IN -> "Captação integrada do aparelho"
                MicKind.AUTO -> "Prioriza microfone externo conectado"
            }
            val dedupeKey = "${kind.name}:$label"
            if (seenKeys.add(dedupeKey)) {
                options.add(
                    MicInputOption(
                        id = info.id,
                        label = label,
                        detail = detail,
                        kind = kind
                    )
                )
            }
        }

        _availableMics.value = options

        // If previously chosen mic was disconnected, fall back to Auto
        val currentId = _selectedMicId.value
        if (currentId != -1 && options.none { it.id == currentId }) {
            selectMic(-1)
        } else {
            updateActiveLabel(options, currentId)
        }
    }

    fun selectMic(deviceId: Int) {
        _selectedMicId.value = deviceId
        val options = _availableMics.value
        updateActiveLabel(options, deviceId)

        val preferred = resolvePreferredAudioDevice()
        if (preferred != null && mapDeviceKind(preferred.type) == MicKind.BLUETOOTH) {
            routeToBluetoothIfPossible(preferred.id)
        } else {
            clearRouting()
        }
    }

    /**
     * Resolves the exact AudioDeviceInfo to record from.
     * In Auto mode (-1), explicitly prioritizes USB -> Wired/P2 -> Bluetooth -> Built-in
     * so external microphones are never bypassed in favor of the phone's camera mic.
     */
    fun resolvePreferredAudioDevice(): AudioDeviceInfo? {
        val inputs = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        }.getOrDefault(emptyArray())

        val chosenId = _selectedMicId.value
        if (chosenId != -1) {
            return inputs.firstOrNull { it.id == chosenId }
        }

        // Priority order for Auto mode
        val priority = listOf(MicKind.USB, MicKind.WIRED, MicKind.BLUETOOTH, MicKind.BUILT_IN)
        for (kind in priority) {
            val match = inputs.firstOrNull { mapDeviceKind(it.type) == kind }
            if (match != null) return match
        }
        return null
    }

    fun isSelectedMicBluetooth(): Boolean {
        val info = resolvePreferredAudioDevice() ?: return false
        return mapDeviceKind(info.type) == MicKind.BLUETOOTH
    }

    fun hasBluetoothPermissionNeeded(context: android.content.Context): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.BLUETOOTH_CONNECT
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    private fun updateActiveLabel(options: List<MicInputOption>, selectedId: Int) {
        val label = if (selectedId == -1) {
            val external = options.firstOrNull { it.kind == MicKind.USB }
                ?: options.firstOrNull { it.kind == MicKind.WIRED }
                ?: options.firstOrNull { it.kind == MicKind.BLUETOOTH }
            external?.label ?: "Microfone interno"
        } else {
            options.firstOrNull { it.id == selectedId }?.label ?: "Automático"
        }
        _activeMicLabel.value = label
    }

    private fun routeToBluetoothIfPossible(deviceId: Int) {
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val target = audioManager.availableCommunicationDevices.firstOrNull { it.id == deviceId }
                    ?: audioManager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                if (target != null) {
                    audioManager.setCommunicationDevice(target)
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.startBluetoothSco()
                @Suppress("DEPRECATION")
                audioManager.isBluetoothScoOn = true
            }
        }
    }

    private fun clearRouting() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                if (audioManager.isBluetoothScoOn) {
                    audioManager.isBluetoothScoOn = false
                    audioManager.stopBluetoothSco()
                }
            }
            if (audioManager.mode == AudioManager.MODE_IN_COMMUNICATION) {
                audioManager.mode = AudioManager.MODE_NORMAL
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startLevelMeter(scope: CoroutineScope, hasAudioPermission: Boolean) {
        stopLevelMeter()
        if (!hasAudioPermission) {
            _micLevel.value = 0f
            return
        }
        meterJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 16000
            val minBuffer = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuffer <= 0) return@launch

            val preferred = resolvePreferredAudioDevice()
            val isBt = preferred != null && mapDeviceKind(preferred.type) == MicKind.BLUETOOTH
            if (isBt) {
                routeToBluetoothIfPossible(preferred.id)
            }
            val source = if (isBt) {
                MediaRecorder.AudioSource.VOICE_COMMUNICATION
            } else {
                MediaRecorder.AudioSource.MIC
            }

            val recorder = runCatching {
                AudioRecord(
                    source,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuffer
                )
            }.getOrNull() ?: return@launch

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                return@launch
            }

            try {
                if (preferred != null) {
                    runCatching { recorder.setPreferredDevice(preferred) }
                }

                recorder.startRecording()
                val buffer = ShortArray(minBuffer / 2)
                while (isActive) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var peak = 0
                        for (i in 0 until read) {
                            val amp = abs(buffer[i].toInt())
                            if (amp > peak) peak = amp
                        }
                        val normalized = (peak / 18000f).coerceIn(0f, 1f)
                        _micLevel.value = (_micLevel.value * 0.45f + normalized * 0.55f)
                    }
                    delay(65L)
                }
            } catch (_: Throwable) {
                _micLevel.value = 0f
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                _micLevel.value = 0f
            }
        }
    }

    fun updateExternalAmplitude(amplitude: Double) {
        val boosted = (amplitude.toFloat() * 1.4f).coerceIn(0f, 1f)
        _micLevel.value = boosted
    }

    fun updateLiveLevel(level: Float) {
        _micLevel.value = level.coerceIn(0f, 1f)
    }

    fun stopLevelMeter() {
        meterJob?.cancel()
        meterJob = null
        _micLevel.value = 0f
    }

    suspend fun stopLevelMeterAndAwait() {
        val job = meterJob
        meterJob = null
        job?.cancel()
        runCatching { job?.join() }
        // Brief pause allows AudioFlinger to finish releasing hardware session on OEM phones
        delay(80L)
        _micLevel.value = 0f
    }

    private fun mapDeviceKind(type: Int): MicKind? {
        return when (type) {
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_LINE_ANALOG -> MicKind.WIRED
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> MicKind.USB
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> MicKind.BLUETOOTH
            AudioDeviceInfo.TYPE_BUILTIN_MIC -> MicKind.BUILT_IN
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    type == AudioDeviceInfo.TYPE_BLE_HEADSET
                ) {
                    MicKind.BLUETOOTH
                } else {
                    null
                }
            }
        }
    }

    private fun autoMicOption() = MicInputOption(
        id = -1,
        label = "Automático (sistema)",
        detail = "Usa automaticamente fone, USB ou Bluetooth conectado",
        kind = MicKind.AUTO
    )
}
