package com.lenspro.camera.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lenspro.camera.camera.CameraController
import com.lenspro.camera.camera.HorizonSensor
import com.lenspro.camera.data.AppScreen
import com.lenspro.camera.data.AspectRatioOption
import com.lenspro.camera.data.CameraHardwareDetails
import com.lenspro.camera.data.CameraMode
import com.lenspro.camera.data.ColorGradingParams
import com.lenspro.camera.data.FilterCategory
import com.lenspro.camera.data.FilterPreset
import com.lenspro.camera.data.FilterPresets
import com.lenspro.camera.data.FlashOption
import com.lenspro.camera.data.GridMode
import com.lenspro.camera.data.MediaItem
import com.lenspro.camera.data.MediaRepository
import com.lenspro.camera.data.ProCameraSettings
import com.lenspro.camera.data.SettingsStore
import com.lenspro.camera.data.TimerOption
import com.lenspro.camera.data.UserCameraPreferences
import com.lenspro.camera.data.VideoQualityOption
import com.lenspro.camera.data.WhiteBalancePreset
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CameraViewModel(app: Application) : AndroidViewModel(app) {
    val mediaRepository = MediaRepository(app)
    private val settingsStore = SettingsStore(app)
    val cameraController = CameraController(app, mediaRepository)
    val horizonSensor = HorizonSensor(app)

    val preferences: StateFlow<UserCameraPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserCameraPreferences())

    val hardwareDetails: StateFlow<CameraHardwareDetails> = cameraController.hardwareDetails
    val zoomRatio: StateFlow<Float> = cameraController.zoomState
    val histogramBins: StateFlow<FloatArray> = cameraController.histogramBins
    val activeExtensionLabel: StateFlow<String?> = cameraController.activeExtensionLabel
    val isRecording: StateFlow<Boolean> = cameraController.isRecording
    val isRecordingPaused: StateFlow<Boolean> = cameraController.isRecordingPaused
    val rollDegrees: StateFlow<Float> = horizonSensor.rollDegrees

    private val _currentScreen = MutableStateFlow(AppScreen.CAMERA)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _cameraMode = MutableStateFlow(CameraMode.PHOTO)
    val cameraMode: StateFlow<CameraMode> = _cameraMode.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(false)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _flashOption = MutableStateFlow(FlashOption.AUTO)
    val flashOption: StateFlow<FlashOption> = _flashOption.asStateFlow()

    private val _timerOption = MutableStateFlow(TimerOption.OFF)
    val timerOption: StateFlow<TimerOption> = _timerOption.asStateFlow()

    private val _countdownSeconds = MutableStateFlow(0)
    val countdownSeconds: StateFlow<Int> = _countdownSeconds.asStateFlow()

    private val _recordAudio = MutableStateFlow(true)
    val recordAudio: StateFlow<Boolean> = _recordAudio.asStateFlow()

    private val _recordingDurationSec = MutableStateFlow(0)
    val recordingDurationSec: StateFlow<Int> = _recordingDurationSec.asStateFlow()

    private val _selectedFilterId = MutableStateFlow("original")
    val selectedFilterId: StateFlow<String> = _selectedFilterId.asStateFlow()

    private val _selectedCategory = MutableStateFlow(FilterCategory.ALL)
    val selectedCategory: StateFlow<FilterCategory> = _selectedCategory.asStateFlow()

    private val _filterIntensity = MutableStateFlow(1f)
    val filterIntensity: StateFlow<Float> = _filterIntensity.asStateFlow()

    private val _customGrading = MutableStateFlow(ColorGradingParams())
    val customGrading: StateFlow<ColorGradingParams> = _customGrading.asStateFlow()

    private val _effectiveGrading = MutableStateFlow(ColorGradingParams())
    val effectiveGrading: StateFlow<ColorGradingParams> = _effectiveGrading.asStateFlow()

    private val _showFilterTray = MutableStateFlow(false)
    val showFilterTray: StateFlow<Boolean> = _showFilterTray.asStateFlow()

    private val _showProDrawer = MutableStateFlow(false)
    val showProDrawer: StateFlow<Boolean> = _showProDrawer.asStateFlow()

    private val _proSettings = MutableStateFlow(ProCameraSettings())
    val proSettings: StateFlow<ProCameraSettings> = _proSettings.asStateFlow()

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val _shutterFlashSeq = MutableStateFlow(0)
    val shutterFlashSeq: StateFlow<Int> = _shutterFlashSeq.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _galleryItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val galleryItems: StateFlow<List<MediaItem>> = _galleryItems.asStateFlow()

    private val _editingItem = MutableStateFlow<MediaItem?>(null)
    val editingItem: StateFlow<MediaItem?> = _editingItem.asStateFlow()

    private var timerJob: Job? = null
    private var recordingTimerJob: Job? = null
    private var toastJob: Job? = null

    init {
        refreshGallery()
        viewModelScope.launch {
            isRecording.collect { recording ->
                if (recording) {
                    startRecordingClock()
                } else {
                    recordingTimerJob?.cancel()
                    _recordingDurationSec.value = 0
                }
            }
        }
    }

    fun selectedPreset(): FilterPreset = FilterPresets.byId(_selectedFilterId.value)

    private fun recomputeGrading() {
        val base = selectedPreset().params.scaled(_filterIntensity.value)
        val combined = base.combineWithAdjustments(_customGrading.value)
        _effectiveGrading.value = combined
        cameraController.updateFilterGrading(combined)
    }

    fun selectFilter(id: String) {
        _selectedFilterId.value = id
        recomputeGrading()
    }

    fun selectCategory(category: FilterCategory) {
        _selectedCategory.value = category
    }

    fun setFilterIntensity(value: Float) {
        _filterIntensity.value = value.coerceIn(0f, 1f)
        recomputeGrading()
    }

    fun updateCustomGrading(transform: (ColorGradingParams) -> ColorGradingParams) {
        _customGrading.value = transform(_customGrading.value)
        recomputeGrading()
    }

    fun resetFilterAdjustments() {
        _customGrading.value = ColorGradingParams()
        _filterIntensity.value = 1f
        recomputeGrading()
    }

    fun toggleFilterTray() {
        val next = !_showFilterTray.value
        _showFilterTray.value = next
        if (next) _showProDrawer.value = false
    }

    fun toggleProDrawer() {
        val next = !_showProDrawer.value
        _showProDrawer.value = next
        if (next) _showFilterTray.value = false
    }

    fun closeDrawers() {
        _showFilterTray.value = false
        _showProDrawer.value = false
    }

    fun setMode(mode: CameraMode) {
        if (_cameraMode.value == mode) return
        _cameraMode.value = mode
        if (mode == CameraMode.PRO) {
            _showProDrawer.value = true
            _showFilterTray.value = false
        } else if (mode == CameraMode.HDR && _selectedFilterId.value == "original") {
            showToast("تم تفعيل وضع HDR+")
        }
        if (mode == CameraMode.VIDEO) {
            _showProDrawer.value = false
            _showFilterTray.value = false
        }
    }

    fun switchCamera() {
        _isFrontCamera.value = !_isFrontCamera.value
    }

    fun cycleFlash() {
        val next = when (_flashOption.value) {
            FlashOption.OFF -> FlashOption.AUTO
            FlashOption.AUTO -> FlashOption.ON
            FlashOption.ON -> FlashOption.TORCH
            FlashOption.TORCH -> FlashOption.OFF
        }
        _flashOption.value = next
        cameraController.applyFlashAndTorch(next)
        showToast("الفلاش: ${next.labelAr}")
    }

    fun cycleTimer() {
        val next = when (_timerOption.value) {
            TimerOption.OFF -> TimerOption.S3
            TimerOption.S3 -> TimerOption.S5
            TimerOption.S5 -> TimerOption.S10
            TimerOption.S10 -> TimerOption.OFF
        }
        _timerOption.value = next
        showToast("المؤقت: ${next.label}")
    }

    fun cycleGrid() {
        val next = when (preferences.value.gridMode) {
            GridMode.OFF -> GridMode.RULE_OF_THIRDS
            GridMode.RULE_OF_THIRDS -> GridMode.GOLDEN_RATIO
            GridMode.GOLDEN_RATIO -> GridMode.CROSSHAIR
            GridMode.CROSSHAIR -> GridMode.OFF
        }
        updatePreferences { it.copy(gridMode = next) }
        showToast("الشبكة: ${next.labelAr}")
    }

    fun cycleAspectRatio() {
        val next = when (preferences.value.aspectRatio) {
            AspectRatioOption.RATIO_4_3 -> AspectRatioOption.RATIO_16_9
            AspectRatioOption.RATIO_16_9 -> AspectRatioOption.RATIO_1_1
            AspectRatioOption.RATIO_1_1 -> AspectRatioOption.FULL
            AspectRatioOption.FULL -> AspectRatioOption.RATIO_4_3
        }
        updatePreferences { it.copy(aspectRatio = next) }
        showToast("نسبة الأبعاد: ${next.label}")
    }

    fun toggleRecordAudio() {
        _recordAudio.value = !_recordAudio.value
        showToast(if (_recordAudio.value) "الصوت: مفعّل" else "الصوت: مكتوم")
    }

    fun updateProSettings(transform: (ProCameraSettings) -> ProCameraSettings) {
        val next = transform(_proSettings.value)
        _proSettings.value = next
        cameraController.applyProSettings(next)
    }

    fun resetProSettings() {
        val defaults = ProCameraSettings()
        _proSettings.value = defaults
        cameraController.applyProSettings(defaults)
        showToast("تمت إعادة الوضع التلقائي")
    }

    fun updatePreferences(transform: (UserCameraPreferences) -> UserCameraPreferences) {
        viewModelScope.launch {
            settingsStore.update(transform)
        }
    }

    fun onShutterPressed(hasAudioPermission: Boolean) {
        if (_cameraMode.value == CameraMode.VIDEO) {
            cameraController.toggleVideoRecording(
                recordAudio = _recordAudio.value && hasAudioPermission,
                shutterSound = preferences.value.shutterSound,
                onSaved = {
                    showToast("تم حفظ الفيديو في DCIM/LensPro")
                    refreshGallery()
                },
                onError = { err -> showToast(err) }
            )
            return
        }

        if (_isCapturing.value) return
        val delaySec = _timerOption.value.seconds
        if (delaySec > 0 && _countdownSeconds.value == 0) {
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                for (s in delaySec downTo 1) {
                    _countdownSeconds.value = s
                    delay(1000L)
                }
                _countdownSeconds.value = 0
                executePhotoCapture()
            }
        } else if (_countdownSeconds.value > 0) {
            timerJob?.cancel()
            _countdownSeconds.value = 0
        } else {
            executePhotoCapture()
        }
    }

    private fun executePhotoCapture() {
        _isCapturing.value = true
        _shutterFlashSeq.value += 1
        val preset = selectedPreset()
        // If HDR mode active without hardware HDR extension, gently boost dynamic range
        val grading = if (_cameraMode.value == CameraMode.HDR && activeExtensionLabel.value == null) {
            _effectiveGrading.value.combineWithAdjustments(ColorGradingParams(hdrBoost = 0.55f, shadows = 0.25f, highlights = -0.2f))
        } else {
            _effectiveGrading.value
        }

        cameraController.capturePhoto(
            filterName = preset.nameAr,
            grading = grading,
            isFrontCamera = _isFrontCamera.value,
            prefs = preferences.value,
            onSaved = {
                _isCapturing.value = false
                showToast("تم حفظ الصورة بدقة عالية")
                refreshGallery()
            },
            onError = { err ->
                _isCapturing.value = false
                showToast(err)
            }
        )
    }

    private fun startRecordingClock() {
        recordingTimerJob?.cancel()
        recordingTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                if (!isRecordingPaused.value) {
                    _recordingDurationSec.value += 1
                }
            }
        }
    }

    fun navigateTo(screen: AppScreen) {
        if (screen == AppScreen.GALLERY) refreshGallery()
        _currentScreen.value = screen
    }

    fun openEditor(item: MediaItem) {
        _editingItem.value = item
        _currentScreen.value = AppScreen.EDITOR
    }

    fun refreshGallery() {
        viewModelScope.launch {
            _galleryItems.value = mediaRepository.loadGalleryMedia()
        }
    }

    fun deleteMedia(item: MediaItem) {
        viewModelScope.launch {
            val ok = mediaRepository.deleteMedia(item)
            if (ok) {
                showToast("تم حذف العنصر")
                refreshGallery()
            } else {
                showToast("تعذر الحذف")
            }
        }
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2200L)
            _toastMessage.value = null
        }
    }

    override fun onCleared() {
        horizonSensor.stop()
        cameraController.release()
        super.onCleared()
    }

    companion object {
        fun formatShutter(ns: Long?): String {
            if (ns == null) return "تلقائي"
            val sec = ns / 1_000_000_000.0
            return when {
                sec >= 0.8 -> String.format(java.util.Locale.US, "%.1f\"", sec)
                else -> "1/${(1.0 / sec).toInt()}"
            }
        }

        fun formatDuration(sec: Int): String {
            val m = sec / 60
            val s = sec % 60
            return String.format(java.util.Locale.US, "%02d:%02d", m, s)
        }

        val commonShutterNs: List<Long> = listOf(
            250_000L,       // 1/4000
            500_000L,       // 1/2000
            1_000_000L,     // 1/1000
            2_000_000L,     // 1/500
            4_000_000L,     // 1/250
            8_000_000L,     // 1/125
            16_666_667L,    // 1/60
            33_333_333L,    // 1/30
            66_666_667L,    // 1/15
            125_000_000L,   // 1/8
            250_000_000L,   // 1/4
            500_000_000L,   // 1/2
            1_000_000_000L  // 1s
        )
    }
}
