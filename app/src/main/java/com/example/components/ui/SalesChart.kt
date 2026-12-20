package com.example.components.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.SalesPoint
import com.example.lib.Formatters
import kotlin.math.abs

@Composable
fun SalesLineChart(
    points: List<SalesPoint>,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return

    var selectedIndex by remember(points) { mutableStateOf(points.lastIndex) }
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 550),
        label = "chartReveal",
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    val maxRev = remember(points) { (points.maxOfOrNull { it.revenueInr } ?: 1.0) * 1.12 }
    val minRev = 0.0

    Column(modifier = modifier.fillMaxWidth()) {
        val activePoint = points.getOrNull(selectedIndex) ?: points.last()
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Period: ${activePoint.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = labelColor,
                    )
                    Text(
                        text = Formatters.formatInr(activePoint.revenueInr),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "${activePoint.ordersCount} orders",
                    style = MaterialTheme.typography.labelLarge,
                    color = primaryColor,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
        ) {
            Column(
                modifier = Modifier
                    .width(56.dp)
                    .fillMaxHeight()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = Formatters.formatInrCompact(maxRev),
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                )
                Text(
                    text = Formatters.formatInrCompact(maxRev * 0.5),
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                )
                Text(
                    text = "₹0",
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                )
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(points) {
                            detectTapGestures { tapOffset ->
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                val stepX = if (points.size > 1) width / (points.size - 1) else width
                                var bestIdx = 0
                                var bestDist = Float.MAX_VALUE
                                points.indices.forEach { idx ->
                                    val x = if (points.size > 1) idx * stepX else width / 2f
                                    val d = abs(tapOffset.x - x)
                                    if (d < bestDist) {
                                        bestDist = d
                                        bestIdx = idx
                                    }
                                }
                                selectedIndex = bestIdx
                            }
                        },
                ) {
                    val w = size.width
                    val h = size.height
                    val padTop = 10.dp.toPx()
                    val padBottom = 10.dp.toPx()
                    val chartH = (h - padTop - padBottom).coerceAtLeast(1f)

                    // Horizontal dashed gridlines
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = padTop + chartH * frac
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                        )
                    }

                    val stepX = if (points.size > 1) w / (points.size - 1) else w
                    val coords = points.mapIndexed { idx, pt ->
                        val x = if (points.size > 1) idx * stepX else w / 2f
                        val norm = ((pt.revenueInr - minRev) / (maxRev - minRev)).toFloat().coerceIn(0f, 1f)
                        val y = padTop + chartH * (1f - norm * animProgress)
                        Offset(x, y)
                    }

                    if (coords.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            for (i in 1 until coords.size) {
                                val prev = coords[i - 1]
                                val curr = coords[i]
                                val midX = (prev.x + curr.x) / 2f
                                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(coords.last().x, padTop + chartH)
                            lineTo(coords.first().x, padTop + chartH)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    primaryColor.copy(alpha = 0.22f),
                                    primaryColor.copy(alpha = 0.01f),
                                ),
                                startY = padTop,
                                endY = padTop + chartH,
                            ),
                        )

                        drawPath(
                            path = linePath,
                            color = primaryColor,
                            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    coords.forEachIndexed { idx, pt ->
                        val isSelected = idx == selectedIndex
                        if (isSelected) {
                            drawLine(
                                color = primaryColor.copy(alpha = 0.35f),
                                start = Offset(pt.x, padTop),
                                end = Offset(pt.x, padTop + chartH),
                                strokeWidth = 1.5.dp.toPx(),
                            )
                            drawCircle(
                                color = primaryColor.copy(alpha = 0.2f),
                                radius = 10.dp.toPx(),
                                center = pt,
                            )
                        }
                        drawCircle(
                            color = surfaceColor,
                            radius = if (isSelected) 5.5.dp.toPx() else 4.dp.toPx(),
                            center = pt,
                        )
                        drawCircle(
                            color = primaryColor,
                            radius = if (isSelected) 5.5.dp.toPx() else 4.dp.toPx(),
                            center = pt,
                            style = Stroke(width = 2.2.dp.toPx()),
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    points.forEachIndexed { idx, pt ->
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                            color = if (idx == selectedIndex) primaryColor else labelColor,
                        )
                    }
                }
            }
        }
    }
}
