package com.lenspro.camera.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Grid3x3
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lenspro.camera.data.AspectRatioOption
import com.lenspro.camera.data.CameraMode
import com.lenspro.camera.data.FlashOption
import com.lenspro.camera.data.GridMode
import com.lenspro.camera.data.TimerOption
import com.lenspro.camera.data.VideoQualityOption
import com.lenspro.camera.ui.theme.LensColors

@Composable
fun CameraTopBar(
    mode: CameraMode,
    flashOption: FlashOption,
    timerOption: TimerOption,
    aspectRatio: AspectRatioOption,
    gridMode: GridMode,
    videoQuality: VideoQualityOption,
    videoFps: Int,
    recordAudio: Boolean,
    maxMegapixels: Float,
    activeExtensionLabel: String?,
    onFlashClick: () -> Unit,
    onTimerClick: () -> Unit,
    onAspectClick: () -> Unit,
    onGridClick: () -> Unit,
    onAudioToggle: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xD906070A), Color(0x8806070A), Color.Transparent)
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TopIconButton(
            icon = when (flashOption) {
                FlashOption.OFF -> Icons.Rounded.FlashOff
                FlashOption.AUTO -> Icons.Rounded.FlashAuto
                FlashOption.ON -> Icons.Rounded.FlashOn
                FlashOption.TORCH -> Icons.Rounded.FlashlightOn
            },
            active = flashOption != FlashOption.OFF,
            tint = if (flashOption == FlashOption.ON || flashOption == FlashOption.TORCH) LensColors.Gold else Color.White,
            contentDescription = "الفلاش",
            onClick = onFlashClick
        )

        if (mode == CameraMode.VIDEO) {
            TopIconButton(
                icon = if (recordAudio) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                active = recordAudio,
                tint = if (recordAudio) Color.White else LensColors.RecordRed,
                contentDescription = "الصوت",
                onClick = onAudioToggle
            )

            // Video quality badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x9912151E))
                    .border(1.dp, LensColors.GoldDim, RoundedCornerShape(14.dp))
                    .clickable(onClick = onSettingsClick)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${videoQuality.label} · ${videoFps}fps",
                    color = LensColors.Gold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            TopIconButton(
                icon = if (timerOption == TimerOption.OFF) Icons.Rounded.TimerOff else Icons.Rounded.Timer,
                active = timerOption != TimerOption.OFF,
                tint = if (timerOption != TimerOption.OFF) LensColors.Gold else Color.White,
                contentDescription = "المؤقت",
                badgeText = if (timerOption != TimerOption.OFF) "${timerOption.seconds}" else null,
                onClick = onTimerClick
            )

            // Aspect ratio pill
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x88141720))
                    .border(1.dp, LensColors.BorderSubtle, RoundedCornerShape(14.dp))
                    .clickable(onClick = onAspectClick)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = aspectRatio.label,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (activeExtensionLabel != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = activeExtensionLabel,
                            color = LensColors.Gold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else if (maxMegapixels >= 1f) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${maxMegapixels.toInt()}MP",
                            color = LensColors.Gold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        TopIconButton(
            icon = if (gridMode == GridMode.OFF) Icons.Rounded.GridOff else Icons.Rounded.Grid3x3,
            active = gridMode != GridMode.OFF,
            tint = if (gridMode != GridMode.OFF) LensColors.Gold else Color.White,
            contentDescription = "الشبكة",
            onClick = onGridClick
        )

        TopIconButton(
            icon = Icons.Rounded.Settings,
            active = false,
            tint = Color.White,
            contentDescription = "الإعدادات",
            onClick = onSettingsClick
        )
    }
}

@Composable
private fun TopIconButton(
    icon: ImageVector,
    active: Boolean,
    tint: Color,
    contentDescription: String,
    badgeText: String? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (active) Color(0x55222633) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(LensColors.Gold),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    color = Color.Black,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
