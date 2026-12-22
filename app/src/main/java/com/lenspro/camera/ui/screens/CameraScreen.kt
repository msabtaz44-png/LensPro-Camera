package com.lenspro.camera.ui.screens

import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lenspro.camera.data.AppScreen
import com.lenspro.camera.data.AspectRatioOption
import com.lenspro.camera.data.CameraMode
import com.lenspro.camera.ui.components.CameraTopBar
import com.lenspro.camera.ui.components.CompositionGridOverlay
import com.lenspro.camera.ui.components.CountdownOverlay
import com.lenspro.camera.ui.components.FilterTray
import com.lenspro.camera.ui.components.FocusReticleOverlay
import com.lenspro.camera.ui.components.HorizonLevelOverlay
import com.lenspro.camera.ui.components.LiveHistogramBadge
import com.lenspro.camera.ui.components.ModeAndShutterBar
import com.lenspro.camera.ui.components.ProControlsDrawer
import com.lenspro.camera.ui.components.RecordingIndicatorPill
import com.lenspro.camera.ui.components.ToastPill
import com.lenspro.camera.ui.components.ZoomPillBar
import com.lenspro.camera.ui.theme.LensColors
import com.lenspro.camera.viewmodel.CameraViewModel
import kotlinx.coroutines.delay

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val mode by viewModel.cameraMode.collectAsStateWithLifecycle()
    val isFront by viewModel.isFrontCamera.collectAsStateWithLifecycle()
    val flash by viewModel.flashOption.collectAsStateWithLifecycle()
    val timer by viewModel.timerOption.collectAsStateWithLifecycle()
    val countdown by viewModel.countdownSeconds.collectAsStateWithLifecycle()
    val recordAudio by viewModel.recordAudio.collectAsStateWithLifecycle()
    val recordingSec by viewModel.recordingDurationSec.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val isPaused by viewModel.isRecordingPaused.collectAsStateWithLifecycle()
    val isCapturing by viewModel.isCapturing.collectAsStateWithLifecycle()
    val shutterFlashSeq by viewModel.shutterFlashSeq.collectAsStateWithLifecycle()

    val selectedFilterId by viewModel.selectedFilterId.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val filterIntensity by viewModel.filterIntensity.collectAsStateWithLifecycle()
    val customGrading by viewModel.customGrading.collectAsStateWithLifecycle()
    val showFilterTray by viewModel.showFilterTray.collectAsStateWithLifecycle()
    val showProDrawer by viewModel.showProDrawer.collectAsStateWithLifecycle()
    val proSettings by viewModel.proSettings.collectAsStateWithLifecycle()

    val hw by viewModel.hardwareDetails.collectAsStateWithLifecycle()
    val zoom by viewModel.zoomRatio.collectAsStateWithLifecycle()
    val histogram by viewModel.histogramBins.collectAsStateWithLifecycle()
    val extLabel by viewModel.activeExtensionLabel.collectAsStateWithLifecycle()
    val roll by viewModel.rollDegrees.collectAsStateWithLifecycle()
    val toast by viewModel.toastMessage.collectAsStateWithLifecycle()
    val galleryItems by viewModel.galleryItems.collectAsStateWithLifecycle()

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
        }
    }

    var focusOffset by remember { mutableStateOf<Offset?>(null) }
    val flashAlpha = remember { Animatable(0f) }

    // Start/stop horizon spirit level sensor
    DisposableEffect(prefs.showLevel) {
        if (prefs.showLevel) viewModel.horizonSensor.start() else viewModel.horizonSensor.stop()
        onDispose { viewModel.horizonSensor.stop() }
    }

    // Bind camera whenever key mode/lens/ratio/quality changes
    LaunchedEffect(
        mode,
        isFront,
        prefs.aspectRatio,
        prefs.jpegQuality,
        prefs.videoQuality,
        prefs.showHistogram
    ) {
        viewModel.cameraController.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            mode = mode,
            isFrontCamera = isFront,
            flashOption = flash,
            prefs = prefs,
            proSettings = proSettings,
            onError = { msg -> viewModel.showToast(msg) }
        )
    }

    // Auto-clear focus reticle after 2.4s
    LaunchedEffect(focusOffset) {
        if (focusOffset != null) {
            delay(2400L)
            focusOffset = null
        }
    }

    // Shutter flash animation
    LaunchedEffect(shutterFlashSeq) {
        if (shutterFlashSeq > 0) {
            flashAlpha.snapTo(0.85f)
            flashAlpha.animateTo(0f, animationSpec = tween(220))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LensColors.VoidBlack)
    ) {
        // Viewfinder Surface (supports 1:1 framed preview or full edge-to-edge)
        val previewModifier = when (prefs.aspectRatio) {
            AspectRatioOption.RATIO_1_1 -> Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .align(Alignment.Center)
            else -> Modifier.fillMaxSize()
        }

        Box(
            modifier = previewModifier
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, gestureZoom, _ ->
                        if (gestureZoom != 1f) {
                            viewModel.cameraController.scaleZoom(gestureZoom)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (showFilterTray || showProDrawer) {
                            viewModel.closeDrawers()
                        }
                        focusOffset = offset
                        viewModel.cameraController.focusAt(offset.x, offset.y, previewView)
                    }
                }
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // Composition grid lines
            CompositionGridOverlay(gridMode = prefs.gridMode)

            // Horizon spirit level
            if (prefs.showLevel && mode != CameraMode.VIDEO) {
                HorizonLevelOverlay(
                    rollDegrees = roll,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Tap-to-focus reticle
            FocusReticleOverlay(focusOffset = focusOffset)

            // Shutter flash blink
            if (flashAlpha.value > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = flashAlpha.value))
                )
            }
        }

        // Top Bar
        CameraTopBar(
            mode = mode,
            flashOption = flash,
            timerOption = timer,
            aspectRatio = prefs.aspectRatio,
            gridMode = prefs.gridMode,
            videoQuality = prefs.videoQuality,
            videoFps = prefs.videoFps,
            recordAudio = recordAudio,
            maxMegapixels = hw.maxMegapixels,
            activeExtensionLabel = extLabel,
            onFlashClick = viewModel::cycleFlash,
            onTimerClick = viewModel::cycleTimer,
            onAspectClick = viewModel::cycleAspectRatio,
            onGridClick = viewModel::cycleGrid,
            onAudioToggle = {
                if (!hasAudioPermission) {
                    onRequestAudioPermission()
                } else {
                    viewModel.toggleRecordAudio()
                }
            },
            onSettingsClick = { viewModel.navigateTo(AppScreen.SETTINGS) },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Sub-top overlay row: Recording pill / Active filter badge / Live Histogram
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 88.dp, start = 14.dp, end = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isRecording) {
                    RecordingIndicatorPill(durationSec = recordingSec, isPaused = isPaused)
                } else if (selectedFilterId != "original") {
                    val preset = viewModel.selectedPreset()
                    Box(
                        modifier = Modifier
                            .background(Color(0x9912151E), RoundedCornerShape(10.dp))
                            .border(0.8.dp, LensColors.GoldDim, RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "فلتر: ${preset.nameAr}",
                            color = LensColors.Gold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (prefs.showHistogram && mode != CameraMode.VIDEO) {
                LiveHistogramBadge(bins = histogram)
            }
        }

        // Countdown Overlay
        CountdownOverlay(
            seconds = countdown,
            modifier = Modifier.align(Alignment.Center)
        )

        // Toast pill
        ToastPill(
            message = toast,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 136.dp)
        )

        // Bottom Controls Stack
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Zoom pills when drawers are closed
            AnimatedVisibility(visible = !showFilterTray && !showProDrawer) {
                ZoomPillBar(
                    currentZoom = zoom,
                    minZoom = hw.minZoom,
                    maxZoom = hw.maxZoom,
                    onSelectZoom = { viewModel.cameraController.setZoomRatio(it) },
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }

            // Expandable Pro Manual Controls Drawer
            AnimatedVisibility(
                visible = showProDrawer && mode != CameraMode.VIDEO && !isRecording,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
                ProControlsDrawer(
                    proSettings = proSettings,
                    hardware = hw,
                    onUpdatePro = viewModel::updateProSettings,
                    onResetPro = viewModel::resetProSettings
                )
            }

            // Expandable Filter & Live Color Grading Tray
            AnimatedVisibility(
                visible = showFilterTray && !isRecording,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
                FilterTray(
                    selectedFilterId = selectedFilterId,
                    selectedCategory = selectedCategory,
                    filterIntensity = filterIntensity,
                    customGrading = customGrading,
                    onSelectFilter = viewModel::selectFilter,
                    onSelectCategory = viewModel::selectCategory,
                    onIntensityChange = viewModel::setFilterIntensity,
                    onUpdateGrading = viewModel::updateCustomGrading,
                    onResetGrading = viewModel::resetFilterAdjustments
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            ModeAndShutterBar(
                currentMode = mode,
                isRecording = isRecording,
                isRecordingPaused = isPaused,
                isCapturing = isCapturing,
                showFilterTray = showFilterTray,
                showProDrawer = showProDrawer,
                hasActiveFilter = selectedFilterId != "original",
                latestMedia = galleryItems.firstOrNull(),
                onModeSelect = viewModel::setMode,
                onShutterClick = { viewModel.onShutterPressed(hasAudioPermission) },
                onPauseVideoClick = { viewModel.cameraController.togglePauseVideo() },
                onGalleryClick = { viewModel.navigateTo(AppScreen.GALLERY) },
                onFlipCamera = viewModel::switchCamera,
                onToggleFilters = viewModel::toggleFilterTray,
                onTogglePro = viewModel::toggleProDrawer
            )
        }
    }
}
