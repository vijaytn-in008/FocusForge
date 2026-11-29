package com.focusforge.app.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel
) {
    val uiState by viewModel.uiState.collectAsState()

    if (uiState.isEditorOpen) {
        BlockEditorScreen(
            state = uiState.editor,
            onUpdate = viewModel::updateEditor,
            onAddTask = viewModel::addTaskChip,
            onRemoveTask = viewModel::removeTaskChip,
            onToggleDay = viewModel::toggleDay,
            onSave = viewModel::saveEditorBlock,
            onDelete = viewModel::deleteEditingBlock,
            onDismiss = viewModel::closeEditor
        )
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = { Text("Schedule") },
                actions = {
                    Row(
                        modifier = Modifier.padding(end = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = uiState.viewMode == CalendarViewMode.WEEKLY,
                            onClick = { viewModel.setViewMode(CalendarViewMode.WEEKLY) },
                            label = { Text("Week") }
                        )
                        FilterChip(
                            selected = uiState.viewMode == CalendarViewMode.DAY_DETAIL,
                            onClick = { viewModel.setViewMode(CalendarViewMode.DAY_DETAIL) },
                            label = { Text("Day") }
                        )
                        FilterChip(
                            selected = uiState.viewMode == CalendarViewMode.MONTHLY,
                            onClick = { viewModel.setViewMode(CalendarViewMode.MONTHLY) },
                            label = { Text("Month") }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.openNewBlockEditor() }
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Time Block")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (uiState.viewMode) {
                CalendarViewMode.WEEKLY -> {
                    WeeklyCalendarView(
                        todayIso = uiState.todayIso,
                        currentMinuteOfDay = uiState.currentMinuteOfDay,
                        activeBlockId = uiState.activeBlock?.block?.id,
                        blocksForDay = { isoDay -> viewModel.blocksForDay(isoDay) },
                        onDayHeaderClick = { isoDay ->
                            viewModel.selectDay(isoDay)
                            viewModel.setViewMode(CalendarViewMode.DAY_DETAIL)
                        },
                        onEmptySlotClick = { isoDay, startMin ->
                            viewModel.openNewBlockEditor(isoDay, startMin)
                        },
                        onBlockClick = { block ->
                            viewModel.openEditBlockEditor(block)
                        }
                    )
                }
                CalendarViewMode.DAY_DETAIL -> {
                    DayDetailView(
                        selectedDayIso = uiState.selectedDayIso,
                        todayIso = uiState.todayIso,
                        activeBlockId = uiState.activeBlock?.block?.id,
                        blocks = viewModel.blocksForDay(uiState.selectedDayIso),
                        onSelectDay = viewModel::selectDay,
                        onAddBlockForDay = { isoDay -> viewModel.openNewBlockEditor(isoDay) },
                        onBlockClick = viewModel::openEditBlockEditor,
                        onToggleEnabled = viewModel::toggleBlockEnabled
                    )
                }
                CalendarViewMode.MONTHLY -> {
                    MonthlyCalendarView(
                        activeBlockId = uiState.activeBlock?.block?.id,
                        blocksForDay = { isoDay -> viewModel.blocksForDay(isoDay) },
                        onDaySelected = { isoDay -> viewModel.selectDay(isoDay) },
                        onBlockClick = viewModel::openEditBlockEditor
                    )
                }
            }
        }
    }
}
