package com.lenspro.camera.data

object FilterPresets {
    val all: List<FilterPreset> = listOf(
        FilterPreset(
            id = "original",
            nameAr = "أصلي",
            shortCode = "ORIG",
            category = FilterCategory.ALL,
            accentHex = 0xFF8C92A4,
            secondaryHex = 0xFF454A58,
            params = ColorGradingParams()
        ),
        FilterPreset(
            id = "teal_orange",
            nameAr = "سينمائي",
            shortCode = "CINE",
            category = FilterCategory.CINEMATIC,
            accentHex = 0xFFFF8C42,
            secondaryHex = 0xFF1E7E8C,
            params = ColorGradingParams(
                contrast = 1.18f,
                saturation = 1.08f,
                vibrance = 0.22f,
                highlights = -0.15f,
                shadows = 0.08f,
                temperature = 0.08f,
                sharpness = 0.22f,
                vignette = 0.28f,
                shadowTintR = -0.10f,
                shadowTintG = 0.04f,
                shadowTintB = 0.14f,
                highlightTintR = 0.15f,
                highlightTintG = 0.05f,
                highlightTintB = -0.10f
            )
        ),
        FilterPreset(
            id = "vivid_hdr",
            nameAr = "HDR فائق",
            shortCode = "HDR+",
            category = FilterCategory.HDR_VIVID,
            accentHex = 0xFFF4B942,
            secondaryHex = 0xFF2D8CFF,
            params = ColorGradingParams(
                contrast = 1.16f,
                saturation = 1.18f,
                vibrance = 0.35f,
                highlights = -0.32f,
                shadows = 0.42f,
                sharpness = 0.42f,
                hdrBoost = 0.72f
            )
        ),
        FilterPreset(
            id = "kodak_portra",
            nameAr = "كوداك دافئ",
            shortCode = "PR400",
            category = FilterCategory.FILM,
            accentHex = 0xFFE8B06B,
            secondaryHex = 0xFF8E5B3C,
            params = ColorGradingParams(
                exposure = 0.12f,
                contrast = 1.06f,
                saturation = 0.96f,
                vibrance = 0.18f,
                highlights = -0.12f,
                shadows = 0.18f,
                temperature = 0.22f,
                tint = 0.05f,
                fade = 0.09f,
                grain = 0.18f,
                highlightTintR = 0.09f,
                highlightTintG = 0.04f,
                highlightTintB = -0.05f
            )
        ),
        FilterPreset(
            id = "fuji_classic",
            nameAr = "فوجي بارد",
            shortCode = "FUJI",
            category = FilterCategory.FILM,
            accentHex = 0xFF4CA892,
            secondaryHex = 0xFF2A4D59,
            params = ColorGradingParams(
                contrast = 1.14f,
                saturation = 0.90f,
                vibrance = 0.15f,
                highlights = -0.10f,
                shadows = 0.10f,
                temperature = -0.14f,
                tint = -0.08f,
                fade = 0.12f,
                grain = 0.20f,
                shadowTintR = -0.06f,
                shadowTintG = 0.06f,
                shadowTintB = 0.05f
            )
        ),
        FilterPreset(
            id = "noir_bw",
            nameAr = "نوار درامي",
            shortCode = "NOIR",
            category = FilterCategory.MONO,
            accentHex = 0xFFE6E6E6,
            secondaryHex = 0xFF1A1A1A,
            params = ColorGradingParams(
                contrast = 1.42f,
                highlights = 0.08f,
                shadows = -0.18f,
                sharpness = 0.35f,
                vignette = 0.42f,
                grain = 0.24f,
                monochrome = 1f,
                bwWeightR = 0.42f,
                bwWeightG = 0.48f,
                bwWeightB = 0.10f
            )
        ),
        FilterPreset(
            id = "classic_mono",
            nameAr = "أحادي كلاسيك",
            shortCode = "MONO",
            category = FilterCategory.MONO,
            accentHex = 0xFFBFBFBF,
            secondaryHex = 0xFF3E3E3E,
            params = ColorGradingParams(
                contrast = 1.16f,
                highlights = -0.05f,
                shadows = 0.12f,
                fade = 0.08f,
                grain = 0.14f,
                monochrome = 1f,
                bwWeightR = 0.33f,
                bwWeightG = 0.56f,
                bwWeightB = 0.11f
            )
        ),
        FilterPreset(
            id = "golden_hour",
            nameAr = "غروب ذهبي",
            shortCode = "GOLD",
            category = FilterCategory.HDR_VIVID,
            accentHex = 0xFFFFB347,
            secondaryHex = 0xFF9C4221,
            params = ColorGradingParams(
                exposure = 0.08f,
                contrast = 1.12f,
                saturation = 1.16f,
                vibrance = 0.24f,
                temperature = 0.38f,
                tint = 0.08f,
                shadows = 0.12f,
                vignette = 0.20f,
                highlightTintR = 0.14f,
                highlightTintG = 0.06f,
                highlightTintB = -0.10f
            )
        ),
        FilterPreset(
            id = "cyber_neon",
            nameAr = "ليلي نيون",
            shortCode = "NEON",
            category = FilterCategory.CINEMATIC,
            accentHex = 0xFFFF3CAC,
            secondaryHex = 0xFF2B86C5,
            params = ColorGradingParams(
                contrast = 1.24f,
                saturation = 1.25f,
                vibrance = 0.30f,
                temperature = -0.18f,
                tint = 0.24f,
                sharpness = 0.28f,
                vignette = 0.32f,
                shadowTintR = -0.08f,
                shadowTintG = 0.05f,
                shadowTintB = 0.18f,
                highlightTintR = 0.16f,
                highlightTintG = -0.04f,
                highlightTintB = 0.14f
            )
        ),
        FilterPreset(
            id = "vintage_fade",
            nameAr = "عتيق فينتاج",
            shortCode = "VNTG",
            category = FilterCategory.FILM,
            accentHex = 0xFFC7A17A,
            secondaryHex = 0xFF5D534A,
            params = ColorGradingParams(
                contrast = 0.94f,
                saturation = 0.78f,
                temperature = 0.20f,
                fade = 0.22f,
                vignette = 0.36f,
                grain = 0.30f,
                shadowTintR = 0.06f,
                shadowTintG = 0.04f,
                shadowTintB = -0.02f
            )
        ),
        FilterPreset(
            id = "scenic_sky",
            nameAr = "سماء وطبيعة",
            shortCode = "SKY",
            category = FilterCategory.HDR_VIVID,
            accentHex = 0xFF38BDF8,
            secondaryHex = 0xFF22C55E,
            params = ColorGradingParams(
                contrast = 1.15f,
                saturation = 1.22f,
                vibrance = 0.38f,
                highlights = -0.20f,
                shadows = 0.20f,
                temperature = -0.08f,
                sharpness = 0.35f,
                hdrBoost = 0.35f
            )
        ),
        FilterPreset(
            id = "crisp_macro",
            nameAr = "تفاصيل حادة",
            shortCode = "SHRP",
            category = FilterCategory.HDR_VIVID,
            accentHex = 0xFFA3E635,
            secondaryHex = 0xFF365314,
            params = ColorGradingParams(
                contrast = 1.22f,
                saturation = 1.10f,
                vibrance = 0.20f,
                highlights = -0.08f,
                shadows = 0.14f,
                sharpness = 0.65f,
                hdrBoost = 0.28f
            )
        ),
        FilterPreset(
            id = "soft_portrait",
            nameAr = "بورتريه ناعم",
            shortCode = "SKIN",
            category = FilterCategory.CINEMATIC,
            accentHex = 0xFFF9A8D4,
            secondaryHex = 0xFF831843,
            params = ColorGradingParams(
                exposure = 0.10f,
                contrast = 0.96f,
                saturation = 0.98f,
                vibrance = 0.12f,
                highlights = -0.14f,
                shadows = 0.22f,
                temperature = 0.12f,
                tint = 0.08f,
                fade = 0.06f,
                vignette = 0.16f
            )
        )
    )

    fun byId(id: String): FilterPreset = all.find { it.id == id } ?: all.first()

    fun byCategory(category: FilterCategory): List<FilterPreset> {
        return if (category == FilterCategory.ALL) all
        else all.filter { it.category == category }
    }
}
