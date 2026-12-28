package com.example.ui.viewmodel

import android.app.Application
import androidx.camera.video.Quality
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.RecordedVideoEntity
import com.example.data.local.TeleprompterScriptEntity
import com.example.data.preferences.AntiBandingMode
import com.example.data.preferences.OrientationMode
import com.example.data.preferences.StudioSettings
import com.example.di.AppContainer
import com.example.media.FormatUtils
import com.example.media.MicInputOption
import com.example.media.RecoverableDraftInfo
import com.example.media.StudioAudioRecorder
import com.example.media.VideoAudioMuxer
import java.io.File
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CameraQualityOption(
    val code: String,          // "UHD", "FHD", "HD", "SD"
    val shortLabel: String,    // "4K", "1080p", "720p", "480p"
    val title: String,         // "4K Ultra HD"
    val subtitle: String,      // "3840 × 2160 • Máxima nitidez"
    val quality: Quality
)

data class PendingDraft(
    val filePath: String,
    val resolutionLabel: String,
    val isLandscape: Boolean,
    val durationMs: Long,
    val micUsed: String,
    val scriptTitle: String,
    val defaultTitle: String
)

sealed interface SaveDraftState {
    data object Idle : SaveDraftState
    data object Saving : SaveDraftState
    data class Error(val message: String) : SaveDraftState
}

sealed interface StudioEvent {
    data class ShowMessage(val message: String) : StudioEvent
    data class OpenDraftPreview(val draft: PendingDraft) : StudioEvent
    data class SavedToGallery(val videoId: Long) : StudioEvent
    data object DraftDiscarded : StudioEvent
}

class StudioViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {

    private val repository = container.repository
    val audioInputManager = container.audioInputManager
    val galleryStorageManager = container.galleryStorageManager

    val settings: StateFlow<StudioSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettings())

    val scripts: StateFlow<List<TeleprompterScriptEntity>> = repository.scriptsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videos: StateFlow<List<RecordedVideoEntity>> = repository.videosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeScript: StateFlow<TeleprompterScriptEntity?> = combine(scripts, settings) { list, prefs ->
        list.firstOrNull { it.id == prefs.activeScriptId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val availableMics: StateFlow<List<MicInputOption>> = audioInputManager.availableMics
    val selectedMicId: StateFlow<Int> = audioInputManager.selectedMicId
    val activeMicLabel: StateFlow<String> = audioInputManager.activeMicLabel
    val micLevel: StateFlow<Float> = audioInputManager.micLevel

    private val _supportedQualities = MutableStateFlow<List<CameraQualityOption>>(defaultQualityFallback())
    val supportedQualities: StateFlow<List<CameraQualityOption>> = _supportedQualities.asStateFlow()

    private val _selectedQuality = MutableStateFlow(defaultQualityFallback().first())
    val selectedQuality: StateFlow<CameraQualityOption> = _selectedQuality.asStateFlow()

    private val _has4kSupport = MutableStateFlow(false)
    val has4kSupport: StateFlow<Boolean> = _has4kSupport.asStateFlow()

    val studioAudioRecorder = StudioAudioRecorder()

    private val _isMuxingAudio = MutableStateFlow(false)
    val isMuxingAudio: StateFlow<Boolean> = _isMuxingAudio.asStateFlow()

    private val _pendingDraft = MutableStateFlow<PendingDraft?>(null)
    val pendingDraft: StateFlow<PendingDraft?> = _pendingDraft.asStateFlow()

    private val _recoverableDrafts = MutableStateFlow<List<PendingDraft>>(emptyList())
    val recoverableDrafts: StateFlow<List<PendingDraft>> = _recoverableDrafts.asStateFlow()

    private val _saveDraftState = MutableStateFlow<SaveDraftState>(SaveDraftState.Idle)
    val saveDraftState: StateFlow<SaveDraftState> = _saveDraftState.asStateFlow()

    private val _events = MutableSharedFlow<StudioEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private var activeRawVideoPath: String = ""
    private var activeRawAudioPath: String = ""

    init {
        viewModelScope.launch {
            repository.ensureStarterScriptsSeeded()
            refreshRecoverableDrafts()
        }
        audioInputManager.startMonitoringDevices()
    }

    override fun onCleared() {
        audioInputManager.stopMonitoringDevices()
        super.onCleared()
    }

    fun refreshRecoverableDrafts() {
        viewModelScope.launch {
            val excluded = buildSet {
                if (activeRawVideoPath.isNotBlank()) add(activeRawVideoPath)
                _pendingDraft.value?.filePath?.let { add(it) }
            }
            val found = galleryStorageManager.loadRecoverableDrafts(excluded)
            _recoverableDrafts.value = found.map { it.toPendingDraft() }
        }
    }

    fun registerActiveRecordingFiles(videoPath: String, audioPath: String) {
        activeRawVideoPath = videoPath
        activeRawAudioPath = audioPath
    }

    fun updateSupportedQualities(qualities: List<Quality>) {
        val mapped = buildQualityOptions(qualities)
        val finalOptions = mapped.ifEmpty { defaultQualityFallback() }
        _supportedQualities.value = finalOptions
        _has4kSupport.value = finalOptions.any { it.code == "UHD" }

        val preferred = settings.value.preferredQuality
        val chosen = finalOptions.firstOrNull { it.code == preferred }
            ?: finalOptions.firstOrNull { it.code == "FHD" }
            ?: finalOptions.first()
        _selectedQuality.value = chosen
    }

    fun selectQuality(option: CameraQualityOption) {
        _selectedQuality.value = option
        updateSettings { it.copy(preferredQuality = option.code) }
    }

    fun selectOrientation(mode: OrientationMode) {
        updateSettings { it.copy(orientationMode = mode) }
    }

    fun selectAntiBanding(mode: AntiBandingMode) {
        updateSettings { it.copy(antiBandingMode = mode) }
    }

    fun selectMic(deviceId: Int) {
        audioInputManager.selectMic(deviceId)
    }

    fun updateSettings(transform: (StudioSettings) -> StudioSettings) {
        viewModelScope.launch {
            repository.updateSettings(transform)
        }
    }

    fun setActiveScript(scriptId: Long) {
        updateSettings { it.copy(activeScriptId = scriptId) }
    }

    fun resetPrompterPosition() {
        updateSettings {
            it.copy(
                prompterOffsetXFraction = 0f,
                prompterOffsetYFraction = -0.18f,
                prompterWidthFraction = 0.88f,
                prompterHeightFraction = 0.30f
            )
        }
    }

    fun saveScript(id: Long?, title: String, content: String, activateInStudio: Boolean = false) {
        viewModelScope.launch {
            val savedId = repository.saveScript(id, title, content)
            if (activateInStudio || settings.value.activeScriptId <= 0L) {
                repository.updateSettings { it.copy(activeScriptId = savedId) }
            }
            _events.emit(StudioEvent.ShowMessage("Roteiro salvo!"))
        }
    }

    fun duplicateScript(script: TeleprompterScriptEntity) {
        viewModelScope.launch {
            repository.duplicateScript(script)
            _events.emit(StudioEvent.ShowMessage("Roteiro duplicado"))
        }
    }

    fun deleteScript(id: Long) {
        viewModelScope.launch {
            repository.deleteScript(id)
            _events.emit(StudioEvent.ShowMessage("Roteiro excluído"))
        }
    }

    /**
     * Runs inside viewModelScope + NonCancellable so even if the user accidentally taps Home,
     * switches apps, or rotates while a long 4K video is finalizing, the video is ALWAYS safely
     * muxed, persisted with metadata in durable internal storage, and opened for preview.
     */
    fun finalizeRecordingSafely(
        rawVideoPath: String,
        hadAudio: Boolean,
        isLandscape: Boolean,
        durationMs: Long,
        micUsed: String,
        finalizeErrorMessage: String? = null
    ) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                val audioResult = if (hadAudio) {
                    _isMuxingAudio.value = true
                    studioAudioRecorder.stopAndAwait()
                } else {
                    null
                }

                val rawVideoFile = File(rawVideoPath)
                val videoExistsAndUsable = rawVideoFile.exists() && rawVideoFile.length() > 16_384L

                if (!videoExistsAndUsable) {
                    _isMuxingAudio.value = false
                    activeRawVideoPath = ""
                    activeRawAudioPath = ""
                    audioResult?.file?.let { runCatching { it.delete() } }
                    _events.emit(
                        StudioEvent.ShowMessage(
                            finalizeErrorMessage?.let { "Erro na gravação: ${it.take(70)}" }
                                ?: "Não foi possível concluir a gravação."
                        )
                    )
                    return@withContext
                }

                val currentScriptTitle = activeScript.value?.title.orEmpty()
                val qualityLabel = _selectedQuality.value.shortLabel
                val defaultTitle = FormatUtils.defaultVideoTitle(currentScriptTitle)

                // Immediately write durable metadata sidecar next to raw video BEFORE muxing,
                // so even a power-loss crash during muxing preserves the recording!
                val initialDuration = durationMs.coerceAtLeast(
                    galleryStorageManager.extractVideoDurationMs(rawVideoPath)
                )
                galleryStorageManager.writeDraftMetadata(
                    RecoverableDraftInfo(
                        filePath = rawVideoPath,
                        resolutionLabel = qualityLabel,
                        isLandscape = isLandscape,
                        durationMs = initialDuration,
                        micUsed = micUsed,
                        scriptTitle = currentScriptTitle,
                        defaultTitle = defaultTitle,
                        createdAt = System.currentTimeMillis()
                    )
                )

                val finalPath: String
                val finalMicLabel: String

                if (hadAudio && audioResult?.file != null && audioResult.hasSamples) {
                    val mergedFile = galleryStorageManager.createDraftVideoFile()
                    val mergeResult = VideoAudioMuxer.merge(
                        videoFile = rawVideoFile,
                        audioFile = audioResult.file,
                        outputFile = mergedFile
                    )
                    if (mergeResult.isSuccess) {
                        finalPath = mergedFile.absolutePath
                        finalMicLabel = micUsed
                        // Only delete raw video/audio AFTER verified merged output exists!
                        galleryStorageManager.deleteDraft(rawVideoPath)
                        runCatching { audioResult.file.delete() }
                    } else {
                        runCatching { mergedFile.delete() }
                        runCatching { audioResult.file.delete() }
                        finalPath = rawVideoPath
                        finalMicLabel = "Vídeo salvo (sem áudio mesclado)"
                        _events.emit(
                            StudioEvent.ShowMessage(
                                "Vídeo preservado com segurança (falha ao mesclar faixa de áudio)."
                            )
                        )
                    }
                } else {
                    if (hadAudio && !audioResult?.errorMessage.isNullOrBlank()) {
                        _events.emit(
                            StudioEvent.ShowMessage("Aviso áudio: ${audioResult?.errorMessage?.take(60)}")
                        )
                    }
                    finalPath = rawVideoPath
                    finalMicLabel = if (hadAudio) "Sem áudio" else micUsed
                }

                val finalDuration = durationMs.coerceAtLeast(
                    galleryStorageManager.extractVideoDurationMs(finalPath)
                )

                val draftInfo = RecoverableDraftInfo(
                    filePath = finalPath,
                    resolutionLabel = qualityLabel,
                    isLandscape = isLandscape,
                    durationMs = finalDuration,
                    micUsed = finalMicLabel,
                    scriptTitle = currentScriptTitle,
                    defaultTitle = defaultTitle,
                    createdAt = System.currentTimeMillis()
                )
                galleryStorageManager.writeDraftMetadata(draftInfo)

                activeRawVideoPath = ""
                activeRawAudioPath = ""
                _isMuxingAudio.value = false

                val draft = draftInfo.toPendingDraft()
                _pendingDraft.value = draft
                _saveDraftState.value = SaveDraftState.Idle
                refreshRecoverableDrafts()

                if (!finalizeErrorMessage.isNullOrBlank()) {
                    _events.emit(
                        StudioEvent.ShowMessage("Gravação encerrada e salva com segurança para revisão!")
                    )
                }
                _events.emit(StudioEvent.OpenDraftPreview(draft))
            }
        }
    }

    fun openRecoveredDraft(draft: PendingDraft) {
        _pendingDraft.value = draft
        _saveDraftState.value = SaveDraftState.Idle
        _events.tryEmit(StudioEvent.OpenDraftPreview(draft))
    }

    fun discardRecoveredDraft(draft: PendingDraft) {
        galleryStorageManager.deleteDraft(draft.filePath)
        refreshRecoverableDrafts()
        _events.tryEmit(StudioEvent.ShowMessage("Rascunho descartado"))
    }

    fun savePendingDraftToGallery(title: String) {
        val draft = _pendingDraft.value ?: return
        if (_saveDraftState.value is SaveDraftState.Saving) return

        viewModelScope.launch {
            _saveDraftState.value = SaveDraftState.Saving
            val result = galleryStorageManager.saveDraftToGallery(
                draftPath = draft.filePath,
                displayTitle = title
            )
            result.fold(
                onSuccess = { saved ->
                    val videoId = repository.saveVideoRecord(
                        RecordedVideoEntity(
                            title = title.trim().ifBlank { draft.defaultTitle },
                            mediaUri = saved.mediaUri,
                            filePath = saved.filePath,
                            resolutionLabel = draft.resolutionLabel,
                            isLandscape = draft.isLandscape,
                            durationMs = if (saved.durationMs > 0L) saved.durationMs else draft.durationMs,
                            fileSizeBytes = saved.fileSizeBytes,
                            micUsed = draft.micUsed,
                            scriptTitle = draft.scriptTitle,
                            thumbnailPath = saved.thumbnailPath
                        )
                    )
                    _pendingDraft.value = null
                    _saveDraftState.value = SaveDraftState.Idle
                    refreshRecoverableDrafts()
                    _events.emit(StudioEvent.ShowMessage("Vídeo salvo na galeria!"))
                    _events.emit(StudioEvent.SavedToGallery(videoId))
                },
                onFailure = { error ->
                    _saveDraftState.value = SaveDraftState.Error(
                        error.message ?: "Erro ao salvar na galeria."
                    )
                }
            )
        }
    }

    fun discardPendingDraft() {
        val draft = _pendingDraft.value
        if (draft != null) {
            galleryStorageManager.deleteDraft(draft.filePath)
        }
        _pendingDraft.value = null
        _saveDraftState.value = SaveDraftState.Idle
        refreshRecoverableDrafts()
        _events.tryEmit(StudioEvent.ShowMessage("Gravação descartada"))
        _events.tryEmit(StudioEvent.DraftDiscarded)
    }

    private fun RecoverableDraftInfo.toPendingDraft() = PendingDraft(
        filePath = filePath,
        resolutionLabel = resolutionLabel,
        isLandscape = isLandscape,
        durationMs = durationMs,
        micUsed = micUsed,
        scriptTitle = scriptTitle,
        defaultTitle = defaultTitle
    )

    fun observeVideo(id: Long) = repository.observeVideo(id)

    fun updateVideoMetadata(video: RecordedVideoEntity, newTitle: String, newNotes: String) {
        viewModelScope.launch {
            repository.updateVideoRecord(
                video.copy(
                    title = newTitle.trim().ifBlank { video.title },
                    notes = newNotes.trim()
                )
            )
            _events.emit(StudioEvent.ShowMessage("Informações atualizadas"))
        }
    }

    fun deleteSavedVideo(video: RecordedVideoEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            galleryStorageManager.deleteSavedVideo(
                mediaUri = video.mediaUri,
                filePath = video.filePath,
                thumbnailPath = video.thumbnailPath
            )
            repository.deleteVideoRecord(video.id)
            _events.emit(StudioEvent.ShowMessage("Vídeo excluído"))
            onDone()
        }
    }

    fun emitMessage(msg: String) {
        _events.tryEmit(StudioEvent.ShowMessage(msg))
    }

    private fun buildQualityOptions(qualities: List<Quality>): List<CameraQualityOption> {
        val list = mutableListOf<CameraQualityOption>()
        if (qualities.contains(Quality.UHD)) {
            list.add(
                CameraQualityOption(
                    code = "UHD",
                    shortLabel = "4K",
                    title = "4K Ultra HD",
                    subtitle = "3840 × 2160 • Máxima definição",
                    quality = Quality.UHD
                )
            )
        }
        if (qualities.contains(Quality.FHD)) {
            list.add(
                CameraQualityOption(
                    code = "FHD",
                    shortLabel = "1080p",
                    title = "Full HD 1080p",
                    subtitle = "1920 × 1080 • Equilíbrio ideal",
                    quality = Quality.FHD
                )
            )
        }
        if (qualities.contains(Quality.HD)) {
            list.add(
                CameraQualityOption(
                    code = "HD",
                    shortLabel = "720p",
                    title = "HD 720p",
                    subtitle = "1280 × 720 • Arquivos mais leves",
                    quality = Quality.HD
                )
            )
        }
        if (qualities.contains(Quality.SD)) {
            list.add(
                CameraQualityOption(
                    code = "SD",
                    shortLabel = "480p",
                    title = "SD 480p",
                    subtitle = "720 × 480 • Econômico",
                    quality = Quality.SD
                )
            )
        }
        return list
    }

    private fun defaultQualityFallback(): List<CameraQualityOption> = listOf(
        CameraQualityOption(
            code = "FHD",
            shortLabel = "1080p",
            title = "Full HD 1080p",
            subtitle = "1920 × 1080 • Equilíbrio ideal",
            quality = Quality.FHD
        ),
        CameraQualityOption(
            code = "HD",
            shortLabel = "720p",
            title = "HD 720p",
            subtitle = "1280 × 720 • Arquivos mais leves",
            quality = Quality.HD
        )
    )

    class Factory(
        private val application: Application,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioViewModel(application, container) as T
        }
    }
}
