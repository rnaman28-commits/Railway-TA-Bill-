package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.DiaryEntry
import com.example.model.DiaryTag
import com.example.model.TaEntry
import com.example.model.UserProfileDoc
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.ScannedBillReviewCard
import com.example.ui.theme.BentoAmber
import com.example.ui.theme.railPalette
import com.example.util.BillScanUiState
import com.example.util.Ga31PrintHelper
import com.example.util.RailwayFormatters
import com.example.util.ScannedBillResult
import com.example.util.ScannedBillType
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiaryScreen(
    diaryList: List<DiaryEntry>,
    onAddDiary: (DiaryEntry) -> Unit,
    onDeleteDiary: (String) -> Unit,
    onValidationError: (String) -> Unit
) {
    var date by remember { mutableStateOf(RailwayFormatters.currentIsoDate()) }
    var selectedTag by remember { mutableStateOf(DiaryTag.GENERAL) }
    var location by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    var searchQuery by remember { mutableStateOf("") }
    var filterTag by remember { mutableStateOf<DiaryTag?>(null) }

    val filtered = remember(diaryList, searchQuery, filterTag) {
        val q = searchQuery.trim().lowercase()
        diaryList.filter { item ->
            val tagOk = filterTag == null || item.tag == filterTag?.key
            val queryOk = q.isEmpty() ||
                item.date.lowercase().contains(q) ||
                item.location.lowercase().contains(q) ||
                item.note.lowercase().contains(q)
            tagOk && queryOk
        }.sortedByDescending { it.date }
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
                    text = "New Duty Diary Entry (ड्यूटी डायरी)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IsoDatePickerField(
                        value = date,
                        onDateSelected = { date = it },
                        label = "Date *",
                        modifier = Modifier.weight(1f),
                        testTag = "diary_date_input"
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Section / Location") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("diary_location_input")
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DiaryTag.entries.forEach { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = { selectedTag = tag },
                            label = { Text(tag.label) },
                            modifier = Modifier.testTag("diary_tag_${tag.key.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Duty / Work Note") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("diary_note_input")
                )

                Button(
                    onClick = {
                        if (date.isBlank() || note.isBlank()) {
                            onValidationError("Please enter both date and duty note.")
                            return@Button
                        }
                        onAddDiary(
                            DiaryEntry(
                                date = date.trim(),
                                tag = selectedTag.key,
                                location = location.trim(),
                                note = note.trim()
                            )
                        )
                        location = ""
                        note = ""
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.railPalette.brandPrimary,
                        contentColor = MaterialTheme.railPalette.onBrand
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("add_diary_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Duty Note", fontWeight = FontWeight.Bold)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saved Diary Notes (${filtered.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search by date, location, or keyword") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("clear_diary_search_button")
                            ) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear Search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("diary_search_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = filterTag == null,
                        onClick = { filterTag = null },
                        label = { Text("All") },
                        modifier = Modifier.testTag("diary_filter_all")
                    )
                    DiaryTag.entries.forEach { tag ->
                        FilterChip(
                            selected = filterTag == tag,
                            onClick = { filterTag = if (filterTag == tag) null else tag },
                            label = { Text(tag.key) },
                            modifier = Modifier.testTag("diary_filter_${tag.key.lowercase()}")
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    Text(
                        text = "No matching diary notes yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    filtered.forEach { item ->
                        val tag = DiaryTag.fromKey(item.tag)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = BentoAmber,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = tag.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF78350F),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = RailwayFormatters.formatDocxDate(item.date),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (item.location.isNotBlank()) {
                                        Text(
                                            text = "Location: ${item.location}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = item.note,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteDiary(item.id) },
                                    modifier = Modifier.testTag("delete_diary_${item.id}")
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Delete Diary Note",
                                        tint = MaterialTheme.colorScheme.error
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoScanScreen(
    profile: UserProfileDoc,
    activeMonth: String,
    scannedPhotoPath: String,
    billScanState: BillScanUiState,
    onSetScannedPhoto: (String) -> Unit,
    onScanBillPhoto: (String, ScannedBillType) -> Unit,
    onClearBillScan: () -> Unit,
    onOpenScannedBillPrint: (ScannedBillResult, Set<Int>, Set<Int>, Boolean) -> Unit,
    onImportScannedBill: (ScannedBillResult, Set<Int>, Set<Int>) -> Unit,
    onAddParsedTaEntry: (TaEntry) -> Unit,
    onOpenScanPrint: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var pendingCameraPath by remember { mutableStateOf("") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var quickPasteLines by remember { mutableStateOf("") }
    var selectedScanType by remember { mutableStateOf(ScannedBillType.AUTO) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = Ga31PrintHelper.copyUriToInternalFile(context, uri, "scan")
            if (savedPath != null) {
                onSetScannedPhoto(savedPath)
            } else {
                onToast("Could not load selected image")
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && pendingCameraPath.isNotBlank()) {
            onSetScannedPhoto(pendingCameraPath)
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Scan TA / Conveyance Bill → App Print",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Take a photo or pick from Gallery to convert any TA (GA 31) or Conveyance (अनुषंगिक) bill into the app's exact clean print format, or print the raw photo directly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ScannedBillType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedScanType == type,
                            onClick = { selectedScanType = type },
                            label = { Text(type.label) },
                            modifier = Modifier.testTag("scan_mode_${type.key.lowercase()}")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val (uri, path) = Ga31PrintHelper.createCameraImageUri(context)
                            pendingCameraUri = uri
                            pendingCameraPath = path
                            cameraLauncher.launch(uri)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.railPalette.brandPrimary,
                            contentColor = MaterialTheme.railPalette.onBrand
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("camera_scan_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Camera")
                    }
                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("gallery_scan_button")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery")
                    }
                }

                if (scannedPhotoPath.isNotBlank() && File(scannedPhotoPath).exists()) {
                    val isScanning = billScanState is BillScanUiState.Scanning
                    AsyncImage(
                        model = File(scannedPhotoPath),
                        contentDescription = "Scanned Railway Bill Sheet",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Button(
                        onClick = { onScanBillPhoto(scannedPhotoPath, selectedScanType) },
                        enabled = !isScanning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.railPalette.brandPrimary,
                            contentColor = MaterialTheme.railPalette.onBrand
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("scan_convert_ai_button")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                color = MaterialTheme.railPalette.onBrand,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = (billScanState as BillScanUiState.Scanning).message,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Scan & Convert to App Print",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenScanPrint,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("print_scanned_sheet_button")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Print Raw Photo")
                        }
                        OutlinedButton(
                            onClick = { onSetScannedPhoto("") },
                            enabled = !isScanning,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("clear_scanned_photo_button")
                        ) {
                            Text("Clear")
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No bill sheet photo selected yet. Capture a TA or Conveyance bill photo to convert it into the app's clean print format.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }
        }

        if (billScanState is BillScanUiState.Error) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scan_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = billScanState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (billScanState is BillScanUiState.Ready) {
            ScannedBillReviewCard(
                result = billScanState.result,
                onPreviewFormatted = { selectedTa, selectedConv, useHeader ->
                    onOpenScannedBillPrint(billScanState.result, selectedTa, selectedConv, useHeader)
                },
                onImportToMyBills = { selectedTa, selectedConv ->
                    onImportScannedBill(billScanState.result, selectedTa, selectedConv)
                },
                onDismiss = onClearBillScan
            )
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
                    text = "Quick TA Row Import (Comma Separated)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Paste OCR text or typed lines as: YYYY-MM-DD, From, To, OutTrain, Dep, Arr, Percent(70/30/100), Purpose",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = quickPasteLines,
                    onValueChange = { quickPasteLines = it },
                    label = { Text("Example: 2026-12-10, NSZ, BPL, 12155, 08:10, 17:45, 70, OHE WORK") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_import_ta_input")
                )
                Button(
                    onClick = {
                        val lines = quickPasteLines.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        var added = 0
                        lines.forEach { line ->
                            val parts = line.split(',').map { it.trim() }
                            if (parts.size >= 3) {
                                val dateStr = parts[0]
                                val fromStr = parts[1].uppercase()
                                val toStr = parts[2].uppercase()
                                val trainStr = parts.getOrElse(3) { "" }
                                val depStr = parts.getOrElse(4) { "" }
                                val arrStr = parts.getOrElse(5) { "" }
                                val pct = parts.getOrElse(6) { "70" }.filter { it.isDigit() }.toIntOrNull()
                                    ?.takeIf { it in listOf(0, 30, 70, 100) } ?: 70
                                val slab = pct / 100.0
                                val purposeStr = parts.getOrElse(7) { "OHE MAINTENANCE WORK" }
                                val monthStr = if (dateStr.length >= 7) dateStr.take(7) else activeMonth
                                onAddParsedTaEntry(
                                    TaEntry(
                                        month = monthStr,
                                        date = dateStr,
                                        km = "25",
                                        slab = slab,
                                        percent = pct,
                                        purpose = purposeStr,
                                        amount = profile.rate * slab,
                                        outTrain = trainStr,
                                        outDep = depStr,
                                        outArr = arrStr,
                                        outFrom = fromStr,
                                        outTo = toStr,
                                        retFrom = toStr,
                                        retTo = fromStr
                                    )
                                )
                                added++
                            }
                        }
                        if (added == 0) {
                            onToast("Enter valid comma-separated lines (at least Date, From, To)")
                        } else {
                            quickPasteLines = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.railPalette.brandPrimary,
                        contentColor = MaterialTheme.railPalette.onBrand
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("quick_import_ta_button")
                ) {
                    Text("Parse & Add to TA Bill")
                }
            }
        }
    }
}
