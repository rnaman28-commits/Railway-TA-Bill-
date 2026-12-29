package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DirectionsTransit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.BreakdownEntry
import com.example.model.ConvEntry
import com.example.model.DepotList
import com.example.model.DiaryEntry
import com.example.model.PayLevelOption
import com.example.model.TaEntry
import com.example.model.UserProfileDoc
import com.example.ui.AppScreen
import com.example.ui.PreviewType
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.theme.BentoAmber
import com.example.ui.theme.BentoBlue
import com.example.ui.theme.BentoCoral
import com.example.ui.theme.BentoCream
import com.example.ui.theme.BentoCyan
import com.example.ui.theme.BentoLavender
import com.example.ui.theme.BentoMint
import com.example.ui.theme.BentoPeach
import com.example.ui.theme.BentoSky
import com.example.ui.theme.BentoSlate
import com.example.ui.theme.BentoViolet
import com.example.ui.theme.railPalette
import com.example.util.RailwayFormatters
import kotlin.math.roundToInt

@Composable
fun HomeDashboardScreen(
    profile: UserProfileDoc,
    activeMonth: String,
    taList: List<TaEntry>,
    bdList: List<BreakdownEntry>,
    convList: List<ConvEntry>,
    diaryList: List<DiaryEntry>,
    activeDepot: DepotList?,
    hasScannedPhoto: Boolean,
    appPinEnabled: Boolean,
    railCalcEnabled: Boolean,
    userEmail: String?,
    onChangeMonth: (String) -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onOpenPreview: (PreviewType) -> Unit,
    onExportDriveBackup: () -> Unit
) {
    val monthTa = remember(taList, activeMonth) { taList.filter { it.month == activeMonth } }
    val monthBd = remember(bdList, activeMonth) { bdList.filter { it.month == activeMonth } }
    val monthConv = remember(convList, activeMonth) { convList.filter { it.month == activeMonth } }

    val taTotal = remember(monthTa, monthBd) {
        monthTa.sumOf { it.amount } + monthBd.sumOf { it.amount }
    }
    val convTotal = remember(monthConv) {
        monthConv.sumOf { it.amount * if (it.includeReturn) 2 else 1 }
    }
    val payLevel = PayLevelOption.fromKey(profile.payLevel)
    val palette = MaterialTheme.railPalette
    var showMonthPicker by remember { mutableStateOf(false) }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            activeMonth = activeMonth,
            onDismiss = { showMonthPicker = false },
            onConfirm = { pickedMonth -> onChangeMonth(pickedMonth) }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Month Selector Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showMonthPicker = true }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("select_month_label")
                ) {
                    Text(
                        text = "Selected Billing Month (Tap to change)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = RailwayFormatters.formatMonthName(activeMonth),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onChangeMonth(shiftYearMonth(activeMonth, -1)) },
                        modifier = Modifier.testTag("prev_month_button")
                    ) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Month")
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .minimumInteractiveComponentSize()
                            .clickable { showMonthPicker = true }
                            .testTag("select_month_pill")
                    ) {
                        Text(
                            text = activeMonth,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(
                        onClick = { onChangeMonth(shiftYearMonth(activeMonth, 1)) },
                        modifier = Modifier.testTag("next_month_button")
                    ) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Next Month")
                    }
                }
            }
        }

        // Visual Hero Card with Railway Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(22.dp))
                .clickable { onOpenPreview(PreviewType.TA) }
                .testTag("hero_banner_card")
        ) {
            AsyncImage(
                model = R.drawable.img_railway_hero_1797227809830,
                contentDescription = "Railway TA Express Banner",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                palette.brandPrimary.copy(alpha = 0.92f),
                                palette.brandMid.copy(alpha = 0.50f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "GA 31 • Monthly Claim",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.brandAccent
                    )
                    Text(
                        text = "₹${(taTotal + convTotal).roundToInt()}/-",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "TA ₹${taTotal.roundToInt()} • Conv ₹${convTotal.roundToInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE2E8F0)
                    )
                }
            }
        }

        // Top Asymmetric Bento Grid (Profile + TA Entry on left, Tall TA Print on right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoSmallTile(
                    title = "Profile",
                    subtitle = "${payLevel.label} • ₹${profile.rate}",
                    bgColor = BentoLavender,
                    icon = Icons.Filled.Badge,
                    iconTint = Color(0xFF5B3CC4),
                    testTag = "tile_profile",
                    onClick = { onNavigate(AppScreen.PROFILE) }
                )
                BentoSmallTile(
                    title = "TA Bill",
                    subtitle = "${monthTa.size + monthBd.size} Entries",
                    bgColor = BentoSky,
                    icon = Icons.Filled.CalendarMonth,
                    iconTint = Color(0xFF0066CC),
                    testTag = "tile_ta_bill",
                    onClick = { onNavigate(AppScreen.TA) }
                )
            }

            // Tall Print GA 31 Card
            Surface(
                color = BentoPeach,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(152.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .minimumInteractiveComponentSize()
                    .clickable { onOpenPreview(PreviewType.TA) }
                    .testTag("tile_ta_print")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.ReceiptLong,
                                contentDescription = "TA Bill Print",
                                tint = Color(0xFFD9531E)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "TA Bill",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "₹${taTotal.roundToInt()}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF334155),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap for GA 31 Print →",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF475569)
                        )
                    }
                }
            }
        }

        // Conveyance Bill Full-Width Banner
        BentoWideTile(
            title = "Conveyance Bill (अनुषंगिक बिल)",
            subtitle = "${activeDepot?.baseFrom ?: "NSZ"} Rate List • ${monthConv.size} Trips • ₹${convTotal.roundToInt()}",
            bgColor = BentoMint,
            icon = Icons.Filled.DirectionsTransit,
            iconTint = Color(0xFF047857),
            testTag = "tile_conveyance",
            onClick = { onNavigate(AppScreen.CONV) }
        )

        // Duty Diary + Photo Scan Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BentoSmallTile(
                title = "Duty Diary",
                subtitle = "${diaryList.size} Notes • Daily Log",
                bgColor = BentoAmber,
                icon = Icons.Filled.Book,
                iconTint = Color(0xFFB45309),
                testTag = "tile_diary",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(AppScreen.DIARY) }
            )
            BentoSmallTile(
                title = "Photo Scan",
                subtitle = if (hasScannedPhoto) "Photo Ready to Print" else "Same Print Preview",
                bgColor = BentoViolet,
                icon = Icons.Filled.CameraAlt,
                iconTint = Color(0xFF6D28D9),
                testTag = "tile_photo_scan",
                modifier = Modifier.weight(1f),
                onClick = { onNavigate(AppScreen.PHOTOSCAN) }
            )
        }

        // History & Month Summary
        BentoWideTile(
            title = "History & Month Summary",
            subtitle = "All Years & Months Records • Activity Log",
            bgColor = BentoCyan,
            icon = Icons.Filled.BarChart,
            iconTint = Color(0xFF0E7490),
            testTag = "tile_summary",
            onClick = { onNavigate(AppScreen.SUMMARY) }
        )

        // Print / Save PDF & Save to Drive Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BentoSmallTile(
                title = "Print / PDF",
                subtitle = "GA 31 Official Layout",
                bgColor = BentoCoral,
                icon = Icons.Filled.PictureAsPdf,
                iconTint = Color(0xFFB91C1C),
                testTag = "tile_print_pdf",
                modifier = Modifier.weight(1f),
                onClick = { onOpenPreview(PreviewType.TA) }
            )
            BentoSmallTile(
                title = "Save to Drive",
                subtitle = "Share / Drive Backup",
                bgColor = BentoBlue,
                icon = Icons.Filled.CloudUpload,
                iconTint = Color(0xFF1D4ED8),
                testTag = "tile_save_drive",
                modifier = Modifier.weight(1f),
                onClick = onExportDriveBackup
            )
        }

        // Cloud Sync Status Banner
        Surface(
            color = BentoCream,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable { onNavigate(AppScreen.PROFILE) }
                .testTag("tile_cloud_sync")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userEmail ?: "Google Cloud Sync Connected",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Firestore Real-time + Offline Persistence Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF475569)
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open Profile & Sync",
                    tint = Color(0xFF0F172A)
                )
            }
        }

        // Settings & PIN Lock
        BentoWideTile(
            title = "Settings, PIN Lock & Backup",
            subtitle = if (appPinEnabled) "App Lock: Active • Export/Restore" else "App Lock: Off • Export/Restore JSON",
            bgColor = BentoSlate,
            icon = Icons.Filled.Settings,
            iconTint = Color(0xFF334155),
            testTag = "tile_settings",
            onClick = { onNavigate(AppScreen.SETTINGS) }
        )

        // Railway Rules & HRMS/NTES Help Button
        Surface(
            color = palette.brandPrimary,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .minimumInteractiveComponentSize()
                .clickable { onNavigate(AppScreen.HELP) }
                .testTag("tile_help_rules")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MenuBook,
                    contentDescription = null,
                    tint = palette.brandAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Help Desk, Telegram & AI Support",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Optional RailCalc & Claim Pro Add-on (Can be turned Off/On in Settings)
        if (railCalcEnabled) {
            BentoWideTile(
                title = "RailCalc & Claim Pro (Add-on)",
                subtitle = "12-Lang Sci Calc • 7th CPC Salary • OTA/NDA/KMA • Tax • A4",
                bgColor = BentoAmber,
                icon = Icons.Filled.Calculate,
                iconTint = Color(0xFFB45309),
                testTag = "home_open_railcalc_card",
                onClick = { onNavigate(AppScreen.RAILCALC) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun BentoSmallTile(
    title: String,
    subtitle: String,
    bgColor: Color,
    icon: ImageVector,
    iconTint: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(70.dp)
            .clip(RoundedCornerShape(18.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFF0F172A),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF475569),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BentoWideTile(
    title: String,
    subtitle: String,
    bgColor: Color,
    icon: ImageVector,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(22.dp))
                    }
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF0F172A),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF334155)
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF334155)
            )
        }
    }
}

fun shiftYearMonth(ym: String, deltaMonths: Int): String {
    val parts = ym.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 12
    val total = y * 12 + (m - 1) + deltaMonths
    val ny = total / 12
    val nm = (total % 12) + 1
    return "%04d-%02d".format(ny, nm)
}
