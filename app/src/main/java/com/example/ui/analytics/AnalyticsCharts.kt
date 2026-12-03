package com.example.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.formatCurrency
import com.example.ui.theme.*

@Composable
fun IncomeExpenseBarChart(
    points: List<DailyFinancialPoint>,
    modifier: Modifier = Modifier
) {
    val maxVal = (points.maxOfOrNull { maxOf(it.income, it.expense) } ?: 1.0).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = ShambaGreen700, label = "Income")
            LegendDot(color = StatusError, label = "Expenses")
        }

        Spacer(modifier = Modifier.height(12.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val count = points.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.28f).coerceAtMost(24.dp.toPx())
            val baseline = size.height - 6.dp.toPx()
            val chartHeight = baseline - 8.dp.toPx()

            // Horizontal baseline
            drawLine(
                color = Color(0xFFD1D5DB),
                start = Offset(0f, baseline),
                end = Offset(size.width, baseline),
                strokeWidth = 1.5.dp.toPx()
            )

            points.forEachIndexed { idx, point ->
                val centerX = slotWidth * idx + slotWidth / 2f
                val incomeHeight = ((point.income / maxVal) * chartHeight).toFloat().coerceAtLeast(if (point.income > 0) 4.dp.toPx() else 0f)
                val expenseHeight = ((point.expense / maxVal) * chartHeight).toFloat().coerceAtLeast(if (point.expense > 0) 4.dp.toPx() else 0f)

                if (incomeHeight > 0f) {
                    drawRoundRect(
                        color = ShambaGreen700,
                        topLeft = Offset(centerX - barWidth - 2.dp.toPx(), baseline - incomeHeight),
                        size = Size(barWidth, incomeHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
                if (expenseHeight > 0f) {
                    drawRoundRect(
                        color = StatusError,
                        topLeft = Offset(centerX + 2.dp.toPx(), baseline - expenseHeight),
                        size = Size(barWidth, expenseHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { point ->
                Text(
                    text = point.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun EggTrendLineChart(
    points: List<EggTrendPoint>,
    modifier: Modifier = Modifier
) {
    val maxEggs = (points.maxOfOrNull { it.goodEggs + it.damagedEggs } ?: 10).coerceAtLeast(10)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = HarvestGold, label = "Good Eggs")
            LegendDot(color = StatusInfo, label = "Lay Trend")
        }

        Spacer(modifier = Modifier.height(12.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val baseline = size.height - 8.dp.toPx()
            val chartHeight = baseline - 12.dp.toPx()
            val count = points.size

            drawLine(
                color = Color(0xFFD1D5DB),
                start = Offset(0f, baseline),
                end = Offset(size.width, baseline),
                strokeWidth = 1.5.dp.toPx()
            )

            if (count == 1) {
                val p = points.first()
                val y = baseline - ((p.goodEggs.toFloat() / maxEggs) * chartHeight)
                drawCircle(color = HarvestGold, radius = 6.dp.toPx(), center = Offset(size.width / 2f, y))
            } else if (count > 1) {
                val stepX = size.width / (count - 1).coerceAtLeast(1)
                val linePath = Path()

                points.forEachIndexed { idx, pt ->
                    val x = stepX * idx
                    val y = baseline - ((pt.goodEggs.toFloat() / maxEggs) * chartHeight)
                    if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                }

                drawPath(
                    path = linePath,
                    color = StatusInfo,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                points.forEachIndexed { idx, pt ->
                    val x = stepX * idx
                    val y = baseline - ((pt.goodEggs.toFloat() / maxEggs) * chartHeight)
                    drawCircle(color = HarvestGold, radius = 5.dp.toPx(), center = Offset(x, y))
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { pt ->
                Text(
                    text = "${pt.label}\n(${pt.goodEggs})",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SalesBreakdownBars(
    breakdown: List<CategoryBreakdown>,
    currency: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        breakdown.forEach { item ->
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(item.category, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        "${formatCurrency(item.amount, currency)} (${"%.0f".format(item.sharePct)}%)",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = ShambaGreen800
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (item.sharePct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = ShambaGreen700,
                    trackColor = ShambaGreen100
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
