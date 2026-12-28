package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.media.FormatUtils
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun StudioVideoPlayer(
    videoSource: String,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true,
    isLocalFile: Boolean = false,
    onError: () -> Unit = {}
) {
    val context = LocalContext.current
    var mediaPlayer by remember(videoSource) { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(videoSource) { mutableStateOf(false) }
    var isPlaying by remember(videoSource) { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var currentPosMs by remember(videoSource) { mutableIntStateOf(0) }
    var durationMs by remember(videoSource) { mutableIntStateOf(0) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var showOverlay by remember { mutableStateOf(true) }
    var hasCompleted by remember(videoSource) { mutableStateOf(false) }
    var videoWidth by remember(videoSource) { mutableIntStateOf(0) }
    var videoHeight by remember(videoSource) { mutableIntStateOf(0) }
    var textureRef by remember(videoSource) { mutableStateOf<TextureView?>(null) }

    fun applyAspectRatioFit(view: TextureView, vidW: Int, vidH: Int) {
        if (vidW <= 0 || vidH <= 0 || view.width <= 0 || view.height <= 0) return
        val viewW = view.width.toFloat()
        val viewH = view.height.toFloat()
        val videoAspect = vidW.toFloat() / vidH.toFloat()
        val viewAspect = viewW / viewH

        val scaleX: Float
        val scaleY: Float
        if (videoAspect > viewAspect) {
            scaleX = 1f
            scaleY = viewAspect / videoAspect
        } else {
            scaleX = videoAspect / viewAspect
            scaleY = 1f
        }

        val matrix = Matrix()
        matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
        view.setTransform(matrix)
    }

    LaunchedEffect(videoWidth, videoHeight, textureRef) {
        val view = textureRef ?: return@LaunchedEffect
        view.post { applyAspectRatioFit(view, videoWidth, videoHeight) }
    }

    LaunchedEffect(isPlaying, isPrepared, isDraggingSlider) {
        while (isPlaying && isPrepared) {
            if (!isDraggingSlider) {
                runCatching {
                    currentPosMs = mediaPlayer?.currentPosition ?: 0
                }
            }
            delay(150L)
        }
    }

    DisposableEffect(videoSource) {
        onDispose {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                showOverlay = !showOverlay
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    textureRef = this
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            val surface = Surface(surfaceTexture)
                            val player = MediaPlayer()
                            runCatching {
                                if (isLocalFile || !videoSource.startsWith("content://")) {
                                    val file = File(videoSource)
                                    player.setDataSource(file.absolutePath)
                                } else {
                                    player.setDataSource(context, Uri.parse(videoSource))
                                }
                                player.setSurface(surface)
                                player.setOnVideoSizeChangedListener { _, w, h ->
                                    videoWidth = w
                                    videoHeight = h
                                    post { applyAspectRatioFit(this@apply, w, h) }
                                }
                                player.setOnPreparedListener { mp ->
                                    durationMs = mp.duration.coerceAtLeast(0)
                                    isPrepared = true
                                    val vol = if (isMuted) 0f else 1f
                                    mp.setVolume(vol, vol)
                                    if (autoPlay) {
                                        mp.start()
                                        isPlaying = true
                                        hasCompleted = false
                                    } else {
                                        mp.seekTo(1)
                                    }
                                    post {
                                        applyAspectRatioFit(
                                            this@apply,
                                            mp.videoWidth,
                                            mp.videoHeight
                                        )
                                    }
                                }
                                player.setOnCompletionListener {
                                    isPlaying = false
                                    hasCompleted = true
                                    currentPosMs = durationMs
                                    showOverlay = true
                                }
                                player.setOnErrorListener { _, _, _ ->
                                    onError()
                                    true
                                }
                                player.prepareAsync()
                                mediaPlayer = player
                            }.onFailure {
                                player.release()
                                onError()
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            applyAspectRatioFit(this@apply, videoWidth, videoHeight)
                        }

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            runCatching {
                                mediaPlayer?.release()
                            }
                            mediaPlayer = null
                            isPrepared = false
                            isPlaying = false
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                    }
                }
            }
        )

        // Subtle center play/pause button
        AnimatedVisibility(
            visible = showOverlay || !isPlaying,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.58f),
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .clickable {
                        val mp = mediaPlayer ?: return@clickable
                        if (!isPrepared) return@clickable
                        if (hasCompleted) {
                            mp.seekTo(0)
                            mp.start()
                            isPlaying = true
                            hasCompleted = false
                        } else if (isPlaying) {
                            mp.pause()
                            isPlaying = false
                        } else {
                            mp.start()
                            isPlaying = true
                        }
                    }
                    .testTag("player_center_play_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            hasCompleted -> Icons.Default.Replay
                            isPlaying -> Icons.Default.Pause
                            else -> Icons.Default.PlayArrow
                        },
                        contentDescription = stringResource(R.string.preview_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }

        // Bottom control bar with gradient scrim
        AnimatedVisibility(
            visible = showOverlay || !isPlaying,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                val safeDuration = durationMs.coerceAtLeast(1)
                Slider(
                    value = currentPosMs.coerceIn(0, safeDuration).toFloat(),
                    onValueChange = { newVal ->
                        isDraggingSlider = true
                        currentPosMs = newVal.toInt()
                    },
                    onValueChangeFinished = {
                        runCatching { mediaPlayer?.seekTo(currentPosMs) }
                        hasCompleted = false
                        isDraggingSlider = false
                    },
                    valueRange = 0f..safeDuration.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_seek_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = FormatUtils.formatDuration(currentPosMs.toLong()),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Text(
                            text = " / ${FormatUtils.formatDuration(durationMs.toLong())}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val nextMuted = !isMuted
                                isMuted = nextMuted
                                val vol = if (nextMuted) 0f else 1f
                                runCatching { mediaPlayer?.setVolume(vol, vol) }
                            },
                            modifier = Modifier.testTag("player_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = stringResource(R.string.preview_mute_toggle),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
