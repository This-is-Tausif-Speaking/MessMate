package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AppUpdateInfo
import com.example.data.BalanceAlert
import com.example.data.DailyMealEntry
import com.example.data.DepositEntry
import com.example.data.LoginRole
import com.example.data.MealRequest
import com.example.data.MealRequestAction
import com.example.data.MealRequestStatus
import com.example.data.MemberMonthlyLedger
import com.example.data.MessMember
import com.example.data.MessRepository
import com.example.data.MessWorkspace
import com.example.data.MonthRecords
import com.example.data.MonthReview
import com.example.data.MonthlySummary
import com.example.data.PublishedMonthReport
import com.example.data.RolePreferences
import com.example.data.ShoppingEntry
import com.example.data.TransactionItem
import com.example.data.UserProfile
import com.example.util.Formatters
import com.example.util.UpdateUrlValidator
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface MessUiState {
    data object Loading : MessUiState
    data class Error(val message: String) : MessUiState
    data class Ready(val data: MessDashboardData) : MessUiState
}

data class MessDashboardData(
    val currentUserId: String,
    val selectedLoginRole: LoginRole,
    val userProfile: UserProfile?,
    val mess: MessWorkspace?,
    val isAuthorizedManager: Boolean,
    val roleMismatchBlocked: Boolean,
    val members: List<MessMember>,
    val currentMember: MessMember?,
    val selectedMonthKey: String,
    val selectedDateStr: String,
    val activeMonthSummary: MonthlySummary?,
    val allMonthSummaries: List<MonthlySummary>,
    val activeMonthDeposits: List<DepositEntry>,
    val activeMonthShopping: List<ShoppingEntry>,
    val activeMonthMeals: List<DailyMealEntry>,
    val activeMonthTransactions: List<TransactionItem>,
    val pendingMealRequests: List<MealRequest>,
    val allMealRequests: List<MealRequest>,
    val alerts: List<BalanceAlert>,
    val activeMonthReviews: List<MonthReview>,
    /** The signed-in member's meal status as of today (derived from approved requests). */
    val currentMemberMealActive: Boolean = true,
    /** Every member's meal status as of [selectedDateStr], keyed by uid. */
    val memberMealActiveOnSelectedDate: Map<String, Boolean> = emptyMap(),
    val appUpdateInfo: AppUpdateInfo? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MessViewModel(
    private val repository: MessRepository,
    private val rolePreferences: RolePreferences,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(Formatters.currentMonthKey())
    private val _selectedDateStr = MutableStateFlow(Formatters.currentDateStr())
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isCheckingUpdates = MutableStateFlow(false)
    val isCheckingUpdates: StateFlow<Boolean> = _isCheckingUpdates.asStateFlow()

    private val _isLoadingHistory = MutableStateFlow(false)
    val isLoadingHistory: StateFlow<Boolean> = _isLoadingHistory.asStateFlow()

    private val _remoteReleaseUpdate = MutableStateFlow<AppUpdateInfo?>(null)

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    private fun <T> Flow<T>.unwrapFirestoreError(tag: String): Flow<Result<T>> =
        map<T, Result<T>> { Result.success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                if (BuildConfig.DEBUG) {
                    Log.w(tag, "Stream error", root)
                }
                emit(Result.failure(root))
            }

    private val profileFlow = repository.observeUserProfile(currentUserId)
        .unwrapFirestoreError("MessVM_Profile")

    private val messesFlow = repository.observeMyMesses(currentUserId)
        .unwrapFirestoreError("MessVM_Messes")

    private val activeMessFlow: Flow<Result<MessWorkspace?>> =
        combine(profileFlow, messesFlow) { profRes, messesRes ->
            if (profRes.isFailure) return@combine Result.failure(profRes.exceptionOrNull()!!)
            if (messesRes.isFailure) return@combine Result.failure(messesRes.exceptionOrNull()!!)
            val profile = profRes.getOrNull()
            val messes = messesRes.getOrNull().orEmpty()
            val matched = messes.firstOrNull { it.id == profile?.messId } ?: messes.firstOrNull()
            Result.success(matched)
        }

    private data class MessBundle(
        val mess: MessWorkspace,
        val members: List<MessMember>,
        val requests: List<MealRequest>,
        val alerts: List<BalanceAlert>,
        val reports: List<PublishedMonthReport>,
        val cachedReports: List<PublishedMonthReport>
    )

    // Small collections that are cheap to keep live for the whole mess.
    private val messBundleFlow: Flow<Result<MessBundle?>> =
        activeMessFlow.flatMapLatest { messRes ->
            if (messRes.isFailure) {
                flowOf(Result.failure(messRes.exceptionOrNull()!!))
            } else {
                val mess = messRes.getOrNull()
                if (mess == null) {
                    flowOf(Result.success(null))
                } else {
                    val mFlow = repository.observeMembers(mess.id).unwrapFirestoreError("MessVM_Members")
                    val rFlow = repository.observeMealRequests(mess.id).unwrapFirestoreError("MessVM_Requests")
                    val aFlow = repository.observeAlerts(mess.id).unwrapFirestoreError("MessVM_Alerts")
                    val repFlow = repository.observeMonthReports(mess.id).unwrapFirestoreError("MessVM_Reports")
                    val cacheFlow = repository.observeCachedMonths(mess.id).map { Result.success(it) }

                    combine(mFlow, rFlow, aFlow, repFlow, cacheFlow) { members, requests, alerts, reports, cached ->
                        val firstErr = listOf(members, requests, alerts, reports, cached)
                            .firstOrNull { it.isFailure }?.exceptionOrNull()
                        if (firstErr != null) {
                            Result.failure(firstErr)
                        } else {
                            Result.success(
                                MessBundle(
                                    mess = mess,
                                    members = members.getOrNull().orEmpty(),
                                    requests = requests.getOrNull().orEmpty(),
                                    alerts = alerts.getOrNull().orEmpty(),
                                    reports = reports.getOrNull().orEmpty(),
                                    cachedReports = cached.getOrNull().orEmpty()
                                )
                            )
                        }
                    }
                }
            }
        }

    // The big collections are only observed live for the selected month. Keyed on the mess id
    // (not the whole document) so unrelated mess updates never restart the listeners.
    private data class MonthTarget(
        val error: Throwable?,
        val messId: String?,
        val monthKey: String
    )

    private val monthTargetFlow: Flow<MonthTarget> =
        combine(activeMessFlow, _selectedMonthKey) { messRes, monthKey ->
            MonthTarget(messRes.exceptionOrNull(), messRes.getOrNull()?.id, monthKey)
        }.distinctUntilChanged()

    private data class MonthKeyedResult(
        val messId: String?,
        val result: Result<MonthRecords>
    )

    private val liveMonthFlow: Flow<MonthKeyedResult> =
        monthTargetFlow.flatMapLatest { target ->
            val messId = target.messId
            when {
                target.error != null -> flowOf(MonthKeyedResult(messId, Result.failure(target.error)))
                messId == null -> flowOf(
                    MonthKeyedResult(
                        null,
                        Result.success(MonthRecords(target.monthKey, emptyList(), emptyList(), emptyList()))
                    )
                )
                else -> {
                    val dFlow = repository.observeDeposits(messId, target.monthKey).unwrapFirestoreError("MessVM_Deposits")
                    val sFlow = repository.observeShopping(messId, target.monthKey).unwrapFirestoreError("MessVM_Shopping")
                    val mlFlow = repository.observeMeals(messId, target.monthKey).unwrapFirestoreError("MessVM_Meals")
                    combine(dFlow, sFlow, mlFlow) { deposits, shopping, meals ->
                        val firstErr = listOf(deposits, shopping, meals)
                            .firstOrNull { it.isFailure }?.exceptionOrNull()
                        val res = if (firstErr != null) {
                            Result.failure(firstErr)
                        } else {
                            Result.success(
                                MonthRecords(
                                    monthKey = target.monthKey,
                                    deposits = deposits.getOrNull().orEmpty(),
                                    shopping = shopping.getOrNull().orEmpty(),
                                    meals = meals.getOrNull().orEmpty()
                                )
                            )
                        }
                        MonthKeyedResult(messId, res)
                    }
                }
            }
        }

    // Keyed by (messId, monthKey) so switching messes can never bleed cached month data across messes.
    private val monthRecords = MutableStateFlow<Map<Pair<String, String>, MonthRecords>>(emptyMap())
    private val monthError = MutableStateFlow<Throwable?>(null)
    private val mealWriteMutexes = ConcurrentHashMap<String, Mutex>()

    private val reviewsFlow: Flow<Result<List<MonthReview>>> =
        combine(activeMessFlow, _selectedMonthKey) { messRes, monthKey ->
            messRes.getOrNull()?.id to monthKey
        }.distinctUntilChanged().flatMapLatest { (messId, monthKey) ->
            if (messId.isNullOrBlank()) flowOf(Result.success(emptyList()))
            else repository.observeMonthReviews(messId, monthKey).unwrapFirestoreError("MessVM_Reviews")
        }

    private val appUpdateFlow: Flow<AppUpdateInfo?> = combine(
        repository.observeAppUpdateInfo().onStart { emit(null) },
        _remoteReleaseUpdate
    ) { firestoreUpdate, githubUpdate ->
        listOfNotNull(firestoreUpdate, githubUpdate)
            .filter { UpdateUrlValidator.isAllowedApkUrl(it.updateUrl) }
            .maxByOrNull { it.latestVersionCode }
    }.onStart { emit(null) }

    private data class AuxState(
        val monthRecords: Map<Pair<String, String>, MonthRecords>,
        val monthError: Throwable?,
        val reviews: Result<List<MonthReview>>,
        val monthKey: String,
        val dateStr: String,
        val appUpdate: AppUpdateInfo?
    )

    private val auxFlow: Flow<AuxState> = combine(
        monthRecords,
        monthError,
        reviewsFlow,
        combine(_selectedMonthKey, _selectedDateStr, appUpdateFlow) { m, d, upd -> Triple(m, d, upd) }
    ) { records, error, reviews, (monthKey, dateStr, appUpdate) ->
        AuxState(records, error, reviews, monthKey, dateStr, appUpdate)
    }

    val uiState: StateFlow<MessUiState> = combine(
        rolePreferences.selectedRoleFlow,
        profileFlow,
        messBundleFlow,
        auxFlow
    ) { role, profileRes, bundleRes, aux ->
        if (profileRes.isFailure) {
            return@combine MessUiState.Error(profileRes.exceptionOrNull()?.message ?: "Failed to load profile")
        }
        if (bundleRes.isFailure) {
            return@combine MessUiState.Error(bundleRes.exceptionOrNull()?.message ?: "Failed to load mess data")
        }
        val monthLoadError = aux.monthError
        if (monthLoadError != null) {
            return@combine MessUiState.Error(monthLoadError.message ?: "Failed to load month data")
        }
        val profile = profileRes.getOrNull()
        val bundle = bundleRes.getOrNull()
        val reviews = aux.reviews.getOrNull().orEmpty()
        val monthKey = aux.monthKey
        val dateStr = aux.dateStr
        val appUpdate = aux.appUpdate

        if (bundle == null) {
            return@combine MessUiState.Ready(
                MessDashboardData(
                    currentUserId = currentUserId,
                    selectedLoginRole = role,
                    userProfile = profile,
                    mess = null,
                    isAuthorizedManager = false,
                    roleMismatchBlocked = false,
                    members = emptyList(),
                    currentMember = null,
                    selectedMonthKey = monthKey,
                    selectedDateStr = dateStr,
                    activeMonthSummary = null,
                    allMonthSummaries = emptyList(),
                    activeMonthDeposits = emptyList(),
                    activeMonthShopping = emptyList(),
                    activeMonthMeals = emptyList(),
                    activeMonthTransactions = emptyList(),
                    pendingMealRequests = emptyList(),
                    allMealRequests = emptyList(),
                    alerts = emptyList(),
                    activeMonthReviews = emptyList(),
                    appUpdateInfo = appUpdate
                )
            )
        }

        val mess = bundle.mess
        val isManagerUid = mess.activeManagerUid == currentUserId
        val roleMismatchBlocked = (role == LoginRole.MANAGER && !isManagerUid)
        val isAuthorizedManager = (role == LoginRole.MANAGER && isManagerUid)

        // Build summaries across all known months (loaded live data + published + cached fallback)
        val messRecords = aux.monthRecords.filterKeys { it.first == mess.id }
            .mapKeys { it.key.second }
        val allMonthKeys = (
            listOf(monthKey, mess.activeMonthKey, Formatters.currentMonthKey()) +
                messRecords.values.filter { it.hasData }.map { it.monthKey } +
                bundle.reports.map { it.monthKey } +
                bundle.cachedReports.map { it.monthKey }
            ).filter { it.isNotBlank() }.distinct().sortedDescending()

        val allSummaries = allMonthKeys.map { mKey ->
            buildMonthlySummary(
                monthKey = mKey,
                mess = mess,
                members = bundle.members,
                records = messRecords[mKey],
                published = bundle.reports.firstOrNull { it.monthKey == mKey },
                cached = bundle.cachedReports.firstOrNull { it.monthKey == mKey }
            )
        }

        val selectedSummary = allSummaries.firstOrNull { it.monthKey == monthKey }
            ?: allSummaries.firstOrNull()

        val selectedRecords = messRecords[monthKey]
        val monthDeposits = selectedRecords?.deposits.orEmpty()
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        val monthShopping = selectedRecords?.shopping.orEmpty()
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        val monthMeals = selectedRecords?.meals.orEmpty()

        val txs = (
            monthDeposits.map { TransactionItem.DepositTx(it) } +
                monthShopping.map { TransactionItem.ShoppingTx(it) }
            ).sortedByDescending { it.sortMillis }

        val pendingRequests = bundle.requests
            .filter { it.statusEnum == MealRequestStatus.PENDING }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }

        val allRequestsSorted = bundle.requests
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }

        val alertsSorted = bundle.alerts
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }

        val sortedMembers = bundle.members.sortedWith(
            compareByDescending<MessMember> { it.uid == mess.activeManagerUid }
                .thenBy { it.name.lowercase() }
        )

        val today = Formatters.currentDateStr()
        val memberStatusOnSelectedDate = sortedMembers.associate { member ->
            member.uid to isMealActiveOn(member, dateStr, bundle.requests)
        }
        val currentMemberActive = sortedMembers
            .firstOrNull { it.uid == currentUserId }
            ?.let { isMealActiveOn(it, today, bundle.requests) }
            ?: true

        MessUiState.Ready(
            MessDashboardData(
                currentUserId = currentUserId,
                selectedLoginRole = role,
                userProfile = profile,
                mess = mess,
                isAuthorizedManager = isAuthorizedManager,
                roleMismatchBlocked = roleMismatchBlocked,
                members = sortedMembers,
                currentMember = sortedMembers.firstOrNull { it.uid == currentUserId },
                selectedMonthKey = monthKey,
                selectedDateStr = dateStr,
                activeMonthSummary = selectedSummary,
                allMonthSummaries = allSummaries,
                activeMonthDeposits = monthDeposits,
                activeMonthShopping = monthShopping,
                activeMonthMeals = monthMeals,
                activeMonthTransactions = txs,
                pendingMealRequests = pendingRequests,
                allMealRequests = allRequestsSorted,
                alerts = alertsSorted,
                activeMonthReviews = reviews,
                currentMemberMealActive = currentMemberActive,
                memberMealActiveOnSelectedDate = memberStatusOnSelectedDate,
                appUpdateInfo = appUpdate
            )
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(0L),
        initialValue = MessUiState.Loading
    )

    init {
        checkForUpdatesInternal(notifyUser = false)

        // Keep the selected month's live data in the in-memory month store scoped to its mess.
        viewModelScope.launch {
            liveMonthFlow.collect { keyed ->
                val records = keyed.result.getOrNull()
                if (records != null) {
                    monthError.value = null
                    val messId = keyed.messId
                    if (messId != null) {
                        monthRecords.update { current -> current + ((messId to records.monthKey) to records) }
                    }
                } else {
                    monthError.value = keyed.result.exceptionOrNull()
                }
            }
        }

        // Roll the mess's active month forward so each month records who managed it.
        viewModelScope.launch {
            uiState
                .map { state -> (state as? MessUiState.Ready)?.data }
                .filterNotNull()
                .distinctUntilChangedBy { Triple(it.mess?.id, it.mess?.activeMonthKey, it.isAuthorizedManager) }
                .collect { data ->
                    val mess = data.mess ?: return@collect
                    if (!data.isAuthorizedManager) return@collect
                    val currentMonth = Formatters.currentMonthKey()
                    if (mess.activeMonthKey != currentMonth) {
                        repository.setActiveMonth(mess, currentMonth)
                    }
                }
        }

        // Cache a snapshot of the selected month locally (only when something actually changed).
        viewModelScope.launch {
            uiState
                .map { state ->
                    val data = (state as? MessUiState.Ready)?.data
                    val mess = data?.mess
                    val summary = data?.activeMonthSummary
                    if (mess != null && summary != null) mess to summary else null
                }
                .filterNotNull()
                .distinctUntilChangedBy { it.second }
                .collect { (mess, summary) ->
                    if (summary.totalDeposits > 0.0 || summary.totalShoppingCost > 0.0 || summary.totalMeals > 0.0) {
                        repository.cacheMonthSummary(
                            messId = mess.id,
                            summary = summary,
                            managerUid = mess.activeManagerUid,
                            isPublished = summary.publishedReport != null
                        )
                    }
                }
        }
    }

    /**
     * A member's meal status on [dateStr], derived from their approved ON/OFF requests.
     * Falls back to the stored flag when the member has never had a request approved.
     */
    private fun isMealActiveOn(member: MessMember, dateStr: String, requests: List<MealRequest>): Boolean {
        val approved = requests.filter {
            it.requesterUid == member.uid && it.statusEnum == MealRequestStatus.APPROVED
        }
        if (approved.isEmpty()) return member.mealActive
        val inEffect = approved.filter { it.effectiveDateStr.isNotBlank() && it.effectiveDateStr <= dateStr }
        val latest = inEffect.maxWithOrNull(
            compareBy<MealRequest> { it.effectiveDateStr }.thenBy { it.createdAt?.toDate()?.time ?: 0L }
        ) ?: return member.mealActive
        return latest.actionEnum == MealRequestAction.ON
    }

    private fun buildMonthlySummary(
        monthKey: String,
        mess: MessWorkspace,
        members: List<MessMember>,
        records: MonthRecords?,
        published: PublishedMonthReport?,
        cached: PublishedMonthReport?
    ): MonthlySummary {
        val mDeposits = records?.deposits.orEmpty()
        val mShopping = records?.shopping.orEmpty()
        val mMeals = records?.meals.orEmpty()

        val hasLiveRecords = mDeposits.isNotEmpty() || mShopping.isNotEmpty() || mMeals.isNotEmpty()
        val fallback = published ?: cached
        if (!hasLiveRecords && fallback != null) {
            val ledgers = fallback.memberSummaries.map { s ->
                val memberObj = members.firstOrNull { it.uid == s.uid }
                    ?: MessMember(uid = s.uid, messId = mess.id, name = s.name)
                val hasBreakdown = s.regularMeals > 0.0 || s.guestMeals > 0.0 || s.halfMeals > 0.0
                MemberMonthlyLedger(
                    member = memberObj,
                    totalPaid = s.paid,
                    regularMeals = if (hasBreakdown) s.regularMeals else s.meals,
                    guestMeals = s.guestMeals,
                    halfMeals = s.halfMeals,
                    totalMeals = s.meals,
                    mealCost = s.cost,
                    netBalance = s.net,
                    deposits = emptyList(),
                    dailyMeals = emptyList()
                )
            }
            return MonthlySummary(
                monthKey = monthKey,
                managerName = fallback.managerName,
                totalDeposits = fallback.totalDeposits,
                totalShoppingCost = fallback.totalShoppingCost,
                remainingMessBalance = Formatters.round2(fallback.totalDeposits - fallback.totalShoppingCost),
                totalMeals = fallback.totalMeals,
                mealRate = fallback.mealRate,
                memberLedgers = ledgers,
                publishedReport = published ?: cached,
                isFromLocalCache = (published == null && cached != null)
            )
        }

        val totalDeposits = Formatters.round2(mDeposits.sumOf { it.amount })
        val totalShopping = Formatters.round2(mShopping.sumOf { it.amount })
        val totalMeals = mMeals.sumOf { it.totalDayMeals }
        val mealRate = if (totalMeals > 0.0) totalShopping / totalMeals else 0.0

        val ledgers = members.map { member ->
            val memDeposits = mDeposits.filter { it.memberUid == member.uid }
                .sortedByDescending { it.dateStr }
            val memMeals = mMeals.filter { it.memberUid == member.uid }
                .sortedByDescending { it.dateStr }
            val paid = Formatters.round2(memDeposits.sumOf { it.amount })
            val reg = memMeals.sumOf { it.regularMeals }
            val guest = memMeals.sumOf { it.guestMeals }
            val half = memMeals.sumOf { it.halfMeals }
            val totalMemMeals = reg + guest + half * 0.5
            // Round each member's cost to paisa so the ledger never shows sub-paisa noise.
            val cost = Formatters.round2(totalMemMeals * mealRate)
            val net = Formatters.round2(paid - cost)
            MemberMonthlyLedger(
                member = member,
                totalPaid = paid,
                regularMeals = reg,
                guestMeals = guest,
                halfMeals = half,
                totalMeals = totalMemMeals,
                mealCost = cost,
                netBalance = net,
                deposits = memDeposits,
                dailyMeals = memMeals
            )
        }

        val managerName = mess.monthlyManagers[monthKey]
            ?: published?.managerName
            ?: mess.activeManagerName

        return MonthlySummary(
            monthKey = monthKey,
            managerName = managerName,
            totalDeposits = totalDeposits,
            totalShoppingCost = totalShopping,
            remainingMessBalance = Formatters.round2(totalDeposits - totalShopping),
            totalMeals = totalMeals,
            mealRate = mealRate,
            memberLedgers = ledgers,
            publishedReport = published
        )
    }

    // --- USER ACTIONS ---

    fun checkForUpdates() {
        checkForUpdatesInternal(notifyUser = true)
    }

    private fun checkForUpdatesInternal(notifyUser: Boolean) {
        if (!_isCheckingUpdates.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val remote = repository.fetchLatestGitHubUpdateInfo()
                if (remote != null) {
                    _remoteReleaseUpdate.value = remote
                }
                if (notifyUser) {
                    val best = listOfNotNull(
                        remote,
                        (uiState.value as? MessUiState.Ready)?.data?.appUpdateInfo
                    )
                        .filter { UpdateUrlValidator.isAllowedApkUrl(it.updateUrl) }
                        .maxByOrNull { it.latestVersionCode }
                    val installedCode = BuildConfig.VERSION_CODE.toLong()
                    if (best != null && best.latestVersionCode > installedCode) {
                        _snackbarMessage.value = "Update v${best.latestVersionName.ifBlank { best.latestVersionCode }} is ready!"
                    } else {
                        _snackbarMessage.value = "You are using the latest version (Build $installedCode)."
                    }
                }
            } finally {
                _isCheckingUpdates.value = false
            }
        }
    }

    fun switchLoginRolePreference(role: LoginRole) {
        viewModelScope.launch {
            rolePreferences.setSelectedRole(role)
        }
    }

    fun selectMonth(monthKey: String) {
        _selectedMonthKey.value = monthKey
        val days = Formatters.daysInMonth(monthKey)
        if (_selectedDateStr.value !in days) {
            _selectedDateStr.value = if (monthKey == Formatters.currentMonthKey()) {
                Formatters.currentDateStr()
            } else {
                days.first()
            }
        }
    }

    fun selectDate(dateStr: String) {
        if (dateStr.length >= 7) {
            val dateMonth = dateStr.substring(0, 7)
            if (dateMonth != _selectedMonthKey.value) {
                _selectedMonthKey.value = dateMonth
            }
        }
        _selectedDateStr.value = dateStr
    }

    /**
     * Loads earlier months once, so the history list stays complete without keeping every
     * month on a live listener. Months that are already loaded, published or cached are skipped.
     */
    fun loadEarlierMonths() {
        if (!_isLoadingHistory.compareAndSet(false, true)) return
        val data = (uiState.value as? MessUiState.Ready)?.data
        val mess = data?.mess
        if (data == null || mess == null) {
            _isLoadingHistory.value = false
            return
        }
        val known = monthRecords.value.keys
            .filter { it.first == mess.id }
            .map { it.second }
            .toSet()
        val summarized = data.allMonthSummaries
            .filter { it.totalDeposits > 0.0 || it.totalShoppingCost > 0.0 || it.totalMeals > 0.0 }
            .map { it.monthKey }
            .toSet()
        val currentMonth = Formatters.currentMonthKey()
        val candidates = (1..HISTORY_MONTHS_BACK)
            .map { Formatters.shiftMonthKey(currentMonth, -it) }
            .filter { it !in known && it !in summarized }
        if (candidates.isEmpty()) {
            _isLoadingHistory.value = false
            return
        }
        viewModelScope.launch {
            try {
                for (chunk in candidates.chunked(HISTORY_FETCH_CONCURRENCY)) {
                    coroutineScope {
                        chunk.map { monthKey ->
                            async {
                                val records = try {
                                    repository.fetchMonthRecords(mess.id, monthKey)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    if (BuildConfig.DEBUG) {
                                        Log.w("MessVM_History", "Could not load $monthKey", e)
                                    }
                                    null
                                }
                                if (records != null) {
                                    monthRecords.update { current -> current + ((mess.id to monthKey) to records) }
                                }
                            }
                        }.awaitAll()
                    }
                }
            } finally {
                _isLoadingHistory.value = false
            }
        }
    }

    fun saveProfile(displayName: String, photoData: String) {
        runAction("Profile saved") {
            repository.saveUserProfile(displayName, photoData)
        }
    }

    fun createMess(messName: String) {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val profile = data.userProfile ?: return
        runAction("Mess created! Share invite code with roommates.") {
            repository.createMess(messName, profile.displayName, profile.photoData).map { }
        }
    }

    fun joinMess(inviteCode: String) {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val profile = data.userProfile ?: return
        runAction("Joined mess! Your profile is now live on the Manager Dashboard.") {
            repository.joinMessByInviteCode(inviteCode, profile.displayName, profile.photoData).map { }
        }
    }

    fun addDeposit(member: MessMember, amount: Double, dateStr: String, note: String) {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val mess = data.mess ?: return
        runAction("Deposit recorded") {
            repository.addDeposit(mess.id, data.selectedMonthKey, member, amount, dateStr, note, mess.memberUids)
        }
    }

    fun deleteDeposit(depositId: String) {
        val mess = (uiState.value as? MessUiState.Ready)?.data?.mess ?: return
        runAction("Deposit deleted") {
            repository.deleteDeposit(mess.id, depositId)
        }
    }

    fun addShopping(title: String, amount: Double, buyer: MessMember, dateStr: String) {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val mess = data.mess ?: return
        runAction("Shopping expense added") {
            repository.addShopping(mess.id, data.selectedMonthKey, title, amount, buyer, dateStr, mess.memberUids)
        }
    }

    fun deleteShopping(shoppingId: String) {
        val mess = (uiState.value as? MessUiState.Ready)?.data?.mess ?: return
        runAction("Shopping entry deleted") {
            repository.deleteShopping(mess.id, shoppingId)
        }
    }

    fun updateDailyMeal(
        dateStr: String,
        member: MessMember,
        regularMeals: Double,
        guestMeals: Double,
        halfMeals: Double
    ) {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val mess = data.mess ?: return
        val lockKey = "${mess.id}_${dateStr}_${member.uid}"
        val mutex = mealWriteMutexes.getOrPut(lockKey) { Mutex() }
        runAction(null) {
            mutex.withLock {
                repository.upsertDailyMeal(
                    messId = mess.id,
                    monthKey = data.selectedMonthKey,
                    dateStr = dateStr,
                    member = member,
                    regularMeals = regularMeals,
                    guestMeals = guestMeals,
                    halfMeals = halfMeals,
                    memberUids = mess.memberUids
                )
            }
        }
    }

    fun submitMealRequest(action: MealRequestAction, effectiveDateStr: String, reason: String) {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val mess = data.mess ?: return
        val memberName = data.currentMember?.name ?: data.userProfile?.displayName ?: "Member"
        val cleanDate = effectiveDateStr.trim()
        val requestMonthKey = if (Formatters.isValidDateStr(cleanDate)) {
            cleanDate.substring(0, 7)
        } else {
            data.selectedMonthKey
        }
        runAction("Meal ${action.name} request sent for Manager approval") {
            repository.submitMealRequest(
                messId = mess.id,
                monthKey = requestMonthKey,
                memberName = memberName,
                action = action,
                effectiveDateStr = cleanDate,
                reason = reason,
                memberUids = mess.memberUids
            )
        }
    }

    fun reviewMealRequest(request: MealRequest, approve: Boolean, note: String = "") {
        val mess = (uiState.value as? MessUiState.Ready)?.data?.mess ?: return
        val msg = if (approve) "Request approved & meal status updated" else "Request rejected"
        runAction(msg) {
            repository.reviewMealRequest(mess, request, approve, note)
        }
    }

    fun sendLowBalanceAlert(title: String, message: String) {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val mess = data.mess ?: return
        val balance = data.activeMonthSummary?.remainingMessBalance ?: 0.0
        val sender = data.userProfile?.displayName ?: mess.activeManagerName
        runAction("Low balance alert sent to all members") {
            repository.sendLowBalanceAlert(
                messId = mess.id,
                monthKey = data.selectedMonthKey,
                title = title,
                message = message,
                remainingBalance = balance,
                senderName = sender,
                memberUids = mess.memberUids
            )
        }
    }

    fun publishMonthlyReport() {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val mess = data.mess ?: return
        val summary = data.activeMonthSummary ?: return
        runAction("Monthly report published to all members!") {
            val res = repository.publishMonthlyReport(mess, summary)
            if (res.isSuccess) {
                repository.cacheMonthSummary(mess.id, summary, mess.activeManagerUid, isPublished = true)
            }
            res
        }
    }

    fun submitMonthReview(monthKey: String, rating: Int, comment: String) {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val mess = data.mess ?: return
        val name = data.currentMember?.name ?: data.userProfile?.displayName ?: "Member"
        runAction("Thank you for your review!") {
            repository.submitMonthReview(mess.id, monthKey, name, rating, comment, mess.memberUids)
        }
    }

    fun transferAdminAndLogout(targetMember: MessMember, onTransferCompleteLogout: () -> Unit) {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val mess = data.mess ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                data.activeMonthSummary?.let { summary ->
                    repository.cacheMonthSummary(mess.id, summary, mess.activeManagerUid, summary.publishedReport != null)
                }
                val result = repository.transferAdminRole(mess, targetMember)
                if (result.isSuccess) {
                    rolePreferences.setSelectedRole(LoginRole.USER)
                    onTransferCompleteLogout()
                } else {
                    _snackbarMessage.value = result.exceptionOrNull()?.message ?: "Failed to transfer management"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun runAction(successMessage: String?, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = block()
                if (result.isSuccess) {
                    if (successMessage != null) {
                        _snackbarMessage.value = successMessage
                    }
                } else {
                    _snackbarMessage.value = result.exceptionOrNull()?.message ?: "Operation failed"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private companion object {
        const val HISTORY_MONTHS_BACK = 24
        const val HISTORY_FETCH_CONCURRENCY = 3
    }
}
