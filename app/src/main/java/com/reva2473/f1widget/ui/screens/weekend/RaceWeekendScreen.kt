package com.reva2473.f1widget.ui.screens.weekend

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.reva2473.f1widget.data.seed.SeedDataProvider
import com.reva2473.f1widget.domain.model.RaceDriverResult
import com.reva2473.f1widget.domain.model.RaceWeekend
import com.reva2473.f1widget.domain.model.SessionScheduleItem
import com.reva2473.f1widget.ui.components.ApexMotion
import com.reva2473.f1widget.ui.components.CircularHeaderButton
import com.reva2473.f1widget.ui.components.DataFreshnessPill
import com.reva2473.f1widget.ui.components.DriverPortraitAvatar
import com.reva2473.f1widget.ui.components.FloatingPillBottomBar
import com.reva2473.f1widget.ui.components.MultiSectorCircuitMap
import com.reva2473.f1widget.ui.components.P1TRadialBackground
import com.reva2473.f1widget.ui.components.TyreCompoundBadge
import com.reva2473.f1widget.ui.theme.LocalF1Accent
import com.reva2473.f1widget.ui.theme.P1TColors
import com.reva2473.f1widget.ui.theme.P1TTheme

enum class WeekendFilterTab(val label: String) {
    WEEKEND_SCHEDULE("Weekend Schedule"),
    RACE_RESULTS("Race Results"),
    QUALIFYING("Qualifying"),
    PIT_STOPS("Pit Stops"),
    RACE_INFO("Race Info"),
    CIRCUIT_INFO("Circuit Info")
}

@Composable
fun SepangSectorMapCanvas(modifier: Modifier = Modifier) {
    MultiSectorCircuitMap(circuitType = "SEPANG", modifier = modifier)
}

@Composable
fun InterlagosSectorMapCanvas(modifier: Modifier = Modifier) {
    MultiSectorCircuitMap(circuitType = "INTERLAGOS", modifier = modifier)
}

@Composable
fun YasMarinaSectorMapCanvas(modifier: Modifier = Modifier) {
    MultiSectorCircuitMap(circuitType = "YAS_MARINA", modifier = modifier)
}

private val LocalWeekendCircuitSpecs = compositionLocalOf<RaceWeekend?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaceWeekendScreen(
    modifier: Modifier = Modifier,
    weekend: RaceWeekend? = null,
    selectedGrandPrix: String = "",
    schedule: List<RaceWeekend> = SeedDataProvider.getSeasonSchedule(2026),
    initialTab: WeekendFilterTab = WeekendFilterTab.WEEKEND_SCHEDULE,
    reminderSessionKeys: Set<String> = emptySet(),
    showBottomBar: Boolean = true,
    onToggleSessionReminder: (sessionKey: String, enabled: Boolean) -> Unit = { _, _ -> },
    onSelectGrandPrix: (String) -> Unit = {},
    onOpenCalendar: (() -> Unit)? = null,
    onBackClick: () -> Unit = {},
    onTabSelected: (String) -> Unit = {},
    navigationToken: Int = 0,
    selectedYear: Int = weekend?.season ?: schedule.firstOrNull()?.season ?: 2026,
    isRefreshing: Boolean = false,
    lastUpdatedEpochMs: Long = 0L,
    onRefresh: () -> Unit = {}
) {
    var selectedFilter by rememberSaveable(initialTab) { mutableStateOf(initialTab) }
    var lastAppliedInitialTab by rememberSaveable { mutableStateOf(initialTab) }
    var lastAppliedNavigationToken by rememberSaveable { mutableStateOf(navigationToken) }
    LaunchedEffect(initialTab, navigationToken) {
        if (initialTab != lastAppliedInitialTab || navigationToken != lastAppliedNavigationToken) {
            selectedFilter = initialTab
            lastAppliedInitialTab = initialTab
            lastAppliedNavigationToken = navigationToken
        }
    }
    var currentSelectedGp by rememberSaveable { mutableStateOf(selectedGrandPrix) }
    LaunchedEffect(selectedGrandPrix, navigationToken) {
        currentSelectedGp = selectedGrandPrix
    }
    var gpDropdownExpanded by remember { mutableStateOf(false) }

    val yearRegex = remember { Regex("\\b(19\\d{2}|20\\d{2})\\b") }
    val formatGpLabel: (RaceWeekend) -> String = { rw ->
        if (rw.grandPrixName.contains(rw.season.toString())) rw.grandPrixName
        else "${rw.grandPrixName} ${rw.season}"
    }

    val activeSeason = weekend?.season ?: schedule.firstOrNull()?.season ?: selectedYear
    val effectiveSchedule = remember(schedule, activeSeason) {
        val seasonMatched = schedule.filter { it.season == activeSeason }
        when {
            seasonMatched.isNotEmpty() -> seasonMatched
            schedule.isNotEmpty() && activeSeason == 2026 -> schedule
            else -> SeedDataProvider.getSeasonSchedule(activeSeason).ifEmpty { schedule }
        }
    }

    val gpOptions = remember(effectiveSchedule, weekend) {
        buildList {
            weekend?.let { add(formatGpLabel(it)) }
            effectiveSchedule.forEach { rw -> add(formatGpLabel(rw)) }
        }.distinct()
    }

    val effectiveWeekend: RaceWeekend = remember(weekend, effectiveSchedule, currentSelectedGp, selectedGrandPrix, activeSeason) {
        val target = currentSelectedGp.ifBlank { selectedGrandPrix }.trim()
        if (target.isBlank()) {
            weekend ?: effectiveSchedule.firstOrNull() ?: SeedDataProvider.getNextRaceWeekend()
        } else {
            val explicitYear = yearRegex.find(target)?.groupValues?.get(1)?.toIntOrNull()
            val cleanTarget = target.replace(yearRegex, "").replace(Regex("\\s+"), " ").trim()

            fun isLocationCompatible(rw: RaceWeekend): Boolean {
                val mentionsMalaysia = cleanTarget.contains("Malaysia", ignoreCase = true) ||
                    cleanTarget.contains("Sepang", ignoreCase = true) ||
                    cleanTarget.contains("Kuala Lumpur", ignoreCase = true)
                val rwIsMalaysia = rw.grandPrixName.contains("Malaysia", ignoreCase = true) ||
                    rw.location.contains("Malaysia", ignoreCase = true) ||
                    rw.circuitName.contains("Sepang", ignoreCase = true) ||
                    rw.circuitType.equals("SEPANG", ignoreCase = true) ||
                    rw.circuitId.equals("SEPANG", ignoreCase = true)
                if (mentionsMalaysia && !rwIsMalaysia) return false

                val mentionsSakhir = cleanTarget.contains("Sakhir", ignoreCase = true) ||
                    cleanTarget.contains("Bahrain International", ignoreCase = true)
                if (mentionsSakhir && rwIsMalaysia) return false

                val onlyBahrainNoMalaysia = cleanTarget.contains("Bahrain", ignoreCase = true) && !mentionsMalaysia
                if (onlyBahrainNoMalaysia && rwIsMalaysia) return false

                return true
            }

            fun matchesExactly(rw: RaceWeekend): Boolean {
                if (explicitYear != null && rw.season != explicitYear) return false
                if (!isLocationCompatible(rw)) return false
                val label = formatGpLabel(rw)
                return label.equals(target, ignoreCase = true) ||
                    rw.grandPrixName.equals(target, ignoreCase = true) ||
                    (cleanTarget.isNotBlank() && rw.grandPrixName.equals(cleanTarget, ignoreCase = true)) ||
                    rw.circuitName.equals(target, ignoreCase = true) ||
                    (cleanTarget.isNotBlank() && rw.circuitName.equals(cleanTarget, ignoreCase = true)) ||
                    rw.location.equals(target, ignoreCase = true) ||
                    (cleanTarget.isNotBlank() && rw.location.equals(cleanTarget, ignoreCase = true))
            }

            fun matchesLoosely(rw: RaceWeekend): Boolean {
                if (explicitYear != null && rw.season != explicitYear) return false
                if (cleanTarget.isBlank()) return false
                if (!isLocationCompatible(rw)) return false
                return rw.grandPrixName.contains(cleanTarget, ignoreCase = true) ||
                    cleanTarget.contains(rw.grandPrixName, ignoreCase = true) ||
                    rw.circuitName.contains(cleanTarget, ignoreCase = true) ||
                    cleanTarget.contains(rw.circuitName, ignoreCase = true) ||
                    rw.location.contains(cleanTarget, ignoreCase = true) ||
                    cleanTarget.contains(rw.location, ignoreCase = true)
            }

            // 1. Exact match against active schedule
            val exactFromSchedule = effectiveSchedule.firstOrNull(::matchesExactly)
            if (exactFromSchedule != null) {
                if (weekend != null &&
                    weekend.season == exactFromSchedule.season &&
                    weekend.round == exactFromSchedule.round &&
                    weekend.grandPrixName.equals(exactFromSchedule.grandPrixName, ignoreCase = true)
                ) {
                    weekend
                } else {
                    exactFromSchedule
                }
            } else if (weekend != null && matchesExactly(weekend)) {
                // 2. Exact match against passed-in weekend
                weekend
            } else if (explicitYear != null && explicitYear != activeSeason) {
                // 3. Explicit historical/other-season lookup
                val yearSchedule = SeedDataProvider.getSeasonSchedule(explicitYear)
                yearSchedule.firstOrNull(::matchesExactly)
                    ?: yearSchedule.firstOrNull(::matchesLoosely)
                    ?: when {
                        explicitYear == 2023 && target.contains("Abu Dhabi", ignoreCase = true) ->
                            SeedDataProvider.getAbuDhabi2023Results()
                        explicitYear == 2024 && (
                            target.contains("São Paulo", ignoreCase = true) ||
                                target.contains("Sao Paulo", ignoreCase = true) ||
                                target.contains("Brazilian", ignoreCase = true)
                            ) -> SeedDataProvider.getSaoPaulo2024Results()
                        else -> weekend ?: effectiveSchedule.firstOrNull() ?: SeedDataProvider.getNextRaceWeekend()
                    }
            } else {
                // 4. Loose match against active schedule -> passed-in weekend -> fallback
                val looseFromSchedule = effectiveSchedule.firstOrNull(::matchesLoosely)
                when {
                    looseFromSchedule != null && weekend != null &&
                        weekend.season == looseFromSchedule.season &&
                        weekend.round == looseFromSchedule.round &&
                        weekend.grandPrixName.equals(looseFromSchedule.grandPrixName, ignoreCase = true) -> weekend
                    looseFromSchedule != null -> looseFromSchedule
                    weekend != null && matchesLoosely(weekend) -> weekend
                    else -> weekend ?: effectiveSchedule.firstOrNull() ?: SeedDataProvider.getNextRaceWeekend()
                }
            }
        }
    }

    val selectedGpIndex = remember(gpOptions, effectiveWeekend.grandPrixName, effectiveWeekend.season, effectiveWeekend.circuitId) {
        val effectiveLabel = formatGpLabel(effectiveWeekend)
        val exactIdx = gpOptions.indexOfFirst { option ->
            option.equals(effectiveLabel, ignoreCase = true)
        }
        if (exactIdx >= 0) {
            exactIdx
        } else {
            val effectiveIsMalaysia = effectiveWeekend.grandPrixName.contains("Malaysia", ignoreCase = true) ||
                effectiveWeekend.circuitName.contains("Sepang", ignoreCase = true) ||
                effectiveWeekend.circuitType.equals("SEPANG", ignoreCase = true) ||
                effectiveWeekend.circuitId.equals("SEPANG", ignoreCase = true)
            gpOptions.indexOfFirst { option ->
                val optionIsMalaysia = option.contains("Malaysia", ignoreCase = true) ||
                    option.contains("Sepang", ignoreCase = true)
                option.contains(effectiveWeekend.season.toString()) &&
                    option.contains(effectiveWeekend.grandPrixName, ignoreCase = true) &&
                    optionIsMalaysia == effectiveIsMalaysia
            }
        }
    }

    val activeSessions = effectiveWeekend.sessions
    val activeResults = effectiveWeekend.results
    val isDark = P1TTheme.isDark

    P1TRadialBackground(
        modifier = modifier,
        overrideGlowColor = if (isDark) Color(0xFF6B3E16) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // HEADER WITH GP SELECTOR
            WeekendTopBar(
                currentGpName = gpOptions.getOrElse(selectedGpIndex) { formatGpLabel(effectiveWeekend) },
                options = gpOptions,
                expanded = gpDropdownExpanded,
                onExpandedChange = { gpDropdownExpanded = it },
                onSelectOption = { index ->
                    val chosenGp = gpOptions[index]
                    currentSelectedGp = chosenGp
                    onSelectGrandPrix(chosenGp)
                },
                onBackClick = onBackClick,
                onOpenCalendar = onOpenCalendar,
                onToggleView = {
                    selectedFilter = if (selectedFilter == WeekendFilterTab.CIRCUIT_INFO) {
                        WeekendFilterTab.WEEKEND_SCHEDULE
                    } else {
                        WeekendFilterTab.CIRCUIT_INFO
                    }
                }
            )

            // SCROLLABLE CONTENT WITH PULL-TO-REFRESH
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (lastUpdatedEpochMs > 0L || isRefreshing) {
                        item(key = "freshness_pill") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                DataFreshnessPill(
                                    lastUpdatedEpochMs = lastUpdatedEpochMs,
                                    isRefreshing = isRefreshing
                                )
                            }
                        }
                    }

                    // CIRCUIT HERO CARD
                item {
                    CompositionLocalProvider(LocalWeekendCircuitSpecs provides effectiveWeekend) {
                        WeekendCircuitHeaderCard(
                            grandPrixName = effectiveWeekend.grandPrixName,
                            circuitName = effectiveWeekend.circuitName,
                            location = effectiveWeekend.location,
                            roundText = "ROUND ${effectiveWeekend.round}",
                            lapsText = "RACE - ${effectiveWeekend.totalLaps} LAPS",
                            circuitType = effectiveWeekend.circuitType,
                            dateRangeText = effectiveWeekend.dateRangeText,
                            circuitId = effectiveWeekend.circuitId.ifBlank { effectiveWeekend.circuitType }
                        )
                    }
                }

                // FILTER CHIPS ROW
                item {
                    Spacer(modifier = Modifier.height(14.dp))
                    WeekendFilterChips(
                        selected = selectedFilter,
                        onSelect = { selectedFilter = it }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // TAB CONTENT
                when (selectedFilter) {
                    WeekendFilterTab.WEEKEND_SCHEDULE -> {
                        if (activeSessions.isEmpty()) {
                            item {
                                EmptyWeekendTabCard(
                                    title = "Session schedule unavailable",
                                    subtitle = "Session timetable is not available for ${effectiveWeekend.grandPrixName} (${effectiveWeekend.season})"
                                )
                            }
                        } else {
                            item {
                                WeekendScheduleSection(
                                    sessions = activeSessions,
                                    season = effectiveWeekend.season,
                                    round = effectiveWeekend.round,
                                    reminderSessionKeys = reminderSessionKeys,
                                    onToggleSessionReminder = onToggleSessionReminder
                                )
                            }
                        }
                    }
                    WeekendFilterTab.RACE_RESULTS -> {
                        if (activeResults.isEmpty()) {
                            item {
                                EmptyWeekendTabCard(
                                    title = "Race Results Pending",
                                    subtitle = "Race results available after the Grand Prix"
                                )
                            }
                        } else {
                            items(
                                items = activeResults,
                                key = { "${effectiveWeekend.season}_${effectiveWeekend.round}_${it.driverCode}" }
                            ) { result ->
                                RaceResultExpandedCard(
                                    result = result,
                                    season = effectiveWeekend.season,
                                    round = effectiveWeekend.round
                                )
                            }
                        }
                    }
                    WeekendFilterTab.PIT_STOPS -> {
                        if (activeResults.isEmpty()) {
                            item {
                                EmptyWeekendTabCard(
                                    title = "Pit Stop Data Pending",
                                    subtitle = "Pit stop and tyre stint data available after the Grand Prix"
                                )
                            }
                        } else if (activeResults.none { it.stints.isNotEmpty() }) {
                            item {
                                EmptyWeekendTabCard(
                                    title = "Pit stop data unavailable for this race",
                                    subtitle = "Tyre stint and pit stop timings are not available for ${effectiveWeekend.grandPrixName} (${effectiveWeekend.season})"
                                )
                            }
                        } else {
                            items(
                                items = activeResults,
                                key = { "pit_${effectiveWeekend.season}_${effectiveWeekend.round}_${it.driverCode}" }
                            ) { result ->
                                PitStopsSummaryCard(result = result)
                            }
                        }
                    }
                    WeekendFilterTab.QUALIFYING -> {
                        if (activeResults.isEmpty()) {
                            item {
                                EmptyWeekendTabCard(
                                    title = "Qualifying Results Pending",
                                    subtitle = "Qualifying classification available after the qualifying session"
                                )
                            }
                        } else {
                            val sortedQuali = activeResults.sortedWith(
                                compareBy(
                                    { it.qualifyingPosition.removePrefix("P").toIntOrNull() ?: Int.MAX_VALUE },
                                    { it.position }
                                )
                            )
                            items(
                                items = sortedQuali,
                                key = { "quali_${effectiveWeekend.season}_${effectiveWeekend.round}_${it.driverCode}" }
                            ) { result ->
                                QualifyingResultRow(result = result)
                            }
                        }
                    }
                    WeekendFilterTab.RACE_INFO -> {
                        item {
                            RaceInfoSection(weekend = effectiveWeekend, results = activeResults)
                        }
                    }
                    WeekendFilterTab.CIRCUIT_INFO -> {
                        item {
                            CircuitInfoSection(weekend = effectiveWeekend)
                        }
                    }
                }

                item {
                    Spacer(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .height(96.dp)
                    )
                }
            }
            }
        }

        // Floating Pill Bottom Bar
        if (showBottomBar) {
            FloatingPillBottomBar(
                currentTab = "Season",
                onSelectTab = { tab ->
                    when (tab) {
                        "Home" -> onTabSelected("Home")
                        "Season" -> Unit
                        "Standings" -> onTabSelected("Standings")
                        "Settings" -> onTabSelected("Settings")
                        else -> onTabSelected(tab)
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

/**
 * Top bar with Back Button, Dropdown GP selector, and More Vert
 */
@Composable
private fun WeekendTopBar(
    currentGpName: String,
    options: List<String>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelectOption: (Int) -> Unit,
    onBackClick: () -> Unit,
    onOpenCalendar: (() -> Unit)? = null,
    onToggleView: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val primaryAccent = LocalF1Accent.current.primaryAccent
    val adaptiveAccent = P1TTheme.adaptiveTeamText(primaryAccent)
    var moreMenuExpanded by remember { mutableStateOf(false) }
    val dropdownChevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
        label = "gp_dropdown_chevron_rotation"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularHeaderButton(onClick = onBackClick) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp)
            )
        }

        // GP Picker Dropdown
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onExpandedChange(true) },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(P1TTheme.pillBg)
                        .border(1.dp, P1TTheme.pillBorder, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = currentGpName,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Select GP",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer { rotationZ = dropdownChevronRotation }
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) },
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                options.forEachIndexed { index, option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option,
                                color = if (option == currentGpName) adaptiveAccent else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (option == currentGpName) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSelectOption(index)
                            onExpandedChange(false)
                        }
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onOpenCalendar != null) {
                CircularHeaderButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenCalendar()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Full Season Calendar",
                        tint = adaptiveAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box {
                CircularHeaderButton(onClick = { moreMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = moreMenuExpanded,
                    onDismissRequest = { moreMenuExpanded = false },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (onOpenCalendar != null) {
                        DropdownMenuItem(
                            text = { Text("Full 24-Round Calendar", color = adaptiveAccent, fontWeight = FontWeight.SemiBold) },
                            onClick = {
                                moreMenuExpanded = false
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenCalendar()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Next Grand Prix ↻", color = MaterialTheme.colorScheme.onSurface) },
                        enabled = options.isNotEmpty(),
                        onClick = {
                            moreMenuExpanded = false
                            if (options.isNotEmpty()) {
                                val currentIdx = options.indexOf(currentGpName)
                                val nextIdx = (if (currentIdx >= 0) currentIdx + 1 else 0) % options.size
                                onSelectOption(nextIdx)
                            }
                        }
                    )
                    if (onToggleView != null) {
                        DropdownMenuItem(
                            text = { Text("Toggle Circuit / Schedule", color = MaterialTheme.colorScheme.onSurface) },
                            onClick = {
                                moreMenuExpanded = false
                                onToggleView()
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Header card with circuit name, location, date, round & laps pills,
 * glowing MultiSectorCircuitMap, and bottom 3-column motorsport spec bar.
 */
@Composable
fun WeekendCircuitHeaderCard(
    grandPrixName: String,
    circuitName: String,
    location: String,
    roundText: String,
    lapsText: String,
    modifier: Modifier = Modifier,
    circuitType: String = "SEPANG",
    dateRangeText: String = "",
    circuitId: String = circuitType
) {
    val primaryAccent = LocalF1Accent.current.primaryAccent
    val adaptiveAccent = P1TTheme.adaptiveTeamText(primaryAccent)
    val isDark = P1TTheme.isDark
    val localWeekend = LocalWeekendCircuitSpecs.current

    val resolvedWeekend = remember(localWeekend, circuitId, circuitType, circuitName, grandPrixName) {
        if (localWeekend != null) {
            localWeekend
        } else {
            val candidates = SeedDataProvider.getSeasonSchedule(2026) +
                listOf(
                    SeedDataProvider.getNextRaceWeekend(),
                    SeedDataProvider.getSaoPaulo2024Results(),
                    SeedDataProvider.getAbuDhabi2023Results()
                )
            val key = circuitId.ifBlank { circuitType }.trim()
            candidates.firstOrNull { rw ->
                (key.isNotBlank() && (rw.circuitId.equals(key, ignoreCase = true) || rw.circuitType.equals(key, ignoreCase = true))) ||
                    (circuitName.isNotBlank() && rw.circuitName.equals(circuitName, ignoreCase = true)) ||
                    (grandPrixName.isNotBlank() && rw.grandPrixName.equals(grandPrixName, ignoreCase = true))
            }
        }
    }

    val parsedLaps = remember(lapsText, resolvedWeekend) {
        resolvedWeekend?.totalLaps?.takeIf { it > 0 }
            ?: Regex("\\d+").find(lapsText)?.value?.toIntOrNull()
    }
    val lengthKmStr = resolvedWeekend?.circuitLengthKm?.trim()?.takeIf { it.isNotBlank() }
    val lengthDouble = lengthKmStr?.toDoubleOrNull()
    val corners = resolvedWeekend?.totalCorners?.takeIf { it > 0 }

    val lengthValue = if (lengthKmStr != null) "$lengthKmStr km" else "—"
    val lapsValue = if (parsedLaps != null && parsedLaps > 0) "$parsedLaps" else "—"
    val thirdSpecLabel: String
    val thirdSpecValue: String
    when {
        corners != null -> {
            thirdSpecLabel = "TURNS"
            thirdSpecValue = "$corners"
        }
        parsedLaps != null && lengthDouble != null && lengthDouble > 0.0 -> {
            thirdSpecLabel = "DISTANCE"
            thirdSpecValue = String.format(java.util.Locale.US, "%.1f km", parsedLaps * lengthDouble)
        }
        else -> {
            thirdSpecLabel = "TURNS"
            thirdSpecValue = "—"
        }
    }

    val cardContainerColor = if (isDark) P1TColors.SurfaceCard else MaterialTheme.colorScheme.surface
    val cardBorderColor = if (isDark) P1TTheme.glassBorder else MaterialTheme.colorScheme.outline

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .border(1.dp, cardBorderColor, RoundedCornerShape(22.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val topWash = Brush.verticalGradient(
                        colors = listOf(
                            primaryAccent.copy(alpha = if (isDark) 0.12f else 0.05f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.45f
                    )
                    onDrawBehind {
                        drawRect(brush = topWash)
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                // Badges row: ROUND 20 | RACE - 69 LAPS
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(P1TTheme.accentPillBg(primaryAccent))
                            .border(1.dp, primaryAccent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = roundText,
                            color = adaptiveAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(P1TTheme.pillBg)
                            .border(1.dp, P1TTheme.pillBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = lapsText,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Grand Prix Name & Subtitle
                Text(
                    text = grandPrixName,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val subtitle = if (dateRangeText.isNotBlank()) {
                    "$circuitName · $location · $dateRangeText"
                } else {
                    "$circuitName · $location"
                }
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Glowing Multi-sector circuit map container
                val resolvedCircuitKey = circuitId.ifBlank { circuitType }.uppercase()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(204.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(P1TTheme.surfaceInnerCard.copy(alpha = if (isDark) 0.72f else 0.55f))
                        .drawWithCache {
                            val glowBrush = Brush.radialGradient(
                                colors = listOf(
                                    primaryAccent.copy(alpha = if (isDark) 0.16f else 0.08f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = size.minDimension * 0.7f
                            )
                            onDrawBehind {
                                drawRect(brush = glowBrush)
                            }
                        }
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (resolvedCircuitKey) {
                        "YAS_MARINA", "YAS MARINA", "ABU_DHABI", "ABU DHABI" -> YasMarinaSectorMapCanvas(modifier = Modifier.fillMaxSize())
                        "INTERLAGOS", "BRAZIL", "SAO_PAULO", "SAO PAULO" -> InterlagosSectorMapCanvas(modifier = Modifier.fillMaxSize())
                        "SEPANG", "MALAYSIA" -> SepangSectorMapCanvas(modifier = Modifier.fillMaxSize())
                        else -> MultiSectorCircuitMap(circuitType = resolvedCircuitKey, modifier = Modifier.fillMaxSize())
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                HorizontalDivider(
                    thickness = 1.dp,
                    color = P1TTheme.dividerSubtle
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom 3-column motorsport spec bar separated by hairline dividers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircuitSpecColumn(
                        label = "LENGTH",
                        value = lengthValue,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.height(28.dp),
                        thickness = 1.dp,
                        color = P1TTheme.dividerSubtle
                    )
                    CircuitSpecColumn(
                        label = "LAPS",
                        value = lapsValue,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.height(28.dp),
                        thickness = 1.dp,
                        color = P1TTheme.dividerSubtle
                    )
                    CircuitSpecColumn(
                        label = thirdSpecLabel,
                        value = thirdSpecValue,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CircuitSpecColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            color = P1TTheme.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = value,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Horizontal Filter Chips: Weekend Schedule, Race Results, Qualifying, Pit Stops, Race Info, Circuit Info
 */
@Composable
private fun WeekendFilterChips(
    selected: WeekendFilterTab,
    onSelect: (WeekendFilterTab) -> Unit
) {
    val scrollState = rememberScrollState()
    val primaryAccent = LocalF1Accent.current.primaryAccent
    val onAccentColor = P1TTheme.onColor(primaryAccent)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WeekendFilterTab.entries.forEach { tab ->
            val isSelected = tab == selected
            val chipBg by animateColorAsState(
                targetValue = if (isSelected) primaryAccent else MaterialTheme.colorScheme.surface,
                animationSpec = tween(durationMillis = 180, easing = ApexMotion.FastEase),
                label = "weekend_filter_chip_bg"
            )
            val chipBorder by animateColorAsState(
                targetValue = if (isSelected) primaryAccent else MaterialTheme.colorScheme.outline,
                animationSpec = tween(durationMillis = 180, easing = ApexMotion.FastEase),
                label = "weekend_filter_chip_border"
            )
            val chipTextColor by animateColorAsState(
                targetValue = if (isSelected) onAccentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(durationMillis = 180, easing = ApexMotion.FastEase),
                label = "weekend_filter_chip_text"
            )
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelect(tab) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(chipBg)
                        .border(
                            1.dp,
                            chipBorder,
                            RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = tab.label,
                        color = chipTextColor,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyWeekendTabCard(
    title: String,
    subtitle: String
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Schedule timeline: left-hand date column (FRI / SAT / SUN + day) beside dark rounded session cards
 * with glowing accent indicators for Race/Qualifying, local time, non-wrapping countdown badge, and aligned reminder slot.
 */
@Composable
private fun WeekendScheduleSection(
    sessions: List<SessionScheduleItem>,
    season: Int = 2026,
    round: Int = 0,
    reminderSessionKeys: Set<String> = emptySet(),
    onToggleSessionReminder: (sessionKey: String, enabled: Boolean) -> Unit = { _, _ -> }
) {
    val primaryAccent = LocalF1Accent.current.primaryAccent
    val adaptiveAccent = P1TTheme.adaptiveTeamText(primaryAccent)
    val isDark = P1TTheme.isDark
    val haptic = LocalHapticFeedback.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        sessions.forEach { session ->
            val sessionCode = session.shortName.ifBlank { session.fullName }
            val sessionKey = "${season}_${round}_$sessionCode"
            val isReminderSet = sessionKey in reminderSessionKeys
            val badge = session.countdownBadge.trim()
            val isCompleted = badge.equals("Completed", ignoreCase = true) ||
                badge.equals("Final", ignoreCase = true) ||
                (session.utcEpochMillis != null && session.utcEpochMillis < nowMillis)
            val isQualifying = session.shortName.contains("Quali", ignoreCase = true) ||
                session.fullName.contains("Qualifying", ignoreCase = true)
            val isSprint = session.shortName.contains("Sprint", ignoreCase = true) ||
                session.fullName.contains("Sprint", ignoreCase = true)
            val dayLabel = session.dayOfWeek.ifBlank { session.fullDayName.take(3) }.uppercase()

            val cardBorderColor = when {
                session.isRace -> primaryAccent.copy(alpha = 0.50f)
                isQualifying || isSprint -> primaryAccent.copy(alpha = 0.28f)
                else -> MaterialTheme.colorScheme.outline
            }
            val indicatorColor = when {
                session.isRace -> primaryAccent
                isQualifying || isSprint -> primaryAccent.copy(alpha = 0.70f)
                else -> P1TTheme.dividerSubtle
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left-hand Timeline Date Column (FRI / SAT / SUN + day number)
                Column(
                    modifier = Modifier.width(42.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = dayLabel,
                        color = if (session.isRace) adaptiveAccent else P1TTheme.textMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = session.dateDay,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (session.dateMonth.isNotBlank()) {
                        Text(
                            text = session.dateMonth.uppercase(),
                            color = P1TTheme.textMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Session Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) P1TColors.SurfaceCard else MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, cardBorderColor, RoundedCornerShape(16.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (session.isRace || isQualifying) {
                                    Modifier.drawWithCache {
                                        val glowAlpha = if (session.isRace) {
                                            if (isDark) 0.14f else 0.06f
                                        } else {
                                            if (isDark) 0.07f else 0.03f
                                        }
                                        val glowBrush = Brush.horizontalGradient(
                                            colors = listOf(
                                                primaryAccent.copy(alpha = glowAlpha),
                                                Color.Transparent
                                            ),
                                            startX = 0f,
                                            endX = size.width * 0.45f
                                        )
                                        onDrawBehind { drawRect(brush = glowBrush) }
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Glowing accent indicator bar for Race / Qualifying
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(indicatorColor)
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            // Session Title & Local Time
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Text(
                                    text = session.fullName,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${session.fullDayName} · ${session.localTime}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Countdown Pill & Aligned 48.dp Trailing Action Slot
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (badge.isNotBlank()) {
                                    when {
                                        session.isRace -> {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(P1TTheme.accentPillBg(primaryAccent))
                                                    .border(1.dp, primaryAccent.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = badge,
                                                    color = adaptiveAccent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                        isQualifying || isSprint -> {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(P1TTheme.pillBg)
                                                    .border(1.dp, P1TTheme.pillBorder, RoundedCornerShape(12.dp))
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = badge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                        else -> {
                                            Text(
                                                text = badge,
                                                color = P1TTheme.textMuted,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                if (!isCompleted) {
                                    IconButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleSessionReminder(sessionKey, !isReminderSet)
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isReminderSet) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                            contentDescription = if (isReminderSet) {
                                                "Remove reminder for ${session.fullName}"
                                            } else {
                                                "Set reminder for ${session.fullName}"
                                            },
                                            tint = if (isReminderSet || session.isRace) adaptiveAccent else P1TTheme.textMuted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier.size(48.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Session completed",
                                            tint = P1TTheme.sectorGreen.copy(alpha = 0.65f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Expandable Race Result card tinted in team color matching race-stints-720.webp:
 * Max Verstappen 2:06:54.430 26 PTS
 * When expanded: horizontal Stints visual pills (16L yellow Medium -> 21.6s Lap 16 -> 27L white Hard -> ...),
 * Lap Times (58 ▾), and Driver Stats (Qualifying Position P1, Qualifying Time, Fastest Lap Position, Fastest Lap Time).
 */
@Composable
private fun RaceResultExpandedCard(
    result: RaceDriverResult,
    season: Int = 2026,
    round: Int = 0
) {
    var isExpanded by rememberSaveable(season, round, result.driverCode) { mutableStateOf(result.position == 1) }
    val haptic = LocalHapticFeedback.current
    val teamColor = Color(result.team.colorHex)
    val adaptiveTeamColor = P1TTheme.adaptiveTeamText(teamColor)
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
        label = "race_result_chevron_rotation"
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                isExpanded = !isExpanded
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = teamColor,
                        size = Size(5.dp.toPx(), size.height)
                    )
                }
                .padding(start = 19.dp, top = 14.dp, end = 14.dp, bottom = 14.dp)
        ) {
                // Main Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DriverPortraitAvatar(
                            driverCodeOrName = result.driverCode,
                            teamColor = teamColor,
                            size = 38.dp,
                            positionBadge = "P${result.position}"
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = result.driverFullName,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = result.team.displayName,
                                color = adaptiveTeamColor,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Time & Points
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = result.finishTimeOrGap,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "${result.formattedPoints} PTS",
                                color = adaptiveTeamColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                            tint = P1TTheme.textMuted,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = chevronRotation }
                        )
                    }
                }

                // Expanded Section matching race-stints-720.webp
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = ApexMotion.cardExpandEnter(),
                    exit = ApexMotion.cardExpandExit()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                    ) {
                        // SECTION 1: STINTS VISUAL PILLS
                        if (result.stints.isNotEmpty()) {
                            Text(
                                text = "STINTS",
                                color = P1TTheme.textMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // Horizontal Tyre Stints Flow
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                result.stints.forEach { stint ->
                                    // Stint Box
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(P1TTheme.surfaceInnerCard)
                                            .border(1.dp, Color(stint.compound.colorHex).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TyreCompoundBadge(compound = stint.compound, sizeDp = 18)
                                        Text(
                                            text = "${stint.lapsCount}L",
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    // Pit Stop connector badge if present
                                    if (stint.pitStopDuration != null) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Timer,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = stint.pitStopDuration,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                            if (stint.pitStopLap != null) {
                                                Text(
                                                    text = "Lap ${stint.pitStopLap}",
                                                    color = P1TTheme.textMuted,
                                                    fontSize = 9.sp,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                        } else {
                            Text(
                                text = "Pit stop data unavailable for this race",
                                color = P1TTheme.textMuted,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        // SECTION 2: DRIVER STATS GRID
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(P1TTheme.surfaceInnerCard)
                                .border(1.dp, P1TTheme.borderInnerCard, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Row 1: Qualifying Position & Time
                            val qualiPosText = result.qualifyingPosition.ifBlank { "—" }
                            val qualiValueText = if (result.qualifyingTime.isNotBlank()) {
                                "$qualiPosText (${result.qualifyingTime})"
                            } else {
                                qualiPosText
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Qualifying Position",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = qualiValueText,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Row 2: Fastest Lap Position & Time
                            val fastestPosText = result.fastestLapPosition.ifBlank { "—" }
                            val fastestValueText = if (result.fastestLapTime.isNotBlank()) {
                                "$fastestPosText (${result.fastestLapTime})"
                            } else {
                                fastestPosText
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Fastest Lap Position",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = fastestValueText,
                                    color = if (result.fastestLapPosition.equals("P1", ignoreCase = true)) {
                                        P1TTheme.sectorPurple
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Row 3: Total Laps Completed
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Total Laps",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = "${result.totalLaps} Laps",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
    }
}

/**
 * Pit Stops Summary Card
 */
@Composable
private fun PitStopsSummaryCard(result: RaceDriverResult) {
    val teamColor = Color(result.team.colorHex)
    val adaptiveTeamColor = P1TTheme.adaptiveTeamText(teamColor)
    val pitStops = result.stints.filter { it.pitStopDuration != null || it.pitStopLap != null }
    val hasStintData = result.stints.isNotEmpty()

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DriverPortraitAvatar(
                        driverCodeOrName = result.driverCode,
                        teamColor = teamColor,
                        size = 32.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${result.position}. ${result.driverFullName}",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasStintData) {
                    val pitStopsCount = pitStops.size.takeIf { it > 0 }
                        ?: (result.stints.size - 1).coerceAtLeast(0)
                    Text(
                        text = "$pitStopsCount Pit Stop(s)",
                        color = adaptiveTeamColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text(
                        text = "Unavailable",
                        color = P1TTheme.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (!hasStintData) {
                Text(
                    text = "Pit stop data unavailable for this race",
                    color = P1TTheme.textMuted,
                    fontSize = 11.sp
                )
            } else if (pitStops.isEmpty()) {
                Text(
                    text = "No pit stops recorded (${result.stints.first().lapsCount}L stint)",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            } else {
                pitStops.forEach { s ->
                    val lapText = if (s.pitStopLap != null) "Stop at Lap ${s.pitStopLap}" else "Pit Stop"
                    val durationText = s.pitStopDuration?.takeIf { it.isNotBlank() } ?: "—"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = lapText, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        Text(text = durationText, color = P1TTheme.sectorGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Qualifying Result Row
 */
@Composable
private fun QualifyingResultRow(result: RaceDriverResult) {
    val teamColor = Color(result.team.colorHex)
    val adaptiveTeamColor = P1TTheme.adaptiveTeamText(teamColor)
    val qualiRank = result.qualifyingPosition.ifBlank { "—" }
    val isPole = qualiRank.equals("P1", ignoreCase = true)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.width(30.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = qualiRank,
                        color = if (isPole) P1TTheme.poleGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = if (isPole) FontWeight.Black else FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                DriverPortraitAvatar(
                    driverCodeOrName = result.driverCode,
                    teamColor = teamColor,
                    size = 34.dp,
                    positionBadge = null
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.driverFullName,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = result.team.displayName,
                        color = adaptiveTeamColor,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = result.qualifyingTime.ifBlank { "—" },
                color = adaptiveTeamColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private data class TelemetryStatItem(
    val label: String,
    val value: String,
    val valueColor: Color? = null,
    val spanFullWidth: Boolean = false
)

@Composable
private fun TelemetryStatGridCard(
    title: String,
    accentColor: Color,
    stats: List<TelemetryStatItem>
) {
    val isDark = P1TTheme.isDark
    val containerColor = if (isDark) P1TColors.SurfaceCard else MaterialTheme.colorScheme.surface
    val borderColor = if (isDark) P1TTheme.glassBorder else MaterialTheme.colorScheme.outline

    val rows = remember(stats) {
        buildList<List<TelemetryStatItem>> {
            val pairBuffer = mutableListOf<TelemetryStatItem>()
            stats.forEach { item ->
                if (item.spanFullWidth) {
                    if (pairBuffer.isNotEmpty()) {
                        add(pairBuffer.toList())
                        pairBuffer.clear()
                    }
                    add(listOf(item))
                } else {
                    pairBuffer.add(item)
                    if (pairBuffer.size == 2) {
                        add(pairBuffer.toList())
                        pairBuffer.clear()
                    }
                }
            }
            if (pairBuffer.isNotEmpty()) {
                add(pairBuffer.toList())
            }
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor)
                )
                Text(
                    text = title,
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }

            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { stat ->
                        TelemetryStatTile(
                            item = stat,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStatTile(
    item: TelemetryStatItem,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(P1TTheme.surfaceInnerCard)
            .border(1.dp, P1TTheme.borderInnerCard, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = item.label.uppercase(),
            color = P1TTheme.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = item.value,
            color = item.valueColor ?: MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Race Info Section
 */
@Composable
private fun RaceInfoSection(
    weekend: RaceWeekend,
    results: List<RaceDriverResult> = emptyList()
) {
    val accentColor = P1TTheme.adaptiveTeamText(LocalF1Accent.current.primaryAccent)
    val laps = weekend.totalLaps.takeIf { it > 0 } ?: 0
    val lengthKm = weekend.circuitLengthKm.toDoubleOrNull() ?: 0.0
    val raceDistanceKm = if (laps > 0 && lengthKm > 0.0) {
        String.format(java.util.Locale.US, "%.3f km", laps * lengthKm)
    } else {
        "—"
    }

    val fastestResult = results.firstOrNull {
        it.fastestLapPosition.equals("P1", ignoreCase = true) && it.fastestLapTime.isNotBlank()
    }
    val fastestLapText = when {
        fastestResult != null -> "${fastestResult.fastestLapTime} (${fastestResult.driverFullName})"
        results.isEmpty() -> "Pending race session"
        else -> "Unavailable"
    }

    val qualiSession = weekend.sessions.firstOrNull {
        it.shortName.contains("Quali", ignoreCase = true) || it.fullName.contains("Qualifying", ignoreCase = true)
    }
    val raceSession = weekend.sessions.firstOrNull { it.isRace }

    val stats = buildList {
        add(TelemetryStatItem("SEASON & ROUND", "${weekend.season} · Round ${weekend.round}"))
        add(
            TelemetryStatItem(
                "WEEKEND FORMAT",
                if (weekend.isSprintWeekend) "Sprint Weekend" else "Traditional Grand Prix"
            )
        )
        if (qualiSession != null) {
            add(TelemetryStatItem("QUALIFYING", "${qualiSession.fullDayName} · ${qualiSession.localTime}"))
        }
        if (raceSession != null) {
            add(TelemetryStatItem("GRAND PRIX START", "${raceSession.fullDayName} · ${raceSession.localTime}"))
        }
        add(TelemetryStatItem("NUMBER OF LAPS", if (laps > 0) "$laps Laps" else "—"))
        add(TelemetryStatItem("CIRCUIT LENGTH", "${weekend.circuitLengthKm} km"))
        add(TelemetryStatItem("RACE DISTANCE", raceDistanceKm))
        add(
            TelemetryStatItem(
                label = "FASTEST LAP",
                value = fastestLapText,
                valueColor = P1TTheme.sectorPurple
            )
        )
    }

    TelemetryStatGridCard(
        title = "RACE INFORMATION",
        accentColor = accentColor,
        stats = stats
    )
}

/**
 * Circuit Info Section
 */
@Composable
private fun CircuitInfoSection(
    weekend: RaceWeekend
) {
    val circuitCode = weekend.circuitId.ifBlank { weekend.circuitType }
    val accentColor = P1TTheme.adaptiveTeamText(LocalF1Accent.current.primaryAccent)

    val stats = buildList {
        add(TelemetryStatItem("CIRCUIT", weekend.circuitName, spanFullWidth = true))
        add(TelemetryStatItem("LOCATION", "${weekend.countryFlagEmoji} ${weekend.location}".trim()))
        if (weekend.dateRangeText.isNotBlank()) {
            add(TelemetryStatItem("WEEKEND DATES", weekend.dateRangeText))
        }
        add(TelemetryStatItem("CIRCUIT LENGTH", "${weekend.circuitLengthKm} km"))
        add(TelemetryStatItem("RACE LAPS", "${weekend.totalLaps} Laps"))
        add(TelemetryStatItem("CORNERS", "${weekend.totalCorners} Turns"))
        if (circuitCode.isNotBlank()) {
            add(TelemetryStatItem("TRACK CODE", circuitCode.uppercase()))
        }
    }

    TelemetryStatGridCard(
        title = "CIRCUIT SPECIFICATIONS",
        accentColor = accentColor,
        stats = stats
    )
}
