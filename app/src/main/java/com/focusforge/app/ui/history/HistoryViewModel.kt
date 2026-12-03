package com.focusforge.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusforge.app.data.local.dao.ActivityDao
import com.focusforge.app.data.local.dao.BlockRunDao
import com.focusforge.app.data.local.entity.BlockAttendance
import com.focusforge.app.data.model.Session
import com.focusforge.app.data.model.SessionType
import com.focusforge.app.data.repository.SessionRepository
import com.focusforge.app.scheduling.ActivityProgressCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

enum class ReviewPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

data class PeriodReviewSummary(
    val deepMinutes: Int = 0,
    val shallowMinutes: Int = 0,
    val sessionCount: Int = 0,
    val sleepMinutes: Int = 0,
    val avgSleepQuality: Double? = null,
    val attendedBlocks: Int = 0,
    val activityLogsCount: Int = 0
)

data class HistoryUiState(
    val selectedPeriod: ReviewPeriod = ReviewPeriod.DAILY,
    val sessions: List<Session> = emptyList(),
    val filteredSessions: List<Session> = emptyList(),
    val reviewSummary: PeriodReviewSummary = PeriodReviewSummary(),
    val isLoading: Boolean = false
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val sessionRepository: SessionRepository,
    blockRunDao: BlockRunDao,
    activityDao: ActivityDao
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(ReviewPeriod.DAILY)

    val uiState: StateFlow<HistoryUiState> = combine(
        _selectedPeriod,
        sessionRepository.getAllSessions(),
        blockRunDao.getAllRuns(),
        blockRunDao.getAllSleepLogs(),
        activityDao.getAllLogs()
    ) { period, sessions, runs, sleepLogs, actLogs ->
        val now = System.currentTimeMillis()
        val cutoffMillis = periodStartMillis(period, now)
        val cutoffDate = ActivityProgressCalculator.dateKey(cutoffMillis)

        val periodSessions = sessions.filter { it.startTime >= cutoffMillis }
        val deepMin = periodSessions.filter { it.type == SessionType.DEEP }.sumOf { it.durationMin }
        val shallowMin = periodSessions.filter { it.type == SessionType.SHALLOW }.sumOf { it.durationMin }
        val periodSleep = sleepLogs.filter { it.date >= cutoffDate }
        val sleepMin = periodSleep.sumOf { it.sleepMinutes }
        val avgSleepQ = if (periodSleep.isNotEmpty()) periodSleep.map { it.qualityRating }.average() else null
        val attended = runs.count {
            it.date >= cutoffDate &&
                (it.attendance == BlockAttendance.ATTENDED.name || it.attendance == BlockAttendance.PARTLY.name)
        }
        val actCount = actLogs.count { it.date >= cutoffDate }

        HistoryUiState(
            selectedPeriod = period,
            sessions = sessions,
            filteredSessions = periodSessions,
            reviewSummary = PeriodReviewSummary(
                deepMinutes = deepMin,
                shallowMinutes = shallowMin,
                sessionCount = periodSessions.size,
                sleepMinutes = sleepMin,
                avgSleepQuality = avgSleepQ,
                attendedBlocks = attended,
                activityLogsCount = actCount
            ),
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistoryUiState(isLoading = true)
    )

    fun selectPeriod(period: ReviewPeriod) {
        _selectedPeriod.value = period
    }

    fun deleteSession(session: Session) {
        viewModelScope.launch {
            sessionRepository.deleteSession(session)
        }
    }

    private fun periodStartMillis(period: ReviewPeriod, nowMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        when (period) {
            ReviewPeriod.DAILY -> Unit
            ReviewPeriod.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, -6)
            ReviewPeriod.MONTHLY -> cal.set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }
}
