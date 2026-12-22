package com.lenspro.camera.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lenspro.camera.data.ColorGradingParams
import com.lenspro.camera.data.FilterCategory
import com.lenspro.camera.data.FilterPreset
import com.lenspro.camera.data.FilterPresets
import com.lenspro.camera.ui.theme.LensColors
import java.util.Locale

private enum class GradingControl(
    val labelAr: String,
    val range: ClosedFloatingPointRange<Float>
) {
    INTENSITY("شدة الفلتر", 0f..1f),
    EXPOSURE("التعريض", -1.2f..1.2f),
    CONTRAST("التباين", 0.6f..1.6f),
    SATURATION("التشبع", 0f..1.8f),
    HIGHLIGHTS("الإضاءة", -0.8f..0.8f),
    SHADOWS("الظلال", -0.8f..0.8f),
    TEMPERATURE("الحرارة", -0.8f..0.8f),
    TINT("الصبغة", -0.8f..0.8f),
    SHARPNESS("الحدة", 0f..1f),
    VIGNETTE("تعتيم الأطراف", 0f..0.8f),
    GRAIN("حبوب الفيلم", 0f..0.6f),
    HDR("HDR+", 0f..1f)
}

@Composable
fun FilterTray(
    selectedFilterId: String,
    selectedCategory: FilterCategory,
    filterIntensity: Float,
    customGrading: ColorGradingParams,
    onSelectFilter: (String) -> Unit,
    onSelectCategory: (FilterCategory) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onUpdateGrading: ((ColorGradingParams) -> ColorGradingParams) -> Unit,
    onResetGrading: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showFineSliders by remember { mutableStateOf(false) }
    var activeControl by remember { mutableStateOf(GradingControl.INTENSITY) }
    val presets = remember(selectedCategory) { FilterPresets.byCategory(selectedCategory) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x0007080B), Color(0xCC0A0C12), Color(0xF0080A0E))
                )
            )
            .padding(top = 8.dp, bottom = 6.dp)
    ) {
        // Category chips & fine-tuning toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(FilterCategory.entries) { cat ->
                    val active = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) LensColors.Gold else Color(0x661C202B))
                            .clickable { onSelectCategory(cat) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = cat.labelAr,
                            color = if (active) Color(0xFF140F03) else LensColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (showFineSliders) LensColors.Gold else Color(0x881B1F2A))
                        .clickable { showFineSliders = !showFineSliders },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "تعديل الألوان",
                        tint = if (showFineSliders) Color(0xFF140F03) else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0x881B1F2A))
                        .clickable(onClick = onResetGrading),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "إعادة ضبط",
                        tint = LensColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Filter preset strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(presets, key = { it.id }) { preset ->
                FilterPresetTile(
                    preset = preset,
                    selected = preset.id == selectedFilterId,
                    onClick = { onSelectFilter(preset.id) }
                )
            }
        }

        // Expandable color grading slider bar
        AnimatedVisibility(visible = showFineSliders) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(GradingControl.entries) { ctrl ->
                        val active = ctrl == activeControl
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0x44F4B942) else Color(0x55181C26))
                                .border(
                                    width = 0.8.dp,
                                    color = if (active) LensColors.Gold else LensColors.BorderSubtle,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { activeControl = ctrl }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = ctrl.labelAr,
                                color = if (active) LensColors.Gold else LensColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                val currentVal = when (activeControl) {
                    GradingControl.INTENSITY -> filterIntensity
                    GradingControl.EXPOSURE -> customGrading.exposure
                    GradingControl.CONTRAST -> customGrading.contrast
                    GradingControl.SATURATION -> customGrading.saturation
                    GradingControl.HIGHLIGHTS -> customGrading.highlights
                    GradingControl.SHADOWS -> customGrading.shadows
                    GradingControl.TEMPERATURE -> customGrading.temperature
                    GradingControl.TINT -> customGrading.tint
                    GradingControl.SHARPNESS -> customGrading.sharpness
                    GradingControl.VIGNETTE -> customGrading.vignette
                    GradingControl.GRAIN -> customGrading.grain
                    GradingControl.HDR -> customGrading.hdrBoost
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeControl.labelAr,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(80.dp)
                    )
                    Slider(
                        value = currentVal,
                        onValueChange = { v ->
                            when (activeControl) {
                                GradingControl.INTENSITY -> onIntensityChange(v)
                                GradingControl.EXPOSURE -> onUpdateGrading { it.copy(exposure = v) }
                                GradingControl.CONTRAST -> onUpdateGrading { it.copy(contrast = v) }
                                GradingControl.SATURATION -> onUpdateGrading { it.copy(saturation = v) }
                                GradingControl.HIGHLIGHTS -> onUpdateGrading { it.copy(highlights = v) }
                                GradingControl.SHADOWS -> onUpdateGrading { it.copy(shadows = v) }
                                GradingControl.TEMPERATURE -> onUpdateGrading { it.copy(temperature = v) }
                                GradingControl.TINT -> onUpdateGrading { it.copy(tint = v) }
                                GradingControl.SHARPNESS -> onUpdateGrading { it.copy(sharpness = v) }
                                GradingControl.VIGNETTE -> onUpdateGrading { it.copy(vignette = v) }
                                GradingControl.GRAIN -> onUpdateGrading { it.copy(grain = v) }
                                GradingControl.HDR -> onUpdateGrading { it.copy(hdrBoost = v) }
                            }
                        },
                        valueRange = activeControl.range,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = LensColors.Gold,
                            activeTrackColor = LensColors.Gold,
                            inactiveTrackColor = Color(0x44FFFFFF)
                        )
                    )
                    val displayVal = when (activeControl) {
                        GradingControl.INTENSITY, GradingControl.SHARPNESS,
                        GradingControl.VIGNETTE, GradingControl.GRAIN, GradingControl.HDR ->
                            "${(currentVal * 100).toInt()}%"
                        GradingControl.CONTRAST, GradingControl.SATURATION ->
                            String.format(Locale.US, "%.2f×", currentVal)
                        else -> String.format(Locale.US, "%+.2f", currentVal)
                    }
                    Text(
                        text = displayVal,
                        color = LensColors.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(46.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FilterPresetTile(
    preset: FilterPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(64.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(preset.accentHex), Color(preset.secondaryHex))
                    )
                )
                .border(
                    width = if (selected) 2.2.dp else 1.dp,
                    color = if (selected) LensColors.Gold else Color(0x38FFFFFF),
                    shape = RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0x66000000))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = preset.shortCode,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = preset.nameAr,
            color = if (selected) LensColors.Gold else LensColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
