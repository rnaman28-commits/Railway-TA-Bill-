package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.ActivityLog
import com.example.model.BillUnitSummary
import com.example.model.BreakdownEntry
import com.example.model.ConvEntry
import com.example.model.DiaryEntry
import com.example.model.PayLevelOption
import com.example.model.TaEntry
import com.example.model.UserProfileDoc
import com.example.ui.components.ThemeSelectorContent
import com.example.ui.theme.AppDarkMode
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.BentoMint
import com.example.ui.theme.railPalette
import com.example.util.Ga31PrintHelper
import com.example.util.RailwayFormatters
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profile: UserProfileDoc,
    localPhotoPath: String,
    userEmail: String?,
    userDisplayName: String?,
    activeMonth: String,
    isAdminUser: Boolean,
    billUnitSummaries: List<BillUnitSummary>,
    onSaveProfile: (UserProfileDoc) -> Unit,
    onResetProfile: () -> Unit,
    onSetLocalPhoto: (String) -> Unit,
    onSignOut: () -> Unit,
    onSwitchAccount: () -> Unit
) {
    val context = LocalContext.current
    var isEditing by remember(profile.name, profile.empid) {
        mutableStateOf(profile.name.isBlank() && profile.empid.isBlank())
    }
    var showResetConfirm by remember { mutableStateOf(false) }

    var name by remember(profile) { mutableStateOf(profile.name) }
    var nameHindi by remember(profile) { mutableStateOf(profile.nameHindi) }
    var desig by remember(profile) { mutableStateOf(profile.desig) }
    var empid by remember(profile) { mutableStateOf(profile.empid) }
    var selectedLevel by remember(profile) { mutableStateOf(PayLevelOption.fromKey(profile.payLevel)) }
    var rateText by remember(profile) { mutableStateOf(profile.rate.toString()) }
    var basic by remember(profile) { mutableStateOf(profile.basic) }
    var payScale by remember(profile) { mutableStateOf(profile.payScale) }
    var branch by remember(profile) { mutableStateOf(profile.branch) }
    var hq by remember(profile) { mutableStateOf(profile.hq) }
    var division by remember(profile) { mutableStateOf(profile.division) }
    var billUnit by remember(profile) { mutableStateOf(profile.billUnit) }
    var levelDropdownExpanded by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val saved = Ga31PrintHelper.copyUriToInternalFile(context, uri, "profile")
            if (saved != null) onSetLocalPhoto(saved)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Connected Google Account Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = BentoMint,
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.CloudDone, contentDescription = "Cloud Synced", tint = Color(0xFF047857))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Google Account Connected",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = userEmail ?: "Firestore Cloud Sync Active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSwitchAccount,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("switch_account_button")
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = "Switch Gmail", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Switch Gmail")
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        // Clean Profile Summary Card
        val palette = MaterialTheme.railPalette
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = palette.brandPrimary)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("profile_photo_picker"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (localPhotoPath.isNotBlank() && File(localPhotoPath).exists()) {
                            AsyncImage(
                                model = File(localPhotoPath),
                                contentDescription = "Employee Profile Photo",
                                modifier = Modifier.matchParentSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = "Pick Profile Photo",
                                tint = palette.brandAccent,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.name.ifBlank { "Employee Profile Not Set" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        if (profile.nameHindi.isNotBlank()) {
                            Text(
                                text = profile.nameHindi,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.brandAccent
                            )
                        }
                        Text(
                            text = "${profile.desig.ifBlank { "Designation" }} • PF: ${profile.empid.ifBlank { "—" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFBFDBFE)
                        )
                        Text(
                            text = "${PayLevelOption.fromKey(profile.payLevel).label} (₹${profile.rate}/day) • HQ: ${profile.hq.ifBlank { "—" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE2E8F0)
                        )
                        Text(
                            text = "Bill Unit: ${profile.billUnit.ifBlank { "Not Set (e.g. 3603-241)" }} • Div: ${profile.division.ifBlank { "—" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.brandAccent
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { isEditing = !isEditing },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.brandAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toggle_edit_profile_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isEditing) "Hide Form" else "Edit Profile")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("change_profile_photo_button")
                    ) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Photo")
                    }
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("new_clear_profile_button")
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        if (isEditing) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Employee Details (GA 31 & Conveyance Header)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Employee Name (English)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )
                    OutlinedTextField(
                        value = nameHindi,
                        onValueChange = { nameHindi = it },
                        label = { Text("नाम (हिंदी में - Optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_hindi_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = desig,
                            onValueChange = { desig = it },
                            label = { Text("Designation") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_desig_input")
                        )
                        OutlinedTextField(
                            value = empid,
                            onValueChange = { empid = it },
                            label = { Text("PF / HRMS No.") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_pf_input")
                        )
                    }

                    ExposedDropdownMenuBox(
                        expanded = levelDropdownExpanded,
                        onExpandedChange = { levelDropdownExpanded = !levelDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = "${selectedLevel.label} (₹${rateText}/day)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("7th CPC Pay Level & Daily TA Rate") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = levelDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("profile_pay_level_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = levelDropdownExpanded,
                            onDismissRequest = { levelDropdownExpanded = false }
                        ) {
                            PayLevelOption.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(if (opt == PayLevelOption.CUSTOM) "Custom Rate" else "${opt.label} — ₹${opt.dailyRate}/day") },
                                    onClick = {
                                        selectedLevel = opt
                                        if (opt != PayLevelOption.CUSTOM) {
                                            rateText = opt.dailyRate.toString()
                                        }
                                        levelDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = {
                                rateText = it.filter { ch -> ch.isDigit() }
                                selectedLevel = PayLevelOption.detectFromRate(rateText.toIntOrNull() ?: 0)
                            },
                            label = { Text("Daily TA Rate (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_rate_input")
                        )
                        OutlinedTextField(
                            value = basic,
                            onValueChange = { basic = it },
                            label = { Text("Basic Pay (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_basic_input")
                        )
                    }

                    OutlinedTextField(
                        value = payScale,
                        onValueChange = { payScale = it },
                        label = { Text("Pay Scale / Grade Pay (for Conveyance Bill)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_payscale_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = branch,
                            onValueChange = { branch = it },
                            label = { Text("Branch (e.g. TRD)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_branch_input")
                        )
                        OutlinedTextField(
                            value = hq,
                            onValueChange = { hq = it },
                            label = { Text("HQ / Office") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_hq_input")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = division,
                            onValueChange = { division = it },
                            label = { Text("Division (e.g. BHOPAL)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_division_input")
                        )
                        OutlinedTextField(
                            value = billUnit,
                            onValueChange = { billUnit = it.uppercase().replace(" ", "") },
                            label = { Text("Bill Unit No. (3603-241)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_bill_unit_input")
                        )
                    }
                    Text(
                        text = "Tip: Enter your Depot Bill Unit Number (e.g., Bhopal Depot: 3603-241) so depot-wise TA users can be counted accurately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            val parsedRate = (rateText.toIntOrNull() ?: 625).coerceIn(1, 50000)
                            onSaveProfile(
                                profile.copy(
                                    name = name.trim(),
                                    nameHindi = nameHindi.trim(),
                                    desig = desig.trim(),
                                    empid = empid.trim(),
                                    payLevel = selectedLevel.key,
                                    rate = parsedRate,
                                    basic = basic.trim(),
                                    payScale = payScale.trim(),
                                    branch = branch.trim().ifBlank { "TRD" },
                                    hq = hq.trim(),
                                    division = division.trim(),
                                    billUnit = billUnit.trim().uppercase().replace(" ", "")
                                )
                            )
                            isEditing = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.railPalette.brandPrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_profile_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Profile & Sync", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Depot / Bill Unit TA Users Counter Card
        if (isAdminUser || profile.billUnit.isNotBlank()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bill_unit_analytics_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val totalStaff = billUnitSummaries.sumOf { it.totalUsers }
                    val totalTaActive = billUnitSummaries.sumOf { it.activeTaUsers }
                    Text(
                        text = if (isAdminUser) {
                            "Depot-Wise TA Users (Bill Unit Report)"
                        } else {
                            "Depot Bill Unit: ${profile.billUnit}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isAdminUser) {
                            "Active Depots: ${billUnitSummaries.size} • Total Staff: $totalStaff • Filling TA ($activeMonth): $totalTaActive"
                        } else {
                            val myDepot = billUnitSummaries.firstOrNull()
                            "Staff on App: ${myDepot?.totalUsers ?: 1} • Filling TA ($activeMonth): ${myDepot?.activeTaUsers ?: 0}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (billUnitSummaries.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isAdminUser) {
                                    "No staff have saved a Bill Unit Number yet. Save your own Bill Unit (e.g. 3603-241) above to start tracking."
                                } else {
                                    "Save your Bill Unit Number above to sync with your depot."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        billUnitSummaries.forEach { summary ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Bill Unit ${summary.billUnit}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val meta = listOf(summary.divisionSummary, summary.hqSummary)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • ")
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${summary.activeTaUsers} TA ($activeMonth)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF047857)
                                        )
                                        Text(
                                            text = "${summary.totalUsers} Registered",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Clear Profile Details?") },
            text = { Text("This resets employee details in your profile so you can enter fresh information. Your TA and Conveyance entries stay untouched.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetProfile()
                        isEditing = true
                    },
                    modifier = Modifier.testTag("confirm_clear_profile_button")
                ) {
                    Text("Clear Profile", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun HistorySummaryScreen(
    activeMonth: String,
    taList: List<TaEntry>,
    bdList: List<BreakdownEntry>,
    convList: List<ConvEntry>,
    diaryList: List<DiaryEntry>,
    logs: List<ActivityLog>,
    onSelectMonthAndGoHome: (String) -> Unit,
    onClearLogs: (List<ActivityLog>) -> Unit
) {
    val currentYear = remember(activeMonth) { activeMonth.take(4).ifBlank { "2026" } }
    val availableYears = remember(taList, bdList, convList, currentYear) {
        ((taList.map { it.month.take(4) } +
            bdList.map { it.month.take(4) } +
            convList.map { it.month.take(4) } +
            listOf("2025", "2026", "2027", currentYear))
            .filter { it.length == 4 }
            .distinct()
            .sorted())
    }
    var selectedYear by remember(currentYear) { mutableStateOf(currentYear) }

    val yearTa = taList.filter { it.month.startsWith(selectedYear) }.sumOf { it.amount } +
        bdList.filter { it.month.startsWith(selectedYear) }.sumOf { it.amount }
    val yearConv = convList.filter { it.month.startsWith(selectedYear) }
        .sumOf { it.amount * if (it.includeReturn) 2 else 1 }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            availableYears.forEach { yr ->
                FilterChip(
                    selected = selectedYear == yr,
                    onClick = { selectedYear = yr },
                    label = { Text(yr) },
                    modifier = Modifier.testTag("year_chip_$yr")
                )
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.railPalette.brandPrimary)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Year $selectedYear Overview",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.railPalette.brandAccent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Total TA + Breakdown: ₹${yearTa.roundToInt()}/-",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Conveyance: ₹${yearConv.roundToInt()}/-  •  Total Diary Notes: ${diaryList.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFBFDBFE)
                )
            }
        }

        Text(
            text = "Monthly Breakdown (Tap to open month)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        (1..12).forEach { m ->
            val ym = "%s-%02d".format(selectedYear, m)
            val mTa = taList.filter { it.month == ym }
            val mBd = bdList.filter { it.month == ym }
            val mConv = convList.filter { it.month == ym }
            val taSum = mTa.sumOf { it.amount } + mBd.sumOf { it.amount }
            val convSum = mConv.sumOf { it.amount * if (it.includeReturn) 2 else 1 }
            val isActive = ym == activeMonth

            Surface(
                color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .minimumInteractiveComponentSize()
                    .clickable { onSelectMonthAndGoHome(ym) }
                    .testTag("summary_month_$ym")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = RailwayFormatters.formatMonthName(ym),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${mTa.size + mBd.size} TA/BD • ${mConv.size} Conv",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "₹${(taSum + convSum).roundToInt()}/-",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Activity Log",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (logs.isNotEmpty()) {
                        TextButton(
                            onClick = { onClearLogs(logs) },
                            modifier = Modifier.testTag("clear_logs_button")
                        ) {
                            Text("Clear Log")
                        }
                    }
                }
                if (logs.isEmpty()) {
                    Text(
                        text = "No recent actions logged yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    logs.forEach { log ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = log.text,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = log.timeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    activeMonth: String,
    appPinEnabled: Boolean,
    railCalcEnabled: Boolean,
    selectedThemePreset: AppThemePreset,
    selectedDarkMode: AppDarkMode,
    selectedBackgroundStyle: com.example.ui.theme.AppBackgroundStyle = com.example.ui.theme.AppBackgroundStyle.PLAIN,
    onSelectThemePreset: (AppThemePreset) -> Unit,
    onSelectDarkMode: (AppDarkMode) -> Unit,
    onSelectBackgroundStyle: (com.example.ui.theme.AppBackgroundStyle) -> Unit = {},
    onToggleRailCalc: (Boolean) -> Unit,
    onSetPin: (String) -> Unit,
    onExportJsonBackup: () -> String,
    onImportJsonBackup: (String) -> Unit,
    onClearMonthData: (String) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showClearMonthConfirm by remember { mutableStateOf(false) }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!text.isNullOrBlank()) {
                onImportJsonBackup(text)
            } else {
                onToast("Could not read selected backup file")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "App Theme, Background & Dark Mode",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                ThemeSelectorContent(
                    selectedPreset = selectedThemePreset,
                    selectedDarkMode = selectedDarkMode,
                    selectedBackgroundStyle = selectedBackgroundStyle,
                    onSelectPreset = onSelectThemePreset,
                    onSelectDarkMode = onSelectDarkMode,
                    onSelectBackgroundStyle = onSelectBackgroundStyle
                )
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Filled.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RailCalc & Claim Pro (Add-on)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (railCalcEnabled) {
                            "Shown on Home screen. Turn OFF anytime to hide it without changing old app data."
                        } else {
                            "Currently hidden from Home. Turn ON anytime to use it."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = railCalcEnabled,
                    onCheckedChange = onToggleRailCalc,
                    modifier = Modifier.testTag("settings_railcalc_switch")
                )
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (appPinEnabled) "App PIN Lock (Enabled)" else "4-Digit App PIN Lock",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 4) newPin = it.filter { ch -> ch.isDigit() } },
                        label = { Text("4-Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_new_pin_input")
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 4) confirmPin = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_confirm_pin_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (newPin.length != 4) {
                                onToast("Please enter a 4-digit numeric PIN")
                                return@Button
                            }
                            if (newPin != confirmPin) {
                                onToast("PIN confirmation does not match")
                                return@Button
                            }
                            onSetPin(newPin)
                            newPin = ""
                            confirmPin = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.railPalette.brandPrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_pin_button")
                    ) {
                        Text(if (appPinEnabled) "Update PIN" else "Enable PIN")
                    }
                    if (appPinEnabled) {
                        OutlinedButton(
                            onClick = { onSetPin("") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("disable_pin_button")
                        ) {
                            Text("Disable PIN")
                        }
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Backup & Restore (JSON / Google Drive)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Export all your TA journeys, Breakdowns, Conveyance bills, Diary notes, and Custom Depot Lists to a JSON file, or restore a saved backup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val json = onExportJsonBackup()
                            Ga31PrintHelper.shareFileContent(
                                context = context,
                                fileName = "railway_ta_backup_${RailwayFormatters.currentIsoDate()}.json",
                                content = json,
                                mimeType = "application/json",
                                chooserTitle = "Save / Share Railway TA Backup"
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.railPalette.brandPrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_backup_button")
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("import_backup_button")
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import JSON")
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Danger Zone (${RailwayFormatters.formatMonthName(activeMonth)})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Remove all TA, Breakdown, and Conveyance entries for $activeMonth only.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(
                    onClick = { showClearMonthConfirm = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("clear_month_data_button")
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear Month Data", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showClearMonthConfirm) {
        AlertDialog(
            onDismissRequest = { showClearMonthConfirm = false },
            title = { Text("Clear $activeMonth Entries?") },
            text = { Text("This deletes all TA, Breakdown, and Conveyance entries for $activeMonth from your cloud journal.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearMonthConfirm = false
                        onClearMonthData(activeMonth)
                    },
                    modifier = Modifier.testTag("confirm_clear_month_button")
                ) {
                    Text("Delete Month", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearMonthConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
