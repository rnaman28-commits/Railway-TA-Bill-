package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalPreferencesStore
import com.example.data.RailwayRepository
import com.example.model.ActivityLog
import com.example.model.BillUnitMember
import com.example.model.BillUnitSummary
import com.example.model.BreakdownEntry
import com.example.model.ConvEntry
import com.example.model.DEFAULT_NSZ_ROUTES
import com.example.model.DepotList
import com.example.model.DepotRoute
import com.example.model.DiaryEntry
import com.example.model.HelpDeskConfig
import com.example.model.HelpDeskPrivateConfig
import com.example.model.HelpFeedbackItem
import com.example.model.HelpFeedbackStatus
import com.example.model.PayLevelOption
import com.example.model.TaEntry
import com.example.model.UiState
import com.example.model.UserProfileDoc
import com.example.model.isHelpDeskAdmin
import com.example.model.AiHelpUiState
import com.example.util.BillPhotoAiScanner
import com.example.util.BillScanUiState
import com.example.util.RailwayFormatters
import com.example.util.ScannedBillResult
import com.example.util.ScannedBillType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

enum class AppScreen(val title: String) {
    HOME("Indian Railways"),
    TA("TA Bill Entry"),
    CONV("Conveyance Bill"),
    DIARY("Railway Duty Diary"),
    PHOTOSCAN("Photo Scan Print"),
    PROFILE("Profile & Cloud Sync"),
    SUMMARY("History & Summary"),
    SETTINGS("Settings & Backup"),
    HELP("Help Desk, AI & Telegram"),
    PREVIEW("GA 31 Print / PDF"),
    RAILCALC("RailCalc & Claim Pro")
}

enum class PreviewType { TA, CONV, SCAN }

class RailwayViewModel(
    private val repository: RailwayRepository,
    private val localPrefs: LocalPreferencesStore,
    private val currentUserId: String,
    private val userDisplayName: String?,
    private val userEmail: String? = null
) : ViewModel() {

    val isAdminUser: Boolean = isHelpDeskAdmin(userEmail)

    private val _aiHelpState = MutableStateFlow<AiHelpUiState>(AiHelpUiState.Idle)
    val aiHelpState: StateFlow<AiHelpUiState> = _aiHelpState.asStateFlow()

    private val _billScanState = MutableStateFlow<BillScanUiState>(BillScanUiState.Idle)
    val billScanState: StateFlow<BillScanUiState> = _billScanState.asStateFlow()

    private val _scannedBillPreview = MutableStateFlow<ScannedBillResult?>(null)
    val scannedBillPreview: StateFlow<ScannedBillResult?> = _scannedBillPreview.asStateFlow()

    private val _useScannedHeader = MutableStateFlow(true)
    val useScannedHeader: StateFlow<Boolean> = _useScannedHeader.asStateFlow()

    private val aiSystemPrompt = content {
        text(
            "You are an expert Indian Railways TA & Conveyance (GA 31 SRC & Anushangik Bill) Help Desk assistant. " +
                "Answer clearly in simple English or Hinglish/Hindi matching the user's language. " +
                "Cover 7th CPC daily TA rates (L1-5 ₹625, L6-8 ₹1000, L9-11 ₹1125, L12-13 ₹1250, L14+ ₹1500), " +
                "slabs (0-6h = 30%, 6-12h = 70%, >12h = 100%, Breakdown = 100%), >8 KM rule, " +
                "Conveyance bill rules, and app usage guidance. Keep answers concise, practical, and accurate."
        )
    }

    private fun createAiModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = aiSystemPrompt
        )

    private val primaryAiModel by lazy {
        createAiModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackAiModel by lazy {
        createAiModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val backStack = mutableListOf(AppScreen.HOME)
    private val forwardStack = mutableListOf<AppScreen>()

    private val _canGoBack = MutableStateFlow(false)
    val canGoBack: StateFlow<Boolean> = _canGoBack.asStateFlow()

    private val _canGoForward = MutableStateFlow(false)
    val canGoForward: StateFlow<Boolean> = _canGoForward.asStateFlow()

    private val _previewType = MutableStateFlow(PreviewType.TA)
    val previewType: StateFlow<PreviewType> = _previewType.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    val appPin: StateFlow<String> = localPrefs.appPinFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "")

    val localProfilePhotoPath: StateFlow<String> = localPrefs.localProfilePhotoFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "")

    val scannedBillPhotoPath: StateFlow<String> = localPrefs.scannedBillPhotoFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "")

    val depotChartPaths: StateFlow<Map<String, String>> = localPrefs.depotChartPathsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val railCalcEnabled: StateFlow<Boolean> = localPrefs.railCalcEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val profileState: StateFlow<UiState<UserProfileDoc>> = repository.observeProfile(currentUserId)
        .map<UserProfileDoc?, UiState<UserProfileDoc>> { doc ->
            UiState.Success(
                doc ?: UserProfileDoc(
                    userId = currentUserId,
                    name = userDisplayName ?: "",
                    activeMonth = RailwayFormatters.currentYearMonth()
                )
            )
        }
        .catchFirestore("profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val taEntriesState: StateFlow<UiState<List<TaEntry>>> = repository.observeTaEntries(currentUserId)
        .map<List<TaEntry>, UiState<List<TaEntry>>> { UiState.Success(it) }
        .catchFirestore("taEntries")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val breakdownEntriesState: StateFlow<UiState<List<BreakdownEntry>>> = repository.observeBreakdownEntries(currentUserId)
        .map<List<BreakdownEntry>, UiState<List<BreakdownEntry>>> { UiState.Success(it) }
        .catchFirestore("breakdownEntries")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val convEntriesState: StateFlow<UiState<List<ConvEntry>>> = repository.observeConvEntries(currentUserId)
        .map<List<ConvEntry>, UiState<List<ConvEntry>>> { UiState.Success(it) }
        .catchFirestore("convEntries")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val diaryEntriesState: StateFlow<UiState<List<DiaryEntry>>> = repository.observeDiaryEntries(currentUserId)
        .map<List<DiaryEntry>, UiState<List<DiaryEntry>>> { UiState.Success(it) }
        .catchFirestore("diaryEntries")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val depotListsState: StateFlow<UiState<List<DepotList>>> = repository.observeDepotLists(currentUserId)
        .map<List<DepotList>, UiState<List<DepotList>>> { list ->
            if (list.isEmpty()) {
                UiState.Success(
                    listOf(
                        DepotList(
                            id = "NSZ_DEFAULT",
                            userId = currentUserId,
                            title = "NSZ Rate List (Default)",
                            baseFrom = "NSZ",
                            routes = DEFAULT_NSZ_ROUTES
                        )
                    )
                )
            } else {
                UiState.Success(list)
            }
        }
        .catchFirestore("depotLists")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activityLogsState: StateFlow<UiState<List<ActivityLog>>> = repository.observeActivityLogs(currentUserId)
        .map<List<ActivityLog>, UiState<List<ActivityLog>>> { UiState.Success(it) }
        .catchFirestore("activityLogs")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val helpDeskConfigState: StateFlow<UiState<HelpDeskConfig>> = repository.observeHelpDeskConfig()
        .map<HelpDeskConfig, UiState<HelpDeskConfig>> { UiState.Success(it) }
        .catchFirestore("helpDeskConfig")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val helpDeskPrivateConfigState: StateFlow<UiState<HelpDeskPrivateConfig>> = if (isAdminUser) {
        repository.observeHelpDeskPrivateConfig()
            .map<HelpDeskPrivateConfig, UiState<HelpDeskPrivateConfig>> { UiState.Success(it) }
            .catchFirestore("helpDeskPrivateConfig")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        flowOf<UiState<HelpDeskPrivateConfig>>(UiState.Success(HelpDeskPrivateConfig()))
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                UiState.Success(HelpDeskPrivateConfig())
            )
    }

    val helpFeedbackState: StateFlow<UiState<List<HelpFeedbackItem>>> = repository.observeHelpFeedback(currentUserId, isAdminUser)
        .map<List<HelpFeedbackItem>, UiState<List<HelpFeedbackItem>>> { UiState.Success(it) }
        .catchFirestore("helpFeedback")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeMonth: StateFlow<String> = profileState.map { state ->
        (state as? UiState.Success)?.data?.activeMonth?.takeIf { it.length == 7 }
            ?: RailwayFormatters.currentYearMonth()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RailwayFormatters.currentYearMonth())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val billUnitMembersFlow: Flow<List<BillUnitMember>> = if (isAdminUser) {
        repository.observeAllBillUnitMembers()
            .catch { emit(emptyList()) }
    } else {
        profileState
            .map { state -> (state as? UiState.Success)?.data?.billUnit.orEmpty().trim().uppercase() }
            .distinctUntilChanged()
            .flatMapLatest { unit ->
                if (unit.isBlank()) flowOf(emptyList())
                else repository.observeDepotBillUnitMembers(unit).catch { emit(emptyList()) }
            }
    }

    val billUnitSummaries: StateFlow<List<BillUnitSummary>> = combine(
        billUnitMembersFlow,
        activeMonth
    ) { members, month ->
        members
            .filter { it.billUnit.isNotBlank() }
            .groupBy { it.billUnit }
            .map { (unit, group) ->
                val hqs = group.map { it.hq.trim() }.filter { it.isNotBlank() }.distinct().take(3)
                val divs = group.map { it.division.trim() }.filter { it.isNotBlank() }.distinct().take(2)
                BillUnitSummary(
                    billUnit = unit,
                    hqSummary = hqs.joinToString(", ").ifBlank { "Depot HQ" },
                    divisionSummary = divs.joinToString(", "),
                    totalUsers = group.size,
                    activeTaUsers = group.count { it.lastTaMonth == month }
                )
            }
            .sortedWith(compareByDescending<BillUnitSummary> { it.activeTaUsers }.thenByDescending { it.totalUsers }.thenBy { it.billUnit })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val currentProfile: UserProfileDoc
        get() = (profileState.value as? UiState.Success)?.data
            ?: UserProfileDoc(userId = currentUserId, activeMonth = RailwayFormatters.currentYearMonth())

    val currentTaList: List<TaEntry>
        get() = (taEntriesState.value as? UiState.Success)?.data.orEmpty()

    val currentBdList: List<BreakdownEntry>
        get() = (breakdownEntriesState.value as? UiState.Success)?.data.orEmpty()

    val currentConvList: List<ConvEntry>
        get() = (convEntriesState.value as? UiState.Success)?.data.orEmpty()

    val currentDiaryList: List<DiaryEntry>
        get() = (diaryEntriesState.value as? UiState.Success)?.data.orEmpty()

    val currentDepotLists: List<DepotList>
        get() = (depotListsState.value as? UiState.Success)?.data.orEmpty()

    val needPinLock: StateFlow<Boolean> = combine(appPin, _isUnlocked) { pin, unlocked ->
        pin.length == 4 && !unlocked
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    init {
        viewModelScope.launch {
            repository.ensureInitialSetup(userDisplayName)
        }
    }

    private fun <T> Flow<UiState<T>>.catchFirestore(tag: String): Flow<UiState<T>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $tag", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load $tag"))
        }

    fun navigateTo(screen: AppScreen) {
        if (_currentScreen.value == screen) return
        backStack.add(screen)
        forwardStack.clear()
        _currentScreen.value = screen
        syncNavFlags()
    }

    fun openPreview(type: PreviewType) {
        _previewType.value = type
        navigateTo(AppScreen.PREVIEW)
    }

    fun setPreviewType(type: PreviewType) {
        _previewType.value = type
    }

    fun navigateBack(): Boolean {
        if (backStack.size > 1) {
            val popped = backStack.removeAt(backStack.lastIndex)
            forwardStack.add(popped)
            _currentScreen.value = backStack.last()
            syncNavFlags()
            return true
        }
        return false
    }

    fun navigateForward() {
        if (forwardStack.isNotEmpty()) {
            val next = forwardStack.removeAt(forwardStack.lastIndex)
            backStack.add(next)
            _currentScreen.value = next
            syncNavFlags()
        }
    }

    private fun syncNavFlags() {
        _canGoBack.value = backStack.size > 1
        _canGoForward.value = forwardStack.isNotEmpty()
    }

    fun unlockWithPin(entered: String): Boolean {
        return if (entered == appPin.value) {
            _isUnlocked.value = true
            true
        } else {
            false
        }
    }

    fun lockNow() {
        if (appPin.value.length == 4) {
            _isUnlocked.value = false
            showToast("App Locked")
        }
    }

    fun setNewPin(pin: String) {
        viewModelScope.launch {
            localPrefs.setAppPin(pin)
            _isUnlocked.value = true
            repository.addActivityLog(if (pin.isBlank()) "Disabled 4-Digit App PIN" else "Enabled 4-Digit App PIN")
            showToast(if (pin.isBlank()) "App Lock Disabled" else "4-Digit App Lock Enabled!")
        }
    }

    fun setLocalProfilePhoto(path: String) {
        viewModelScope.launch {
            localPrefs.setLocalProfilePhotoPath(path)
            showToast("Profile photo updated!")
        }
    }

    fun setScannedBillPhoto(path: String) {
        viewModelScope.launch {
            localPrefs.setScannedBillPhotoPath(path)
            _billScanState.value = BillScanUiState.Idle
            _scannedBillPreview.value = null
            if (path.isNotBlank()) {
                repository.addActivityLog("Scanned bill photo for Print Preview")
                showToast("Photo loaded! Tap 'Scan & Convert' or Print Raw Photo.")
            } else {
                showToast("Scanned photo cleared.")
            }
        }
    }

    fun clearBillScanState() {
        _billScanState.value = BillScanUiState.Idle
    }

    fun scanBillPhoto(photoPath: String, hintType: ScannedBillType) {
        if (photoPath.isBlank()) {
            showToast("Please capture or pick a bill photo first.")
            return
        }
        viewModelScope.launch {
            _billScanState.value = BillScanUiState.Scanning("Preparing bill photo...")
            try {
                val result = withContext(Dispatchers.IO) {
                    BillPhotoAiScanner.scanBillImage(
                        filePath = photoPath,
                        hintType = hintType,
                        fallbackMonth = activeMonth.value,
                        defaultRate = currentProfile.rate.coerceAtLeast(1),
                        onStatus = { statusText ->
                            _billScanState.value = BillScanUiState.Scanning(statusText)
                        }
                    )
                }
                if (result.totalCount == 0) {
                    _billScanState.value = BillScanUiState.Error(
                        "No ${if (hintType == ScannedBillType.CONV) "Conveyance" else "bill"} rows could be read from this photo. Try a brighter, straighter photo."
                    )
                } else {
                    _billScanState.value = BillScanUiState.Ready(result)
                    val label = if (result.billType == ScannedBillType.CONV) "Conveyance" else "GA 31 TA"
                    showToast("Found ${result.totalCount} $label entries!")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Bill photo AI scan timed out", e)
                _billScanState.value = BillScanUiState.Error(
                    "AI scan timed out. Please try again with a clearer or cropped photo."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Bill photo AI scan failed", e)
                _billScanState.value = BillScanUiState.Error(
                    e.localizedMessage ?: "Failed to scan bill photo with AI."
                )
            }
        }
    }

    fun openScannedBillPrint(
        result: ScannedBillResult,
        selectedTaIndices: Set<Int>,
        selectedConvIndices: Set<Int>,
        useHeaderFromScan: Boolean
    ) {
        val filtered = if (result.billType == ScannedBillType.CONV) {
            result.copy(convEntries = result.convEntries.filterIndexed { idx, _ -> idx in selectedConvIndices })
        } else {
            result.copy(taEntries = result.taEntries.filterIndexed { idx, _ -> idx in selectedTaIndices })
        }
        if (filtered.totalCount == 0) {
            showToast("Please select at least one row to preview.")
            return
        }
        _useScannedHeader.value = useHeaderFromScan
        _scannedBillPreview.value = filtered
        openPreview(PreviewType.SCAN)
    }

    fun importScannedBillEntries(
        result: ScannedBillResult,
        selectedTaIndices: Set<Int>,
        selectedConvIndices: Set<Int>
    ) {
        viewModelScope.launch {
            var added = 0
            var failed = 0
            if (result.billType == ScannedBillType.CONV) {
                val chosen = result.convEntries.filterIndexed { idx, _ -> idx in selectedConvIndices }
                if (chosen.isEmpty()) {
                    showToast("Please select at least one Conveyance row to import.")
                    return@launch
                }
                chosen.forEach { entry ->
                    val clean = entry.copy(id = "", userId = currentUserId)
                    repository.addConvEntry(clean)
                        .onSuccess { added++ }
                        .onFailure { failed++ }
                }
                if (added > 0) {
                    if (result.month.length == 7 && result.month != activeMonth.value) {
                        repository.updatePreferenceFields(activeMonth = result.month)
                    }
                    repository.addActivityLog("Imported $added Conveyance rows from Photo Scan")
                    showToast("Saved $added Conveyance entries${if (failed > 0) " ($failed failed)" else ""}!")
                } else {
                    showToast("Could not import Conveyance entries. Check fields and try again.")
                }
            } else {
                val chosen = result.taEntries.filterIndexed { idx, _ -> idx in selectedTaIndices }
                if (chosen.isEmpty()) {
                    showToast("Please select at least one TA row to import.")
                    return@launch
                }
                chosen.forEach { entry ->
                    val clean = entry.copy(id = "", userId = currentUserId)
                    repository.addTaEntry(clean)
                        .onSuccess { added++ }
                        .onFailure { failed++ }
                }
                if (added > 0) {
                    if (result.month.length == 7 && result.month != activeMonth.value) {
                        repository.updatePreferenceFields(activeMonth = result.month)
                    }
                    repository.addActivityLog("Imported $added TA rows from Photo Scan")
                    showToast("Saved $added TA entries${if (failed > 0) " ($failed failed)" else ""}!")
                } else {
                    showToast("Could not import TA entries. Check fields and try again.")
                }
            }
        }
    }

    fun setDepotChartPhoto(depotId: String, path: String) {
        viewModelScope.launch {
            localPrefs.setDepotChartPhotoPath(depotId, path)
            showToast(if (path.isBlank()) "Rate chart photo removed" else "Rate chart photo saved!")
        }
    }

    fun setRailCalcEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setRailCalcEnabled(enabled)
            if (!enabled && _currentScreen.value == AppScreen.RAILCALC) {
                navigateTo(AppScreen.HOME)
            }
            showToast(
                if (enabled) "RailCalc & Claim Pro turned ON on Home"
                else "RailCalc & Claim Pro hidden (Turn ON anytime in Settings)"
            )
        }
    }

    fun changeMonth(month: String) {
        if (month.length != 7) return
        viewModelScope.launch {
            repository.updatePreferenceFields(activeMonth = month)
                .onSuccess { showToast("Month: ${RailwayFormatters.formatMonthName(month)}") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to switch month") }
        }
    }

    fun changePayLevel(option: PayLevelOption, customRate: Int? = null) {
        val newRate = if (option == PayLevelOption.CUSTOM) {
            (customRate ?: currentProfile.rate).coerceIn(1, 50000)
        } else {
            option.dailyRate
        }
        viewModelScope.launch {
            repository.updatePreferenceFields(payLevel = option.key, rate = newRate)
                .onSuccess {
                    repository.recalculateMonthTaAmounts(activeMonth.value, newRate, currentTaList)
                    showToast("${option.label} (₹$newRate/day)")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update Pay Level") }
        }
    }

    fun saveProfile(updated: UserProfileDoc, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveProfile(updated)
                .onSuccess {
                    repository.recalculateMonthTaAmounts(activeMonth.value, updated.rate, currentTaList)
                    repository.addActivityLog("Updated Profile: ${updated.name.ifBlank { "Employee" }}")
                    showToast("Clean Profile saved!")
                    onSaved()
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save profile") }
        }
    }

    fun resetProfileClean() {
        viewModelScope.launch {
            val clean = UserProfileDoc(
                userId = currentUserId,
                payLevel = PayLevelOption.L1_5.key,
                rate = 625,
                payScale = "Level-4 / 2400/-",
                branch = "TRD",
                activeMonth = activeMonth.value,
                activeDepotId = currentProfile.activeDepotId.ifBlank { "NSZ_DEFAULT" },
                fareShift = currentProfile.fareShift.ifBlank { "DAY" }
            )
            repository.saveProfile(clean)
                .onSuccess {
                    localPrefs.setLocalProfilePhotoPath("")
                    repository.addActivityLog("Cleared profile for fresh setup")
                    showToast("Profile cleared! Enter fresh details.")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to clear profile") }
        }
    }

    fun addTaEntry(entry: TaEntry, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            repository.addTaEntry(entry)
                .onSuccess {
                    if (entry.month.length == 7 && entry.month != activeMonth.value) {
                        repository.updatePreferenceFields(activeMonth = entry.month)
                    }
                    repository.addActivityLog("Added TA Journey (${entry.date}: ${entry.outFrom} → ${entry.outTo})")
                    showToast("TA Journey added (${RailwayFormatters.formatMonthName(entry.month)})!")
                    onResult(true)
                }
                .onFailure {
                    showToast(it.localizedMessage ?: "Failed to add TA entry")
                    onResult(false)
                }
        }
    }

    fun updateTaEntry(entry: TaEntry, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            repository.updateTaEntry(entry)
                .onSuccess {
                    if (entry.month.length == 7 && entry.month != activeMonth.value) {
                        repository.updatePreferenceFields(activeMonth = entry.month)
                    }
                    repository.addActivityLog("Updated TA Journey (${entry.date}: ${entry.outFrom} → ${entry.outTo})")
                    showToast("TA Journey updated (${RailwayFormatters.formatMonthName(entry.month)})!")
                    onResult(true)
                }
                .onFailure {
                    showToast(it.localizedMessage ?: "Failed to update TA entry")
                    onResult(false)
                }
        }
    }

    fun deleteTaEntry(id: String) {
        viewModelScope.launch {
            repository.deleteTaEntry(id)
                .onSuccess {
                    repository.addActivityLog("Deleted a TA Journey entry")
                    showToast("TA entry removed")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete TA entry") }
        }
    }

    fun addBreakdownEntry(entry: BreakdownEntry) {
        viewModelScope.launch {
            repository.addBreakdownEntry(entry)
                .onSuccess {
                    if (entry.month.length == 7 && entry.month != activeMonth.value) {
                        repository.updatePreferenceFields(activeMonth = entry.month)
                    }
                    repository.addActivityLog("Added Breakdown (${entry.date}: ${entry.place})")
                    showToast("Breakdown entry added!")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to add breakdown") }
        }
    }

    fun deleteBreakdownEntry(id: String) {
        viewModelScope.launch {
            repository.deleteBreakdownEntry(id)
                .onSuccess {
                    repository.addActivityLog("Deleted a Breakdown entry")
                    showToast("Breakdown removed")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete breakdown") }
        }
    }

    fun setFareShift(shift: String) {
        viewModelScope.launch {
            repository.updatePreferenceFields(fareShift = shift)
        }
    }

    fun setActiveDepot(depotId: String) {
        viewModelScope.launch {
            repository.updatePreferenceFields(activeDepotId = depotId)
                .onSuccess { showToast("Active rate list switched") }
        }
    }

    fun addConvEntry(entry: ConvEntry) {
        viewModelScope.launch {
            repository.addConvEntry(entry)
                .onSuccess {
                    if (entry.month.length == 7 && entry.month != activeMonth.value) {
                        repository.updatePreferenceFields(activeMonth = entry.month)
                    }
                    repository.addActivityLog("Added Conveyance (${entry.date}: ${entry.fromStn} ↔ ${entry.toStn})")
                    showToast("Conveyance entry added!")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to add conveyance") }
        }
    }

    fun deleteConvEntry(id: String) {
        viewModelScope.launch {
            repository.deleteConvEntry(id)
                .onSuccess {
                    repository.addActivityLog("Deleted a Conveyance entry")
                    showToast("Conveyance entry removed")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete conveyance") }
        }
    }

    fun addDiaryEntry(entry: DiaryEntry) {
        viewModelScope.launch {
            repository.addDiaryEntry(entry)
                .onSuccess {
                    repository.addActivityLog("Added Diary entry (${entry.date})")
                    showToast("Diary note saved!")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save diary") }
        }
    }

    fun deleteDiaryEntry(id: String) {
        viewModelScope.launch {
            repository.deleteDiaryEntry(id)
                .onSuccess {
                    repository.addActivityLog("Deleted a Diary entry")
                    showToast("Diary entry removed")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete diary") }
        }
    }

    fun createDepotList(title: String, baseFrom: String) {
        viewModelScope.launch {
            val depot = DepotList(
                userId = currentUserId,
                title = title.trim(),
                baseFrom = baseFrom.trim().uppercase().ifBlank { "STN" },
                routes = emptyList()
            )
            repository.saveDepotList(depot, isNew = true)
                .onSuccess { newId ->
                    repository.updatePreferenceFields(activeDepotId = newId)
                    showToast("Created \"$title\"!")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to create rate list") }
        }
    }

    fun addRouteToDepot(depot: DepotList, route: DepotRoute) {
        viewModelScope.launch {
            val updated = depot.copy(routes = depot.routes + route)
            repository.saveDepotList(updated, isNew = false)
                .onSuccess { showToast("${route.from} → ${route.to} added!") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to add route") }
        }
    }

    fun importBulkRoutesToDepot(depot: DepotList, rawText: String) {
        val parsed = rawText.lines().mapNotNull { line ->
            val clean = line.trim()
            if (clean.isBlank()) return@mapNotNull null
            val parts = clean.split(',', '|', '\t').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size < 2) return@mapNotNull null
            var from = depot.baseFrom.ifBlank { "STN" }
            val to: String
            var km = 0
            val day: Int
            var night = 0
            when {
                parts.size >= 5 -> {
                    from = parts[0].uppercase()
                    to = parts[1].uppercase()
                    km = parts[2].filter { it.isDigit() }.toIntOrNull() ?: 0
                    day = parts[3].filter { it.isDigit() }.toIntOrNull() ?: 0
                    night = parts[4].filter { it.isDigit() }.toIntOrNull() ?: day
                }
                parts.size == 4 -> {
                    to = parts[0].uppercase()
                    km = parts[1].filter { it.isDigit() }.toIntOrNull() ?: 0
                    day = parts[2].filter { it.isDigit() }.toIntOrNull() ?: 0
                    night = parts[3].filter { it.isDigit() }.toIntOrNull() ?: day
                }
                parts.size == 3 -> {
                    to = parts[0].uppercase()
                    km = parts[1].filter { it.isDigit() }.toIntOrNull() ?: 0
                    day = parts[2].filter { it.isDigit() }.toIntOrNull() ?: 0
                    night = day
                }
                else -> {
                    to = parts[0].uppercase()
                    day = parts[1].filter { it.isDigit() }.toIntOrNull() ?: 0
                    night = day
                }
            }
            if (to.isNotBlank() && day > 0) DepotRoute(from, to, km, day, night) else null
        }
        if (parsed.isEmpty()) {
            showToast("Format invalid. Example: CHQ STN, 22, 70, 90")
            return
        }
        viewModelScope.launch {
            val updated = depot.copy(routes = depot.routes + parsed)
            repository.saveDepotList(updated, isNew = false)
                .onSuccess { showToast("${parsed.size} stations added to list!") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to import routes") }
        }
    }

    fun removeRouteFromDepot(depot: DepotList, index: Int) {
        if (index !in depot.routes.indices) return
        viewModelScope.launch {
            val mutable = depot.routes.toMutableList().apply { removeAt(index) }
            repository.saveDepotList(depot.copy(routes = mutable), isNew = false)
                .onSuccess { showToast("Station removed") }
        }
    }

    fun deleteDepotList(depotId: String) {
        if (depotId == "NSZ_DEFAULT") {
            showToast("Default NSZ list cannot be deleted")
            return
        }
        viewModelScope.launch {
            repository.deleteDepotList(depotId)
                .onSuccess {
                    repository.updatePreferenceFields(activeDepotId = "NSZ_DEFAULT")
                    showToast("Rate list deleted")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete list") }
        }
    }

    fun clearActivityLogs(logs: List<ActivityLog>) {
        viewModelScope.launch {
            repository.clearActivityLogs(logs)
                .onSuccess { showToast("History log cleared") }
        }
    }

    fun clearMonthData(month: String) {
        viewModelScope.launch {
            repository.clearMonthEntries(month, currentTaList, currentBdList, currentConvList)
                .onSuccess {
                    repository.addActivityLog("Cleared month data ($month)")
                    showToast("Cleared entries for $month")
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to clear month") }
        }
    }

    fun exportJsonBackup(): String = repository.exportAllDataToJson(
        profile = currentProfile,
        taEntries = currentTaList,
        breakdownEntries = currentBdList,
        convEntries = currentConvList,
        diaryEntries = currentDiaryList,
        depotLists = currentDepotLists
    )

    fun importJsonBackup(jsonText: String) {
        viewModelScope.launch {
            repository.importAllDataFromJson(jsonText)
                .onSuccess { count ->
                    repository.addActivityLog("Restored $count records from JSON backup")
                    showToast("Backup restored ($count records)!")
                }
                .onFailure { showToast("Invalid backup JSON file!") }
        }
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun saveHelpDeskConfig(telegramUrl: String, telegramHandle: String, adminNotice: String) {
        if (!isAdminUser) {
            showToast("Only Help Desk Admin ($HELP_DESK_ADMIN_EMAIL) can update Telegram settings.")
            return
        }
        viewModelScope.launch {
            repository.saveHelpDeskConfig(telegramUrl, telegramHandle, adminNotice)
                .onSuccess { showToast("Telegram Help Desk settings updated!") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update Help Desk config") }
        }
    }

    fun saveHelpDeskPrivateMobile(rawMobile: String) {
        if (!isAdminUser) {
            showToast("Only Help Desk Admin ($HELP_DESK_ADMIN_EMAIL) can manage the private mobile number.")
            return
        }
        viewModelScope.launch {
            repository.saveHelpDeskPrivateConfig(rawMobile)
                .onSuccess {
                    if (rawMobile.isBlank()) {
                        showToast("Private admin mobile number cleared.")
                    } else {
                        showToast("Private mobile saved! Hidden from all other app users.")
                    }
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save private mobile number") }
        }
    }

    fun submitHelpFeedback(category: String, message: String, onSubmitted: () -> Unit = {}) {
        viewModelScope.launch {
            val senderName = currentProfile.name.ifBlank { userDisplayName.orEmpty().ifBlank { "Railway Staff" } }
            repository.submitHelpFeedback(
                userName = senderName,
                userEmail = userEmail.orEmpty(),
                category = category,
                message = message
            ).onSuccess {
                showToast("Advice sent to Admin Help Desk!")
                onSubmitted()
            }.onFailure {
                showToast(it.localizedMessage ?: "Failed to send advice")
            }
        }
    }

    fun updateHelpFeedback(feedbackId: String, status: HelpFeedbackStatus, adminReply: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            repository.updateHelpFeedback(feedbackId, status, adminReply)
                .onSuccess { showToast("Feedback updated (${status.label})") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update feedback") }
        }
    }

    fun deleteHelpFeedback(feedbackId: String) {
        viewModelScope.launch {
            repository.deleteHelpFeedback(feedbackId)
                .onSuccess { showToast("Advice entry removed") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to remove advice") }
        }
    }

    fun clearAiHelpResponse() {
        _aiHelpState.value = AiHelpUiState.Idle
    }

    fun askAiHelp(question: String) {
        val clean = question.trim()
        if (clean.isBlank()) {
            showToast("Please enter a question for AI Help.")
            return
        }
        streamAiPrompt(clean)
    }

    fun summarizeFeedbackWithAi(items: List<HelpFeedbackItem>) {
        if (!isAdminUser) return
        if (items.isEmpty()) {
            showToast("No user advice messages yet to summarize.")
            return
        }
        val digest = items.take(25).joinToString("\n") {
            "- [${it.category} | ${it.status}] ${it.message}"
        }
        val prompt = """
            You are helping the Admin of the Railway TA & Conveyance Calculator Android app review user advice & improvement requests ("Sudhar / Future Advice").
            Summarize the top recurring improvement themes below into:
            1. Top Priority Fixes & Improvements (Sudhar)
            2. New Feature Ideas Requested
            3. Suggested Short Reply for Telegram Channel
            User Messages:
            $digest
        """.trimIndent()
        streamAiPrompt(prompt)
    }

    private fun streamAiPrompt(prompt: String) {
        viewModelScope.launch {
            _aiHelpState.value = AiHelpUiState.Loading
            try {
                val fullText = runWithAiFallback { model ->
                    val accumulated = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            _aiHelpState.value = AiHelpUiState.Streaming(accumulated.toString())
                        }
                    }
                    accumulated.toString()
                }
                if (fullText.isNotBlank()) {
                    _aiHelpState.value = AiHelpUiState.Success(fullText)
                } else {
                    _aiHelpState.value = AiHelpUiState.Error("AI returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out after fallback attempt", e)
                _aiHelpState.value = AiHelpUiState.Error("AI request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI generation failed", e)
                _aiHelpState.value = AiHelpUiState.Error(
                    e.localizedMessage ?: "AI Help request failed."
                )
            }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithAiFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryAiModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary AI model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackAiModel) }
    }

    private companion object {
        const val TAG = "RailwayVM"
        const val STOP_TIMEOUT_MS = 5000L
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        const val HELP_DESK_ADMIN_EMAIL = "RNaman28@gmail.com"
        val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable", "overloaded", "high demand",
            "resource exhausted", "resource_exhausted", "quota",
            "rate limit", "too many requests", "deadline exceeded"
        )
    }
}
