package com.reva2473.f1widget.ui.screens.calendar

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reva2473.f1widget.domain.model.LiveSessionState
import com.reva2473.f1widget.domain.model.RaceDriverResult
import com.reva2473.f1widget.domain.model.RaceWeekend
import com.reva2473.f1widget.domain.model.SessionScheduleItem
import com.reva2473.f1widget.ui.components.CircularHeaderButton
import com.reva2473.f1widget.ui.components.DataFreshnessPill
import com.reva2473.f1widget.ui.components.P1TRadialBackground
import com.reva2473.f1widget.ui.theme.LocalF1Accent
import com.reva2473.f1widget.ui.theme.P1TColors
import com.reva2473.f1widget.ui.theme.P1TTheme
import java.util.Locale
import kotlinx.coroutines.launch

private enum class CalendarFilter(val label: String) {
    ALL("All"),
    UPCOMING("Upcoming"),
    COMPLETED("Completed"),
    SPRINT("Sprint")
}

private data class CalendarRoundItem(
    val weekend: RaceWeekend,
    val raceSession: SessionScheduleItem?,
    val roundResults: List<RaceDriverResult>,
    val isLive: Boolean,
    val isCompleted: Boolean,
    val isNext: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeasonCalendarScreen(
    schedule: List<RaceWeekend>,
    resultsByRound: Map<Int, List<RaceDriverResult>> = emptyMap(),
    liveSession: LiveSessionState? = null,
    selectedYear: Int = 2026,
    isRefreshing: Boolean = false,
    lastUpdatedEpochMs: Long = 0L,
    onRefresh: () -> Unit = {},
    onSelectRound: (RaceWeekend, Boolean) -> Unit = { _, _ -> },
    onBackClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selectedFilter by rememberSaveable { mutableStateOf(CalendarFilter.ALL) }
    var pendingScrollToNext by remember { mutableStateOf(false) }

    val nowMillis = remember(schedule, resultsByRound, liveSession, isRefreshing, lastUpdatedEpochMs) {
        System.currentTimeMillis()
    }

    val sortedRounds = remember(schedule, resultsByRound, liveSession, nowMillis) {
        val chronological = schedule.sortedBy { it.round }

        val preliminary = chronological.map { weekend ->
            val roundResults = resultsByRound[weekend.round]
                .orEmpty()
                .ifEmpty { weekend.results }
                .sortedBy { it.position }
            val raceSession = weekend.sessions.firstOrNull { it.isRace }
                ?: weekend.sessions.lastOrNull()
            val isLive = liveSession?.isLive == true &&
                liveSession.grandPrixName.isNotBlank() &&
                (
                    weekend.grandPrixName.equals(liveSession.grandPrixName, ignoreCase = true) ||
                        weekend.grandPrixName.contains(liveSession.grandPrixName, ignoreCase = true) ||
                        liveSession.grandPrixName.contains(weekend.grandPrixName, ignoreCase = true)
                    )
            val isCompleted = !isLive && (
                roundResults.isNotEmpty() ||
                    (raceSession?.utcEpochMillis != null && raceSession.utcEpochMillis < nowMillis)
                )
            CalendarRoundItem(
                weekend = weekend,
                raceSession = raceSession,
                roundResults = roundResults,
                isLive = isLive,
                isCompleted = isCompleted,
                isNext = false
            )
        }

        val nextRoundNumber = preliminary
            .firstOrNull { !it.isLive && !it.isCompleted }
            ?.weekend
            ?.round

        preliminary.map { item ->
            item.copy(
                isNext = !item.isLive && !item.isCompleted && item.weekend.round == nextRoundNumber
            )
        }
    }

    val completedCount = remember(sortedRounds) {
        sortedRounds.count { it.isCompleted }
    }
    val nextRoundItem = remember(sortedRounds) {
        sortedRounds.firstOrNull { it.isNext } ?: sortedRounds.firstOrNull { it.isLive }
    }

    val filteredRounds = remember(sortedRounds, selectedFilter) {
        when (selectedFilter) {
            CalendarFilter.ALL -> sortedRounds
            CalendarFilter.UPCOMING -> sortedRounds.filter { !it.isCompleted }
            CalendarFilter.COMPLETED -> sortedRounds.filter { it.isCompleted }
            CalendarFilter.SPRINT -> sortedRounds.filter { it.weekend.isSprintWeekend }
        }
    }

    val filterCounts = remember(sortedRounds) {
        mapOf(
            CalendarFilter.ALL to sortedRounds.size,
            CalendarFilter.UPCOMING to sortedRounds.count { !it.isCompleted },
            CalendarFilter.COMPLETED to sortedRounds.count { it.isCompleted },
            CalendarFilter.SPRINT to sortedRounds.count { it.weekend.isSprintWeekend }
        )
    }

    val showFreshnessPill = lastUpdatedEpochMs > 0L || isRefreshing
    val headerItemCount = if (showFreshnessPill) 1 else 0

    LaunchedEffect(pendingScrollToNext, filteredRounds, headerItemCount) {
        if (pendingScrollToNext && nextRoundItem != null) {
            val idx = filteredRounds.indexOfFirst { it.weekend.round == nextRoundItem.weekend.round }
            if (idx >= 0) {
                listState.animateScrollToItem(headerItemCount + idx)
            }
            pendingScrollToNext = false
        }
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    P1TRadialBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            SeasonCalendarTopBar(
                selectedYear = selectedYear,
                completedCount = completedCount,
                totalRounds = schedule.size,
                hasNextRound = nextRoundItem != null,
                onBackClick = onBackClick,
                onJumpToNext = {
                    val target = nextRoundItem ?: return@SeasonCalendarTopBar
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val currentIdx = filteredRounds.indexOfFirst { it.weekend.round == target.weekend.round }
                    if (currentIdx >= 0) {
                        coroutineScope.launch {
                            listState.animateScrollToItem(headerItemCount + currentIdx)
                        }
                    } else {
                        selectedFilter = CalendarFilter.ALL
                        pendingScrollToNext = true
                    }
                }
            )

            CalendarFilterRow(
                selected = selectedFilter,
                counts = filterCounts,
                onSelect = { filter ->
                    if (selectedFilter != filter) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedFilter = filter
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 2.dp,
                        bottom = 24.dp + navBarBottom
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showFreshnessPill) {
                        item(key = "calendar_freshness_pill") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                DataFreshnessPill(
                                    lastUpdatedEpochMs = lastUpdatedEpochMs,
                                    isRefreshing = isRefreshing,
                                    isLive = liveSession?.isLive == true
                                )
                            }
                        }
                    }

                    if (filteredRounds.isEmpty()) {
                        item(key = "calendar_empty_state") {
                            EmptyCalendarFilterCard(
                                filter = selectedFilter,
                                selectedYear = selectedYear
                            )
                        }
                    } else {
                        items(
                            items = filteredRounds,
                            key = { "${it.weekend.season}_R${it.weekend.round}_${it.weekend.grandPrixName}" }
                        ) { item ->
                            SeasonRoundCard(
                                item = item,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectRound(item.weekend, item.isCompleted)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonCalendarTopBar(
    selectedYear: Int,
    completedCount: Int,
    totalRounds: Int,
    hasNextRound: Boolean,
    onBackClick: () -> Unit,
    onJumpToNext: () -> Unit
) {
    val primaryAccent = LocalF1Accent.current.primaryAccent
    val adaptiveAccent = P1TTheme.adaptiveTeamText(primaryAccent)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularHeaderButton(onClick = onBackClick) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "$selectedYear Calendar",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = P1TTheme.pillBg,
                border = BorderStroke(1.dp, P1TTheme.pillBorder)
            ) {
                Text(
                    text = "$completedCount / $totalRounds Rounds",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.4.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }

        if (hasNextRound) {
            Surface(
                onClick = onJumpToNext,
                shape = RoundedCornerShape(50),
                color = P1TTheme.accentPillBg(primaryAccent),
                border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.45f)),
                modifier = Modifier.defaultMinSize(minHeight = 36.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Next",
                        color = adaptiveAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Filled.ArrowDownward,
                        contentDescription = "Jump to next race",
                        tint = adaptiveAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarFilterRow(
    selected: CalendarFilter,
    counts: Map<CalendarFilter, Int>,
    onSelect: (CalendarFilter) -> Unit
) {
    val primaryAccent = LocalF1Accent.current.primaryAccent
    val adaptiveAccent = P1TTheme.adaptiveTeamText(primaryAccent)
    val isDark = P1TTheme.isDark

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CalendarFilter.entries.forEach { filter ->
            val isSelected = filter == selected
            val count = counts[filter] ?: 0
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) {
                    P1TTheme.accentPillBg(primaryAccent)
                } else {
                    P1TTheme.pillBg
                },
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                label = "calendar_filter_bg"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) {
                    primaryAccent.copy(alpha = if (isDark) 0.6f else 0.45f)
                } else {
                    P1TTheme.pillBorder
                },
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                label = "calendar_filter_border"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) {
                    adaptiveAccent
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                label = "calendar_filter_text"
            )

            Surface(
                onClick = { onSelect(filter) },
                shape = RoundedCornerShape(50),
                color = bgColor,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.defaultMinSize(minHeight = 36.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filter == CalendarFilter.SPRINT) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = if (isSelected) adaptiveAccent else P1TTheme.sectorYellow,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = filter.label,
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                    Text(
                        text = count.toString(),
                        color = textColor.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SeasonRoundCard(
    item: CalendarRoundItem,
    onClick: () -> Unit
) {
    val weekend = item.weekend
    val raceSession = item.raceSession
    val primaryAccent = LocalF1Accent.current.primaryAccent
    val adaptiveAccent = P1TTheme.adaptiveTeamText(primaryAccent)
    val isDark = P1TTheme.isDark

    val leftAccentColor = when {
        item.isLive -> P1TTheme.accentRed
        item.isNext -> primaryAccent
        item.isCompleted -> P1TTheme.sectorGreen.copy(alpha = if (isDark) 0.72f else 0.85f)
        else -> P1TTheme.borderSubtle
    }

    val cardBorderColor = when {
        item.isLive -> P1TTheme.redFlagBorder
        item.isNext -> primaryAccent.copy(alpha = if (isDark) 0.45f else 0.35f)
        else -> P1TTheme.borderStandingCard
    }

    val raceTimeText = remember(raceSession) {
        val localTime = raceSession?.localTime?.trim().orEmpty()
        if (localTime.isBlank()) {
            ""
        } else {
            val day = raceSession?.dayOfWeek?.trim().orEmpty().ifBlank { "Sun" }
            "$day · $localTime"
        }
    }

    val circuitSubtitle = remember(weekend.circuitName, weekend.location) {
        listOf(weekend.circuitName.trim(), weekend.location.trim())
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = P1TTheme.surfaceStandingCard),
        border = BorderStroke(1.dp, cardBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val barWidth = 4.dp.toPx()
                    drawRect(
                        color = leftAccentColor,
                        topLeft = Offset.Zero,
                        size = Size(width = barWidth, height = size.height)
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 14.dp, top = 13.dp, bottom = 13.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // TOP ROW: Round badge, flag, GP name, right-aligned status / sprint pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    item.isLive -> P1TTheme.redFlagBg
                                    item.isNext -> P1TTheme.accentPillBg(primaryAccent)
                                    else -> P1TTheme.pillBg
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = when {
                                    item.isLive -> P1TTheme.redFlagBorder
                                    item.isNext -> primaryAccent.copy(alpha = 0.45f)
                                    else -> P1TTheme.pillBorder
                                },
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "R%02d", weekend.round),
                            color = when {
                                item.isLive -> P1TTheme.accentRed
                                item.isNext -> adaptiveAccent
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.5.sp
                        )
                    }

                    if (weekend.countryFlagEmoji.isNotBlank()) {
                        Text(
                            text = weekend.countryFlagEmoji,
                            fontSize = 16.sp
                        )
                    }

                    Text(
                        text = weekend.grandPrixName.ifBlank { "Round ${weekend.round}" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (weekend.isSprintWeekend) {
                            StatusBadgePill(
                                label = "SPRINT",
                                bgColor = P1TTheme.sectorYellowBg,
                                borderColor = P1TTheme.sectorYellowBorder,
                                textColor = P1TTheme.sectorYellow
                            )
                        }
                        when {
                            item.isLive -> {
                                StatusBadgePill(
                                    label = "LIVE NOW",
                                    bgColor = P1TTheme.redFlagBg,
                                    borderColor = P1TTheme.redFlagBorder,
                                    textColor = P1TTheme.accentRed,
                                    leadingDotColor = P1TTheme.accentRed
                                )
                            }
                            item.isNext -> {
                                StatusBadgePill(
                                    label = "NEXT RACE",
                                    bgColor = P1TTheme.accentPillBg(primaryAccent),
                                    borderColor = primaryAccent.copy(alpha = 0.45f),
                                    textColor = adaptiveAccent
                                )
                            }
                        }
                    }
                }

                // MIDDLE ROW: Circuit · Location, Date range + race local time
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (circuitSubtitle.isNotBlank()) {
                        Text(
                            text = circuitSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = weekend.dateRangeText.ifBlank { "Date TBC" },
                            color = P1TTheme.textMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        if (raceTimeText.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = P1TTheme.textMuted,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = raceTimeText,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // BOTTOM ROW: Podium pills / Completed label / Next countdown / Live CTA
                when {
                    item.isLive -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(P1TTheme.redFlagBg)
                                .border(1.dp, P1TTheme.redFlagBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(P1TTheme.accentRed)
                            )
                            Text(
                                text = "Live Session Active · Tap for Weekend",
                                color = P1TTheme.accentRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    item.isCompleted && item.roundResults.isNotEmpty() -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item.roundResults.take(3).forEach { result ->
                                PodiumWinnerPill(result = result)
                            }
                        }
                    }

                    item.isCompleted -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = P1TTheme.sectorGreen.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Completed · Tap for results",
                                color = P1TTheme.textMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    item.isNext -> {
                        val countdownLabel = raceSession?.countdownBadge?.takeIf { it.isNotBlank() }
                            ?: if (weekend.daysToGo > 0) "In ${weekend.daysToGo} days" else "Race Week"

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(P1TTheme.accentPillBg(primaryAccent))
                                    .border(1.dp, primaryAccent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = countdownLabel,
                                    color = adaptiveAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }

                            Text(
                                text = "View Weekend →",
                                color = adaptiveAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadgePill(
    label: String,
    bgColor: Color,
    borderColor: Color,
    textColor: Color,
    leadingDotColor: Color? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (leadingDotColor != null) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(leadingDotColor)
            )
        }
        Text(
            text = label,
            color = textColor,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun PodiumWinnerPill(result: RaceDriverResult) {
    val isDark = P1TTheme.isDark
    val rankColor = when (result.position) {
        1 -> if (isDark) P1TColors.GoldTrophy else P1TTheme.poleGold
        2 -> if (isDark) P1TColors.SilverTrophy else Color(0xFF646472)
        3 -> if (isDark) P1TColors.BronzeTrophy else Color(0xFFA85B1A)
        else -> P1TTheme.textMuted
    }
    val teamColor = Color(result.team.colorHex)
    val driverCode = result.driverCode.ifBlank {
        result.driverFullName
            .substringAfterLast(" ")
            .take(3)
            .uppercase(Locale.ROOT)
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(P1TTheme.surfaceInnerCard)
            .border(1.dp, P1TTheme.borderInnerCard, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(rankColor.copy(alpha = if (isDark) 0.18f else 0.14f))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = "P${result.position}",
                color = rankColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
        }

        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(teamColor)
        )

        Text(
            text = driverCode,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    }
}

@Composable
private fun EmptyCalendarFilterCard(
    filter: CalendarFilter,
    selectedYear: Int
) {
    val (title, subtitle) = when (filter) {
        CalendarFilter.ALL -> "No Rounds Scheduled" to "The $selectedYear Formula 1 calendar has no rounds loaded yet."
        CalendarFilter.UPCOMING -> "Season Complete" to "All $selectedYear Grand Prix rounds have concluded."
        CalendarFilter.COMPLETED -> "No Completed Races Yet" to "Race results and podiums will appear here once the $selectedYear season gets underway."
        CalendarFilter.SPRINT -> "No Sprint Weekends" to "There are no Sprint format weekends listed in the $selectedYear calendar."
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = P1TTheme.surfaceStandingCard),
        border = BorderStroke(1.dp, P1TTheme.borderStandingCard),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(P1TTheme.pillBg)
                    .border(1.dp, P1TTheme.pillBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
