package com.example.ui.screens

import android.annotation.SuppressLint
import android.os.Build
import android.util.Log
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.BreakdownEntry
import com.example.model.ConvEntry
import com.example.model.TaEntry
import com.example.model.UserProfileDoc
import com.example.ui.PreviewType
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.theme.railPalette
import com.example.util.BillPhotoAiScanner
import com.example.util.Ga31PrintHelper
import com.example.util.RailwayFormatters
import com.example.util.ScannedBillResult
import com.example.util.ScannedBillType

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PrintPreviewScreen(
    previewType: PreviewType,
    profile: UserProfileDoc,
    activeMonth: String,
    taList: List<TaEntry>,
    bdList: List<BreakdownEntry>,
    convList: List<ConvEntry>,
    scannedPhotoPath: String,
    scannedBillPreview: ScannedBillResult? = null,
    useScannedHeader: Boolean = true,
    onChangeMonth: (String) -> Unit,
    onSelectPreviewType: (PreviewType) -> Unit
) {
    val context = LocalContext.current
    var showMonthPicker by remember { mutableStateOf(false) }
    var showFormattedScan by remember(scannedBillPreview) { mutableStateOf(scannedBillPreview != null) }

    val monthTa = remember(taList, activeMonth) {
        taList.filter { it.month.ifBlank { it.date.take(7) } == activeMonth }
    }
    val monthBd = remember(bdList, activeMonth) {
        bdList.filter { it.month.ifBlank { it.date.take(7) } == activeMonth }
    }
    val monthConv = remember(convList, activeMonth) {
        convList.filter { it.month.ifBlank { it.date.take(7) } == activeMonth }
    }

    val otherMonthsWithEntries = remember(previewType, taList, convList, activeMonth) {
        val rawMonths = when (previewType) {
            PreviewType.TA -> taList.map { it.month.ifBlank { it.date.take(7) } }
            PreviewType.CONV -> convList.map { it.month.ifBlank { it.date.take(7) } }
            PreviewType.SCAN -> emptyList()
        }
        rawMonths.filter { it.length == 7 && it != activeMonth }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.key }
            .take(3)
    }

    var htmlContent by remember { mutableStateOf<String?>(null) }
    var isPreparingHtml by remember { mutableStateOf(true) }
    var webViewGeneration by remember { mutableIntStateOf(0) }

    val isShowingFormattedScan = previewType == PreviewType.SCAN && showFormattedScan && scannedBillPreview != null
    val effectivePortrait = (previewType == PreviewType.CONV) ||
        (isShowingFormattedScan && scannedBillPreview?.billType == ScannedBillType.CONV)

    LaunchedEffect(
        previewType,
        profile,
        activeMonth,
        monthTa,
        monthBd,
        monthConv,
        scannedPhotoPath,
        scannedBillPreview,
        showFormattedScan,
        useScannedHeader
    ) {
        isPreparingHtml = true
        val dispatcher = if (previewType == PreviewType.SCAN && !isShowingFormattedScan) {
            Dispatchers.IO
        } else {
            Dispatchers.Default
        }
        val builtHtml = withContext(dispatcher) {
            when (previewType) {
                PreviewType.TA -> Ga31PrintHelper.buildGa31TaHtml(profile, activeMonth, monthTa, monthBd)
                PreviewType.CONV -> Ga31PrintHelper.buildConveyanceHtml(profile, activeMonth, monthConv)
                PreviewType.SCAN -> {
                    val converted = scannedBillPreview
                    if (showFormattedScan && converted != null) {
                        val effectiveProfile = if (useScannedHeader) {
                            BillPhotoAiScanner.mergeProfileWithHeader(profile, converted.header)
                        } else {
                            profile
                        }
                        if (converted.billType == ScannedBillType.CONV) {
                            Ga31PrintHelper.buildConveyanceHtml(
                                profile = effectiveProfile,
                                month = converted.month,
                                convList = converted.convEntries
                            )
                        } else {
                            Ga31PrintHelper.buildGa31TaHtml(
                                profile = effectiveProfile,
                                month = converted.month,
                                taList = converted.taEntries,
                                bdList = emptyList()
                            )
                        }
                    } else {
                        Ga31PrintHelper.buildScannedPhotoHtml(profile, activeMonth, scannedPhotoPath)
                    }
                }
            }
        }
        htmlContent = builtHtml
        isPreparingHtml = false
    }

    val jobName = when (previewType) {
        PreviewType.TA -> "GA31_TA_${activeMonth}"
        PreviewType.CONV -> "Conveyance_Bill_${activeMonth}"
        PreviewType.SCAN -> if (isShowingFormattedScan) {
            val converted = scannedBillPreview!!
            if (converted.billType == ScannedBillType.CONV) "Scanned_Conveyance_${converted.month}"
            else "Scanned_GA31_TA_${converted.month}"
        } else {
            "Scanned_Sheet_${activeMonth}"
        }
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            activeMonth = activeMonth,
            onDismiss = { showMonthPicker = false },
            onConfirm = { picked -> onChangeMonth(picked) }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Month Switcher + Live Row Count Strip
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showMonthPicker = true }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("preview_month_picker_trigger")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        val displayMonth = if (isShowingFormattedScan) scannedBillPreview!!.month else activeMonth
                        Text(
                            text = RailwayFormatters.formatMonthName(displayMonth),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val countLabel = when (previewType) {
                            PreviewType.TA -> "${monthTa.size} TA Movements • ${monthBd.size} Breakdown"
                            PreviewType.CONV -> "${monthConv.size} Conveyance Entries"
                            PreviewType.SCAN -> if (isShowingFormattedScan) {
                                val converted = scannedBillPreview!!
                                if (converted.billType == ScannedBillType.CONV) {
                                    "Scanned अनुषंगिक • ${converted.totalCount} Entries (Portrait)"
                                } else {
                                    "Scanned GA 31 TA • ${converted.totalCount} Rows (Landscape)"
                                }
                            } else {
                                "Scanned Sheet"
                            }
                        }
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onChangeMonth(shiftYearMonth(activeMonth, -1)) },
                        modifier = Modifier.testTag("preview_prev_month_button")
                    ) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Month")
                    }
                    IconButton(
                        onClick = { onChangeMonth(shiftYearMonth(activeMonth, 1)) },
                        modifier = Modifier.testTag("preview_next_month_button")
                    ) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Next Month")
                    }
                }
            }
        }

        val showOtherMonthsBanner = (previewType == PreviewType.TA && monthTa.isEmpty() && monthBd.isEmpty() && otherMonthsWithEntries.isNotEmpty()) ||
            (previewType == PreviewType.CONV && monthConv.isEmpty() && otherMonthsWithEntries.isNotEmpty())
        if (showOtherMonthsBanner) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Entries found in another month (tap to view):",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        otherMonthsWithEntries.forEach { (mKey, count) ->
                            FilterChip(
                                selected = false,
                                onClick = { onChangeMonth(mKey) },
                                label = { Text("${RailwayFormatters.formatMonthName(mKey)} ($count)") },
                                modifier = Modifier.testTag("preview_jump_month_$mKey")
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = previewType == PreviewType.TA,
                onClick = { onSelectPreviewType(PreviewType.TA) },
                label = { Text("TA (GA 31)") },
                modifier = Modifier.testTag("preview_tab_ta")
            )
            FilterChip(
                selected = previewType == PreviewType.CONV,
                onClick = { onSelectPreviewType(PreviewType.CONV) },
                label = { Text("अनुषंगिक") },
                modifier = Modifier.testTag("preview_tab_conv")
            )
            FilterChip(
                selected = previewType == PreviewType.SCAN,
                onClick = { onSelectPreviewType(PreviewType.SCAN) },
                label = { Text("Scan") },
                modifier = Modifier.testTag("preview_tab_scan")
            )
        }

        if (previewType == PreviewType.SCAN && scannedBillPreview != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = showFormattedScan,
                    onClick = { showFormattedScan = true },
                    label = {
                        Text(
                            if (scannedBillPreview.billType == ScannedBillType.CONV) "App Format (Conv)"
                            else "App Format (GA 31)"
                        )
                    },
                    modifier = Modifier.testTag("scan_preview_mode_formatted")
                )
                FilterChip(
                    selected = !showFormattedScan,
                    onClick = { showFormattedScan = false },
                    label = { Text("Raw Photo") },
                    modifier = Modifier.testTag("scan_preview_mode_photo")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val readyHtml = htmlContent
            Button(
                onClick = {
                    readyHtml?.let {
                        Ga31PrintHelper.printHtmlWithWebView(
                            context = context,
                            jobName = jobName,
                            htmlContent = it,
                            portrait = effectivePortrait
                        )
                    }
                },
                enabled = readyHtml != null && !isPreparingHtml,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.railPalette.brandPrimary,
                    contentColor = MaterialTheme.railPalette.onBrand
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("print_save_pdf_button")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Print / Save PDF", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    readyHtml?.let {
                        Ga31PrintHelper.shareFileContent(
                            context = context,
                            fileName = "$jobName.html",
                            content = it,
                            mimeType = "text/html",
                            chooserTitle = "Share / Save $jobName"
                        )
                    }
                },
                enabled = readyHtml != null && !isPreparingHtml,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("share_html_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = "Share Bill HTML", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share")
            }
        }

        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val readyHtml = htmlContent
            if (readyHtml == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    key(webViewGeneration) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    setBackgroundColor(android.graphics.Color.WHITE)
                                    settings.javaScriptEnabled = false
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean = true

                                        override fun onRenderProcessGone(
                                            view: WebView?,
                                            detail: RenderProcessGoneDetail?
                                        ): Boolean {
                                            val crashed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                detail?.didCrash() ?: false
                                            } else {
                                                false
                                            }
                                            Log.w("PrintPreviewScreen", "WebView renderer gone (crashed=$crashed), recreating preview")
                                            view?.tag = null
                                            webViewGeneration++
                                            return true
                                        }
                                    }
                                }
                            },
                            update = { webView ->
                                if ((webView.tag as? String) != readyHtml) {
                                    webView.tag = readyHtml
                                    webView.post {
                                        if (webView.isAttachedToWindow && (webView.tag as? String) == readyHtml) {
                                            webView.loadDataWithBaseURL(
                                                "https://railway.local/",
                                                readyHtml,
                                                "text/html",
                                                "UTF-8",
                                                null
                                            )
                                        }
                                    }
                                }
                            },
                            onRelease = { webView ->
                                webView.tag = null
                                webView.stopLoading()
                                webView.onPause()
                                webView.webViewClient = WebViewClient()
                                (webView.parent as? ViewGroup)?.removeView(webView)
                                webView.destroy()
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("ga31_preview_webview")
                        )
                    }
                    if (isPreparingHtml) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                        )
                    }
                }
            }
        }
    }
}
