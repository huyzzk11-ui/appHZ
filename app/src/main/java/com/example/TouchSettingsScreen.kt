package com.example

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyberLime
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TacticalAmber
import kotlin.math.roundToInt

private val REFRESH_RATE_OPTIONS = listOf(60, 90, 120)

@Composable
fun TouchSettingsScreen(
    currentPointerSpeed: Int,
    currentRefreshRateHz: Int,
    touchBackup: TouchBackupState,
    shizukuStatus: ShizukuStatus,
    lastStatusMessage: String?,
    onApplyTouchSettings: (pointerSpeed: Int, refreshRateHz: Int) -> Unit,
    onApplyPreset: (TouchPreset) -> Unit,
    onResetDefault: () -> Unit,
    onRestoreOldSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sliderPointerSpeed by remember { mutableFloatStateOf(currentPointerSpeed.toFloat()) }
    var selectedHzIndex by remember {
        mutableIntStateOf(REFRESH_RATE_OPTIONS.indexOf(currentRefreshRateHz).coerceAtLeast(0))
    }

    LaunchedEffect(currentPointerSpeed, currentRefreshRateHz) {
        sliderPointerSpeed = currentPointerSpeed.coerceIn(1, 7).toFloat()
        selectedHzIndex = REFRESH_RATE_OPTIONS.indexOf(currentRefreshRateHz).coerceAtLeast(0)
    }

    val previewPointer = sliderPointerSpeed.roundToInt().coerceIn(1, 7)
    val previewHz = REFRESH_RATE_OPTIONS.getOrElse(selectedHzIndex) { 60 }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TOUCH & DISPLAY",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Shizuku system pointer & refresh rate tuning",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (touchBackup.hasBackup) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .clickable(onClick = onRestoreOldSettings)
                            .testTag("touch_restore_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                tint = CyberLime,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "BACKUP SAVED",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberLime
                            )
                        }
                    }
                }
            }

            if (shizukuStatus != ShizukuStatus.READY) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Shizuku is not connected. Presets and sliders will execute once Shizuku is running and authorized.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalAmber,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // One-Tap Presets
            Text(
                text = "ONE-TAP PRESETS",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TouchPreset.entries.forEach { preset ->
                    val isSelected =
                        previewPointer == preset.pointerSpeed && previewHz == preset.refreshRateHz
                    PresetCard(
                        preset = preset,
                        isSelected = isSelected,
                        onClick = {
                            sliderPointerSpeed = preset.pointerSpeed.toFloat()
                            selectedHzIndex = REFRESH_RATE_OPTIONS.indexOf(preset.refreshRateHz).coerceAtLeast(0)
                            onApplyPreset(preset)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Pointer Speed Slider Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = ElectricCyan
                            )
                            Column {
                                Text(
                                    text = "Pointer Speed",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Default: 4 • Range: 1 – 7",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = "$previewPointer",
                            style = MaterialTheme.typography.displaySmall,
                            color = ElectricCyan
                        )
                    }

                    Slider(
                        value = sliderPointerSpeed,
                        onValueChange = { sliderPointerSpeed = it.roundToInt().toFloat() },
                        valueRange = 1f..7f,
                        steps = 5,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricCyan,
                            inactiveTrackColor = ObsidianSurfaceHigh
                        ),
                        modifier = Modifier.testTag("pointer_speed_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        (1..7).forEach { tick ->
                            Text(
                                text = tick.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (tick == previewPointer) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianVoid,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "settings put system pointer_speed $previewPointer",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberLime,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Refresh Rate Slider Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = CyberLime
                            )
                            Column {
                                Text(
                                    text = "Display Refresh Rate",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Lock 60 / 90 / 120 Hz panel cadence",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = "${previewHz}Hz",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CyberLime
                        )
                    }

                    Slider(
                        value = selectedHzIndex.toFloat(),
                        onValueChange = { selectedHzIndex = it.roundToInt().coerceIn(0, 2) },
                        valueRange = 0f..2f,
                        steps = 1,
                        colors = SliderDefaults.colors(
                            thumbColor = CyberLime,
                            activeTrackColor = CyberLime,
                            inactiveTrackColor = ObsidianSurfaceHigh
                        ),
                        modifier = Modifier.testTag("refresh_rate_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        REFRESH_RATE_OPTIONS.forEachIndexed { index, hz ->
                            FilterChip(
                                selected = selectedHzIndex == index,
                                onClick = { selectedHzIndex = index },
                                label = { Text("${hz} Hz") },
                                leadingIcon = if (selectedHzIndex == index) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = CyberLime,
                                    selectedLeadingIconColor = CyberLime
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hz_chip_$hz")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianVoid,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "settings put system peak_refresh_rate $previewHz\nsettings put system min_refresh_rate $previewHz",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Action Buttons
            Button(
                onClick = { onApplyTouchSettings(previewPointer, previewHz) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = ObsidianVoid
                ),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("apply_touch_settings_button")
            ) {
                Icon(imageVector = Icons.Rounded.Bolt, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "APPLY TOUCH & REFRESH RATE",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        sliderPointerSpeed = 4f
                        selectedHzIndex = 0
                        onResetDefault()
                    },
                    border = BorderStroke(1.dp, ObsidianOutline),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reset_default_touch_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Reset Default",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onRestoreOldSettings,
                    enabled = touchBackup.hasBackup,
                    border = BorderStroke(
                        1.dp,
                        if (touchBackup.hasBackup) CyberLime.copy(alpha = 0.7f) else ObsidianOutline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("restore_old_touch_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        tint = if (touchBackup.hasBackup) CyberLime else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Restore Saved",
                        color = if (touchBackup.hasBackup) CyberLime else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!lastStatusMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianSurfaceHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = lastStatusMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PresetCard(
    preset: TouchPreset,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected) ElectricCyan else ObsidianOutline
    val containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else ObsidianSurface

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag("preset_card_${preset.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = preset.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "PTR ${preset.pointerSpeed} • ${preset.refreshRateHz}Hz",
            style = MaterialTheme.typography.labelMedium,
            color = CyberLime,
            maxLines = 1
        )
        Text(
            text = preset.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
