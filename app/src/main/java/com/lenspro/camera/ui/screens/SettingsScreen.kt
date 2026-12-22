package com.lenspro.camera.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lenspro.camera.data.AppScreen
import com.lenspro.camera.data.AspectRatioOption
import com.lenspro.camera.data.GridMode
import com.lenspro.camera.data.VideoQualityOption
import com.lenspro.camera.ui.theme.LensColors
import com.lenspro.camera.viewmodel.CameraViewModel
import java.util.Locale

@Composable
fun SettingsScreen(viewModel: CameraViewModel) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val hw by viewModel.hardwareDetails.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LensColors.VoidBlack)
    ) {
        // Header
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
            Text(
                text = "إعدادات الكاميرا",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Camera Hardware Diagnostics Card
            SectionCard(title = "مواصفات مستشعر الكاميرا الفعلي (Camera2)") {
                DiagRow("مستوى دعم العتاد", hw.hardwareLevelLabel)
                DiagRow(
                    "أقصى دقة تصوير",
                    if (hw.maxPhotoWidth > 0) "${hw.maxPhotoWidth}×${hw.maxPhotoHeight} (${String.format(Locale.US, "%.1f MP", hw.maxMegapixels)})"
                    else "—"
                )
                DiagRow("دعم RAW / DNG", if (hw.supportsRawDng) "مدعوم ✓" else "غير مدعوم على هذا الجهاز")
                DiagRow("وضع HDR+ العتادي", if (hw.supportsHdrExtension) "متوفر ✓" else "يعمل عبر المعالج اللوني")
                DiagRow("الوضع الليلي الذكي", if (hw.supportsNightExtension) "متوفر ✓" else "تلقائي قياسي")
                DiagRow("التثبيت البصري OIS", if (hw.supportsOis) "مدعوم ✓" else "تثبيت إلكتروني فقط")
                DiagRow("فيديو 4K UHD", if (hw.supports4kVideo) "مدعوم ✓" else "أقصى دقة متاحة 1080p")
                DiagRow("نطاق ISO اليدوي", "${hw.minIso} – ${hw.maxIso}")
                if (hw.aperture > 0f) DiagRow("فتحة العدسة", String.format(Locale.US, "f/%.1f", hw.aperture))
                if (hw.focalLengthMm > 0f) DiagRow("البعد البؤري", String.format(Locale.US, "%.1f mm", hw.focalLengthMm))
                if (hw.supportedPhotoSizes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "الدقات المتاحة: " + hw.supportedPhotoSizes.take(4).joinToString(" · "),
                        color = LensColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            // Photo Resolution & Quality
            SectionCard(title = "دقة وجودة الصور") {
                Text("نسبة أبعاد الصورة", color = LensColors.TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AspectRatioOption.entries.forEach { ratio ->
                        ChoiceChipItem(
                            label = ratio.label,
                            selected = prefs.aspectRatio == ratio,
                            onClick = { viewModel.updatePreferences { it.copy(aspectRatio = ratio) } }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("جودة ضغط JPEG", color = Color.White, fontSize = 13.sp)
                    Text(
                        text = "${prefs.jpegQuality}%",
                        color = LensColors.Gold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = prefs.jpegQuality.toFloat(),
                    onValueChange = { q ->
                        viewModel.updatePreferences { it.copy(jpegQuality = q.toInt()) }
                    },
                    valueRange = 80f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = LensColors.Gold,
                        activeTrackColor = LensColors.Gold,
                        inactiveTrackColor = Color(0x44FFFFFF)
                    )
                )
                Text(
                    text = "القيمة 98–100% تحافظ على أعلى حدة وتفاصيل ممكنة مع حجم ملف أكبر.",
                    color = LensColors.TextMuted,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                SwitchSettingRow(
                    title = "أولوية أقصى دقة للمستشعر",
                    subtitle = "اختيار أعلى دقة متاحة تلقائياً عند كل التقاط",
                    checked = prefs.preferMaxResolution,
                    onCheckedChange = { v -> viewModel.updatePreferences { it.copy(preferMaxResolution = v) } }
                )
            }

            // Video Settings
            SectionCard(title = "إعدادات الفيديو") {
                Text("دقة تسجيل الفيديو", color = LensColors.TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoQualityOption.entries.forEach { q ->
                        ChoiceChipItem(
                            label = q.label,
                            selected = prefs.videoQuality == q,
                            onClick = { viewModel.updatePreferences { it.copy(videoQuality = q) } }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("معدل الإطارات", color = LensColors.TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60).forEach { fps ->
                        ChoiceChipItem(
                            label = "$fps fps",
                            selected = prefs.videoFps == fps,
                            onClick = { viewModel.updatePreferences { it.copy(videoFps = fps) } }
                        )
                    }
                }
            }

            // Viewfinder & Controls
            SectionCard(title = "المساعدة البصرية والتحكم") {
                Text("شبكة التكوين", color = LensColors.TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GridMode.entries.forEach { gm ->
                        ChoiceChipItem(
                            label = gm.labelAr,
                            selected = prefs.gridMode == gm,
                            onClick = { viewModel.updatePreferences { it.copy(gridMode = gm) } }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                SwitchSettingRow(
                    title = "الهيستوجرام المباشر (Histogram)",
                    subtitle = "عرض مخطط الإضاءة الحقيقي أثناء التصوير",
                    checked = prefs.showHistogram,
                    onCheckedChange = { v -> viewModel.updatePreferences { it.copy(showHistogram = v) } }
                )
                SwitchSettingRow(
                    title = "ميزان الأفق (Spirit Level)",
                    subtitle = "إظهار خط التوازن لضمان استقامة اللقطة",
                    checked = prefs.showLevel,
                    onCheckedChange = { v -> viewModel.updatePreferences { it.copy(showLevel = v) } }
                )
                SwitchSettingRow(
                    title = "عكس الكاميرا الأمامية (مرآة)",
                    subtitle = "حفظ السيلفي بنفس ما تراه في المعاينة",
                    checked = prefs.mirrorFrontCamera,
                    onCheckedChange = { v -> viewModel.updatePreferences { it.copy(mirrorFrontCamera = v) } }
                )
                SwitchSettingRow(
                    title = "صوت الغالق",
                    subtitle = "تشغيل صوت الالتقاط وبدء تسجيل الفيديو",
                    checked = prefs.shutterSound,
                    onCheckedChange = { v -> viewModel.updatePreferences { it.copy(shutterSound = v) } }
                )
                SwitchSettingRow(
                    title = "التصوير بزر رفع/خفض الصوت",
                    subtitle = "استخدام أزرار الصوت كغالق فعلي للكاميرا",
                    checked = prefs.volumeButtonShutter,
                    onCheckedChange = { v -> viewModel.updatePreferences { it.copy(volumeButtonShutter = v) } }
                )
            }

            // About
            SectionCard(title = "عن التطبيق") {
                DiagRow("الاسم", "عدسة برو (LensPro Camera)")
                DiagRow("الإصدار", "1.0.0")
                DiagRow("محرك الكاميرا", "CameraX 1.4 + Camera2 Interop")
                DiagRow("محرك الفلترات", "OpenGL ES 2.0 GLSL Real-time Shader")
                DiagRow("مسار الحفظ", "DCIM/LensPro")
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LensColors.SurfaceDark)
            .border(0.8.dp, LensColors.BorderSubtle, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Text(
            text = title,
            color = LensColors.Gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = LensColors.TextSecondary, fontSize = 12.sp)
            Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Divider(color = LensColors.BorderSubtle, thickness = 0.5.dp)
    }
}

@Composable
private fun ChoiceChipItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) LensColors.Gold else LensColors.SurfaceElevated)
            .border(0.8.dp, if (selected) LensColors.Gold else LensColors.BorderSubtle, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF140F03) else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = LensColors.TextMuted, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF140F03),
                checkedTrackColor = LensColors.Gold,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = LensColors.SurfaceElevated
            )
        )
    }
}
