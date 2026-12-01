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
import com.example.data.MonthReview
import com.example.data.MonthlySummary
import com.example.data.PublishedMonthReport
import com.example.data.RolePreferences
import com.example.data.ShoppingEntry
import com.example.data.TransactionItem
import com.example.data.UserProfile
import com.example.util.Formatters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
                Log.w(tag, "Stream error", root)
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
        val deposits: List<DepositEntry>,
        val shopping: List<ShoppingEntry>,
        val meals: List<DailyMealEntry>,
        val requests: List<MealRequest>,
        val alerts: List<BalanceAlert>,
        val reports: List<PublishedMonthReport>,
        val cachedReports: List<PublishedMonthReport>
    )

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
                    val dFlow = repository.observeDeposits(mess.id).unwrapFirestoreError("MessVM_Deposits")
                    val sFlow = repository.observeShopping(mess.id).unwrapFirestoreError("MessVM_Shopping")
                    val mlFlow = repository.observeMeals(mess.id).unwrapFirestoreError("MessVM_Meals")
                    val rFlow = repository.observeMealRequests(mess.id).unwrapFirestoreError("MessVM_Requests")
                    val aFlow = repository.observeAlerts(mess.id).unwrapFirestoreError("MessVM_Alerts")
                    val repFlow = repository.observeMonthReports(mess.id).unwrapFirestoreError("MessVM_Reports")
                    val cacheFlow = repository.observeCachedMonths(mess.id).map { Result.success(it) }

                    val part1 = combine(mFlow, dFlow, sFlow, mlFlow) { a, b, c, d ->
                        listOf(a, b, c, d)
                    }
                    val part2 = combine(rFlow, aFlow, repFlow, cacheFlow) { e, f, g, h ->
                        listOf(e, f, g, h)
                    }
                    combine(part1, part2) { p1, p2 ->
                        val firstErr = (p1 + p2).firstOrNull { it.isFailure }?.exceptionOrNull()
                        if (firstErr != null) {
                            Result.failure(firstErr)
                        } else {
                            @Suppress("UNCHECKED_CAST")
                            Result.success(
                                MessBundle(
                                    mess = mess,
                                    members = p1[0].getOrNull() as List<MessMember>,
                                    deposits = p1[1].getOrNull() as List<DepositEntry>,
                                    shopping = p1[2].getOrNull() as List<ShoppingEntry>,
                                    meals = p1[3].getOrNull() as List<DailyMealEntry>,
                                    requests = p2[0].getOrNull() as List<MealRequest>,
                                    alerts = p2[1].getOrNull() as List<BalanceAlert>,
                                    reports = p2[2].getOrNull() as List<PublishedMonthReport>,
                                    cachedReports = p2[3].getOrNull() as List<PublishedMonthReport>
                                )
                            )
                        }
                    }
                }
            }
        }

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
            .filter { it.updateUrl.startsWith("https://") }
            .maxByOrNull { it.latestVersionCode }
    }.onStart { emit(null) }

    val uiState: StateFlow<MessUiState> = combine(
        rolePreferences.selectedRoleFlow,
        profileFlow,
        messBundleFlow,
        reviewsFlow,
        combine(_selectedMonthKey, _selectedDateStr, appUpdateFlow) { m, d, upd -> Triple(m, d, upd) }
    ) { role, profileRes, bundleRes, reviewsRes, (monthKey, dateStr, appUpdate) ->
        if (profileRes.isFailure) {
            return@combine MessUiState.Error(profileRes.exceptionOrNull()?.message ?: "Failed to load profile")
        }
        if (bundleRes.isFailure) {
            return@combine MessUiState.Error(bundleRes.exceptionOrNull()?.message ?: "Failed to load mess data")
        }
        val profile = profileRes.getOrNull()
        val bundle = bundleRes.getOrNull()
        val reviews = reviewsRes.getOrNull().orEmpty()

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

        // Build summaries across all months (live Firestore + cached fallback)
        val allMonthKeys = (
            listOf(monthKey, mess.activeMonthKey, Formatters.currentMonthKey()) +
                bundle.deposits.map { it.monthKey } +
                bundle.shopping.map { it.monthKey } +
                bundle.meals.map { it.monthKey } +
                bundle.reports.map { it.monthKey } +
                bundle.cachedReports.map { it.monthKey }
            ).filter { it.isNotBlank() }.distinct().sortedDescending()

        val allSummaries = allMonthKeys.map { mKey ->
            buildMonthlySummary(
                monthKey = mKey,
                mess = mess,
                members = bundle.members,
                deposits = bundle.deposits,
                shopping = bundle.shopping,
                meals = bundle.meals,
                published = bundle.reports.firstOrNull { it.monthKey == mKey },
                cached = bundle.cachedReports.firstOrNull { it.monthKey == mKey }
            )
        }

        val selectedSummary = allSummaries.firstOrNull { it.monthKey == monthKey }
            ?: allSummaries.firstOrNull()

        val monthDeposits = bundle.deposits
            .filter { it.monthKey == monthKey }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        val monthShopping = bundle.shopping
            .filter { it.monthKey == monthKey }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        val monthMeals = bundle.meals.filter { it.monthKey == monthKey }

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
                appUpdateInfo = appUpdate
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(0L),
        initialValue = MessUiState.Loading
    )

    init {
        checkForUpdatesInternal(notifyUser = false)
        // Keep subcollection memberUids synced when new users join & cache monthly snapshots locally
        viewModelScope.launch {
            uiState.collect { state ->
                if (state is MessUiState.Ready) {
                    val data = state.data
                    val mess = data.mess ?: return@collect
                    if (data.isAuthorizedManager) {
                        repository.syncMemberUidsAcrossMess(mess)
                    }
                    data.activeMonthSummary?.let { summary ->
                        if (summary.totalDeposits > 0 || summary.totalShoppingCost > 0 || summary.totalMeals > 0) {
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
        }
    }

    private fun buildMonthlySummary(
        monthKey: String,
        mess: MessWorkspace,
        members: List<MessMember>,
        deposits: List<DepositEntry>,
        shopping: List<ShoppingEntry>,
        meals: List<DailyMealEntry>,
        published: PublishedMonthReport?,
        cached: PublishedMonthReport?
    ): MonthlySummary {
        val mDeposits = deposits.filter { it.monthKey == monthKey }
        val mShopping = shopping.filter { it.monthKey == monthKey }
        val mMeals = meals.filter { it.monthKey == monthKey }

        val hasLiveRecords = mDeposits.isNotEmpty() || mShopping.isNotEmpty() || mMeals.isNotEmpty()
        if (!hasLiveRecords && (published != null || cached != null)) {
            val source = published ?: cached!!
            val ledgers = source.memberSummaries.map { s ->
                val memberObj = members.firstOrNull { it.uid == s.uid }
                    ?: MessMember(uid = s.uid, messId = mess.id, name = s.name)
                val regMeals = if (s.regularMeals > 0.0 || s.guestMeals > 0.0) s.regularMeals else s.meals
                MemberMonthlyLedger(
                    member = memberObj,
                    totalPaid = s.paid,
                    regularMeals = regMeals,
                    guestMeals = s.guestMeals,
                    totalMeals = s.meals,
                    mealCost = s.cost,
                    netBalance = s.net,
                    deposits = emptyList(),
                    dailyMeals = emptyList()
                )
            }
            return MonthlySummary(
                monthKey = monthKey,
                managerName = source.managerName,
                totalDeposits = source.totalDeposits,
                totalShoppingCost = source.totalShoppingCost,
                remainingMessBalance = source.totalDeposits - source.totalShoppingCost,
                totalMeals = source.totalMeals,
                mealRate = source.mealRate,
                memberLedgers = ledgers,
                publishedReport = published ?: cached,
                isFromLocalCache = (published == null && cached != null)
            )
        }

        val totalDeposits = mDeposits.sumOf { it.amount }
        val totalShopping = mShopping.sumOf { it.amount }
        val totalMeals = mMeals.sumOf { it.totalDayMeals }
        val mealRate = if (totalMeals > 0.0) totalShopping / totalMeals else 0.0

        val ledgers = members.map { member ->
            val memDeposits = mDeposits.filter { it.memberUid == member.uid }
                .sortedByDescending { it.dateStr }
            val memMeals = mMeals.filter { it.memberUid == member.uid }
                .sortedByDescending { it.dateStr }
            val paid = memDeposits.sumOf { it.amount }
            val reg = memMeals.sumOf { it.regularMeals }
            val guest = memMeals.sumOf { it.guestMeals }
            val totalMemMeals = reg + guest
            val cost = totalMemMeals * mealRate
            val net = paid - cost
            MemberMonthlyLedger(
                member = member,
                totalPaid = paid,
                regularMeals = reg,
                guestMeals = guest,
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
            remainingMessBalance = totalDeposits - totalShopping,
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
        if (_isCheckingUpdates.value) return
        viewModelScope.launch {
            _isCheckingUpdates.value = true
            try {
                val remote = repository.fetchLatestGitHubUpdateInfo()
                if (remote != null) {
                    _remoteReleaseUpdate.value = remote
                }
                if (notifyUser) {
                    val best = (uiState.value as? MessUiState.Ready)?.data?.appUpdateInfo ?: remote
                    val installedCode = BuildConfig.VERSION_CODE.toLong()
                    if (best != null && best.latestVersionCode > installedCode && best.updateUrl.startsWith("https://")) {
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

    fun toggleBreakfast(enabled: Boolean) {
        val mess = (uiState.value as? MessUiState.Ready)?.data?.mess ?: return
        runAction(if (enabled) "Breakfast enabled" else "Breakfast turned off") {
            repository.toggleBreakfast(mess.id, enabled)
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
        guestMeals: Double
    ) {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val mess = data.mess ?: return
        runAction(null) {
            repository.upsertDailyMeal(
                messId = mess.id,
                monthKey = data.selectedMonthKey,
                dateStr = dateStr,
                member = member,
                regularMeals = regularMeals,
                guestMeals = guestMeals,
                breakfastActive = mess.breakfastEnabled,
                memberUids = mess.memberUids
            )
        }
    }

    fun submitMealRequest(action: MealRequestAction, effectiveDateStr: String, reason: String) {
        val data = (uiState.value as? MessUiState.Ready)?.data ?: return
        val mess = data.mess ?: return
        val memberName = data.currentMember?.name ?: data.userProfile?.displayName ?: "Member"
        runAction("Meal ${action.name} request sent for Manager approval") {
            repository.submitMealRequest(
                messId = mess.id,
                monthKey = data.selectedMonthKey,
                memberName = memberName,
                action = action,
                effectiveDateStr = effectiveDateStr,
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
}
