package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.DirectionsTransit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOutUser
import com.example.data.LocalPreferencesStore
import com.example.data.RailwayRepository
import com.example.model.HelpDeskConfig
import com.example.model.HelpDeskPrivateConfig
import com.example.model.UiState
import com.example.model.UserProfileDoc
import com.example.ui.AppScreen
import com.example.ui.PreviewType
import com.example.ui.RailwayViewModel
import com.example.ui.screens.ConveyanceScreen
import com.example.ui.screens.DiaryScreen
import com.example.ui.screens.HelpRulesScreen
import com.example.ui.screens.HistorySummaryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.PhotoScanScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.PrintPreviewScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RailCalcProScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashOverlay
import com.example.ui.components.AppBackgroundLayer
import com.example.ui.components.ThemePickerDialog
import com.example.ui.screens.TaAndBreakdownScreen
import com.example.ui.theme.AppBackgroundStyle
import com.example.ui.theme.AppDarkMode
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.RailwayTaTheme
import com.example.ui.theme.railPalette
import com.example.util.Ga31PrintHelper
import com.example.util.RailwayFormatters
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val appContext = applicationContext
            val globalPrefs = remember(appContext) { LocalPreferencesStore(appContext) }
            val themeKey by globalPrefs.appThemePresetFlow.collectAsStateWithLifecycle(initialValue = "RAILWAY_CLASSIC")
            val darkModeKey by globalPrefs.appDarkModeFlow.collectAsStateWithLifecycle(initialValue = "SYSTEM")
            val backgroundStyleKey by globalPrefs.appBackgroundStyleFlow.collectAsStateWithLifecycle(initialValue = "PLAIN")
            val themePreset = AppThemePreset.fromKey(themeKey)
            val darkMode = AppDarkMode.fromKey(darkModeKey)
            val backgroundStyle = AppBackgroundStyle.fromKey(backgroundStyleKey)
            val scope = rememberCoroutineScope()

            RailwayTaTheme(
                themePreset = themePreset,
                darkMode = darkMode,
                backgroundStyle = backgroundStyle
            ) {
                RailwayAppRoot(
                    themePreset = themePreset,
                    darkMode = darkMode,
                    backgroundStyle = backgroundStyle,
                    onSelectThemePreset = { preset -> scope.launch { globalPrefs.setAppThemePreset(preset.key) } },
                    onSelectDarkMode = { mode -> scope.launch { globalPrefs.setAppDarkMode(mode.key) } },
                    onSelectBackgroundStyle = { style -> scope.launch { globalPrefs.setAppBackgroundStyle(style.key) } }
                )
            }
        }
    }
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    trySend(currentUser)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
private fun RailwayAppRoot(
    themePreset: AppThemePreset,
    darkMode: AppDarkMode,
    backgroundStyle: AppBackgroundStyle,
    onSelectThemePreset: (AppThemePreset) -> Unit,
    onSelectDarkMode: (AppDarkMode) -> Unit,
    onSelectBackgroundStyle: (AppBackgroundStyle) -> Unit
) {
    var showSplash by remember { mutableStateOf(true) }
    var allowAutoSignIn by remember { mutableStateOf(true) }
    var autoOpenAccountPicker by remember { mutableStateOf(false) }
    val auth = remember { Firebase.auth }
    val currentUser by remember(auth) { auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    if (showSplash) {
        SplashOverlay(onFinished = { showSplash = false })
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            allowAutoSignIn = allowAutoSignIn,
            autoOpenAccountPicker = autoOpenAccountPicker,
            onAccountPickerConsumed = { autoOpenAccountPicker = false },
            onAuthSuccess = { allowAutoSignIn = true }
        )
        return
    }

    key(user.uid) {
        AuthenticatedAppHost(
            user = user,
            themePreset = themePreset,
            darkMode = darkMode,
            backgroundStyle = backgroundStyle,
            onSelectThemePreset = onSelectThemePreset,
            onSelectDarkMode = onSelectDarkMode,
            onSelectBackgroundStyle = onSelectBackgroundStyle,
            onSignedOut = { switchAccount ->
                allowAutoSignIn = false
                autoOpenAccountPicker = switchAccount
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppHost(
    user: FirebaseUser,
    themePreset: AppThemePreset,
    darkMode: AppDarkMode,
    backgroundStyle: AppBackgroundStyle,
    onSelectThemePreset: (AppThemePreset) -> Unit,
    onSelectDarkMode: (AppDarkMode) -> Unit,
    onSelectBackgroundStyle: (AppBackgroundStyle) -> Unit,
    onSignedOut: (switchAccount: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RailwayViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                RailwayViewModel(
                    repository = RailwayRepository(appContext),
                    localPrefs = LocalPreferencesStore(appContext, user.uid),
                    currentUserId = user.uid,
                    userDisplayName = user.displayName,
                    userEmail = user.email
                )
            }
        }
    )

    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val canGoBack by viewModel.canGoBack.collectAsStateWithLifecycle()
    val canGoForward by viewModel.canGoForward.collectAsStateWithLifecycle()
    val previewType by viewModel.previewType.collectAsStateWithLifecycle()
    val needPinLock by viewModel.needPinLock.collectAsStateWithLifecycle()
    val appPin by viewModel.appPin.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val taState by viewModel.taEntriesState.collectAsStateWithLifecycle()
    val bdState by viewModel.breakdownEntriesState.collectAsStateWithLifecycle()
    val convState by viewModel.convEntriesState.collectAsStateWithLifecycle()
    val diaryState by viewModel.diaryEntriesState.collectAsStateWithLifecycle()
    val depotState by viewModel.depotListsState.collectAsStateWithLifecycle()
    val logsState by viewModel.activityLogsState.collectAsStateWithLifecycle()
    val helpDeskConfigState by viewModel.helpDeskConfigState.collectAsStateWithLifecycle()
    val helpDeskPrivateConfigState by viewModel.helpDeskPrivateConfigState.collectAsStateWithLifecycle()
    val helpFeedbackState by viewModel.helpFeedbackState.collectAsStateWithLifecycle()
    val aiHelpState by viewModel.aiHelpState.collectAsStateWithLifecycle()
    val billUnitSummaries by viewModel.billUnitSummaries.collectAsStateWithLifecycle()

    val activeMonth by viewModel.activeMonth.collectAsStateWithLifecycle()
    val localProfilePhoto by viewModel.localProfilePhotoPath.collectAsStateWithLifecycle()
    val scannedPhoto by viewModel.scannedBillPhotoPath.collectAsStateWithLifecycle()
    val billScanState by viewModel.billScanState.collectAsStateWithLifecycle()
    val scannedBillPreview by viewModel.scannedBillPreview.collectAsStateWithLifecycle()
    val useScannedHeader by viewModel.useScannedHeader.collectAsStateWithLifecycle()
    val depotCharts by viewModel.depotChartPaths.collectAsStateWithLifecycle()
    val railCalcEnabled by viewModel.railCalcEnabled.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
        ?: UserProfileDoc(userId = user.uid, activeMonth = activeMonth)
    val taList = (taState as? UiState.Success)?.data.orEmpty()
    val bdList = (bdState as? UiState.Success)?.data.orEmpty()
    val convList = (convState as? UiState.Success)?.data.orEmpty()
    val diaryList = (diaryState as? UiState.Success)?.data.orEmpty()
    val depotLists = (depotState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val helpDeskConfig = (helpDeskConfigState as? UiState.Success)?.data ?: HelpDeskConfig()
    val helpDeskPrivateConfig = (helpDeskPrivateConfigState as? UiState.Success)?.data ?: HelpDeskPrivateConfig()
    val feedbackList = (helpFeedbackState as? UiState.Success)?.data.orEmpty()
    val activeDepot = depotLists.firstOrNull { it.id == profile.activeDepotId } ?: depotLists.firstOrNull()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    if (needPinLock) {
        PinLockScreen(onVerifyPin = { entered -> viewModel.unlockWithPin(entered) })
        return
    }

    BackHandler(enabled = currentScreen != AppScreen.HOME) {
        viewModel.navigateBack()
    }

    val navItems = listOf(
        Triple(AppScreen.HOME, "Home", Icons.Filled.Home),
        Triple(AppScreen.TA, "TA Bill", Icons.Filled.Train),
        Triple(AppScreen.CONV, "Conv", Icons.Filled.DirectionsTransit),
        Triple(AppScreen.DIARY, "Diary", Icons.Filled.Book),
        Triple(AppScreen.PREVIEW, "Print", Icons.Filled.PictureAsPdf),
        Triple(AppScreen.PROFILE, "Profile", Icons.Filled.Badge)
    )

    val palette = MaterialTheme.railPalette
    var showThemePicker by remember { mutableStateOf(false) }

    if (showThemePicker) {
        ThemePickerDialog(
            selectedPreset = themePreset,
            selectedDarkMode = darkMode,
            selectedBackgroundStyle = backgroundStyle,
            onSelectPreset = onSelectThemePreset,
            onSelectDarkMode = onSelectDarkMode,
            onSelectBackgroundStyle = onSelectBackgroundStyle,
            onDismiss = { showThemePicker = false }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val isFullScreenRailCalc = currentScreen == AppScreen.RAILCALC

        AppBackgroundLayer(style = backgroundStyle)

        Scaffold(
            containerColor = if (backgroundStyle == AppBackgroundStyle.PLAIN) {
                MaterialTheme.colorScheme.background
            } else {
                Color.Transparent
            },
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isFullScreenRailCalc) {
                    TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = palette.brandPrimary,
                        titleContentColor = palette.onBrand,
                        actionIconContentColor = palette.brandAccent,
                        navigationIconContentColor = palette.onBrand
                    ),
                    navigationIcon = {
                        Row {
                            IconButton(
                                onClick = { viewModel.navigateBack() },
                                enabled = canGoBack,
                                modifier = Modifier.testTag("topbar_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = if (canGoBack) Color.White else Color.White.copy(alpha = 0.35f)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.navigateForward() },
                                enabled = canGoForward,
                                modifier = Modifier.testTag("topbar_forward_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Forward",
                                    tint = if (canGoForward) Color.White else Color.White.copy(alpha = 0.35f)
                                )
                            }
                        }
                    },
                    title = {
                        Text(
                            text = currentScreen.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { showThemePicker = true },
                            modifier = Modifier.testTag("topbar_theme_button")
                        ) {
                            Icon(Icons.Filled.Palette, contentDescription = "Change App Theme")
                        }
                        if (appPin.length == 4) {
                            IconButton(
                                onClick = { viewModel.lockNow() },
                                modifier = Modifier.testTag("topbar_lock_button")
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = "Lock App")
                            }
                        }
                    }
                )
                }
            },
            bottomBar = {
                if (!useRail && !isFullScreenRailCalc) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { (screen, label, icon) ->
                            val selected = currentScreen == screen
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (screen == AppScreen.PREVIEW) {
                                        viewModel.openPreview(PreviewType.TA)
                                    } else {
                                        viewModel.navigateTo(screen)
                                    }
                                },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("bottom_nav_${screen.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isFullScreenRailCalc) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        navItems.forEach { (screen, label, icon) ->
                            NavigationRailItem(
                                selected = currentScreen == screen,
                                onClick = {
                                    if (screen == AppScreen.PREVIEW) {
                                        viewModel.openPreview(PreviewType.TA)
                                    } else {
                                        viewModel.navigateTo(screen)
                                    }
                                },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_nav_${screen.name.lowercase()}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val containerModifier = if (currentScreen == AppScreen.PREVIEW || currentScreen == AppScreen.RAILCALC) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier.widthIn(max = 760.dp)
                    }

                    Box(modifier = containerModifier) {
                        when (currentScreen) {
                            AppScreen.HOME -> HomeDashboardScreen(
                                profile = profile,
                                activeMonth = activeMonth,
                                taList = taList,
                                bdList = bdList,
                                convList = convList,
                                diaryList = diaryList,
                                activeDepot = activeDepot,
                                hasScannedPhoto = scannedPhoto.isNotBlank(),
                                appPinEnabled = appPin.length == 4,
                                railCalcEnabled = railCalcEnabled,
                                userEmail = user.email,
                                onChangeMonth = { viewModel.changeMonth(it) },
                                onNavigate = { viewModel.navigateTo(it) },
                                onOpenPreview = { viewModel.openPreview(it) },
                                onExportDriveBackup = {
                                    val json = viewModel.exportJsonBackup()
                                    Ga31PrintHelper.shareFileContent(
                                        context = context,
                                        fileName = "railway_ta_backup_${RailwayFormatters.currentIsoDate()}.json",
                                        content = json,
                                        mimeType = "application/json",
                                        chooserTitle = "Save Backup to Drive / Share"
                                    )
                                }
                            )

                            AppScreen.TA -> TaAndBreakdownScreen(
                                profile = profile,
                                activeMonth = activeMonth,
                                taList = taList,
                                bdList = bdList,
                                onChangeMonth = { viewModel.changeMonth(it) },
                                onChangePayLevel = { opt, custom -> viewModel.changePayLevel(opt, custom) },
                                onAddTa = { entry, onResult -> viewModel.addTaEntry(entry, onResult) },
                                onUpdateTa = { entry, onResult -> viewModel.updateTaEntry(entry, onResult) },
                                onDeleteTa = { viewModel.deleteTaEntry(it) },
                                onAddBreakdown = { viewModel.addBreakdownEntry(it) },
                                onDeleteBreakdown = { viewModel.deleteBreakdownEntry(it) },
                                onOpenPrintPreview = { viewModel.openPreview(PreviewType.TA) },
                                onValidationError = { viewModel.showToast(it) }
                            )

                            AppScreen.CONV -> ConveyanceScreen(
                                profile = profile,
                                activeMonth = activeMonth,
                                convList = convList,
                                depotLists = depotLists,
                                depotChartPaths = depotCharts,
                                onChangeShift = { viewModel.setFareShift(it) },
                                onChangeDepot = { viewModel.setActiveDepot(it) },
                                onAddConv = { viewModel.addConvEntry(it) },
                                onDeleteConv = { viewModel.deleteConvEntry(it) },
                                onCreateDepot = { title, baseFrom -> viewModel.createDepotList(title, baseFrom) },
                                onAddRouteToDepot = { depot, route -> viewModel.addRouteToDepot(depot, route) },
                                onBulkImportRoutes = { depot, text -> viewModel.importBulkRoutesToDepot(depot, text) },
                                onRemoveRoute = { depot, idx -> viewModel.removeRouteFromDepot(depot, idx) },
                                onDeleteDepot = { viewModel.deleteDepotList(it) },
                                onSetDepotPhoto = { depotId, path -> viewModel.setDepotChartPhoto(depotId, path) },
                                onOpenConvPrint = { viewModel.openPreview(PreviewType.CONV) },
                                onValidationError = { viewModel.showToast(it) }
                            )

                            AppScreen.DIARY -> DiaryScreen(
                                diaryList = diaryList,
                                onAddDiary = { viewModel.addDiaryEntry(it) },
                                onDeleteDiary = { viewModel.deleteDiaryEntry(it) },
                                onValidationError = { viewModel.showToast(it) }
                            )

                            AppScreen.PHOTOSCAN -> PhotoScanScreen(
                                profile = profile,
                                activeMonth = activeMonth,
                                scannedPhotoPath = scannedPhoto,
                                billScanState = billScanState,
                                onSetScannedPhoto = { viewModel.setScannedBillPhoto(it) },
                                onScanBillPhoto = { path, type -> viewModel.scanBillPhoto(path, type) },
                                onClearBillScan = { viewModel.clearBillScanState() },
                                onOpenScannedBillPrint = { res, taSel, convSel, useHeader ->
                                    viewModel.openScannedBillPrint(res, taSel, convSel, useHeader)
                                },
                                onImportScannedBill = { res, taSel, convSel ->
                                    viewModel.importScannedBillEntries(res, taSel, convSel)
                                },
                                onAddParsedTaEntry = { viewModel.addTaEntry(it) },
                                onOpenScanPrint = { viewModel.openPreview(PreviewType.SCAN) },
                                onToast = { viewModel.showToast(it) }
                            )

                            AppScreen.PROFILE -> ProfileScreen(
                                profile = profile,
                                localPhotoPath = localProfilePhoto,
                                userEmail = user.email,
                                userDisplayName = user.displayName,
                                activeMonth = activeMonth,
                                isAdminUser = viewModel.isAdminUser,
                                billUnitSummaries = billUnitSummaries,
                                onSaveProfile = { viewModel.saveProfile(it) },
                                onResetProfile = { viewModel.resetProfileClean() },
                                onSetLocalPhoto = { viewModel.setLocalProfilePhoto(it) },
                                onSignOut = {
                                    signOutUser(credentialManager, scope) {
                                        onSignedOut(false)
                                    }
                                },
                                onSwitchAccount = {
                                    signOutUser(credentialManager, scope) {
                                        onSignedOut(true)
                                    }
                                }
                            )

                            AppScreen.SUMMARY -> HistorySummaryScreen(
                                activeMonth = activeMonth,
                                taList = taList,
                                bdList = bdList,
                                convList = convList,
                                diaryList = diaryList,
                                logs = logs,
                                onSelectMonthAndGoHome = { ym ->
                                    viewModel.changeMonth(ym)
                                    viewModel.navigateTo(AppScreen.HOME)
                                },
                                onClearLogs = { viewModel.clearActivityLogs(it) }
                            )

                            AppScreen.SETTINGS -> SettingsScreen(
                                activeMonth = activeMonth,
                                appPinEnabled = appPin.length == 4,
                                railCalcEnabled = railCalcEnabled,
                                selectedThemePreset = themePreset,
                                selectedDarkMode = darkMode,
                                selectedBackgroundStyle = backgroundStyle,
                                onSelectThemePreset = onSelectThemePreset,
                                onSelectDarkMode = onSelectDarkMode,
                                onSelectBackgroundStyle = onSelectBackgroundStyle,
                                onToggleRailCalc = { viewModel.setRailCalcEnabled(it) },
                                onSetPin = { viewModel.setNewPin(it) },
                                onExportJsonBackup = { viewModel.exportJsonBackup() },
                                onImportJsonBackup = { viewModel.importJsonBackup(it) },
                                onClearMonthData = { viewModel.clearMonthData(it) },
                                onToast = { viewModel.showToast(it) }
                            )

                            AppScreen.HELP -> HelpRulesScreen(
                                isAdminUser = viewModel.isAdminUser,
                                helpDeskConfig = helpDeskConfig,
                                helpDeskPrivateConfig = helpDeskPrivateConfig,
                                feedbackList = feedbackList,
                                aiHelpState = aiHelpState,
                                onSaveAdminConfig = { url, handle, notice ->
                                    viewModel.saveHelpDeskConfig(url, handle, notice)
                                },
                                onSaveAdminPrivateMobile = { mobile ->
                                    viewModel.saveHelpDeskPrivateMobile(mobile)
                                },
                                onSubmitFeedback = { category, msg, onDone ->
                                    viewModel.submitHelpFeedback(category, msg, onDone)
                                },
                                onUpdateFeedback = { id, status, reply ->
                                    viewModel.updateHelpFeedback(id, status, reply)
                                },
                                onDeleteFeedback = { id ->
                                    viewModel.deleteHelpFeedback(id)
                                },
                                onAskAi = { q -> viewModel.askAiHelp(q) },
                                onSummarizeFeedbackWithAi = { list -> viewModel.summarizeFeedbackWithAi(list) },
                                onClearAi = { viewModel.clearAiHelpResponse() },
                                onToast = { viewModel.showToast(it) }
                            )

                            AppScreen.PREVIEW -> PrintPreviewScreen(
                                previewType = previewType,
                                profile = profile,
                                activeMonth = activeMonth,
                                taList = taList,
                                bdList = bdList,
                                convList = convList,
                                scannedPhotoPath = scannedPhoto,
                                scannedBillPreview = scannedBillPreview,
                                useScannedHeader = useScannedHeader,
                                onChangeMonth = { viewModel.changeMonth(it) },
                                onSelectPreviewType = { viewModel.setPreviewType(it) }
                            )

                            AppScreen.RAILCALC -> RailCalcProScreen(
                                onNavigateBack = { viewModel.navigateBack() },
                                onOpenSettings = { viewModel.navigateTo(AppScreen.SETTINGS) },
                                onToast = { viewModel.showToast(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}
