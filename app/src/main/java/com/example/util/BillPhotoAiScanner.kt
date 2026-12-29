package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.Log
import com.example.model.ConvEntry
import com.example.model.TaEntry
import com.example.model.TaJourneyLeg
import com.example.model.UserProfileDoc
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class ScannedBillType(val key: String, val label: String) {
    AUTO("AUTO", "Auto Detect"),
    TA("TA", "TA (GA 31)"),
    CONV("CONV", "अनुषंगिक (Conv)")
}

data class ScannedBillHeader(
    val name: String = "",
    val nameHindi: String = "",
    val desig: String = "",
    val empid: String = "",
    val branch: String = "",
    val division: String = "",
    val billUnit: String = "",
    val hq: String = "",
    val basic: String = "",
    val rate: Int? = null
) {
    fun hasAnyField(): Boolean =
        name.isNotBlank() ||
            nameHindi.isNotBlank() ||
            desig.isNotBlank() ||
            empid.isNotBlank() ||
            hq.isNotBlank() ||
            division.isNotBlank() ||
            billUnit.isNotBlank() ||
            basic.isNotBlank() ||
            (rate != null && rate > 0)
}

data class ScannedBillResult(
    val billType: ScannedBillType,
    val month: String,
    val header: ScannedBillHeader = ScannedBillHeader(),
    val taEntries: List<TaEntry> = emptyList(),
    val convEntries: List<ConvEntry> = emptyList(),
    val notes: String = ""
) {
    val totalCount: Int
        get() = if (billType == ScannedBillType.CONV) convEntries.size else taEntries.size

    val totalAmount: Double
        get() = if (billType == ScannedBillType.CONV) {
            convEntries.sumOf { if (it.includeReturn) it.amount * 2.0 else it.amount }
        } else {
            taEntries.sumOf { it.amount }
        }
}

sealed interface BillScanUiState {
    data object Idle : BillScanUiState
    data class Scanning(val message: String) : BillScanUiState
    data class Ready(val result: ScannedBillResult) : BillScanUiState
    data class Error(val message: String) : BillScanUiState
}

object BillPhotoAiScanner {
    private const val TAG = "BillPhotoAiScanner"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable", "overloaded", "high demand",
        "resource exhausted", "resource_exhausted", "quota",
        "rate limit", "too many requests", "deadline exceeded"
    )

    private val legSchema = Schema.obj(
        properties = mapOf(
            "train" to Schema.string(description = "Train number, T/W, BY FOOT, or vehicle"),
            "dep" to Schema.string(description = "Departure time HH:mm 24-hour"),
            "arr" to Schema.string(description = "Arrival time HH:mm 24-hour"),
            "from" to Schema.string(description = "Origin station code"),
            "to" to Schema.string(description = "Destination station code")
        ),
        optionalProperties = listOf("train", "dep", "arr", "from", "to")
    )

    private val taEntrySchema = Schema.obj(
        properties = mapOf(
            "date" to Schema.string(description = "Journey date in YYYY-MM-DD format"),
            "legs" to Schema.array(items = legSchema, description = "All journey legs on this row in order"),
            "km" to Schema.string(description = "Distance KM if printed, otherwise empty"),
            "percent" to Schema.integer(description = "TA percentage slab: 0, 30, 70, or 100"),
            "purpose" to Schema.string(description = "Object of journey / purpose"),
            "amount" to Schema.double(description = "Rate/amount claimed for this row"),
            "col11" to Schema.string(description = "Optional column 11 text (distance with private/public conveyance)"),
            "col12" to Schema.string(description = "Optional column 12 text (schedule reference)")
        ),
        optionalProperties = listOf("km", "percent", "purpose", "amount", "col11", "col12")
    )

    private val convEntrySchema = Schema.obj(
        properties = mapOf(
            "date" to Schema.string(description = "Date in YYYY-MM-DD format"),
            "fromStn" to Schema.string(description = "Starting station or place"),
            "toStn" to Schema.string(description = "Destination station or place"),
            "mode" to Schema.string(description = "Travel mode e.g. Bus, Auto, Bike, Shared Auto"),
            "km" to Schema.string(description = "Distance in km if shown"),
            "amount" to Schema.double(description = "ONE-WAY fare amount in rupees"),
            "purpose" to Schema.string(description = "Purpose of journey"),
            "includeReturn" to Schema.boolean(description = "True if the bill shows both outward and return (-- वापसी --) rows for this trip")
        ),
        optionalProperties = listOf("mode", "km", "purpose", "includeReturn")
    )

    private val headerSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Employee name in English if visible"),
            "nameHindi" to Schema.string(description = "Employee name in Hindi if visible"),
            "desig" to Schema.string(description = "Designation e.g. TECH 2"),
            "empid" to Schema.string(description = "PF No. / Employee ID"),
            "branch" to Schema.string(description = "Branch / Dept e.g. TRD"),
            "division" to Schema.string(description = "Division e.g. BHOPAL"),
            "billUnit" to Schema.string(description = "Bill Unit e.g. 3603-243"),
            "hq" to Schema.string(description = "Headquarters station code e.g. ASKN"),
            "basic" to Schema.string(description = "Basic pay if printed"),
            "rate" to Schema.integer(description = "Full 100% daily TA rate in rupees if printed")
        ),
        optionalProperties = listOf(
            "name", "nameHindi", "desig", "empid", "branch",
            "division", "billUnit", "hq", "basic", "rate"
        )
    )

    private val scannedBillSchema = Schema.obj(
        properties = mapOf(
            "billType" to Schema.enumeration(
                values = listOf("TA", "CONV"),
                description = "Detected Indian Railways bill form: TA (GA 31 Travelling Allowance) or CONV (Anushangik / Conveyance Bill)"
            ),
            "month" to Schema.string(description = "Bill month in YYYY-MM format"),
            "header" to headerSchema,
            "taEntries" to Schema.array(items = taEntrySchema, description = "Extracted TA rows if billType is TA"),
            "convEntries" to Schema.array(items = convEntrySchema, description = "Extracted Conveyance rows if billType is CONV"),
            "notes" to Schema.string(description = "Brief note if any field was unclear or handwritten")
        ),
        optionalProperties = listOf("header", "taEntries", "convEntries", "notes")
    )

    private fun createScanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scannedBillSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryScanModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createScanConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackScanModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createScanConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun scanBillImage(
        filePath: String,
        hintType: ScannedBillType,
        fallbackMonth: String,
        defaultRate: Int,
        onStatus: (String) -> Unit = {}
    ): ScannedBillResult {
        val bitmap = decodeScaledBitmapForScan(filePath, maxDimension = 1600)
            ?: throw IllegalStateException("Could not decode the selected photo. Please retake or pick a clearer image.")

        val typeHintText = when (hintType) {
            ScannedBillType.AUTO -> "Auto-detect whether this image is an Indian Railways TA Journal (GA 31 / SRC) or a Conveyance / अनुषंगिक Bill."
            ScannedBillType.TA -> "The user indicates this is an Indian Railways TA Journal (GA 31 / SRC). Extract all rows into taEntries and set billType to \"TA\"."
            ScannedBillType.CONV -> "The user indicates this is an Indian Railways Conveyance / अनुषंगिक Bill. Extract all rows into convEntries and set billType to \"CONV\"."
        }

        val promptText = """
            You are extracting structured rows from an Indian Railways bill photo so it can be reprinted cleanly in the app's exact GA 31 TA or Conveyance (अनुषंगिक) print format.
            $typeHintText

            Rules:
            - Default bill month if not printed clearly: $fallbackMonth.
            - Default full 100% TA daily rate if not printed: $defaultRate.
            - Read EVERY journey row accurately, including handwritten entries, Hindi text, and multi-leg rows.
            - Skip B/F (Brought Forward), C/F (Carried Forward), SUMMARY, total, and signature footer rows — only extract actual journey entries.
            - For TA (GA 31):
              * Put every leg on a row in `legs` in exact vertical order (e.g., outbound 19342, intermediate BY FOOT, return 19341).
              * Format times in 24-hour HH:mm if readable; format dates as YYYY-MM-DD (using bill month/year for partial dates).
              * Keep station codes uppercase (e.g., ASKN, BPL, PIGT, SHDR, ORR, RTWS, NSZ).
              * Snap `percent` to 0, 30, 70, or 100.
              * Include `col11` and `col12` only if values are written in columns 11/12.
            - For Conveyance (अनुषंगिक / CONV):
              * If a trip has an outward row followed by a return row labeled "वापसी" / "RETURN" / same stations reversed on the same date, combine them into ONE `convEntries` item with `includeReturn = true` and `amount` set to the ONE-WAY fare.
              * If it is a single one-way trip with no return row, set `includeReturn = false`.
            - Do NOT invent fake rows. If a cell is unreadable, leave it blank and briefly mention it in `notes`.
        """.trimIndent()

        val prompt = content {
            image(bitmap)
            text(promptText)
        }

        onStatus("Reading bill with AI...")
        try {
            val jsonString = runWithFallback(onStatus) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                throw IllegalStateException("AI returned an empty response for this photo. Please try again with a clearer image.")
            }
            return parseScannedBillJson(
                jsonString = jsonString,
                fallbackMonth = fallbackMonth,
                defaultRate = defaultRate,
                forcedType = hintType.takeIf { it != ScannedBillType.AUTO }
            )
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        onStatus: (String) -> Unit,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryScanModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary scan model timed out; failing over", e)
            onStatus("Still reading bill (switching to fast model)...")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary scan model hit transient failure; failing over", e)
            onStatus("Retrying scan with fast model...")
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackScanModel) }
    }

    internal fun decodeScaledBitmapForScan(filePath: String, maxDimension: Int = 1600): Bitmap? {
        val file = File(filePath)
        if (!file.exists()) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / sampleSize > maxDimension * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(filePath, decodeOpts) ?: return null

        val orientation = runCatching {
            ExifInterface(filePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val rotationDegrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        val maxSide = max(decoded.width, decoded.height).toFloat()
        val scale = if (maxSide > maxDimension) maxDimension / maxSide else 1f
        if (rotationDegrees == 0f && scale >= 0.999f) {
            return decoded
        }

        val matrix = Matrix().apply {
            if (scale < 0.999f) postScale(scale, scale)
            if (rotationDegrees != 0f) postRotate(rotationDegrees)
        }
        val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (transformed !== decoded) {
            decoded.recycle()
        }
        return transformed
    }

    internal fun parseScannedBillJson(
        jsonString: String,
        fallbackMonth: String,
        defaultRate: Int,
        forcedType: ScannedBillType? = null
    ): ScannedBillResult {
        val root = JSONObject(jsonString)
        val rawType = root.optString("billType").trim().uppercase(Locale.US)
        val billType = forcedType ?: if (rawType == "CONV") ScannedBillType.CONV else ScannedBillType.TA
        val month = normalizeMonth(root.optString("month"), fallbackMonth)
        val headerObj = root.optJSONObject("header")
        val header = if (headerObj != null) {
            val parsedRate = if (headerObj.has("rate") && !headerObj.isNull("rate")) {
                headerObj.optInt("rate", 0).takeIf { it > 0 }
            } else null
            ScannedBillHeader(
                name = headerObj.optString("name").trim(),
                nameHindi = headerObj.optString("nameHindi").trim(),
                desig = headerObj.optString("desig").trim(),
                empid = headerObj.optString("empid").trim(),
                branch = headerObj.optString("branch").trim(),
                division = headerObj.optString("division").trim(),
                billUnit = headerObj.optString("billUnit").trim(),
                hq = headerObj.optString("hq").trim().uppercase(Locale.US),
                basic = headerObj.optString("basic").trim(),
                rate = parsedRate
            )
        } else {
            ScannedBillHeader()
        }

        val effectiveRate = (header.rate ?: defaultRate).coerceAtLeast(1)

        val taEntries = if (billType == ScannedBillType.TA) {
            parseTaEntries(root.optJSONArray("taEntries"), month, effectiveRate)
        } else {
            emptyList()
        }

        val convEntries = if (billType == ScannedBillType.CONV) {
            parseConvEntries(root.optJSONArray("convEntries"), month)
        } else {
            emptyList()
        }

        return ScannedBillResult(
            billType = billType,
            month = month,
            header = header,
            taEntries = taEntries,
            convEntries = convEntries,
            notes = root.optString("notes").trim()
        )
    }

    private fun parseTaEntries(arr: JSONArray?, month: String, effectiveRate: Int): List<TaEntry> {
        if (arr == null) return emptyList()
        val result = mutableListOf<TaEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val date = normalizeScanDate(obj.optString("date"), month)
            val entryMonth = if (date.length == 10) date.take(7) else month

            val legsArr = obj.optJSONArray("legs")
            val legs = mutableListOf<TaJourneyLeg>()
            if (legsArr != null) {
                for (j in 0 until legsArr.length()) {
                    val lObj = legsArr.optJSONObject(j) ?: continue
                    val leg = TaJourneyLeg(
                        train = lObj.optString("train").trim(),
                        dep = normalizeTime(lObj.optString("dep")),
                        arr = normalizeTime(lObj.optString("arr")),
                        from = lObj.optString("from").trim().uppercase(Locale.US),
                        to = lObj.optString("to").trim().uppercase(Locale.US)
                    )
                    if (leg.train.isNotBlank() || leg.dep.isNotBlank() || leg.arr.isNotBlank() ||
                        leg.from.isNotBlank() || leg.to.isNotBlank()
                    ) {
                        legs.add(leg)
                    }
                }
            }
            if (legs.isEmpty()) continue

            val firstLeg = legs.first()
            val secondLeg = legs.getOrNull(1)
            val rawPct = obj.optInt("percent", 70)
            val pct = when {
                rawPct >= 85 -> 100
                rawPct >= 50 -> 70
                rawPct >= 15 -> 30
                else -> 0
            }
            val slab = pct / 100.0
            val rawAmount = if (obj.has("amount") && !obj.isNull("amount")) obj.optDouble("amount", 0.0) else 0.0
            val amount = if (rawAmount > 0.0) {
                (rawAmount * 100.0).roundToInt() / 100.0
            } else {
                effectiveRate * slab
            }

            result.add(
                TaEntry(
                    id = "scan_ta_$i",
                    month = entryMonth,
                    date = date,
                    km = obj.optString("km").trim(),
                    slab = slab,
                    percent = pct,
                    purpose = obj.optString("purpose").trim().ifBlank { "OHE MAINTENANCE WORK" },
                    amount = amount,
                    outTrain = firstLeg.train,
                    outDep = firstLeg.dep,
                    outArr = firstLeg.arr,
                    outFrom = firstLeg.from.ifBlank { "-" },
                    outTo = firstLeg.to.ifBlank { "-" },
                    retTrain = secondLeg?.train.orEmpty(),
                    retDep = secondLeg?.dep.orEmpty(),
                    retArr = secondLeg?.arr.orEmpty(),
                    retFrom = secondLeg?.from.orEmpty(),
                    retTo = secondLeg?.to.orEmpty(),
                    legs = legs,
                    col11 = obj.optString("col11").trim(),
                    col12 = obj.optString("col12").trim()
                )
            )
        }
        return result
    }

    private fun parseConvEntries(arr: JSONArray?, month: String): List<ConvEntry> {
        if (arr == null) return emptyList()
        val result = mutableListOf<ConvEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val fromStn = obj.optString("fromStn").trim().uppercase(Locale.US)
            val toStn = obj.optString("toStn").trim().uppercase(Locale.US)
            if (fromStn.isBlank() && toStn.isBlank()) continue
            val date = normalizeScanDate(obj.optString("date"), month)
            val entryMonth = if (date.length == 10) date.take(7) else month
            val amount = obj.optDouble("amount", 0.0).coerceAtLeast(0.0)
            result.add(
                ConvEntry(
                    id = "scan_conv_$i",
                    month = entryMonth,
                    date = date,
                    fromStn = fromStn.ifBlank { "-" },
                    toStn = toStn.ifBlank { "-" },
                    mode = obj.optString("mode").trim().ifBlank { "Bus" },
                    km = obj.optString("km").trim(),
                    amount = amount,
                    purpose = obj.optString("purpose").trim().ifBlank { "OHE कार्य हेतु" },
                    includeReturn = obj.optBoolean("includeReturn", true)
                )
            )
        }
        return result
    }

    internal fun normalizeMonth(raw: String, fallbackMonth: String): String {
        val clean = raw.trim()
        if (Regex("^\\d{4}-\\d{2}$").matches(clean)) return clean
        val slash = Regex("^(\\d{1,2})[/-](\\d{4})$").find(clean)
        if (slash != null) {
            val mm = slash.groupValues[1].toIntOrNull()
            val yyyy = slash.groupValues[2]
            if (mm != null && mm in 1..12) return "%s-%02d".format(Locale.US, yyyy, mm)
        }
        return fallbackMonth.takeIf { Regex("^\\d{4}-\\d{2}$").matches(it) }
            ?: RailwayFormatters.currentYearMonth()
    }

    internal fun normalizeScanDate(raw: String, fallbackMonth: String): String {
        val clean = raw.trim()
        if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(clean)) return clean
        val dmy = Regex("^(\\d{1,2})[/-](\\d{1,2})[/-](\\d{2,4})$").find(clean)
        if (dmy != null) {
            val d = dmy.groupValues[1].toIntOrNull()
            val m = dmy.groupValues[2].toIntOrNull()
            val yRaw = dmy.groupValues[3]
            val y = if (yRaw.length == 2) "20$yRaw" else yRaw
            if (d != null && d in 1..31 && m != null && m in 1..12) {
                return "%s-%02d-%02d".format(Locale.US, y, m, d)
            }
        }
        val dayOnly = Regex("^(\\d{1,2})$").find(clean)?.groupValues?.get(1)?.toIntOrNull()
        if (dayOnly != null && dayOnly in 1..31 && fallbackMonth.length == 7) {
            return "%s-%02d".format(Locale.US, fallbackMonth, dayOnly)
        }
        return "${fallbackMonth}-01"
    }

    private fun normalizeTime(raw: String): String {
        val clean = raw.trim()
        if (clean.isBlank() || clean == "-" || clean == "--") return ""
        val match = Regex("^(\\d{1,2}):(\\d{2})").find(clean) ?: return clean
        val hh = match.groupValues[1].toIntOrNull() ?: return clean
        val mm = match.groupValues[2].toIntOrNull() ?: return clean
        return if (hh in 0..23 && mm in 0..59) {
            "%02d:%02d".format(Locale.US, hh, mm)
        } else {
            clean
        }
    }

    fun mergeProfileWithHeader(base: UserProfileDoc, header: ScannedBillHeader?): UserProfileDoc {
        if (header == null || !header.hasAnyField()) return base
        return base.copy(
            name = header.name.ifBlank { base.name },
            nameHindi = header.nameHindi.ifBlank { base.nameHindi },
            desig = header.desig.ifBlank { base.desig },
            empid = header.empid.ifBlank { base.empid },
            branch = header.branch.ifBlank { base.branch },
            division = header.division.ifBlank { base.division },
            billUnit = header.billUnit.ifBlank { base.billUnit },
            hq = header.hq.ifBlank { base.hq },
            basic = header.basic.ifBlank { base.basic },
            rate = header.rate?.takeIf { it > 0 } ?: base.rate
        )
    }
}
