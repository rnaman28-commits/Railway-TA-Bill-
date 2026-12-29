package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BreakdownEntry
import com.example.model.PayLevelOption
import com.example.model.TaEntry
import com.example.model.TaJourneyLeg
import com.example.model.UserProfileDoc
import com.example.model.sortedChronologically
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.components.RailwayTimePickerField
import com.example.ui.theme.railPalette
import com.example.ui.theme.TaThemeBlue
import com.example.ui.theme.TaThemeBlueDark
import com.example.ui.theme.TaThemeBlueDarkBg
import com.example.ui.theme.TaThemeBlueSoft
import com.example.ui.theme.TaThemeRed
import com.example.ui.theme.TaThemeRedDark
import com.example.ui.theme.TaThemeRedDarkBg
import com.example.ui.theme.TaThemeRedSoft
import com.example.ui.theme.TaThemeYellow
import com.example.ui.theme.TaThemeYellowDarkBg
import com.example.ui.theme.TaThemeYellowSoft
import com.example.ui.theme.TaThemeYellowText
import com.example.util.RailwayFormatters
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaAndBreakdownScreen(
    profile: UserProfileDoc,
    activeMonth: String,
    taList: List<TaEntry>,
    bdList: List<BreakdownEntry>,
    onChangeMonth: (String) -> Unit,
    onChangePayLevel: (PayLevelOption, Int?) -> Unit,
    onAddTa: (TaEntry, (Boolean) -> Unit) -> Unit,
    onUpdateTa: (TaEntry, (Boolean) -> Unit) -> Unit,
    onDeleteTa: (String) -> Unit,
    onAddBreakdown: (BreakdownEntry) -> Unit,
    onDeleteBreakdown: (String) -> Unit,
    onOpenPrintPreview: () -> Unit,
    onValidationError: (String) -> Unit
) {
    val monthTa = remember(taList, activeMonth) {
        taList.filter { it.month.ifBlank { it.date.take(7) } == activeMonth }.sortedChronologically()
    }
    val monthBd = remember(bdList, activeMonth) {
        bdList.filter { it.month.ifBlank { it.date.take(7) } == activeMonth }.sortedChronologically()
    }
    val otherTaMonths = remember(taList, activeMonth) {
        taList.map { it.month.ifBlank { it.date.take(7) } }
            .filter { it.length == 7 && it != activeMonth }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.key }
            .take(3)
    }
    var showMonthPicker by remember { mutableStateOf(false) }
    val currentLevel = PayLevelOption.fromKey(profile.payLevel)

    var levelExpanded by remember { mutableStateOf(false) }
    var customRateText by remember(profile.rate) { mutableStateOf(profile.rate.toString()) }

    val defaultDate = remember(activeMonth) {
        val today = RailwayFormatters.currentIsoDate()
        if (today.startsWith(activeMonth)) today else "$activeMonth-01"
    }

    // TA Journey Form State
    var taDate by remember(activeMonth) { mutableStateOf(defaultDate) }
    var taKm by remember { mutableStateOf("") }
    var taSlab by remember { mutableDoubleStateOf(0.7) }
    var isSlabManuallyTicked by remember { mutableStateOf(false) }
    var oneWayOnly by remember { mutableStateOf(false) }
    var taPurpose by remember { mutableStateOf("") }
    var outTrain by remember { mutableStateOf("") }
    var outDep by remember { mutableStateOf("") }
    var outArr by remember { mutableStateOf("") }
    var outFrom by remember { mutableStateOf("") }
    var outTo by remember { mutableStateOf("") }
    var extraLegs by remember { mutableStateOf(emptyList<TaJourneyLeg>()) }
    var retTrain by remember { mutableStateOf("") }
    var retDep by remember { mutableStateOf("") }
    var retArr by remember { mutableStateOf("") }
    var retFrom by remember { mutableStateOf("") }
    var retTo by remember { mutableStateOf("") }
    var taCol11 by remember { mutableStateOf("") }
    var taCol12 by remember { mutableStateOf("") }
    var showCol1112 by remember { mutableStateOf(false) }
    var editingTaEntry by remember { mutableStateOf<TaEntry?>(null) }
    var isSavingTa by remember { mutableStateOf(false) }
    var taFormError by remember { mutableStateOf<String?>(null) }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    fun clearTaForm(keepFrom: Boolean = true) {
        taKm = ""
        taPurpose = ""
        outTrain = ""
        outDep = ""
        outArr = ""
        if (!keepFrom) outFrom = ""
        outTo = ""
        extraLegs = emptyList()
        retTrain = ""
        retDep = ""
        retArr = ""
        retFrom = ""
        retTo = ""
        taCol11 = ""
        taCol12 = ""
        showCol1112 = false
        editingTaEntry = null
        isSlabManuallyTicked = false
        oneWayOnly = false
        taFormError = null
    }

    // Breakdown Form State
    var bdDate by remember(activeMonth) { mutableStateOf(defaultDate) }
    var bdTime by remember { mutableStateOf("") }
    var bdVehicle by remember { mutableStateOf("") }
    var bdPlace by remember { mutableStateOf("") }
    var bdPurpose by remember { mutableStateOf("") }

    val kmNumeric = taKm.toDoubleOrNull() ?: 0.0
    val showEightKmWarning = kmNumeric > 0.0 && kmNumeric <= 8.0

    val taSum = monthTa.sumOf { it.amount }
    val bdSum = monthBd.sumOf { it.amount }
    val combinedTotal = taSum + bdSum

    val isDark = isSystemInDarkTheme()
    val taCardBg = if (isDark) Color(0xFF101B2E) else Color(0xFFFFFDF2)
    val taHeaderBg = if (isDark) TaThemeYellowDarkBg else TaThemeYellowSoft
    val taHeaderTitleColor = if (isDark) TaThemeYellow else TaThemeBlueDark
    val outwardBoxBg = if (isDark) TaThemeBlueDarkBg else TaThemeBlueSoft
    val outwardTitleColor = if (isDark) Color(0xFF93C5FD) else TaThemeBlueDark
    val returnBoxBg = if (isDark) TaThemeRedDarkBg else TaThemeRedSoft
    val returnTitleColor = if (isDark) Color(0xFFFCA5A5) else TaThemeRedDark

    if (showMonthPicker) {
        MonthYearPickerDialog(
            activeMonth = activeMonth,
            onDismiss = { showMonthPicker = false },
            onConfirm = { picked -> onChangeMonth(picked) }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Active Billing Month Switcher Bar
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showMonthPicker = true }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("ta_month_picker_trigger")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Billing Month (Print GA 31)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = RailwayFormatters.formatMonthName(activeMonth),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onChangeMonth(shiftYearMonth(activeMonth, -1)) },
                        modifier = Modifier.testTag("ta_prev_month_button")
                    ) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Month")
                    }
                    IconButton(
                        onClick = { onChangeMonth(shiftYearMonth(activeMonth, 1)) },
                        modifier = Modifier.testTag("ta_next_month_button")
                    ) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Next Month")
                    }
                }
            }
        }

        // 1. Add TA Journey Card (Yellow, Blue & Red Theme)
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = taCardBg),
            border = BorderStroke(1.5.dp, TaThemeBlue.copy(alpha = 0.35f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight().background(TaThemeYellow))
                Box(modifier = Modifier.weight(1f).fillMaxHeight().background(TaThemeBlue))
                Box(modifier = Modifier.weight(1f).fillMaxHeight().background(TaThemeRed))
            }
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = taHeaderBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TaThemeYellow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(999.dp)).background(TaThemeYellow))
                                Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(999.dp)).background(TaThemeBlue))
                                Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(999.dp)).background(TaThemeRed))
                            }
                            Text(
                                text = if (editingTaEntry != null) "Edit TA Journey" else "Add TA Journey",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = taHeaderTitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (editingTaEntry != null) {
                            IconButton(
                                onClick = { clearTaForm(keepFrom = true) },
                                modifier = Modifier.testTag("ta_cancel_edit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel Edit",
                                    tint = TaThemeRed
                                )
                            }
                        }
                        Surface(
                            color = TaThemeRed,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${currentLevel.label} • ₹${profile.rate}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Pay Level Dropdown
                ExposedDropdownMenuBox(
                    expanded = levelExpanded,
                    onExpandedChange = { levelExpanded = !levelExpanded }
                ) {
                    OutlinedTextField(
                        value = "${currentLevel.label} (₹${profile.rate} / day)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pay Level / Daily Rate") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = levelExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("ta_pay_level_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = levelExpanded,
                        onDismissRequest = { levelExpanded = false }
                    ) {
                        PayLevelOption.entries.forEach { option ->
                            val txt = if (option == PayLevelOption.CUSTOM) {
                                "Custom Rate (Manual)"
                            } else {
                                "${option.label} (₹${option.dailyRate} / day)"
                            }
                            DropdownMenuItem(
                                text = { Text(txt) },
                                onClick = {
                                    levelExpanded = false
                                    onChangePayLevel(option, customRateText.toIntOrNull())
                                }
                            )
                        }
                    }
                }

                if (currentLevel == PayLevelOption.CUSTOM) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customRateText,
                            onValueChange = {
                                customRateText = it
                                it.toIntOrNull()?.let { r -> if (r > 0) onChangePayLevel(PayLevelOption.CUSTOM, r) }
                            },
                            label = { Text("Custom Daily Rate (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IsoDatePickerField(
                        value = taDate,
                        onDateSelected = {
                            taDate = it
                            taFormError = null
                        },
                        label = "Date *",
                        modifier = Modifier.weight(1.3f),
                        testTag = "ta_date_input"
                    )
                    OutlinedTextField(
                        value = taKm,
                        onValueChange = { taKm = it },
                        label = { Text("KM") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(0.7f)
                            .testTag("ta_km_input")
                    )
                }

                if (showEightKmWarning) {
                    Surface(
                        color = Color(0xFFFEF3C7),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFB45309))
                            Text(
                                text = "Railway Rule: TA is admissible only for journeys beyond 8 KM from headquarters.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF92400E)
                            )
                        }
                    }
                }

                // TA Slab Chips (All 4 slabs visible & self-tickable)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TA Slab (%) — Self Tick",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isSlabManuallyTicked && !oneWayOnly && outDep.isNotBlank() && retArr.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        isSlabManuallyTicked = false
                                        RailwayFormatters.autoCalcTaSlab(outDep, retArr)?.let { s -> taSlab = s }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("ta_slab_auto_reset")
                                ) {
                                    Text("Auto Time", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Surface(
                                color = if (taSlab == 0.0) TaThemeRedSoft else TaThemeYellowSoft,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (taSlab == 0.0) TaThemeRed.copy(alpha = 0.45f) else TaThemeYellow
                                )
                            ) {
                                Text(
                                    text = if (taSlab == 0.0) "NIL (₹0)" else "${(taSlab * 100).roundToInt()}% (₹${(profile.rate * taSlab).roundToInt()})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (taSlab == 0.0) TaThemeRedDark else TaThemeBlueDark,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Triple(1.0, "100% (>12h)", "ta_slab_100"),
                            Triple(0.7, "70% (6–12h)", "ta_slab_70"),
                            Triple(0.3, "30% (<6h)", "ta_slab_30"),
                            Triple(0.0, "NIL (0%)", "ta_slab_0")
                        ).forEach { (slabVal, label, tag) ->
                            val selected = taSlab == slabVal
                            val chipSelectedColor = if (slabVal == 0.0) TaThemeRed else TaThemeBlue
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    taSlab = slabVal
                                    isSlabManuallyTicked = true
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = chipSelectedColor,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = TaThemeYellow
                                ),
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                                        )
                                    }
                                } else null,
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag(tag)
                            )
                        }
                    }
                    if (taSlab == 0.0) {
                        Surface(
                            color = if (isDark) TaThemeRedDarkBg else TaThemeRedSoft,
                            border = BorderStroke(1.dp, TaThemeRed.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "NIL (0%) • Journey Only: Printed in GA 31 journal with ₹0 TA amount.",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDark) Color(0xFFFCA5A5) else TaThemeRedDark,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = taPurpose,
                    onValueChange = { taPurpose = it },
                    label = { Text("Object of Journey (यात्रा का उद्देश्य)") },
                    placeholder = { Text("OHE MAINTENANCE WORK") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ta_purpose_input")
                )

                // Outward Journey Box (Blue Theme)
                Surface(
                    color = outwardBoxBg,
                    border = BorderStroke(1.dp, TaThemeBlue.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (extraLegs.isEmpty()) "1. Outward Journey (जाने का विवरण)" else "1. Journey Leg 1 (पहला सफ़र)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = outwardTitleColor
                        )
                        ModePresetStrip(
                            selectedMode = outTrain,
                            onSelectMode = { outTrain = it }
                        )
                        OutlinedTextField(
                            value = outTrain,
                            onValueChange = { outTrain = it },
                            label = { Text("Train No. / Vehicle / Mode") },
                            placeholder = { Text("e.g. 12155 or VAHAN") },
                            textStyle = MaterialTheme.typography.bodyMedium,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ta_out_train_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RailwayTimePickerField(
                                value = outDep,
                                onTimeSelected = {
                                    outDep = it
                                    val endArr = if (!oneWayOnly && retArr.isNotBlank()) retArr else extraLegs.lastOrNull { l -> l.arr.isNotBlank() }?.arr.orEmpty()
                                    if (!isSlabManuallyTicked && endArr.isNotBlank()) {
                                        RailwayFormatters.autoCalcTaSlab(it, endArr)?.let { s -> taSlab = s }
                                    }
                                },
                                label = "Time Left",
                                modifier = Modifier.weight(1f),
                                testTag = "ta_out_dep_time"
                            )
                            RailwayTimePickerField(
                                value = outArr,
                                onTimeSelected = { outArr = it },
                                label = "Time Arrived",
                                modifier = Modifier.weight(1f),
                                testTag = "ta_out_arr_time"
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = outFrom,
                                onValueChange = {
                                    outFrom = it
                                    taFormError = null
                                },
                                label = { Text("From Stn *") },
                                placeholder = { Text("From Stn") },
                                textStyle = MaterialTheme.typography.bodyMedium,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ta_out_from_input")
                            )
                            OutlinedTextField(
                                value = outTo,
                                onValueChange = {
                                    outTo = it
                                    taFormError = null
                                },
                                label = { Text("To Stn *") },
                                textStyle = MaterialTheme.typography.bodyMedium,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ta_out_to_input")
                            )
                        }
                    }
                }

                // Intermediate / Extra Journey Legs (for 3+ journeys on a single date)
                extraLegs.forEachIndexed { idx, leg ->
                    val legNumber = idx + 2
                    val legBg = if (isDark) TaThemeYellowDarkBg else TaThemeYellowSoft.copy(alpha = 0.65f)
                    val legTitleColor = if (isDark) TaThemeYellow else TaThemeYellowText
                    Surface(
                        color = legBg,
                        border = BorderStroke(1.dp, TaThemeYellow),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$legNumber. Next Journey Leg (अगला सफ़र)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = legTitleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        extraLegs = extraLegs.toMutableList().also { list -> list.removeAt(idx) }
                                        taFormError = null
                                    },
                                    modifier = Modifier.testTag("ta_remove_leg_$idx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Remove leg",
                                        tint = TaThemeRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            ModePresetStrip(
                                selectedMode = leg.train,
                                onSelectMode = { mode ->
                                    extraLegs = extraLegs.toMutableList().also { list ->
                                        list[idx] = leg.copy(train = mode)
                                    }
                                }
                            )
                            OutlinedTextField(
                                value = leg.train,
                                onValueChange = { v ->
                                    extraLegs = extraLegs.toMutableList().also { list ->
                                        list[idx] = leg.copy(train = v)
                                    }
                                },
                                label = { Text("Train No. / Vehicle / Mode") },
                                placeholder = { Text("e.g. BY FOOT, BUS, VAHAN") },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ta_leg_train_$idx")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RailwayTimePickerField(
                                    value = leg.dep,
                                    onTimeSelected = { v ->
                                        extraLegs = extraLegs.toMutableList().also { list ->
                                            list[idx] = leg.copy(dep = v)
                                        }
                                    },
                                    label = "Time Left",
                                    modifier = Modifier.weight(1f),
                                    testTag = "ta_leg_dep_$idx"
                                )
                                RailwayTimePickerField(
                                    value = leg.arr,
                                    onTimeSelected = { v ->
                                        extraLegs = extraLegs.toMutableList().also { list ->
                                            list[idx] = leg.copy(arr = v)
                                        }
                                        if (!isSlabManuallyTicked && (oneWayOnly || retArr.isBlank())) {
                                            RailwayFormatters.autoCalcTaSlab(outDep, v)?.let { s -> taSlab = s }
                                        }
                                    },
                                    label = "Time Arrived",
                                    modifier = Modifier.weight(1f),
                                    testTag = "ta_leg_arr_$idx"
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = leg.from,
                                    onValueChange = { v ->
                                        extraLegs = extraLegs.toMutableList().also { list ->
                                            list[idx] = leg.copy(from = v)
                                        }
                                        taFormError = null
                                    },
                                    label = { Text("From Stn *") },
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ta_leg_from_$idx")
                                )
                                OutlinedTextField(
                                    value = leg.to,
                                    onValueChange = { v ->
                                        extraLegs = extraLegs.toMutableList().also { list ->
                                            list[idx] = leg.copy(to = v)
                                        }
                                        taFormError = null
                                    },
                                    label = { Text("To Stn *") },
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ta_leg_to_$idx")
                                )
                            }
                        }
                    }
                }

                if (extraLegs.size < 8) {
                    OutlinedButton(
                        onClick = {
                            val prevTo = extraLegs.lastOrNull()?.to?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
                                ?: outTo.trim().uppercase()
                            extraLegs = extraLegs + TaJourneyLeg(from = prevTo)
                        },
                        border = BorderStroke(1.dp, TaThemeBlue.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ta_add_extra_leg_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = TaThemeBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = " Add Next Leg / बीच का सफ़र जोड़ें (${extraLegs.size + 2})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) Color(0xFF93C5FD) else TaThemeBlueDark
                        )
                    }
                }

                val lastLegTo = extraLegs.lastOrNull { it.to.isNotBlank() }?.to?.trim()?.uppercase()
                    ?: outTo.trim().uppercase()
                val returnStepNumber = extraLegs.size + 2

                // Return Journey Box (Red Theme)
                Surface(
                    color = returnBoxBg,
                    border = BorderStroke(1.dp, TaThemeRed.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 6.dp)
                            ) {
                                Text(
                                    text = "$returnStepNumber. Return Journey",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = returnTitleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (oneWayOnly) {
                                        "Skipped (One-Way)"
                                    } else if (lastLegTo.isNotBlank() && outFrom.isNotBlank()) {
                                        "Auto: $lastLegTo → ${outFrom.trim().uppercase()}"
                                    } else {
                                        "Auto-swaps if blank"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(role = Role.Checkbox) { oneWayOnly = !oneWayOnly }
                                    .testTag("ta_one_way_toggle"),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (oneWayOnly) TaThemeRed else MaterialTheme.colorScheme.surface,
                                    border = if (oneWayOnly) null else BorderStroke(
                                        1.dp,
                                        TaThemeRed.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (oneWayOnly) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = TaThemeYellow,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        Text(
                                            text = "One-Way Only",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (oneWayOnly) Color.White else returnTitleColor,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                        if (oneWayOnly) {
                            Text(
                                text = "Only Journey (One-Way): Return Train, Time & Stations will print as — in GA 31.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            ModePresetStrip(
                                selectedMode = retTrain,
                                onSelectMode = { retTrain = it }
                            )
                            OutlinedTextField(
                                value = retTrain,
                                onValueChange = { retTrain = it },
                                label = { Text("Return Train / Vehicle / Mode") },
                                placeholder = { Text("e.g. BUS or Return Train") },
                                textStyle = MaterialTheme.typography.bodyMedium,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                RailwayTimePickerField(
                                    value = retDep,
                                    onTimeSelected = { retDep = it },
                                    label = "Time Left",
                                    modifier = Modifier.weight(1f),
                                    testTag = "ta_ret_dep_time"
                                )
                                RailwayTimePickerField(
                                    value = retArr,
                                    onTimeSelected = {
                                        retArr = it
                                        if (!isSlabManuallyTicked) {
                                            RailwayFormatters.autoCalcTaSlab(outDep, it)?.let { s -> taSlab = s }
                                        }
                                    },
                                    label = "Time Arrived",
                                    modifier = Modifier.weight(1f),
                                    testTag = "ta_ret_arr_time"
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = retFrom,
                                    onValueChange = { retFrom = it },
                                    label = { Text("From (${lastLegTo.ifBlank { "Auto" }})") },
                                    textStyle = MaterialTheme.typography.bodyMedium,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = retTo,
                                    onValueChange = { retTo = it },
                                    label = { Text("To (${outFrom.trim().uppercase().ifBlank { "Auto" }})") },
                                    textStyle = MaterialTheme.typography.bodyMedium,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Optional Columns 11 & 12 (Pass No. / Conveyance Distance / Schedule Ref)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = showCol1112 || taCol11.isNotBlank() || taCol12.isNotBlank(),
                        onClick = { showCol1112 = !showCol1112 },
                        label = {
                            Text(
                                text = if (showCol1112) "Hide Col 11 & 12 (Optional)" else "+ Col 11 & 12 (Optional • Pass No. / Ref)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        modifier = Modifier.testTag("ta_toggle_col11_12")
                    )
                    if (showCol1112) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Optional GA 31 Columns 11 & 12 (Pass No. / Conveyance / Item 20 Ref)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = taCol11,
                                        onValueChange = { taCol11 = it },
                                        label = { Text("Col 11 (Pass No. / Conv.)") },
                                        placeholder = { Text("Optional") },
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("ta_col11_input")
                                    )
                                    OutlinedTextField(
                                        value = taCol12,
                                        onValueChange = { taCol12 = it },
                                        label = { Text("Col 12 (Pass / Item 20)") },
                                        placeholder = { Text("Optional") },
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("ta_col12_input")
                                    )
                                }
                            }
                        }
                    }
                }

                taFormError?.let { errMsg ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ta_form_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = errMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Button(
                    enabled = !isSavingTa,
                    onClick = {
                        if (isSavingTa) return@Button
                        val f = outFrom.trim().uppercase()
                        val t = outTo.trim().uppercase()
                        if (taDate.length != 10 || f.isBlank() || t.isBlank()) {
                            val msg = "Date, From station, and To station are required!"
                            taFormError = msg
                            onValidationError(msg)
                            return@Button
                        }
                        val cleanExtra = extraLegs.map { leg ->
                            TaJourneyLeg(
                                train = leg.train.trim().uppercase(),
                                dep = leg.dep.trim(),
                                arr = leg.arr.trim(),
                                from = leg.from.trim().uppercase(),
                                to = leg.to.trim().uppercase()
                            )
                        }
                        if (cleanExtra.any { it.from.isBlank() || it.to.isBlank() }) {
                            val msg = "Every added journey leg needs From and To stations (or delete unused leg)."
                            taFormError = msg
                            onValidationError(msg)
                            return@Button
                        }
                        taFormError = null
                        val outTrainClean = outTrain.trim().uppercase()
                        val lastTo = cleanExtra.lastOrNull()?.to ?: t
                        val retTrainClean = if (oneWayOnly) "" else retTrain.trim().uppercase().ifBlank { outTrainClean }
                        val retDepClean = if (oneWayOnly) "" else retDep.trim()
                        val retArrClean = if (oneWayOnly) "" else retArr.trim()
                        val retFromClean = if (oneWayOnly) "" else retFrom.trim().uppercase().ifBlank { lastTo }
                        val retToClean = if (oneWayOnly) "" else retTo.trim().uppercase().ifBlank { f }

                        val allLegs = buildList {
                            add(
                                TaJourneyLeg(
                                    train = outTrainClean,
                                    dep = outDep.trim(),
                                    arr = outArr.trim(),
                                    from = f,
                                    to = t
                                )
                            )
                            addAll(cleanExtra)
                            if (!oneWayOnly) {
                                add(
                                    TaJourneyLeg(
                                        train = retTrainClean,
                                        dep = retDepClean,
                                        arr = retArrClean,
                                        from = retFromClean,
                                        to = retToClean
                                    )
                                )
                            }
                        }

                        val safeRate = profile.rate.coerceAtLeast(1)
                        val editing = editingTaEntry
                        val entry = TaEntry(
                            id = editing?.id.orEmpty(),
                            userId = editing?.userId.orEmpty(),
                            month = taDate.trim().take(7),
                            date = taDate.trim(),
                            km = taKm.trim(),
                            slab = taSlab,
                            percent = (taSlab * 100).roundToInt(),
                            purpose = taPurpose.trim().uppercase(),
                            amount = safeRate * taSlab,
                            outTrain = outTrainClean,
                            outDep = outDep.trim(),
                            outArr = outArr.trim(),
                            outFrom = f,
                            outTo = t,
                            retTrain = retTrainClean,
                            retDep = retDepClean,
                            retArr = retArrClean,
                            retFrom = retFromClean,
                            retTo = retToClean,
                            legs = allLegs,
                            col11 = taCol11.trim().uppercase(),
                            col12 = taCol12.trim().uppercase()
                        )
                        isSavingTa = true
                        val saveCallback: (Boolean) -> Unit = { success ->
                            isSavingTa = false
                            if (success) {
                                clearTaForm(keepFrom = true)
                            } else {
                                taFormError = "Save nahi ho saka. Kripya internet / login check karke dobara try karein."
                            }
                        }
                        if (editing != null) {
                            onUpdateTa(entry, saveCallback)
                        } else {
                            onAddTa(entry, saveCallback)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TaThemeBlue,
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.5.dp, TaThemeYellow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("add_ta_entry_button")
                ) {
                    if (isSavingTa) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = TaThemeYellow
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (editingTaEntry != null) "Updating Journey..." else "Saving Journey...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = if (editingTaEntry != null) Icons.Filled.Edit else Icons.Filled.Add,
                            contentDescription = null,
                            tint = TaThemeYellow
                        )
                        val amtText = if (taSlab == 0.0) "NIL 0%" else "₹${(profile.rate.coerceAtLeast(1) * taSlab).roundToInt()}/-"
                        val saveBtnLabel = if (editingTaEntry != null) {
                            " Update TA Journey ($amtText)"
                        } else if (taSlab == 0.0) {
                            " Add Journey Entry (NIL 0%)"
                        } else {
                            " Add TA Journey Entry ($amtText)"
                        }
                        Text(saveBtnLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 2. Saved TA Journeys + Print CTA
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Journeys (${monthTa.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = onOpenPrintPreview,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("print_ta_journal_button")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text("Print GA 31", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (monthTa.isEmpty()) {
                    Text(
                        text = "No TA journeys recorded for ${RailwayFormatters.formatMonthName(activeMonth)} yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    if (otherTaMonths.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Saved entries found in other months (tap to open):",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                otherTaMonths.forEach { (mKey, count) ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onChangeMonth(mKey) },
                                        label = { Text("${RailwayFormatters.formatMonthName(mKey)} ($count)") },
                                        modifier = Modifier.testTag("ta_jump_month_$mKey")
                                    )
                                }
                            }
                        }
                    }
                } else {
                    monthTa.forEach { x ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val slabText = if (x.percent == 0) {
                                        "NIL (0% • Journey Only)"
                                    } else {
                                        "${x.percent}% (₹${"%.2f".format(x.amount)})"
                                    }
                                    val legs = x.resolvedLegs()
                                    val routeSummary = if (legs.size > 2) {
                                        legs.joinToString(" • ") {
                                            "${it.train.ifBlank { "TRAIN" }}: ${it.from}→${it.to}"
                                        }
                                    } else if (x.retTo.isNotBlank()) {
                                        val modeInfo = if (x.retTrain.isNotBlank() && x.retTrain != x.outTrain) {
                                            "${x.outTrain.ifBlank { "TRAIN" }} / ${x.retTrain}"
                                        } else {
                                            x.outTrain.ifBlank { "TRAIN" }
                                        }
                                        "${x.outFrom} → ${x.outTo} → ${x.retTo} ($modeInfo)"
                                    } else {
                                        "${x.outFrom} → ${x.outTo} (One-Way • ${x.outTrain.ifBlank { "TRAIN" }})"
                                    }
                                    val timeRange = buildList {
                                        val start = x.outDep.ifBlank { legs.firstOrNull { it.dep.isNotBlank() }?.dep.orEmpty() }
                                        val end = x.retArr.ifBlank {
                                            x.outArr.ifBlank { legs.lastOrNull { it.arr.isNotBlank() }?.arr.orEmpty() }
                                        }
                                        if (start.isNotBlank() && end.isNotBlank()) {
                                            add("$start – $end")
                                        } else if (start.isNotBlank()) {
                                            add("Dep $start")
                                        } else if (end.isNotBlank()) {
                                            add("Arr $end")
                                        }
                                    }.joinToString("")
                                    Text(
                                        text = "${RailwayFormatters.formatDocxDate(x.date)} • $slabText",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = routeSummary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (timeRange.isNotBlank()) {
                                        Text(
                                            text = "Time: $timeRange",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (x.col11.isNotBlank() || x.col12.isNotBlank()) {
                                        val noteParts = buildList {
                                            if (x.col11.isNotBlank()) add("Col 11: ${x.col11}")
                                            if (x.col12.isNotBlank()) add("Col 12: ${x.col12}")
                                        }.joinToString(" • ")
                                        Text(
                                            text = noteParts,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            editingTaEntry = x
                                            taDate = x.date
                                            taKm = x.km
                                            taSlab = x.slab
                                            isSlabManuallyTicked = true
                                            taPurpose = x.purpose
                                            val resolved = x.resolvedLegs()
                                            if (resolved.size > 2) {
                                                val first = resolved.first()
                                                val last = resolved.last()
                                                outTrain = first.train
                                                outDep = first.dep
                                                outArr = first.arr
                                                outFrom = first.from
                                                outTo = first.to
                                                extraLegs = resolved.subList(1, resolved.size - 1)
                                                retTrain = last.train
                                                retDep = last.dep
                                                retArr = last.arr
                                                retFrom = last.from
                                                retTo = last.to
                                                oneWayOnly = false
                                            } else {
                                                outTrain = x.outTrain
                                                outDep = x.outDep
                                                outArr = x.outArr
                                                outFrom = x.outFrom
                                                outTo = x.outTo
                                                extraLegs = emptyList()
                                                val hasReturn = x.retFrom.isNotBlank() || x.retTo.isNotBlank() ||
                                                    x.retTrain.isNotBlank() || x.retDep.isNotBlank() || x.retArr.isNotBlank()
                                                oneWayOnly = !hasReturn
                                                retTrain = x.retTrain
                                                retDep = x.retDep
                                                retArr = x.retArr
                                                retFrom = x.retFrom
                                                retTo = x.retTo
                                            }
                                            taCol11 = x.col11
                                            taCol12 = x.col12
                                            showCol1112 = x.col11.isNotBlank() || x.col12.isNotBlank()
                                            taFormError = null
                                            scope.launch { scrollState.animateScrollTo(0) }
                                        },
                                        modifier = Modifier.testTag("edit_ta_${x.id}")
                                    ) {
                                        Icon(
                                            Icons.Filled.Edit,
                                            contentDescription = "Edit TA entry",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (editingTaEntry?.id == x.id) clearTaForm(keepFrom = true)
                                            onDeleteTa(x.id)
                                        },
                                        modifier = Modifier.testTag("delete_ta_${x.id}")
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete TA entry", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.railPalette.summarySurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Grand Total (TA ${monthTa.size} + B/D ${monthBd.size} @ ₹${profile.rate})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.railPalette.summaryOnSurface
                            )
                            Text(
                                text = "₹${combinedTotal.roundToInt()}/-",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.railPalette.summaryOnSurface
                            )
                        }
                        Text(
                            text = RailwayFormatters.numberToIndianWords(combinedTotal),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 3. Breakdown Entry Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = Color(0xFFD97706))
                            Text("Breakdown Entry (100% TA)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "Same-date TA journey ke neeche GA 31 me auto place hoga",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(999.dp)) {
                        Text(
                            text = "${monthBd.size} Entries",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IsoDatePickerField(
                        value = bdDate,
                        onDateSelected = { bdDate = it },
                        label = "Date *",
                        modifier = Modifier.weight(1.2f),
                        testTag = "bd_date_input"
                    )
                    RailwayTimePickerField(
                        value = bdTime,
                        onTimeSelected = { bdTime = it },
                        label = "Time",
                        modifier = Modifier.weight(0.85f),
                        testTag = "bd_time_input"
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bdVehicle,
                        onValueChange = { bdVehicle = it.uppercase() },
                        label = { Text("Vehicle / T/W") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bdPlace,
                        onValueChange = { bdPlace = it.uppercase() },
                        label = { Text("Place / Mast *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bd_place_input")
                    )
                }
                OutlinedTextField(
                    value = bdPurpose,
                    onValueChange = { bdPurpose = it.uppercase() },
                    label = { Text("Purpose (उद्देश्य) *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bd_purpose_input")
                )

                Button(
                    onClick = {
                        if (bdDate.length != 10 || bdPlace.isBlank() || bdPurpose.isBlank()) {
                            onValidationError("Breakdown Date, Place, and Purpose are required!")
                            return@Button
                        }
                        onAddBreakdown(
                            BreakdownEntry(
                                month = bdDate.take(7),
                                date = bdDate.trim(),
                                time = bdTime.trim(),
                                vehicle = bdVehicle.trim().uppercase().ifBlank { "B/D" },
                                place = bdPlace.trim().uppercase(),
                                purpose = bdPurpose.trim().uppercase(),
                                amount = profile.rate.toDouble()
                            )
                        )
                        bdTime = ""
                        bdVehicle = ""
                        bdPlace = ""
                        bdPurpose = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("add_breakdown_button")
                ) {
                    Text("+ Add Breakdown Entry (₹${profile.rate}/-)", fontWeight = FontWeight.Bold)
                }

                monthBd.forEach { b ->
                    Surface(
                        color = Color(0xFFFFFBEB),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${RailwayFormatters.formatDocxDate(b.date)} • ${b.time.ifBlank { "—" }} • ₹${b.amount.roundToInt()}/-",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF92400E)
                                )
                                Text(
                                    text = "${b.vehicle} | ${b.place} — ${b.purpose}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            IconButton(onClick = { onDeleteBreakdown(b.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete Breakdown", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ModePresetStrip(
    selectedMode: String,
    onSelectMode: (String) -> Unit
) {
    val presets = listOf("VAHAN", "BY FOOT", "BUS", "BIKE", "T/W")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        presets.forEach { preset ->
            val selected = selectedMode.trim().equals(preset, ignoreCase = true)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onSelectMode(preset) },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) TaThemeBlue else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (selected) TaThemeBlue else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = preset,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

