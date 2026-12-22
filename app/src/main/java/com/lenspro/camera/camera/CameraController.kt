package com.lenspro.camera.camera

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.hardware.camera2.CaptureRequest
import android.media.MediaActionSound
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.Range
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.lenspro.camera.data.AspectRatioOption
import com.lenspro.camera.data.CameraHardwareDetails
import com.lenspro.camera.data.CameraMode
import com.lenspro.camera.data.ColorGradingParams
import com.lenspro.camera.data.FlashOption
import com.lenspro.camera.data.MediaRepository
import com.lenspro.camera.data.ProCameraSettings
import com.lenspro.camera.data.UserCameraPreferences
import com.lenspro.camera.data.VideoQualityOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
class CameraController(
    private val context: Context,
    private val mediaRepository: MediaRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val analyzerExecutor = Executors.newSingleThreadExecutor()
    private val captureExecutor = Executors.newSingleThreadExecutor()

    private var cameraProvider: ProcessCameraProvider? = null
    private var extensionsManager: ExtensionsManager? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null

    private var glProcessor: LiveGlSurfaceProcessor? = null
    private var useGlEffect = true

    private val actionSound = MediaActionSound().apply {
        load(MediaActionSound.SHUTTER_CLICK)
        load(MediaActionSound.START_VIDEO_RECORDING)
        load(MediaActionSound.STOP_VIDEO_RECORDING)
    }

    private val _zoomState = MutableStateFlow(1f)
    val zoomState: StateFlow<Float> = _zoomState.asStateFlow()

    private val _histogramBins = MutableStateFlow(FloatArray(32))
    val histogramBins: StateFlow<FloatArray> = _histogramBins.asStateFlow()

    private val _hardwareDetails = MutableStateFlow(CameraHardwareDetails())
    val hardwareDetails: StateFlow<CameraHardwareDetails> = _hardwareDetails.asStateFlow()

    private val _activeExtensionLabel = MutableStateFlow<String?>(null)
    val activeExtensionLabel: StateFlow<String?> = _activeExtensionLabel.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isRecordingPaused = MutableStateFlow(false)
    val isRecordingPaused: StateFlow<Boolean> = _isRecordingPaused.asStateFlow()

    private var lastHistogramMs = 0L
    private var lastPreviewView: PreviewView? = null
    private var lastLifecycleOwner: LifecycleOwner? = null
    private var currentGrading = ColorGradingParams()

    fun updateFilterGrading(params: ColorGradingParams) {
        currentGrading = params
        glProcessor?.updateParams(params)
    }

    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: CameraMode,
        isFrontCamera: Boolean,
        flashOption: FlashOption,
        prefs: UserCameraPreferences,
        proSettings: ProCameraSettings,
        onError: (String) -> Unit
    ) {
        lastPreviewView = previewView
        lastLifecycleOwner = lifecycleOwner

        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                cameraProvider = provider
                val extFuture = ExtensionsManager.getInstanceAsync(context, provider)
                extFuture.addListener({
                    extensionsManager = runCatching { extFuture.get() }.getOrNull()
                    bindUseCasesInternal(
                        provider = provider,
                        lifecycleOwner = lifecycleOwner,
                        previewView = previewView,
                        mode = mode,
                        isFrontCamera = isFrontCamera,
                        flashOption = flashOption,
                        prefs = prefs,
                        proSettings = proSettings,
                        onError = onError
                    )
                }, ContextCompat.getMainExecutor(context))
            }.onFailure { err ->
                Log.e("LensProCam", "CameraProvider init error", err)
                onError("تعذر تشغيل الكاميرا: ${err.localizedMessage ?: "خطأ غير معروف"}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bindUseCasesInternal(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: CameraMode,
        isFrontCamera: Boolean,
        flashOption: FlashOption,
        prefs: UserCameraPreferences,
        proSettings: ProCameraSettings,
        onError: (String) -> Unit
    ) {
        val baseSelector = if (isFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        val extMgr = extensionsManager
        val hasHdr = extMgr?.isExtensionAvailable(baseSelector, ExtensionMode.HDR) == true
        val hasNight = extMgr?.isExtensionAvailable(baseSelector, ExtensionMode.NIGHT) == true
        val hasBokeh = extMgr?.isExtensionAvailable(baseSelector, ExtensionMode.BOKEH) == true

        _hardwareDetails.value = CameraHardwareInfo.inspect(
            context = context,
            isFrontCamera = isFrontCamera,
            hasHdrExt = hasHdr,
            hasNightExt = hasNight,
            hasBokehExt = hasBokeh
        )

        val (selector, extLabel) = when {
            mode == CameraMode.HDR && hasHdr && extMgr != null ->
                extMgr.getExtensionEnabledCameraSelector(baseSelector, ExtensionMode.HDR) to "HDR+"
            mode == CameraMode.NIGHT && hasNight && extMgr != null ->
                extMgr.getExtensionEnabledCameraSelector(baseSelector, ExtensionMode.NIGHT) to "ليلي ذكي"
            mode == CameraMode.PORTRAIT && hasBokeh && extMgr != null ->
                extMgr.getExtensionEnabledCameraSelector(baseSelector, ExtensionMode.BOKEH) to "بورتريه"
            else -> baseSelector to null
        }
        _activeExtensionLabel.value = extLabel

        val ratioStrategy = when (prefs.aspectRatio) {
            AspectRatioOption.RATIO_16_9 -> AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
            AspectRatioOption.RATIO_4_3, AspectRatioOption.RATIO_1_1, AspectRatioOption.FULL ->
                AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
        }

        val resSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(ratioStrategy)
            .setResolutionStrategy(
                if (prefs.preferMaxResolution) ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY
                else ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY
            )
            .build()

        val previewUseCase = Preview.Builder()
            .setResolutionSelector(resSelector)
            .build()
            .also { it.setSurfaceProvider(previewView.surfaceProvider) }
        preview = previewUseCase

        val useCaseGroupBuilder = UseCaseGroup.Builder().addUseCase(previewUseCase)

        if (mode == CameraMode.VIDEO) {
            val preferredQuality = when (prefs.videoQuality) {
                VideoQualityOption.UHD_4K -> Quality.UHD
                VideoQualityOption.FHD_1080 -> Quality.FHD
                VideoQualityOption.HD_720 -> Quality.HD
            }
            val qualitySelector = QualitySelector.fromOrderedList(
                listOf(preferredQuality, Quality.FHD, Quality.HD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
            )
            val recorder = Recorder.Builder()
                .setQualitySelector(qualitySelector)
                .build()
            val videoCap = VideoCapture.withOutput(recorder)
            videoCapture = videoCap
            imageCapture = null
            imageAnalysis = null
            useCaseGroupBuilder.addUseCase(videoCap)
        } else {
            val flashMode = when (flashOption) {
                FlashOption.ON -> ImageCapture.FLASH_MODE_ON
                FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
                FlashOption.OFF, FlashOption.TORCH -> ImageCapture.FLASH_MODE_OFF
            }
            val captureMode = when (mode) {
                CameraMode.NIGHT, CameraMode.HDR, CameraMode.PRO ->
                    ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                else -> ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
            }
            val imgCap = ImageCapture.Builder()
                .setResolutionSelector(resSelector)
                .setCaptureMode(captureMode)
                .setJpegQuality(prefs.jpegQuality.coerceIn(75, 100))
                .setFlashMode(flashMode)
                .build()
            imageCapture = imgCap
            videoCapture = null
            useCaseGroupBuilder.addUseCase(imgCap)

            // Live histogram analysis (throttled ~8 fps so zero lag)
            if (prefs.showHistogram && extLabel == null) {
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setTargetAspectRatio(
                        if (prefs.aspectRatio == AspectRatioOption.RATIO_16_9) AspectRatio.RATIO_16_9
                        else AspectRatio.RATIO_4_3
                    )
                    .build()
                    .also { it.setAnalyzer(analyzerExecutor, ::analyzeHistogram) }
                imageAnalysis = analysis
                useCaseGroupBuilder.addUseCase(analysis)
            } else {
                imageAnalysis = null
            }
        }

        // Attach OpenGL ES 2.0 real-time filter processor for preview when supported
        if (useGlEffect && extLabel == null && mode != CameraMode.VIDEO) {
            val processor = glProcessor ?: LiveGlSurfaceProcessor {
                useGlEffect = false
                glProcessor?.release()
                glProcessor = null
            }.also {
                glProcessor = it
                it.updateParams(currentGrading)
            }
            val effect = object : CameraEffect(
                PREVIEW,
                processor.glExecutor,
                processor,
                { err ->
                    Log.w("LensProCam", "CameraEffect fallback triggered", err)
                    useGlEffect = false
                }
            ) {}
            useCaseGroupBuilder.addEffect(effect)
        }

        try {
            provider.unbindAll()
            val boundCamera = provider.bindToLifecycle(
                lifecycleOwner,
                selector,
                useCaseGroupBuilder.build()
            )
            camera = boundCamera

            boundCamera.cameraInfo.zoomState.observe(lifecycleOwner) { zs ->
                _zoomState.value = zs.zoomRatio
            }

            applyFlashAndTorch(flashOption)
            applyProSettings(proSettings)
        } catch (t: Throwable) {
            Log.w("LensProCam", "Bind failed, retrying without GL effect", t)
            if (useGlEffect) {
                useGlEffect = false
                bindUseCasesInternal(
                    provider = provider,
                    lifecycleOwner = lifecycleOwner,
                    previewView = previewView,
                    mode = mode,
                    isFrontCamera = isFrontCamera,
                    flashOption = flashOption,
                    prefs = prefs,
                    proSettings = proSettings,
                    onError = onError
                )
            } else {
                onError("تعذر تشغيل وضع التصوير: ${t.localizedMessage ?: "خطأ"}")
            }
        }
    }

    private fun analyzeHistogram(image: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastHistogramMs < 120L) {
            image.close()
            return
        }
        lastHistogramMs = now

        runCatching {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val rowStride = plane.rowStride
            val width = image.width
            val height = image.height
            val bins = IntArray(32)
            val step = 12
            var maxCount = 1

            var y = 0
            while (y < height) {
                var x = 0
                val rowStart = y * rowStride
                while (x < width) {
                    val idx = rowStart + x
                    if (idx < buffer.limit()) {
                        val luma = buffer.get(idx).toInt() and 0xFF
                        val bin = (luma * 31) / 255
                        val c = ++bins[bin]
                        if (c > maxCount) maxCount = c
                    }
                    x += step
                }
                y += step
            }

            val normalized = FloatArray(32) { i -> bins[i].toFloat() / maxCount.toFloat() }
            _histogramBins.value = normalized
        }
        image.close()
    }

    fun setZoomRatio(ratio: Float) {
        val cam = camera ?: return
        val zs = cam.cameraInfo.zoomState.value
        val minZ = zs?.minZoomRatio ?: 1f
        val maxZ = zs?.maxZoomRatio ?: 8f
        cam.cameraControl.setZoomRatio(ratio.coerceIn(minZ, maxZ))
    }

    fun scaleZoom(scaleFactor: Float) {
        val current = _zoomState.value
        setZoomRatio(current * scaleFactor)
    }

    fun focusAt(x: Float, y: Float, previewView: PreviewView) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
        )
            .setAutoCancelDuration(4, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    fun applyFlashAndTorch(flashOption: FlashOption) {
        val cam = camera ?: return
        val hasFlash = cam.cameraInfo.hasFlashUnit()
        if (!hasFlash) return

        cam.cameraControl.enableTorch(flashOption == FlashOption.TORCH)
        imageCapture?.flashMode = when (flashOption) {
            FlashOption.ON -> ImageCapture.FLASH_MODE_ON
            FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
            FlashOption.OFF, FlashOption.TORCH -> ImageCapture.FLASH_MODE_OFF
        }
    }

    fun setExposureCompensationIndex(index: Int) {
        val cam = camera ?: return
        val range: Range<Int> = cam.cameraInfo.exposureState.exposureCompensationRange
        cam.cameraControl.setExposureCompensationIndex(index.coerceIn(range.lower, range.upper))
    }

    fun applyProSettings(settings: ProCameraSettings) {
        val cam = camera ?: return
        val hw = _hardwareDetails.value
        runCatching {
            val c2 = Camera2CameraControl.from(cam.cameraControl)
            val builder = CaptureRequestOptions.Builder()

            // Noise reduction & edge enhancement HQ for maximum sharpness/cleanliness
            builder.setCaptureRequestOption(
                CaptureRequest.NOISE_REDUCTION_MODE,
                if (settings.noiseReductionHq) CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY
                else CaptureRequest.NOISE_REDUCTION_MODE_FAST
            )
            builder.setCaptureRequestOption(
                CaptureRequest.EDGE_MODE,
                if (settings.edgeEnhancementHq) CaptureRequest.EDGE_MODE_HIGH_QUALITY
                else CaptureRequest.EDGE_MODE_FAST
            )

            // OIS
            if (hw.supportsOis) {
                builder.setCaptureRequestOption(
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                    if (settings.opticalStabilization) CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON
                    else CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF
                )
            }

            // White Balance
            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                settings.whiteBalance.awbMode
            )

            // Manual ISO & Shutter
            if (settings.manualEnabled && (settings.iso != null || settings.shutterSpeedNs != null)) {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_OFF
                )
                builder.setCaptureRequestOption(
                    CaptureRequest.SENSOR_SENSITIVITY,
                    (settings.iso ?: hw.minIso.coerceAtLeast(100)).coerceIn(hw.minIso, hw.maxIso)
                )
                builder.setCaptureRequestOption(
                    CaptureRequest.SENSOR_EXPOSURE_TIME,
                    (settings.shutterSpeedNs ?: 16_666_667L).coerceIn(hw.minExposureTimeNs, hw.maxExposureTimeNs)
                )
            } else {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CaptureRequest.CONTROL_AE_MODE_ON
                )
                setExposureCompensationIndex(settings.exposureCompensationIndex)
            }

            // Manual Focus Distance
            if (settings.manualEnabled && settings.focusDistance != null && hw.minFocusDistance > 0f) {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_OFF
                )
                builder.setCaptureRequestOption(
                    CaptureRequest.LENS_FOCUS_DISTANCE,
                    settings.focusDistance.coerceIn(0f, hw.minFocusDistance)
                )
            } else {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                )
            }

            c2.captureRequestOptions = builder.build()
        }.onFailure { err ->
            Log.w("LensProCam", "Camera2Interop pro settings skipped", err)
        }
    }

    fun capturePhoto(
        filterName: String,
        grading: ColorGradingParams,
        isFrontCamera: Boolean,
        prefs: UserCameraPreferences,
        onSaved: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        val cap = imageCapture ?: run {
            onError("الكاميرا ليست جاهزة للالتقاط")
            return
        }

        if (prefs.shutterSound) {
            runCatching { actionSound.play(MediaActionSound.SHUTTER_CLICK) }
        }

        cap.takePicture(
            captureExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    scope.launch {
                        val savedUri = withContext(Dispatchers.Default) {
                            processAndSaveCapturedImage(
                                image = image,
                                filterName = filterName,
                                grading = grading,
                                isFrontCamera = isFrontCamera,
                                prefs = prefs
                            )
                        }
                        if (savedUri != null) {
                            onSaved(savedUri)
                        } else {
                            onError("فشل حفظ الصورة")
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    scope.launch {
                        onError("خطأ أثناء التصوير: ${exception.localizedMessage ?: "غير معروف"}")
                    }
                }
            }
        )
    }

    private suspend fun processAndSaveCapturedImage(
        image: ImageProxy,
        filterName: String,
        grading: ColorGradingParams,
        isFrontCamera: Boolean,
        prefs: UserCameraPreferences
    ): Uri? {
        return try {
            val rotation = image.imageInfo.rotationDegrees
            val plane = image.planes[0]
            val buffer = plane.buffer
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)

            val exifMap = mediaRepository.readExifSummaryFromBytes(bytes)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null

            // Rotate and mirror properly
            val oriented = if (rotation != 0 || (isFrontCamera && prefs.mirrorFrontCamera)) {
                val m = android.graphics.Matrix().apply {
                    if (rotation != 0) postRotate(rotation.toFloat())
                    if (isFrontCamera && prefs.mirrorFrontCamera) postScale(-1f, 1f)
                }
                val res = android.graphics.Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
                if (res !== decoded) decoded.recycle()
                res
            } else {
                decoded
            }

            // Optional 1:1 square center crop
            val cropped = if (prefs.aspectRatio == AspectRatioOption.RATIO_1_1 && oriented.width != oriented.height) {
                val size = minOf(oriented.width, oriented.height)
                val x = (oriented.width - size) / 2
                val y = (oriented.height - size) / 2
                val sq = android.graphics.Bitmap.createBitmap(oriented, x, y, size, size)
                if (sq !== oriented) oriented.recycle()
                sq
            } else {
                oriented
            }

            // Bake full-resolution GLSL shader filter into final pixels
            val filtered = if (!grading.isIdentity()) {
                val out = HighResBitmapFilterProcessor.process(cropped, grading)
                if (out !== cropped) cropped.recycle()
                out
            } else {
                cropped
            }

            val hw = _hardwareDetails.value
            val iso = exifMap["iso"]?.toIntOrNull()
            val expNs = exifMap["exp"]?.toDoubleOrNull()?.let { (it * 1_000_000_000.0).toLong() }
            val aperture = exifMap["fnum"]?.toFloatOrNull() ?: hw.aperture.takeIf { it > 0f }
            val focal = hw.focalLengthMm.takeIf { it > 0f }

            val uri = mediaRepository.saveBitmapJpeg(
                bitmap = filtered,
                quality = prefs.jpegQuality,
                filterName = filterName,
                iso = iso,
                exposureTimeNs = expNs,
                aperture = aperture,
                focalLengthMm = focal,
                orientationDeg = 0,
                mirrorHorizontal = false,
                prefix = "LENS"
            )
            filtered.recycle()
            uri
        } catch (t: Throwable) {
            Log.e("LensProCam", "Capture processing failed", t)
            null
        } finally {
            image.close()
        }
    }

    @SuppressLint("MissingPermission")
    fun toggleVideoRecording(
        recordAudio: Boolean,
        shutterSound: Boolean,
        onSaved: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        val current = activeRecording
        if (current != null) {
            current.stop()
            activeRecording = null
            if (shutterSound) {
                runCatching { actionSound.play(MediaActionSound.STOP_VIDEO_RECORDING) }
            }
            return
        }

        val cap = videoCapture ?: run {
            onError("وضع الفيديو غير جاهز")
            return
        }

        val fileName = "VID_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4"
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, MediaRepository.RELATIVE_DIR)
            }
        }
        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(contentValues).build()

        var pending = cap.output.prepareRecording(context, outputOptions)
        if (recordAudio) {
            pending = pending.withAudioEnabled()
        }

        if (shutterSound) {
            runCatching { actionSound.play(MediaActionSound.START_VIDEO_RECORDING) }
        }

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    _isRecording.value = true
                    _isRecordingPaused.value = false
                }
                is VideoRecordEvent.Pause -> {
                    _isRecordingPaused.value = true
                }
                is VideoRecordEvent.Resume -> {
                    _isRecordingPaused.value = false
                }
                is VideoRecordEvent.Finalize -> {
                    _isRecording.value = false
                    _isRecordingPaused.value = false
                    activeRecording = null
                    if (!event.hasError()) {
                        onSaved(event.outputResults.outputUri)
                    } else {
                        onError("انتهى التسجيل بخطأ: ${event.error}")
                    }
                }
            }
        }
    }

    fun togglePauseVideo() {
        val rec = activeRecording ?: return
        if (_isRecordingPaused.value) {
            rec.resume()
        } else {
            rec.pause()
        }
    }

    fun isUsingGlEffect(): Boolean = useGlEffect && glProcessor != null

    fun release() {
        activeRecording?.stop()
        activeRecording = null
        glProcessor?.release()
        glProcessor = null
        runCatching { cameraProvider?.unbindAll() }
        analyzerExecutor.shutdown()
        captureExecutor.shutdown()
        runCatching { actionSound.release() }
    }
}
