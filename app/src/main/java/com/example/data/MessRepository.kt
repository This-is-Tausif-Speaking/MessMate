package com.example.data

import android.content.Context
import com.example.R
import com.example.util.Formatters
import com.example.util.ImageUtils
import com.example.util.UpdateUrlValidator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.UUID
import kotlin.math.floor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

class MessRepository(
    private val db: FirebaseFirestore,
    private val localCache: LocalMonthCache,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localCache = LocalMonthCache(context.applicationContext)
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- USER PROFILE ---

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Refusing cross-user profile observation." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeAppUpdateInfo(): Flow<AppUpdateInfo?> = flow {
        requireUserId()
        emitAll(
            db.collection("appConfig").document("android")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(AppUpdateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    if (error is CancellationException &&
                        generateSequence<Throwable>(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull() == null
                    ) {
                        throw error
                    }
                    emit(null)
                }
        )
    }

    suspend fun fetchLatestGitHubUpdateInfo(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val manifestUrls = listOf(
            "https://github.com/This-is-Tausif-Speaking/MessMate-Releases/releases/latest/download/version.json",
            "https://github.com/This-is-Tausif-Speaking/MessMate/releases/latest/download/version.json"
        )
        manifestUrls.mapNotNull { manifestUrl ->
            runCatching {
                val body = fetchHttpsTextWithRedirects(manifestUrl) ?: return@runCatching null
                val json = JSONObject(body)
                val code = json.optLong("latestVersionCode", 0L)
                val name = json.optString("latestVersionName", "").trim().take(40)
                val updateUrl = json.optString("updateUrl", "").trim()
                val notes = json.optString("releaseNotes", "").trim().take(500)
                if (code > 0L && UpdateUrlValidator.isAllowedApkUrl(updateUrl)) {
                    AppUpdateInfo(
                        id = "github_release",
                        latestVersionCode = code,
                        latestVersionName = name,
                        updateUrl = updateUrl,
                        releaseNotes = notes
                    )
                } else {
                    null
                }
            }.getOrNull()
        }.maxByOrNull { it.latestVersionCode }
    }

    private fun fetchHttpsTextWithRedirects(startUrl: String): String? {
        var currentUrl = startUrl
        repeat(5) {
            if (!UpdateUrlValidator.isAllowedManifestUrl(currentUrl)) return null
            val conn = (URL(currentUrl).openConnection() as? HttpURLConnection) ?: return null
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 6000
                conn.readTimeout = 6000
                conn.requestMethod = "GET"
                conn.setRequestProperty("Accept", "application/json")
                conn.setRequestProperty("User-Agent", "MessMate-Android")
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")?.trim() ?: return null
                    currentUrl = if (location.startsWith("/")) {
                        val base = URL(currentUrl)
                        val portPart = if (base.port != -1 && base.port != base.defaultPort) ":${base.port}" else ""
                        "${base.protocol}://${base.host}$portPart$location"
                    } else {
                        location
                    }
                } else if (code in 200..299) {
                    return readBoundedUtf8(conn, MAX_MANIFEST_BYTES)
                } else {
                    return null
                }
            } finally {
                conn.disconnect()
            }
        }
        return null
    }

    private fun readBoundedUtf8(conn: HttpURLConnection, maxBytes: Int): String? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        conn.inputStream.use { input ->
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read == -1) break
                total += read
                if (total > maxBytes) return null
                out.write(buf, 0, read)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    suspend fun saveUserProfile(
        displayName: String,
        photoData: String
    ): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val email = auth.currentUser?.email.orEmpty()
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Name is required." }
            require(isValidPhotoInput(photoData)) { "Profile photo is invalid or too large. Please pick another image." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "uid" to uid,
                    "email" to email.take(160),
                    "displayName" to cleanName,
                    "photoData" to photoData,
                    "profileCompleted" to true,
                    "messId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val batch = db.batch()
                batch.update(
                    docRef,
                    mapOf(
                        "displayName" to cleanName,
                        "photoData" to photoData,
                        "profileCompleted" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val existingMessId = snap.getString("messId").orEmpty()
                if (existingMessId.isNotBlank() && existingMessId.matches(SAFE_ID_REGEX)) {
                    val messRef = db.collection("messes").document(existingMessId)
                    val messSnap = runCatching { messRef.get().await() }.getOrNull()
                    val currentMembers = (messSnap?.get("memberUids") as? List<*>).orEmpty()
                    if (messSnap != null && messSnap.exists() && uid in currentMembers) {
                        batch.update(
                            messRef.collection("members").document(uid),
                            mapOf(
                                "name" to cleanName,
                                "photoData" to photoData,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (messSnap.getString("activeManagerUid") == uid) {
                            batch.update(
                                messRef,
                                mapOf(
                                    "activeManagerName" to cleanName,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- MESS WORKSPACE & ONBOARDING ---

    fun observeMyMesses(uid: String): Flow<List<MessWorkspace>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid)
        val path = "messes"
        emitAll(
            db.collection("messes")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MessWorkspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createMess(
        messName: String,
        managerName: String,
        photoData: String
    ): Result<String> {
        val messId = "mess_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        return try {
            val uid = requireUserId()
            val cleanMessName = messName.trim().take(80)
            val cleanManagerName = managerName.trim().take(60)
            if (cleanMessName.length < 2) return Result.failure(IllegalArgumentException("Mess name must be at least 2 characters."))
            require(isValidPhotoInput(photoData)) { "Profile photo is invalid or too large. Please pick another image." }
            val monthKey = Formatters.currentMonthKey()
            val today = Formatters.currentDateStr()
            val code = generateUniqueInviteCode()
            val batch = db.batch()
            val inviteRef = db.collection("inviteCodes").document(code)
            val messRef = db.collection("messes").document(messId)
            val memberRef = messRef.collection("members").document(uid)
            val userRef = db.collection("users").document(uid)

            batch.set(
                inviteRef,
                mapOf(
                    "code" to code,
                    "messId" to messId,
                    "messName" to cleanMessName,
                    "creatorUid" to uid,
                    "activeManagerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                messRef,
                mapOf(
                    "name" to cleanMessName,
                    "inviteCode" to code,
                    "activeManagerUid" to uid,
                    "activeManagerName" to cleanManagerName,
                    "activeMonthKey" to monthKey,
                    "memberUids" to listOf(uid),
                    "monthlyManagers" to mapOf(monthKey to cleanManagerName),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                memberRef,
                mapOf(
                    "uid" to uid,
                    "messId" to messId,
                    "name" to cleanManagerName,
                    "photoData" to photoData,
                    "mealActive" to true,
                    "joinedDateStr" to today,
                    "inviteCodeUsed" to code,
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.update(
                userRef,
                mapOf(
                    "messId" to messId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(messId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "messes/$messId")
            Result.failure(e)
        }
    }

    suspend fun joinMessByInviteCode(
        rawCode: String,
        memberName: String,
        photoData: String
    ): Result<String> {
        val code = rawCode.trim().uppercase()
        if (code.length < 4) return Result.failure(IllegalArgumentException("Enter a valid invite code."))
        return try {
            val uid = requireUserId()
            require(isValidPhotoInput(photoData)) { "Profile photo is invalid or too large. Please pick another image." }
            val inviteSnap = db.collection("inviteCodes").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("No mess found with invite code $code."))
            }
            val invite = inviteSnap.toObject(InviteCodeInfo::class.java)
                ?: return Result.failure(IllegalStateException("Invalid invite code record."))
            val messId = invite.messId
            val today = Formatters.currentDateStr()

            // Check if user is already a member of this mess via scoped query
            val existingMess = db.collection("messes")
                .whereArrayContains("memberUids", uid)
                .get().await()
                .documents
                .firstOrNull { it.id == messId }

            if (existingMess != null) {
                db.collection("users").document(uid)
                    .update(mapOf("messId" to messId, "updatedAt" to FieldValue.serverTimestamp()))
                    .await()
                return Result.success(messId)
            }

            val batch = db.batch()
            val messRef = db.collection("messes").document(messId)
            val memberRef = messRef.collection("members").document(uid)
            val userRef = db.collection("users").document(uid)

            // "memberUids" on sub-collection docs is kept only so older app versions can still
            // read new records. Security rules no longer rely on it (membership comes from the
            // mess document), so it can be dropped once old clients are retired.
            val initialMemberUids = listOf(invite.activeManagerUid, uid).distinct()
            batch.set(
                memberRef,
                mapOf(
                    "uid" to uid,
                    "messId" to messId,
                    "name" to memberName.trim().take(60),
                    "photoData" to photoData,
                    "mealActive" to true,
                    "joinedDateStr" to today,
                    // Security rules verify this code really belongs to the mess being joined.
                    "inviteCodeUsed" to code,
                    "memberUids" to initialMemberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                messRef,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "messId" to messId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(messId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            handleFirestoreError(e, OperationType.WRITE, "inviteCodes/$code")
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Result.failure(
                    IllegalStateException(
                        "This invite code could not be used. If your app is out of date, update MessMate and try again."
                    )
                )
            } else {
                Result.failure(e)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "inviteCodes/$code")
            Result.failure(e)
        }
    }

    // --- SCOPED SUBCOLLECTION OBSERVATION ---

    fun observeMembers(messId: String): Flow<List<MessMember>> = observeSubcollection(
        messId = messId,
        subcollection = "members",
        clazz = MessMember::class.java
    )

    fun observeDeposits(messId: String, monthKey: String): Flow<List<DepositEntry>> = observeSubcollection(
        messId = messId,
        subcollection = "deposits",
        clazz = DepositEntry::class.java,
        monthKey = monthKey
    )

    fun observeShopping(messId: String, monthKey: String): Flow<List<ShoppingEntry>> = observeSubcollection(
        messId = messId,
        subcollection = "shopping",
        clazz = ShoppingEntry::class.java,
        monthKey = monthKey
    )

    fun observeMeals(messId: String, monthKey: String): Flow<List<DailyMealEntry>> = observeSubcollection(
        messId = messId,
        subcollection = "meals",
        clazz = DailyMealEntry::class.java,
        monthKey = monthKey
    )

    fun observeMealRequests(messId: String): Flow<List<MealRequest>> = observeSubcollection(
        messId = messId,
        subcollection = "mealRequests",
        clazz = MealRequest::class.java
    )

    fun observeAlerts(messId: String): Flow<List<BalanceAlert>> = observeSubcollection(
        messId = messId,
        subcollection = "alerts",
        clazz = BalanceAlert::class.java
    )

    fun observeMonthReports(messId: String): Flow<List<PublishedMonthReport>> = observeSubcollection(
        messId = messId,
        subcollection = "monthReports",
        clazz = PublishedMonthReport::class.java
    )

    fun observeMonthReviews(messId: String, monthKey: String): Flow<List<MonthReview>> = flow {
        val uid = requireUserId()
        val path = "messes/$messId/monthReports/$monthKey/reviews"
        emitAll(
            db.collection("messes").document(messId)
                .collection("monthReports").document(monthKey)
                .collection("reviews")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(MonthReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeCachedMonths(messId: String): Flow<List<PublishedMonthReport>> =
        localCache.observeCachedMonths(messId)

    suspend fun cacheMonthSummary(
        messId: String,
        summary: MonthlySummary,
        managerUid: String,
        isPublished: Boolean
    ) {
        val memberSummaries = summary.memberLedgers.map {
            PublishedMemberSummary(
                uid = it.member.uid,
                name = it.member.name,
                paid = it.totalPaid,
                regularMeals = it.regularMeals,
                guestMeals = it.guestMeals,
                halfMeals = it.halfMeals,
                meals = it.totalMeals,
                cost = it.mealCost,
                net = it.netBalance
            )
        }
        localCache.cacheMonthSummary(
            messId = messId,
            monthKey = summary.monthKey,
            managerUid = managerUid,
            managerName = summary.managerName,
            totalDeposits = summary.totalDeposits,
            totalShoppingCost = summary.totalShoppingCost,
            totalMeals = summary.totalMeals,
            mealRate = summary.mealRate,
            memberSummaries = memberSummaries,
            isPublished = isPublished
        )
    }

    /**
     * Reads records of one subcollection, optionally for a single month. The security rules
     * grant list access per document via its denormalised `memberUids`, and Firestore does
     * not filter query results by rules - a query is only allowed when it proves every
     * returned document is readable. Every query here must therefore carry
     * `whereArrayContains("memberUids", uid)`; the month filter alone is denied.
     */
    private fun <T : Any> observeSubcollection(
        messId: String,
        subcollection: String,
        clazz: Class<T>,
        monthKey: String? = null
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "messes/$messId/$subcollection"
        var query: Query = db.collection("messes").document(messId).collection(subcollection)
            .whereArrayContains("memberUids", uid)
        if (!monthKey.isNullOrBlank()) {
            query = query.whereEqualTo("monthKey", monthKey)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    /** One-shot read of a month that is not currently observed live (used for history). */
    suspend fun fetchMonthRecords(messId: String, monthKey: String): MonthRecords {
        val uid = requireUserId()
        val messRef = db.collection("messes").document(messId)
        return coroutineScope {
            val deposits = async {
                messRef.collection("deposits").whereArrayContains("memberUids", uid).whereEqualTo("monthKey", monthKey).get().await()
            }
            val shopping = async {
                messRef.collection("shopping").whereArrayContains("memberUids", uid).whereEqualTo("monthKey", monthKey).get().await()
            }
            val meals = async {
                messRef.collection("meals").whereArrayContains("memberUids", uid).whereEqualTo("monthKey", monthKey).get().await()
            }
            MonthRecords(
                monthKey = monthKey,
                deposits = deposits.await().toObjects(DepositEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                shopping = shopping.await().toObjects(ShoppingEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                meals = meals.await().toObjects(DailyMealEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }
    }

    // --- MANAGER CONTROLS ---

    suspend fun setActiveMonth(mess: MessWorkspace, monthKey: String): Result<Unit> {
        val path = "messes/${mess.id}"
        return try {
            requireUserId()
            val managers = mess.monthlyManagers.toMutableMap()
            if (!managers.containsKey(monthKey)) {
                managers[monthKey] = mess.activeManagerName
            }
            db.collection("messes").document(mess.id).update(
                mapOf(
                    "activeMonthKey" to monthKey,
                    "monthlyManagers" to managers,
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

    suspend fun transferAdminRole(mess: MessWorkspace, targetMember: MessMember): Result<Unit> {
        val path = "messes/${mess.id}"
        return try {
            val uid = requireUserId()
            check(mess.activeManagerUid == uid) { "Only the active manager can transfer management." }
            require(targetMember.uid in mess.memberUids) { "Target member must belong to this mess." }
            require(targetMember.uid != uid) { "Select another mess member to transfer management." }
            val updatedManagers = mess.monthlyManagers.toMutableMap().apply {
                put(mess.activeMonthKey, targetMember.name)
            }
            val batch = db.batch()
            batch.update(
                db.collection("messes").document(mess.id),
                mapOf(
                    "activeManagerUid" to targetMember.uid,
                    "activeManagerName" to targetMember.name,
                    "monthlyManagers" to updatedManagers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("inviteCodes").document(mess.inviteCode),
                mapOf(
                    "activeManagerUid" to targetMember.uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DEPOSITS & SHOPPING ---

    suspend fun addDeposit(
        messId: String,
        monthKey: String,
        member: MessMember,
        amount: Double,
        dateStr: String,
        note: String,
        memberUids: List<String>
    ): Result<Unit> {
        val path = "messes/$messId/deposits"
        return try {
            val uid = requireUserId()
            require(amount > 0.0 && amount <= 1_000_000.0) { "Amount must be greater than 0 and at most 1,000,000." }
            require(Formatters.isDateInMonth(dateStr, monthKey)) { "Date must be a real day inside the selected month." }
            val cleanAmount = Formatters.round2(amount)
            val docRef = db.collection("messes").document(messId).collection("deposits").document()
            val payload = mapOf(
                "messId" to messId,
                "monthKey" to monthKey,
                "memberUid" to member.uid,
                "memberName" to member.name,
                "amount" to cleanAmount,
                "dateStr" to dateStr,
                "note" to note.trim().take(200).ifBlank { null },
                "recordedByUid" to uid,
                "memberUids" to memberUids,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDeposit(messId: String, depositId: String): Result<Unit> {
        val path = "messes/$messId/deposits/$depositId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addShopping(
        messId: String,
        monthKey: String,
        title: String,
        amount: Double,
        buyer: MessMember,
        dateStr: String,
        memberUids: List<String>
    ): Result<Unit> {
        val path = "messes/$messId/shopping"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Shopping item description is required." }
            require(amount > 0.0 && amount <= 1_000_000.0) { "Amount must be greater than 0 and at most 1,000,000." }
            require(Formatters.isDateInMonth(dateStr, monthKey)) { "Date must be a real day inside the selected month." }
            val cleanAmount = Formatters.round2(amount)
            val docRef = db.collection("messes").document(messId).collection("shopping").document()
            docRef.set(
                mapOf(
                    "messId" to messId,
                    "monthKey" to monthKey,
                    "title" to cleanTitle,
                    "amount" to cleanAmount,
                    "buyerUid" to buyer.uid,
                    "buyerName" to buyer.name,
                    "dateStr" to dateStr,
                    "recordedByUid" to uid,
                    "memberUids" to memberUids,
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

    suspend fun deleteShopping(messId: String, shoppingId: String): Result<Unit> {
        val path = "messes/$messId/shopping/$shoppingId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- DAILY MEAL SHEET ---

    suspend fun upsertDailyMeal(
        messId: String,
        monthKey: String,
        dateStr: String,
        member: MessMember,
        regularMeals: Double,
        guestMeals: Double,
        halfMeals: Double,
        memberUids: List<String>
    ): Result<Unit> {
        val mealId = "${monthKey}_${dateStr}_${member.uid}"
        val path = "messes/$messId/meals/$mealId"
        return try {
            val uid = requireUserId()
            require(Formatters.isDateInMonth(dateStr, monthKey)) { "Date must be a real day inside the selected month." }
            require(isValidMealCount(regularMeals, 20.0)) { "Regular meals must be between 0 and 20 in half-meal steps." }
            require(isValidMealCount(guestMeals, 50.0)) { "Guest meals must be between 0 and 50 in half-meal steps." }
            require(isValidMealCount(halfMeals, 50.0)) { "Half meals must be between 0 and 50 in half-meal steps." }
            val docRef = db.collection("messes").document(messId).collection("meals").document(mealId)
            db.runTransaction { tx ->
                val existing = tx.get(docRef)
                if (existing.exists()) {
                    tx.update(
                        docRef,
                        mapOf(
                            "regularMeals" to regularMeals,
                            "guestMeals" to guestMeals,
                            "halfMeals" to halfMeals,
                            "memberName" to member.name,
                            "updatedByUid" to uid,
                            "memberUids" to memberUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        docRef,
                        mapOf(
                            "messId" to messId,
                            "monthKey" to monthKey,
                            "dateStr" to dateStr,
                            "memberUid" to member.uid,
                            "memberName" to member.name,
                            "regularMeals" to regularMeals,
                            "guestMeals" to guestMeals,
                            "halfMeals" to halfMeals,
                            "updatedByUid" to uid,
                            "memberUids" to memberUids,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- USER MEAL ON/OFF REQUESTS & MANAGER APPROVAL ---

    suspend fun submitMealRequest(
        messId: String,
        monthKey: String,
        memberName: String,
        action: MealRequestAction,
        effectiveDateStr: String,
        reason: String,
        memberUids: List<String>
    ): Result<Unit> {
        val path = "messes/$messId/mealRequests"
        return try {
            val uid = requireUserId()
            require(Formatters.isValidDateStr(effectiveDateStr)) { "Enter a real effective date (YYYY-MM-DD)." }
            val docRef = db.collection("messes").document(messId).collection("mealRequests").document()
            val payload = mapOf(
                "messId" to messId,
                "monthKey" to monthKey,
                "requesterUid" to uid,
                "memberName" to memberName,
                "requestedAction" to action.name,
                "effectiveDateStr" to effectiveDateStr,
                "reason" to reason.trim().take(240).ifBlank { null },
                "status" to MealRequestStatus.PENDING.name,
                "memberUids" to memberUids,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewMealRequest(
        mess: MessWorkspace,
        request: MealRequest,
        approve: Boolean,
        reviewNote: String = ""
    ): Result<Unit> {
        val path = "messes/${mess.id}/mealRequests/${request.id}"
        return try {
            val uid = requireUserId()
            val messRef = db.collection("messes").document(mess.id)
            val requestRef = messRef.collection("mealRequests").document(request.id)
            val newStatus = if (approve) MealRequestStatus.APPROVED else MealRequestStatus.REJECTED

            val batch = db.batch()
            val updateMap = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "reviewedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanNote = reviewNote.trim().take(240)
            if (cleanNote.isNotEmpty()) {
                updateMap["reviewNote"] = cleanNote
            }
            batch.update(requestRef, updateMap)

            if (approve) {
                val turnOn = request.actionEnum == MealRequestAction.ON
                // The stored flag is the member's status *right now*. A request that only takes
                // effect in the future must not flip it early; the app derives the status for any
                // given day from the approved requests' effective dates.
                if (request.effectiveDateStr.isBlank() || request.effectiveDateStr <= Formatters.currentDateStr()) {
                    val memberRef = messRef.collection("members").document(request.requesterUid)
                    batch.update(
                        memberRef,
                        mapOf(
                            "mealActive" to turnOn,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- LOW BALANCE ALERTS & MONTH-END PUBLISH / REVIEWS ---

    suspend fun sendLowBalanceAlert(
        messId: String,
        monthKey: String,
        title: String,
        message: String,
        remainingBalance: Double,
        senderName: String,
        memberUids: List<String>
    ): Result<Unit> {
        val path = "messes/$messId/alerts"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            val cleanMessage = message.trim().take(300)
            require(cleanTitle.isNotEmpty() && cleanMessage.isNotEmpty()) { "Alert title and message are required." }
            db.collection("messes").document(messId).collection("alerts").document()
                .set(
                    mapOf(
                        "messId" to messId,
                        "monthKey" to monthKey,
                        "title" to cleanTitle,
                        "message" to cleanMessage,
                        "remainingBalance" to Formatters.round2(remainingBalance),
                        "sentByUid" to uid,
                        "sentByName" to senderName,
                        "memberUids" to memberUids,
                        "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun publishMonthlyReport(
        mess: MessWorkspace,
        summary: MonthlySummary
    ): Result<Unit> {
        val path = "messes/${mess.id}/monthReports/${summary.monthKey}"
        return try {
            val uid = requireUserId()
            check(mess.activeManagerUid == uid) { "Only the active manager can publish monthly reports." }
            val reportRef = db.collection("messes").document(mess.id)
                .collection("monthReports").document(summary.monthKey)
            val summariesPayload = summary.memberLedgers.map {
                mapOf(
                    "uid" to it.member.uid,
                    "name" to it.member.name,
                    "paid" to it.totalPaid,
                    "regularMeals" to it.regularMeals,
                    "guestMeals" to it.guestMeals,
                    "halfMeals" to it.halfMeals,
                    "meals" to it.totalMeals,
                    "cost" to it.mealCost,
                    "net" to it.netBalance
                )
            }
            db.runTransaction { tx ->
                val existing = tx.get(reportRef)
                if (existing.exists()) {
                    tx.update(
                        reportRef,
                        mapOf(
                            "managerUid" to uid,
                            "managerName" to summary.managerName,
                            "totalDeposits" to summary.totalDeposits,
                            "totalShoppingCost" to summary.totalShoppingCost,
                            "totalMeals" to summary.totalMeals,
                            "mealRate" to summary.mealRate,
                            "memberSummaries" to summariesPayload,
                            "memberUids" to mess.memberUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        reportRef,
                        mapOf(
                            "messId" to mess.id,
                            "monthKey" to summary.monthKey,
                            "managerUid" to uid,
                            "managerName" to summary.managerName,
                            "totalDeposits" to summary.totalDeposits,
                            "totalShoppingCost" to summary.totalShoppingCost,
                            "totalMeals" to summary.totalMeals,
                            "mealRate" to summary.mealRate,
                            "memberSummaries" to summariesPayload,
                            "memberUids" to mess.memberUids,
                            "publishedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitMonthReview(
        messId: String,
        monthKey: String,
        memberName: String,
        rating: Int,
        comment: String,
        memberUids: List<String>
    ): Result<Unit> {
        val fallbackPath = "messes/$messId/monthReports/$monthKey/reviews"
        return try {
            val uid = requireUserId()
            val path = "$fallbackPath/$uid"
            val clampedRating = rating.coerceIn(1, 5)
            val cleanComment = comment.trim().take(300)
            val reviewRef = db.document(path)
            db.runTransaction { tx ->
                val existing = tx.get(reviewRef)
                if (existing.exists()) {
                    tx.update(
                        reviewRef,
                        mapOf(
                            "rating" to clampedRating,
                            "comment" to cleanComment,
                            "memberName" to memberName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        reviewRef,
                        mapOf(
                            "messId" to messId,
                            "monthKey" to monthKey,
                            "reviewerUid" to uid,
                            "memberName" to memberName,
                            "rating" to clampedRating,
                            "comment" to cleanComment,
                            "memberUids" to memberUids,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, fallbackPath)
            Result.failure(e)
        }
    }

    private suspend fun generateUniqueInviteCode(): String {
        repeat(8) {
            val candidate = generateInviteCode()
            val taken = db.collection("inviteCodes").document(candidate).get().await().exists()
            if (!taken) return candidate
        }
        return generateInviteCode()
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return (1..6).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    private fun isValidPhotoInput(photoData: String): Boolean =
        photoData.isNotBlank() &&
            photoData.length <= ImageUtils.MAX_PHOTO_DATA_LENGTH &&
            (ImageUtils.isEmbeddedImageDataUri(photoData) || UpdateUrlValidator.isAllowedAvatarUrl(photoData))

    private fun isValidMealCount(value: Double, max: Double): Boolean =
        value.isFinite() && value >= 0.0 && value <= max && (value * 2.0) == floor(value * 2.0)

    private companion object {
        const val MAX_MANIFEST_BYTES = 65_536
        val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
    }
}
