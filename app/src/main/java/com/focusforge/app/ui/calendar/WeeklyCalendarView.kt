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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.focusforge.app.ui.theme.Emerald500
import com.focusforge.app.ui.theme.Rose500

private data class PositionedSegment(
    val segment: DayBlockSegment,
    val lane: Int
)

private data class OverlapCluster(
    val items: List<PositionedSegment>,
    val laneCount: Int,
    val minStartMinute: Int,
    val maxEndMinute: Int
)

private fun buildOverlapClusters(segments: List<DayBlockSegment>): List<OverlapCluster> {
    if (segments.isEmpty()) return emptyList()
    val sorted = segments.sortedWith(
        compareBy<DayBlockSegment> { it.startMinute }
            .thenByDescending { it.endMinute - it.startMinute }
    )
    val rawClusters = mutableListOf<MutableList<DayBlockSegment>>()
    var currentCluster = mutableListOf<DayBlockSegment>()
    var clusterEnd = -1

    for (seg in sorted) {
        if (currentCluster.isEmpty() || seg.startMinute < clusterEnd) {
            currentCluster.add(seg)
            clusterEnd = maxOf(clusterEnd, seg.endMinute)
        } else {
            rawClusters.add(currentCluster)
            currentCluster = mutableListOf(seg)
            clusterEnd = seg.endMinute
        }
    }
    if (currentCluster.isNotEmpty()) rawClusters.add(currentCluster)

    return rawClusters.map { clusterSegs ->
        val laneEndMinutes = mutableListOf<Int>()
        val positioned = clusterSegs.map { seg ->
            var assignedLane = laneEndMinutes.indexOfFirst { it <= seg.startMinute }
            if (assignedLane == -1) {
                assignedLane = laneEndMinutes.size
                laneEndMinutes.add(seg.endMinute)
            } else {
                laneEndMinutes[assignedLane] = seg.endMinute
            }
            PositionedSegment(seg, assignedLane)
        }
        OverlapCluster(
            items = positioned,
            laneCount = laneEndMinutes.size.coerceAtLeast(1),
            minStartMinute = clusterSegs.minOf { it.startMinute },
            maxEndMinute = clusterSegs.maxOf { it.endMinute }
        )
    }
}

private fun formatMinuteLabel(minuteOfDay: Int, is24Hour: Boolean): String {
    val h = (minuteOfDay / 60) % 24
    val m = minuteOfDay % 60
    return if (is24Hour) {
        "%02d:%02d".format(h, m)
    } else {
        val amPm = if (h < 12) "AM" else "PM"
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        if (m == 0) "$h12 $amPm" else "%d:%02d %s".format(h12, m, amPm)
    }
}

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

    var clusterModalState by remember { mutableStateOf<Pair<Int, List<DayBlockSegment>>?>(null) }

    // Light-mode-safe grid line colors with clear contrast in both light and dark themes
    val horizontalGridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val verticalColumnBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)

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
                .padding(vertical = 6.dp),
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
                        .padding(vertical = 2.dp),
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

                    // Day columns with clickable empty slots + clustered block bars
                    Row(modifier = Modifier.fillMaxSize()) {
                        for (isoDay in 1..7) {
                            val daySegments = segmentsForDay(isoDay)
                            val clusters = remember(daySegments) { buildOverlapClusters(daySegments) }
                            val isToday = isoDay == todayIso

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(
                                        if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.045f)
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

                                // Time Block Segment Bars (cleanly handles 1, 2, or 10+ concurrent blocks)
                                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                    val colWidth = maxWidth
                                    clusters.forEach { cluster ->
                                        if (cluster.laneCount <= 2) {
                                            // 1 block = full width; 2 blocks = clean 50/50 split
                                            val barWidth = colWidth / cluster.laneCount
                                            cluster.items.forEach { (seg, lane) ->
                                                val block = seg.block
                                                val type = BlockType.fromStringOrDefault(block.blockType)
                                                val emoji = block.customCategoryId?.let { customCategories[it]?.emoji } ?: type.emoji
                                                val topDp = hourHeight * (seg.startMinute / 60f)
                                                val heightDp = (hourHeight * ((seg.endMinute - seg.startMinute) / 60f))
                                                    .coerceAtLeast(24.dp)
                                                val isActive = block.id == activeBlockId
                                                val xOffset = barWidth * lane

                                                Surface(
                                                    onClick = { onBlockClick(block) },
                                                    modifier = Modifier
                                                        .width(barWidth)
                                                        .padding(horizontal = 1.dp, vertical = 0.5.dp)
                                                        .offset(x = xOffset, y = topDp)
                                                        .height(heightDp)
                                                        .alpha(if (block.isEnabled) 1f else 0.45f),
                                                    shape = RoundedCornerShape(7.dp),
                                                    color = type.colorToken.copy(alpha = if (isActive) 0.96f else 0.86f),
                                                    border = if (isActive) BorderStroke(1.5.dp, Color.White) else BorderStroke(0.5.dp, Color.White.copy(alpha = 0.25f))
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
                                                        verticalArrangement = Arrangement.Top
                                                    ) {
                                                        Text(
                                                            text = if (cluster.laneCount == 1) "$emoji ${block.name}" else emoji,
                                                            fontSize = if (cluster.laneCount == 1) 10.sp else 11.sp,
                                                            lineHeight = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color.White,
                                                            maxLines = if (heightDp >= 44.dp) 2 else 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (cluster.laneCount == 1 && heightDp >= 42.dp) {
                                                            Text(
                                                                text = formatMinuteLabel(seg.startMinute, is24HourDevice),
                                                                fontSize = 8.sp,
                                                                color = Color.White.copy(alpha = 0.82f),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Clip
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            // 3 to 10+ overlapping blocks: primary lane on left (56%) + "+N" overflow pill on right (44%)
                                            val primaryWidth = colWidth * 0.56f
                                            val overflowWidth = colWidth * 0.44f
                                            val primaryItems = cluster.items.filter { it.lane == 0 }
                                            val hiddenItems = cluster.items.filter { it.lane >= 1 }

                                            primaryItems.forEach { (seg, _) ->
                                                val block = seg.block
                                                val type = BlockType.fromStringOrDefault(block.blockType)
                                                val emoji = block.customCategoryId?.let { customCategories[it]?.emoji } ?: type.emoji
                                                val topDp = hourHeight * (seg.startMinute / 60f)
                                                val heightDp = (hourHeight * ((seg.endMinute - seg.startMinute) / 60f))
                                                    .coerceAtLeast(26.dp)
                                                val isActive = block.id == activeBlockId

                                                Surface(
                                                    onClick = { onBlockClick(block) },
                                                    modifier = Modifier
                                                        .width(primaryWidth)
                                                        .padding(horizontal = 1.dp, vertical = 0.5.dp)
                                                        .offset(x = 0.dp, y = topDp)
                                                        .height(heightDp)
                                                        .alpha(if (block.isEnabled) 1f else 0.45f),
                                                    shape = RoundedCornerShape(7.dp),
                                                    color = type.colorToken.copy(alpha = if (isActive) 0.96f else 0.86f),
                                                    border = if (isActive) BorderStroke(1.5.dp, Color.White) else null
                                                ) {
                                                    Box(
                                                        modifier = Modifier.padding(2.dp),
                                                        contentAlignment = Alignment.TopCenter
                                                    ) {
                                                        Text(
                                                            text = emoji,
                                                            fontSize = 11.sp,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }

                                            // Sleek "+N" overflow badge spanning the cluster window
                                            val clusterTopDp = hourHeight * (cluster.minStartMinute / 60f)
                                            val clusterHeightDp = (hourHeight * ((cluster.maxEndMinute - cluster.minStartMinute) / 60f))
                                                .coerceAtLeast(26.dp)
                                            Surface(
                                                onClick = {
                                                    clusterModalState = isoDay to cluster.items.map { it.segment }
                                                },
                                                modifier = Modifier
                                                    .width(overflowWidth)
                                                    .padding(horizontal = 1.dp, vertical = 0.5.dp)
                                                    .offset(x = primaryWidth, y = clusterTopDp)
                                                    .height(clusterHeightDp),
                                                shape = RoundedCornerShape(7.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                                                border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.65f))
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxSize().padding(1.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Text(
                                                        text = "+${hiddenItems.size}",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Emerald500,
                                                        maxLines = 1
                                                    )
                                                }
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
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    // Cluster Overflow Sheet Dialog when tapping "+N" on dense slots
    clusterModalState?.let { (isoDay, segments) ->
        AlertDialog(
            onDismissRequest = { clusterModalState = null },
            title = {
                Text(
                    text = "${CalendarViewModel.isoDayShortName(isoDay)} • ${segments.size} Time Blocks",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(segments) { seg ->
                        val block = seg.block
                        val type = BlockType.fromStringOrDefault(block.blockType)
                        val emoji = block.customCategoryId?.let { customCategories[it]?.emoji } ?: type.emoji
                        Surface(
                            onClick = {
                                clusterModalState = null
                                onBlockClick(block)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = type.colorToken.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, type.colorToken.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(emoji, fontSize = 18.sp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = block.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatMinuteLabel(seg.startMinute, is24HourDevice)} – ${formatMinuteLabel(seg.endMinute, is24HourDevice)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (block.id == activeBlockId) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Emerald500
                                    ) {
                                        Text(
                                            text = "LIVE",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { clusterModalState = null }) {
                    Text("Close")
                }
            }
        )
    }
}
