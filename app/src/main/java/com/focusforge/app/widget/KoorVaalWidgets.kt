package com.focusforge.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import android.widget.Toast
import com.focusforge.app.MainActivity
import com.focusforge.app.R
import com.focusforge.app.data.local.dao.ActivityDao
import com.focusforge.app.data.local.dao.TaskDao
import com.focusforge.app.data.local.entity.ActivityLogEntity
import com.focusforge.app.data.local.entity.ActivityLogSource
import com.focusforge.app.data.local.entity.TaskStatus
import com.focusforge.app.data.model.SessionType
import com.focusforge.app.scheduling.ActivityProgressCalculator
import com.focusforge.app.service.TimerService
import com.focusforge.app.service.TimerStatus
import com.focusforge.app.util.FocusMilestoneBadges
import com.focusforge.app.util.ReminderMessageFormatter
import com.focusforge.app.util.TimeUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

object WidgetActionBus {
    private val _pendingAction = MutableStateFlow<String?>(null)
    val pendingAction: StateFlow<String?> = _pendingAction.asStateFlow()

    fun emit(action: String?) {
        if (!action.isNullOrBlank()) {
            _pendingAction.value = action
        }
    }

    fun consume() {
        _pendingAction.value = null
    }
}

object KoorVaalWidgetUpdater {
    private const val PREFS = "koorvaal_widget_cache"
    private const val KEY_TODAY_DEEP_MIN = "today_deep_min"
    private const val KEY_ACTIVE_BLOCK_LABEL = "active_block_label"
    private const val KEY_TASKS_SUMMARY = "tasks_summary"
    private const val KEY_TOP_TASK_ID = "top_task_id"
    private const val KEY_TOP_TASK_TITLE = "top_task_title"
    private const val KEY_TOP_ACTIVITY_ID = "top_activity_id"
    private const val KEY_TOP_ACTIVITY_NAME = "top_activity_name"
    private const val KEY_TOP_ACTIVITY_GOAL_TYPE = "top_activity_goal_type"
    private const val KEY_TOP_ACTIVITY_TODAY_COUNT = "top_activity_today_count"
    private const val KEY_TOP_ACTIVITY_GOAL_VALUE = "top_activity_goal_value"

    const val ACTION_CREATE_BLOCK = "create_block"
    const val ACTION_CREATE_TASK = "create_task"
    const val ACTION_LOG_ACTIVITY = "log_activity"
    const val ACTION_QUICK_FOCUS_25 = "quick_focus_25"

    const val ACTION_BROADCAST_COMPLETE_TASK = "com.koorvaal.app.widget.COMPLETE_TASK"
    const val ACTION_BROADCAST_LOG_ACTIVITY = "com.koorvaal.app.widget.LOG_ACTIVITY"
    const val ACTION_BROADCAST_START_25M = "com.koorvaal.app.widget.START_25M"

    fun cacheAndRefresh(
        context: Context,
        todayDeepMinutes: Int,
        activeOrNextLabel: String,
        tasksSummary: String = "0/0 tasks",
        topTaskId: Long = -1L,
        topTaskTitle: String = "",
        topActivityId: Long = -1L,
        topActivityName: String = "",
        topActivityGoalType: String = "NONE",
        topActivityTodayCount: Int = 0,
        topActivityGoalValue: Int = 0
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_TODAY_DEEP_MIN, todayDeepMinutes)
            .putString(KEY_ACTIVE_BLOCK_LABEL, activeOrNextLabel)
            .putString(KEY_TASKS_SUMMARY, tasksSummary)
            .putLong(KEY_TOP_TASK_ID, topTaskId)
            .putString(KEY_TOP_TASK_TITLE, topTaskTitle)
            .putLong(KEY_TOP_ACTIVITY_ID, topActivityId)
            .putString(KEY_TOP_ACTIVITY_NAME, topActivityName)
            .putString(KEY_TOP_ACTIVITY_GOAL_TYPE, topActivityGoalType)
            .putInt(KEY_TOP_ACTIVITY_TODAY_COUNT, topActivityTodayCount)
            .putInt(KEY_TOP_ACTIVITY_GOAL_VALUE, topActivityGoalValue)
            .apply()
        refreshAll(context)
    }

    fun refreshAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val showcaseIds = mgr.getAppWidgetIds(ComponentName(context, KoorVaalShowcaseWidgetProvider::class.java))
        if (showcaseIds.isNotEmpty()) {
            KoorVaalShowcaseWidgetProvider.updateWidgets(context, mgr, showcaseIds)
        }
        val quickIds = mgr.getAppWidgetIds(ComponentName(context, KoorVaalQuickLogWidgetProvider::class.java))
        if (quickIds.isNotEmpty()) {
            KoorVaalQuickLogWidgetProvider.updateWidgets(context, mgr, quickIds)
        }
    }

    internal fun loadTodayDeepMinutes(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_TODAY_DEEP_MIN, 0)

    internal fun loadActiveBlockLabel(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_BLOCK_LABEL, null)
            ?: "Tap + Block to plan Deep Work"

    internal fun loadTasksSummary(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TASKS_SUMMARY, null)
            ?: "0/0 tasks"

    internal fun loadTopTask(context: Context): Pair<Long, String> {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return p.getLong(KEY_TOP_TASK_ID, -1L) to (p.getString(KEY_TOP_TASK_TITLE, "") ?: "")
    }

    internal fun loadTopActivity(context: Context): Pair<Long, String> {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return p.getLong(KEY_TOP_ACTIVITY_ID, -1L) to (p.getString(KEY_TOP_ACTIVITY_NAME, "") ?: "")
    }

    internal fun loadTopActivityButtonLabel(context: Context, compact: Boolean): String {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val id = p.getLong(KEY_TOP_ACTIVITY_ID, -1L)
        val name = p.getString(KEY_TOP_ACTIVITY_NAME, "") ?: ""
        if (id <= 0L || name.isBlank()) return if (compact) "+ Activity" else "+ New Activity"
        val goalType = p.getString(KEY_TOP_ACTIVITY_GOAL_TYPE, "NONE") ?: "NONE"
        val todayCount = p.getInt(KEY_TOP_ACTIVITY_TODAY_COUNT, 0)
        val goalValue = p.getInt(KEY_TOP_ACTIVITY_GOAL_VALUE, 0)
        val isMinutes = goalType.startsWith("MINUTES_")
        val shortName = name.take(if (compact) 8 else 10)
        return if (isMinutes) {
            if (goalValue > 0) "+15m $shortName (${todayCount}m)" else "+15m $shortName"
        } else {
            if (goalValue > 0) "+1 $shortName ($todayCount/$goalValue)" else "+1 $shortName ($todayCount)"
        }
    }

    internal fun incrementCachedActivityCount(context: Context, delta: Int) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cur = p.getInt(KEY_TOP_ACTIVITY_TODAY_COUNT, 0)
        p.edit().putInt(KEY_TOP_ACTIVITY_TODAY_COUNT, cur + delta).apply()
    }

    internal fun actionPendingIntent(
        context: Context,
        destination: String,
        action: String?,
        reqCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_NAV_DESTINATION, destination)
            if (action != null) {
                putExtra(MainActivity.EXTRA_NAV_ACTION, action)
            }
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun broadcastPendingIntent(
        context: Context,
        action: String,
        reqCode: Int
    ): PendingIntent {
        val intent = Intent(context, KoorVaalWidgetActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

@AndroidEntryPoint
class KoorVaalWidgetActionReceiver : BroadcastReceiver() {
    @Inject
    lateinit var taskDao: TaskDao

    @Inject
    lateinit var activityDao: ActivityDao

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == KoorVaalWidgetUpdater.ACTION_BROADCAST_START_25M) {
            if (TimerService.timerState.value.status == TimerStatus.IDLE) {
                TimerService.startTimer(
                    context = context,
                    subject = "Deep Focus",
                    topic = "Quick 25m from Widget",
                    durationSeconds = 25 * 60,
                    sessionType = SessionType.DEEP
                )
                Toast.makeText(context, "KoorVaal: Started 25m Deep Focus", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "KoorVaal: Timer already running", Toast.LENGTH_SHORT).show()
            }
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                val today = ActivityProgressCalculator.dateKey(now)
                when (action) {
                    KoorVaalWidgetUpdater.ACTION_BROADCAST_COMPLETE_TASK -> {
                        val (taskId, _) = KoorVaalWidgetUpdater.loadTopTask(context)
                        val allTasks = taskDao.getAllTasks().first().filter { !it.deleted }
                        val target = allTasks.firstOrNull { it.id == taskId && it.status != TaskStatus.DONE.name }
                            ?: allTasks.firstOrNull { it.status != TaskStatus.DONE.name }
                        if (target != null) {
                            taskDao.updateTask(
                                target.copy(
                                    status = TaskStatus.DONE.name,
                                    doneAt = now,
                                    updatedAt = now
                                )
                            )
                            val updatedTasks = allTasks.map { if (it.id == target.id) it.copy(status = TaskStatus.DONE.name) else it }
                            val nextOpen = updatedTasks.firstOrNull { it.status != TaskStatus.DONE.name }
                            val doneCount = updatedTasks.count { it.status == TaskStatus.DONE.name }
                            val (actId, actName) = KoorVaalWidgetUpdater.loadTopActivity(context)
                            KoorVaalWidgetUpdater.cacheAndRefresh(
                                context = context,
                                todayDeepMinutes = KoorVaalWidgetUpdater.loadTodayDeepMinutes(context),
                                activeOrNextLabel = KoorVaalWidgetUpdater.loadActiveBlockLabel(context),
                                tasksSummary = "$doneCount/${updatedTasks.size} tasks",
                                topTaskId = nextOpen?.id ?: -1L,
                                topTaskTitle = nextOpen?.title ?: "",
                                topActivityId = actId,
                                topActivityName = actName
                            )
                            Handler(Looper.getMainLooper()).post {
                                Toast.makeText(context, "Done: ${target.title}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    KoorVaalWidgetUpdater.ACTION_BROADCAST_LOG_ACTIVITY -> {
                        val (actId, _) = KoorVaalWidgetUpdater.loadTopActivity(context)
                        val allActs = activityDao.getActiveActivities().first().filter { !it.deleted && !it.archived }
                        val target = allActs.firstOrNull { it.id == actId } ?: allActs.firstOrNull()
                        if (target != null) {
                            val isMinutes = target.goalType.startsWith("MINUTES_")
                            val delta = if (isMinutes) 15 else 1
                            activityDao.insertLog(
                                ActivityLogEntity(
                                    activityId = target.id,
                                    date = today,
                                    minutes = if (isMinutes) 15 else null,
                                    source = ActivityLogSource.QUICK_TAP.name,
                                    createdAt = now
                                )
                            )
                            KoorVaalWidgetUpdater.incrementCachedActivityCount(context, delta)
                            KoorVaalWidgetUpdater.refreshAll(context)
                            Handler(Looper.getMainLooper()).post {
                                val msg = if (isMinutes) "Logged +15m: ${target.name}" else "Count +1: ${target.name}"
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class KoorVaalShowcaseWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val streak = ReminderMessageFormatter.getSavedStreakDays(context)
            val level = FocusMilestoneBadges.currentStreakLevel(streak)
            val deepMin = KoorVaalWidgetUpdater.loadTodayDeepMinutes(context)
            val blockLabel = KoorVaalWidgetUpdater.loadActiveBlockLabel(context)
            val tasksSummary = KoorVaalWidgetUpdater.loadTasksSummary(context)
            val deepFormatted = TimeUtils.formatMinutesToDuration(deepMin)
            val (topActId, topActName) = KoorVaalWidgetUpdater.loadTopActivity(context)

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_koorvaal_showcase).apply {
                    setTextViewText(R.id.widget_streak_badge, "LVL $level • ${streak}d")
                    setTextViewText(R.id.widget_focus_stat, "$deepFormatted Deep  •  $tasksSummary")
                    setTextViewText(R.id.widget_active_block, blockLabel)
                    setTextViewText(
                        R.id.btn_widget_activity,
                        KoorVaalWidgetUpdater.loadTopActivityButtonLabel(context, compact = true)
                    )
                    setOnClickPendingIntent(
                        R.id.widget_showcase_root,
                        KoorVaalWidgetUpdater.actionPendingIntent(context, "home", null, 8101)
                    )
                    setOnClickPendingIntent(
                        R.id.btn_widget_focus,
                        KoorVaalWidgetUpdater.broadcastPendingIntent(context, KoorVaalWidgetUpdater.ACTION_BROADCAST_START_25M, 8102)
                    )
                    setOnClickPendingIntent(
                        R.id.btn_widget_block,
                        KoorVaalWidgetUpdater.actionPendingIntent(context, "schedule", KoorVaalWidgetUpdater.ACTION_CREATE_BLOCK, 8103)
                    )
                    setOnClickPendingIntent(
                        R.id.btn_widget_activity,
                        if (topActId > 0L) {
                            KoorVaalWidgetUpdater.broadcastPendingIntent(context, KoorVaalWidgetUpdater.ACTION_BROADCAST_LOG_ACTIVITY, 8104)
                        } else {
                            KoorVaalWidgetUpdater.actionPendingIntent(context, "schedule", KoorVaalWidgetUpdater.ACTION_LOG_ACTIVITY, 8104)
                        }
                    )
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}

class KoorVaalQuickLogWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val streak = ReminderMessageFormatter.getSavedStreakDays(context)
            val (topTaskId, topTaskTitle) = KoorVaalWidgetUpdater.loadTopTask(context)
            val (topActId, topActName) = KoorVaalWidgetUpdater.loadTopActivity(context)

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_koorvaal_quicklog).apply {
                    setTextViewText(R.id.widget_quick_streak, "${streak}d Streak")
                    setTextViewText(
                        R.id.btn_quick_activity,
                        KoorVaalWidgetUpdater.loadTopActivityButtonLabel(context, compact = false)
                    )
                    setTextViewText(
                        R.id.btn_quick_task,
                        if (topTaskId > 0L && topTaskTitle.isNotBlank()) "✓ ${topTaskTitle.take(14)}" else "+ New Task"
                    )
                    setOnClickPendingIntent(
                        R.id.btn_quick_activity,
                        if (topActId > 0L) {
                            KoorVaalWidgetUpdater.broadcastPendingIntent(context, KoorVaalWidgetUpdater.ACTION_BROADCAST_LOG_ACTIVITY, 8201)
                        } else {
                            KoorVaalWidgetUpdater.actionPendingIntent(context, "schedule", KoorVaalWidgetUpdater.ACTION_LOG_ACTIVITY, 8201)
                        }
                    )
                    setOnClickPendingIntent(
                        R.id.btn_quick_task,
                        if (topTaskId > 0L) {
                            KoorVaalWidgetUpdater.broadcastPendingIntent(context, KoorVaalWidgetUpdater.ACTION_BROADCAST_COMPLETE_TASK, 8202)
                        } else {
                            KoorVaalWidgetUpdater.actionPendingIntent(context, "schedule", KoorVaalWidgetUpdater.ACTION_CREATE_TASK, 8202)
                        }
                    )
                    setOnClickPendingIntent(
                        R.id.btn_quick_block,
                        KoorVaalWidgetUpdater.actionPendingIntent(context, "schedule", KoorVaalWidgetUpdater.ACTION_CREATE_BLOCK, 8203)
                    )
                    setOnClickPendingIntent(
                        R.id.btn_quick_focus,
                        KoorVaalWidgetUpdater.broadcastPendingIntent(context, KoorVaalWidgetUpdater.ACTION_BROADCAST_START_25M, 8204)
                    )
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
