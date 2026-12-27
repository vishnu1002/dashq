package dev.dashq.phone.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

private const val MAX_DISPLAY_SPEED = 80f
private const val TICK_COUNT = 18

@Composable
fun DashboardContent(state: DashUiState, selectedTrip: Int) {
    val bottomPad = 16.dp

    val rawFraction =
        if (state.speed < 0) 0f else (state.speed / MAX_DISPLAY_SPEED).coerceIn(0f, 1f)
    val fillFraction by
        animateFloatAsState(
            targetValue = rawFraction,
            animationSpec = tween(durationMillis = 90, easing = LinearEasing),
            label = "speedFill",
        )

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0B0D10))) {
        SpeedFill(mode = state.mode, fraction = fillFraction, visible = state.speed > 0)
        ScanlineOverlay()
        TickRails(fraction = rawFraction, visible = state.speed > 0)
        Column(
            modifier =
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = bottomPad)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(1f))
            SpeedCentrepiece(speed = state.speed, mode = state.mode)
            Spacer(modifier = Modifier.weight(0.72f))
            TelemetryRow(state = state, selectedTrip = selectedTrip)
        }
    }
}

@Composable
private fun SpeedFill(mode: String, fraction: Float, visible: Boolean) {
    val accent = modeAccentColor(mode)
    val deep = modeDeepColor(mode)
    Box(
        modifier =
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleY = fraction.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(0f, 1f)
                alpha = if (visible && fraction > 0f) 1f else 0f
            }
            .background(
                Brush.verticalGradient(
                    0f to accent,
                    0.52f to deep,
                    1f to MaterialTheme.colorScheme.background,
                ),
            ),
    )
}

@Composable
private fun ScanlineOverlay() {
    Canvas(modifier = Modifier.fillMaxSize().clearAndSetSemantics {}) {
        val step = 4.dp.toPx()
        val lineColor = Color.Black.copy(alpha = 0.22f)
        var y = step
        while (y < size.height) {
            drawLine(
                color = lineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
            )
            y += step
        }
    }
}

@Composable
private fun TickRails(fraction: Float, visible: Boolean) {
    // Same placement/feel as index2.html: rails above the TRIP/ODO telemetry row.
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 80.dp, bottom = 120.dp)
                .graphicsLayer { alpha = if (visible) 1f else 0f }
                .clearAndSetSemantics {},
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val activeCount = if (fraction <= 0f) 0 else kotlin.math.max(1, (fraction.coerceIn(0f, 1f) * TICK_COUNT).roundToInt()).coerceIn(1, TICK_COUNT)
            val span = size.height - 4.dp.toPx()
            val step = span / (TICK_COUNT - 1)
            val activeColor = Color.White.copy(alpha = 0.90f)
            val idleColor = Color.White.copy(alpha = 0.16f)

            for (index in 0 until TICK_COUNT) {
                val active = index < activeCount
                val y = size.height - 2.dp.toPx() - index * step
                val length = if (active) 18.dp.toPx() else 8.dp.toPx()
                val thickness = if (active) 3.dp.toPx() else 1.5.dp.toPx()
                val color = if (active) activeColor else idleColor
                drawLine(
                    color = color,
                    start = Offset(0f, y),
                    end = Offset(length, y),
                    strokeWidth = thickness,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = color,
                    start = Offset(size.width - length, y),
                    end = Offset(size.width, y),
                    strokeWidth = thickness,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
@Composable
private fun SpeedCentrepiece(speed: Int, mode: String) {
    val accent = modeAccentColor(mode)
    val modeLabel =
        when {
            mode.isPowerMode() -> "PWR"
            mode.equals("ECO", ignoreCase = true) -> "ECO"
            mode.isBlank() -> "--"
            else -> mode.uppercase(Locale.ROOT)
        }
    val speedText = if (speed < 0) "--" else speed.toString()

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val numeralSize = (maxWidth.value * 0.42f).coerceIn(148f, 210f).sp
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = speedText,
                color = Color(0xFFF4F4F5),
                style =
                TextStyle(
                    fontFamily = BarlowDisplay,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = numeralSize,
                    lineHeight = numeralSize * 0.82f,
                    letterSpacing = (-0.025).em,
                    fontFeatureSettings = "tnum",
                    shadow =
                    Shadow(
                        color = Color.Black.copy(alpha = 0.65f),
                        offset = Offset(0f, 12f),
                        blurRadius = 30f,
                    ),
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "KM/H",
                color = Color.White.copy(alpha = 0.60f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.36.em,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                border = androidx.compose.foundation.BorderStroke(1.dp, accent),
            ) {
                Text(
                    text = modeLabel,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    color = accent,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.18.em,
                )
            }
        }
    }
}

@Composable
private fun TelemetryRow(state: DashUiState, selectedTrip: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        val tripKm = if (selectedTrip == 2) state.tripB else state.tripA
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            NumericWithUnit(
                value = String.format(Locale.ROOT, "%.1f", tripKm),
                unit = "KM",
            )
            Spacer(modifier = Modifier.height(2.dp))
            TelemetryLabel("TRIP ${if (selectedTrip == 2) "B" else "A"}")
        }

        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            NumericWithUnit(
                value = if (state.range >= 0) String.format(Locale.ROOT, "%.1f", state.range) else "--",
                unit = "KM",
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                BatteryGlyph(level = state.battery, color = Color(0xFFF4F4F5))
                Text(
                    text = if (state.battery < 0) "--" else "${state.battery}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 9.sp,
                    color = Color(0xFFB0B3BA),
                    textAlign = TextAlign.Center,
                )
            }
        }

        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            NumericWithUnit(
                value = if (state.odometer >= 0) String.format(Locale.ROOT, "%.1f", state.odometer) else "--",
                unit = "KM",
            )
            Spacer(modifier = Modifier.height(2.dp))
            TelemetryLabel("ODO")
        }
    }
}

@Composable
private fun NumericWithUnit(value: String, unit: String) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = value,
            color = Color(0xFFF4F4F5),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            maxLines = 1,
        )
        Text(
            text = unit,
            color = Color(0xFFB0B3BA),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            modifier = Modifier.padding(bottom = 1.dp),
        )
    }
}

@Composable
private fun TelemetryLabel(text: String) {
    Text(
        text = text,
        color = Color(0xFFB0B3BA),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.14.em,
    )
}
