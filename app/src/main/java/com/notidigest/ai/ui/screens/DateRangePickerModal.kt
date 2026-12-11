package com.notidigest.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.notidigest.ai.domain.DateRangeSelection
import com.notidigest.ai.service.NotificationParser
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun DateRangeSelectorBar(
    selectedRange: DateRangeSelection,
    onSelectRange: (DateRangeSelection) -> Unit
) {
    val todayKey = remember { NotificationParser.todayDateKey() }
    val yesterdayKey = remember { NotificationParser.yesterdayDateKey() }
    var showDatePicker by remember { mutableStateOf(false) }

    val isToday = selectedRange.isToday(todayKey)
    val isYesterday = selectedRange.isYesterday(yesterdayKey)
    val isCustom = selectedRange.isCustom(todayKey, yesterdayKey)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = isToday,
            onClick = { onSelectRange(DateRangeSelection.single(todayKey)) },
            label = { Text("Hôm nay") }
        )
        FilterChip(
            selected = isYesterday,
            onClick = { onSelectRange(DateRangeSelection.single(yesterdayKey)) },
            label = { Text("Hôm qua") }
        )
        FilterChip(
            selected = isCustom,
            onClick = { showDatePicker = true },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(if (isCustom) selectedRange.formatChipLabel() else "Chọn ngày")
            }
        )
    }

    if (showDatePicker) {
        DateRangePickerModal(
            initialRange = selectedRange,
            onDismiss = { showDatePicker = false },
            onConfirm = { newRange ->
                onSelectRange(newRange)
                showDatePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangePickerModal(
    initialRange: DateRangeSelection,
    onDismiss: () -> Unit,
    onConfirm: (DateRangeSelection) -> Unit
) {
    val todayEndUtcMillis = remember {
        LocalDate.now()
            .plusDays(1)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli() - 1L
    }

    val (initStart, initEnd) = remember(initialRange) { initialRange.toUtcRangeMillis() }

    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initStart,
        initialSelectedEndDateMillis = initEnd,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                return utcTimeMillis <= todayEndUtcMillis
            }
        }
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = pickerState.selectedStartDateMillis != null,
                onClick = {
                    val startMs = pickerState.selectedStartDateMillis ?: return@TextButton
                    val range = DateRangeSelection.fromUtcPickerMillis(
                        startUtcMillis = startMs,
                        endUtcMillis = pickerState.selectedEndDateMillis
                    )
                    onConfirm(range)
                }
            ) {
                Text("Áp dụng", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 2 nút chọn nhanh tiện dụng trên đầu hộp thoại lịch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = false,
                    onClick = { onConfirm(DateRangeSelection.lastNDays(3)) },
                    label = { Text("3 ngày qua") }
                )
                FilterChip(
                    selected = false,
                    onClick = { onConfirm(DateRangeSelection.lastNDays(7)) },
                    label = { Text("7 ngày qua") }
                )
            }

            DateRangePicker(
                state = pickerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(430.dp),
                showModeToggle = false,
                title = {
                    Text(
                        text = "Chọn 1 ngày hoặc Từ ngày – Đến ngày",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                },
                headline = {
                    val previewText = pickerState.selectedStartDateMillis?.let { startMs ->
                        DateRangeSelection.fromUtcPickerMillis(
                            startUtcMillis = startMs,
                            endUtcMillis = pickerState.selectedEndDateMillis
                        ).formatDisplayVietnamese()
                    } ?: "Chạm chọn ngày bắt đầu"

                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
