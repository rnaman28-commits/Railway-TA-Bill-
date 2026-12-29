package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import java.util.Calendar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.util.RailwayFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IsoDatePickerField(
    value: String,
    onDateSelected: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    testTag: String
) {
    var showPicker by remember { mutableStateOf(false) }
    val displayText = remember(value) {
        if (value.length == 10) RailwayFormatters.formatDocxDate(value) else value
    }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = displayText,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            singleLine = true,
            trailingIcon = {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = "Select Date"
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        // Transparent overlay so tapping anywhere on the read-only field opens the Material 3 DatePicker
        Box(
            modifier = Modifier
                .matchParentSize()
                .minimumInteractiveComponentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { showPicker = true }
                .testTag(testTag)
        )
    }

    if (showPicker) {
        val initialMillis = remember(value) {
            RailwayFormatters.isoToUtcMillis(value) ?: System.currentTimeMillis()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        if (picked != null) {
                            onDateSelected(RailwayFormatters.utcMillisToIso(picked))
                        }
                        showPicker = false
                    },
                    modifier = Modifier.testTag("${testTag}_confirm")
                ) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            onDateSelected(RailwayFormatters.currentIsoDate())
                            showPicker = false
                        },
                        modifier = Modifier.testTag("${testTag}_today")
                    ) {
                        Text("Today")
                    }
                    TextButton(onClick = { showPicker = false }) {
                        Text("Cancel")
                    }
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun MonthYearPickerDialog(
    activeMonth: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val parts = activeMonth.split("-")
    val initialYear = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val initialMonth = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12) ?: 12

    var selectedYear by remember(activeMonth) { mutableIntStateOf(initialYear) }
    var selectedMonth by remember(activeMonth) { mutableIntStateOf(initialMonth) }

    val shortMonths = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text("Select Billing Month", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (selectedYear > 2020) selectedYear-- },
                        modifier = Modifier.testTag("month_picker_prev_year")
                    ) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Year")
                    }
                    Text(
                        text = selectedYear.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    IconButton(
                        onClick = { if (selectedYear < 2035) selectedYear++ },
                        modifier = Modifier.testTag("month_picker_next_year")
                    ) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Next Year")
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (col in 0 until 3) {
                                val mIndex = row * 3 + col + 1
                                FilterChip(
                                    selected = selectedMonth == mIndex,
                                    onClick = { selectedMonth = mIndex },
                                    label = {
                                        Text(
                                            text = shortMonths[mIndex - 1],
                                            modifier = Modifier.padding(horizontal = 2.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("month_picker_m$mIndex")
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm("%04d-%02d".format(selectedYear, selectedMonth))
                    onDismiss()
                },
                modifier = Modifier.testTag("month_picker_confirm")
            ) {
                Text("Select", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RailwayTimePickerField(
    value: String,
    onTimeSelected: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    testTag: String
) {
    var showPicker by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text("HH:MM") },
            singleLine = true,
            trailingIcon = {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = "Select Time"
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .minimumInteractiveComponentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { showPicker = true }
                .testTag(testTag)
        )
    }

    if (showPicker) {
        val (initHour, initMin) = remember(value) {
            val parts = value.trim().split(":")
            val h = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it in 0..23 }
            val m = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..59 }
            if (h != null && m != null) {
                h to m
            } else {
                val cal = Calendar.getInstance()
                cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
            }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = initHour,
            initialMinute = initMin,
            is24Hour = true
        )

        var useKeyboardInput by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showPicker = false },
            shape = RoundedCornerShape(24.dp),
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select Time (24-Hr Railway)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { useKeyboardInput = !useKeyboardInput },
                        modifier = Modifier.testTag("${testTag}_toggle_input_mode")
                    ) {
                        Icon(
                            imageVector = if (useKeyboardInput) Icons.Filled.Schedule else Icons.Filled.Keyboard,
                            contentDescription = if (useKeyboardInput) "Switch to clock dial" else "Switch to keyboard input"
                        )
                    }
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    if (useKeyboardInput) {
                        TimeInput(state = timePickerState)
                    } else {
                        TimePicker(state = timePickerState)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onTimeSelected("%02d:%02d".format(timePickerState.hour, timePickerState.minute))
                        showPicker = false
                    },
                    modifier = Modifier.testTag("${testTag}_confirm")
                ) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    if (value.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                onTimeSelected("")
                                showPicker = false
                            },
                            modifier = Modifier.testTag("${testTag}_clear")
                        ) {
                            Text("Clear")
                        }
                    }
                    TextButton(onClick = { showPicker = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}
