package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.MatteCard
import com.example.ui.components.MatteSubCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.PrimaryOrange
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.toPersianDigits
import kotlin.math.roundToInt

@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val today = JalaliCalendar.today()

    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val subSurface = MaterialTheme.colorScheme.surfaceVariant
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "تقویم و یادآوری‌ها",
                    style = MaterialTheme.typography.headlineSmall,
                    color = onSurface
                )
            }

            // 1. Upcoming Reminders Sorted by Urgency
            item {
                MatteCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "یادآوری‌های نزدیک",
                            style = MaterialTheme.typography.titleMedium,
                            color = onSurface
                        )
                        Text(
                            text = "میانگین روزانه: ${state.avgDailyKm.roundToInt().toString().toPersianDigits()} کم",
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceVar
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    if (state.upcomingReminders.isEmpty()) {
                        Text(
                            text = "در حال حاضر یادآوری فوری یا نزدیکی وجود ندارد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = onSurfaceVar
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.upcomingReminders.take(5).forEach { item ->
                                MatteSubCard(contentPadding = PaddingValues(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = onSurface
                                            )
                                            Text(
                                                text = item.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = onSurfaceVar
                                            )
                                        }
                                        StatusPillBadge(status = item.status)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Shamsi Monthly Calendar Card
            item {
                MatteCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.previousMonth() },
                            modifier = Modifier.testTag("calendar_prev_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "ماه قبل",
                                tint = PrimaryOrange
                            )
                        }
                        Text(
                            text = "${JalaliCalendar.monthName(state.currentMonth)} ${state.currentMonthYear.toString().toPersianDigits()}",
                            style = MaterialTheme.typography.titleLarge,
                            color = onSurface
                        )
                        IconButton(
                            onClick = { viewModel.nextMonth() },
                            modifier = Modifier.testTag("calendar_next_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                contentDescription = "ماه بعد",
                                tint = PrimaryOrange
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Weekday headers (شنبه تا جمعه)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        JalaliCalendar.weekdayShortNames.forEach { dayName ->
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = onSurfaceVar,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Month days grid
                    val firstDayOffset = JalaliCalendar.weekdayIndex(
                        JalaliDate(state.currentMonthYear, state.currentMonth, 1)
                    )
                    val totalDays = JalaliCalendar.daysInMonth(state.currentMonthYear, state.currentMonth)
                    val totalCells = firstDayOffset + totalDays
                    val rows = (totalCells + 6) / 7

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (row in 0 until rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (col in 0..6) {
                                    val cellIndex = row * 7 + col
                                    val dayNumber = cellIndex - firstDayOffset + 1
                                    if (dayNumber in 1..totalDays) {
                                        val isSelected = state.selectedDate.year == state.currentMonthYear &&
                                            state.selectedDate.month == state.currentMonth &&
                                            state.selectedDate.day == dayNumber
                                        val isToday = today.year == state.currentMonthYear &&
                                            today.month == state.currentMonth &&
                                            today.day == dayNumber
                                        val dots = state.dayDots[dayNumber].orEmpty()

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    when {
                                                        isSelected -> PrimaryOrange
                                                        isToday -> subSurface
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .border(
                                                    width = if (isToday && !isSelected) 1.5.dp else 0.dp,
                                                    color = if (isToday && !isSelected) PrimaryOrange else Color.Transparent,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable { viewModel.selectDay(dayNumber) }
                                                .testTag("calendar_day_$dayNumber"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = dayNumber.toString().toPersianDigits(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) onPrimary else onSurface
                                                )
                                                if (dots.isNotEmpty()) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        dots.take(3).forEach { dotType ->
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(if (isSelected) onPrimary else dotType.dotColor)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Legend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        CalendarEventType.entries.forEach { t ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(t.dotColor)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(t.label, style = MaterialTheme.typography.labelSmall, color = onSurfaceVar)
                            }
                        }
                    }
                }
            }

            // 3. Selected Day Tasks Header
            item {
                Text(
                    text = "کارها و رویدادهای ${state.selectedDate.formatReadable()}",
                    style = MaterialTheme.typography.titleMedium,
                    color = onSurface
                )
            }

            if (state.selectedDayEvents.isEmpty()) {
                item {
                    MatteCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "برای این روز رویداد یا سرویسی ثبت نشده است.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = onSurfaceVar
                        )
                    }
                }
            } else {
                items(state.selectedDayEvents, key = { it.id }) { ev ->
                    MatteCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(ev.type.dotColor)
                                )
                                Column {
                                    Text(ev.title, style = MaterialTheme.typography.titleSmall, color = onSurface)
                                    Text(ev.subtitle, style = MaterialTheme.typography.bodySmall, color = onSurfaceVar)
                                }
                            }
                            if (ev.status != null) {
                                StatusPillBadge(status = ev.status)
                            }
                        }
                    }
                }
            }
        }
    }
}
