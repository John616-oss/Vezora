package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.CategorySlice
import com.example.ui.MonthlyChartPoint
import com.example.ui.theme.LocalVezoraColors
import com.example.util.MoneyUtils

@Composable
fun IncomeExpenseBarChart(
    points: List<MonthlyChartPoint>,
    modifier: Modifier = Modifier
) {
    val colors = LocalVezoraColors.current
    val surfaceLine = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    var triggered by remember { mutableStateOf(false) }
    LaunchedEffect(points) { triggered = true }
    val animProgress by animateFloatAsState(
        targetValue = if (triggered) 1f else 0f,
        animationSpec = tween(durationMillis = 650),
        label = "barChartAnim"
    )

    val maxValue = remember(points) {
        points.maxOfOrNull { maxOf(it.incomeCentavos, it.expenseCentavos) }?.coerceAtLeast(100L) ?: 100L
    }

    Column(modifier = modifier) {
        if (points.all { it.incomeCentavos == 0L && it.expenseCentavos == 0L }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Add income or expenses to view monthly trends.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = labelColor
                )
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val chartHeight = size.height - 16f
                val slotWidth = size.width / points.size.coerceAtLeast(1)
                val barWidth = (slotWidth * 0.28f).coerceIn(10f, 34f)

                // Baseline
                drawLine(
                    color = surfaceLine,
                    start = Offset(0f, chartHeight),
                    end = Offset(size.width, chartHeight),
                    strokeWidth = 2f
                )

                points.forEachIndexed { idx, pt ->
                    val centerX = idx * slotWidth + slotWidth / 2f
                    val incHeight = (pt.incomeCentavos.toFloat() / maxValue.toFloat()) * (chartHeight - 12f) * animProgress
                    val expHeight = (pt.expenseCentavos.toFloat() / maxValue.toFloat()) * (chartHeight - 12f) * animProgress

                    if (incHeight > 0f) {
                        drawRoundRect(
                            color = colors.income,
                            topLeft = Offset(centerX - barWidth - 3f, chartHeight - incHeight),
                            size = Size(barWidth, incHeight),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                    if (expHeight > 0f) {
                        drawRoundRect(
                            color = colors.expense,
                            topLeft = Offset(centerX + 3f, chartHeight - expHeight),
                            size = Size(barWidth, expHeight),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                points.forEach { pt ->
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot(color = colors.income, label = "Income")
                LegendDot(color = colors.expense, label = "Expenses")
            }
        }
    }
}

@Composable
fun ExpenseDonutChart(
    slices: List<CategorySlice>,
    totalCentavos: Long,
    modifier: Modifier = Modifier
) {
    val colors = LocalVezoraColors.current
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    var triggered by remember { mutableStateOf(false) }
    LaunchedEffect(slices) { triggered = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (triggered) 1f else 0f,
        animationSpec = tween(durationMillis = 700),
        label = "donutAnim"
    )

    if (slices.isEmpty() || totalCentavos <= 0L) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(120.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No expenses logged this month.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(132.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 24f
                val diameter = size.minDimension - stroke
                val topLeft = Offset(stroke / 2f, stroke / 2f)
                val arcSize = Size(diameter, diameter)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke)
                )

                var startAngle = -90f
                slices.take(6).forEach { slice ->
                    val sweep = slice.percentage * 360f * sweepProgress
                    if (sweep > 1f) {
                        drawArc(
                            color = Color(slice.colorHex),
                            startAngle = startAngle,
                            sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Spent",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = MoneyUtils.formatCompactPhp(totalCentavos),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.goldPrimary
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            slices.take(5).forEach { slice ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(slice.colorHex))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = slice.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${(slice.percentage * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun GoldTrendLineChart(
    labels: List<String>,
    valuesCentavos: List<Long>,
    lineColor: Color = LocalVezoraColors.current.goldPrimary,
    modifier: Modifier = Modifier
) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

    if (valuesCentavos.isEmpty()) return

    val minVal = remember(valuesCentavos) { valuesCentavos.minOrNull() ?: 0L }
    val maxVal = remember(valuesCentavos) { valuesCentavos.maxOrNull() ?: 0L }
    val span = (maxVal - minVal).coerceAtLeast(100L)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val topPad = 14f
            val bottomPad = 14f
            val usableH = (size.height - topPad - bottomPad).coerceAtLeast(20f)
            val stepX = if (valuesCentavos.size > 1) size.width / (valuesCentavos.size - 1) else size.width

            drawLine(gridColor, Offset(0f, size.height - bottomPad), Offset(size.width, size.height - bottomPad), 1.5f)
            drawLine(gridColor, Offset(0f, topPad), Offset(size.width, topPad), 1f)

            val path = Path()
            val fillPath = Path()
            val coords = valuesCentavos.mapIndexed { idx, v ->
                val x = if (valuesCentavos.size == 1) size.width / 2f else idx * stepX
                val norm = ((v - minVal).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                val y = topPad + usableH * (1f - norm)
                Offset(x, y)
            }

            coords.forEachIndexed { idx, pt ->
                if (idx == 0) {
                    path.moveTo(pt.x, pt.y)
                    fillPath.moveTo(pt.x, size.height - bottomPad)
                    fillPath.lineTo(pt.x, pt.y)
                } else {
                    path.lineTo(pt.x, pt.y)
                    fillPath.lineTo(pt.x, pt.y)
                }
            }
            coords.lastOrNull()?.let { last ->
                fillPath.lineTo(last.x, size.height - bottomPad)
                fillPath.close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                )
            )
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
            coords.forEach { pt ->
                drawCircle(color = lineColor, radius = 7f, center = pt)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { lbl ->
                Text(text = lbl, style = MaterialTheme.typography.labelSmall, color = labelColor)
            }
        }
    }
}

@Composable
fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
