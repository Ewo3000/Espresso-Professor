package com.espressoprofessor.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.espressoprofessor.app.data.local.entity.Shot
import com.espressoprofessor.app.ui.theme.BalancedSage
import com.espressoprofessor.app.ui.theme.BitterTerracotta
import com.espressoprofessor.app.ui.theme.CremaGold
import com.espressoprofessor.app.ui.theme.SourAmber

@Composable
fun ShotProgressionChart(
    shots: List<Shot>,
    modifier: Modifier = Modifier
) {
    val chronological = shots
        .sortedWith(compareBy<Shot> { it.timestamp }.thenBy { it.id })
        .takeLast(18)

    if (chronological.isEmpty()) return

    val minGrind = (chronological.minOf { it.grindSize } - 1).coerceAtLeast(1)
    val maxGrind = (chronological.maxOf { it.grindSize } + 1).coerceAtMost(30)
    val grindRange = (maxGrind - minGrind).coerceAtLeast(1)

    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val timeColor = MaterialTheme.colorScheme.secondary

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Dial-In Verlauf (${chronological.size} Bezüge)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "MG $minGrind–$maxGrind",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                val padX = 12.dp.toPx()
                val topBandTop = 10.dp.toPx()
                val topBandBottom = size.height * 0.44f
                val bottomBandTop = size.height * 0.56f
                val bottomBandBottom = size.height - 10.dp.toPx()
                val usableWidth = (size.width - padX * 2f).coerceAtLeast(1f)

                // Zero taste guideline
                val tasteZeroY = (bottomBandTop + bottomBandBottom) / 2f
                drawLine(
                    color = gridColor,
                    start = Offset(padX, tasteZeroY),
                    end = Offset(size.width - padX, tasteZeroY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                )

                // Divider between grind band & taste band
                val dividerY = size.height * 0.50f
                drawLine(
                    color = gridColor.copy(alpha = 0.5f),
                    start = Offset(padX, dividerY),
                    end = Offset(size.width - padX, dividerY),
                    strokeWidth = 1.dp.toPx()
                )

                val count = chronological.size
                val grindPath = Path()

                chronological.forEachIndexed { index, shot ->
                    val x = if (count == 1) {
                        size.width / 2f
                    } else {
                        padX + usableWidth * (index.toFloat() / (count - 1).toFloat())
                    }

                    // Top band: Grind size line
                    val grindFraction = (shot.grindSize - minGrind).toFloat() / grindRange.toFloat()
                    val grindY = topBandBottom - grindFraction * (topBandBottom - topBandTop)
                    if (index == 0) {
                        grindPath.moveTo(x, grindY)
                    } else {
                        grindPath.lineTo(x, grindY)
                    }
                }

                if (count > 1) {
                    drawPath(
                        path = grindPath,
                        color = primaryColor.copy(alpha = 0.75f),
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                chronological.forEachIndexed { index, shot ->
                    val x = if (count == 1) {
                        size.width / 2f
                    } else {
                        padX + usableWidth * (index.toFloat() / (count - 1).toFloat())
                    }

                    // Grind dot
                    val grindFraction = (shot.grindSize - minGrind).toFloat() / grindRange.toFloat()
                    val grindY = topBandBottom - grindFraction * (topBandBottom - topBandTop)
                    drawCircle(
                        color = primaryColor,
                        radius = 4.dp.toPx(),
                        center = Offset(x, grindY)
                    )

                    // Time subtle vertical bar behind taste point (15..45s range)
                    val timeFrac = ((shot.brewTimeSeconds - 15f) / 30f).coerceIn(0.1f, 1f)
                    val barHeight = (bottomBandBottom - bottomBandTop) * 0.45f * timeFrac
                    drawLine(
                        color = timeColor.copy(alpha = 0.28f),
                        start = Offset(x, bottomBandBottom),
                        end = Offset(x, bottomBandBottom - barHeight),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Taste dot (-5 at bottom, +5 at top -> or -5 sour bottom, +5 bitter top)
                    val tasteFrac = (shot.tasteScore + 5f) / 10f
                    val tasteY = bottomBandBottom - tasteFrac * (bottomBandBottom - bottomBandTop)
                    val tasteColor = when {
                        shot.tasteScore <= -2 -> SourAmber
                        shot.tasteScore in -1..1 -> BalancedSage
                        else -> BitterTerracotta
                    }

                    if (shot.isGodShot) {
                        drawCircle(
                            color = CremaGold,
                            radius = 8.dp.toPx(),
                            center = Offset(x, tasteY),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                    drawCircle(
                        color = tasteColor,
                        radius = if (shot.isGodShot) 5.dp.toPx() else 4.2.dp.toPx(),
                        center = Offset(x, tasteY)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LegendChip("Oben: Mahlgrad", primaryColor)
                LegendChip("Mitte: 0 = Ausgewogen", BalancedSage)
                LegendChip("Goldring: God Shot", CremaGold)
            }
        }
    }
}

@Composable
private fun LegendChip(label: String, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.padding(top = 1.dp)) {
            drawCircle(color = color, radius = 3.5.dp.toPx())
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}
