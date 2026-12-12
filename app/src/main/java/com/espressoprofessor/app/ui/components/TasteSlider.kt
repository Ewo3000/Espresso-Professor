package com.espressoprofessor.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.espressoprofessor.app.domain.model.tasteScoreLabel
import com.espressoprofessor.app.ui.theme.BalancedSage
import com.espressoprofessor.app.ui.theme.BitterTerracotta
import com.espressoprofessor.app.ui.theme.SourAmber
import kotlin.math.roundToInt

@Composable
fun TasteSliderCard(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val currentScore by rememberUpdatedState(value.coerceIn(-5, 5))
    var lastHapticScore by remember { mutableIntStateOf(currentScore) }

    val targetAccent = when {
        currentScore <= -2 -> SourAmber
        currentScore in -1..1 -> BalancedSage
        else -> BitterTerracotta
    }
    val accentColor by animateColorAsState(targetValue = targetAccent, label = "taste_accent")
    val normalizedFraction = (currentScore + 5f) / 10f
    val animatedFraction by animateFloatAsState(
        targetValue = normalizedFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "taste_thumb"
    )

    fun updateFromX(xPx: Float, widthPx: Float) {
        if (widthPx <= 0f) return
        val horizontalPadding = 28f
        val usableWidth = (widthPx - horizontalPadding * 2f).coerceAtLeast(1f)
        val fraction = ((xPx - horizontalPadding) / usableWidth).coerceIn(0f, 1f)
        val mapped = (fraction * 10f).roundToInt() - 5
        if (mapped != lastHapticScore) {
            lastHapticScore = mapped
            if (mapped == 0) {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
            onValueChange(mapped)
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GESCHMACK",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
                ) {
                    val formattedNum = if (currentScore > 0) "+$currentScore" else "$currentScore"
                    Text(
                        text = "$formattedNum · ${tasteScoreLabel(currentScore)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .semantics {
                        contentDescription = "Geschmacksskala von sauer -5 bis bitter +5, aktuell $currentScore"
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            updateFromX(offset.x, size.width.toFloat())
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                updateFromX(offset.x, size.width.toFloat())
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                updateFromX(change.position.x, size.width.toFloat())
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val trackBorderColor = MaterialTheme.colorScheme.outline
                val thumbCenterDotColor = MaterialTheme.colorScheme.surface
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    val padPx = 14.dp.toPx()
                    val trackLeft = padPx
                    val trackRight = size.width - padPx
                    val trackWidth = (trackRight - trackLeft).coerceAtLeast(1f)
                    val centerY = size.height / 2f
                    val trackHeight = 14.dp.toPx()
                    val trackTop = centerY - trackHeight / 2f

                    // Track gradient: Sauer (Amber) -> Ausgewogen (Sage) -> Bitter (Terracotta)
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to SourAmber,
                                0.5f to BalancedSage,
                                1.0f to BitterTerracotta
                            ),
                            startX = trackLeft,
                            endX = trackRight
                        ),
                        topLeft = Offset(trackLeft, trackTop),
                        size = Size(trackWidth, trackHeight),
                        cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                    )

                    // Center 0 notch
                    val zeroX = trackLeft + trackWidth * 0.5f
                    drawLine(
                        color = Color.White.copy(alpha = 0.85f),
                        start = Offset(zeroX, centerY - 13.dp.toPx()),
                        end = Offset(zeroX, centerY + 13.dp.toPx()),
                        strokeWidth = 2.5.dp.toPx()
                    )

                    // Step markers
                    for (step in -5..5) {
                        val frac = (step + 5f) / 10f
                        val tickX = trackLeft + trackWidth * frac
                        val radius = if (step == 0) 3.dp.toPx() else 1.8.dp.toPx()
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.35f),
                            radius = radius,
                            center = Offset(tickX, centerY)
                        )
                    }

                    // Thumb position and color interpolation
                    val thumbX = trackLeft + trackWidth * animatedFraction
                    val thumbColor = if (animatedFraction < 0.5f) {
                        lerp(SourAmber, BalancedSage, animatedFraction * 2f)
                    } else {
                        lerp(BalancedSage, BitterTerracotta, (animatedFraction - 0.5f) * 2f)
                    }

                    // Halo
                    drawCircle(
                        color = thumbColor.copy(alpha = 0.25f),
                        radius = 20.dp.toPx(),
                        center = Offset(thumbX, centerY)
                    )
                    // Outer thumb
                    drawCircle(
                        color = trackBorderColor,
                        radius = 15.dp.toPx(),
                        center = Offset(thumbX, centerY)
                    )
                    // Inner colored thumb
                    drawCircle(
                        color = thumbColor,
                        radius = 13.dp.toPx(),
                        center = Offset(thumbX, centerY)
                    )
                    // Center dot
                    drawCircle(
                        color = thumbCenterDotColor,
                        radius = 4.5.dp.toPx(),
                        center = Offset(thumbX, centerY)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Sauer (-5)",
                    style = MaterialTheme.typography.labelSmall,
                    color = SourAmber
                )
                Text(
                    text = "Ausgewogen (0)",
                    style = MaterialTheme.typography.labelSmall,
                    color = BalancedSage,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Bitter (+5)",
                    style = MaterialTheme.typography.labelSmall,
                    color = BitterTerracotta
                )
            }
        }
    }
}
