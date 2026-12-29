package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.railPalette
import com.example.util.RailwayFormatters
import com.example.util.ScannedBillResult
import com.example.util.ScannedBillType
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannedBillReviewCard(
    result: ScannedBillResult,
    onPreviewFormatted: (selectedTa: Set<Int>, selectedConv: Set<Int>, useScannedHeader: Boolean) -> Unit,
    onImportToMyBills: (selectedTa: Set<Int>, selectedConv: Set<Int>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTa by remember(result) {
        mutableStateOf(result.taEntries.indices.toSet())
    }
    var selectedConv by remember(result) {
        mutableStateOf(result.convEntries.indices.toSet())
    }
    val hasHeader = result.header.hasAnyField()
    var useScannedHeader by remember(result) {
        mutableStateOf(hasHeader)
    }

    val isConv = result.billType == ScannedBillType.CONV
    val totalAvailable = result.totalCount
    val selectedCount = if (isConv) selectedConv.size else selectedTa.size
    val selectedTotal = if (isConv) {
        result.convEntries.filterIndexed { i, _ -> i in selectedConv }
            .sumOf { if (it.includeReturn) it.amount * 2.0 else it.amount }
    } else {
        result.taEntries.filterIndexed { i, _ -> i in selectedTa }
            .sumOf { it.amount }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scanned_bill_review_card")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Converted Bill Ready",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_scanned_review_button")
                ) {
                    Text("Close")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isConv) "अनुषंगिक (A4 Portrait)" else "GA 31 TA (A4 Landscape)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = RailwayFormatters.formatMonthName(result.month),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "$selectedCount/$totalAvailable rows • ₹${formatCompactRupees(selectedTotal)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (hasHeader) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val headerParts = listOfNotNull(
                            result.header.name.takeIf { it.isNotBlank() },
                            result.header.hq.takeIf { it.isNotBlank() }?.let { "HQ: $it" },
                            result.header.empid.takeIf { it.isNotBlank() }?.let { "PF: $it" },
                            result.header.rate?.takeIf { it > 0 }?.let { "Rate: ₹$it" }
                        )
                        if (headerParts.isNotEmpty()) {
                            Text(
                                text = "Detected Header: ${headerParts.joinToString(" • ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = useScannedHeader,
                                onClick = { useScannedHeader = true },
                                label = { Text("Bill Header") },
                                modifier = Modifier.testTag("scan_header_from_bill")
                            )
                            FilterChip(
                                selected = !useScannedHeader,
                                onClick = { useScannedHeader = false },
                                label = { Text("My Profile Header") },
                                modifier = Modifier.testTag("scan_header_from_profile")
                            )
                        }
                    }
                }
            }

            if (result.notes.isNotBlank()) {
                Text(
                    text = "Note: ${result.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Check extracted rows:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(
                    onClick = {
                        if (isConv) {
                            selectedConv = if (selectedConv.size == result.convEntries.size) emptySet()
                            else result.convEntries.indices.toSet()
                        } else {
                            selectedTa = if (selectedTa.size == result.taEntries.size) emptySet()
                            else result.taEntries.indices.toSet()
                        }
                    },
                    modifier = Modifier.testTag("scan_toggle_select_all")
                ) {
                    Text(if (selectedCount == totalAvailable) "Unselect All" else "Select All")
                }
            }

            HorizontalDivider()

            if (isConv) {
                result.convEntries.forEachIndexed { idx, entry ->
                    val checked = idx in selectedConv
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedConv = if (checked) selectedConv - idx else selectedConv + idx
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selectedConv = if (isChecked) selectedConv + idx else selectedConv - idx
                            }
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 10.dp, end = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${RailwayFormatters.formatDocxDate(entry.date)} • ${entry.fromStn} → ${entry.toStn}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                val rowTotal = if (entry.includeReturn) entry.amount * 2.0 else entry.amount
                                Text(
                                    text = "₹${formatCompactRupees(rowTotal)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val returnTag = if (entry.includeReturn) " • ↩ वापसी" else " • One-way"
                            val kmTag = if (entry.km.isNotBlank()) " • ${entry.km} km" else ""
                            Text(
                                text = "${entry.mode}$kmTag$returnTag • ${entry.purpose}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                result.taEntries.forEachIndexed { idx, entry ->
                    val checked = idx in selectedTa
                    val legs = entry.resolvedLegs()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedTa = if (checked) selectedTa - idx else selectedTa + idx
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selectedTa = if (isChecked) selectedTa + idx else selectedTa - idx
                            }
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 10.dp, end = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${RailwayFormatters.formatDocxDate(entry.date)} • ${entry.percent}%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "₹${formatCompactRupees(entry.amount)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val legSummary = legs.joinToString("  |  ") { leg ->
                                val tr = leg.train.ifBlank { "-" }
                                val time = listOf(leg.dep, leg.arr).filter { it.isNotBlank() }.joinToString("-")
                                val route = "${leg.from.ifBlank { "-" }}→${leg.to.ifBlank { "-" }}"
                                if (time.isNotBlank()) "$tr ($time) $route" else "$tr $route"
                            }
                            Text(
                                text = legSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = entry.purpose + if (entry.col11.isNotBlank() || entry.col12.isNotBlank()) " [Col11/12]" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = { onPreviewFormatted(selectedTa, selectedConv, useScannedHeader) },
                enabled = selectedCount > 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.railPalette.brandPrimary,
                    contentColor = MaterialTheme.railPalette.onBrand
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("preview_scanned_app_format_button")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isConv) "Print / PDF (Conveyance Format)" else "Print / PDF (GA 31 App Format)",
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = { onImportToMyBills(selectedTa, selectedConv) },
                enabled = selectedCount > 0,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("import_scanned_entries_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isConv) "Save to My Conveyance Bill ($selectedCount)" else "Save to My TA Bill ($selectedCount)",
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Tip: Preview checks formatting without changing your saved bills. Tap Save only if you want to add them.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatCompactRupees(value: Double): String {
    val rounded = (value * 100.0).roundToInt() / 100.0
    return if (rounded % 1.0 == 0.0) {
        rounded.roundToInt().toString()
    } else {
        "%.2f".format(rounded)
    }
}
