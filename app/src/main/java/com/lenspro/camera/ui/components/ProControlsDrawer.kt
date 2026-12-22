package com.lenspro.camera.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lenspro.camera.data.CameraHardwareDetails
import com.lenspro.camera.data.ProCameraSettings
import com.lenspro.camera.data.WhiteBalancePreset
import com.lenspro.camera.ui.theme.LensColors
import com.lenspro.camera.viewmodel.CameraViewModel
import java.util.Locale

private enum class ProTab(val labelAr: String) {
    EV("EV"),
    ISO("ISO"),
    SHUTTER("الغالق"),
    WB("توازن البياض"),
    FOCUS("التركيز")
}

@Composable
fun ProControlsDrawer(
    proSettings: ProCameraSettings,
    hardware: CameraHardwareDetails,
    onUpdatePro: ((ProCameraSettings) -> ProCameraSettings) -> Unit,
    onResetPro: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(ProTab.EV) }

    val isoValues = remember(hardware.minIso, hardware.maxIso) {
        listOf(100, 200, 400, 800, 1600, 3200, 6400).filter { it in hardware.minIso..hardware.maxIso }
            .ifEmpty { listOf(hardware.minIso, hardware.maxIso).distinct() }
    }
    val shutterValues = remember(hardware.minExposureTimeNs, hardware.maxExposureTimeNs) {
        CameraViewModel.commonShutterNs.filter { it in hardware.minExposureTimeNs..hardware.maxExposureTimeNs }
            .ifEmpty { listOf(16_666_667L, 33_333_333L) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x0007080B), Color(0xD90A0C12), Color(0xF5080A0E))
                )
            )
            .padding(top = 10.dp, bottom = 8.dp)
    ) {
        // Parameter selector tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val subtitle = when (tab) {
                        ProTab.EV -> String.format(Locale.US, "%+.1f", proSettings.exposureCompensationIndex * hardware.evStep)
                        ProTab.ISO -> proSettings.iso?.toString() ?: "A"
                        ProTab.SHUTTER -> if (proSettings.shutterSpeedNs != null) CameraViewModel.formatShutter(proSettings.shutterSpeedNs) else "A"
                        ProTab.WB -> "${proSettings.whiteBalance.kelvin}K"
                        ProTab.FOCUS -> if (proSettings.focusDistance != null) "M" else "AF"
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) Color(0x38F4B942) else Color(0x66161922))
                            .border(
                                0.8.dp,
                                if (selected) LensColors.Gold else LensColors.BorderSubtle,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { activeTab = tab }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = tab.labelAr,
                            color = if (selected) LensColors.Gold else LensColors.TextSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = subtitle,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(0x881B1F2A))
                    .clickable(onClick = onResetPro),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "تلقائي",
                    tint = LensColors.Gold,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (activeTab) {
            ProTab.EV -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تعويض التعريض",
                        color = LensColors.TextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.width(86.dp)
                    )
                    Slider(
                        value = proSettings.exposureCompensationIndex.toFloat(),
                        onValueChange = { v ->
                            onUpdatePro { it.copy(exposureCompensationIndex = v.toInt()) }
                        },
                        valueRange = hardware.evRangeMin.toFloat()..hardware.evRangeMax.toFloat(),
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = LensColors.Gold,
                            activeTrackColor = LensColors.Gold,
                            inactiveTrackColor = Color(0x44FFFFFF)
                        )
                    )
                    Text(
                        text = String.format(Locale.US, "%+.1f EV", proSettings.exposureCompensationIndex * hardware.evStep),
                        color = LensColors.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(52.dp)
                    )
                }
            }

            ProTab.ISO -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        ProValueChip(
                            label = "تلقائي",
                            selected = proSettings.iso == null,
                            onClick = { onUpdatePro { it.copy(iso = null, manualEnabled = it.shutterSpeedNs != null || it.focusDistance != null) } }
                        )
                    }
                    items(isoValues) { iso ->
                        ProValueChip(
                            label = "$iso",
                            selected = proSettings.iso == iso,
                            onClick = { onUpdatePro { it.copy(iso = iso, manualEnabled = true) } }
                        )
                    }
                }
            }

            ProTab.SHUTTER -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        ProValueChip(
                            label = "تلقائي",
                            selected = proSettings.shutterSpeedNs == null,
                            onClick = { onUpdatePro { it.copy(shutterSpeedNs = null, manualEnabled = it.iso != null || it.focusDistance != null) } }
                        )
                    }
                    items(shutterValues) { ns ->
                        ProValueChip(
                            label = CameraViewModel.formatShutter(ns),
                            selected = proSettings.shutterSpeedNs == ns,
                            onClick = { onUpdatePro { it.copy(shutterSpeedNs = ns, manualEnabled = true) } }
                        )
                    }
                }
            }

            ProTab.WB -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(WhiteBalancePreset.entries) { wb ->
                        ProValueChip(
                            label = "${wb.labelAr} (${wb.kelvin}K)",
                            selected = proSettings.whiteBalance == wb,
                            onClick = { onUpdatePro { it.copy(whiteBalance = wb) } }
                        )
                    }
                }
            }

            ProTab.FOCUS -> {
                val maxDiopters = hardware.minFocusDistance.coerceAtLeast(1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProValueChip(
                        label = "AF",
                        selected = proSettings.focusDistance == null,
                        onClick = { onUpdatePro { it.copy(focusDistance = null) } }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("لانهائي", color = LensColors.TextMuted, fontSize = 10.sp)
                    Slider(
                        value = proSettings.focusDistance ?: 0f,
                        onValueChange = { d ->
                            onUpdatePro { it.copy(focusDistance = d, manualEnabled = true) }
                        },
                        valueRange = 0f..maxDiopters,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = LensColors.Gold,
                            activeTrackColor = LensColors.Gold,
                            inactiveTrackColor = Color(0x44FFFFFF)
                        )
                    )
                    Text("ماكرو", color = LensColors.TextMuted, fontSize = 10.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick HQ processing toggles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProToggleBadge(
                label = "عزل تشويش HQ",
                active = proSettings.noiseReductionHq,
                onClick = { onUpdatePro { it.copy(noiseReductionHq = !it.noiseReductionHq) } }
            )
            ProToggleBadge(
                label = "حدة فائقة HQ",
                active = proSettings.edgeEnhancementHq,
                onClick = { onUpdatePro { it.copy(edgeEnhancementHq = !it.edgeEnhancementHq) } }
            )
            if (hardware.supportsOis) {
                ProToggleBadge(
                    label = "تثبيت بصري OIS",
                    active = proSettings.opticalStabilization,
                    onClick = { onUpdatePro { it.copy(opticalStabilization = !it.opticalStabilization) } }
                )
            }
        }
    }
}

@Composable
private fun ProValueChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) LensColors.Gold else Color(0x881A1E29))
            .border(0.8.dp, if (selected) LensColors.Gold else LensColors.BorderSubtle, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF140F03) else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ProToggleBadge(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) Color(0x3334D399) else Color(0x55181C26))
            .border(
                0.7.dp,
                if (active) LensColors.LevelGreen.copy(alpha = 0.7f) else LensColors.BorderSubtle,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = if (active) LensColors.LevelGreen else LensColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
