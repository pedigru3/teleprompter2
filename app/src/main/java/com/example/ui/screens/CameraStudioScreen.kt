package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.hardware.display.DisplayManager
import android.media.MediaRecorder
import android.view.Display
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.preferences.AntiBandingMode
import com.example.data.preferences.OrientationMode
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import com.example.media.FormatUtils
import com.example.ui.components.FloatingTeleprompter
import com.example.ui.components.MicPickerSheet
import com.example.ui.components.QualityPickerSheet
import com.example.ui.components.TeleprompterSettingsSheet
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TallyRed
import com.example.ui.viewmodel.StudioViewModel
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalCamera2Interop::class)
@Composable
fun CameraStudioScreen(
    viewModel: StudioViewModel,
    isRecordingActive: Boolean,
    onRecordingStateChanged: (Boolean) -> Unit,
    onEditScript: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val view = LocalView.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scripts by viewModel.scripts.collectAsStateWithLifecycle()
    val activeScript by viewModel.activeScript.collectAsStateWithLifecycle()
    val supportedQualities by viewModel.supportedQualities.collectAsStateWithLifecycle()
    val selectedQuality by viewModel.selectedQuality.collectAsStateWithLifecycle()
    val has4kSupport by viewModel.has4kSupport.collectAsStateWithLifecycle()
    val availableMics by viewModel.availableMics.collectAsStateWithLifecycle()
    val selectedMicId by viewModel.selectedMicId.collectAsStateWithLifecycle()
    val activeMicLabel by viewModel.activeMicLabel.collectAsStateWithLifecycle()
    val micLevel by viewModel.micLevel.collectAsStateWithLifecycle()

    // Permissions state
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true || hasCameraPermission
        hasAudioPermission = grants[Manifest.permission.RECORD_AUDIO] == true || hasAudioPermission
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.audioInputManager.refreshDevices()
            viewModel.selectMic(selectedMicId)
        } else {
            viewModel.emitMessage("Permissão Bluetooth necessária para usar microfone sem fio.")
        }
    }

    val studioAudioRecorder = viewModel.studioAudioRecorder
    val isMuxingAudio by viewModel.isMuxingAudio.collectAsStateWithLifecycle()
    val recoverableDrafts by viewModel.recoverableDrafts.collectAsStateWithLifecycle()

    // Apply Activity orientation based on user choice
    val activity = remember(context) { context.findActivity() }
    LaunchedEffect(settings.orientationMode) {
        activity?.requestedOrientation = when (settings.orientationMode) {
            OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Hide Android system bars (Back / Home / Recents) during active recording so
    // thumbs pressing Pause/Stop in landscape NEVER accidentally exit the app!
    LaunchedEffect(isRecordingActive) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (isRecordingActive) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.let { win ->
                WindowCompat.getInsetsController(win, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            viewModel.audioInputManager.stopLevelMeter()
        }
    }

    // Studio UI states
    var isFrontCamera by remember { mutableStateOf(true) }
    var isTorchOn by remember { mutableStateOf(false) }
    var showTeleprompter by remember { mutableStateOf(true) }
    var isPrompterScrolling by remember { mutableStateOf(false) }
    var prompterResetTrigger by remember { mutableIntStateOf(0) }
    var isMicMuted by remember { mutableStateOf(false) }

    var showPrompterSheet by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showMicSheet by remember { mutableStateOf(false) }
    var showStopConfirmDialog by remember { mutableStateOf(false) }

    // CameraX handles
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var cameraUnavailableError by remember { mutableStateOf<String?>(null) }
    var cameraBindRetryKey by remember { mutableIntStateOf(0) }
    var requestedQualityCode by remember { mutableStateOf(settings.preferredQuality) }

    var isRecordingPaused by remember { mutableStateOf(false) }
    var recordingDurationMs by remember { mutableLongStateOf(0L) }
    var countdownValue by remember { mutableIntStateOf(0) }
    var pendingDraftPath by remember { mutableStateOf("") }
    var recordingUsedAudio by remember { mutableStateOf(false) }

    // Camera exposure, focus/AE lock & anti-banding states
    var isAeAfLocked by remember { mutableStateOf(false) }
    var focusIndicatorOffset by remember { mutableStateOf<Offset?>(null) }
    var focusIndicatorToken by remember { mutableIntStateOf(0) }
    var exposureIndex by remember { mutableIntStateOf(0) }

    val exposureState = boundCamera?.cameraInfo?.exposureState
    val exposureSupported = exposureState?.isExposureCompensationSupported == true
    val exposureMin = exposureState?.exposureCompensationRange?.lower ?: 0
    val exposureMax = exposureState?.exposureCompensationRange?.upper ?: 0
    val exposureStep = exposureState?.exposureCompensationStep?.toFloat() ?: 0f

    fun applyCamera2Options(
        cam: Camera,
        antiBanding: AntiBandingMode,
        locked: Boolean
    ) {
        runCatching {
            val availableModes = Camera2CameraInfo.from(cam.cameraInfo)
                .getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_AVAILABLE_ANTIBANDING_MODES)
                ?.toSet()
                .orEmpty()

            val desiredMode = when (antiBanding) {
                AntiBandingMode.AUTO -> CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_AUTO
                AntiBandingMode.HZ_60 -> CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_60HZ
                AntiBandingMode.HZ_50 -> CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_50HZ
                AntiBandingMode.OFF -> CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_OFF
            }
            val effectiveMode = when {
                availableModes.isEmpty() || desiredMode in availableModes -> desiredMode
                CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_AUTO in availableModes ->
                    CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_AUTO
                else -> availableModes.first()
            }

            val options = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_ANTIBANDING_MODE,
                    effectiveMode
                )
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, locked)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, locked)
                .build()

            Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(options)
        }
    }

    fun triggerFocusAndMeter(offset: Offset, lock: Boolean) {
        val cam = boundCamera ?: return
        val pv = previewView ?: return
        focusIndicatorOffset = offset
        focusIndicatorToken++
        runCatching {
            val point = pv.meteringPointFactory.createPoint(offset.x, offset.y)
            val builder = FocusMeteringAction.Builder(
                point,
                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
            )
            if (lock) {
                builder.disableAutoCancel()
            } else {
                builder.setAutoCancelDuration(3, TimeUnit.SECONDS)
            }
            cam.cameraControl.startFocusAndMetering(builder.build())
        }
        isAeAfLocked = lock
        applyCamera2Options(cam, settings.antiBandingMode, lock)
    }

    fun toggleAeAfLock(centerX: Float, centerY: Float) {
        val cam = boundCamera ?: return
        if (isAeAfLocked) {
            isAeAfLocked = false
            runCatching { cam.cameraControl.cancelFocusAndMetering() }
            applyCamera2Options(cam, settings.antiBandingMode, false)
            viewModel.emitMessage("Foco e luz no automático")
        } else {
            val pv = previewView
            val lockOffset = if (pv != null && pv.width > 0 && pv.height > 0) {
                focusIndicatorOffset ?: Offset(pv.width / 2f, pv.height / 2f)
            } else {
                Offset(centerX, centerY)
            }
            triggerFocusAndMeter(lockOffset, lock = true)
            viewModel.emitMessage("Foco e luz travados (AE/AF)")
        }
    }

    LaunchedEffect(boundCamera) {
        isAeAfLocked = false
        exposureIndex = 0
        focusIndicatorOffset = null
    }

    LaunchedEffect(boundCamera, settings.antiBandingMode, isAeAfLocked) {
        val cam = boundCamera ?: return@LaunchedEffect
        applyCamera2Options(cam, settings.antiBandingMode, isAeAfLocked)
    }

    LaunchedEffect(focusIndicatorToken, isAeAfLocked) {
        if (focusIndicatorOffset != null) {
            delay(if (isAeAfLocked) 2800L else 1900L)
            focusIndicatorOffset = null
        }
    }

    // Guard accidental Back button presses during recording or finalizing
    BackHandler(enabled = isRecordingActive || isMuxingAudio) {
        if (isRecordingActive) {
            showStopConfirmDialog = true
        }
    }

    // Keep local bind key synced only when user explicitly changes quality
    LaunchedEffect(selectedQuality.code) {
        requestedQualityCode = selectedQuality.code
    }

    // Refresh any unsaved/recovered drafts whenever Studio becomes idle
    LaunchedEffect(isRecordingActive, isMuxingAudio) {
        if (!isRecordingActive && !isMuxingAudio) {
            viewModel.refreshRecoverableDrafts()
        }
    }

    // Pre-recording VU meter (restarts cleanly whenever user changes mic selection)
    LaunchedEffect(hasAudioPermission, isRecordingActive, isMicMuted, selectedMicId, isMuxingAudio) {
        if (hasAudioPermission && !isRecordingActive && !isMicMuted && !isMuxingAudio) {
            viewModel.audioInputManager.startLevelMeter(this, true)
        } else if (!isRecordingActive) {
            viewModel.audioInputManager.stopLevelMeter()
        }
    }

    // Bind CameraX whenever lens, permission, quality, previewView, or retry key changes
    LaunchedEffect(hasCameraPermission, isFrontCamera, requestedQualityCode, previewView, cameraBindRetryKey) {
        val targetView = previewView ?: return@LaunchedEffect
        if (!hasCameraPermission || isRecordingActive) return@LaunchedEffect

        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                val preferredSelector = CameraSelector.Builder()
                    .requireLensFacing(
                        if (isFrontCamera) CameraSelector.LENS_FACING_FRONT
                        else CameraSelector.LENS_FACING_BACK
                    )
                    .build()
                val alternateSelector = CameraSelector.Builder()
                    .requireLensFacing(
                        if (isFrontCamera) CameraSelector.LENS_FACING_BACK
                        else CameraSelector.LENS_FACING_FRONT
                    )
                    .build()

                val candidates = buildList {
                    if (runCatching { cameraProvider.hasCamera(preferredSelector) }.getOrDefault(false)) {
                        add(preferredSelector to isFrontCamera)
                    }
                    if (runCatching { cameraProvider.hasCamera(alternateSelector) }.getOrDefault(false)) {
                        add(alternateSelector to !isFrontCamera)
                    }
                }

                if (candidates.isEmpty()) {
                    cameraUnavailableError = context.getString(R.string.perm_camera_missing)
                    boundCamera = null
                    videoCapture = null
                    return@addListener
                }

                var boundOk = false
                var lastError: Throwable? = null

                for ((selector, usingFront) in candidates) {
                    val info = runCatching { cameraProvider.getCameraInfo(selector) }.getOrNull()

                    // Step 1: Check BOTH CamcorderProfile AND CodecCapabilities across all DynamicRanges!
                    val profileCaps = info?.let {
                        runCatching {
                            Recorder.getVideoCapabilities(
                                it,
                                Recorder.VIDEO_CAPABILITIES_SOURCE_CAMCORDER_PROFILE
                            )
                        }.getOrNull()
                    }
                    val codecCaps = info?.let {
                        runCatching {
                            Recorder.getVideoCapabilities(
                                it,
                                Recorder.VIDEO_CAPABILITIES_SOURCE_CODEC_CAPABILITIES
                            )
                        }.getOrNull()
                    }

                    val profileQualities = buildSet {
                        profileCaps?.supportedDynamicRanges?.forEach { dr ->
                            addAll(profileCaps.getSupportedQualities(dr))
                        }
                        if (isEmpty() && profileCaps != null) {
                            addAll(profileCaps.getSupportedQualities(DynamicRange.SDR))
                        }
                    }

                    val codecQualities = buildSet {
                        codecCaps?.supportedDynamicRanges?.forEach { dr ->
                            addAll(codecCaps.getSupportedQualities(dr))
                        }
                        if (isEmpty() && codecCaps != null) {
                            addAll(codecCaps.getSupportedQualities(DynamicRange.SDR))
                        }
                    }

                    // Also inspect raw Camera2 StreamConfigurationMap sizes to detect real 4K front sensor support
                    val hasRaw4kOutput = info?.let {
                        runCatching {
                            val map = Camera2CameraInfo.from(it)
                                .getCameraCharacteristic(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                            map?.getOutputSizes(MediaRecorder::class.java)
                                ?.any { sz -> (sz.width >= 3840 && sz.height >= 2160) || (sz.width >= 2160 && sz.height >= 3840) }
                                ?: false
                        }.getOrDefault(false)
                    } ?: false

                    val allSupported = buildSet {
                        addAll(profileQualities)
                        addAll(codecQualities)
                        if (hasRaw4kOutput) add(Quality.UHD)
                    }.toList()

                    if (allSupported.isNotEmpty()) {
                        viewModel.updateSupportedQualities(allSupported)
                    }

                    val desiredQuality = when (requestedQualityCode) {
                        "UHD" -> Quality.UHD
                        "FHD" -> Quality.FHD
                        "HD" -> Quality.HD
                        "SD" -> Quality.SD
                        else -> Quality.FHD
                    }
                    val chosenQuality = when {
                        allSupported.contains(desiredQuality) -> desiredQuality
                        allSupported.contains(Quality.FHD) -> Quality.FHD
                        allSupported.contains(Quality.HD) -> Quality.HD
                        allSupported.contains(Quality.SD) -> Quality.SD
                        allSupported.isNotEmpty() -> allSupported.first()
                        else -> Quality.SD
                    }

                    // Use CODEC_CAPABILITIES source when chosen quality is missing from OEM CamcorderProfile!
                    val preferCodecSource = chosenQuality !in profileQualities &&
                        (chosenQuality in codecQualities || (chosenQuality == Quality.UHD && hasRaw4kOutput))

                    val capabilitySources = if (preferCodecSource) {
                        listOf(
                            Recorder.VIDEO_CAPABILITIES_SOURCE_CODEC_CAPABILITIES,
                            Recorder.VIDEO_CAPABILITIES_SOURCE_CAMCORDER_PROFILE
                        )
                    } else {
                        listOf(
                            Recorder.VIDEO_CAPABILITIES_SOURCE_CAMCORDER_PROFILE,
                            Recorder.VIDEO_CAPABILITIES_SOURCE_CODEC_CAPABILITIES
                        )
                    }

                    val qualitySelectors = listOf(
                        QualitySelector.from(
                            chosenQuality,
                            FallbackStrategy.lowerQualityOrHigherThan(chosenQuality)
                        ),
                        QualitySelector.from(
                            Quality.LOWEST,
                            FallbackStrategy.higherQualityOrLowerThan(Quality.LOWEST)
                        )
                    )

                    val displayRotation = runCatching {
                        val dm = context.getSystemService(DisplayManager::class.java)
                        dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                            ?: view.display?.rotation
                            ?: Surface.ROTATION_0
                    }.getOrDefault(Surface.ROTATION_0)

                    val previewResolutionSelector = ResolutionSelector.Builder()
                        .setAspectRatioStrategy(
                            if (chosenQuality == Quality.SD) {
                                AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
                            } else {
                                AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
                            }
                        )
                        .build()

                    val aspectCandidates: List<Int?> = if (chosenQuality == Quality.SD) {
                        listOf(null)
                    } else {
                        listOf(AspectRatio.RATIO_16_9, null)
                    }

                    // Step 2: Try Preview + VideoCapture cleanly across sources, aspect ratios, and fallback qualities
                    for (capSource in capabilitySources) {
                        for (qs in qualitySelectors) {
                            for (aspect in aspectCandidates) {
                                val attempt = runCatching {
                                    cameraProvider.unbindAll()
                                    val preview = Preview.Builder()
                                        .setResolutionSelector(previewResolutionSelector)
                                        .setTargetRotation(displayRotation)
                                        .build()
                                        .also {
                                            it.surfaceProvider = targetView.surfaceProvider
                                        }
                                    val recorderBuilder = Recorder.Builder()
                                        .setVideoCapabilitiesSource(capSource)
                                        .setQualitySelector(qs)
                                    if (aspect != null) {
                                        recorderBuilder.setAspectRatio(aspect)
                                    }
                                    val capture = VideoCapture.Builder(recorderBuilder.build())
                                        .setTargetRotation(displayRotation)
                                        .build()
                                    val cam = cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        selector,
                                        preview,
                                        capture
                                    )
                                    Triple(cam, capture, usingFront)
                                }
                                if (attempt.isSuccess) {
                                    val (cam, capture, actualFront) = attempt.getOrThrow()
                                    boundCamera = cam
                                    videoCapture = capture
                                    if (actualFront != isFrontCamera) isFrontCamera = actualFront
                                    cameraUnavailableError = null
                                    if (cam.cameraInfo.hasFlashUnit()) {
                                        cam.cameraControl.enableTorch(isTorchOn && !actualFront)
                                    } else {
                                        isTorchOn = false
                                    }
                                    boundOk = true
                                    break
                                } else {
                                    lastError = attempt.exceptionOrNull()
                                }
                            }
                            if (boundOk) break
                        }
                        if (boundOk) break
                    }
                    if (boundOk) break

                    // Step 3: Fallback to Preview only if VideoCapture isn't supported on virtual HAL
                    val previewOnly = runCatching {
                        cameraProvider.unbindAll()
                        val preview = Preview.Builder()
                            .setResolutionSelector(previewResolutionSelector)
                            .setTargetRotation(displayRotation)
                            .build()
                            .also {
                                it.surfaceProvider = targetView.surfaceProvider
                            }
                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview) to usingFront
                    }
                    if (previewOnly.isSuccess) {
                        val (cam, actualFront) = previewOnly.getOrThrow()
                        boundCamera = cam
                        videoCapture = null
                        if (actualFront != isFrontCamera) isFrontCamera = actualFront
                        cameraUnavailableError = null
                        boundOk = true
                        viewModel.emitMessage("Prévia ativa (gravação limitada neste emulador).")
                        break
                    } else {
                        lastError = previewOnly.exceptionOrNull()
                    }
                }

                if (!boundOk) {
                    cameraUnavailableError = lastError?.localizedMessage?.take(140)
                        ?: context.getString(R.string.perm_camera_missing)
                }
            }.onFailure { err ->
                cameraUnavailableError = err.localizedMessage?.take(140)
                    ?: context.getString(R.string.perm_camera_missing)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun getDisplayRotation(): Int {
        val dm = context.getSystemService(DisplayManager::class.java)
        return dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
            ?: view.display?.rotation
            ?: Surface.ROTATION_0
    }

    @SuppressLint("MissingPermission")
    fun beginActualRecording(isLandscapeNow: Boolean) {
        val capture = videoCapture ?: run {
            viewModel.emitMessage("Câmera indisponível para gravar neste dispositivo.")
            return
        }
        if (isMuxingAudio) return

        viewModel.viewModelScope.launch {
            // Fully release pre-recording VU meter AudioRecord before claiming mic for recording
            viewModel.audioInputManager.stopLevelMeterAndAwait()

            val stamp = System.currentTimeMillis()
            val videoDraftFile = viewModel.galleryStorageManager.createRawVideoFile(stamp)
            pendingDraftPath = videoDraftFile.absolutePath
            capture.targetRotation = getDisplayRotation()

            val useAudio = hasAudioPermission && !isMicMuted
            recordingUsedAudio = useAudio
            val micUsedAtStart = if (!useAudio) "Sem áudio" else activeMicLabel

            val audioDraftFile = if (useAudio) {
                viewModel.galleryStorageManager.createRawAudioFile(stamp)
            } else {
                null
            }
            viewModel.registerActiveRecordingFiles(
                videoPath = videoDraftFile.absolutePath,
                audioPath = audioDraftFile?.absolutePath.orEmpty()
            )

            // Run audio recorder strictly on viewModelScope so leaving/rotating NEVER kills it
            if (useAudio && audioDraftFile != null) {
                val preferredDevice = viewModel.audioInputManager.resolvePreferredAudioDevice()
                val isBt = viewModel.audioInputManager.isSelectedMicBluetooth()
                if (isBt && viewModel.audioInputManager.hasBluetoothPermissionNeeded(context)) {
                    viewModel.emitMessage("Permissão Bluetooth necessária para microfone sem fio.")
                }
                studioAudioRecorder.start(
                    scope = viewModel.viewModelScope,
                    targetFile = audioDraftFile,
                    preferredDevice = preferredDevice,
                    useCommunicationSource = isBt,
                    onAmplitude = { level ->
                        viewModel.audioInputManager.updateLiveLevel(level)
                    }
                )
            }

            val outputOptions = FileOutputOptions.Builder(videoDraftFile).build()
            val pendingRecording = capture.output.prepareRecording(context, outputOptions)

            runCatching {
                activeRecording = pendingRecording.start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> {
                            onRecordingStateChanged(true)
                            isRecordingPaused = false
                            recordingDurationMs = 0L
                            if (settings.autoScrollOnRecord && showTeleprompter) {
                                isPrompterScrolling = true
                            }
                        }
                        is VideoRecordEvent.Status -> {
                            val nanos = event.recordingStats.recordedDurationNanos
                            recordingDurationMs = nanos / 1_000_000L
                        }
                        is VideoRecordEvent.Pause -> {
                            isRecordingPaused = true
                            isPrompterScrolling = false
                            studioAudioRecorder.pause()
                        }
                        is VideoRecordEvent.Resume -> {
                            isRecordingPaused = false
                            studioAudioRecorder.resume()
                            if (settings.autoScrollOnRecord && showTeleprompter) {
                                isPrompterScrolling = true
                            }
                        }
                        is VideoRecordEvent.Finalize -> {
                            val durationSnapshot = recordingDurationMs
                            val rawVideoPath = pendingDraftPath
                            val hadAudio = recordingUsedAudio
                            val errorMsg = if (event.hasError()) {
                                event.cause?.localizedMessage ?: "Código ${event.error}"
                            } else {
                                null
                            }

                            activeRecording = null
                            isRecordingPaused = false
                            isPrompterScrolling = false
                            onRecordingStateChanged(false)

                            // NEVER delete rawVideoPath even when event.hasError() is true!
                            // Many long recordings finalize with ERROR_SOURCE_INACTIVE on accidental exit
                            // while the recorded MP4 file on disk is 100% intact and playable.
                            viewModel.finalizeRecordingSafely(
                                rawVideoPath = rawVideoPath,
                                hadAudio = hadAudio,
                                isLandscape = isLandscapeNow,
                                durationMs = durationSnapshot,
                                micUsed = micUsedAtStart,
                                finalizeErrorMessage = errorMsg
                            )
                        }
                    }
                }
            }.onFailure { err ->
                studioAudioRecorder.stopImmediate()
                viewModel.registerActiveRecordingFiles("", "")
                viewModel.galleryStorageManager.deleteDraft(videoDraftFile.absolutePath)
                viewModel.emitMessage(
                    err.localizedMessage?.take(80) ?: context.getString(R.string.studio_error_recording)
                )
            }
        }
    }

    fun startRecordingWithOptionalCountdown(isLandscapeNow: Boolean) {
        if (isRecordingActive || countdownValue > 0 || isMuxingAudio) return
        val secs = settings.countdownSeconds
        if (secs <= 0) {
            beginActualRecording(isLandscapeNow)
        } else {
            coroutineScope.launch {
                for (i in secs downTo 1) {
                    countdownValue = i
                    delay(1000L)
                }
                countdownValue = 0
                beginActualRecording(isLandscapeNow)
            }
        }
    }

    fun stopRecording() {
        countdownValue = 0
        activeRecording?.stop()
    }

    // Main UI container
    if (!hasCameraPermission) {
        PermissionRequestView(
            modifier = modifier,
            onRequestPermissions = {
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                )
            }
        )
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val isLandscapeLayout = maxWidth > maxHeight
        val density = LocalDensity.current
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }

        // Camera Viewfinder (FIT_CENTER shows 100% of the recorded frame with zero cropping)
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FIT_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    previewView = this
                }
            },
            update = { view ->
                if (view.scaleType != PreviewView.ScaleType.FIT_CENTER) {
                    view.scaleType = PreviewView.ScaleType.FIT_CENTER
                }
            }
        )

        // Tap-to-focus/meter & long-press-to-lock AE/AF gesture surface (below prompter & controls)
        if (cameraUnavailableError == null && boundCamera != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(boundCamera, isAeAfLocked, settings.antiBandingMode) {
                        detectTapGestures(
                            onTap = { tapOffset ->
                                triggerFocusAndMeter(tapOffset, lock = false)
                            },
                            onLongPress = { pressOffset ->
                                triggerFocusAndMeter(pressOffset, lock = true)
                                viewModel.emitMessage("Foco e luz travados (AE/AF)")
                            }
                        )
                    }
            )
        }

        // Animated Focus / Exposure Reticle
        focusIndicatorOffset?.let { pos ->
            val reticleSizePx = with(density) { 68.dp.roundToPx() }
            val ringColor = if (isAeAfLocked) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.secondary
            }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (pos.x - reticleSizePx / 2f).roundToInt(),
                            (pos.y - reticleSizePx / 2f).roundToInt()
                        )
                    }
                    .size(68.dp)
                    .border(2.dp, ringColor, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.TopEnd
            ) {
                if (isAeAfLocked) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .offset(x = 6.dp, y = (-6).dp)
                            .size(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "AE/AF travado",
                                tint = Color.Black,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        if (cameraUnavailableError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF1A2232), StudioObsidian)
                        )
                    ),
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .padding(horizontal = 24.dp, vertical = 140.dp)
                        .widthIn(max = 360.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VideocamOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "Prévia da câmera indisponível",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = cameraUnavailableError ?: stringResource(R.string.perm_camera_missing),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                cameraUnavailableError = null
                                cameraBindRetryKey++
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("retry_camera_button")
                        ) {
                            Text("Tentar novamente", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Subtle Composition Grid (Rule of Thirds)
        if (settings.showGrid) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 1.dp.toPx()
                val lineColor = Color.White.copy(alpha = 0.24f)
                drawLine(lineColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), stroke)
                drawLine(lineColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), stroke)
                drawLine(lineColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), stroke)
                drawLine(lineColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), stroke)
            }
        }

        // Top & Bottom subtle vignette scrims for crisp HUD contrast
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                    )
                )
        )
        if (!isLandscapeLayout) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )
        }

        // Floating, freely draggable & resizable Teleprompter Overlay
        if (showTeleprompter) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                FloatingTeleprompter(
                    scriptTitle = activeScript?.title.orEmpty(),
                    scriptText = activeScript?.content.orEmpty(),
                    settings = settings,
                    containerWidthPx = if (isLandscapeLayout) containerWidthPx * 0.84f else containerWidthPx,
                    containerHeightPx = containerHeightPx,
                    isScrolling = isPrompterScrolling,
                    isRecording = isRecordingActive,
                    resetTrigger = prompterResetTrigger,
                    onToggleScroll = { isPrompterScrolling = !isPrompterScrolling },
                    onResetScroll = { prompterResetTrigger++ },
                    onOpenSettings = { showPrompterSheet = true },
                    onPositionChanged = { x, y ->
                        viewModel.updateSettings {
                            it.copy(prompterOffsetXFraction = x, prompterOffsetYFraction = y)
                        }
                    },
                    onSizeChanged = { w, h ->
                        viewModel.updateSettings {
                            it.copy(prompterWidthFraction = w, prompterHeightFraction = h)
                        }
                    },
                    onCenterClicked = { viewModel.resetPrompterPosition() }
                )
            }
        }

        // Countdown Overlay
        AnimatedVisibility(
            visible = countdownValue > 0,
            enter = fadeIn() + scaleIn(initialScale = 0.6f),
            exit = fadeOut() + scaleOut(targetScale = 1.4f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.size(124.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = countdownValue.toString(),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 54.sp),
                        color = Color.White
                    )
                }
            }
        }

        // Top Studio Status & Quick Pills Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .padding(end = if (isLandscapeLayout) 96.dp else 0.dp)
                .align(Alignment.TopStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (isRecordingActive) {
                // Pulsing Tally Indicator + Timecode
                RecordingTallyPill(
                    durationMs = recordingDurationMs,
                    isPaused = isRecordingPaused
                )
            } else {
                // Quality Resolution Pill (4K / 1080p / 720p)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(
                            1.dp,
                            if (selectedQuality.code == "UHD") {
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.8f)
                            } else {
                                Color.White.copy(alpha = 0.24f)
                            }
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { showQualitySheet = true }
                            .testTag("quality_picker_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = selectedQuality.shortLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selectedQuality.code == "UHD") {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    Color.White
                                }
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isLandscapeLayout) "16:9" else "9:16",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                    }

                    // Orientation Switcher Pill (Vertical / Horizontal / Auto)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                val next = when (settings.orientationMode) {
                                    OrientationMode.PORTRAIT -> OrientationMode.LANDSCAPE
                                    OrientationMode.LANDSCAPE -> OrientationMode.AUTO
                                    OrientationMode.AUTO -> OrientationMode.PORTRAIT
                                }
                                viewModel.selectOrientation(next)
                            }
                            .testTag("orientation_toggle_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = when (settings.orientationMode) {
                                    OrientationMode.PORTRAIT -> Icons.Default.StayCurrentPortrait
                                    OrientationMode.LANDSCAPE -> Icons.Default.StayCurrentLandscape
                                    OrientationMode.AUTO -> Icons.Default.ScreenRotation
                                },
                                contentDescription = "Orientação da gravação",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = settings.orientationMode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Right HUD Controls: Mic pill + VU meter + Grid + Flash
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Mic Status + Live VU Level Pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isMicMuted) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    } else {
                        Color.Black.copy(alpha = 0.56f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isMicMuted) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.24f)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable {
                            if (!hasAudioPermission) {
                                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            } else {
                                showMicSheet = true
                            }
                        }
                        .testTag("mic_picker_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (isMicMuted || !hasAudioPermission) {
                                Icons.Default.MicOff
                            } else {
                                Icons.Default.Mic
                            },
                            contentDescription = stringResource(R.string.studio_mic_title),
                            tint = if (isMicMuted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        MiniVuMeter(
                            level = if (isMicMuted || !hasAudioPermission) 0f else micLevel
                        )
                    }
                }

                // AE/AF Focus & Exposure Lock button (available idle AND during recording!)
                if (boundCamera != null) {
                    IconButton(
                        onClick = {
                            toggleAeAfLock(containerWidthPx / 2f, containerHeightPx / 2f)
                        },
                        modifier = Modifier.testTag("ae_af_lock_button")
                    ) {
                        Icon(
                            imageVector = if (isAeAfLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = if (isAeAfLocked) {
                                "Destravar foco e luz"
                            } else {
                                "Travar foco e luz"
                            },
                            tint = if (isAeAfLocked) MaterialTheme.colorScheme.tertiary else Color.White
                        )
                    }
                }

                if (!isRecordingActive) {
                    IconButton(
                        onClick = { viewModel.updateSettings { it.copy(showGrid = !it.showGrid) } },
                        modifier = Modifier.testTag("grid_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (settings.showGrid) Icons.Default.GridOn else Icons.Default.GridOff,
                            contentDescription = stringResource(R.string.studio_grid),
                            tint = if (settings.showGrid) MaterialTheme.colorScheme.secondary else Color.White
                        )
                    }

                    if (!isFrontCamera && boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                        IconButton(
                            onClick = {
                                val next = !isTorchOn
                                isTorchOn = next
                                boundCamera?.cameraControl?.enableTorch(next)
                            },
                            modifier = Modifier.testTag("flash_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = stringResource(R.string.studio_flash),
                                tint = if (isTorchOn) MaterialTheme.colorScheme.tertiary else Color.White
                            )
                        }
                    }
                }
            }
        }

        // Subtle status pill when Focus & Exposure (AE/AF) are locked
        if (isAeAfLocked && !isMuxingAudio) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(top = 60.dp, start = 14.dp)
                    .clickable { toggleAeAfLock(containerWidthPx / 2f, containerHeightPx / 2f) }
                    .testTag("ae_af_locked_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "AE/AF travado • ${settings.antiBandingMode.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        // Studio Shutter & Utility Controls (Bottom in Portrait, Safe Right Rail in Landscape)
        if (isLandscapeLayout) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .align(Alignment.CenterEnd)
                    .background(Color.Black.copy(alpha = 0.56f))
                    // Push controls FAR clear of Android 3-button nav bar and display cutout!
                    .displayCutoutPadding()
                    .navigationBarsPadding()
                    .padding(start = 18.dp, end = 24.dp, top = 28.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top safe slot: Pause/Resume when recording (FAR from Android Back/Home!)
                if (isRecordingActive) {
                    ControlCircleIcon(
                        icon = if (isRecordingPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = if (isRecordingPaused) "Retomar" else "Pausar",
                        highlighted = isRecordingPaused,
                        onClick = {
                            if (isRecordingPaused) activeRecording?.resume() else activeRecording?.pause()
                        },
                        tag = "pause_resume_record_button"
                    )
                } else {
                    ControlCircleIcon(
                        icon = Icons.Default.Cameraswitch,
                        contentDescription = stringResource(R.string.studio_switch_camera),
                        highlighted = false,
                        onClick = {
                            isFrontCamera = !isFrontCamera
                            isTorchOn = false
                        },
                        tag = "switch_camera_button"
                    )
                }

                // Center slot: Big Stop/Record Shutter
                ShutterButton(
                    isRecording = isRecordingActive,
                    isCountingDown = countdownValue > 0,
                    onClick = {
                        if (isRecordingActive) {
                            stopRecording()
                        } else if (countdownValue > 0) {
                            countdownValue = 0
                        } else {
                            startRecordingWithOptionalCountdown(isLandscapeNow = true)
                        }
                    }
                )

                // Bottom safe slot: Toggle Teleprompter Visibility
                ControlCircleIcon(
                    icon = if (showTeleprompter) Icons.Default.Subtitles else Icons.Default.SubtitlesOff,
                    contentDescription = if (showTeleprompter) {
                        stringResource(R.string.prompter_toggle_hide)
                    } else {
                        stringResource(R.string.prompter_toggle_show)
                    },
                    highlighted = showTeleprompter,
                    onClick = { showTeleprompter = !showTeleprompter },
                    tag = "toggle_prompter_button"
                )
            }
        } else {
            // Portrait Bottom Studio Deck
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isRecordingActive) 34.dp else 18.dp, start = 20.dp, end = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Active Mic & Speed indicator line (visible both idle and recording)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val statusText = when {
                        isMuxingAudio -> "Sincronizando áudio..."
                        isRecordingActive && !isMicMuted && hasAudioPermission ->
                            "Gravando áudio: $activeMicLabel"
                        isRecordingActive -> "Gravando sem áudio"
                        else -> "$activeMicLabel • ${String.format("%.1fx", settings.prompterSpeed)}"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isRecordingActive && !isMicMuted && hasAudioPermission) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            Color.White.copy(alpha = 0.72f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Toggle Teleprompter Visibility
                    ControlCircleIcon(
                        icon = if (showTeleprompter) Icons.Default.Subtitles else Icons.Default.SubtitlesOff,
                        contentDescription = if (showTeleprompter) {
                            stringResource(R.string.prompter_toggle_hide)
                        } else {
                            stringResource(R.string.prompter_toggle_show)
                        },
                        highlighted = showTeleprompter,
                        onClick = { showTeleprompter = !showTeleprompter },
                        tag = "toggle_prompter_button"
                    )

                    // Center Shutter Record / Stop Button
                    ShutterButton(
                        isRecording = isRecordingActive,
                        isCountingDown = countdownValue > 0,
                        onClick = {
                            if (isRecordingActive) {
                                stopRecording()
                            } else if (countdownValue > 0) {
                                countdownValue = 0
                            } else {
                                startRecordingWithOptionalCountdown(isLandscapeNow = false)
                            }
                        }
                    )

                    // Right Action: Pause/Resume while recording OR Switch Camera while idle
                    if (isRecordingActive) {
                        ControlCircleIcon(
                            icon = if (isRecordingPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (isRecordingPaused) "Retomar" else "Pausar",
                            highlighted = isRecordingPaused,
                            onClick = {
                                if (isRecordingPaused) activeRecording?.resume() else activeRecording?.pause()
                            },
                            tag = "pause_resume_record_button"
                        )
                    } else {
                        ControlCircleIcon(
                            icon = Icons.Default.Cameraswitch,
                            contentDescription = stringResource(R.string.studio_switch_camera),
                            highlighted = false,
                            onClick = {
                                isFrontCamera = !isFrontCamera
                                isTorchOn = false
                            },
                            tag = "switch_camera_button"
                        )
                    }
                }

                // Quick Teleprompter Tune Bar when idle
                if (!isRecordingActive && showTeleprompter) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.52f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .clickable { showPrompterSheet = true }
                            .testTag("quick_tune_bar")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Ajustar teleprompter",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                            Text(
                                text = "• ${settings.fontSizeSp.toInt()}pt",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }
        }

        // Recovery Banner if any unsaved/interrupted recording exists safely in storage
        if (!isRecordingActive && !isMuxingAudio && recoverableDrafts.isNotEmpty()) {
            val latest = recoverableDrafts.first()
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = 16.dp, end = if (isLandscapeLayout) 136.dp else 16.dp)
                    .clickable { viewModel.openRecoveredDraft(latest) }
                    .testTag("studio_recovery_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (recoverableDrafts.size == 1) {
                            "1 vídeo salvo aguardando revisão"
                        } else {
                            "${recoverableDrafts.size} vídeos salvos aguardando revisão"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "Revisar",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        // Non-dismissible finalizing overlay while large 4K/long video is safely muxed
        if (isMuxingAudio) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Finalizando vídeo com segurança...",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Não feche o app por alguns instantes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showStopConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showStopConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Gravação em andamento") },
            text = { Text("Deseja parar agora e abrir a pré-visualização com segurança?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStopConfirmDialog = false
                        stopRecording()
                    }
                ) {
                    Text("Parar e revisar", color = MaterialTheme.colorScheme.secondary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirmDialog = false }) {
                    Text("Continuar gravando")
                }
            }
        )
    }

    // Bottom Sheets
    if (showPrompterSheet) {
        TeleprompterSettingsSheet(
            settings = settings,
            scripts = scripts,
            activeScript = activeScript,
            onUpdateSettings = viewModel::updateSettings,
            onSelectScript = { id ->
                viewModel.setActiveScript(id)
                prompterResetTrigger++
            },
            onEditActiveScript = onEditScript,
            onDismiss = { showPrompterSheet = false }
        )
    }

    if (showQualitySheet) {
        QualityPickerSheet(
            options = supportedQualities,
            selected = selectedQuality,
            has4k = has4kSupport,
            isFrontCamera = isFrontCamera,
            antiBandingMode = settings.antiBandingMode,
            exposureSupported = exposureSupported,
            exposureMin = exposureMin,
            exposureMax = exposureMax,
            exposureIndex = exposureIndex,
            exposureStep = exposureStep,
            isAeAfLocked = isAeAfLocked,
            onSelect = viewModel::selectQuality,
            onSelectAntiBanding = { mode ->
                viewModel.selectAntiBanding(mode)
                boundCamera?.let { applyCamera2Options(it, mode, isAeAfLocked) }
            },
            onExposureChange = { idx ->
                exposureIndex = idx
                runCatching { boundCamera?.cameraControl?.setExposureCompensationIndex(idx) }
            },
            onToggleAeAfLock = {
                toggleAeAfLock(
                    centerX = (previewView?.width ?: 0) / 2f,
                    centerY = (previewView?.height ?: 0) / 2f
                )
            },
            onDismiss = { showQualitySheet = false }
        )
    }

    if (showMicSheet) {
        MicPickerSheet(
            mics = availableMics,
            selectedMicId = selectedMicId,
            micLevel = micLevel,
            isMuted = isMicMuted,
            onToggleMute = { isMicMuted = !isMicMuted },
            onSelectMic = { id ->
                viewModel.selectMic(id)
                val chosenKind = availableMics.firstOrNull { it.id == id }?.kind
                if (chosenKind == com.example.media.MicKind.BLUETOOTH &&
                    viewModel.audioInputManager.hasBluetoothPermissionNeeded(context)
                ) {
                    bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                }
            },
            onDismiss = { showMicSheet = false }
        )
    }
}

@Composable
private fun RecordingTallyPill(durationMs: Long, isPaused: Boolean) {
    val transition = rememberInfiniteTransition(label = "tally")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (isPaused) 0.35f else 0.2f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "dotAlpha"
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.68f),
        border = BorderStroke(
            1.dp,
            if (isPaused) MaterialTheme.colorScheme.tertiary else TallyRed
        ),
        modifier = Modifier.height(48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(if (isPaused) MaterialTheme.colorScheme.tertiary else TallyRed)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isPaused) {
                    stringResource(R.string.studio_paused)
                } else {
                    stringResource(R.string.studio_rec)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isPaused) MaterialTheme.colorScheme.tertiary else TallyRed
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = FormatUtils.formatDuration(durationMs),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
        }
    }
}

@Composable
private fun MiniVuMeter(level: Float) {
    val bars = 5
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(16.dp)
    ) {
        for (i in 1..bars) {
            val threshold = i.toFloat() / bars
            val active = level >= threshold * 0.85f
            val barColor = when {
                !active -> Color.White.copy(alpha = 0.22f)
                i == bars -> TallyRed
                i >= 4 -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.secondary
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((5 + i * 2).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun ShutterButton(
    isRecording: Boolean,
    isCountingDown: Boolean,
    onClick: () -> Unit
) {
    val label = if (isRecording) {
        stringResource(R.string.studio_record_stop)
    } else {
        stringResource(R.string.studio_record_start)
    }
    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(CircleShape)
            .border(3.5.dp, Color.White, CircleShape)
            .clickable(onClick = onClick)
            .testTag("studio_shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (isRecording) 32.dp else 62.dp)
                .clip(RoundedCornerShape(if (isRecording) 8.dp else 31.dp))
                .background(
                    if (isCountingDown) MaterialTheme.colorScheme.tertiary else TallyRed
                )
        )
    }
}

@Composable
private fun ControlCircleIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = CircleShape,
        color = if (highlighted) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f)
        } else {
            Color.Black.copy(alpha = 0.56f)
        },
        border = BorderStroke(
            1.dp,
            if (highlighted) MaterialTheme.colorScheme.secondary else Color.White.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (highlighted) MaterialTheme.colorScheme.secondary else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun PermissionRequestView(
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF141A26), StudioObsidian)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.perm_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.perm_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onRequestPermissions,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("grant_permissions_button")
                ) {
                    Text(
                        text = stringResource(R.string.perm_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
