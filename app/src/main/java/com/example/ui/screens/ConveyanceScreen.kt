package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.ConvEntry
import com.example.model.DepotList
import com.example.model.DepotRoute
import com.example.model.UserProfileDoc
import com.example.ui.components.IsoDatePickerField
import com.example.ui.theme.railPalette
import com.example.util.Ga31PrintHelper
import com.example.util.RailwayFormatters
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConveyanceScreen(
    profile: UserProfileDoc,
    activeMonth: String,
    convList: List<ConvEntry>,
    depotLists: List<DepotList>,
    depotChartPaths: Map<String, String>,
    onChangeShift: (String) -> Unit,
    onChangeDepot: (String) -> Unit,
    onAddConv: (ConvEntry) -> Unit,
    onDeleteConv: (String) -> Unit,
    onCreateDepot: (String, String) -> Unit,
    onAddRouteToDepot: (DepotList, DepotRoute) -> Unit,
    onBulkImportRoutes: (DepotList, String) -> Unit,
    onRemoveRoute: (DepotList, Int) -> Unit,
    onDeleteDepot: (String) -> Unit,
    onSetDepotPhoto: (String, String) -> Unit,
    onOpenConvPrint: () -> Unit,
    onValidationError: (String) -> Unit
) {
    val activeDepot = depotLists.firstOrNull { it.id == profile.activeDepotId } ?: depotLists.firstOrNull()
    val monthConv = convList.filter { it.month == activeMonth }
    val convTotal = monthConv.sumOf { it.amount * if (it.includeReturn) 2 else 1 }

    val defaultDate = remember(activeMonth) {
        val today = RailwayFormatters.currentIsoDate()
        if (today.startsWith(activeMonth)) today else "$activeMonth-01"
    }

    var depotExpanded by remember { mutableStateOf(false) }
    var routeExpanded by remember { mutableStateOf(false) }
    var modeExpanded by remember { mutableStateOf(false) }
    var showRateManager by remember { mutableStateOf(false) }
    var showAttachedPhoto by remember { mutableStateOf(false) }

    var cDate by remember(activeMonth) { mutableStateOf(defaultDate) }
    var cMode by remember { mutableStateOf("Bus") }
    var cFrom by remember(activeDepot?.baseFrom) { mutableStateOf(activeDepot?.baseFrom ?: "NSZ") }
    var cTo by remember { mutableStateOf("") }
    var cKm by remember { mutableStateOf("") }
    var cAmt by remember { mutableStateOf("") }
    var cPurpose by remember { mutableStateOf("OHE कार्य हेतु") }
    var cIncludeReturn by remember { mutableStateOf(true) }
    var selectedRouteLabel by remember { mutableStateOf("-- Choose Station Route (Optional) --") }

    val chartPath = activeDepot?.let { depotChartPaths[it.id] }.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "अनुषंगिक बिल (Conveyance)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = { showRateManager = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.railPalette.brandPrimary,
                            contentColor = MaterialTheme.railPalette.onBrand
                        ),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("open_rate_manager_button")
                    ) {
                        Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("Rate List", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Depot Selector + Day/Night Shift Box
                Surface(
                    color = Color(0xFFECFDF5),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = depotExpanded,
                                onExpandedChange = { depotExpanded = !depotExpanded },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = activeDepot?.title ?: "NSZ Rate List",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Depot Rate List") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = depotExpanded) },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = depotExpanded,
                                    onDismissRequest = { depotExpanded = false }
                                ) {
                                    depotLists.forEach { d ->
                                        DropdownMenuItem(
                                            text = { Text("${d.title} (${d.routes.size} routes)") },
                                            onClick = {
                                                depotExpanded = false
                                                onChangeDepot(d.id)
                                                cFrom = d.baseFrom
                                                selectedRouteLabel = "-- Choose Station Route (Optional) --"
                                            }
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilterChip(
                                    selected = profile.fareShift == "DAY",
                                    onClick = { onChangeShift("DAY") },
                                    label = { Text("Day", style = MaterialTheme.typography.labelSmall) }
                                )
                                FilterChip(
                                    selected = profile.fareShift == "NIGHT",
                                    onClick = { onChangeShift("NIGHT") },
                                    label = { Text("Night", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        // Route Quick-Select Dropdown
                        ExposedDropdownMenuBox(
                            expanded = routeExpanded,
                            onExpandedChange = { routeExpanded = !routeExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedRouteLabel,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Quick Station Route (${profile.fareShift})") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = routeExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("conv_route_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = routeExpanded,
                                onDismissRequest = { routeExpanded = false }
                            ) {
                                activeDepot?.routes.orEmpty().forEach { route ->
                                    val fare = if (profile.fareShift == "NIGHT") route.night else route.day
                                    DropdownMenuItem(
                                        text = { Text("${route.from} → ${route.to} (${route.km} KM | ₹$fare)") },
                                        onClick = {
                                            routeExpanded = false
                                            selectedRouteLabel = "${route.from} → ${route.to} (₹$fare)"
                                            cFrom = route.from
                                            cTo = route.to
                                            cKm = route.km.toString()
                                            cAmt = fare.toString()
                                        }
                                    )
                                }
                            }
                        }

                        if (chartPath.isNotBlank() && File(chartPath).exists()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("🖼️ Rate Chart Photo Saved", style = MaterialTheme.typography.labelSmall, color = Color(0xFF065F46))
                                TextButton(onClick = { showAttachedPhoto = !showAttachedPhoto }) {
                                    Text(if (showAttachedPhoto) "Hide Photo" else "Show Photo")
                                }
                            }
                            if (showAttachedPhoto) {
                                AsyncImage(
                                    model = File(chartPath),
                                    contentDescription = "Depot Rate Chart Photo",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 220.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                    }
                }

                // Conveyance Entry Fields
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IsoDatePickerField(
                        value = cDate,
                        onDateSelected = { cDate = it },
                        label = "Date *",
                        modifier = Modifier.weight(1.1f),
                        testTag = "conv_date_input"
                    )
                    ExposedDropdownMenuBox(
                        expanded = modeExpanded,
                        onExpandedChange = { modeExpanded = !modeExpanded },
                        modifier = Modifier.weight(0.9f)
                    ) {
                        OutlinedTextField(
                            value = cMode,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Mode") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modeExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = modeExpanded,
                            onDismissRequest = { modeExpanded = false }
                        ) {
                            listOf("Bus", "Auto / Taxi", "Own Bike").forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m) },
                                    onClick = { cMode = m; modeExpanded = false }
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cFrom,
                        onValueChange = { cFrom = it.uppercase() },
                        label = { Text("From *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("conv_from_input")
                    )
                    OutlinedTextField(
                        value = cTo,
                        onValueChange = { cTo = it.uppercase() },
                        label = { Text("To *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("conv_to_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cKm,
                        onValueChange = { cKm = it },
                        label = { Text("One-Way KM *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("conv_km_input")
                    )
                    OutlinedTextField(
                        value = cAmt,
                        onValueChange = { cAmt = it },
                        label = { Text("One-Way Fare (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("conv_fare_input")
                    )
                }

                OutlinedTextField(
                    value = cPurpose,
                    onValueChange = { cPurpose = it },
                    label = { Text("यात्रा का उद्देश्य (Purpose)") },
                    modifier = Modifier.fillMaxWidth().testTag("conv_purpose_input")
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = cIncludeReturn,
                        onCheckedChange = { cIncludeReturn = it },
                        modifier = Modifier.testTag("conv_return_checkbox")
                    )
                    Text(
                        text = "Include Return Row (— वापसी —) automatically",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Button(
                    onClick = {
                        val fare = cAmt.toDoubleOrNull() ?: 0.0
                        if (cDate.length != 10 || cFrom.isBlank() || cTo.isBlank() || fare <= 0) {
                            onValidationError("Date, From, To, and Fare are required!")
                            return@Button
                        }
                        onAddConv(
                            ConvEntry(
                                month = cDate.take(7),
                                date = cDate.trim(),
                                fromStn = cFrom.trim().uppercase(),
                                toStn = cTo.trim().uppercase(),
                                mode = cMode,
                                km = cKm.trim(),
                                amount = fare,
                                purpose = cPurpose.trim().ifBlank { "OHE कार्य हेतु" },
                                includeReturn = cIncludeReturn
                            )
                        )
                        cTo = ""
                        cKm = ""
                        cAmt = ""
                        selectedRouteLabel = "-- Choose Station Route (Optional) --"
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.railPalette.brandPrimary,
                        contentColor = MaterialTheme.railPalette.onBrand
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("add_conv_entry_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(" Add Conveyance Entry", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Saved Conveyance Entries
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
                    Text("Entries (${monthConv.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = onOpenConvPrint,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("print_conv_bill_button")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text("Print अनुषंगिक")
                    }
                }

                if (monthConv.isEmpty()) {
                    Text(
                        text = "No conveyance entries added for $activeMonth yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    monthConv.forEach { x ->
                        val tripTotal = (x.amount * if (x.includeReturn) 2 else 1).roundToInt()
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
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
                                        text = "${x.date} • ${x.fromStn} ↔ ${x.toStn} (${x.km} KM)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(0xFF065F46)
                                    )
                                    Text(
                                        text = "${x.purpose} • ${if (x.includeReturn) "Out + वापसी" else "One-Way"} (₹$tripTotal)",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                IconButton(onClick = { onDeleteConv(x.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete Conveyance", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                Surface(
                    color = Color(0xFFECFDF5),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("योग (Grand Total)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF065F46))
                        Text("₹${"%.2f".format(convTotal)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color(0xFF065F46))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showRateManager && activeDepot != null) {
        RateListManagerSheet(
            depotLists = depotLists,
            activeDepot = activeDepot,
            chartPath = chartPath,
            onDismiss = { showRateManager = false },
            onSwitchDepot = onChangeDepot,
            onCreateDepot = onCreateDepot,
            onDeleteDepot = onDeleteDepot,
            onAddRoute = onAddRouteToDepot,
            onBulkImport = onBulkImportRoutes,
            onRemoveRoute = onRemoveRoute,
            onSetDepotPhoto = onSetDepotPhoto,
            onValidationError = onValidationError
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RateListManagerSheet(
    depotLists: List<DepotList>,
    activeDepot: DepotList,
    chartPath: String,
    onDismiss: () -> Unit,
    onSwitchDepot: (String) -> Unit,
    onCreateDepot: (String, String) -> Unit,
    onDeleteDepot: (String) -> Unit,
    onAddRoute: (DepotList, DepotRoute) -> Unit,
    onBulkImport: (DepotList, String) -> Unit,
    onRemoveRoute: (DepotList, Int) -> Unit,
    onSetDepotPhoto: (String, String) -> Unit,
    onValidationError: (String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Manual, 1: Bulk, 2: Photo
    var showNewDepotForm by remember { mutableStateOf(false) }
    var newDepotTitle by remember { mutableStateOf("") }
    var newDepotBase by remember { mutableStateOf("") }

    var mFrom by remember(activeDepot.id) { mutableStateOf(activeDepot.baseFrom) }
    var mTo by remember { mutableStateOf("") }
    var mKm by remember { mutableStateOf("") }
    var mDay by remember { mutableStateOf("") }
    var mNight by remember { mutableStateOf("") }
    var bulkText by remember { mutableStateOf("") }

    val chartPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            Ga31PrintHelper.copyUriToInternalFile(context, uri, "rate_chart")?.let { path ->
                onSetDepotPhoto(activeDepot.id, path)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Depot / Station Rate List Manager", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showNewDepotForm = !showNewDepotForm }) {
                    Text("+ New Depot List")
                }
                if (activeDepot.id != "NSZ_DEFAULT") {
                    OutlinedButton(onClick = { onDeleteDepot(activeDepot.id) }) {
                        Text("Delete List", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                depotLists.forEach { d ->
                    FilterChip(
                        selected = d.id == activeDepot.id,
                        onClick = { onSwitchDepot(d.id) },
                        label = { Text(d.baseFrom, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            if (showNewDepotForm) {
                Surface(color = Color(0xFFF0FDF4), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newDepotTitle,
                            onValueChange = { newDepotTitle = it },
                            label = { Text("List Name (e.g. ODG TRD Rate)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newDepotBase,
                            onValueChange = { newDepotBase = it.uppercase() },
                            label = { Text("Base Stn (e.g. ODG)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (newDepotTitle.isBlank()) {
                                    onValidationError("Enter Depot List name!")
                                } else {
                                    onCreateDepot(newDepotTitle, newDepotBase)
                                    newDepotTitle = ""
                                    newDepotBase = ""
                                    showNewDepotForm = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Create Empty Rate List")
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selectedTab == 0, onClick = { selectedTab = 0 }, label = { Text("1-by-1") })
                FilterChip(selected = selectedTab == 1, onClick = { selectedTab = 1 }, label = { Text("Bulk Text") })
                FilterChip(selected = selectedTab == 2, onClick = { selectedTab = 2 }, label = { Text("Chart Photo") })
            }

            when (selectedTab) {
                0 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = mFrom, onValueChange = { mFrom = it.uppercase() }, label = { Text("From *") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = mTo, onValueChange = { mTo = it.uppercase() }, label = { Text("To *") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = mKm, onValueChange = { mKm = it }, label = { Text("KM") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = mDay, onValueChange = { mDay = it }, label = { Text("Day ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = mNight, onValueChange = { mNight = it }, label = { Text("Night ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = {
                            val dayVal = mDay.toIntOrNull() ?: 0
                            if (mTo.isBlank() || dayVal <= 0) {
                                onValidationError("To Station and Day Fare are required!")
                                return@Button
                            }
                            onAddRoute(
                                activeDepot,
                                DepotRoute(
                                    from = mFrom.ifBlank { activeDepot.baseFrom },
                                    to = mTo.trim().uppercase(),
                                    km = mKm.toIntOrNull() ?: 0,
                                    day = dayVal,
                                    night = mNight.toIntOrNull() ?: dayVal
                                )
                            )
                            mTo = ""
                            mKm = ""
                            mDay = ""
                            mNight = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Add Station to This List")
                    }
                }

                1 -> {
                    Text("Har line me likhein: To Station, KM, Day Fare, Night Fare", style = MaterialTheme.typography.labelSmall)
                    OutlinedTextField(
                        value = bulkText,
                        onValueChange = { bulkText = it },
                        placeholder = { Text("CHQ STN, 22, 70, 90\nBKA STN, 12, 50, 60") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onBulkImport(activeDepot, bulkText)
                            bulkText = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Import All Lines into List")
                    }
                }

                else -> {
                    Button(
                        onClick = {
                            chartPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text("Pick Rate Chart Photo")
                    }
                    if (chartPath.isNotBlank() && File(chartPath).exists()) {
                        AsyncImage(
                            model = File(chartPath),
                            contentDescription = "Rate Chart",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Fit
                        )
                        OutlinedButton(onClick = { onSetDepotPhoto(activeDepot.id, "") }) {
                            Text("Remove Photo", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            Text("Stations (${activeDepot.routes.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            activeDepot.routes.forEachIndexed { idx, r ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${r.from} → ${r.to} (${r.km} KM)", style = MaterialTheme.typography.labelLarge)
                            Text("Day ₹${r.day} | Night ₹${r.night}", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { onRemoveRoute(activeDepot, idx) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove route", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
