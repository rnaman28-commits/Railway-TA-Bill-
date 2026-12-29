package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ActivityLog
import com.example.model.BillUnitMember
import com.example.model.BreakdownEntry
import com.example.model.ConvEntry
import com.example.model.DEFAULT_HELP_DESK_NOTICE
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
import com.example.model.TaJourneyLeg
import com.example.model.UserProfileDoc
import com.example.model.sortedChronologically
import com.example.util.RailwayFormatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class RailwayRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> wrapStreamErrors(path: String, upstream: Flow<T>): Flow<T> =
        upstream.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser != null) {
                handleFirestoreError(exceptionToLog, OperationType.LIST, path)
            }
            throw error
        }

    fun observeProfile(userId: String): Flow<UserProfileDoc?> = flow {
        val path = "users/$userId"
        emitAll(
            wrapStreamErrors(
                path,
                db.collection("users").document(userId)
                    .snapshots()
                    .map { snapshot ->
                        if (snapshot.exists()) {
                            snapshot.toObject(
                                UserProfileDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                    }
            )
        )
    }

    fun observeTaEntries(userId: String): Flow<List<TaEntry>> = flow {
        val path = "users/$userId/taEntries"
        emitAll(
            wrapStreamErrors(
                path,
                db.collection("users").document(userId).collection("taEntries")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.documents.mapNotNull { doc ->
                            parseTaEntryDoc(doc)
                        }.sortedChronologically()
                    }
            )
        )
    }

    private fun parseTaEntryDoc(doc: DocumentSnapshot): TaEntry? {
        val parsed = runCatching {
            doc.toObject(
                TaEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
        }.getOrNull()
        if (parsed != null) {
            val normalizedMonth = parsed.month.ifBlank {
                if (parsed.date.length >= 7) parsed.date.take(7) else ""
            }
            return if (normalizedMonth != parsed.month) parsed.copy(month = normalizedMonth) else parsed
        }
        val date = doc.getString("date").orEmpty()
        val month = doc.getString("month").orEmpty().ifBlank {
            if (date.length >= 7) date.take(7) else ""
        }
        val rawLegs = (doc.get("legs") as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            TaJourneyLeg(
                train = m["train"]?.toString().orEmpty(),
                dep = m["dep"]?.toString().orEmpty(),
                arr = m["arr"]?.toString().orEmpty(),
                from = m["from"]?.toString().orEmpty(),
                to = m["to"]?.toString().orEmpty()
            )
        }.orEmpty()
        return TaEntry(
            id = doc.id,
            userId = doc.getString("userId").orEmpty(),
            month = month,
            date = date,
            km = doc.getString("km").orEmpty(),
            slab = (doc.get("slab") as? Number)?.toDouble() ?: 0.7,
            percent = (doc.get("percent") as? Number)?.toInt() ?: 70,
            purpose = doc.getString("purpose").orEmpty(),
            amount = (doc.get("amount") as? Number)?.toDouble() ?: 0.0,
            outTrain = doc.getString("outTrain").orEmpty(),
            outDep = doc.getString("outDep").orEmpty(),
            outArr = doc.getString("outArr").orEmpty(),
            outFrom = doc.getString("outFrom").orEmpty(),
            outTo = doc.getString("outTo").orEmpty(),
            retTrain = doc.getString("retTrain").orEmpty(),
            retDep = doc.getString("retDep").orEmpty(),
            retArr = doc.getString("retArr").orEmpty(),
            retFrom = doc.getString("retFrom").orEmpty(),
            retTo = doc.getString("retTo").orEmpty(),
            legs = rawLegs,
            col11 = doc.getString("col11").orEmpty(),
            col12 = doc.getString("col12").orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    fun observeBreakdownEntries(userId: String): Flow<List<BreakdownEntry>> = flow {
        val path = "users/$userId/breakdownEntries"
        emitAll(
            wrapStreamErrors(
                path,
                db.collection("users").document(userId).collection("breakdownEntries")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            BreakdownEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedChronologically()
                    }
            )
        )
    }

    fun observeConvEntries(userId: String): Flow<List<ConvEntry>> = flow {
        val path = "users/$userId/convEntries"
        emitAll(
            wrapStreamErrors(
                path,
                db.collection("users").document(userId).collection("convEntries")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            ConvEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedChronologically()
                    }
            )
        )
    }

    fun observeDiaryEntries(userId: String): Flow<List<DiaryEntry>> = flow {
        val path = "users/$userId/diaryEntries"
        emitAll(
            wrapStreamErrors(
                path,
                db.collection("users").document(userId).collection("diaryEntries")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            DiaryEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.date }
                    }
            )
        )
    }

    fun observeDepotLists(userId: String): Flow<List<DepotList>> = flow {
        val path = "users/$userId/depotLists"
        emitAll(
            wrapStreamErrors(
                path,
                db.collection("users").document(userId).collection("depotLists")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            DepotList::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
            )
        )
    }

    fun observeActivityLogs(userId: String): Flow<List<ActivityLog>> = flow {
        val path = "users/$userId/activityLogs"
        emitAll(
            wrapStreamErrors(
                path,
                db.collection("users").document(userId).collection("activityLogs")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(60)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            ActivityLog::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
            )
        )
    }

    suspend fun ensureInitialSetup(displayName: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val userRef = db.collection("users").document(uid)
        return try {
            val snap = userRef.get().await()
            val currentMonth = RailwayFormatters.currentYearMonth()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to (displayName ?: "").take(120),
                    "nameHindi" to "",
                    "desig" to "",
                    "empid" to "",
                    "payLevel" to PayLevelOption.L1_5.key,
                    "rate" to 625,
                    "basic" to "",
                    "payScale" to "Level-4 / 2400/-",
                    "branch" to "TRD",
                    "hq" to "",
                    "division" to "",
                    "billUnit" to "",
                    "activeMonth" to currentMonth,
                    "activeDepotId" to "NSZ_DEFAULT",
                    "fareShift" to "DAY",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()
            }
            val nszRef = userRef.collection("depotLists").document("NSZ_DEFAULT")
            val nszSnap = nszRef.get().await()
            if (!nszSnap.exists()) {
                val routesPayload = DEFAULT_NSZ_ROUTES.map { r ->
                    mapOf("from" to r.from, "to" to r.to, "km" to r.km, "day" to r.day, "night" to r.night)
                }
                nszRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to "NSZ Rate List (Default)",
                        "baseFrom" to "NSZ",
                        "routes" to routesPayload,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveProfile(profile: UserProfileDoc): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val safeRate = profile.rate.coerceIn(1, 50000)
            val safeMonth = if (profile.activeMonth.length == 7) profile.activeMonth else RailwayFormatters.currentYearMonth()
            val safeShift = if (profile.fareShift in listOf("DAY", "NIGHT")) profile.fareShift else "DAY"
            val safeDepot = profile.activeDepotId.ifBlank { "NSZ_DEFAULT" }.take(80)
            val safeBillUnit = normalizeBillUnit(profile.billUnit)

            val snap = ref.get().await()
            if (!snap.exists()) {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "name" to profile.name.take(120),
                    "nameHindi" to profile.nameHindi.take(120),
                    "desig" to profile.desig.take(120),
                    "empid" to profile.empid.take(60),
                    "payLevel" to profile.payLevel,
                    "rate" to safeRate,
                    "basic" to profile.basic.take(30),
                    "payScale" to profile.payScale.take(60),
                    "branch" to profile.branch.take(60),
                    "hq" to profile.hq.take(80),
                    "division" to profile.division.take(80),
                    "billUnit" to safeBillUnit,
                    "activeMonth" to safeMonth,
                    "activeDepotId" to safeDepot,
                    "fareShift" to safeShift,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profile.photoUri?.takeIf { it.isNotBlank() }?.let { createMap["photoUri"] = it.take(500) }
                ref.set(createMap).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "name" to profile.name.take(120),
                    "nameHindi" to profile.nameHindi.take(120),
                    "desig" to profile.desig.take(120),
                    "empid" to profile.empid.take(60),
                    "payLevel" to profile.payLevel,
                    "rate" to safeRate,
                    "basic" to profile.basic.take(30),
                    "payScale" to profile.payScale.take(60),
                    "branch" to profile.branch.take(60),
                    "hq" to profile.hq.take(80),
                    "division" to profile.division.take(80),
                    "billUnit" to safeBillUnit,
                    "activeMonth" to safeMonth,
                    "activeDepotId" to safeDepot,
                    "fareShift" to safeShift,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profile.photoUri?.takeIf { it.isNotBlank() }?.let { updateMap["photoUri"] = it.take(500) }
                ref.update(updateMap).await()
            }
            syncBillUnitMember(
                uid = uid,
                billUnit = safeBillUnit,
                hq = profile.hq.trim().take(80),
                division = profile.division.trim().take(80)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferenceFields(
        activeMonth: String? = null,
        activeDepotId: String? = null,
        fareShift: String? = null,
        payLevel: String? = null,
        rate: Int? = null
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            activeMonth?.takeIf { it.length == 7 }?.let { updates["activeMonth"] = it }
            activeDepotId?.takeIf { it.isNotBlank() }?.let { updates["activeDepotId"] = it.take(80) }
            fareShift?.takeIf { it in listOf("DAY", "NIGHT") }?.let { updates["fareShift"] = it }
            payLevel?.let { updates["payLevel"] = it }
            rate?.let { updates["rate"] = it.coerceIn(1, 50000) }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addTaEntry(entry: TaEntry): Result<Unit> {
        var docPath = "users/unknown/taEntries"
        return try {
            val uid = requireUserId()
            require(entry.date.length == 10 && entry.month.length == 7) { "Invalid TA date/month" }
            require(entry.outFrom.isNotBlank() && entry.outTo.isNotBlank()) { "From & To stations required" }
            val ref = db.collection("users").document(uid).collection("taEntries").document()
            docPath = ref.path
            val legsPayload = entry.resolvedLegs().take(10).map { leg ->
                mapOf(
                    "train" to leg.train.trim().take(60),
                    "dep" to leg.dep.trim().take(16),
                    "arr" to leg.arr.trim().take(16),
                    "from" to leg.from.trim().take(40),
                    "to" to leg.to.trim().take(40)
                )
            }
            val payload = mapOf(
                "userId" to uid,
                "month" to entry.month,
                "date" to entry.date,
                "km" to entry.km.take(16),
                "slab" to entry.slab.coerceIn(0.0, 1.0),
                "percent" to entry.percent,
                "purpose" to entry.purpose.take(250),
                "amount" to entry.amount.coerceIn(0.0, 50000.0),
                "outTrain" to entry.outTrain.take(60),
                "outDep" to entry.outDep.take(16),
                "outArr" to entry.outArr.take(16),
                "outFrom" to entry.outFrom.take(40),
                "outTo" to entry.outTo.take(40),
                "retTrain" to entry.retTrain.take(60),
                "retDep" to entry.retDep.take(16),
                "retArr" to entry.retArr.take(16),
                "retFrom" to entry.retFrom.take(40),
                "retTo" to entry.retTo.take(40),
                "legs" to legsPayload,
                "col11" to entry.col11.trim().take(80),
                "col12" to entry.col12.trim().take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            markBillUnitTaActive(uid, entry.month)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTaEntry(entry: TaEntry): Result<Unit> {
        var docPath = "users/unknown/taEntries/${entry.id}"
        return try {
            val uid = requireUserId()
            require(entry.id.isNotBlank()) { "TA entry ID missing" }
            require(entry.date.length == 10 && entry.month.length == 7) { "Invalid TA date/month" }
            require(entry.outFrom.isNotBlank() && entry.outTo.isNotBlank()) { "From & To stations required" }
            val ref = db.collection("users").document(uid).collection("taEntries").document(entry.id)
            docPath = ref.path
            val legsPayload = entry.resolvedLegs().take(10).map { leg ->
                mapOf(
                    "train" to leg.train.trim().take(60),
                    "dep" to leg.dep.trim().take(16),
                    "arr" to leg.arr.trim().take(16),
                    "from" to leg.from.trim().take(40),
                    "to" to leg.to.trim().take(40)
                )
            }
            val updates = mapOf(
                "month" to entry.month,
                "date" to entry.date,
                "km" to entry.km.take(16),
                "slab" to entry.slab.coerceIn(0.0, 1.0),
                "percent" to entry.percent,
                "purpose" to entry.purpose.take(250),
                "amount" to entry.amount.coerceIn(0.0, 50000.0),
                "outTrain" to entry.outTrain.take(60),
                "outDep" to entry.outDep.take(16),
                "outArr" to entry.outArr.take(16),
                "outFrom" to entry.outFrom.take(40),
                "outTo" to entry.outTo.take(40),
                "retTrain" to entry.retTrain.take(60),
                "retDep" to entry.retDep.take(16),
                "retArr" to entry.retArr.take(16),
                "retFrom" to entry.retFrom.take(40),
                "retTo" to entry.retTo.take(40),
                "legs" to legsPayload,
                "col11" to entry.col11.trim().take(80),
                "col12" to entry.col12.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            markBillUnitTaActive(uid, entry.month)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recalculateMonthTaAmounts(month: String, newRate: Int, entries: List<TaEntry>): Result<Unit> {
        var docPath = "users/unknown/taEntries"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            entries.filter { it.month == month && it.id.isNotBlank() }.forEach { item ->
                val ref = db.collection("users").document(uid).collection("taEntries").document(item.id)
                docPath = ref.path
                batch.update(
                    ref,
                    mapOf(
                        "amount" to (newRate * item.slab).coerceIn(0.0, 50000.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTaEntry(entryId: String): Result<Unit> =
        deleteSubcollectionDoc("taEntries", entryId)

    suspend fun addBreakdownEntry(entry: BreakdownEntry): Result<Unit> {
        var docPath = "users/unknown/breakdownEntries"
        return try {
            val uid = requireUserId()
            require(entry.place.isNotBlank() && entry.purpose.isNotBlank()) { "Place and Purpose required" }
            val ref = db.collection("users").document(uid).collection("breakdownEntries").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "month" to entry.month,
                    "date" to entry.date,
                    "time" to entry.time.take(16),
                    "vehicle" to entry.vehicle.take(60),
                    "place" to entry.place.take(80),
                    "purpose" to entry.purpose.take(250),
                    "amount" to entry.amount.coerceIn(0.0, 50000.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            markBillUnitTaActive(uid, entry.month)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBreakdownEntry(entryId: String): Result<Unit> =
        deleteSubcollectionDoc("breakdownEntries", entryId)

    suspend fun addConvEntry(entry: ConvEntry): Result<Unit> {
        var docPath = "users/unknown/convEntries"
        return try {
            val uid = requireUserId()
            require(entry.fromStn.isNotBlank() && entry.toStn.isNotBlank()) { "From & To required" }
            val ref = db.collection("users").document(uid).collection("convEntries").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "month" to entry.month,
                    "date" to entry.date,
                    "fromStn" to entry.fromStn.take(50),
                    "toStn" to entry.toStn.take(50),
                    "mode" to entry.mode.ifBlank { "Bus" }.take(40),
                    "km" to entry.km.take(16),
                    "amount" to entry.amount.coerceIn(0.0, 50000.0),
                    "purpose" to entry.purpose.take(250),
                    "includeReturn" to entry.includeReturn,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteConvEntry(entryId: String): Result<Unit> =
        deleteSubcollectionDoc("convEntries", entryId)

    suspend fun addDiaryEntry(entry: DiaryEntry): Result<Unit> {
        var docPath = "users/unknown/diaryEntries"
        return try {
            val uid = requireUserId()
            require(entry.note.isNotBlank() && entry.date.length == 10) { "Date and Note required" }
            val ref = db.collection("users").document(uid).collection("diaryEntries").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "date" to entry.date,
                    "tag" to entry.tag,
                    "location" to entry.location.take(150),
                    "note" to entry.note.take(2000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDiaryEntry(entryId: String): Result<Unit> =
        deleteSubcollectionDoc("diaryEntries", entryId)

    suspend fun saveDepotList(depot: DepotList, isNew: Boolean = false): Result<String> {
        var docPath = "users/unknown/depotLists"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("depotLists")
            val docRef = if (isNew || depot.id.isBlank()) col.document() else col.document(depot.id)
            docPath = docRef.path
            val routesPayload = depot.routes.take(200).map { r ->
                mapOf("from" to r.from, "to" to r.to, "km" to r.km, "day" to r.day, "night" to r.night)
            }
            val exists = if (isNew) false else docRef.get().await().exists()
            if (!exists) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to depot.title.ifBlank { "Custom Rate List" }.take(100),
                        "baseFrom" to depot.baseFrom.ifBlank { "STN" }.take(30),
                        "routes" to routesPayload,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to depot.title.ifBlank { "Custom Rate List" }.take(100),
                        "baseFrom" to depot.baseFrom.ifBlank { "STN" }.take(30),
                        "routes" to routesPayload,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDepotList(depotId: String): Result<Unit> =
        deleteSubcollectionDoc("depotLists", depotId)

    suspend fun addActivityLog(text: String): Result<Unit> {
        var docPath = "users/unknown/activityLogs"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("activityLogs").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "timeText" to RailwayFormatters.currentTimeDisplay(),
                    "text" to text.take(250),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearActivityLogs(logs: List<ActivityLog>): Result<Unit> {
        var docPath = "users/unknown/activityLogs"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            logs.filter { it.id.isNotBlank() }.forEach { log ->
                val ref = db.collection("users").document(uid).collection("activityLogs").document(log.id)
                docPath = ref.path
                batch.delete(ref)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearMonthEntries(
        month: String,
        taEntries: List<TaEntry>,
        breakdownEntries: List<BreakdownEntry>,
        convEntries: List<ConvEntry>
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)
            docPath = userDoc.path
            val batch = db.batch()
            taEntries.filter { it.month == month && it.id.isNotBlank() }.forEach {
                batch.delete(userDoc.collection("taEntries").document(it.id))
            }
            breakdownEntries.filter { it.month == month && it.id.isNotBlank() }.forEach {
                batch.delete(userDoc.collection("breakdownEntries").document(it.id))
            }
            convEntries.filter { it.month == month && it.id.isNotBlank() }.forEach {
                batch.delete(userDoc.collection("convEntries").document(it.id))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun deleteSubcollectionDoc(subcollection: String, docId: String): Result<Unit> {
        var docPath = "users/unknown/$subcollection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val ref = db.collection("users").document(uid).collection(subcollection).document(docId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun exportAllDataToJson(
        profile: UserProfileDoc,
        taEntries: List<TaEntry>,
        breakdownEntries: List<BreakdownEntry>,
        convEntries: List<ConvEntry>,
        diaryEntries: List<DiaryEntry>,
        depotLists: List<DepotList>
    ): String {
        val root = JSONObject()
        root.put("month", profile.activeMonth)
        root.put("fareShift", profile.fareShift)
        root.put("activeDepotId", profile.activeDepotId)
        root.put("profile", JSONObject().apply {
            put("name", profile.name)
            put("nameHindi", profile.nameHindi)
            put("desig", profile.desig)
            put("empid", profile.empid)
            put("payLevel", profile.payLevel)
            put("rate", profile.rate)
            put("basic", profile.basic)
            put("payScale", profile.payScale)
            put("branch", profile.branch)
            put("hq", profile.hq)
            put("division", profile.division)
            put("billUnit", profile.billUnit)
        })
        root.put("taEntries", JSONArray().apply {
            taEntries.forEach { t ->
                put(JSONObject().apply {
                    put("month", t.month)
                    put("date", t.date)
                    put("km", t.km)
                    put("slab", t.slab)
                    put("percent", t.percent)
                    put("purpose", t.purpose)
                    put("amount", t.amount)
                    put("outTrain", t.outTrain)
                    put("outDep", t.outDep)
                    put("outArr", t.outArr)
                    put("outFrom", t.outFrom)
                    put("outTo", t.outTo)
                    put("retTrain", t.retTrain)
                    put("retDep", t.retDep)
                    put("retArr", t.retArr)
                    put("retFrom", t.retFrom)
                    put("retTo", t.retTo)
                    put("col11", t.col11)
                    put("col12", t.col12)
                    put("legs", JSONArray().apply {
                        t.resolvedLegs().forEach { leg ->
                            put(JSONObject().apply {
                                put("train", leg.train)
                                put("dep", leg.dep)
                                put("arr", leg.arr)
                                put("from", leg.from)
                                put("to", leg.to)
                            })
                        }
                    })
                })
            }
        })
        root.put("breakdownEntries", JSONArray().apply {
            breakdownEntries.forEach { b ->
                put(JSONObject().apply {
                    put("month", b.month)
                    put("date", b.date)
                    put("time", b.time)
                    put("vehicle", b.vehicle)
                    put("place", b.place)
                    put("purpose", b.purpose)
                    put("amount", b.amount)
                })
            }
        })
        root.put("convEntries", JSONArray().apply {
            convEntries.forEach { c ->
                put(JSONObject().apply {
                    put("month", c.month)
                    put("date", c.date)
                    put("fromStn", c.fromStn)
                    put("toStn", c.toStn)
                    put("mode", c.mode)
                    put("km", c.km)
                    put("amount", c.amount)
                    put("purpose", c.purpose)
                    put("includeReturn", c.includeReturn)
                })
            }
        })
        root.put("diaryEntries", JSONArray().apply {
            diaryEntries.forEach { d ->
                put(JSONObject().apply {
                    put("date", d.date)
                    put("tag", d.tag)
                    put("location", d.location)
                    put("note", d.note)
                })
            }
        })
        root.put("depotLists", JSONArray().apply {
            depotLists.forEach { dl ->
                put(JSONObject().apply {
                    put("title", dl.title)
                    put("baseFrom", dl.baseFrom)
                    put("routes", JSONArray().apply {
                        dl.routes.forEach { r ->
                            put(JSONObject().apply {
                                put("from", r.from)
                                put("to", r.to)
                                put("km", r.km)
                                put("day", r.day)
                                put("night", r.night)
                            })
                        }
                    })
                })
            }
        })
        return root.toString(2)
    }

    suspend fun importAllDataFromJson(jsonText: String): Result<Int> {
        return try {
            val uid = requireUserId()
            val root = JSONObject(jsonText)
            var count = 0

            root.optJSONObject("profile")?.let { pObj ->
                val p = UserProfileDoc(
                    userId = uid,
                    name = pObj.optString("name", ""),
                    nameHindi = pObj.optString("nameHindi", ""),
                    desig = pObj.optString("desig", ""),
                    empid = pObj.optString("empid", ""),
                    payLevel = pObj.optString("payLevel", PayLevelOption.L1_5.key),
                    rate = pObj.optInt("rate", 625),
                    basic = pObj.optString("basic", ""),
                    payScale = pObj.optString("payScale", "Level-4 / 2400/-"),
                    branch = pObj.optString("branch", "TRD"),
                    hq = pObj.optString("hq", ""),
                    division = pObj.optString("division", ""),
                    billUnit = pObj.optString("billUnit", ""),
                    activeMonth = root.optString("month", RailwayFormatters.currentYearMonth()),
                    activeDepotId = root.optString("activeDepotId", "NSZ_DEFAULT"),
                    fareShift = root.optString("fareShift", "DAY")
                )
                saveProfile(p)
            }

            val taArr = root.optJSONArray("taEntries")
            if (taArr != null) {
                for (i in 0 until taArr.length()) {
                    val o = taArr.getJSONObject(i)
                    val date = o.optString("date", "")
                    if (date.length == 10) {
                        val legsArr = o.optJSONArray("legs")
                        val parsedLegs = if (legsArr != null) {
                            buildList {
                                for (j in 0 until legsArr.length()) {
                                    val lo = legsArr.optJSONObject(j) ?: continue
                                    add(
                                        TaJourneyLeg(
                                            train = lo.optString("train", ""),
                                            dep = lo.optString("dep", ""),
                                            arr = lo.optString("arr", ""),
                                            from = lo.optString("from", ""),
                                            to = lo.optString("to", "")
                                        )
                                    )
                                }
                            }
                        } else emptyList()
                        addTaEntry(
                            TaEntry(
                                month = o.optString("month", date.take(7)),
                                date = date,
                                km = o.optString("km", ""),
                                slab = o.optDouble("slab", 0.7),
                                percent = o.optInt("percent", 70),
                                purpose = o.optString("purpose", ""),
                                amount = o.optDouble("amount", 0.0),
                                outTrain = o.optString("outTrain", ""),
                                outDep = o.optString("outDep", ""),
                                outArr = o.optString("outArr", ""),
                                outFrom = o.optString("outFrom", "HQ"),
                                outTo = o.optString("outTo", "SITE"),
                                retTrain = o.optString("retTrain", ""),
                                retDep = o.optString("retDep", ""),
                                retArr = o.optString("retArr", ""),
                                retFrom = o.optString("retFrom", ""),
                                retTo = o.optString("retTo", ""),
                                legs = parsedLegs,
                                col11 = o.optString("col11", ""),
                                col12 = o.optString("col12", "")
                            )
                        )
                        count++
                    }
                }
            }

            val bdArr = root.optJSONArray("breakdownEntries")
            if (bdArr != null) {
                for (i in 0 until bdArr.length()) {
                    val o = bdArr.getJSONObject(i)
                    val date = o.optString("date", "")
                    if (date.length == 10) {
                        addBreakdownEntry(
                            BreakdownEntry(
                                month = o.optString("month", date.take(7)),
                                date = date,
                                time = o.optString("time", ""),
                                vehicle = o.optString("vehicle", "B/D"),
                                place = o.optString("place", "SITE"),
                                purpose = o.optString("purpose", "FAULT ATTEND"),
                                amount = o.optDouble("amount", 625.0)
                            )
                        )
                        count++
                    }
                }
            }

            val convArr = root.optJSONArray("convEntries")
            if (convArr != null) {
                for (i in 0 until convArr.length()) {
                    val o = convArr.getJSONObject(i)
                    val date = o.optString("date", "")
                    if (date.length == 10) {
                        addConvEntry(
                            ConvEntry(
                                month = o.optString("month", date.take(7)),
                                date = date,
                                fromStn = o.optString("fromStn", "NSZ"),
                                toStn = o.optString("toStn", "SITE"),
                                mode = o.optString("mode", "Bus"),
                                km = o.optString("km", ""),
                                amount = o.optDouble("amount", 0.0),
                                purpose = o.optString("purpose", "OHE कार्य हेतु"),
                                includeReturn = o.optBoolean("includeReturn", true)
                            )
                        )
                        count++
                    }
                }
            }

            val diaryArr = root.optJSONArray("diaryEntries")
            if (diaryArr != null) {
                for (i in 0 until diaryArr.length()) {
                    val o = diaryArr.getJSONObject(i)
                    val date = o.optString("date", "")
                    val note = o.optString("note", "")
                    if (date.length == 10 && note.isNotBlank()) {
                        addDiaryEntry(
                            DiaryEntry(
                                date = date,
                                tag = o.optString("tag", "GENERAL"),
                                location = o.optString("location", ""),
                                note = note
                            )
                        )
                        count++
                    }
                }
            }

            val depotArr = root.optJSONArray("depotLists")
            if (depotArr != null) {
                for (i in 0 until depotArr.length()) {
                    val o = depotArr.getJSONObject(i)
                    val title = o.optString("title", "")
                    if (title.isNotBlank() && !title.contains("Default")) {
                        val routesJson = o.optJSONArray("routes")
                        val routes = mutableListOf<DepotRoute>()
                        if (routesJson != null) {
                            for (j in 0 until routesJson.length()) {
                                val r = routesJson.getJSONObject(j)
                                routes.add(
                                    DepotRoute(
                                        from = r.optString("from", "STN"),
                                        to = r.optString("to", ""),
                                        km = r.optInt("km", 0),
                                        day = r.optInt("day", 0),
                                        night = r.optInt("night", 0)
                                    )
                                )
                            }
                        }
                        saveDepotList(
                            DepotList(
                                title = title,
                                baseFrom = o.optString("baseFrom", "STN"),
                                routes = routes
                            ),
                            isNew = true
                        )
                        count++
                    }
                }
            }

            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeHelpDeskConfig(): Flow<HelpDeskConfig> = flow {
        val path = "appConfig/helpDesk"
        emitAll(
            wrapStreamErrors(
                path,
                db.collection("appConfig").document("helpDesk")
                    .snapshots()
                    .map { snapshot ->
                        if (snapshot.exists()) {
                            val loaded = snapshot.toObject(
                                HelpDeskConfig::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                            if (loaded == null) {
                                HelpDeskConfig()
                            } else {
                                val safeUrl = if (isPhoneTelegramUrl(loaded.telegramUrl)) "" else loaded.telegramUrl
                                val safeHandle = if (containsPhoneDigits(loaded.telegramHandle)) "" else loaded.telegramHandle
                                val safeNotice = if (containsPhoneDigits(loaded.adminNotice)) DEFAULT_HELP_DESK_NOTICE else loaded.adminNotice
                                loaded.copy(
                                    telegramUrl = safeUrl,
                                    telegramHandle = safeHandle,
                                    adminNotice = safeNotice.ifBlank { DEFAULT_HELP_DESK_NOTICE }
                                )
                            }
                        } else {
                            HelpDeskConfig()
                        }
                    }
            )
        )
    }

    suspend fun saveHelpDeskConfig(
        telegramUrl: String,
        telegramHandle: String,
        adminNotice: String
    ): Result<Unit> {
        val path = "appConfig/helpDesk"
        return try {
            requireUserId()
            val adminEmail = auth.currentUser?.email.orEmpty().take(120)
            val normalizedUrl = normalizeTelegramUrl(telegramUrl)
            require(!isPhoneTelegramUrl(normalizedUrl) && !containsPhoneDigits(telegramUrl)) {
                "For privacy, use a Telegram @username or Group/Channel invite link instead of a mobile number."
            }
            require(!containsPhoneDigits(telegramHandle)) {
                "Do not put a mobile number in the display handle; use @ChannelName instead."
            }
            val payload = mapOf(
                "telegramUrl" to normalizedUrl.take(300),
                "telegramHandle" to telegramHandle.trim().take(80),
                "adminNotice" to adminNotice.trim().take(500),
                "updatedBy" to adminEmail,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("appConfig").document("helpDesk").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeHelpDeskPrivateConfig(): Flow<HelpDeskPrivateConfig> = flow {
        val path = "appConfig/helpDeskPrivate"
        emitAll(
            wrapStreamErrors(
                path,
                db.collection("appConfig").document("helpDeskPrivate")
                    .snapshots()
                    .map { snapshot ->
                        if (snapshot.exists()) {
                            snapshot.toObject(
                                HelpDeskPrivateConfig::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            ) ?: HelpDeskPrivateConfig()
                        } else {
                            HelpDeskPrivateConfig()
                        }
                    }
            )
        )
    }

    suspend fun saveHelpDeskPrivateConfig(rawMobile: String): Result<Unit> {
        val path = "appConfig/helpDeskPrivate"
        return try {
            requireUserId()
            val adminEmail = auth.currentUser?.email.orEmpty().take(120)
            val normalized = normalizePrivateMobile(rawMobile)
            val payload = mapOf(
                "privateMobile" to normalized,
                "updatedBy" to adminEmail,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("appConfig").document("helpDeskPrivate").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeHelpFeedback(userId: String, isAdmin: Boolean): Flow<List<HelpFeedbackItem>> = flow {
        val path = "helpFeedback"
        val query = if (isAdmin) {
            db.collection("helpFeedback")
        } else {
            db.collection("helpFeedback").whereEqualTo("userId", userId)
        }
        emitAll(
            wrapStreamErrors(
                path,
                query.snapshots().map { snapshot ->
                    snapshot.toObjects(
                        HelpFeedbackItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
            )
        )
    }

    suspend fun submitHelpFeedback(
        userName: String,
        userEmail: String,
        category: String,
        message: String
    ): Result<Unit> {
        var path = "helpFeedback"
        return try {
            val uid = requireUserId()
            val cleanMsg = message.trim().take(1500)
            require(cleanMsg.isNotBlank()) { "Please enter your advice or feedback message." }
            val ref = db.collection("helpFeedback").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "userName" to userName.trim().take(120),
                    "userEmail" to userEmail.trim().take(120),
                    "category" to category,
                    "message" to cleanMsg,
                    "status" to HelpFeedbackStatus.NEW.key,
                    "adminReply" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHelpFeedback(
        feedbackId: String,
        status: HelpFeedbackStatus,
        adminReply: String
    ): Result<Unit> {
        var path = "helpFeedback/$feedbackId"
        return try {
            requireUserId()
            require(feedbackId.isNotBlank()) { "Feedback ID missing" }
            val ref = db.collection("helpFeedback").document(feedbackId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to status.key,
                    "adminReply" to adminReply.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHelpFeedback(feedbackId: String): Result<Unit> {
        var path = "helpFeedback/$feedbackId"
        return try {
            requireUserId()
            require(feedbackId.isNotBlank()) { "Feedback ID missing" }
            val ref = db.collection("helpFeedback").document(feedbackId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun isPhoneTelegramUrl(url: String): Boolean =
        Regex("^https://t\\.me/\\+?\\d{7,15}$").matches(url.trim())

    private fun containsPhoneDigits(text: String): Boolean =
        Regex("\\+?\\d[\\d\\s\\-]{6,16}\\d").containsMatchIn(text.trim())

    private fun normalizeTelegramUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val noSpaces = trimmed.replace(" ", "")
        return when {
            noSpaces.startsWith("https://t.me/") -> noSpaces
            noSpaces.startsWith("http://t.me/") -> "https://" + noSpaces.removePrefix("http://")
            noSpaces.startsWith("https://telegram.me/") -> "https://t.me/" + noSpaces.removePrefix("https://telegram.me/")
            noSpaces.startsWith("http://telegram.me/") -> "https://t.me/" + noSpaces.removePrefix("http://telegram.me/")
            noSpaces.startsWith("t.me/") -> "https://$noSpaces"
            noSpaces.startsWith("@") -> "https://t.me/${noSpaces.removePrefix("@")}"
            else -> "https://t.me/$noSpaces"
        }
    }

    private fun normalizePrivateMobile(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val cleaned = trimmed.replace(Regex("[\\s\\-()]+"), "")
        val normalized = when {
            cleaned.startsWith("+") -> cleaned
            cleaned.matches(Regex("^[0-9]{10}$")) -> "+91$cleaned"
            else -> cleaned
        }
        require(normalized.matches(Regex("^\\+?[0-9]{10,15}$"))) {
            "Please enter a valid 10-digit or +91 mobile number (e.g. 9876543210 or +919876543210)."
        }
        return normalized
    }

    fun observeAllBillUnitMembers(): Flow<List<BillUnitMember>> = flow {
        val path = "billUnitMembers"
        emitAll(
            wrapStreamErrors(
                path,
                db.collection("billUnitMembers")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            BillUnitMember::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
            )
        )
    }

    fun observeDepotBillUnitMembers(billUnit: String): Flow<List<BillUnitMember>> = flow {
        val normalized = normalizeBillUnit(billUnit)
        if (normalized.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "billUnitMembers"
        emitAll(
            wrapStreamErrors(
                path,
                db.collection("billUnitMembers")
                    .whereEqualTo("billUnit", normalized)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            BillUnitMember::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
            )
        )
    }

    private fun normalizeBillUnit(raw: String): String =
        raw.trim().uppercase().replace(" ", "").take(30)

    private suspend fun syncBillUnitMember(
        uid: String,
        billUnit: String,
        hq: String,
        division: String
    ) {
        runCatching {
            val memberRef = db.collection("billUnitMembers").document(uid)
            if (billUnit.isBlank()) {
                val snap = memberRef.get().await()
                if (snap.exists()) {
                    memberRef.delete().await()
                }
                return
            }
            val existingMember = memberRef.get().await()
            var lastTaMonth = existingMember.getString("lastTaMonth").orEmpty()
            if (lastTaMonth.isBlank()) {
                val latestTa = db.collection("users").document(uid).collection("taEntries")
                    .get().await().documents.mapNotNull { it.getString("month") }
                    .filter { it.length == 7 }.maxOrNull().orEmpty()
                val latestBd = db.collection("users").document(uid).collection("breakdownEntries")
                    .get().await().documents.mapNotNull { it.getString("month") }
                    .filter { it.length == 7 }.maxOrNull().orEmpty()
                lastTaMonth = listOf(latestTa, latestBd).filter { it.length == 7 }.maxOrNull().orEmpty()
            }
            memberRef.set(
                mapOf(
                    "userId" to uid,
                    "billUnit" to billUnit,
                    "hq" to hq,
                    "division" to division,
                    "lastTaMonth" to lastTaMonth,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private suspend fun markBillUnitTaActive(uid: String, month: String) {
        if (month.length != 7) return
        runCatching {
            val memberRef = db.collection("billUnitMembers").document(uid)
            val memberSnap = memberRef.get().await()
            if (memberSnap.exists()) {
                val currentMonth = memberSnap.getString("lastTaMonth").orEmpty()
                val bestMonth = if (month >= currentMonth) month else currentMonth
                memberRef.update(
                    mapOf(
                        "lastTaMonth" to bestMonth,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val userSnap = db.collection("users").document(uid).get().await()
                val billUnit = normalizeBillUnit(userSnap.getString("billUnit").orEmpty())
                if (billUnit.isNotBlank()) {
                    memberRef.set(
                        mapOf(
                            "userId" to uid,
                            "billUnit" to billUnit,
                            "hq" to userSnap.getString("hq").orEmpty().take(80),
                            "division" to userSnap.getString("division").orEmpty().take(80),
                            "lastTaMonth" to month,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
    }
}
