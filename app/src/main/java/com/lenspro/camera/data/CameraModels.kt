package com.lenspro.camera.data

import android.net.Uri

enum class CameraMode(val labelAr: String, val badgeEn: String) {
    NIGHT("ليلي", "NIGHT"),
    PORTRAIT("بورتريه", "PORTRAIT"),
    PHOTO("صورة", "PHOTO"),
    HDR("HDR", "HDR+"),
    PRO("احترافي", "PRO"),
    VIDEO("فيديو", "VIDEO")
}

enum class AspectRatioOption(val label: String, val ratioWidth: Int, val ratioHeight: Int) {
    RATIO_4_3("4:3", 4, 3),
    RATIO_16_9("16:9", 16, 9),
    RATIO_1_1("1:1", 1, 1),
    FULL("كامل", 0, 0)
}

enum class GridMode(val labelAr: String) {
    OFF("بدون"),
    RULE_OF_THIRDS("التثليث 3×3"),
    GOLDEN_RATIO("النسبة الذهبية"),
    CROSSHAIR("تقاطع مركزي")
}

enum class FlashOption(val labelAr: String) {
    OFF("مغلق"),
    AUTO("تلقائي"),
    ON("مفعّل"),
    TORCH("كشاف")
}

enum class TimerOption(val seconds: Int, val label: String) {
    OFF(0, "إيقاف"),
    S3(3, "3 ث"),
    S5(5, "5 ث"),
    S10(10, "10 ث")
}

enum class VideoQualityOption(val label: String, val detailAr: String) {
    UHD_4K("4K", "UHD 2160p"),
    FHD_1080("1080p", "FHD عالي"),
    HD_720("720p", "HD خفيف")
}

enum class WhiteBalancePreset(val labelAr: String, val kelvin: Int, val awbMode: Int) {
    AUTO("تلقائي", 5500, 1),        // CONTROL_AWB_MODE_AUTO
    DAYLIGHT("نهار", 5600, 5),      // CONTROL_AWB_MODE_DAYLIGHT
    CLOUDY("غائم", 6500, 6),        // CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
    TUNGSTEN("تنجستن", 3200, 2),    // CONTROL_AWB_MODE_INCANDESCENT
    FLUORESCENT("فلورسنت", 4200, 3),// CONTROL_AWB_MODE_FLUORESCENT
    SHADE("ظل", 7500, 8)            // CONTROL_AWB_MODE_SHADE
}

enum class FilterCategory(val labelAr: String) {
    ALL("الكل"),
    CINEMATIC("سينمائي"),
    FILM("فيلم"),
    MONO("أبيض وأسود"),
    HDR_VIVID("HDR وطبيعة")
}

data class ColorGradingParams(
    val exposure: Float = 0f,        // -1.5 .. +1.5 EV stops
    val contrast: Float = 1f,        // 0.5 .. 1.8
    val saturation: Float = 1f,      // 0.0 .. 2.0
    val vibrance: Float = 0f,        // -0.6 .. +0.8
    val highlights: Float = 0f,      // -1.0 .. +1.0
    val shadows: Float = 0f,         // -1.0 .. +1.0
    val temperature: Float = 0f,     // -1.0 (cool) .. +1.0 (warm)
    val tint: Float = 0f,            // -1.0 (green) .. +1.0 (magenta)
    val fade: Float = 0f,            // 0.0 .. 0.45 (film matte lift)
    val sharpness: Float = 0f,       // 0.0 .. 1.0
    val vignette: Float = 0f,        // 0.0 .. 0.85
    val grain: Float = 0f,           // 0.0 .. 0.6
    val hdrBoost: Float = 0f,        // 0.0 .. 1.0 (local shadow lift + punch)
    val shadowTintR: Float = 0f,     // split toning shadows
    val shadowTintG: Float = 0f,
    val shadowTintB: Float = 0f,
    val highlightTintR: Float = 0f,  // split toning highlights
    val highlightTintG: Float = 0f,
    val highlightTintB: Float = 0f,
    val monochrome: Float = 0f,      // 0 = color, 1 = B&W
    val bwWeightR: Float = 0.299f,
    val bwWeightG: Float = 0.587f,
    val bwWeightB: Float = 0.114f
) {
    fun isIdentity(): Boolean {
        return exposure == 0f &&
            contrast == 1f &&
            saturation == 1f &&
            vibrance == 0f &&
            highlights == 0f &&
            shadows == 0f &&
            temperature == 0f &&
            tint == 0f &&
            fade == 0f &&
            sharpness == 0f &&
            vignette == 0f &&
            grain == 0f &&
            hdrBoost == 0f &&
            monochrome == 0f &&
            shadowTintR == 0f && shadowTintG == 0f && shadowTintB == 0f &&
            highlightTintR == 0f && highlightTintG == 0f && highlightTintB == 0f
    }

    /** Linearly blends this grading from identity by [intensity] (0f..1f) */
    fun scaled(intensity: Float): ColorGradingParams {
        val t = intensity.coerceIn(0f, 1f)
        if (t == 1f) return this
        if (t == 0f) return ColorGradingParams()
        fun lerp(a: Float, b: Float) = a + (b - a) * t
        return ColorGradingParams(
            exposure = lerp(0f, exposure),
            contrast = lerp(1f, contrast),
            saturation = lerp(1f, saturation),
            vibrance = lerp(0f, vibrance),
            highlights = lerp(0f, highlights),
            shadows = lerp(0f, shadows),
            temperature = lerp(0f, temperature),
            tint = lerp(0f, tint),
            fade = lerp(0f, fade),
            sharpness = lerp(0f, sharpness),
            vignette = lerp(0f, vignette),
            grain = lerp(0f, grain),
            hdrBoost = lerp(0f, hdrBoost),
            shadowTintR = lerp(0f, shadowTintR),
            shadowTintG = lerp(0f, shadowTintG),
            shadowTintB = lerp(0f, shadowTintB),
            highlightTintR = lerp(0f, highlightTintR),
            highlightTintG = lerp(0f, highlightTintG),
            highlightTintB = lerp(0f, highlightTintB),
            monochrome = lerp(0f, monochrome),
            bwWeightR = lerp(0.299f, bwWeightR),
            bwWeightG = lerp(0.587f, bwWeightG),
            bwWeightB = lerp(0.114f, bwWeightB)
        )
    }

    /** Adds user fine-tuning deltas on top of a preset base */
    fun combineWithAdjustments(adj: ColorGradingParams): ColorGradingParams {
        return ColorGradingParams(
            exposure = (exposure + adj.exposure).coerceIn(-2f, 2f),
            contrast = (contrast * adj.contrast).coerceIn(0.45f, 2.0f),
            saturation = (saturation * adj.saturation).coerceIn(0f, 2.2f),
            vibrance = (vibrance + adj.vibrance).coerceIn(-1f, 1f),
            highlights = (highlights + adj.highlights).coerceIn(-1f, 1f),
            shadows = (shadows + adj.shadows).coerceIn(-1f, 1f),
            temperature = (temperature + adj.temperature).coerceIn(-1f, 1f),
            tint = (tint + adj.tint).coerceIn(-1f, 1f),
            fade = (fade + adj.fade).coerceIn(0f, 0.5f),
            sharpness = (sharpness + adj.sharpness).coerceIn(0f, 1.2f),
            vignette = (vignette + adj.vignette).coerceIn(0f, 0.9f),
            grain = (grain + adj.grain).coerceIn(0f, 0.7f),
            hdrBoost = (hdrBoost + adj.hdrBoost).coerceIn(0f, 1.2f),
            shadowTintR = (shadowTintR + adj.shadowTintR).coerceIn(-0.4f, 0.4f),
            shadowTintG = (shadowTintG + adj.shadowTintG).coerceIn(-0.4f, 0.4f),
            shadowTintB = (shadowTintB + adj.shadowTintB).coerceIn(-0.4f, 0.4f),
            highlightTintR = (highlightTintR + adj.highlightTintR).coerceIn(-0.4f, 0.4f),
            highlightTintG = (highlightTintG + adj.highlightTintG).coerceIn(-0.4f, 0.4f),
            highlightTintB = (highlightTintB + adj.highlightTintB).coerceIn(-0.4f, 0.4f),
            monochrome = monochrome.coerceIn(0f, 1f),
            bwWeightR = bwWeightR,
            bwWeightG = bwWeightG,
            bwWeightB = bwWeightB
        )
    }
}

data class FilterPreset(
    val id: String,
    val nameAr: String,
    val shortCode: String,
    val category: FilterCategory,
    val accentHex: Long,
    val secondaryHex: Long,
    val params: ColorGradingParams
)

data class ProCameraSettings(
    val manualEnabled: Boolean = false,
    val iso: Int? = null,                      // null = auto
    val shutterSpeedNs: Long? = null,          // null = auto (nanoseconds)
    val exposureCompensationIndex: Int = 0,
    val whiteBalance: WhiteBalancePreset = WhiteBalancePreset.AUTO,
    val focusDistance: Float? = null,          // null = auto AF, 0..max diopters
    val noiseReductionHq: Boolean = true,
    val edgeEnhancementHq: Boolean = true,
    val opticalStabilization: Boolean = true
)

data class CameraHardwareDetails(
    val hardwareLevelLabel: String = "غير معروف",
    val maxPhotoWidth: Int = 0,
    val maxPhotoHeight: Int = 0,
    val maxMegapixels: Float = 0f,
    val supportsRawDng: Boolean = false,
    val supportsHdrExtension: Boolean = false,
    val supportsNightExtension: Boolean = false,
    val supportsBokehExtension: Boolean = false,
    val supportsOis: Boolean = false,
    val minIso: Int = 100,
    val maxIso: Int = 3200,
    val minExposureTimeNs: Long = 100_000L,
    val maxExposureTimeNs: Long = 1_000_000_000L,
    val minFocusDistance: Float = 0f,
    val minZoom: Float = 1f,
    val maxZoom: Float = 8f,
    val focalLengthMm: Float = 0f,
    val aperture: Float = 0f,
    val evRangeMin: Int = -6,
    val evRangeMax: Int = 6,
    val evStep: Float = 1f / 3f,
    val supportedPhotoSizes: List<String> = emptyList(),
    val supports4kVideo: Boolean = false
)

data class UserCameraPreferences(
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_4_3,
    val jpegQuality: Int = 98,
    val saveRawDng: Boolean = false,
    val gridMode: GridMode = GridMode.RULE_OF_THIRDS,
    val showHistogram: Boolean = true,
    val showLevel: Boolean = true,
    val mirrorFrontCamera: Boolean = true,
    val shutterSound: Boolean = true,
    val volumeButtonShutter: Boolean = true,
    val videoQuality: VideoQualityOption = VideoQualityOption.UHD_4K,
    val videoFps: Int = 30,
    val saveGpsLocation: Boolean = false,
    val preferMaxResolution: Boolean = true
)

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long = 0L
)

data class ExifDetails(
    val resolution: String,
    val megapixels: String,
    val fileSize: String,
    val dateTaken: String,
    val deviceModel: String,
    val iso: String,
    val shutterSpeed: String,
    val aperture: String,
    val focalLength: String,
    val flash: String,
    val colorSpace: String,
    val filterApplied: String
)

enum class AppScreen {
    CAMERA,
    GALLERY,
    EDITOR,
    SETTINGS
}
