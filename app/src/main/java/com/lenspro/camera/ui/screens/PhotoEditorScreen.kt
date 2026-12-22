package com.lenspro.camera.ui.screens

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lenspro.camera.camera.HighResBitmapFilterProcessor
import com.lenspro.camera.data.AppScreen
import com.lenspro.camera.data.ColorGradingParams
import com.lenspro.camera.data.FilterCategory
import com.lenspro.camera.data.FilterPresets
import com.lenspro.camera.ui.components.FilterTray
import com.lenspro.camera.ui.theme.LensColors
import com.lenspro.camera.viewmodel.CameraViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class CropOption(val label: String, val ratio: Float?) {
    ORIGINAL("أصلي", null),
    R_4_3("4:3", 4f / 3f),
    R_16_9("16:9", 16f / 9f),
    R_1_1("1:1", 1f)
}

@Composable
fun PhotoEditorScreen(viewModel: CameraViewModel) {
    val item by viewModel.editingItem.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var sourcePreview by remember { mutableStateOf<Bitmap?>(null) }
    var editedPreview by remember { mutableStateOf<Bitmap?>(null) }
    var filterId by remember { mutableStateOf("original") }
    var category by remember { mutableStateOf(FilterCategory.ALL) }
    var intensity by remember { mutableStateOf(1f) }
    var customGrading by remember { mutableStateOf(ColorGradingParams()) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var cropOption by remember { mutableStateOf(CropOption.ORIGINAL) }
    var showOriginalHold by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val effectiveGrading = remember(filterId, intensity, customGrading) {
        FilterPresets.byId(filterId).params.scaled(intensity).combineWithAdjustments(customGrading)
    }

    LaunchedEffect(item) {
        val current = item ?: return@LaunchedEffect
        sourcePreview = viewModel.mediaRepository.loadBitmapFromUri(current.uri, maxDimension = 1440)
    }

    LaunchedEffect(sourcePreview, effectiveGrading, rotationDeg, flipH, cropOption) {
        val base = sourcePreview ?: return@LaunchedEffect
        editedPreview = withContext(Dispatchers.Default) {
            val transformed = applyGeometry(base, rotationDeg, flipH, cropOption.ratio)
            val graded = HighResBitmapFilterProcessor.process(transformed, effectiveGrading)
            if (transformed !== base && transformed !== graded) transformed.recycle()
            graded
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LensColors.VoidBlack)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LensColors.SurfaceDark)
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.navigateTo(AppScreen.GALLERY) }) {
                Icon(Icons.Rounded.ArrowForward, contentDescription = "رجوع", tint = Color.White)
            }
            Text(
                text = "محرر الصور الاحترافي",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            // Save max-quality copy button
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isSaving) LensColors.SurfaceElevated else LensColors.Gold)
                    .clickable(enabled = !isSaving && item != null) {
                        val current = item ?: return@clickable
                        isSaving = true
                        scope.launch {
                            val saved = withContext(Dispatchers.Default) {
                                val full = viewModel.mediaRepository.loadBitmapFromUri(current.uri, maxDimension = 0)
                                    ?: return@withContext null
                                val geo = applyGeometry(full, rotationDeg, flipH, cropOption.ratio)
                                if (geo !== full) full.recycle()
                                val finalBmp = HighResBitmapFilterProcessor.process(geo, effectiveGrading)
                                if (finalBmp !== geo) geo.recycle()
                                val uri = viewModel.mediaRepository.saveBitmapJpeg(
                                    bitmap = finalBmp,
                                    quality = prefs.jpegQuality.coerceAtLeast(95),
                                    filterName = FilterPresets.byId(filterId).nameAr,
                                    prefix = "EDIT"
                                )
                                finalBmp.recycle()
                                uri
                            }
                            isSaving = false
                            if (saved != null) {
                                viewModel.showToast("تم حفظ النسخة المعدلة بأعلى دقة")
                                viewModel.refreshGallery()
                                viewModel.navigateTo(AppScreen.GALLERY)
                            } else {
                                viewModel.showToast("فشل حفظ الصورة المعدلة")
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = LensColors.Gold,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = "حفظ",
                            tint = Color(0xFF140F03),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSaving) "جاري الحفظ" else "حفظ",
                        color = if (isSaving) Color.White else Color(0xFF140F03),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Image Preview Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            val showing = if (showOriginalHold) sourcePreview else (editedPreview ?: sourcePreview)
            if (showing != null) {
                Image(
                    bitmap = showing.asImageBitmap(),
                    contentDescription = "معاينة التعديل",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                CircularProgressIndicator(color = LensColors.Gold)
            }

            if (showOriginalHold) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                        .background(Color(0xCC000000), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("قبل التعديل", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Quick Geometry & Compare Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LensColors.SurfaceDark)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorToolChip(
                icon = Icons.Rounded.RotateRight,
                label = "تدوير",
                onClick = { rotationDeg = (rotationDeg + 90) % 360 }
            )
            EditorToolChip(
                icon = Icons.Rounded.Flip,
                label = "عكس",
                active = flipH,
                onClick = { flipH = !flipH }
            )
            EditorToolChip(
                icon = Icons.Rounded.Crop,
                label = cropOption.label,
                active = cropOption != CropOption.ORIGINAL,
                onClick = {
                    val values = CropOption.entries
                    cropOption = values[(values.indexOf(cropOption) + 1) % values.size]
                }
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (showOriginalHold) LensColors.Gold else Color(0xFF1A1E29))
                    .border(0.8.dp, LensColors.BorderSubtle, RoundedCornerShape(12.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                showOriginalHold = true
                                tryAwaitRelease()
                                showOriginalHold = false
                            }
                        )
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Compare,
                    contentDescription = "مقارنة",
                    tint = if (showOriginalHold) Color(0xFF140F03) else Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "قارن",
                    color = if (showOriginalHold) Color(0xFF140F03) else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Reuse exact flagship FilterTray & grading sliders
        FilterTray(
            selectedFilterId = filterId,
            selectedCategory = category,
            filterIntensity = intensity,
            customGrading = customGrading,
            onSelectFilter = { filterId = it },
            onSelectCategory = { category = it },
            onIntensityChange = { intensity = it },
            onUpdateGrading = { fn -> customGrading = fn(customGrading) },
            onResetGrading = {
                filterId = "original"
                intensity = 1f
                customGrading = ColorGradingParams()
                rotationDeg = 0
                flipH = false
                cropOption = CropOption.ORIGINAL
            },
            modifier = Modifier
                .background(LensColors.SurfaceDark)
                .navigationBarsPadding()
        )
    }
}

@Composable
private fun EditorToolChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Color(0x38F4B942) else Color(0xFF1A1E29))
            .border(0.8.dp, if (active) LensColors.Gold else LensColors.BorderSubtle, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) LensColors.Gold else Color.White,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = if (active) LensColors.Gold else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun applyGeometry(src: Bitmap, rotationDeg: Int, flipH: Boolean, cropRatio: Float?): Bitmap {
    var bmp = src
    if (rotationDeg != 0 || flipH) {
        val m = Matrix().apply {
            if (rotationDeg != 0) postRotate(rotationDeg.toFloat())
            if (flipH) postScale(-1f, 1f)
        }
        bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    if (cropRatio != null) {
        val curRatio = bmp.width.toFloat() / bmp.height.toFloat()
        val (cw, ch) = if (curRatio > cropRatio) {
            (bmp.height * cropRatio).toInt() to bmp.height
        } else {
            bmp.width to (bmp.width / cropRatio).toInt()
        }
        val x = ((bmp.width - cw) / 2).coerceAtLeast(0)
        val y = ((bmp.height - ch) / 2).coerceAtLeast(0)
        val safeW = cw.coerceAtMost(bmp.width - x).coerceAtLeast(1)
        val safeH = ch.coerceAtMost(bmp.height - y).coerceAtLeast(1)
        val cropped = Bitmap.createBitmap(bmp, x, y, safeW, safeH)
        if (bmp !== src) bmp.recycle()
        bmp = cropped
    }
    return bmp
}
