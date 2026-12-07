package com.reva2473.f1widget.notifications

import com.reva2473.f1widget.domain.model.LiveDriverTiming
import com.reva2473.f1widget.domain.model.LiveSessionState
import java.util.Locale

data class LiveRaceNotificationContent(
    val title: String,
    val summaryText: String,
    val expandedLines: List<String>,
    val bigText: String,
    val progressCurrent: Int = 0,
    val progressMax: Int = 0,
    val sessionKey: String = ""
)

object LiveRaceNotificationFormatter {

    private val NUMERIC_SECONDS_REGEX = Regex("""^[+-]?\d+(\.\d+)?$""")

    /**
     * Computes `(progressMax, progressCurrent)` for the persistent notification's lap progress bar.
     * Returns `0 to 0` when [totalLaps] <= 0 or [currentLap] <= 0 (e.g., Qualifying), which omits
     * the progress bar when passed to `NotificationCompat.Builder.setProgress(0, 0, false)`.
     */
    fun computeLapProgress(currentLap: Int, totalLaps: Int): Pair<Int, Int> {
        if (totalLaps <= 0 || currentLap <= 0) return 0 to 0
        return totalLaps to currentLap.coerceIn(0, totalLaps)
    }

    /**
     * Derives a stable session identifier for tracking active/dismissed/finished sessions.
     */
    fun resolveSessionKey(state: LiveSessionState): String {
        val explicit = state.sessionKey.trim()
        if (explicit.isNotEmpty()) return explicit
        val gp = state.grandPrixName.trim()
        val session = state.sessionName.trim()
        return if (gp.isEmpty() && session.isEmpty()) "" else "${gp}_${session}"
    }

    fun formatSplitTime(driver: LiveDriverTiming): String {
        if (driver.position == 1) return "LEADER"

        val raw = sequenceOf(
            driver.gapToLeader.trim(),
            driver.intervalToAhead.trim(),
            driver.bestLapTime.trim(),
            driver.lastLapTime.trim()
        ).firstOrNull { isValidSplitValue(it) } ?: "—"

        return if (NUMERIC_SECONDS_REGEX.matches(raw)) "${raw}s" else raw
    }

    fun isFavoriteInTop3(
        drivers: List<LiveDriverTiming>,
        favoriteDriverCode: String
    ): Boolean {
        val code = favoriteDriverCode.trim()
        if (code.isBlank()) return false
        return top3Drivers(drivers).any { it.code.equals(code, ignoreCase = true) }
    }

    fun formatOngoingRaceNotification(
        state: LiveSessionState,
        favoriteDriverCode: String
    ): LiveRaceNotificationContent {
        val top3 = top3Drivers(state.drivers)
        val favDriver = findFavoriteDriver(state.drivers, favoriteDriverCode)
        val favInTop3 = favDriver != null && top3.any { it.code.equals(favDriver.code, ignoreCase = true) }
        val sessionLabel = resolveNonGrandPrixSessionLabel(state)

        val baseTitle = if (sessionLabel != null) {
            "🏁 ${state.grandPrixName.ifBlank { "Formula 1" }} · $sessionLabel"
        } else {
            "🏁 ${state.grandPrixName.ifBlank { "Formula 1 Race" }}"
        }
        val lapPart = when {
            state.currentLap > 0 && state.totalLaps > 0 -> " · Lap ${state.currentLap}/${state.totalLaps}"
            state.currentLap > 0 -> " · Lap ${state.currentLap}"
            !state.isRaceSession &&
                state.timeRemaining.isNotBlank() &&
                !state.timeRemaining.equals("LIVE", ignoreCase = true) &&
                !state.timeRemaining.equals("Final", ignoreCase = true) ->
                " · ${state.timeRemaining.trim()}"
            else -> " · LIVE"
        }
        val flagPart = if (isNotableTrackStatus(state.trackStatusText)) {
            " · ${state.trackStatusText.trim().uppercase(Locale.ROOT)}"
        } else {
            ""
        }
        val title = "$baseTitle$lapPart$flagPart"

        val emptySummary = if (sessionLabel != null) "Live $sessionLabel in progress" else "Live race in progress"
        val top3Compact = formatTop3Compact(top3).ifEmpty { emptySummary }
        val summaryText = if (favDriver != null && !favInTop3) {
            "$top3Compact | ★ P${favDriver.position} ${favDriver.code} ${formatSplitTime(favDriver)}"
        } else {
            top3Compact
        }

        val expandedLines = buildList {
            top3.forEach { d ->
                add("P${d.position}  ${d.code}  ${formatSplitTime(d)}")
            }
            if (favDriver != null && !favInTop3) {
                add("★ P${favDriver.position}  ${favDriver.code}  ${formatSplitTime(favDriver)}")
            }
            if (isEmpty()) {
                add(if (sessionLabel != null) "Live $sessionLabel telemetry active" else "Live race telemetry active")
            }
        }

        val (progressMax, progressCurrent) = computeLapProgress(
            currentLap = state.currentLap,
            totalLaps = state.totalLaps
        )

        return LiveRaceNotificationContent(
            title = title,
            summaryText = summaryText,
            expandedLines = expandedLines,
            bigText = expandedLines.joinToString("\n"),
            progressCurrent = progressCurrent,
            progressMax = progressMax,
            sessionKey = resolveSessionKey(state)
        )
    }

    fun formatFinishedRaceNotification(
        state: LiveSessionState,
        favoriteDriverCode: String
    ): LiveRaceNotificationContent {
        val top3 = top3Drivers(state.drivers)
        val favDriver = findFavoriteDriver(state.drivers, favoriteDriverCode)
        val favInTop3 = favDriver != null && top3.any { it.code.equals(favDriver.code, ignoreCase = true) }
        val sessionLabel = resolveNonGrandPrixSessionLabel(state)

        val raceStatus = when {
            state.trackStatusText.contains("Red Flag", ignoreCase = true) ->
                if (sessionLabel != null) "Red Flagged · $sessionLabel Ended" else "Red Flagged · Race Ended"
            state.sessionStatusText.isNotBlank() &&
                !state.sessionStatusText.equals("Final", ignoreCase = true) &&
                !state.sessionStatusText.equals("LIVE", ignoreCase = true) ->
                state.sessionStatusText
            state.currentLap > 0 && state.totalLaps > 0 ->
                "Checkered Flag · ${state.currentLap}/${state.totalLaps} Laps"
            else ->
                if (sessionLabel != null) "Checkered Flag · $sessionLabel Finished" else "Checkered Flag · Race Finished"
        }

        val title = if (sessionLabel != null) {
            "🏁 ${state.grandPrixName.ifBlank { "Formula 1" }} · $sessionLabel — Finished"
        } else {
            "🏁 ${state.grandPrixName.ifBlank { "Formula 1 Race" }} — Finished"
        }

        val top3Compact = formatTop3Compact(top3)
        val summaryBase = if (top3Compact.isNotEmpty()) "$raceStatus · $top3Compact" else raceStatus
        val summaryText = if (favDriver != null && !favInTop3) {
            "$summaryBase | ★ P${favDriver.position} ${favDriver.code} ${formatSplitTime(favDriver)}"
        } else {
            summaryBase
        }

        val expandedLines = buildList {
            add("Status: $raceStatus")
            top3.forEach { d ->
                add("P${d.position}  ${d.code}  ${formatSplitTime(d)}")
            }
            if (favDriver != null && !favInTop3) {
                add("★ P${favDriver.position}  ${favDriver.code}  ${formatSplitTime(favDriver)}")
            }
        }

        val (progressMax, progressCurrent) = computeLapProgress(
            currentLap = state.currentLap,
            totalLaps = state.totalLaps
        )

        return LiveRaceNotificationContent(
            title = title,
            summaryText = summaryText,
            expandedLines = expandedLines,
            bigText = expandedLines.joinToString("\n"),
            progressCurrent = progressCurrent,
            progressMax = progressMax,
            sessionKey = resolveSessionKey(state)
        )
    }

    private fun isValidSplitValue(value: String): Boolean {
        return value.isNotBlank() && value != "—" && value != "-"
    }

    private fun top3Drivers(drivers: List<LiveDriverTiming>): List<LiveDriverTiming> {
        return drivers
            .filter { it.position > 0 }
            .sortedBy { it.position }
            .take(3)
    }

    private fun findFavoriteDriver(
        drivers: List<LiveDriverTiming>,
        favoriteDriverCode: String
    ): LiveDriverTiming? {
        val code = favoriteDriverCode.trim()
        if (code.isBlank()) return null
        return drivers.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }

    private fun formatTop3Compact(top3: List<LiveDriverTiming>): String {
        return top3.joinToString(" · ") { d ->
            if (d.position == 1) {
                "P1 ${d.code}"
            } else {
                "P${d.position} ${d.code} ${formatSplitTime(d)}"
            }
        }
    }

    private fun isNotableTrackStatus(trackStatusText: String): Boolean {
        return trackStatusText.contains("Red Flag", ignoreCase = true) ||
            trackStatusText.contains("Safety Car", ignoreCase = true) ||
            trackStatusText.contains("Virtual Safety Car", ignoreCase = true) ||
            trackStatusText.contains("Yellow", ignoreCase = true)
    }

    private fun resolveNonGrandPrixSessionLabel(state: LiveSessionState): String? {
        val rawName = state.sessionName.trim()
        val rawCode = state.shortSessionCode.trim()
        val lower = "$rawCode $rawName".lowercase(Locale.ROOT)
        return when {
            lower.contains("sprint qualifying") || lower.contains("shootout") ||
                Regex("""\b(sq|sq1|sq2|sq3)\b""").containsMatchIn(lower) -> "Sprint Qualifying"
            lower.contains("sprint") || Regex("""\b(spr|sr)\b""").containsMatchIn(lower) -> "Sprint"
            lower.contains("qualifying") || lower.contains("quali") ||
                Regex("""\b(q|q1|q2|q3|qual)\b""").containsMatchIn(lower) -> {
                if (rawName.isNotBlank() && rawName.contains("·")) rawName else "Qualifying"
            }
            else -> null
        }
    }
}
