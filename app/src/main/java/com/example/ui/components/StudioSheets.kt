package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SettingsInputComponent
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.TextButton
import com.example.R
import com.example.data.local.TeleprompterScriptEntity
import com.example.data.preferences.AntiBandingMode
import com.example.data.preferences.StudioSettings
import com.example.media.FormatUtils
import com.example.media.MicInputOption
import com.example.media.MicKind
import com.example.ui.theme.BroadcastTeal
import com.example.ui.theme.PrompterBlack
import com.example.ui.theme.PrompterChromaGreen
import com.example.ui.theme.PrompterNavy
import com.example.ui.theme.PrompterPaperWhite
import com.example.ui.theme.PrompterStudioPurple
import com.example.ui.theme.PrompterTextBlack
import com.example.ui.theme.PrompterTextCyan
import com.example.ui.theme.PrompterTextWhite
import com.example.ui.theme.PrompterTextYellow
import com.example.ui.theme.PrompterWarmCharcoal
import com.example.ui.viewmodel.CameraQualityOption
import kotlin.math.roundToInt

private data class ColorPreset(val label: String, val argb: Long, val color: Color)

private val bgColorPresets = listOf(
    ColorPreset("Preto", 0xFF0A0C10L, PrompterBlack),
    ColorPreset("Azul", 0xFF0D213FL, PrompterNavy),
    ColorPreset("Verde", 0xFF0E3B2BL, PrompterChromaGreen),
    ColorPreset("Roxo", 0xFF261640L, PrompterStudioPurple),
    ColorPreset("Âmbar", 0xFF2C2318L, PrompterWarmCharcoal),
    ColorPreset("Branco", 0xFFF6F7F9L, PrompterPaperWhite)
)

private val textColorPresets = listOf(
    ColorPreset("Branco", 0xFFFFFFFFL, PrompterTextWhite),
    ColorPreset("Amarelo", 0xFFFFE566L, PrompterTextYellow),
    ColorPreset("Ciano", 0xFF66F7DFL, PrompterTextCyan),
    ColorPreset("Preto", 0xFF111318L, PrompterTextBlack)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeleprompterSettingsSheet(
    settings: StudioSettings,
    scripts: List<TeleprompterScriptEntity>,
    activeScript: TeleprompterScriptEntity?,
    onUpdateSettings: ((StudioSettings) -> StudioSettings) -> Unit,
    onSelectScript: (Long) -> Unit,
    onEditActiveScript: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.prompter_settings),
                    style = MaterialTheme.typography.headlineSmall
                )
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onEditActiveScript(activeScript?.id)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("sheet_edit_script_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(text = stringResource(R.string.prompter_edit_quick))
                }
            }

            // Live mini preview card
            val previewBg = Color(settings.bgColorArgb.toInt()).copy(alpha = settings.bgOpacity)
            val previewText = Color(settings.textColorArgb.toInt())
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = previewBg,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Prévia: fale olhando para a lente com naturalidade.",
                    color = previewText,
                    fontSize = settings.fontSizeSp.coerceAtMost(28f).sp,
                    lineHeight = (settings.fontSizeSp.coerceAtMost(28f) * 1.3f).sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(14.dp)
                )
            }

            // Speed Control
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.prompter_speed),
                        style = MaterialTheme.typography.titleSmall
                    )
                    val est = FormatUtils.estimateReadingTime(
                        activeScript?.content.orEmpty(),
                        settings.prompterSpeed
                    )
                    Text(
                        text = String.format("%.1fx • ~%s", settings.prompterSpeed, est),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            onUpdateSettings {
                                it.copy(prompterSpeed = (it.prompterSpeed - 0.2f).coerceAtLeast(0.3f))
                            }
                        }
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Diminuir velocidade")
                    }
                    Slider(
                        value = settings.prompterSpeed,
                        onValueChange = { v -> onUpdateSettings { it.copy(prompterSpeed = v) } },
                        valueRange = 0.3f..5.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("speed_slider")
                    )
                    IconButton(
                        onClick = {
                            onUpdateSettings {
                                it.copy(prompterSpeed = (it.prompterSpeed + 0.2f).coerceAtMost(5.0f))
                            }
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Aumentar velocidade")
                    }
                }
            }

            // Font Size Control
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.prompter_font_size),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${settings.fontSizeSp.roundToInt()} pt",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = settings.fontSizeSp,
                    onValueChange = { v -> onUpdateSettings { it.copy(fontSizeSp = v) } },
                    valueRange = 16f..48f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("font_size_slider")
                )
            }

            // Background Color Swatches
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.prompter_bg_color),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    bgColorPresets.forEach { preset ->
                        val selected = settings.bgColorArgb == preset.argb
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    val autoText = if (preset.argb == 0xFFF6F7F9L) {
                                        0xFF111318L
                                    } else if (settings.textColorArgb == 0xFF111318L) {
                                        0xFFFFFFFFL
                                    } else {
                                        settings.textColorArgb
                                    }
                                    onUpdateSettings {
                                        it.copy(
                                            bgColorArgb = preset.argb,
                                            textColorArgb = autoText
                                        )
                                    }
                                }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(preset.color)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = preset.label,
                                        tint = if (preset.argb == 0xFFF6F7F9L) Color.Black else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            // Opacity Slider
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.prompter_opacity),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${(settings.bgOpacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = settings.bgOpacity,
                    onValueChange = { v -> onUpdateSettings { it.copy(bgOpacity = v) } },
                    valueRange = 0f..0.96f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("opacity_slider")
                )
            }

            // Text Color Swatches
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.prompter_text_color),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    textColorPresets.forEach { preset ->
                        val selected = settings.textColorArgb == preset.argb
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable {
                                    onUpdateSettings { it.copy(textColorArgb = preset.argb) }
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(preset.color)
                                        .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Switches & Countdown
            ToggleSettingRow(
                label = stringResource(R.string.studio_auto_scroll),
                checked = settings.autoScrollOnRecord,
                onCheckedChange = { c -> onUpdateSettings { it.copy(autoScrollOnRecord = c) } }
            )
            ToggleSettingRow(
                label = stringResource(R.string.prompter_guide),
                checked = settings.showGuideLine,
                onCheckedChange = { c -> onUpdateSettings { it.copy(showGuideLine = c) } }
            )
            ToggleSettingRow(
                label = stringResource(R.string.prompter_mirror),
                checked = settings.isMirror,
                onCheckedChange = { c -> onUpdateSettings { it.copy(isMirror = c) } }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.studio_countdown_title),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Off", 3 to "3s", 5 to "5s").forEach { (sec, label) ->
                        FilterChip(
                            selected = settings.countdownSeconds == sec,
                            onClick = { onUpdateSettings { it.copy(countdownSeconds = sec) } },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                    }
                }
            }

            if (scripts.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = stringResource(R.string.prompter_choose_script),
                    style = MaterialTheme.typography.titleSmall
                )
                scripts.take(5).forEach { script ->
                    val isSelected = script.id == activeScript?.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectScript(script.id)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = script.title,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Ativo",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Concluir ajustes", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                checkedTrackColor = BroadcastTeal
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QualityPickerSheet(
    options: List<CameraQualityOption>,
    selected: CameraQualityOption,
    has4k: Boolean,
    isFrontCamera: Boolean,
    antiBandingMode: AntiBandingMode,
    exposureSupported: Boolean,
    exposureMin: Int,
    exposureMax: Int,
    exposureIndex: Int,
    exposureStep: Float,
    isAeAfLocked: Boolean,
    onSelect: (CameraQualityOption) -> Unit,
    onSelectAntiBanding: (AntiBandingMode) -> Unit,
    onExposureChange: (Int) -> Unit,
    onToggleAeAfLock: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.studio_quality_title),
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = if (has4k) {
                    stringResource(R.string.studio_quality_subtitle)
                } else {
                    val lensLabel = if (isFrontCamera) "frontal" else "traseira"
                    "A câmera $lensLabel deste aparelho não informa suporte a 4K; exibindo as resoluções compatíveis."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            options.forEach { option ->
                val isSelected = option.code == selected.code
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        1.5.dp,
                        if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelect(option)
                            onDismiss()
                        }
                        .testTag("quality_option_${option.code.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (option.code == "UHD") {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ) {
                            Text(
                                text = option.shortLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (option.code == "UHD") {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = option.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = option.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Selecionado",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // Anti-banding (eliminates dark rolling bands from LED/fluorescent lights)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Anti-tremulação (Luz / Hz)",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Reduz ondas pretas de lâmpadas LED ou fluorescentes. No Brasil, o padrão é 60 Hz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AntiBandingMode.entries.forEach { mode ->
                        FilterChip(
                            selected = antiBandingMode == mode,
                            onClick = { onSelectAntiBanding(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("antibanding_chip_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            // Focus & Exposure Lock toggle
            ToggleSettingRow(
                label = "Travar foco e luz (AE/AF Lock)",
                checked = isAeAfLocked,
                onCheckedChange = { onToggleAeAfLock() }
            )

            // Exposure Compensation (EV)
            if (exposureSupported && exposureMin < exposureMax) {
                val evValue = exposureIndex * exposureStep
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Exposição (Brilho)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = String.format("%+.1f EV", evValue),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (exposureIndex != 0) {
                                TextButton(onClick = { onExposureChange(0) }) {
                                    Text("Zerar")
                                }
                            }
                        }
                    }
                    Slider(
                        value = exposureIndex.toFloat(),
                        onValueChange = { onExposureChange(it.roundToInt().coerceIn(exposureMin, exposureMax)) },
                        valueRange = exposureMin.toFloat()..exposureMax.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exposure_slider")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MicPickerSheet(
    mics: List<MicInputOption>,
    selectedMicId: Int,
    micLevel: Float,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onSelectMic: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.studio_mic_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                FilterChip(
                    selected = isMuted,
                    onClick = onToggleMute,
                    label = { Text(if (isMuted) "Silenciado" else "Áudio ativo") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            // Live VU level preview bar
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = if (isMuted) {
                            stringResource(R.string.studio_mic_muted)
                        } else {
                            stringResource(R.string.studio_mic_active)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { if (isMuted) 0f else micLevel.coerceIn(0f, 1f) },
                        color = if (micLevel > 0.85f) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            mics.forEach { mic ->
                val isSelected = mic.id == selectedMicId
                val icon = when (mic.kind) {
                    MicKind.AUTO -> Icons.Default.SettingsInputComponent
                    MicKind.BUILT_IN -> Icons.Default.Mic
                    MicKind.WIRED -> Icons.Default.HeadsetMic
                    MicKind.USB -> Icons.Default.Usb
                    MicKind.BLUETOOTH -> Icons.Default.BluetoothAudio
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectMic(mic.id)
                            onDismiss()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = mic.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = mic.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Selecionado",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}
