package com.lenspro.camera.camera

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaRecorder
import android.os.Build
import android.util.Size
import com.lenspro.camera.data.CameraHardwareDetails
import java.util.Locale

object CameraHardwareInfo {

    fun inspect(
        context: Context,
        isFrontCamera: Boolean,
        hasHdrExt: Boolean = false,
        hasNightExt: Boolean = false,
        hasBokehExt: Boolean = false
    ): CameraHardwareDetails {
        return runCatching {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val targetFacing = if (isFrontCamera) {
                CameraCharacteristics.LENS_FACING_FRONT
            } else {
                CameraCharacteristics.LENS_FACING_BACK
            }

            val cameraId = manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == targetFacing
            } ?: manager.cameraIdList.firstOrNull() ?: return CameraHardwareDetails()

            val chars = manager.getCameraCharacteristics(cameraId)
            val hwLevel = when (chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL 3 (احترافي كامل)"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL (دعم يدوي كامل)"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED (دعم جزئي)"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY (أساسي)"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
                else -> "قياسي"
            }

            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val jpegSizes: List<Size> = map?.getOutputSizes(ImageFormat.JPEG)?.toList().orEmpty()
                .sortedByDescending { it.width.toLong() * it.height.toLong() }

            val maxSize = jpegSizes.firstOrNull()
            val maxW = maxSize?.width ?: 0
            val maxH = maxSize?.height ?: 0
            val maxMp = (maxW.toLong() * maxH.toLong()) / 1_000_000f

            val videoSizes: List<Size> = map?.getOutputSizes(MediaRecorder::class.java)?.toList().orEmpty()
            val supports4k = videoSizes.any { it.width >= 3840 && it.height >= 2160 }

            val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf()
            val supportsRaw = capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)

            val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION) ?: intArrayOf()
            val supportsOis = oisModes.contains(CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON)

            val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            val expRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            val minFocusDist = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f

            val zoomRange = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
            } else null
            val maxDigitalZoom = chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 4f

            val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            val apertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
            val evRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
            val evStep = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)

            val topSizes = jpegSizes.take(6).map { s ->
                val mp = (s.width.toLong() * s.height.toLong()) / 1_000_000f
                String.format(Locale.US, "%d×%d (%.1fMP)", s.width, s.height, mp)
            }

            CameraHardwareDetails(
                hardwareLevelLabel = hwLevel,
                maxPhotoWidth = maxW,
                maxPhotoHeight = maxH,
                maxMegapixels = maxMp,
                supportsRawDng = supportsRaw,
                supportsHdrExtension = hasHdrExt,
                supportsNightExtension = hasNightExt,
                supportsBokehExtension = hasBokehExt,
                supportsOis = supportsOis,
                minIso = isoRange?.lower ?: 100,
                maxIso = isoRange?.upper ?: 3200,
                minExposureTimeNs = expRange?.lower ?: 100_000L,
                maxExposureTimeNs = expRange?.upper ?: 1_000_000_000L,
                minFocusDistance = minFocusDist,
                minZoom = zoomRange?.lower ?: 1f,
                maxZoom = zoomRange?.upper ?: maxDigitalZoom,
                focalLengthMm = focalLengths?.firstOrNull() ?: 0f,
                aperture = apertures?.firstOrNull() ?: 0f,
                evRangeMin = evRange?.lower ?: -6,
                evRangeMax = evRange?.upper ?: 6,
                evStep = evStep?.toFloat() ?: (1f / 3f),
                supportedPhotoSizes = topSizes,
                supports4kVideo = supports4k
            )
        }.getOrDefault(CameraHardwareDetails())
    }
}
