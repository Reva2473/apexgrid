package com.reva2473.f1widget.notifications

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.reva2473.f1widget.MainActivity
import com.reva2473.f1widget.R
import com.reva2473.f1widget.data.repository.F1Repository
import com.reva2473.f1widget.domain.model.LiveSessionState
import com.reva2473.f1widget.domain.model.RaceWeekend
import com.reva2473.f1widget.domain.model.SessionScheduleItem
import com.reva2473.f1widget.worker.WidgetRefreshScheduler
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

object LiveRaceNotificationController {

    const val CHANNEL_LIVE_RACE_ONGOING = "apexgrid_live_race_ongoing"
    const val CHANNEL_RACE_RESULTS = "apexgrid_live_race_results"
    const val ONGOING_NOTIFICATION_ID = 24731
    const val FINISHED_NOTIFICATION_ID = 24732

    const val ACTION_RACE_START_CHECK = "com.reva2473.f1widget.action.RACE_START_CHECK"
    const val ACTION_START_LIVE_RACE = "com.reva2473.f1widget.action.START_LIVE_RACE"
    const val ACTION_STOP_LIVE_RACE = "com.reva2473.f1widget.action.STOP_LIVE_RACE"

    private const val PREFS_NAME = "apexgrid_live_race_prefs"
    private const val DISMISS_PREFS_NAME = "live_race_notif_prefs"
    private const val KEY_LAST_FINISHED_SESSION = "last_finished_session_key"
    private const val KEY_ACTIVE_LIVE_SESSION = "active_live_session_key"
    private const val KEY_DISMISSED_SESSION = "dismissed_session_key"
    private const val LIVE_RACE_CHECK_WORK_NAME = "apexgrid_live_race_check"
    private const val EXTRA_TARGET_SCREEN = "EXTRA_TARGET_SCREEN"
    private const val TARGET_LIVE_TIMING = "LIVE_TIMING"
    const val EXTRA_USER_DISMISSED = "extra_user_dismissed"
    const val EXTRA_SESSION_KEY = "extra_session_key"
    internal const val EXTRA_INITIAL_TITLE = "extra_initial_title"
    internal const val EXTRA_INITIAL_SUMMARY = "extra_initial_summary"
    internal const val EXTRA_INITIAL_BIG_TEXT = "extra_initial_big_text"
    internal const val EXTRA_INITIAL_PROGRESS_CURRENT = "extra_initial_progress_current"
    internal const val EXTRA_INITIAL_PROGRESS_MAX = "extra_initial_progress_max"
    private const val STOP_TRACKING_REQUEST_CODE = ONGOING_NOTIFICATION_ID + 100
    private const val BACKUP_CHECK_DELAY_MILLIS = 5L * 60_000L
    private const val ACTIVE_SESSION_WINDOW_MILLIS = 2L * 3_600_000L
    private const val BACKGROUND_POLL_DELAY_SECONDS = 60L

    @Volatile
    private var dismissedSessionKeyInMemory: String? = null

    @Volatile
    private var hasLoadedDismissedSessionKey: Boolean = false

    internal enum class DismissalDecision {
        ALLOW,
        SUPPRESS,
        CLEAR_AND_ALLOW
    }

    private val TRACKED_SESSION_CODE_REGEX = Regex("""\b(q|q1|q2|q3|sq|sq1|sq2|sq3|spr|sr|qual)\b""")

    /**
     * Returns true when [state] represents a Race, Sprint, Qualifying, or Sprint Qualifying
     * session (excluding Free Practice).
     */
    fun isTrackedLiveSession(state: LiveSessionState): Boolean {
        if (state.isRaceSession) return true
        val combined = "${state.shortSessionCode} ${state.sessionName}".lowercase(Locale.ROOT).trim()
        if (combined.isBlank()) return false
        if (combined.contains("practice") ||
            combined.contains("fp1") ||
            combined.contains("fp2") ||
            combined.contains("fp3")
        ) {
            return false
        }
        return combined.contains("race") ||
            combined.contains("sprint") ||
            combined.contains("qualifying") ||
            combined.contains("quali") ||
            combined.contains("shootout") ||
            TRACKED_SESSION_CODE_REGEX.containsMatchIn(combined)
    }

    /**
     * Returns true when a scheduled weekend session is a Race, Sprint, Qualifying,
     * or Sprint Qualifying session that should trigger live persistent notification checks.
     */
    fun isTrackedScheduleSession(session: SessionScheduleItem): Boolean {
        if (session.isRace) return true
        val combined = "${session.shortName} ${session.fullName}".lowercase(Locale.ROOT).trim()
        if (combined.isBlank()) return false
        if (combined.contains("practice") ||
            combined.contains("fp1") ||
            combined.contains("fp2") ||
            combined.contains("fp3")
        ) {
            return false
        }
        return combined.contains("race") ||
            combined.contains("sprint") ||
            combined.contains("qualifying") ||
            combined.contains("quali") ||
            combined.contains("shootout") ||
            TRACKED_SESSION_CODE_REGEX.containsMatchIn(combined)
    }

    fun shouldShowOngoingNotification(state: LiveSessionState): Boolean =
        state.isLive && isTrackedLiveSession(state)

    fun shouldShowOngoingNotification(
        state: LiveSessionState,
        dismissedSessionKey: String?
    ): Boolean {
        if (!shouldShowOngoingNotification(state)) return false
        val sessionKey = LiveRaceNotificationFormatter.resolveSessionKey(state)
        return evaluateDismissalState(sessionKey, dismissedSessionKey) != DismissalDecision.SUPPRESS
    }

    internal fun evaluateDismissalState(
        currentSessionKey: String,
        dismissedSessionKey: String?
    ): DismissalDecision {
        val dismissed = dismissedSessionKey?.trim().orEmpty()
        if (dismissed.isEmpty()) return DismissalDecision.ALLOW
        val current = currentSessionKey.trim()
        if (current.isEmpty()) return DismissalDecision.ALLOW
        return if (current == dismissed) {
            DismissalDecision.SUPPRESS
        } else {
            DismissalDecision.CLEAR_AND_ALLOW
        }
    }

    internal fun markSessionDismissed(context: Context, sessionKey: String) {
        val normalized = sessionKey.trim()
        if (normalized.isEmpty()) return
        dismissedSessionKeyInMemory = normalized
        hasLoadedDismissedSessionKey = true
        context.applicationContext
            .getSharedPreferences(DISMISS_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISMISSED_SESSION, normalized)
            .apply()
    }

    internal fun clearDismissedSession(context: Context) {
        dismissedSessionKeyInMemory = null
        hasLoadedDismissedSessionKey = true
        context.applicationContext
            .getSharedPreferences(DISMISS_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_DISMISSED_SESSION)
            .apply()
    }

    internal fun getDismissedSessionKey(context: Context): String? {
        if (!hasLoadedDismissedSessionKey) {
            dismissedSessionKeyInMemory = context.applicationContext
                .getSharedPreferences(DISMISS_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_DISMISSED_SESSION, null)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            hasLoadedDismissedSessionKey = true
        }
        return dismissedSessionKeyInMemory
    }

    internal fun checkAndUpdateDismissalForSession(
        context: Context,
        state: LiveSessionState
    ): Boolean {
        val currentKey = LiveRaceNotificationFormatter.resolveSessionKey(state)
        val dismissedKey = getDismissedSessionKey(context)
        return when (evaluateDismissalState(currentKey, dismissedKey)) {
            DismissalDecision.SUPPRESS -> true
            DismissalDecision.CLEAR_AND_ALLOW -> {
                clearDismissedSession(context)
                false
            }
            DismissalDecision.ALLOW -> false
        }
    }

    fun ensureChannels(context: Context) {
        val appContext = context.applicationContext
        val notificationManager = appContext.getSystemService(NotificationManager::class.java)
            ?: return

        if (notificationManager.getNotificationChannel(CHANNEL_LIVE_RACE_ONGOING) == null) {
            val ongoingChannel = NotificationChannel(
                CHANNEL_LIVE_RACE_ONGOING,
                appContext.getString(R.string.notification_channel_live_race_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = appContext.getString(R.string.notification_channel_live_race_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            notificationManager.createNotificationChannel(ongoingChannel)
        }

        if (notificationManager.getNotificationChannel(CHANNEL_RACE_RESULTS) == null) {
            val resultsChannel = NotificationChannel(
                CHANNEL_RACE_RESULTS,
                appContext.getString(R.string.notification_channel_race_results_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = appContext.getString(R.string.notification_channel_race_results_desc)
            }
            notificationManager.createNotificationChannel(resultsChannel)
        }
    }

    fun startLiveRaceService(
        context: Context,
        state: LiveSessionState? = null,
        favoriteDriverCode: String = ""
    ): Boolean {
        val appContext = context.applicationContext
        if (!SessionReminderScheduler.hasNotificationPermission(appContext)) return false
        if (state != null && checkAndUpdateDismissalForSession(appContext, state)) return false
        ensureChannels(appContext)
        val initialContent = state?.let {
            LiveRaceNotificationFormatter.formatOngoingRaceNotification(it, favoriteDriverCode)
        }
        val intent = Intent(appContext, LiveRaceForegroundService::class.java)
            .setAction(ACTION_START_LIVE_RACE)
            .apply {
                if (initialContent != null) {
                    putExtra(EXTRA_INITIAL_TITLE, initialContent.title)
                    putExtra(EXTRA_INITIAL_SUMMARY, initialContent.summaryText)
                    putExtra(EXTRA_INITIAL_BIG_TEXT, initialContent.bigText)
                    putExtra(EXTRA_INITIAL_PROGRESS_CURRENT, initialContent.progressCurrent)
                    putExtra(EXTRA_INITIAL_PROGRESS_MAX, initialContent.progressMax)
                    putExtra(EXTRA_SESSION_KEY, initialContent.sessionKey)
                }
            }
        return try {
            ContextCompat.startForegroundService(appContext, intent)
            true
        } catch (_: SecurityException) {
            // Permission revoked or foreground service restricted; fall back to ongoing notification
            if (initialContent != null) {
                postFallbackOngoingNotification(appContext, initialContent)
                enqueueLiveRaceCheck(appContext, delaySeconds = BACKGROUND_POLL_DELAY_SECONDS)
            }
            false
        } catch (_: IllegalStateException) {
            // Android 12+ ForegroundServiceStartNotAllowedException from background;
            // fall back to persistent ongoing notification + background WorkManager refresh
            if (initialContent != null) {
                postFallbackOngoingNotification(appContext, initialContent)
                enqueueLiveRaceCheck(appContext, delaySeconds = BACKGROUND_POLL_DELAY_SECONDS)
            }
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun postFallbackOngoingNotification(
        appContext: Context,
        content: LiveRaceNotificationContent
    ) {
        if (!SessionReminderScheduler.hasNotificationPermission(appContext)) return
        ensureChannels(appContext)
        try {
            NotificationManagerCompat.from(appContext).notify(
                ONGOING_NOTIFICATION_ID,
                buildOngoingNotification(appContext, content)
            )
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun stopLiveRaceService(context: Context) {
        val appContext = context.applicationContext
        clearActiveLiveSession(appContext)
        appContext.stopService(Intent(appContext, LiveRaceForegroundService::class.java))
        NotificationManagerCompat.from(appContext).cancel(ONGOING_NOTIFICATION_ID)
    }

    fun syncWithLiveState(
        context: Context,
        state: LiveSessionState,
        favoriteDriverCode: String = ""
    ) {
        val appContext = context.applicationContext
        if (shouldShowOngoingNotification(state)) {
            if (checkAndUpdateDismissalForSession(appContext, state)) {
                return
            }
            markActiveLiveSession(appContext, state)
            startLiveRaceService(appContext, state, favoriteDriverCode)
        } else if (!LiveRaceForegroundService.isRunning && hasActiveLiveSession(appContext)) {
            clearActiveLiveSession(appContext)
            NotificationManagerCompat.from(appContext).cancel(ONGOING_NOTIFICATION_ID)
            if (isTrackedLiveSession(state) && state.drivers.isNotEmpty()) {
                postFinishedRaceNotification(
                    context = appContext,
                    state = state.copy(isLive = false, isFinished = true),
                    favoriteDriverCode = favoriteDriverCode
                )
            }
        }
    }

    internal fun markActiveLiveSession(context: Context, state: LiveSessionState) {
        val key = LiveRaceNotificationFormatter.resolveSessionKey(state)
        if (key.isEmpty()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_LIVE_SESSION, key)
            .apply()
    }

    internal fun getActiveLiveSession(context: Context): String? {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_LIVE_SESSION, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    internal fun clearActiveLiveSession(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ACTIVE_LIVE_SESSION)
            .apply()
    }

    private fun hasActiveLiveSession(context: Context): Boolean {
        return !context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_LIVE_SESSION, null)
            .isNullOrBlank()
    }

    fun enqueueLiveRaceCheck(context: Context, delaySeconds: Long = 0L) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val builder = OneTimeWorkRequestBuilder<LiveRaceCheckWorker>()
            .setConstraints(constraints)
        if (delaySeconds > 0L) {
            builder.setInitialDelay(delaySeconds, TimeUnit.SECONDS)
        }
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            LIVE_RACE_CHECK_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            builder.build()
        )
    }

    fun scheduleUpcomingRaceStartAlarms(context: Context, schedule: List<RaceWeekend>) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val now = System.currentTimeMillis()
        var hasSessionCurrentlyInWindow = false

        for (weekend in schedule) {
            for (session in weekend.sessions) {
                if (!isTrackedScheduleSession(session)) continue

                val startMillis = session.utcEpochMillis ?: continue
                val baseKey = buildSessionReminderKey(weekend.season, weekend.round, session)

                if (now in startMillis..(startMillis + ACTIVE_SESSION_WINDOW_MILLIS)) {
                    hasSessionCurrentlyInWindow = true
                }

                if (startMillis > now) {
                    scheduleRaceStartCheckAlarm(
                        appContext = appContext,
                        alarmManager = alarmManager,
                        triggerMillis = startMillis,
                        requestCode = "${baseKey}_race_start".hashCode()
                    )
                }

                val backupMillis = startMillis + BACKUP_CHECK_DELAY_MILLIS
                if (backupMillis > now) {
                    scheduleRaceStartCheckAlarm(
                        appContext = appContext,
                        alarmManager = alarmManager,
                        triggerMillis = backupMillis,
                        requestCode = "${baseKey}_race_start_backup".hashCode()
                    )
                }
            }
        }

        if (hasSessionCurrentlyInWindow && !LiveRaceForegroundService.isRunning) {
            enqueueLiveRaceCheck(appContext)
        }
    }

    private fun scheduleRaceStartCheckAlarm(
        appContext: Context,
        alarmManager: AlarmManager,
        triggerMillis: Long,
        requestCode: Int
    ) {
        val intent = Intent(appContext, SessionReminderReceiver::class.java).apply {
            action = ACTION_RACE_START_CHECK
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
        } catch (_: SecurityException) {
            // Defensively ignore if alarm scheduling is restricted by OEM/system policy
        }
    }

    @SuppressLint("MissingPermission")
    fun postFinishedRaceNotification(
        context: Context,
        state: LiveSessionState,
        favoriteDriverCode: String
    ) {
        val appContext = context.applicationContext
        if (!SessionReminderScheduler.hasNotificationPermission(appContext)) return
        ensureChannels(appContext)

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dedupKey = state.sessionKey.ifBlank { "${state.grandPrixName}_${state.sessionName}" }
        if (prefs.getString(KEY_LAST_FINISHED_SESSION, null) == dedupKey) {
            return
        }
        prefs.edit().putString(KEY_LAST_FINISHED_SESSION, dedupKey).apply()

        val content = LiveRaceNotificationFormatter.formatFinishedRaceNotification(
            state = state,
            favoriteDriverCode = favoriteDriverCode
        )

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_SCREEN, TARGET_LIVE_TIMING)
        }
        val contentIntent = PendingIntent.getActivity(
            appContext,
            FINISHED_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_RACE_RESULTS)
            .setSmallIcon(R.drawable.ic_notification_f1)
            .setContentTitle(content.title)
            .setContentText(content.summaryText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setOngoing(false)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(appContext).notify(FINISHED_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    internal fun buildLiveTimingContentIntent(context: Context, requestCode: Int): PendingIntent {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_SCREEN, TARGET_LIVE_TIMING)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun buildStopTrackingPendingIntent(
        context: Context,
        sessionKey: String
    ): PendingIntent {
        val stopIntent = Intent(context, LiveRaceForegroundService::class.java).apply {
            action = ACTION_STOP_LIVE_RACE
            putExtra(EXTRA_USER_DISMISSED, true)
            putExtra(EXTRA_SESSION_KEY, sessionKey)
        }
        return PendingIntent.getService(
            context,
            STOP_TRACKING_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun buildOngoingNotification(
        context: Context,
        content: LiveRaceNotificationContent
    ): Notification {
        val appContext = context.applicationContext
        val contentIntent = buildLiveTimingContentIntent(
            context = appContext,
            requestCode = ONGOING_NOTIFICATION_ID
        )
        val stopPendingIntent = buildStopTrackingPendingIntent(
            context = appContext,
            sessionKey = content.sessionKey
        )
        val (progressMax, progressCurrent) = LiveRaceNotificationFormatter.computeLapProgress(
            currentLap = content.progressCurrent,
            totalLaps = content.progressMax
        )

        return NotificationCompat.Builder(appContext, CHANNEL_LIVE_RACE_ONGOING)
            .setSmallIcon(R.drawable.ic_notification_f1)
            .setContentTitle(content.title)
            .setContentText(content.summaryText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.bigText))
            .setProgress(progressMax, progressCurrent, false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentIntent)
            .addAction(0, "Stop Tracking", stopPendingIntent)
            .build()
    }
}

class LiveRaceCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val repository = F1Repository(applicationContext)
            val state = withTimeoutOrNull(CHECK_TIMEOUT_MS) {
                repository.getLiveSessionState("latest", forceRefresh = true)
            }
            if (state != null) {
                val favCode = try {
                    repository.userPreferencesFlow.first().favoriteDriverCode
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    ""
                }
                LiveRaceNotificationController.syncWithLiveState(
                    context = applicationContext,
                    state = state,
                    favoriteDriverCode = favCode
                )
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            Result.success()
        }
    }

    private companion object {
        const val CHECK_TIMEOUT_MS = 15_000L
    }
}

class LiveRaceForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == LiveRaceNotificationController.ACTION_STOP_LIVE_RACE) {
            val userDismissed = intent.getBooleanExtra(
                LiveRaceNotificationController.EXTRA_USER_DISMISSED,
                false
            )
            if (userDismissed) {
                val dismissedKey = intent.getStringExtra(LiveRaceNotificationController.EXTRA_SESSION_KEY)
                    ?.trim()
                    .orEmpty()
                    .ifEmpty {
                        LiveRaceNotificationController.getActiveLiveSession(applicationContext).orEmpty()
                    }
                if (dismissedKey.isNotEmpty()) {
                    LiveRaceNotificationController.markSessionDismissed(applicationContext, dismissedKey)
                }
            }
            LiveRaceNotificationController.clearActiveLiveSession(applicationContext)
            stopForegroundCompat()
            NotificationManagerCompat.from(this)
                .cancel(LiveRaceNotificationController.ONGOING_NOTIFICATION_ID)
            stopSelf()
            return START_NOT_STICKY
        }

        LiveRaceNotificationController.ensureChannels(applicationContext)

        val initialTitle = intent?.getStringExtra(LiveRaceNotificationController.EXTRA_INITIAL_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: "🏁 Formula 1 · LIVE"
        val initialSummary = intent?.getStringExtra(LiveRaceNotificationController.EXTRA_INITIAL_SUMMARY)
            ?.takeIf { it.isNotBlank() }
            ?: "Connecting to live session telemetry…"
        val initialBigText = intent?.getStringExtra(LiveRaceNotificationController.EXTRA_INITIAL_BIG_TEXT)
            ?.takeIf { it.isNotBlank() }
            ?: initialSummary
        val initialProgressCurrent = intent?.getIntExtra(
            LiveRaceNotificationController.EXTRA_INITIAL_PROGRESS_CURRENT,
            0
        ) ?: 0
        val initialProgressMax = intent?.getIntExtra(
            LiveRaceNotificationController.EXTRA_INITIAL_PROGRESS_MAX,
            0
        ) ?: 0
        val initialSessionKey = intent?.getStringExtra(
            LiveRaceNotificationController.EXTRA_SESSION_KEY
        ).orEmpty()

        val initialContent = LiveRaceNotificationContent(
            title = initialTitle,
            summaryText = initialSummary,
            expandedLines = initialBigText.lines(),
            bigText = initialBigText,
            progressCurrent = initialProgressCurrent,
            progressMax = initialProgressMax,
            sessionKey = initialSessionKey
        )
        try {
            startForegroundCompat(
                LiveRaceNotificationController.buildOngoingNotification(applicationContext, initialContent)
            )
            isRunning = true
        } catch (_: SecurityException) {
            isRunning = false
            stopSelf()
            return START_NOT_STICKY
        } catch (_: IllegalStateException) {
            isRunning = false
            stopSelf()
            return START_NOT_STICKY
        }

        if (pollJob?.isActive != true) {
            pollJob = serviceScope.launch {
                runPollingLoop()
            }
        }

        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private suspend fun runPollingLoop() {
        val repository = F1Repository(applicationContext)
        var hasObservedLiveSession = false
        var lastLiveSessionState: LiveSessionState? = null
        var consecutiveNonLivePolls = 0
        var pollCount = 0

        while (serviceScope.isActive) {
            try {
                val state = repository.getLiveSessionState("latest", forceRefresh = true)
                val favCode = repository.userPreferencesFlow.first().favoriteDriverCode

                if (LiveRaceNotificationController.shouldShowOngoingNotification(state)) {
                    if (LiveRaceNotificationController.checkAndUpdateDismissalForSession(applicationContext, state)) {
                        LiveRaceNotificationController.clearActiveLiveSession(applicationContext)
                        stopForegroundCompat()
                        NotificationManagerCompat.from(this)
                            .cancel(LiveRaceNotificationController.ONGOING_NOTIFICATION_ID)
                        stopSelf()
                        break
                    }
                    hasObservedLiveSession = true
                    lastLiveSessionState = state
                    consecutiveNonLivePolls = 0
                    LiveRaceNotificationController.markActiveLiveSession(applicationContext, state)

                    val content = LiveRaceNotificationFormatter.formatOngoingRaceNotification(
                        state = state,
                        favoriteDriverCode = favCode
                    )
                    try {
                        NotificationManagerCompat.from(this).notify(
                            LiveRaceNotificationController.ONGOING_NOTIFICATION_ID,
                            LiveRaceNotificationController.buildOngoingNotification(applicationContext, content)
                        )
                    } catch (_: SecurityException) {
                        // Permission revoked concurrently
                    }

                    if (pollCount > 0 && pollCount % WIDGET_REFRESH_POLL_INTERVAL == 0) {
                        WidgetRefreshScheduler.triggerImmediateRefresh(applicationContext)
                    }
                } else if (hasObservedLiveSession) {
                    val finalState = if (LiveRaceNotificationController.isTrackedLiveSession(state) &&
                        state.drivers.isNotEmpty()
                    ) {
                        state.copy(isLive = false, isFinished = true)
                    } else {
                        lastLiveSessionState!!.copy(isLive = false, isFinished = true)
                    }

                    LiveRaceNotificationController.clearActiveLiveSession(applicationContext)
                    stopForegroundCompat()
                    NotificationManagerCompat.from(this)
                        .cancel(LiveRaceNotificationController.ONGOING_NOTIFICATION_ID)
                    LiveRaceNotificationController.postFinishedRaceNotification(
                        context = applicationContext,
                        state = finalState,
                        favoriteDriverCode = favCode
                    )
                    WidgetRefreshScheduler.triggerImmediateRefresh(applicationContext)
                    stopSelf()
                    break
                } else {
                    consecutiveNonLivePolls++
                    if (consecutiveNonLivePolls >= MAX_CONSECUTIVE_NON_LIVE_POLLS) {
                        LiveRaceNotificationController.clearActiveLiveSession(applicationContext)
                        stopForegroundCompat()
                        stopSelf()
                        break
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Keep polling through transient network errors
            }

            pollCount++
            delay(POLL_INTERVAL_MS)
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                LiveRaceNotificationController.ONGOING_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(LiveRaceNotificationController.ONGOING_NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        isRunning = false
        pollJob?.cancel()
        pollJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    internal companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        private const val POLL_INTERVAL_MS = 15_000L
        private const val WIDGET_REFRESH_POLL_INTERVAL = 4
        private const val MAX_CONSECUTIVE_NON_LIVE_POLLS = 3
    }
}
