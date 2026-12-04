package com.focusforge.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.focusforge.app.MainActivity
import com.focusforge.app.R
import com.focusforge.app.util.FocusMilestoneBadges
import com.focusforge.app.util.ReminderMessageFormatter
import com.focusforge.app.util.TimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

    const val ACTION_CREATE_BLOCK = "create_block"
    const val ACTION_CREATE_TASK = "create_task"
    const val ACTION_LOG_ACTIVITY = "log_activity"
    const val ACTION_QUICK_FOCUS_25 = "quick_focus_25"

    fun cacheAndRefresh(
        context: Context,
        todayDeepMinutes: Int,
        activeOrNextLabel: String,
        tasksSummary: String = "0/0 tasks"
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_TODAY_DEEP_MIN, todayDeepMinutes)
            .putString(KEY_ACTIVE_BLOCK_LABEL, activeOrNextLabel)
            .putString(KEY_TASKS_SUMMARY, tasksSummary)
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

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_koorvaal_showcase).apply {
                    setTextViewText(R.id.widget_streak_badge, "LVL $level • ${streak}d")
                    setTextViewText(R.id.widget_focus_stat, "$deepFormatted Deep  •  $tasksSummary")
                    setTextViewText(R.id.widget_active_block, blockLabel)
                    setOnClickPendingIntent(
                        R.id.widget_showcase_root,
                        KoorVaalWidgetUpdater.actionPendingIntent(context, "home", null, 8101)
                    )
                    setOnClickPendingIntent(
                        R.id.btn_widget_focus,
                        KoorVaalWidgetUpdater.actionPendingIntent(context, "timer", KoorVaalWidgetUpdater.ACTION_QUICK_FOCUS_25, 8102)
                    )
                    setOnClickPendingIntent(
                        R.id.btn_widget_block,
                        KoorVaalWidgetUpdater.actionPendingIntent(context, "schedule", KoorVaalWidgetUpdater.ACTION_CREATE_BLOCK, 8103)
                    )
                    setOnClickPendingIntent(
                        R.id.btn_widget_activity,
                        KoorVaalWidgetUpdater.actionPendingIntent(context, "schedule", KoorVaalWidgetUpdater.ACTION_LOG_ACTIVITY, 8104)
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
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_koorvaal_quicklog).apply {
                    setTextViewText(R.id.widget_quick_streak, "${streak}d Streak")
                    setOnClickPendingIntent(
                        R.id.btn_quick_activity,
                        KoorVaalWidgetUpdater.actionPendingIntent(context, "schedule", KoorVaalWidgetUpdater.ACTION_LOG_ACTIVITY, 8201)
                    )
                    setOnClickPendingIntent(
                        R.id.btn_quick_task,
                        KoorVaalWidgetUpdater.actionPendingIntent(context, "schedule", KoorVaalWidgetUpdater.ACTION_CREATE_TASK, 8202)
                    )
                    setOnClickPendingIntent(
                        R.id.btn_quick_block,
                        KoorVaalWidgetUpdater.actionPendingIntent(context, "schedule", KoorVaalWidgetUpdater.ACTION_CREATE_BLOCK, 8203)
                    )
                    setOnClickPendingIntent(
                        R.id.btn_quick_focus,
                        KoorVaalWidgetUpdater.actionPendingIntent(context, "timer", KoorVaalWidgetUpdater.ACTION_QUICK_FOCUS_25, 8204)
                    )
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
