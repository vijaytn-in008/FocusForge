package com.focusforge.app.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusforge.app.data.local.entity.CustomBlockCategoryEntity
import com.focusforge.app.data.local.entity.TimeBlockEntity
import com.focusforge.app.scheduling.BlockType
import com.focusforge.app.scheduling.DayBlockSegment
import com.focusforge.app.ui.theme.Rose500

@Composable
fun WeeklyCalendarView(
    todayIso: Int,
    currentMinuteOfDay: Int,
    is24HourDevice: Boolean,
    activeBlockId: Long?,
    customCategories: Map<Long, CustomBlockCategoryEntity>,
    segmentsForDay: (Int) -> List<DayBlockSegment>,
    onDayHeaderClick: (Int) -> Unit,
    onEmptySlotClick: (isoDay: Int, startMinute: Int) -> Unit,
    onBlockClick: (TimeBlockEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val hourHeight = 60.dp
    val timeAxisWidth = 48.dp
    val scrollState = rememberScrollState()
    val density = LocalDensity.current

    // Light-mode-safe grid line colors with clear contrast in both light and dark themes
    val horizontalGridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val verticalColumnBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)

    // Scroll to 7 AM on initial open
    LaunchedEffect(Unit) {
        val initialPx = with(density) { (hourHeight * 7).toPx().toInt() }
        scrollState.scrollTo(initialPx)
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Sticky Mon..Sun header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(timeAxisWidth))
            for (isoDay in 1..7) {
                val isToday = isoDay == todayIso
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onDayHeaderClick(isoDay) }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = CalendarViewModel.isoDayShortName(isoDay),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = horizontalGridColor, thickness = 1.dp)

        // Scrollable 24-hour grid
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
            // Left Hour Labels
            Column(modifier = Modifier.width(timeAxisWidth)) {
                for (hour in 0..23) {
                    Box(
                        modifier = Modifier
                            .height(hourHeight)
                            .fillMaxWidth()
                            .padding(end = 6.dp),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        val label = if (is24HourDevice) {
                            "%02d:00".format(hour)
                        } else {
                            when {
                                hour == 0 -> "12 AM"
                                hour < 12 -> "$hour AM"
                                hour == 12 -> "12 PM"
                                else -> "${hour - 12} PM"
                            }
                        }
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.offset(y = (-6).dp)
                        )
                    }
                }
            }

            // 7 Day Columns
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(hourHeight * 24)
            ) {
                // Background hour grid lines with subtle alternating bands
                Column(modifier = Modifier.fillMaxSize()) {
                    for (hour in 0..23) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(hourHeight)
                                .background(
                                    if (hour % 2 == 1) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.025f)
                                    else Color.Transparent
                                )
                        ) {
                            HorizontalDivider(
                                color = horizontalGridColor,
                                thickness = 0.85.dp
                            )
                        }
                    }
                }

                // Day columns with clickable empty slots + block bars
                Row(modifier = Modifier.fillMaxSize()) {
                    for (isoDay in 1..7) {
                        val daySegments = segmentsForDay(isoDay)
                        val isToday = isoDay == todayIso
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(
                                    if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.04f)
                                    else Color.Transparent
                                )
                                .border(
                                    width = 0.65.dp,
                                    color = verticalColumnBorderColor
                                )
                        ) {
                            // Empty hour tap targets
                            Column(modifier = Modifier.fillMaxSize()) {
                                for (hour in 0..23) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(hourHeight)
                                            .clickable {
                                                onEmptySlotClick(isoDay, hour * 60)
                                            }
                                    )
                                }
                            }

                            // Time Block Segment Bars (supports overnight split & side-by-side overlaps)
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val colWidth = maxWidth
                                daySegments.forEachIndexed { idx, seg ->
                                    val block = seg.block
                                    val type = BlockType.fromStringOrDefault(block.blockType)
                                    val emoji = block.customCategoryId?.let { customCategories[it]?.emoji } ?: type.emoji
                                    val topDp = hourHeight * (seg.startMinute / 60f)
                                    val heightDp = (hourHeight * ((seg.endMinute - seg.startMinute) / 60f))
                                        .coerceAtLeast(24.dp)
                                    val isActive = block.id == activeBlockId

                                    val overlappingGroup = daySegments.filter { other ->
                                        seg.startMinute < other.endMinute && other.startMinute < seg.endMinute
                                    }
                                    val groupSize = overlappingGroup.size.coerceAtLeast(1)
                                    val groupIndex = overlappingGroup.indexOf(seg).coerceAtLeast(0)
                                    val barWidth = colWidth / groupSize
                                    val xOffset = barWidth * groupIndex

                                    Surface(
                                        onClick = { onBlockClick(block) },
                                        modifier = Modifier
                                            .width(barWidth)
                                            .padding(horizontal = 1.dp)
                                            .offset(x = xOffset, y = topDp)
                                            .height(heightDp)
                                            .alpha(if (block.isEnabled) 1f else 0.45f),
                                        shape = RoundedCornerShape(8.dp),
                                        color = type.colorToken.copy(alpha = if (isActive) 0.94f else 0.82f),
                                        border = if (isActive) BorderStroke(1.5.dp, Color.White) else null
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
                                            verticalArrangement = Arrangement.Top
                                        ) {
                                            Text(
                                                text = "$emoji ${block.name}",
                                                fontSize = 10.sp,
                                                lineHeight = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // Current time indicator line on Today's column
                            if (isToday) {
                                val nowTopDp = hourHeight * (currentMinuteOfDay / 60f)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset(y = nowTopDp - 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Rose500)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(2.dp)
                                            .background(Rose500)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
            Spacer(modifier = Modifier.height(96.dp))
        }
    }
}
