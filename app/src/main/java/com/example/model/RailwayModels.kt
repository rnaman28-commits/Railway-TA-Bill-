package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class PayLevelOption(val key: String, val label: String, val dailyRate: Int) {
    L1_5("L1-5", "Level 1–5", 625),
    L6_8("L6-8", "Level 6–8", 1000),
    L9_11("L9-11", "Level 9–11", 1125),
    L12_13("L12-13", "Level 12–13", 1250),
    L14_PLUS("L14+", "Level 14+", 1500),
    CUSTOM("CUSTOM", "Custom Rate", 625);

    companion object {
        fun fromKey(key: String?): PayLevelOption =
            entries.firstOrNull { it.key == key } ?: L1_5

        fun detectFromRate(rate: Int): PayLevelOption =
            entries.firstOrNull { it != CUSTOM && it.dailyRate == rate } ?: CUSTOM
    }
}

enum class DiaryTag(val key: String, val label: String) {
    GENERAL("GENERAL", "General / Maintenance"),
    BREAKDOWN("BREAKDOWN", "Breakdown / Tower Wagon"),
    NIGHT("NIGHT", "Night Duty"),
    LEAVE("LEAVE", "Rest / Leave"),
    OTHER("OTHER", "Other Note");

    companion object {
        fun fromKey(key: String?): DiaryTag =
            entries.firstOrNull { it.key == key } ?: GENERAL
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    val userId: String = "",
    val name: String = "",
    val nameHindi: String = "",
    val desig: String = "",
    val empid: String = "",
    val payLevel: String = PayLevelOption.L1_5.key,
    val rate: Int = 625,
    val basic: String = "",
    val payScale: String = "Level-4 / 2400/-",
    val branch: String = "TRD",
    val hq: String = "",
    val division: String = "",
    val billUnit: String = "",
    val activeMonth: String = "",
    val activeDepotId: String = "NSZ_DEFAULT",
    val fareShift: String = "DAY",
    val photoUri: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaJourneyLeg(
    val train: String = "",
    val dep: String = "",
    val arr: String = "",
    val from: String = "",
    val to: String = ""
)

@Keep
@IgnoreExtraProperties
data class TaEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val month: String = "",
    val date: String = "",
    val km: String = "",
    val slab: Double = 0.7,
    val percent: Int = 70,
    val purpose: String = "",
    val amount: Double = 0.0,
    val outTrain: String = "",
    val outDep: String = "",
    val outArr: String = "",
    val outFrom: String = "",
    val outTo: String = "",
    val retTrain: String = "",
    val retDep: String = "",
    val retArr: String = "",
    val retFrom: String = "",
    val retTo: String = "",
    val legs: List<TaJourneyLeg> = emptyList(),
    val col11: String = "",
    val col12: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedLegs(): List<TaJourneyLeg> {
        val explicit = legs.filter {
            it.from.isNotBlank() || it.to.isNotBlank() || it.train.isNotBlank() || it.dep.isNotBlank() || it.arr.isNotBlank()
        }
        if (explicit.isNotEmpty()) return explicit
        return buildList {
            add(TaJourneyLeg(train = outTrain, dep = outDep, arr = outArr, from = outFrom, to = outTo))
            val hasReturn = retFrom.isNotBlank() || retTo.isNotBlank() ||
                retTrain.isNotBlank() || retDep.isNotBlank() || retArr.isNotBlank()
            if (hasReturn) {
                add(TaJourneyLeg(train = retTrain, dep = retDep, arr = retArr, from = retFrom, to = retTo))
            }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class BreakdownEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val month: String = "",
    val date: String = "",
    val time: String = "",
    val vehicle: String = "",
    val place: String = "",
    val purpose: String = "",
    val amount: Double = 625.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConvEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val month: String = "",
    val date: String = "",
    val fromStn: String = "",
    val toStn: String = "",
    val mode: String = "Bus",
    val km: String = "",
    val amount: Double = 0.0,
    val purpose: String = "OHE कार्य हेतु",
    val includeReturn: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

fun TaEntry.firstDepMinutes(): Int {
    val primary = com.example.util.RailwayFormatters.parseTimeToMinutes(outDep)
    if (primary != null) return primary
    val firstLeg = resolvedLegs().firstOrNull { it.dep.isNotBlank() }?.dep
    return com.example.util.RailwayFormatters.parseTimeToMinutes(firstLeg) ?: Int.MAX_VALUE
}

fun TaEntry.firstArrMinutes(): Int {
    val primary = com.example.util.RailwayFormatters.parseTimeToMinutes(outArr)
    if (primary != null) return primary
    val firstLeg = resolvedLegs().firstOrNull { it.arr.isNotBlank() }?.arr
    return com.example.util.RailwayFormatters.parseTimeToMinutes(firstLeg) ?: Int.MAX_VALUE
}

@JvmName("sortedTaEntriesChronologically")
fun List<TaEntry>.sortedChronologically(): List<TaEntry> = sortedWith(
    compareBy<TaEntry>(
        { it.date },
        { it.firstDepMinutes() },
        { it.firstArrMinutes() },
        { it.createdAt?.seconds ?: Long.MAX_VALUE },
        { it.createdAt?.nanoseconds ?: Int.MAX_VALUE },
        { it.id }
    )
)

@JvmName("sortedBreakdownEntriesChronologically")
fun List<BreakdownEntry>.sortedChronologically(): List<BreakdownEntry> = sortedWith(
    compareBy<BreakdownEntry>(
        { it.date },
        { com.example.util.RailwayFormatters.parseTimeToMinutes(it.time) ?: Int.MAX_VALUE },
        { it.createdAt?.seconds ?: Long.MAX_VALUE },
        { it.createdAt?.nanoseconds ?: Int.MAX_VALUE },
        { it.id }
    )
)

@JvmName("sortedConvEntriesChronologically")
fun List<ConvEntry>.sortedChronologically(): List<ConvEntry> = sortedWith(
    compareBy<ConvEntry>(
        { it.date },
        { it.createdAt?.seconds ?: Long.MAX_VALUE },
        { it.createdAt?.nanoseconds ?: Int.MAX_VALUE },
        { it.id }
    )
)

@Keep
@IgnoreExtraProperties
data class DiaryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val tag: String = DiaryTag.GENERAL.key,
    val location: String = "",
    val note: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DepotRoute(
    val from: String = "NSZ",
    val to: String = "",
    val km: Int = 0,
    val day: Int = 0,
    val night: Int = 0
)

@Keep
@IgnoreExtraProperties
data class DepotList(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val baseFrom: String = "NSZ",
    val routes: List<DepotRoute> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val timeText: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

val DEFAULT_NSZ_ROUTES: List<DepotRoute> = listOf(
    DepotRoute("NSZ", "CHOPRA", 6, 40, 50),
    DepotRoute("NSZ", "SUW STN", 13, 50, 60),
    DepotRoute("NSZ", "BVB IBH", 18, 60, 70),
    DepotRoute("NSZ", "BVB STN", 20, 70, 80),
    DepotRoute("NSZ", "DWG SP", 30, 90, 110),
    DepotRoute("NSZ", "DWG STN", 30, 90, 110),
    DepotRoute("NSZ", "BPL SP", 5, 40, 50),
    DepotRoute("NSZ", "SHRN STN", 12, 50, 60),
    DepotRoute("NSZ", "RKMP", 10, 50, 50),
    DepotRoute("NSZ", "MSO STN", 20, 70, 80),
    DepotRoute("NSZ", "MSO SP", 22, 80, 80),
    DepotRoute("NSZ", "MDDP", 28, 90, 100),
    DepotRoute("NSZ", "ITY", 35, 90, 110),
    DepotRoute("NSZ", "ODG STN", 41, 90, 110),
    DepotRoute("NSZ", "UMARIYA", 40, 90, 110),
    DepotRoute("NSZ", "BKA IBH", 42, 100, 120),
    DepotRoute("NSZ", "BKA STN", 52, 100, 130),
    DepotRoute("NSZ", "CHQ STN", 62, 120, 130),
    DepotRoute("NSZ", "MIG STN", 70, 120, 130),
    DepotRoute("NSZ", "BNI STN", 70, 120, 130),
    DepotRoute("NSZ", "BNI IBH", 75, 120, 130),
    DepotRoute("NSZ", "BQE STN", 23, 80, 100),
    DepotRoute("NSZ", "LC 256", 13, 60, 60),
    DepotRoute("NSZ", "BKA SSP", 45, 100, 100),
    DepotRoute("NSZ", "ODG TSS", 38, 90, 90)
)

const val HELP_DESK_ADMIN_EMAIL = "RNaman28@gmail.com"
const val DEFAULT_HELP_DESK_NOTICE =
    "Official Admin Help Desk • Email: RNaman28@gmail.com • Submit advice below or join Telegram when linked."

fun isHelpDeskAdmin(email: String?): Boolean =
    email != null && email.trim().equals(HELP_DESK_ADMIN_EMAIL, ignoreCase = true)

enum class HelpFeedbackCategory(val key: String, val label: String) {
    FEATURE("FEATURE", "Feature Idea"),
    RULE_FIX("RULE_FIX", "Rule / Slab Fix"),
    CONVEYANCE("CONVEYANCE", "Conveyance Rate"),
    BUG("BUG", "Bug / Sudhar"),
    GENERAL("GENERAL", "General Advice");

    companion object {
        fun fromKey(key: String?): HelpFeedbackCategory =
            entries.firstOrNull { it.key == key } ?: FEATURE
    }
}

enum class HelpFeedbackStatus(val key: String, val label: String) {
    NEW("NEW", "New"),
    REVIEWED("REVIEWED", "Reviewed"),
    PLANNED("PLANNED", "Planned");

    companion object {
        fun fromKey(key: String?): HelpFeedbackStatus =
            entries.firstOrNull { it.key == key } ?: NEW
    }
}

@Keep
@IgnoreExtraProperties
data class HelpDeskConfig(
    val telegramUrl: String = "",
    val telegramHandle: String = "",
    val adminNotice: String = DEFAULT_HELP_DESK_NOTICE,
    val updatedBy: String = HELP_DESK_ADMIN_EMAIL,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HelpDeskPrivateConfig(
    val privateMobile: String = "",
    val updatedBy: String = HELP_DESK_ADMIN_EMAIL,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HelpFeedbackItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val category: String = HelpFeedbackCategory.FEATURE.key,
    val message: String = "",
    val status: String = HelpFeedbackStatus.NEW.key,
    val adminReply: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

sealed interface AiHelpUiState {
    data object Idle : AiHelpUiState
    data object Loading : AiHelpUiState
    data class Streaming(val text: String) : AiHelpUiState
    data class Success(val text: String) : AiHelpUiState
    data class Error(val message: String) : AiHelpUiState
}

@Keep
@IgnoreExtraProperties
data class BillUnitMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val billUnit: String = "",
    val hq: String = "",
    val division: String = "",
    val lastTaMonth: String = "",
    val updatedAt: Timestamp? = null
)

data class BillUnitSummary(
    val billUnit: String,
    val hqSummary: String,
    val divisionSummary: String,
    val totalUsers: Int,
    val activeTaUsers: Int
)

