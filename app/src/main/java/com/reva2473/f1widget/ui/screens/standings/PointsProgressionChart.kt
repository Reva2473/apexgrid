package com.reva2473.f1widget.ui.screens.standings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reva2473.f1widget.domain.model.ConstructorStanding
import com.reva2473.f1widget.domain.model.DriverStanding
import com.reva2473.f1widget.domain.model.F1TeamId
import com.reva2473.f1widget.domain.model.RaceDriverResult
import com.reva2473.f1widget.domain.model.RaceWeekend
import com.reva2473.f1widget.ui.theme.P1TTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class PointsProgressionSeries(
    val id: String,
    val label: String,
    val shortCode: String,
    val team: F1TeamId,
    val cumulativePoints: List<Double>,
    val isSecondaryTeamStyle: Boolean = false
)

data class PointsProgressionData(
    val season: Int,
    val roundNumbers: List<Int>,
    val roundNames: List<String>,
    val driverSeries: List<PointsProgressionSeries>,
    val constructorSeries: List<PointsProgressionSeries>
)

fun buildPointsProgressionData(
    season: Int,
    schedule: List<RaceWeekend>,
    resultsByRound: Map<Int, List<RaceDriverResult>>,
    driverStandings: List<DriverStanding>,
    constructorStandings: List<ConstructorStanding>,
    maxSeries: Int = 5
): PointsProgressionData {
    val mergedResultsByRound = mutableMapOf<Int, List<RaceDriverResult>>()
    for (weekend in schedule) {
        if (weekend.round > 0 && weekend.results.isNotEmpty()) {
            mergedResultsByRound[weekend.round] = weekend.results
        }
    }
    for ((round, results) in resultsByRound) {
        if (round > 0 && results.isNotEmpty()) {
            mergedResultsByRound[round] = results
        }
    }

    val sortedRounds = mergedResultsByRound.keys.sorted()
    if (sortedRounds.isEmpty()) {
        return PointsProgressionData(
            season = season,
            roundNumbers = emptyList(),
            roundNames = emptyList(),
            driverSeries = emptyList(),
            constructorSeries = emptyList()
        )
    }

    val scheduleByRound = schedule.associateBy { it.round }
    val roundNames = sortedRounds.map { round ->
        compactRoundName(round, scheduleByRound[round]?.grandPrixName)
    }

    val limit = maxSeries.coerceAtLeast(0)

    val seenDriverTeams = mutableSetOf<F1TeamId>()
    val driverSeries = driverStandings.take(limit).map { driver ->
        val isSecondary = !seenDriverTeams.add(driver.team)
        var runningTotal = 0.0
        val cumulative = sortedRounds.map { round ->
            val roundResults = mergedResultsByRound[round].orEmpty()
            val roundPoints = roundResults
                .filter { result ->
                    (driver.code.isNotBlank() && result.driverCode.equals(driver.code, ignoreCase = true)) ||
                        (driver.fullName.isNotBlank() && result.driverFullName.equals(driver.fullName, ignoreCase = true))
                }
                .sumOf { it.points }
            runningTotal += roundPoints
            runningTotal
        }
        val resolvedLabel = driver.fullName
            .ifBlank { "${driver.firstName} ${driver.lastName}".trim() }
            .ifBlank { driver.code }
        val resolvedCode = driver.code
            .ifBlank { driver.lastName.take(3).uppercase(Locale.ROOT) }
            .ifBlank { resolvedLabel.take(3).uppercase(Locale.ROOT) }
            .ifBlank { "DRV" }
        val resolvedId = driver.driverId
            .ifBlank { resolvedCode }
            .ifBlank { resolvedLabel }

        PointsProgressionSeries(
            id = resolvedId,
            label = resolvedLabel,
            shortCode = resolvedCode,
            team = driver.team,
            cumulativePoints = cumulative,
            isSecondaryTeamStyle = isSecondary
        )
    }

    val constructorSeries = constructorStandings.take(limit).map { constructor ->
        var runningTotal = 0.0
        val cumulative = sortedRounds.map { round ->
            val roundResults = mergedResultsByRound[round].orEmpty()
            val roundPoints = roundResults
                .filter { result -> result.team == constructor.team }
                .sumOf { it.points }
            runningTotal += roundPoints
            runningTotal
        }
        PointsProgressionSeries(
            id = constructor.stableKey,
            label = constructor.resolvedConstructorName,
            shortCode = constructor.team.shortCode,
            team = constructor.team,
            cumulativePoints = cumulative,
            isSecondaryTeamStyle = false
        )
    }

    return PointsProgressionData(
        season = season,
        roundNumbers = sortedRounds,
        roundNames = roundNames,
        driverSeries = driverSeries,
        constructorSeries = constructorSeries
    )
}

private fun compactRoundName(round: Int, grandPrixName: String?): String {
    val cleaned = grandPrixName
        ?.replace(Regex("""\s*Grand\s+Prix\s*""", RegexOption.IGNORE_CASE), " ")
        ?.trim()
        ?.replace(Regex("""\s+"""), " ")
        .orEmpty()
    return cleaned.ifBlank { "R$round" }
}

private fun computeNiceMaxY(rawMax: Double): Double {
    if (rawMax <= 0.0) return 25.0
    val step = if (rawMax <= 100.0) 25.0 else 50.0
    return ceil(rawMax / step) * step
}

private fun formatChartPoints(points: Double): String {
    val rounded = (points * 100.0).roundToLong() / 100.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toInt().toString()
    } else {
        val oneDecimal = (points * 10.0).roundToLong() / 10.0
        if (abs(rounded - oneDecimal) < 1e-6) {
            String.format(Locale.US, "%.1f", oneDecimal)
        } else {
            String.format(Locale.US, "%.2f", rounded)
        }
    }
}

private fun chartSeriesColor(team: F1TeamId): Color =
    if (team != F1TeamId.OTHER) Color(team.colorHex) else Color(0xFF8E8E99)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChampionshipProgressionCard(
    data: PointsProgressionData,
    isConstructorsTab: Boolean,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val activeSeries = if (isConstructorsTab) data.constructorSeries else data.driverSeries

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = P1TTheme.surfaceStandingCard,
        border = BorderStroke(1.dp, P1TTheme.borderStandingCard)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = "CHAMPIONSHIP BATTLE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp
                ),
                color = P1TTheme.textMuted
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Top 5 ${if (isConstructorsTab) "Constructors" else "Drivers"} · Cumulative Points",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (data.roundNumbers.isEmpty() || activeSeries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(P1TTheme.surfaceInnerCard)
                        .border(1.dp, P1TTheme.borderInnerCard, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Points progression will appear once race results are available for ${data.season}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = P1TTheme.textMuted
                    )
                }
                return@Column
            }

            var selectedRoundIndex by remember(data.season, data.roundNumbers.size) {
                mutableIntStateOf((data.roundNumbers.size - 1).coerceAtLeast(0))
            }
            var focusedSeriesId by remember(data.season, isConstructorsTab) {
                mutableStateOf<String?>(null)
            }

            val roundCount = data.roundNumbers.size
            val safeRoundIndex = selectedRoundIndex.coerceIn(0, (roundCount - 1).coerceAtLeast(0))
            val selectedRoundNum = data.roundNumbers[safeRoundIndex]
            val selectedRoundName = data.roundNames.getOrElse(safeRoundIndex) { "R$selectedRoundNum" }

            // Compact round readout bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(P1TTheme.surfaceInnerCard)
                    .border(1.dp, P1TTheme.borderInnerCard, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "R$selectedRoundNum $selectedRoundName",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                val readoutSummary = activeSeries
                    .sortedByDescending { it.cumulativePoints.getOrElse(safeRoundIndex) { 0.0 } }
                    .joinToString(" · ") { s ->
                        "${s.shortCode} ${formatChartPoints(s.cumulativePoints.getOrElse(safeRoundIndex) { 0.0 })}"
                    }
                Text(
                    text = readoutSummary,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 0.sp
                    ),
                    color = P1TTheme.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Multi-line interactive Canvas
            val rawMaxY = remember(activeSeries) {
                activeSeries.maxOfOrNull { s -> s.cumulativePoints.maxOrNull() ?: 0.0 } ?: 0.0
            }
            val niceMaxY = remember(rawMaxY) { computeNiceMaxY(rawMaxY) }
            val textMeasurer = rememberTextMeasurer()
            val axisLabelColor = P1TTheme.textMuted
            val gridLineColor = P1TTheme.dividerSubtle.copy(alpha = 0.7f)
            val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
            val markerInnerColor = P1TTheme.surfaceStandingCard
            val axisTextStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = axisLabelColor
            )

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .pointerInput(roundCount) {
                        val leftPadPx = 34.dp.toPx()
                        val rightPadPx = 12.dp.toPx()
                        fun updateIndexFromX(x: Float) {
                            val plotWidth = (size.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
                            val clamped = (x - leftPadPx).coerceIn(0f, plotWidth)
                            val newIndex = if (roundCount <= 1) {
                                0
                            } else {
                                ((clamped / plotWidth) * (roundCount - 1)).roundToInt()
                                    .coerceIn(0, roundCount - 1)
                            }
                            if (newIndex != selectedRoundIndex) {
                                selectedRoundIndex = newIndex
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        detectTapGestures { offset ->
                            updateIndexFromX(offset.x)
                        }
                    }
                    .pointerInput(roundCount) {
                        val leftPadPx = 34.dp.toPx()
                        val rightPadPx = 12.dp.toPx()
                        fun updateIndexFromX(x: Float) {
                            val plotWidth = (size.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
                            val clamped = (x - leftPadPx).coerceIn(0f, plotWidth)
                            val newIndex = if (roundCount <= 1) {
                                0
                            } else {
                                ((clamped / plotWidth) * (roundCount - 1)).roundToInt()
                                    .coerceIn(0, roundCount - 1)
                            }
                            if (newIndex != selectedRoundIndex) {
                                selectedRoundIndex = newIndex
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            updateIndexFromX(change.position.x)
                        }
                    }
            ) {
                val leftPad = 34.dp.toPx()
                val rightPad = 12.dp.toPx()
                val topPad = 10.dp.toPx()
                val bottomPad = 24.dp.toPx()

                val plotLeft = leftPad
                val plotRight = (size.width - rightPad).coerceAtLeast(plotLeft + 1f)
                val plotTop = topPad
                val plotBottom = (size.height - bottomPad).coerceAtLeast(plotTop + 1f)
                val plotWidth = plotRight - plotLeft
                val plotHeight = plotBottom - plotTop

                fun xForRound(index: Int): Float {
                    return if (roundCount <= 1) {
                        plotLeft + plotWidth / 2f
                    } else {
                        plotLeft + (index.toFloat() / (roundCount - 1).toFloat()) * plotWidth
                    }
                }

                fun yForPoints(points: Double): Float {
                    val ratio = (points / niceMaxY).toFloat().coerceIn(0f, 1f)
                    return plotBottom - ratio * plotHeight
                }

                // 4 horizontal gridlines: 0, 33%, 66%, 100% of niceMaxY
                val fractions = listOf(0f, 1f / 3f, 2f / 3f, 1f)
                for (fraction in fractions) {
                    val y = plotBottom - fraction * plotHeight
                    drawLine(
                        color = gridLineColor,
                        start = Offset(plotLeft, y),
                        end = Offset(plotRight, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    val value = (niceMaxY * fraction).roundToInt()
                    val labelLayout = textMeasurer.measure(
                        text = value.toString(),
                        style = axisTextStyle
                    )
                    drawText(
                        textLayoutResult = labelLayout,
                        topLeft = Offset(
                            x = (plotLeft - labelLayout.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                            y = (y - labelLayout.size.height / 2f).coerceIn(0f, size.height - labelLayout.size.height)
                        )
                    )
                }

                // Vertical dashed crosshair at selectedRoundIndex
                val crosshairX = xForRound(safeRoundIndex)
                drawLine(
                    color = crosshairColor,
                    start = Offset(crosshairX, plotTop),
                    end = Offset(crosshairX, plotBottom),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                )

                // Draw series lines (unfocused first, focused on top)
                val orderedSeries = if (focusedSeriesId != null) {
                    activeSeries.sortedBy { if (it.id == focusedSeriesId) 1 else 0 }
                } else {
                    activeSeries
                }

                for (series in orderedSeries) {
                    val isFocused = focusedSeriesId == null || series.id == focusedSeriesId
                    val alpha = if (isFocused) 1f else 0.2f
                    val strokeWidthPx = if (focusedSeriesId != null && series.id == focusedSeriesId) {
                        3.6.dp.toPx()
                    } else {
                        2.6.dp.toPx()
                    }
                    val baseColor = chartSeriesColor(series.team).copy(alpha = alpha)
                    val dashEffect = if (series.isSecondaryTeamStyle) {
                        PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                    } else {
                        null
                    }

                    if (series.cumulativePoints.size >= 2) {
                        val path = Path()
                        series.cumulativePoints.forEachIndexed { idx, pts ->
                            val x = xForRound(idx)
                            val y = yForPoints(pts)
                            if (idx == 0) {
                                path.moveTo(x, y)
                            } else {
                                path.lineTo(x, y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = baseColor,
                            style = Stroke(
                                width = strokeWidthPx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = dashEffect
                            )
                        )
                    }

                    // Final round subtle dot
                    val lastIdx = series.cumulativePoints.lastIndex
                    if (lastIdx >= 0 && lastIdx != safeRoundIndex) {
                        val lastOffset = Offset(
                            xForRound(lastIdx),
                            yForPoints(series.cumulativePoints[lastIdx])
                        )
                        drawCircle(
                            color = baseColor,
                            radius = 3.2.dp.toPx(),
                            center = lastOffset
                        )
                    }

                    // Highlighted marker at selectedRoundIndex
                    if (safeRoundIndex in series.cumulativePoints.indices) {
                        val selectedOffset = Offset(
                            xForRound(safeRoundIndex),
                            yForPoints(series.cumulativePoints[safeRoundIndex])
                        )
                        val outerRadius = if (focusedSeriesId != null && series.id == focusedSeriesId) {
                            5.5.dp.toPx()
                        } else {
                            4.5.dp.toPx()
                        }
                        drawCircle(
                            color = baseColor,
                            radius = outerRadius,
                            center = selectedOffset
                        )
                        drawCircle(
                            color = markerInnerColor.copy(alpha = alpha),
                            radius = outerRadius * 0.45f,
                            center = selectedOffset
                        )
                    }
                }

                // X-axis round labels (R1 ... Rlast)
                val xLabelIndices = when {
                    roundCount <= 1 -> listOf(0)
                    roundCount <= 5 -> (0 until roundCount).toList()
                    else -> listOf(0, roundCount / 2, roundCount - 1).distinct()
                }
                for (idx in xLabelIndices) {
                    val labelText = "R${data.roundNumbers[idx]}"
                    val layout = textMeasurer.measure(text = labelText, style = axisTextStyle)
                    val rawX = xForRound(idx) - layout.size.width / 2f
                    val clampedX = rawX.coerceIn(plotLeft, (size.width - layout.size.width).coerceAtLeast(plotLeft))
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(
                            x = clampedX,
                            y = plotBottom + 6.dp.toPx()
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Legend pills row
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activeSeries.forEach { series ->
                    val isSelected = focusedSeriesId == series.id
                    val isDimmed = focusedSeriesId != null && !isSelected
                    val lineColor = chartSeriesColor(series.team)
                    val ptsAtRound = series.cumulativePoints.getOrElse(safeRoundIndex) { 0.0 }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                focusedSeriesId = if (isSelected) null else series.id
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) {
                            lineColor.copy(alpha = 0.16f)
                        } else {
                            P1TTheme.pillBg.copy(alpha = if (isDimmed) 0.5f else 1f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) lineColor else P1TTheme.pillBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .width(14.dp)
                                    .height(4.dp)
                            ) {
                                val cy = size.height / 2f
                                drawLine(
                                    color = lineColor.copy(alpha = if (isDimmed) 0.35f else 1f),
                                    start = Offset(0f, cy),
                                    end = Offset(size.width, cy),
                                    strokeWidth = 2.4.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    pathEffect = if (series.isSecondaryTeamStyle) {
                                        PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                                    } else {
                                        null
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = series.shortCode,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.4.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface.copy(
                                    alpha = if (isDimmed) 0.45f else 1f
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = formatChartPoints(ptsAtRound),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.sp
                                ),
                                color = P1TTheme.textMuted.copy(
                                    alpha = if (isDimmed) 0.45f else 1f
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
