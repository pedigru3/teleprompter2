package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.StudioSettings
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlin.math.roundToInt

@Composable
fun FloatingTeleprompter(
    scriptTitle: String,
    scriptText: String,
    settings: StudioSettings,
    containerWidthPx: Float,
    containerHeightPx: Float,
    isScrolling: Boolean,
    isRecording: Boolean,
    resetTrigger: Int,
    onToggleScroll: () -> Unit,
    onResetScroll: () -> Unit,
    onOpenSettings: () -> Unit,
    onPositionChanged: (offsetXFrac: Float, offsetYFrac: Float) -> Unit,
    onSizeChanged: (widthFrac: Float, heightFrac: Float) -> Unit,
    onCenterClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (containerWidthPx <= 0f || containerHeightPx <= 0f) return

    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    var liveOffsetX by remember(settings.prompterOffsetXFraction) {
        mutableFloatStateOf(settings.prompterOffsetXFraction)
    }
    var liveOffsetY by remember(settings.prompterOffsetYFraction) {
        mutableFloatStateOf(settings.prompterOffsetYFraction)
    }
    var liveWidthFrac by remember(settings.prompterWidthFraction) {
        mutableFloatStateOf(settings.prompterWidthFraction)
    }
    var liveHeightFrac by remember(settings.prompterHeightFraction) {
        mutableFloatStateOf(settings.prompterHeightFraction)
    }

    LaunchedEffect(resetTrigger) {
        scrollState.scrollTo(0)
    }

    // Smooth 60fps auto-scroll driven by display frame clock
    LaunchedEffect(isScrolling, settings.prompterSpeed) {
        if (!isScrolling) return@LaunchedEffect
        var lastNanos = 0L
        while (isScrolling) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val deltaSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
                    // Base scroll speed ~38 dp/sec at 1.0x
                    val pxPerSec = with(density) { (38f * settings.prompterSpeed).dp.toPx() }
                    val deltaPx = pxPerSec * deltaSec
                    val target = (scrollState.value + deltaPx).roundToInt()
                    if (scrollState.value < scrollState.maxValue) {
                        scrollState.dispatchRawDelta(deltaPx)
                    } else if (target > scrollState.maxValue) {
                        return@withFrameNanos
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    val boxWidthPx = (containerWidthPx * liveWidthFrac).coerceIn(
        with(density) { 190.dp.toPx() },
        containerWidthPx * 0.96f
    )
    val boxHeightPx = (containerHeightPx * liveHeightFrac).coerceIn(
        with(density) { 130.dp.toPx() },
        containerHeightPx * 0.78f
    )

    val boxWidthDp = with(density) { boxWidthPx.toDp() }
    val boxHeightDp = with(density) { boxHeightPx.toDp() }

    val maxShiftX = ((containerWidthPx - boxWidthPx) / 2f).coerceAtLeast(0f)
    val maxShiftY = ((containerHeightPx - boxHeightPx) / 2f).coerceAtLeast(0f)

    val offsetXPx = (liveOffsetX * containerWidthPx).coerceIn(-maxShiftX, maxShiftX)
    val offsetYPx = (liveOffsetY * containerHeightPx).coerceIn(-maxShiftY, maxShiftY)

    val bgBaseColor = Color(settings.bgColorArgb.toInt())
    val bgColor = bgBaseColor.copy(alpha = settings.bgOpacity.coerceIn(0f, 0.96f))
    val textColor = Color(settings.textColorArgb.toInt())
    val isLightBg = (bgBaseColor.red * 0.299f + bgBaseColor.green * 0.587f + bgBaseColor.blue * 0.114f) > 0.6f &&
        settings.bgOpacity > 0.45f
    val chromeTint = if (isLightBg) Color(0xFF181C24) else Color.White

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (isRecording) 1.5.dp else 1.dp,
            color = if (isRecording) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                chromeTint.copy(alpha = 0.22f)
            }
        ),
        modifier = modifier
            .offset { IntOffset(offsetXPx.roundToInt(), offsetYPx.roundToInt()) }
            .size(width = boxWidthDp, height = boxHeightDp)
            .testTag("floating_teleprompter")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Draggable Top Handle Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(chromeTint.copy(alpha = if (settings.bgOpacity > 0.25f) 0.08f else 0.22f))
                        .pointerInput(containerWidthPx, containerHeightPx) {
                            detectDragGestures(
                                onDragEnd = {
                                    onPositionChanged(liveOffsetX, liveOffsetY)
                                },
                                onDragCancel = {
                                    onPositionChanged(liveOffsetX, liveOffsetY)
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                val nextX = (liveOffsetX + dragAmount.x / containerWidthPx)
                                    .coerceIn(-0.45f, 0.45f)
                                val nextY = (liveOffsetY + dragAmount.y / containerHeightPx)
                                    .coerceIn(-0.42f, 0.42f)
                                liveOffsetX = nextX
                                liveOffsetY = nextY
                            }
                        }
                        .padding(start = 6.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.DragIndicator,
                        contentDescription = stringResource(R.string.prompter_drag_hint),
                        tint = chromeTint.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = scriptTitle.ifBlank { "Teleprompter" },
                        style = MaterialTheme.typography.labelSmall,
                        color = chromeTint.copy(alpha = 0.85f),
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = onToggleScroll,
                        modifier = Modifier.testTag("prompter_play_button")
                    ) {
                        Icon(
                            imageVector = if (isScrolling) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isScrolling) {
                                stringResource(R.string.prompter_pause)
                            } else {
                                stringResource(R.string.prompter_play)
                            },
                            tint = if (isScrolling) MaterialTheme.colorScheme.secondary else chromeTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onResetScroll,
                        modifier = Modifier.testTag("prompter_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = stringResource(R.string.prompter_reset),
                            tint = chromeTint.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (!isRecording) {
                        IconButton(
                            onClick = onCenterClicked,
                            modifier = Modifier.testTag("prompter_center_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterCenterFocus,
                                contentDescription = stringResource(R.string.prompter_center),
                                tint = chromeTint.copy(alpha = 0.82f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("prompter_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = stringResource(R.string.prompter_settings),
                                tint = chromeTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Scrolling Script Body with Reading Cue Line
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val displayedText = scriptText.ifBlank {
                        "Toque em Ajustes para escolher ou escrever um roteiro."
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .graphicsLayer {
                                scaleX = if (settings.isMirror) -1f else 1f
                            }
                            .padding(horizontal = 16.dp)
                    ) {
                        // Top breathing space so first line starts right on the cue line
                        Spacer(Modifier.height(boxHeightDp * 0.22f))
                        Text(
                            text = displayedText,
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = settings.fontSizeSp.sp,
                            lineHeight = (settings.fontSizeSp * 1.42f).sp,
                            color = textColor,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.fillMaxWidth()
                        )
                        // Bottom scroll tail
                        Spacer(Modifier.height(boxHeightDp * 0.65f))
                    }

                    if (settings.showGuideLine) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(top = boxHeightDp * 0.20f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                            )
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }

            // Bottom-Right Resize Handle (hidden while actively recording to keep view super clean)
            if (!isRecording) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(48.dp)
                        .pointerInput(containerWidthPx, containerHeightPx) {
                            detectDragGestures(
                                onDragEnd = {
                                    onSizeChanged(liveWidthFrac, liveHeightFrac)
                                },
                                onDragCancel = {
                                    onSizeChanged(liveWidthFrac, liveHeightFrac)
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                // Multiply by 1.35 since centered offset moves symmetrically on width
                                val dw = (dragAmount.x * 1.4f) / containerWidthPx
                                val dh = (dragAmount.y * 1.4f) / containerHeightPx
                                liveWidthFrac = (liveWidthFrac + dw).coerceIn(0.45f, 0.96f)
                                liveHeightFrac = (liveHeightFrac + dh).coerceIn(0.16f, 0.74f)
                            }
                        }
                        .testTag("prompter_resize_handle"),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Surface(
                        shape = CircleShape,
                        color = chromeTint.copy(alpha = 0.16f),
                        modifier = Modifier
                            .padding(6.dp)
                            .size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.OpenInFull,
                                contentDescription = "Redimensionar teleprompter",
                                tint = chromeTint.copy(alpha = 0.85f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
