package com.reva2473.f1widget

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reva2473.f1widget.data.seed.SeedDataProvider
import com.reva2473.f1widget.domain.model.DriverCareerComparison
import com.reva2473.f1widget.notifications.SessionReminderScheduler
import com.reva2473.f1widget.ui.AppScreen
import com.reva2473.f1widget.ui.MainViewModel
import com.reva2473.f1widget.ui.components.FloatingPillBottomBar
import com.reva2473.f1widget.ui.screens.calendar.SeasonCalendarScreen
import com.reva2473.f1widget.ui.screens.drivers.CompareDriversScreen
import com.reva2473.f1widget.ui.screens.drivers.DriverProfilesScreen
import com.reva2473.f1widget.ui.screens.home.HomeScreen
import com.reva2473.f1widget.ui.screens.live.LiveTimingScreen
import com.reva2473.f1widget.ui.screens.settings.SettingsAndWidgetsScreen
import com.reva2473.f1widget.ui.screens.standings.StandingsScreen
import com.reva2473.f1widget.ui.screens.weekend.RaceWeekendScreen
import com.reva2473.f1widget.ui.theme.F1WidgetTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    private companion object {
        const val EXTRA_TARGET_SCREEN = "EXTRA_TARGET_SCREEN"
        const val PERMISSION_PREFS_NAME = "apexgrid_permission_prefs"
        const val KEY_NOTIF_PERMISSION_PROMPTED = "notification_permission_prompted"
    }

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        addOnNewIntentListener { newIntent ->
            setIntent(newIntent)
            handleIntent(newIntent)
        }

        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setAppInForeground(true)
                Lifecycle.Event.ON_STOP -> viewModel.setAppInForeground(false)
                else -> Unit
            }
        })

        setContent {
            val context = LocalContext.current
            var pendingReminderAction by remember { mutableStateOf<(() -> Unit)?>(null) }
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                val action = pendingReminderAction
                pendingReminderAction = null
                if (granted) {
                    action?.invoke()
                    viewModel.onNotificationPermissionGranted()
                } else if (action != null) {
                    Toast.makeText(
                        context,
                        "Notification permission is required for live session & reminder notifications",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !SessionReminderScheduler.hasNotificationPermission(context)
                ) {
                    val prefs = context.getSharedPreferences(PERMISSION_PREFS_NAME, Context.MODE_PRIVATE)
                    if (!prefs.getBoolean(KEY_NOTIF_PERMISSION_PROMPTED, false)) {
                        prefs.edit().putBoolean(KEY_NOTIF_PERMISSION_PROMPTED, true).apply()
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            LaunchedEffect(viewModel, context) {
                viewModel.userFeedback.collect { message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }

            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val currentSeasonDrivers = state.currentSeasonDriverStandings.ifEmpty { state.driverStandings }
            val currentSeasonConstructors = state.currentSeasonConstructorStandings.ifEmpty { state.constructorStandings }
            val isDark = when (state.userPreferences.themeMode.trim().uppercase(Locale.ROOT)) {
                "LIGHT" -> false
                "SYSTEM" -> isSystemInDarkTheme()
                else -> true
            }

            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            // System and hardware back gesture support
            BackHandler(enabled = state.currentScreen != AppScreen.HOME) {
                viewModel.navigateBack()
            }

            F1WidgetTheme(
                teamAccent = state.userPreferences.favoriteTeam,
                useTeamAccent = state.userPreferences.useTeamColorAccent,
                themeMode = state.userPreferences.themeMode
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val stateHolder = rememberSaveableStateHolder()
                    // Screen Content Router with fluid directional transitions and preserved tab state
                    AnimatedContent(
                        targetState = state.currentScreen,
                        transitionSpec = {
                            val tabOrder = listOf(
                                AppScreen.HOME,
                                AppScreen.STANDINGS,
                                AppScreen.RACE_WEEKEND,
                                AppScreen.SETTINGS_WIDGETS
                            )
                            val fromIdx = tabOrder.indexOf(initialState)
                            val toIdx = tabOrder.indexOf(targetState)
                            val motionSpec = tween<androidx.compose.ui.unit.IntOffset>(
                                durationMillis = 240,
                                easing = FastOutSlowInEasing
                            )
                            val fadeInSpec = tween<Float>(durationMillis = 220, easing = FastOutSlowInEasing)
                            val fadeOutSpec = tween<Float>(durationMillis = 150, easing = FastOutSlowInEasing)

                            when {
                                fromIdx >= 0 && toIdx >= 0 -> {
                                    val direction = if (toIdx >= fromIdx) 1 else -1
                                    ContentTransform(
                                        targetContentEnter = slideInHorizontally(motionSpec) { fullWidth ->
                                            (fullWidth * 0.08f * direction).toInt()
                                        } + fadeIn(fadeInSpec),
                                        initialContentExit = slideOutHorizontally(motionSpec) { fullWidth ->
                                            (-fullWidth * 0.06f * direction).toInt()
                                        } + fadeOut(fadeOutSpec),
                                        sizeTransform = null
                                    )
                                }
                                toIdx < 0 -> {
                                    // Pushing into detail/overlay screen (Live Timing, Driver Profiles, Compare)
                                    ContentTransform(
                                        targetContentEnter = slideInVertically(motionSpec) { it / 16 } + fadeIn(fadeInSpec),
                                        initialContentExit = fadeOut(fadeOutSpec),
                                        sizeTransform = null
                                    )
                                }
                                else -> {
                                    // Returning from detail screen back to top-level tab
                                    ContentTransform(
                                        targetContentEnter = fadeIn(fadeInSpec),
                                        initialContentExit = slideOutVertically(motionSpec) { it / 18 } + fadeOut(fadeOutSpec),
                                        sizeTransform = null
                                    )
                                }
                            }
                        },
                        label = "ScreenTransition"
                    ) { targetScreen ->
                        stateHolder.SaveableStateProvider(targetScreen) {
                            when (targetScreen) {
                                AppScreen.HOME -> {
                                    val liveSession by viewModel.liveSessionFlow.collectAsStateWithLifecycle()
                                    HomeScreen(
                                        weekend = state.raceWeekend,
                                        liveSession = liveSession,
                                        driverStandings = currentSeasonDrivers,
                                        constructorStandings = currentSeasonConstructors,
                                        lastCompletedRace = state.lastCompletedRace,
                                        isRefreshing = state.isRefreshing,
                                        lastUpdatedEpochMs = state.lastUpdatedEpochMs,
                                        onRefresh = { viewModel.refreshAll(forceRefresh = true) },
                                        showBottomBar = false,
                                        onNavigateToLiveTiming = { viewModel.navigateTo(AppScreen.LIVE_TIMING) },
                                        onNavigateToStandings = { viewModel.navigateTo(AppScreen.STANDINGS) },
                                        onNavigateToWeekend = { viewModel.navigateTo(AppScreen.RACE_WEEKEND) },
                                        onNavigateToExplore = { viewModel.navigateTo(AppScreen.DRIVER_PROFILES) },
                                        onNavigateToSettings = { viewModel.navigateTo(AppScreen.SETTINGS_WIDGETS) },
                                        onLastRaceTap = { viewModel.openLastCompletedRace() },
                                        onArchiveTap = { viewModel.navigateTo(AppScreen.STANDINGS) },
                                        onTabSelected = { tab -> handleBottomTabSelection(tab, viewModel) }
                                    )
                                }

                                AppScreen.STANDINGS -> {
                                    StandingsScreen(
                                        driverStandings = state.driverStandings,
                                        constructorStandings = state.constructorStandings,
                                        schedule = state.selectedYearSchedule,
                                        resultsByRound = state.selectedYearResultsByRound,
                                        selectedYear = state.selectedYear,
                                        initialTab = state.standingsInitialTab,
                                        navigationToken = state.navigationToken,
                                        isLoading = state.isStandingsLoading,
                                        errorMessage = state.standingsError,
                                        isRefreshing = state.isRefreshing,
                                        lastUpdatedEpochMs = state.lastUpdatedEpochMs,
                                        onRefresh = { viewModel.refreshAll(forceRefresh = true) },
                                        showBottomBar = false,
                                        onYearSelected = { viewModel.setYear(it) },
                                        onBackClick = { viewModel.navigateBack() },
                                        onTabSelected = { tab -> handleBottomTabSelection(tab, viewModel) }
                                    )
                                }

                                AppScreen.RACE_WEEKEND -> {
                                    RaceWeekendScreen(
                                        weekend = state.raceWeekend,
                                        selectedGrandPrix = state.selectedGrandPrix,
                                        schedule = state.fullSchedule2026,
                                        initialTab = state.raceWeekendInitialTab,
                                        navigationToken = state.navigationToken,
                                        reminderSessionKeys = state.reminderSessionKeys,
                                        isRefreshing = state.isRefreshing,
                                        lastUpdatedEpochMs = state.lastUpdatedEpochMs,
                                        onRefresh = { viewModel.refreshAll(forceRefresh = true) },
                                        showBottomBar = false,
                                        onToggleSessionReminder = { sessionKey, enabled ->
                                            if (enabled &&
                                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                !SessionReminderScheduler.hasNotificationPermission(context)
                                            ) {
                                                pendingReminderAction = {
                                                    viewModel.toggleSessionReminder(sessionKey, true)
                                                }
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                viewModel.toggleSessionReminder(sessionKey, enabled)
                                            }
                                        },
                                        onSelectGrandPrix = { viewModel.selectGrandPrix(it) },
                                        onOpenCalendar = { viewModel.navigateTo(AppScreen.SEASON_CALENDAR) },
                                        onBackClick = { viewModel.navigateBack() },
                                        onTabSelected = { tab -> handleBottomTabSelection(tab, viewModel) }
                                    )
                                }

                                AppScreen.SEASON_CALENDAR -> {
                                    val liveSession by viewModel.liveSessionFlow.collectAsStateWithLifecycle()
                                    SeasonCalendarScreen(
                                        schedule = state.fullSchedule2026,
                                        resultsByRound = state.seasonResultsByRound,
                                        liveSession = liveSession,
                                        selectedYear = 2026,
                                        isRefreshing = state.isRefreshing,
                                        lastUpdatedEpochMs = state.lastUpdatedEpochMs,
                                        onRefresh = { viewModel.refreshAll(forceRefresh = true) },
                                        onSelectRound = { weekend, isCompleted ->
                                            viewModel.openCalendarRound(weekend, isCompleted)
                                        },
                                        onBackClick = { viewModel.navigateBack() }
                                    )
                                }

                                AppScreen.DRIVER_PROFILES -> {
                                    DriverProfilesScreen(
                                        drivers = state.driverStandings,
                                        selectedYear = state.selectedYear,
                                        isLoading = state.isStandingsLoading,
                                        errorMessage = state.standingsError,
                                        onRetry = { viewModel.setYear(state.selectedYear) },
                                        onYearSelected = { viewModel.setYear(it) },
                                        onNavigateBack = { viewModel.navigateBack() },
                                        onNavigateToCompare = { viewModel.navigateTo(AppScreen.COMPARE_DRIVERS) },
                                        onDriverSelected = { driver ->
                                            // Find matching career comparison driver or construct non-fabricated stats from standing
                                            val match = state.careerComparisons.firstOrNull {
                                                it.code.equals(driver.code, ignoreCase = true) ||
                                                    it.driverId.equals(driver.driverId, ignoreCase = true)
                                            } ?: SeedDataProvider.getDriverComparisons().firstOrNull {
                                                it.code.equals(driver.code, ignoreCase = true) ||
                                                    it.driverId.equals(driver.driverId, ignoreCase = true)
                                            } ?: run {
                                                val raceStarts = driver.racesCount.coerceAtLeast(0)
                                                val poles = driver.poles.coerceAtLeast(0)
                                                DriverCareerComparison(
                                                    driverId = driver.driverId,
                                                    code = driver.code,
                                                    firstName = driver.firstName,
                                                    lastName = driver.lastName,
                                                    nationality = driver.nationality,
                                                    team = driver.team,
                                                    championships = 0,
                                                    raceWins = driver.wins,
                                                    podiums = driver.podiums,
                                                    polePositions = poles,
                                                    fastestLaps = 0,
                                                    careerPoints = driver.points,
                                                    raceStarts = raceStarts,
                                                    dnfs = 0,
                                                    winRatePercent = if (raceStarts > 0) (driver.wins * 100.0 / raceStarts).coerceAtLeast(0.0) else 0.0,
                                                    podiumRatePercent = if (raceStarts > 0) (driver.podiums * 100.0 / raceStarts).coerceAtLeast(0.0) else 0.0,
                                                    poleRatePercent = if (raceStarts > 0) (poles * 100.0 / raceStarts).coerceAtLeast(0.0) else 0.0
                                                )
                                            }
                                            viewModel.setCompareDriver1(match)
                                            viewModel.navigateTo(AppScreen.COMPARE_DRIVERS)
                                        }
                                    )
                                }

                                AppScreen.COMPARE_DRIVERS -> {
                                    CompareDriversScreen(
                                        driver1 = state.compareDriver1,
                                        driver2 = state.compareDriver2,
                                        availableDrivers = state.careerComparisons,
                                        seasonStandings = currentSeasonDrivers,
                                        onSelectDriver1 = { viewModel.setCompareDriver1(it) },
                                        onSelectDriver2 = { viewModel.setCompareDriver2(it) },
                                        onSwapDrivers = { viewModel.swapCompareDrivers() },
                                        onNavigateBack = { viewModel.navigateBack() }
                                    )
                                }

                                AppScreen.LIVE_TIMING -> {
                                    val liveSession by viewModel.liveSessionFlow.collectAsStateWithLifecycle()
                                    LiveTimingScreen(
                                        sessionState = liveSession,
                                        isRefreshing = state.isRefreshing,
                                        lastUpdatedEpochMs = state.lastUpdatedEpochMs,
                                        onRefresh = { viewModel.refreshAll(forceRefresh = true) },
                                        onClose = { viewModel.navigateBack() }
                                    )
                                }

                                AppScreen.SETTINGS_WIDGETS -> {
                                    SettingsAndWidgetsScreen(
                                        userPreferences = state.userPreferences,
                                        driverStandings = currentSeasonDrivers,
                                        constructorStandings = currentSeasonConstructors,
                                        liveSession = state.liveSession,
                                        nextWeekend = state.raceWeekend,
                                        lastCompletedRace = state.lastCompletedRace,
                                        schedule = state.fullSchedule2026,
                                        onUpdatePreferences = { newPrefs ->
                                            val oldPrefs = state.userPreferences
                                            if (!oldPrefs.sessionRemindersEnabled &&
                                                newPrefs.sessionRemindersEnabled &&
                                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                !SessionReminderScheduler.hasNotificationPermission(context)
                                            ) {
                                                pendingReminderAction = {
                                                    viewModel.updatePreferences(newPrefs, context)
                                                }
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                viewModel.updatePreferences(newPrefs, context)
                                            }
                                        },
                                        onNavigateToArchive = { viewModel.navigateTo(AppScreen.STANDINGS) }
                                    )
                                }
                            }
                        }
                    }

                    // Single shared Floating Pill Bottom Bar across all 4 top-level tabs
                    val currentBottomTab = when (state.currentScreen) {
                        AppScreen.HOME -> "Home"
                        AppScreen.STANDINGS -> "Standings"
                        AppScreen.RACE_WEEKEND -> "Season"
                        AppScreen.SETTINGS_WIDGETS -> "Settings"
                        else -> null
                    }
                    if (currentBottomTab != null) {
                        FloatingPillBottomBar(
                            currentTab = currentBottomTab,
                            onSelectTab = { tab -> handleBottomTabSelection(tab, viewModel) },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }

    private fun handleBottomTabSelection(tab: String, viewModel: MainViewModel) {
        when (tab) {
            "Home" -> viewModel.navigateTo(AppScreen.HOME)
            "Season", "Schedule" -> viewModel.navigateTo(AppScreen.RACE_WEEKEND)
            "Standings" -> viewModel.navigateTo(AppScreen.STANDINGS)
            "Settings", "Widgets" -> viewModel.navigateTo(AppScreen.SETTINGS_WIDGETS)
            else -> viewModel.navigateTo(AppScreen.HOME)
        }
    }

    private fun handleIntent(intent: Intent?) {
        val target = intent?.getStringExtra(EXTRA_TARGET_SCREEN)?.trim()?.takeIf { it.isNotEmpty() } ?: return
        intent.removeExtra(EXTRA_TARGET_SCREEN)
        viewModel.handleWidgetDeepLink(target)
    }
}
