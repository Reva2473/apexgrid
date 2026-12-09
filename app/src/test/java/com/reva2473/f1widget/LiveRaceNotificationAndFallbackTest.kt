package com.reva2473.f1widget

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.reva2473.f1widget.data.local.F1Database
import com.reva2473.f1widget.data.local.UserPreferencesStore
import com.reva2473.f1widget.data.remote.EspnAddressDto
import com.reva2473.f1widget.data.remote.EspnAthleteDto
import com.reva2473.f1widget.data.remote.EspnCircuitDto
import com.reva2473.f1widget.data.remote.EspnCompetitionDto
import com.reva2473.f1widget.data.remote.EspnCompetitionTypeDto
import com.reva2473.f1widget.data.remote.EspnCompetitorDto
import com.reva2473.f1widget.data.remote.EspnCompetitorStatsResponse
import com.reva2473.f1widget.data.remote.EspnEventDto
import com.reva2473.f1widget.data.remote.EspnF1ApiService
import com.reva2473.f1widget.data.remote.EspnF1CoreApiService
import com.reva2473.f1widget.data.remote.EspnScoreboardResponse
import com.reva2473.f1widget.data.remote.EspnSplitsDto
import com.reva2473.f1widget.data.remote.EspnStatCategoryDto
import com.reva2473.f1widget.data.remote.EspnStatItemDto
import com.reva2473.f1widget.data.remote.EspnStatusDto
import com.reva2473.f1widget.data.remote.EspnStatusTypeDto
import com.reva2473.f1widget.data.remote.F1StaticTimingApiService
import com.reva2473.f1widget.data.remote.OpenF1ApiService
import com.reva2473.f1widget.data.remote.OpenF1DriverDto
import com.reva2473.f1widget.data.remote.OpenF1IntervalDto
import com.reva2473.f1widget.data.remote.OpenF1LapDto
import com.reva2473.f1widget.data.remote.OpenF1OvertakeDto
import com.reva2473.f1widget.data.remote.OpenF1PositionDto
import com.reva2473.f1widget.data.remote.OpenF1RaceControlDto
import com.reva2473.f1widget.data.remote.OpenF1SessionDto
import com.reva2473.f1widget.data.remote.OpenF1StintDto
import com.reva2473.f1widget.data.remote.OpenF1TeamRadioDto
import com.reva2473.f1widget.data.remote.OpenF1WeatherDto
import com.reva2473.f1widget.data.remote.parseSessionInfo
import com.reva2473.f1widget.data.repository.F1Repository
import com.reva2473.f1widget.domain.model.F1TeamId
import com.reva2473.f1widget.domain.model.LiveDriverTiming
import com.reva2473.f1widget.domain.model.LiveSessionState
import com.reva2473.f1widget.domain.model.SessionScheduleItem
import com.reva2473.f1widget.domain.model.UserPreferencesState
import com.reva2473.f1widget.notifications.LiveRaceNotificationController
import com.reva2473.f1widget.notifications.LiveRaceNotificationFormatter
import com.reva2473.f1widget.notifications.LiveSessionCategory
import com.reva2473.f1widget.notifications.SessionReminderScheduler
import com.reva2473.f1widget.notifications.TrackStatusCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList

class LiveRaceNotificationAndFallbackTest {

    private val testPreferenceScopes = CopyOnWriteArrayList<CoroutineScope>()

    @After
    fun tearDown() {
        testPreferenceScopes.forEach { it.cancel() }
        testPreferenceScopes.clear()
        F1Repository.clearLiveSessionCacheForTesting()
    }

    private fun sampleDrivers(): List<LiveDriverTiming> = listOf(
        LiveDriverTiming(
            position = 1,
            code = "VER",
            fullName = "Max Verstappen",
            team = F1TeamId.RED_BULL,
            gapToLeader = "Leader"
        ),
        LiveDriverTiming(
            position = 2,
            code = "NOR",
            fullName = "Lando Norris",
            team = F1TeamId.MCLAREN,
            gapToLeader = "+1.234"
        ),
        LiveDriverTiming(
            position = 3,
            code = "LEC",
            fullName = "Charles Leclerc",
            team = F1TeamId.FERRARI,
            gapToLeader = "+3.456"
        ),
        LiveDriverTiming(
            position = 7,
            code = "HAM",
            fullName = "Lewis Hamilton",
            team = F1TeamId.FERRARI,
            gapToLeader = "+14.820"
        )
    )

    private fun sampleLiveState(
        trackStatusText: String = "Track Clear",
        currentLap: Int = 34,
        totalLaps: Int = 58,
        isLive: Boolean = true,
        isFinished: Boolean = false
    ): LiveSessionState = LiveSessionState(
        grandPrixName = "Abu Dhabi Grand Prix",
        sessionName = "Race",
        shortSessionCode = "Race",
        trackStatusText = trackStatusText,
        drivers = sampleDrivers(),
        isLive = isLive,
        isRaceSession = true,
        isFinished = isFinished,
        currentLap = currentLap,
        totalLaps = totalLaps
    )

    @Test
    fun ongoingNotification_includesFavoriteDriverWhenOutsideTop3() {
        val state = sampleLiveState(currentLap = 34, totalLaps = 58)
        val content = LiveRaceNotificationFormatter.formatOngoingRaceNotification(
            state = state,
            favoriteDriverCode = "HAM"
        )

        assertTrue(content.title.contains("Abu Dhabi Grand Prix"))
        assertTrue(content.title.contains("Lap 34/58"))
        assertEquals(4, content.expandedLines.size)
        assertTrue(content.expandedLines[3].contains("P7"))
        assertTrue(content.expandedLines[3].contains("HAM"))
        assertTrue(content.expandedLines[3].contains("+14.820s"))
        assertTrue(content.summaryText.contains("★ P7 HAM +14.820s"))
    }

    @Test
    fun ongoingNotification_omitsFavoriteDriverSectionWhenInTop3() {
        val state = sampleLiveState()
        for (favCode in listOf("VER", "NOR", "LEC")) {
            val content = LiveRaceNotificationFormatter.formatOngoingRaceNotification(
                state = state,
                favoriteDriverCode = favCode
            )

            assertEquals("Expected 3 lines when $favCode is in top 3", 3, content.expandedLines.size)
            assertFalse("No expanded line should contain ★ for $favCode", content.expandedLines.any { it.contains("★") })
            assertFalse("summaryText should not contain ★ for $favCode", content.summaryText.contains("★"))
            assertFalse("summaryText should not contain | for $favCode", content.summaryText.contains("|"))
        }
    }

    @Test
    fun ongoingNotification_includesSafetyCarAndRedFlagInTitle() {
        val scContent = LiveRaceNotificationFormatter.formatOngoingRaceNotification(
            state = sampleLiveState(trackStatusText = "Safety Car"),
            favoriteDriverCode = "HAM"
        )
        assertTrue(scContent.title.contains("SAFETY CAR"))

        val redFlagContent = LiveRaceNotificationFormatter.formatOngoingRaceNotification(
            state = sampleLiveState(trackStatusText = "Red Flag"),
            favoriteDriverCode = "HAM"
        )
        assertTrue(redFlagContent.title.contains("RED FLAG"))
    }

    @Test
    fun finishedNotification_includesStatusTop3AndFavoriteWhenOutsideTop3() {
        val state = sampleLiveState(
            currentLap = 58,
            totalLaps = 58,
            isLive = false,
            isFinished = true
        )
        val content = LiveRaceNotificationFormatter.formatFinishedRaceNotification(
            state = state,
            favoriteDriverCode = "HAM"
        )

        assertTrue(content.title.contains("Finished"))
        assertTrue(content.expandedLines[0].startsWith("Status:"))
        assertEquals(5, content.expandedLines.size)
        assertTrue(content.expandedLines[4].contains("P7"))
        assertTrue(content.expandedLines[4].contains("HAM"))
        assertTrue(content.expandedLines[4].contains("+14.820s"))
        assertTrue(content.summaryText.contains("★ P7 HAM +14.820s"))
    }

    @Test
    fun finishedNotification_omitsFavoriteDriverWhenInTop3() {
        val state = sampleLiveState(
            currentLap = 58,
            totalLaps = 58,
            isLive = false,
            isFinished = true
        )
        val content = LiveRaceNotificationFormatter.formatFinishedRaceNotification(
            state = state,
            favoriteDriverCode = "NOR"
        )

        assertEquals(4, content.expandedLines.size)
        assertFalse(content.summaryText.contains("★"))
        assertFalse(content.bigText.contains("★"))
    }

    @Test
    fun trackedLiveSessions_includeRaceSprintQualifyingAndSprintQualifying_excludePractice() {
        val race = LiveSessionState(sessionName = "Race", shortSessionCode = "RACE", isLive = true, isRaceSession = true)
        val sprint = LiveSessionState(sessionName = "Sprint", shortSessionCode = "SPR", isLive = true, isRaceSession = true)
        val quali = LiveSessionState(sessionName = "Qualifying", shortSessionCode = "Q", isLive = true, isRaceSession = false)
        val qualiQ3 = LiveSessionState(sessionName = "Qualifying · Q3", shortSessionCode = "Q3", isLive = true, isRaceSession = false)
        val sprintQuali = LiveSessionState(sessionName = "Sprint Qualifying", shortSessionCode = "SQ", isLive = true, isRaceSession = false)
        val fp1 = LiveSessionState(sessionName = "Practice 1", shortSessionCode = "FP1", isLive = true, isRaceSession = false)
        val fp2 = LiveSessionState(sessionName = "Free Practice 2", shortSessionCode = "FP2", isLive = true, isRaceSession = false)

        assertTrue(LiveRaceNotificationController.shouldShowOngoingNotification(race))
        assertTrue(LiveRaceNotificationController.shouldShowOngoingNotification(sprint))
        assertTrue(LiveRaceNotificationController.shouldShowOngoingNotification(quali))
        assertTrue(LiveRaceNotificationController.shouldShowOngoingNotification(qualiQ3))
        assertTrue(LiveRaceNotificationController.shouldShowOngoingNotification(sprintQuali))
        assertFalse(LiveRaceNotificationController.shouldShowOngoingNotification(fp1))
        assertFalse(LiveRaceNotificationController.shouldShowOngoingNotification(fp2))
        assertFalse(LiveRaceNotificationController.shouldShowOngoingNotification(quali.copy(isLive = false)))
    }

    @Test
    fun trackedScheduleSessions_includeRaceSprintQualiAndSq_excludePractice() {
        assertTrue(LiveRaceNotificationController.isTrackedScheduleSession(SessionScheduleItem(shortName = "Race", fullName = "Race", isRace = true)))
        assertTrue(LiveRaceNotificationController.isTrackedScheduleSession(SessionScheduleItem(shortName = "Sprint", fullName = "Sprint Race")))
        assertTrue(LiveRaceNotificationController.isTrackedScheduleSession(SessionScheduleItem(shortName = "Quali", fullName = "Qualifying")))
        assertTrue(LiveRaceNotificationController.isTrackedScheduleSession(SessionScheduleItem(shortName = "SQ", fullName = "Sprint Qualifying")))
        assertFalse(LiveRaceNotificationController.isTrackedScheduleSession(SessionScheduleItem(shortName = "FP1", fullName = "Free Practice 1")))
        assertFalse(LiveRaceNotificationController.isTrackedScheduleSession(SessionScheduleItem(shortName = "FP2", fullName = "Free Practice 2")))
        assertFalse(LiveRaceNotificationController.isTrackedScheduleSession(SessionScheduleItem(shortName = "FP3", fullName = "Free Practice 3")))
    }

    @Test
    fun customLiveSessionPreferences_filterRaceQualifyingAndPracticeIndependently() {
        val race = LiveSessionState(sessionName = "Race", shortSessionCode = "RACE", isLive = true, isRaceSession = true)
        val sprint = LiveSessionState(sessionName = "Sprint", shortSessionCode = "SPR", isLive = true, isRaceSession = true)
        val quali = LiveSessionState(sessionName = "Qualifying", shortSessionCode = "Q", isLive = true, isRaceSession = false)
        val sprintQuali = LiveSessionState(sessionName = "Sprint Qualifying", shortSessionCode = "SQ", isLive = true, isRaceSession = false)
        val fp1 = LiveSessionState(sessionName = "Practice 1", shortSessionCode = "FP1", isLive = true, isRaceSession = false)

        assertEquals(LiveSessionCategory.RACE_SPRINT, LiveRaceNotificationController.classifyLiveSessionCategory(race))
        assertEquals(LiveSessionCategory.RACE_SPRINT, LiveRaceNotificationController.classifyLiveSessionCategory(sprint))
        assertEquals(LiveSessionCategory.QUALIFYING, LiveRaceNotificationController.classifyLiveSessionCategory(quali))
        assertEquals(LiveSessionCategory.QUALIFYING, LiveRaceNotificationController.classifyLiveSessionCategory(sprintQuali))
        assertEquals(LiveSessionCategory.PRACTICE, LiveRaceNotificationController.classifyLiveSessionCategory(fp1))

        val practiceEnabled = UserPreferencesState(notifyLivePractice = true)
        assertTrue(LiveRaceNotificationController.shouldShowOngoingNotification(fp1, practiceEnabled))
        assertTrue(
            LiveRaceNotificationController.isTrackedScheduleSession(
                SessionScheduleItem(shortName = "FP1", fullName = "Free Practice 1"),
                practiceEnabled
            )
        )

        val qualiDisabled = UserPreferencesState(notifyLiveQualifying = false)
        assertFalse(LiveRaceNotificationController.shouldShowOngoingNotification(quali, qualiDisabled))
        assertFalse(LiveRaceNotificationController.shouldShowOngoingNotification(sprintQuali, qualiDisabled))
        assertTrue(LiveRaceNotificationController.shouldShowOngoingNotification(race, qualiDisabled))
        assertFalse(
            LiveRaceNotificationController.isTrackedScheduleSession(
                SessionScheduleItem(shortName = "Quali", fullName = "Qualifying"),
                qualiDisabled
            )
        )

        val raceDisabled = UserPreferencesState(notifyLiveRaceAndSprint = false)
        assertFalse(LiveRaceNotificationController.shouldShowOngoingNotification(race, raceDisabled))
        assertFalse(LiveRaceNotificationController.shouldShowOngoingNotification(sprint, raceDisabled))
        assertTrue(LiveRaceNotificationController.shouldShowOngoingNotification(quali, raceDisabled))
        assertFalse(
            LiveRaceNotificationController.isTrackedScheduleSession(
                SessionScheduleItem(shortName = "Race", fullName = "Race", isRace = true),
                raceDisabled
            )
        )
    }

    @Test
    fun reminderLeadTime_sanitizesSupportedValuesAndFormatsLabels() {
        assertEquals(5, SessionReminderScheduler.sanitizeLeadTimeMinutes(5))
        assertEquals(15, SessionReminderScheduler.sanitizeLeadTimeMinutes(15))
        assertEquals(30, SessionReminderScheduler.sanitizeLeadTimeMinutes(30))
        assertEquals(60, SessionReminderScheduler.sanitizeLeadTimeMinutes(60))
        assertEquals(15, SessionReminderScheduler.sanitizeLeadTimeMinutes(0))
        assertEquals(15, SessionReminderScheduler.sanitizeLeadTimeMinutes(45))
        assertEquals(15, SessionReminderScheduler.sanitizeLeadTimeMinutes(-10))

        assertEquals("5 minutes", SessionReminderScheduler.formatReminderLeadTime(5))
        assertEquals("15 minutes", SessionReminderScheduler.formatReminderLeadTime(15))
        assertEquals("30 minutes", SessionReminderScheduler.formatReminderLeadTime(30))
        assertEquals("1 hour", SessionReminderScheduler.formatReminderLeadTime(60))
        assertEquals("15 minutes", SessionReminderScheduler.formatReminderLeadTime(99))
    }

    @Test
    fun trackStatusClassificationAndAlertDetection_triggersOnTransitionsAndDeduplicates() {
        assertEquals(TrackStatusCategory.RED_FLAG, LiveRaceNotificationController.classifyTrackStatus("Red Flag"))
        assertEquals(TrackStatusCategory.SAFETY_CAR, LiveRaceNotificationController.classifyTrackStatus("Safety Car"))
        assertEquals(TrackStatusCategory.SAFETY_CAR, LiveRaceNotificationController.classifyTrackStatus("SC Deployed"))
        assertEquals(TrackStatusCategory.VSC, LiveRaceNotificationController.classifyTrackStatus("Virtual Safety Car"))
        assertEquals(TrackStatusCategory.VSC, LiveRaceNotificationController.classifyTrackStatus("VSC"))
        assertEquals(TrackStatusCategory.YELLOW, LiveRaceNotificationController.classifyTrackStatus("Yellow Flag"))
        assertEquals(TrackStatusCategory.GREEN, LiveRaceNotificationController.classifyTrackStatus("Track Clear"))

        val redFlagState = sampleLiveState(trackStatusText = "Red Flag", isLive = true)
        val scState = sampleLiveState(trackStatusText = "Safety Car", isLive = true)
        val vscState = sampleLiveState(trackStatusText = "Virtual Safety Car", isLive = true)
        val greenState = sampleLiveState(trackStatusText = "Track Clear", isLive = true)

        // GREEN -> RED_FLAG triggers alert
        val redAlert = LiveRaceNotificationController.detectTrackStatusAlert(
            previousStatus = TrackStatusCategory.GREEN,
            currentState = redFlagState,
            enabled = true
        )
        assertNotNull(redAlert)
        assertEquals(TrackStatusCategory.RED_FLAG, redAlert!!.category)
        assertTrue(redAlert.title.contains("RED FLAG"))

        // GREEN -> SAFETY_CAR triggers alert
        val scAlert = LiveRaceNotificationController.detectTrackStatusAlert(
            previousStatus = TrackStatusCategory.GREEN,
            currentState = scState,
            enabled = true
        )
        assertNotNull(scAlert)
        assertEquals(TrackStatusCategory.SAFETY_CAR, scAlert!!.category)
        assertTrue(scAlert.title.contains("SAFETY CAR"))

        // GREEN -> VSC triggers alert
        val vscAlert = LiveRaceNotificationController.detectTrackStatusAlert(
            previousStatus = TrackStatusCategory.GREEN,
            currentState = vscState,
            enabled = true
        )
        assertNotNull(vscAlert)
        assertEquals(TrackStatusCategory.VSC, vscAlert!!.category)
        assertTrue(vscAlert.title.contains("VIRTUAL SAFETY CAR"))

        // Duplicate RED_FLAG -> RED_FLAG does NOT re-trigger
        assertNull(
            LiveRaceNotificationController.detectTrackStatusAlert(
                previousStatus = TrackStatusCategory.RED_FLAG,
                currentState = redFlagState,
                enabled = true
            )
        )

        // Respects enabled = false
        assertNull(
            LiveRaceNotificationController.detectTrackStatusAlert(
                previousStatus = TrackStatusCategory.GREEN,
                currentState = redFlagState,
                enabled = false
            )
        )

        // Respects isLive = false
        assertNull(
            LiveRaceNotificationController.detectTrackStatusAlert(
                previousStatus = TrackStatusCategory.GREEN,
                currentState = redFlagState.copy(isLive = false),
                enabled = true
            )
        )

        // Returning to GREEN produces no alert, and subsequent GREEN -> RED_FLAG triggers again
        assertNull(
            LiveRaceNotificationController.detectTrackStatusAlert(
                previousStatus = TrackStatusCategory.RED_FLAG,
                currentState = greenState,
                enabled = true
            )
        )
        assertNotNull(
            LiveRaceNotificationController.detectTrackStatusAlert(
                previousStatus = TrackStatusCategory.GREEN,
                currentState = redFlagState,
                enabled = true
            )
        )
    }

    @Test
    fun ongoingNotification_formatsQualifyingWithSessionLabelAndTimeRemaining() {
        val state = LiveSessionState(
            grandPrixName = "Bahrain Grand Prix",
            sessionName = "Qualifying",
            shortSessionCode = "Q",
            timeRemaining = "8:21",
            drivers = sampleDrivers(),
            isLive = true,
            isRaceSession = false
        )
        val content = LiveRaceNotificationFormatter.formatOngoingRaceNotification(state, "HAM")
        assertTrue(content.title.contains("Bahrain Grand Prix"))
        assertTrue(content.title.contains("Qualifying"))
        assertTrue(content.title.contains("8:21"))
        assertTrue(content.summaryText.contains("P1 VER"))
        assertTrue(content.summaryText.contains("★ P7 HAM"))
        assertEquals(0, content.progressMax)
        assertEquals(0, content.progressCurrent)
    }

    @Test
    fun computeLapProgress_returnsClampedProgressForRaceAndZeroForQualifyingOrPreLap() {
        assertEquals(58 to 34, LiveRaceNotificationFormatter.computeLapProgress(currentLap = 34, totalLaps = 58))
        assertEquals(58 to 58, LiveRaceNotificationFormatter.computeLapProgress(currentLap = 60, totalLaps = 58))
        assertEquals(0 to 0, LiveRaceNotificationFormatter.computeLapProgress(currentLap = 0, totalLaps = 58))
        assertEquals(0 to 0, LiveRaceNotificationFormatter.computeLapProgress(currentLap = 5, totalLaps = 0))
        assertEquals(0 to 0, LiveRaceNotificationFormatter.computeLapProgress(currentLap = 0, totalLaps = 0))

        val raceContent = LiveRaceNotificationFormatter.formatOngoingRaceNotification(
            state = sampleLiveState(currentLap = 34, totalLaps = 58).copy(sessionKey = "9662"),
            favoriteDriverCode = "HAM"
        )
        assertEquals(58, raceContent.progressMax)
        assertEquals(34, raceContent.progressCurrent)
        assertEquals("9662", raceContent.sessionKey)
    }

    @Test
    fun dismissalSuppression_suppressesSameSessionAndClearsForDifferentSession() {
        assertEquals(
            LiveRaceNotificationController.DismissalDecision.ALLOW,
            LiveRaceNotificationController.evaluateDismissalState("9662", null)
        )
        assertEquals(
            LiveRaceNotificationController.DismissalDecision.ALLOW,
            LiveRaceNotificationController.evaluateDismissalState("9662", "")
        )
        assertEquals(
            LiveRaceNotificationController.DismissalDecision.SUPPRESS,
            LiveRaceNotificationController.evaluateDismissalState("9662", "9662")
        )
        assertEquals(
            LiveRaceNotificationController.DismissalDecision.CLEAR_AND_ALLOW,
            LiveRaceNotificationController.evaluateDismissalState("9663", "9662")
        )
        assertEquals(
            LiveRaceNotificationController.DismissalDecision.ALLOW,
            LiveRaceNotificationController.evaluateDismissalState("", "9662")
        )

        val raceSession = sampleLiveState().copy(sessionKey = "9662")
        val nextSession = sampleLiveState().copy(sessionKey = "9663")
        val fallbackKeySession = sampleLiveState().copy(sessionKey = "")

        assertFalse(LiveRaceNotificationController.shouldShowOngoingNotification(raceSession, "9662"))
        assertTrue(LiveRaceNotificationController.shouldShowOngoingNotification(nextSession, "9662"))
        assertTrue(LiveRaceNotificationController.shouldShowOngoingNotification(raceSession, null))
        assertFalse(
            LiveRaceNotificationController.shouldShowOngoingNotification(
                fallbackKeySession,
                "Abu Dhabi Grand Prix_Race"
            )
        )
        assertTrue(
            LiveRaceNotificationController.shouldShowOngoingNotification(
                fallbackKeySession,
                "Abu Dhabi Grand Prix_Qualifying"
            )
        )
    }

    @Test
    fun parseSessionInfo_stripsUtf8BomAndParsesFields() {
        val rawWithBom = "\uFEFF" + """
            {
                "Meeting": {
                    "Key": 1252,
                    "Name": "Abu Dhabi Grand Prix",
                    "OfficialName": "FORMULA 1 ETIHAD AIRWAYS ABU DHABI GRAND PRIX",
                    "Location": "Yas Island",
                    "Country": { "Name": "United Arab Emirates", "Code": "UAE" },
                    "Circuit": { "ShortName": "Yas Marina" }
                },
                "SessionStatus": "Started",
                "Key": 9662,
                "Type": "Race",
                "Name": "Race",
                "StartDate": "2026-12-06T17:00:00",
                "EndDate": "2026-12-06T19:00:00"
            }
        """.trimIndent()

        val parsed = parseSessionInfo(rawWithBom)
        assertNotNull(parsed)
        assertNotNull(parsed!!.meeting)
        assertEquals("Abu Dhabi Grand Prix", parsed.meeting!!.name)
        assertEquals("Started", parsed.sessionStatus)
        assertEquals("Race", parsed.type)
        assertEquals("Race", parsed.name)
    }

    @Test
    fun repositoryLiveFallback_usesEspnAndF1StaticWhenOpenF1Returns401() = runBlocking {
        val tempDir = Files.createTempDirectory("f1_live_fallback_test").toFile()
        try {
            val failingOpenF1 = createThrowingOpenF1Api("HTTP 401 Unauthorized")

            val fakeEspn = object : EspnF1ApiService {
                override suspend fun getScoreboard(): EspnScoreboardResponse {
                    return EspnScoreboardResponse(
                        events = listOf(
                            EspnEventDto(
                                id = "401700001",
                                name = "Abu Dhabi Grand Prix",
                                shortName = "Abu Dhabi GP",
                                circuit = EspnCircuitDto(
                                    id = "yas_marina",
                                    fullName = "Yas Marina Circuit",
                                    address = EspnAddressDto(city = "Abu Dhabi", country = "United Arab Emirates")
                                ),
                                competitions = listOf(
                                    EspnCompetitionDto(
                                        id = "401700099",
                                        type = EspnCompetitionTypeDto(
                                            id = "3",
                                            abbreviation = "Race",
                                            text = "Race"
                                        ),
                                        status = EspnStatusDto(
                                            period = 42,
                                            type = EspnStatusTypeDto(
                                                name = "STATUS_IN_PROGRESS",
                                                state = "in",
                                                completed = false,
                                                description = "In Progress"
                                            )
                                        ),
                                        competitors = listOf(
                                            EspnCompetitorDto(
                                                id = "1",
                                                order = 1,
                                                athlete = EspnAthleteDto(
                                                    fullName = "Max Verstappen",
                                                    displayName = "Max Verstappen",
                                                    shortName = "M. Verstappen"
                                                )
                                            ),
                                            EspnCompetitorDto(
                                                id = "4",
                                                order = 2,
                                                athlete = EspnAthleteDto(
                                                    fullName = "Lando Norris",
                                                    displayName = "Lando Norris",
                                                    shortName = "L. Norris"
                                                )
                                            ),
                                            EspnCompetitorDto(
                                                id = "16",
                                                order = 3,
                                                athlete = EspnAthleteDto(
                                                    fullName = "Charles Leclerc",
                                                    displayName = "Charles Leclerc",
                                                    shortName = "C. Leclerc"
                                                )
                                            ),
                                            EspnCompetitorDto(
                                                id = "44",
                                                order = 4,
                                                athlete = EspnAthleteDto(
                                                    fullName = "Lewis Hamilton",
                                                    displayName = "Lewis Hamilton",
                                                    shortName = "L. Hamilton"
                                                )
                                            )
                                        )
                                    )
                                )
                            )
                        )
                    )
                }
            }

            val fakeEspnCore = object : EspnF1CoreApiService {
                override suspend fun getCompetitorStatistics(
                    eventId: String,
                    competitionId: String,
                    competitorId: String
                ): EspnCompetitorStatsResponse {
                    val behindTime = when (competitorId) {
                        "4" -> "+1.450"
                        "16" -> "+4.210"
                        "44" -> "+12.880"
                        else -> "0.000"
                    }
                    return EspnCompetitorStatsResponse(
                        splits = EspnSplitsDto(
                            categories = listOf(
                                EspnStatCategoryDto(
                                    name = "general",
                                    stats = listOf(
                                        EspnStatItemDto(name = "behindTime", displayValue = behindTime),
                                        EspnStatItemDto(name = "lapsCompleted", displayValue = "42", value = 42.0)
                                    )
                                )
                            )
                        )
                    )
                }
            }

            val fakeF1Static = object : F1StaticTimingApiService {
                override suspend fun getSessionInfo(): ResponseBody {
                    val json = "\uFEFF" + """
                        {
                            "Meeting": {
                                "Name": "Abu Dhabi Grand Prix",
                                "Location": "Yas Island",
                                "Country": { "Name": "United Arab Emirates" },
                                "Circuit": { "ShortName": "Yas Marina" }
                            },
                            "SessionStatus": "Started",
                            "Key": 9662,
                            "Type": "Race",
                            "Name": "Race"
                        }
                    """.trimIndent()
                    return json.toResponseBody("application/json".toMediaType())
                }
            }

            val repo = createRepository(
                tempDir = tempDir,
                openF1Api = failingOpenF1,
                espnApi = fakeEspn,
                espnCoreApi = fakeEspnCore,
                f1StaticApi = fakeF1Static
            )

            val state = repo.getLiveSessionState("latest", forceRefresh = true)

            assertTrue(state.grandPrixName.contains("Abu Dhabi"))
            assertFalse(state.grandPrixName.contains("São Paulo"))
            assertTrue(state.isLive)
            assertTrue(state.isRaceSession)
            assertEquals(42, state.currentLap)
            assertEquals(4, state.drivers.size)
            assertEquals("VER", state.drivers[0].code)
            assertEquals("+1.450", state.drivers[1].gapToLeader)
            assertEquals("+12.880", state.drivers[3].gapToLeader)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun repositoryLiveFallback_sessionReplayUsesLatestCompletedEspnSessionInsteadOfSaoPaulo() = runBlocking {
        val tempDir = Files.createTempDirectory("f1_replay_fallback_test").toFile()
        try {
            val failingOpenF1 = createThrowingOpenF1Api("HTTP 401 Unauthorized")

            val fakeEspn = object : EspnF1ApiService {
                override suspend fun getScoreboard(): EspnScoreboardResponse {
                    return EspnScoreboardResponse(
                        events = listOf(
                            EspnEventDto(
                                id = "401700002",
                                name = "Abu Dhabi Grand Prix",
                                shortName = "Abu Dhabi GP",
                                circuit = EspnCircuitDto(
                                    id = "yas_marina",
                                    fullName = "Yas Marina Circuit",
                                    address = EspnAddressDto(city = "Abu Dhabi", country = "United Arab Emirates")
                                ),
                                competitions = listOf(
                                    EspnCompetitionDto(
                                        id = "401700101",
                                        type = EspnCompetitionTypeDto(
                                            id = "1",
                                            abbreviation = "FP1",
                                            text = "Practice 1"
                                        ),
                                        status = EspnStatusDto(
                                            type = EspnStatusTypeDto(
                                                name = "STATUS_FINAL",
                                                state = "post",
                                                completed = true,
                                                description = "Final",
                                                shortDetail = "Final"
                                            )
                                        ),
                                        competitors = listOf(
                                            EspnCompetitorDto(
                                                id = "1",
                                                order = 1,
                                                athlete = EspnAthleteDto(
                                                    fullName = "Max Verstappen",
                                                    displayName = "Max Verstappen",
                                                    shortName = "M. Verstappen"
                                                )
                                            ),
                                            EspnCompetitorDto(
                                                id = "4",
                                                order = 2,
                                                athlete = EspnAthleteDto(
                                                    fullName = "Lando Norris",
                                                    displayName = "Lando Norris",
                                                    shortName = "L. Norris"
                                                )
                                            )
                                        )
                                    ),
                                    EspnCompetitionDto(
                                        id = "401700105",
                                        type = EspnCompetitionTypeDto(
                                            id = "3",
                                            abbreviation = "Race",
                                            text = "Race"
                                        ),
                                        status = EspnStatusDto(
                                            type = EspnStatusTypeDto(
                                                name = "STATUS_SCHEDULED",
                                                state = "pre",
                                                completed = false,
                                                description = "Scheduled",
                                                shortDetail = "Sun 17:00"
                                            )
                                        ),
                                        competitors = emptyList()
                                    )
                                )
                            )
                        )
                    )
                }
            }

            val fakeF1Static = object : F1StaticTimingApiService {
                override suspend fun getSessionInfo(): ResponseBody {
                    val json = """
                        {
                            "Meeting": {
                                "Name": "Abu Dhabi Grand Prix",
                                "Location": "Yas Island"
                            },
                            "SessionStatus": "Finished",
                            "Key": 9658,
                            "Type": "Practice",
                            "Name": "Practice 1"
                        }
                    """.trimIndent()
                    return json.toResponseBody("application/json".toMediaType())
                }
            }

            val repo = createRepository(
                tempDir = tempDir,
                openF1Api = failingOpenF1,
                espnApi = fakeEspn,
                espnCoreApi = null,
                f1StaticApi = fakeF1Static
            )

            val state = repo.getLiveSessionState("latest", forceRefresh = true)

            assertTrue(state.grandPrixName.contains("Abu Dhabi"))
            assertFalse(state.grandPrixName.contains("São Paulo"))
            assertFalse(state.isLive)
            assertFalse(state.isRaceSession)
            assertTrue(state.drivers.isNotEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun createPreferencesStore(tempDir: File): UserPreferencesStore {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        testPreferenceScopes.add(scope)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempDir, "user_preferences_${System.nanoTime()}.preferences_pb") }
        )
        return UserPreferencesStore(dataStore)
    }

    private fun createRepository(
        tempDir: File,
        openF1Api: OpenF1ApiService,
        espnApi: EspnF1ApiService?,
        espnCoreApi: EspnF1CoreApiService?,
        f1StaticApi: F1StaticTimingApiService?
    ): F1Repository {
        val db = F1Database(File(tempDir, "f1_offline_cache"))
        val prefs = createPreferencesStore(tempDir)
        return F1Repository(
            context = null,
            jolpicaApi = null,
            openF1Api = openF1Api,
            database = db,
            preferencesStore = prefs,
            espnApi = espnApi,
            espnCoreApi = espnCoreApi,
            f1StaticApi = f1StaticApi
        )
    }

    private fun createThrowingOpenF1Api(message: String): OpenF1ApiService = object : OpenF1ApiService {
        override suspend fun getSessions(
            sessionKey: String?,
            sessionName: String?,
            sessionType: String?,
            year: Int?,
            countryName: String?,
            circuitShortName: String?
        ): List<OpenF1SessionDto> = throw RuntimeException(message)

        override suspend fun getPositions(sessionKey: String, driverNumber: Int?): List<OpenF1PositionDto> =
            throw RuntimeException(message)

        override suspend fun getIntervals(sessionKey: String, driverNumber: Int?): List<OpenF1IntervalDto> =
            throw RuntimeException(message)

        override suspend fun getLaps(sessionKey: String, driverNumber: Int?, lapNumber: Int?): List<OpenF1LapDto> =
            throw RuntimeException(message)

        override suspend fun getStints(sessionKey: String, driverNumber: Int?): List<OpenF1StintDto> =
            throw RuntimeException(message)

        override suspend fun getTeamRadio(sessionKey: String, driverNumber: Int?): List<OpenF1TeamRadioDto> =
            throw RuntimeException(message)

        override suspend fun getRaceControl(
            sessionKey: String,
            category: String?,
            flag: String?
        ): List<OpenF1RaceControlDto> = throw RuntimeException(message)

        override suspend fun getOvertakes(sessionKey: String): List<OpenF1OvertakeDto> =
            throw RuntimeException(message)

        override suspend fun getWeather(sessionKey: String): List<OpenF1WeatherDto> =
            throw RuntimeException(message)

        override suspend fun getDrivers(sessionKey: String): List<OpenF1DriverDto> =
            throw RuntimeException(message)
    }
}
