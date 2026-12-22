package com.lenspro.camera.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lenspro.camera.data.CameraMode
import com.lenspro.camera.data.MediaItem
import com.lenspro.camera.ui.theme.LensColors

@Composable
fun ModeAndShutterBar(
    currentMode: CameraMode,
    isRecording: Boolean,
    isRecordingPaused: Boolean,
    isCapturing: Boolean,
    showFilterTray: Boolean,
    showProDrawer: Boolean,
    hasActiveFilter: Boolean,
    latestMedia: MediaItem?,
    onModeSelect: (CameraMode) -> Unit,
    onShutterClick: () -> Unit,
    onPauseVideoClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleFilters: () -> Unit,
    onTogglePro: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x0006070A), Color(0xBB06070A), Color(0xF506070A))
                )
            )
            .navigationBarsPadding()
            .padding(top = 8.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Camera Mode Selector Strip
        if (!isRecording) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(CameraMode.entries) { mode ->
                    val active = mode == currentMode
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { onModeSelect(mode) }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = mode.labelAr,
                            color = if (active) LensColors.Gold else Color.White.copy(alpha = 0.65f),
                            fontSize = if (active) 13.sp else 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(if (active) 4.dp else 0.dp)
                                .clip(CircleShape)
                                .background(LensColors.Gold)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Main Shutter Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Gallery Thumbnail
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1A1D26))
                    .border(1.4.dp, Color(0x55FFFFFF), RoundedCornerShape(14.dp))
                    .clickable(onClick = onGalleryClick),
                contentAlignment = Alignment.Center
            ) {
                if (latestMedia != null) {
                    AsyncImage(
                        model = latestMedia.uri,
                        contentDescription = "المعرض",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = "المعرض",
                        tint = LensColors.TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Filters toggle (or Pause video when recording)
            if (isRecording) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0x881A1D26))
                        .border(1.dp, LensColors.BorderSubtle, CircleShape)
                        .clickable(onClick = onPauseVideoClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRecordingPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = "إيقاف مؤقت",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                ControlCircleButton(
                    icon = Icons.Rounded.AutoAwesome,
                    active = showFilterTray || hasActiveFilter,
                    contentDescription = "الفلترات",
                    onClick = onToggleFilters
                )
            }

            // Machined Flagship Shutter Button
            ShutterButton(
                isVideo = currentMode == CameraMode.VIDEO,
                isRecording = isRecording,
                isCapturing = isCapturing,
                onClick = onShutterClick
            )

            // Pro Manual Controls toggle
            if (currentMode != CameraMode.VIDEO && !isRecording) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (showProDrawer) LensColors.Gold else Color(0x661C202B))
                        .border(1.dp, if (showProDrawer) LensColors.Gold else LensColors.BorderSubtle, CircleShape)
                        .clickable(onClick = onTogglePro),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "PRO",
                        color = if (showProDrawer) Color(0xFF140F03) else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(44.dp))
            }

            // Flip Camera Button
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Color(0x881A1D26))
                    .border(1.dp, LensColors.BorderSubtle, CircleShape)
                    .clickable(enabled = !isRecording, onClick = onFlipCamera),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Cameraswitch,
                    contentDescription = "تبديل الكاميرا",
                    tint = if (isRecording) LensColors.TextMuted else Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun ControlCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (active) LensColors.Gold else Color(0x661C202B))
            .border(1.dp, if (active) LensColors.Gold else LensColors.BorderSubtle, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color(0xFF140F03) else Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ShutterButton(
    isVideo: Boolean,
    isRecording: Boolean,
    isCapturing: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed || isCapturing) 0.90f else 1f,
        animationSpec = tween(100),
        label = "shutter_scale"
    )
    val innerSize by animateDpAsState(
        targetValue = if (isRecording) 28.dp else 60.dp,
        animationSpec = tween(180),
        label = "shutter_inner_size"
    )
    val innerCorner by animateDpAsState(
        targetValue = if (isRecording) 8.dp else 30.dp,
        animationSpec = tween(180),
        label = "shutter_corner"
    )
    val innerColor by animateColorAsState(
        targetValue = when {
            isVideo -> LensColors.RecordRed
            isCapturing -> LensColors.Gold
            else -> Color.White
        },
        animationSpec = tween(150),
        label = "shutter_color"
    )

    Box(
        modifier = Modifier
            .size(78.dp)
            .scale(scale)
            .clip(CircleShape)
            .border(
                width = 3.5.dp,
                color = if (isRecording) LensColors.RecordRed.copy(alpha = 0.7f) else LensColors.Gold,
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(RoundedCornerShape(innerCorner))
                .background(innerColor)
        )
    }
}
