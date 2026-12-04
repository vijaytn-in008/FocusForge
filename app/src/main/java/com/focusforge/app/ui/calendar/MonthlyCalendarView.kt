package com.focusforge.app.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusforge.app.data.local.entity.CustomBlockCategoryEntity
import com.focusforge.app.data.local.entity.TimeBlockEntity
import com.focusforge.app.scheduling.BlockType
import com.focusforge.app.scheduling.OccurrenceEngine
import com.focusforge.app.ui.components.ForgeCard
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class MonthCell(
    val dayOfMonth: Int,
    val isoDayOfWeek: Int
)

@Composable
fun MonthlyCalendarView(
    is24HourDevice: Boolean,
    activeBlockId: Long?,
    customCategories: Map<Long, CustomBlockCategoryEntity>,
    blocksForDay: (Int, String?) -> List<TimeBlockEntity>,
    onDaySelected: (Int) -> Unit,
    onBlockClick: (TimeBlockEntity) -> Unit,
    onAddBlockForDay: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var monthOffset by remember { mutableIntStateOf(0) }
    val todayCal = remember { Calendar.getInstance() }
    val displayedCal = remember(monthOffset) {
        (todayCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val isCurrentMonth = monthOffset == 0
    val currentDayOfMonth = todayCal.get(Calendar.DAY_OF_MONTH)
    val monthTitle = remember(monthOffset) {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(displayedCal.time)
    }

    val (leadingEmptyCount, monthCells) = remember(monthOffset) {
        val firstOfMonth = (displayedCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstIso = OccurrenceEngine.calendarDayToIso(firstOfMonth.get(Calendar.DAY_OF_WEEK))
        val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = (1..daysInMonth).map { day ->
            val c = (firstOfMonth.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, day)
            }
            MonthCell(
                dayOfMonth = day,
                isoDayOfWeek = OccurrenceEngine.calendarDayToIso(c.get(Calendar.DAY_OF_WEEK))
            )
        }
        (firstIso - 1) to cells
    }

    var selectedDayOfMonth by remember(monthOffset) {
        mutableIntStateOf(if (isCurrentMonth) currentDayOfMonth else 1)
    }
    val selectedCell = monthCells.firstOrNull { it.dayOfMonth == selectedDayOfMonth } ?: monthCells.first()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val selectedDateKey = remember(monthOffset, selectedCell.dayOfMonth) {
        val c = (displayedCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, selectedCell.dayOfMonth) }
        com.focusforge.app.scheduling.ActivityProgressCalculator.dateKey(c.timeInMillis)
    }
    val selectedDayBlocks = blocksForDay(selectedCell.isoDayOfWeek, selectedDateKey)
    var isSelectedDaySkipped by remember(selectedDateKey) {
        mutableStateOf(com.focusforge.app.scheduling.SkippedBlockStorage.isDaySkipped(ctx, selectedDateKey))
    }

    val totalSlots = leadingEmptyCount + monthCells.size
    val rowCount = (totalSlots + 6) / 7

    Column(modifier = modifier.fillMaxSize()) {
        // Month navigation header (supports previous / next month)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { monthOffset -= 1 }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (!isCurrentMonth) {
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(onClick = { monthOffset = 0 }) {
                        Text("Today", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            IconButton(onClick = { monthOffset += 1 }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
            }
        }

        // Mon..Sun labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            for (iso in 1..7) {
                Text(
                    text = CalendarViewModel.isoDayShortName(iso),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        // Month grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (row in 0 until rowCount) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0..6) {
                        val slotIndex = row * 7 + col
                        val cellIndex = slotIndex - leadingEmptyCount
                        if (cellIndex !in monthCells.indices) {
                            Spacer(modifier = Modifier.weight(1f).height(42.dp))
                        } else {
                            val cell = monthCells[cellIndex]
                            val isToday = isCurrentMonth && cell.dayOfMonth == currentDayOfMonth
                            val isSelected = cell.dayOfMonth == selectedDayOfMonth
                            val cellDateKey = remember(monthOffset, cell.dayOfMonth) {
                                val c = (displayedCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, cell.dayOfMonth) }
                                com.focusforge.app.scheduling.ActivityProgressCalculator.dateKey(c.timeInMillis)
                            }
                            val dayBlocks = blocksForDay(cell.isoDayOfWeek, cellDateKey).filter { it.isEnabled }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedDayOfMonth = cell.dayOfMonth
                                        onDaySelected(cell.isoDayOfWeek)
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                },
                                border = if (isToday) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else null
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isToday) MaterialTheme.colorScheme.primary
                                                else Color.Transparent
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = cell.dayOfMonth.toString(),
                                            fontSize = 11.sp,
                                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    val cellDateKey = remember(monthOffset, cell.dayOfMonth) {
                                        val c = (displayedCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, cell.dayOfMonth) }
                                        com.focusforge.app.scheduling.ActivityProgressCalculator.dateKey(c.timeInMillis)
                                    }
                                    val isCellDaySkipped = com.focusforge.app.scheduling.SkippedBlockStorage.isDaySkipped(ctx, cellDateKey)
                                    if (isCellDaySkipped) {
                                        Text(
                                            text = "⏭",
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    } else if (dayBlocks.isNotEmpty()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            dayBlocks.take(3).forEach { blk ->
                                                val isBlkSkipped = com.focusforge.app.scheduling.SkippedBlockStorage.isSkippedOnDate(ctx, blk.id, cellDateKey)
                                                val type = BlockType.fromStringOrDefault(blk.blockType)
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isBlkSkipped) MaterialTheme.colorScheme.error else type.colorToken)
                                                )
                                            }
                                            if (dayBlocks.size > 3) {
                                                Text(
                                                    text = "+",
                                                    fontSize = 9.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        // Selected day agenda below the month grid
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${CalendarViewModel.isoDayShortName(selectedCell.isoDayOfWeek)} ${selectedCell.dayOfMonth} • ${selectedDayBlocks.size} block(s)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.FilterChip(
                    selected = isSelectedDaySkipped,
                    onClick = {
                        isSelectedDaySkipped = com.focusforge.app.scheduling.SkippedBlockStorage.toggleSkipWholeDay(
                            ctx,
                            selectedDateKey
                        )
                    },
                    label = {
                        Text(if (isSelectedDaySkipped) "Day Skipped ✓" else "Skip Day")
                    }
                )
                androidx.compose.material3.OutlinedButton(
                    onClick = { onAddBlockForDay(selectedCell.isoDayOfWeek) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("+ Add")
                }
            }
        }

        if (selectedDayBlocks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "No time blocks scheduled for ${CalendarViewModel.isoDayShortName(selectedCell.isoDayOfWeek)}. Tap + to add one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(selectedDayBlocks, key = { it.id }) { block ->
                    val type = BlockType.fromStringOrDefault(block.blockType)
                    val isActive = block.id == activeBlockId
                    val isBlkSkipped = isSelectedDaySkipped ||
                        com.focusforge.app.scheduling.SkippedBlockStorage.isSkippedOnDate(ctx, block.id, selectedDateKey)
                    val skipReason = com.focusforge.app.scheduling.SkippedBlockStorage.getSkipReason(ctx, block.id, selectedDateKey)
                    ForgeCard(
                        onClick = { onBlockClick(block) },
                        borderColor = if (isActive) type.colorToken else type.colorToken.copy(alpha = 0.35f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(type.colorToken)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val emoji = block.customCategoryId?.let { customCategories[it]?.emoji } ?: type.emoji
                                Text(
                                    text = "$emoji ${block.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${CalendarViewModel.formatMinutes(block.startMinuteOfDay, is24HourDevice)} – ${CalendarViewModel.formatMinutes(block.endMinuteOfDay, is24HourDevice)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isBlkSkipped) {
                                    Text(
                                        text = "⏭ Skipped${if (!skipReason.isNullOrBlank()) ": $skipReason" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            if (!block.isEnabled) {
                                Text(
                                    text = "OFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                            var isBlockSkipped by remember(block.id, selectedDateKey) {
                                mutableStateOf(
                                    com.focusforge.app.scheduling.SkippedBlockStorage.isSkippedOnDate(
                                        ctx,
                                        block.id,
                                        selectedDateKey
                                    )
                                )
                            }
                            androidx.compose.material3.FilterChip(
                                selected = isBlockSkipped,
                                onClick = {
                                    isBlockSkipped = com.focusforge.app.scheduling.SkippedBlockStorage.toggleSkipForDate(
                                        ctx,
                                        block.id,
                                        selectedDateKey
                                    )
                                },
                                label = { Text(if (isBlockSkipped) "Skipped" else "Skip") }
                            )
                        }
                    }
                }
            }
        }
    }
}
