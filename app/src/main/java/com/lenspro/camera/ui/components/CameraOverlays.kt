package com.lenspro.camera.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lenspro.camera.data.GridMode
import com.lenspro.camera.ui.theme.LensColors
import com.lenspro.camera.viewmodel.CameraViewModel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CompositionGridOverlay(
    gridMode: GridMode,
    modifier: Modifier = Modifier
) {
    if (gridMode == GridMode.OFF) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val color = Color.White.copy(alpha = 0.28f)
        val stroke = 1.dp.toPx()

        when (gridMode) {
            GridMode.RULE_OF_THIRDS -> {
                drawLine(color, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke)
                drawLine(color, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), stroke)
                drawLine(color, Offset(0f, h / 3f), Offset(w, h / 3f), stroke)
                drawLine(color, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), stroke)
            }
            GridMode.GOLDEN_RATIO -> {
                val phi = 0.382f
                val inv = 0.618f
                drawLine(color, Offset(w * phi, 0f), Offset(w * phi, h), stroke)
                drawLine(color, Offset(w * inv, 0f), Offset(w * inv, h), stroke)
                drawLine(color, Offset(0f, h * phi), Offset(w, h * phi), stroke)
                drawLine(color, Offset(0f, h * inv), Offset(w, h * inv), stroke)
            }
            GridMode.CROSSHAIR -> {
                val cx = w / 2f
                val cy = h / 2f
                val arm = 22.dp.toPx()
                val gap = 6.dp.toPx()
                drawLine(color, Offset(cx - arm, cy), Offset(cx - gap, cy), stroke * 1.4f)
                drawLine(color, Offset(cx + gap, cy), Offset(cx + arm, cy), stroke * 1.4f)
                drawLine(color, Offset(cx, cy - arm), Offset(cx, cy - gap), stroke * 1.4f)
                drawLine(color, Offset(cx, cy + gap), Offset(cx, cy + arm), stroke * 1.4f)
                drawCircle(color, radius = 3.dp.toPx(), center = Offset(cx, cy), style = Stroke(stroke))
            }
            GridMode.OFF -> Unit
        }
    }
}

@Composable
fun HorizonLevelOverlay(
    rollDegrees: Float,
    modifier: Modifier = Modifier
) {
    val isLevel = abs(rollDegrees) <= 1.2f
    val color = if (isLevel) LensColors.LevelGreen else Color.White.copy(alpha = 0.55f)
    val smoothRoll by animateFloatAsState(targetValue = rollDegrees, animationSpec = tween(90), label = "roll")

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(width = 160.dp, height = 28.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            // Fixed center reference ticks
            drawLine(color.copy(alpha = 0.7f), Offset(cx - 56.dp.toPx(), cy), Offset(cx - 42.dp.toPx(), cy), 1.5.dp.toPx(), StrokeCap.Round)
            drawLine(color.copy(alpha = 0.7f), Offset(cx + 42.dp.toPx(), cy), Offset(cx + 56.dp.toPx(), cy), 1.5.dp.toPx(), StrokeCap.Round)
            // Rotating level bar
            rotate(degrees = -smoothRoll.coerceIn(-35f, 35f), pivot = Offset(cx, cy)) {
                drawLine(
                    color = color,
                    start = Offset(cx - 34.dp.toPx(), cy),
                    end = Offset(cx + 34.dp.toPx(), cy),
                    strokeWidth = if (isLevel) 2.5.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
fun FocusReticleOverlay(
    focusOffset: Offset?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = focusOffset != null,
        enter = scaleIn(initialScale = 1.45f, animationSpec = tween(160)) + fadeIn(tween(120)),
        exit = fadeOut(tween(240)),
        modifier = modifier
    ) {
        focusOffset?.let { pos ->
            Box(
                modifier = Modifier
                    .offset { IntOffset((pos.x - 36f).roundToInt(), (pos.y - 36f).roundToInt()) }
                    .size(72.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 1.8.dp.toPx()
                    val color = LensColors.Gold
                    drawCircle(color, radius = size.minDimension * 0.42f, style = Stroke(stroke))
                    // Precision ticks
                    val r = size.minDimension * 0.42f
                    val t = 6.dp.toPx()
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    drawLine(color, Offset(cx, cy - r), Offset(cx, cy - r + t), stroke)
                    drawLine(color, Offset(cx, cy + r), Offset(cx, cy + r - t), stroke)
                    drawLine(color, Offset(cx - r, cy), Offset(cx - r + t, cy), stroke)
                    drawLine(color, Offset(cx + r, cy), Offset(cx + r - t, cy), stroke)
                    drawCircle(color, radius = 2.dp.toPx(), center = Offset(cx, cy))
                }
            }
        }
    }
}

@Composable
fun LiveHistogramBadge(
    bins: FloatArray,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x88080A0F))
            .border(0.8.dp, LensColors.BorderSubtle, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Column {
            Canvas(modifier = Modifier.size(width = 74.dp, height = 28.dp)) {
                if (bins.isEmpty()) return@Canvas
                val w = size.width
                val h = size.height
                val step = w / (bins.size - 1).coerceAtLeast(1)

                val fillPath = Path().apply {
                    moveTo(0f, h)
                    bins.forEachIndexed { idx, v ->
                        val x = idx * step
                        val y = h - (v.coerceIn(0f, 1f) * (h - 2f))
                        lineTo(x, y)
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(fillPath, color = Color.White.copy(alpha = 0.25f))

                val linePath = Path().apply {
                    bins.forEachIndexed { idx, v ->
                        val x = idx * step
                        val y = h - (v.coerceIn(0f, 1f) * (h - 2f))
                        if (idx == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(linePath, color = LensColors.Gold.copy(alpha = 0.9f), style = Stroke(width = 1.2.dp.toPx()))
            }
        }
    }
}

@Composable
fun ZoomPillBar(
    currentZoom: Float,
    minZoom: Float,
    maxZoom: Float,
    onSelectZoom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val stops = buildList {
        if (minZoom <= 0.65f) add(0.5f)
        add(1f)
        if (maxZoom >= 2f) add(2f)
        if (maxZoom >= 5f) add(5f)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x990A0C10))
            .border(0.8.dp, LensColors.BorderSubtle, RoundedCornerShape(22.dp))
            .padding(horizontal = 4.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        stops.forEach { stop ->
            val active = abs(currentZoom - stop) < 0.22f
            val label = if (active) {
                String.format(Locale.US, "%.1f×", currentZoom)
            } else {
                if (stop == 0.5f) ".5" else "${stop.toInt()}"
            }
            Box(
                modifier = Modifier
                    .size(if (active) 38.dp else 30.dp, 28.dp)
                    .clip(CircleShape)
                    .background(if (active) LensColors.Gold else Color.Transparent)
                    .clickable { onSelectZoom(stop) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (active) Color(0xFF140F03) else Color.White,
                    fontSize = if (active) 11.sp else 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun RecordingIndicatorPill(
    durationSec: Int,
    isPaused: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "rec_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "rec_dot"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xCC120508))
            .border(1.dp, LensColors.RecordRed.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (isPaused) LensColors.Gold else LensColors.RecordRed.copy(alpha = alpha))
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = if (isPaused) "متوقف · ${CameraViewModel.formatDuration(durationSec)}"
            else CameraViewModel.formatDuration(durationSec),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun CountdownOverlay(
    seconds: Int,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = seconds > 0,
        enter = scaleIn(initialScale = 1.5f) + fadeIn(),
        exit = scaleOut(targetScale = 0.6f) + fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(116.dp)
                .clip(CircleShape)
                .background(Color(0x88080A0F))
                .border(2.dp, LensColors.Gold, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = seconds.toString(),
                color = LensColors.Gold,
                fontSize = 54.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
fun ToastPill(
    message: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.92f),
        exit = fadeOut(tween(220)),
        modifier = modifier
    ) {
        message?.let { text ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xDD141720))
                    .border(0.8.dp, LensColors.GoldDim, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = text,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
