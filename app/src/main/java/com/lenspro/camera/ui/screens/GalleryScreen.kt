package com.lenspro.camera.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.lenspro.camera.data.AppScreen
import com.lenspro.camera.data.ExifDetails
import com.lenspro.camera.data.MediaItem
import com.lenspro.camera.ui.theme.LensColors
import com.lenspro.camera.viewmodel.CameraViewModel

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(viewModel: CameraViewModel) {
    val items by viewModel.galleryItems.collectAsStateWithLifecycle()
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var showExifFor by remember { mutableStateOf<MediaItem?>(null) }
    var exifDetails by remember { mutableStateOf<ExifDetails?>(null) }
    var confirmDelete by remember { mutableStateOf<MediaItem?>(null) }

    LaunchedEffect(showExifFor) {
        exifDetails = showExifFor?.let { viewModel.mediaRepository.readExifDetails(it) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LensColors.VoidBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LensColors.SurfaceDark)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.navigateTo(AppScreen.CAMERA) }) {
                    Icon(Icons.Rounded.ArrowForward, contentDescription = "رجوع", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "معرض عدسة برو",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "DCIM/LensPro · ${items.size} عنصر",
                        color = LensColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = LensColors.TextMuted,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "لا توجد صور أو فيديوهات بعد",
                            color = LensColors.TextSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "التقط أول صورة لك وستظهر هنا بأعلى دقة",
                            color = LensColors.TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                ) {
                    itemsIndexed(items, key = { _, it -> "${it.isVideo}_${it.id}" }) { index, item ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(LensColors.SurfaceElevated)
                                .clickable { viewerIndex = index }
                        ) {
                            AsyncImage(
                                model = item.uri,
                                contentDescription = item.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (item.isVideo) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(5.dp)
                                        .background(Color(0xAA000000), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = LensColors.Gold,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = CameraViewModel.formatDuration((item.durationMs / 1000L).toInt()),
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Full-screen Media Viewer Overlay
        viewerIndex?.let { startIndex ->
            if (items.isNotEmpty()) {
                val safeStart = startIndex.coerceIn(0, items.lastIndex)
                val pagerState = rememberPagerState(initialPage = safeStart) { items.size }
                val activeItem = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val item = items[page]
                        var scale by remember { mutableFloatStateOf(1f) }
                        var pan by remember { mutableStateOf(Offset.Zero) }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(item.id) {
                                    detectTransformGestures { _, panChange, zoomChange, _ ->
                                        val next = (scale * zoomChange).coerceIn(1f, 4f)
                                        scale = next
                                        pan = if (next > 1f) pan + panChange else Offset.Zero
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = item.uri,
                                contentDescription = item.displayName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = pan.x,
                                        translationY = pan.y
                                    )
                            )
                            if (item.isVideo) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xAA000000))
                                        .border(1.5.dp, LensColors.Gold, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "فيديو",
                                        tint = LensColors.Gold,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Viewer Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0x99000000))
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .align(Alignment.TopCenter),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewerIndex = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                        }
                        Text(
                            text = activeItem.displayName,
                            color = Color.White,
                            fontSize = 13.sp,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showExifFor = activeItem }) {
                            Icon(Icons.Rounded.Info, contentDescription = "بيانات EXIF", tint = LensColors.Gold)
                        }
                    }

                    // Viewer Bottom Actions
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xAA080A0F))
                            .navigationBarsPadding()
                            .padding(vertical = 10.dp)
                            .align(Alignment.BottomCenter),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!activeItem.isVideo) {
                            ViewerActionButton(
                                icon = Icons.Rounded.Edit,
                                label = "تعديل",
                                tint = LensColors.Gold,
                                onClick = {
                                    viewerIndex = null
                                    viewModel.openEditor(activeItem)
                                }
                            )
                        }
                        ViewerActionButton(
                            icon = Icons.Rounded.Share,
                            label = "مشاركة",
                            tint = Color.White,
                            onClick = { viewModel.mediaRepository.shareMedia(activeItem) }
                        )
                        ViewerActionButton(
                            icon = Icons.Rounded.Info,
                            label = "EXIF",
                            tint = Color.White,
                            onClick = { showExifFor = activeItem }
                        )
                        ViewerActionButton(
                            icon = Icons.Rounded.Delete,
                            label = "حذف",
                            tint = LensColors.RecordRed,
                            onClick = { confirmDelete = activeItem }
                        )
                    }
                }
            } else {
                viewerIndex = null
            }
        }
    }

    // EXIF Bottom Sheet
    if (showExifFor != null && exifDetails != null) {
        val info = exifDetails!!
        ModalBottomSheet(
            onDismissRequest = { showExifFor = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LensColors.SurfaceDark,
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "بيانات الصورة التقنية (EXIF)",
                    color = LensColors.Gold,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                ExifRow("الدقة", "${info.resolution} (${info.megapixels})")
                ExifRow("حجم الملف", info.fileSize)
                ExifRow("الفلتر المطبق", info.filterApplied)
                ExifRow("الحساسية (ISO)", info.iso)
                ExifRow("سرعة الغالق", info.shutterSpeed)
                ExifRow("فتحة العدسة", info.aperture)
                ExifRow("البعد البؤري", info.focalLength)
                ExifRow("الفلاش", info.flash)
                ExifRow("فضاء الألوان", info.colorSpace)
                ExifRow("الجهاز", info.deviceModel)
                ExifRow("التاريخ", info.dateTaken)
            }
        }
    }

    // Delete Confirmation Dialog
    confirmDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = LensColors.SurfaceElevated,
            title = { Text("حذف العنصر؟", color = Color.White) },
            text = { Text("سيتم حذف هذا الملف نهائياً من الجهاز.", color = LensColors.TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteMedia(target)
                        confirmDelete = null
                        viewerIndex = null
                    }
                ) {
                    Text("حذف", color = LensColors.RecordRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) {
                    Text("إلغاء", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun ViewerActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(text = label, color = tint, fontSize = 11.sp)
    }
}

@Composable
private fun ExifRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = LensColors.TextSecondary, fontSize = 13.sp)
            Text(text = value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Divider(color = LensColors.BorderSubtle, thickness = 0.6.dp)
    }
}
