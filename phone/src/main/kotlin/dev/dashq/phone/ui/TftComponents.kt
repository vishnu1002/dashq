package dev.dashq.phone.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/** M3 card used by History, Settings and the ride sheet. */
@Composable
fun TftCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

/** Smaller tile nested inside a card or sheet section. */
@Composable
fun InnerCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    padding: PaddingValues = PaddingValues(12.dp),
    fill: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = fill,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

val DashTopAppBarHeight = 48.dp
private val frostBlurRadius = 30.dp /** blur strength (bigger = more frosted) */
private const val FROST_NOISE = 0.20f /** grain */
private const val FROST_TINT_ALPHA = 0.50f /** dark tint over the blur (higher = less see-through) */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashTopAppBar(
    title: String,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val background = MaterialTheme.colorScheme.background
    val blurStyle =
        remember(background) {
            HazeBlurStyle {
                blurRadius(frostBlurRadius)
                noiseFactor(FROST_NOISE)
                backgroundColor(background)
                colorEffects(listOf(HazeColorEffect.tint(background.copy(alpha = FROST_TINT_ALPHA))))
            }
        }
    Box(
        modifier =
        modifier
            .fillMaxWidth()
            .hazeBlur(input = HazeInput.Sources(hazeState), style = blurStyle)
            .drawBehind {
                drawLine(
                    color = Color.White.copy(alpha = 0.12f),
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            },
    ) {
        TopAppBar(
            title = {
                Text(
                    text = title,
                    style =
                    MaterialTheme.typography.titleLarge.copy(
                        fontFamily = BarlowDisplay,
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                    ),
                    fontWeight = FontWeight.SemiBold,
                )
            },
            modifier = Modifier.fillMaxWidth().statusBarsPadding(),
            actions = actions,
            expandedHeight = DashTopAppBarHeight,
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
            ),
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (dotColor != null) {
                Box(modifier = Modifier.size(6.dp).background(dotColor, CircleShape))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
            )
        }
    }
}

/** Compact battery outline with a filled level and terminal nub. */
@Composable
fun BatteryGlyph(level: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Canvas(modifier = modifier.size(width = 20.dp, height = 10.dp)) {
        val stroke = 1.2.dp.toPx()
        val bodyWidth = size.width * 0.88f
        drawRoundRect(
            color = color.copy(alpha = 0.45f),
            size = Size(bodyWidth, size.height),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(stroke),
        )
        drawRoundRect(
            color = color.copy(alpha = 0.45f),
            topLeft = Offset(bodyWidth + 1.dp.toPx(), size.height * 0.3f),
            size = Size((size.width - bodyWidth - 1.dp.toPx()).coerceAtLeast(1f), size.height * 0.4f),
            cornerRadius = CornerRadius(1.dp.toPx()),
        )
        if (level > 0) {
            val inset = stroke * 1.4f
            val fraction = level.coerceIn(0, 100) / 100f
            val fillWidth = ((bodyWidth - inset * 2f) * fraction).coerceAtLeast(0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(inset, inset),
                    size = Size(fillWidth, size.height - inset * 2f),
                    cornerRadius = CornerRadius(0.6.dp.toPx()),
                )
            }
        }
    }
}

@Composable
fun DashAlertDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel",
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors =
                ButtonDefaults.textButtonColors(
                    contentColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                ),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissLabel) }
        },
    )
}

@Composable
fun dashTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors()

/** A compact metric tile used in the ride details sheet. */
@Composable
fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        modifier =
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp))
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            fontSize = 14.sp,
            maxLines = 1,
        )
    }
}

fun String.isPowerMode(): Boolean = equals("POWER", ignoreCase = true) || equals("PWR", ignoreCase = true)

fun String.isEcoMode(): Boolean = equals("ECO", ignoreCase = true)

fun modeAccentColor(mode: String): Color = when {
    mode.isPowerMode() -> DashColors.Power
    mode.isEcoMode() -> DashColors.Eco
    else -> Color(0xFF9CA3AF)
}

fun modeDeepColor(mode: String): Color = when {
    mode.isPowerMode() -> DashColors.PowerDeep
    mode.isEcoMode() -> DashColors.EcoDeep
    else -> Color(0xFF374151)
}

/** Bottom inset plus room for navigation and a comfortable gap. */
@Composable
fun navBottomClearance(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 96.dp

/** Short vibration for custom tap handlers. */
@Composable
fun rememberTap(): (() -> Unit) -> Unit {
    val context = LocalContext.current
    return { action ->
        Haptics.tick(context)
        action()
    }
}
