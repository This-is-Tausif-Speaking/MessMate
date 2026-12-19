package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.LocalMonthCache
import com.example.data.LoginRole
import com.example.data.MessRepository
import com.example.data.RolePreferences
import com.example.ui.components.CleanCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.StatusPill
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DepositsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MealSheetScreen
import com.example.ui.screens.MessOnboardingScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.RoleAccessBlockedScreen
import com.example.ui.screens.RoleAuthScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShoppingScreen
import com.example.ui.theme.NeutralCanvas
import com.example.ui.theme.NeutralWhite
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PrimaryCoral
import com.example.ui.theme.PrimaryCoralSoft
import com.example.ui.theme.SecondarySlate
import com.example.ui.theme.SecondarySlateSoft
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.AuthHelper
import com.example.util.Formatters
import com.example.util.ImageUtils
import com.example.util.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes

enum class MessTab(
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD(R.string.dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    MEAL_SHEET(R.string.meal_sheet, Icons.Filled.Restaurant, Icons.Outlined.Restaurant, "nav_meal_sheet"),
    DEPOSITS(R.string.deposits, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_deposits"),
    SHOPPING(R.string.shopping, Icons.Filled.ShoppingBag, Icons.Outlined.ShoppingBag, "nav_shopping"),
    SETTINGS(R.string.settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

enum class MessDestination {
    DASHBOARD,
    MEAL_SHEET,
    DEPOSITS,
    SHOPPING,
    HISTORY,
    SETTINGS
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun MessMateRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rolePrefs = remember(context) { RolePreferences(context.applicationContext) }
    val selectedRole by rolePrefs.selectedRoleFlow.collectAsStateWithLifecycle(initialValue = LoginRole.USER)
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val credentialManager = remember { CredentialManager.create(context) }

    var authSessionNonce by remember { mutableIntStateOf(0) }
    var isSigningOut by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            AuthHelper.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val performSignOut: () -> Unit = {
        if (!isSigningOut) {
            isSigningOut = true
            authSessionNonce += 1
            ImageUtils.clearCache()
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        LocalMonthCache(context.applicationContext).clearAll()
                    }
                }
                AuthHelper.signOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = {
                        isSigningOut = false
                    }
                )
            }
        }
    }

    val user = currentUser
    when {
        isSigningOut -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NeutralCanvas),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PrimaryCoral)
            }
        }
        user == null -> {
            RoleAuthScreen(
                selectedRole = selectedRole,
                onSelectRole = { role ->
                    scope.launch { rolePrefs.setSelectedRole(role) }
                },
                onPersistRoleBeforeSignIn = { role ->
                    rolePrefs.setSelectedRole(role)
                },
                onAuthSuccess = {}
            )
        }
        else -> {
            val sessionKey = "${user.uid}_$authSessionNonce"
            key(sessionKey) {
                MessMateAuthenticatedShell(
                    sessionKey = sessionKey,
                    currentUserId = user.uid,
                    rolePrefs = rolePrefs,
                    onSignOut = performSignOut
                )
            }
        }
    }
}

@Composable
private fun MessMateAuthenticatedShell(
    sessionKey: String,
    currentUserId: String,
    rolePrefs: RolePreferences,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: MessViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                val repo = MessRepository(db, LocalMonthCache(app))
                MessViewModel(repo, rolePrefs, currentUserId)
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isCheckingUpdates by viewModel.isCheckingUpdates.collectAsStateWithLifecycle()
    val isLoadingHistory by viewModel.isLoadingHistory.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMsg) {
        val msg = snackbarMsg
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    var hasRequestedNotifPermission by rememberSaveable { mutableStateOf(false) }
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully by NotificationHelper */ }

    LaunchedEffect(uiState) {
        val ready = (uiState as? MessUiState.Ready)?.data ?: return@LaunchedEffect
        if (ready.mess != null &&
            !hasRequestedNotifPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            hasRequestedNotifPermission = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val messId = ready.mess?.id ?: return@LaunchedEffect
        val latestAlert = ready.alerts.firstOrNull()
        if (latestAlert != null && latestAlert.sentByUid != currentUserId) {
            if (rolePrefs.getLastNotifiedAlertId(currentUserId, messId) != latestAlert.id) {
                rolePrefs.setLastNotifiedAlertId(currentUserId, messId, latestAlert.id)
                val alertNotifId = ("alert_${latestAlert.id}".hashCode() and 0x3FFFFFFF)
                NotificationHelper.showNotification(
                    context = context,
                    notificationId = alertNotifId,
                    title = latestAlert.title,
                    body = latestAlert.message
                )
            }
        }
        val activeSummary = ready.activeMonthSummary
        val latestPublished = activeSummary?.publishedReport
        if (latestPublished != null && !activeSummary.isFromLocalCache && !ready.isAuthorizedManager) {
            if (rolePrefs.getLastNotifiedPublishedMonth(currentUserId, messId) != latestPublished.monthKey) {
                rolePrefs.setLastNotifiedPublishedMonth(currentUserId, messId, latestPublished.monthKey)
                val publishedNotifId = 0x40000000 or ("pub_${latestPublished.monthKey}".hashCode() and 0x3FFFFFFF)
                NotificationHelper.showNotification(
                    context = context,
                    notificationId = publishedNotifId,
                    title = context.getString(R.string.monthly_report_published),
                    body = context.getString(
                        R.string.monthly_report_published_body,
                        Formatters.formatMonthLabel(latestPublished.monthKey),
                        Formatters.formatRate(latestPublished.mealRate)
                    )
                )
            }
        }
    }

    Scaffold(
        containerColor = NeutralCanvas,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                // The outer Scaffold already applies the safe-drawing insets. Mark them as
                // consumed so nested bars, rails and the drawer do not add them a second time.
                .consumeWindowInsets(innerPadding)
        ) {
            when (val state = uiState) {
                is MessUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PrimaryCoral)
                    }
                }
                is MessUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CleanCard(modifier = Modifier.widthIn(max = 460.dp)) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(stringResource(R.string.unable_to_load_mess), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(state.message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Spacer(modifier = Modifier.height(16.dp))
                                OutlinedButton(onClick = onSignOut) { Text(stringResource(R.string.sign_out)) }
                            }
                        }
                    }
                }
                is MessUiState.Ready -> {
                    val data = state.data
                    val profile = data.userProfile
                    when {
                        profile == null || !profile.profileCompleted || profile.displayName.isBlank() || profile.photoData.isBlank() -> {
                            ProfileSetupScreen(
                                isBusy = isBusy,
                                onSaveProfile = { name, photoData -> viewModel.saveProfile(name, photoData) },
                                onSignOut = onSignOut
                            )
                        }
                        data.mess == null -> {
                            MessOnboardingScreen(
                                selectedRole = data.selectedLoginRole,
                                displayName = profile.displayName,
                                photoData = profile.photoData,
                                isBusy = isBusy,
                                onCreateMess = { messName -> viewModel.createMess(messName) },
                                onJoinMess = { code -> viewModel.joinMess(code) },
                                onSwitchToUserLogin = { viewModel.switchLoginRolePreference(LoginRole.USER) },
                                onSignOut = onSignOut
                            )
                        }
                        data.roleMismatchBlocked -> {
                            RoleAccessBlockedScreen(
                                messName = data.mess.name,
                                activeManagerName = data.mess.activeManagerName,
                                onSwitchToUserMode = { viewModel.switchLoginRolePreference(LoginRole.USER) },
                                onSignOut = onSignOut
                            )
                        }
                        else -> {
                            MessWorkspaceShell(
                                data = data,
                                isBusy = isBusy,
                                isCheckingUpdates = isCheckingUpdates,
                                isLoadingHistory = isLoadingHistory,
                                viewModel = viewModel,
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessWorkspaceShell(
    data: MessDashboardData,
    isBusy: Boolean,
    isCheckingUpdates: Boolean,
    isLoadingHistory: Boolean,
    viewModel: MessViewModel,
    onSignOut: () -> Unit
) {
    var activeDestination by rememberSaveable { mutableStateOf(MessDestination.DASHBOARD) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()

    val visibleTabs = remember(data.isAuthorizedManager) {
        if (data.isAuthorizedManager) {
            listOf(MessTab.DASHBOARD, MessTab.MEAL_SHEET, MessTab.DEPOSITS, MessTab.SHOPPING)
        } else {
            listOf(MessTab.DASHBOARD, MessTab.MEAL_SHEET, MessTab.SETTINGS)
        }
    }

    LaunchedEffect(data.isAuthorizedManager) {
        if (!data.isAuthorizedManager &&
            (activeDestination == MessDestination.DEPOSITS || activeDestination == MessDestination.SHOPPING)
        ) {
            activeDestination = MessDestination.DASHBOARD
        }
    }

    val openMenu: () -> Unit = {
        drawerScope.launch { drawerState.open() }
    }
    val navigateTo: (MessDestination) -> Unit = { dest ->
        activeDestination = dest
        drawerScope.launch { drawerState.close() }
    }

    BackHandler(enabled = drawerState.isOpen || activeDestination != MessDestination.DASHBOARD) {
        if (drawerState.isOpen) {
            drawerScope.launch { drawerState.close() }
        } else {
            activeDestination = MessDestination.DASHBOARD
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = NeutralWhite,
                modifier = Modifier.width(290.dp)
            ) {
                val messName = data.mess?.name ?: "MessMate"
                val memberName = data.currentMember?.name ?: data.userProfile?.displayName ?: "Member"
                val photoData = data.currentMember?.photoData ?: data.userProfile?.photoData.orEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MemberAvatar(name = memberName, photoData = photoData, size = 48.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(memberName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(messName, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    StatusPill(
                        text = if (data.isAuthorizedManager) "Manager Portal" else "Member Account",
                        containerColor = if (data.isAuthorizedManager) SecondarySlateSoft else PrimaryCoralSoft,
                        contentColor = if (data.isAuthorizedManager) SecondarySlate else PrimaryCoral
                    )
                }
                HorizontalDivider(color = OutlineSubtle)
                Spacer(modifier = Modifier.height(8.dp))

                DrawerNavItem(
                    label = stringResource(R.string.dashboard),
                    icon = if (activeDestination == MessDestination.DASHBOARD) Icons.Filled.Dashboard else Icons.Outlined.Dashboard,
                    selected = activeDestination == MessDestination.DASHBOARD,
                    onClick = { navigateTo(MessDestination.DASHBOARD) },
                    testTag = "drawer_dashboard_item"
                )
                DrawerNavItem(
                    label = stringResource(R.string.meal_sheet),
                    icon = if (activeDestination == MessDestination.MEAL_SHEET) Icons.Filled.Restaurant else Icons.Outlined.Restaurant,
                    selected = activeDestination == MessDestination.MEAL_SHEET,
                    onClick = { navigateTo(MessDestination.MEAL_SHEET) },
                    testTag = "drawer_meal_sheet_item"
                )
                if (data.isAuthorizedManager) {
                    DrawerNavItem(
                        label = stringResource(R.string.deposits),
                        icon = if (activeDestination == MessDestination.DEPOSITS) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet,
                        selected = activeDestination == MessDestination.DEPOSITS,
                        onClick = { navigateTo(MessDestination.DEPOSITS) },
                        testTag = "drawer_deposits_item"
                    )
                    DrawerNavItem(
                        label = stringResource(R.string.shopping),
                        icon = if (activeDestination == MessDestination.SHOPPING) Icons.Filled.ShoppingBag else Icons.Outlined.ShoppingBag,
                        selected = activeDestination == MessDestination.SHOPPING,
                        onClick = { navigateTo(MessDestination.SHOPPING) },
                        testTag = "drawer_shopping_item"
                    )
                }
                DrawerNavItem(
                    label = stringResource(R.string.monthly_history),
                    icon = if (activeDestination == MessDestination.HISTORY) Icons.Filled.History else Icons.Outlined.History,
                    selected = activeDestination == MessDestination.HISTORY,
                    onClick = { navigateTo(MessDestination.HISTORY) },
                    testTag = "menu_history_item"
                )
                DrawerNavItem(
                    label = stringResource(R.string.settings),
                    icon = if (activeDestination == MessDestination.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                    selected = activeDestination == MessDestination.SETTINGS,
                    onClick = { navigateTo(MessDestination.SETTINGS) },
                    testTag = "drawer_settings_item"
                )

                Spacer(modifier = Modifier.weight(1f))
                HorizontalDivider(color = OutlineSubtle)
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.sign_out)) },
                    selected = false,
                    onClick = {
                        drawerScope.launch { drawerState.close() }
                        onSignOut()
                    },
                    icon = { Icon(Icons.Default.Logout, contentDescription = stringResource(R.string.sign_out_2)) },
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("drawer_sign_out_item"),
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedTextColor = SecondarySlate,
                        unselectedIconColor = SecondarySlate
                    )
                )
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            if (useRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = NeutralWhite,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        visibleTabs.forEach { tab ->
                            val dest = tab.toDestination()
                            val selected = activeDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = PrimaryCoral,
                                    selectedTextColor = PrimaryCoral,
                                    indicatorColor = PrimaryCoralSoft,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                        NavigationRailItem(
                            selected = activeDestination == MessDestination.HISTORY,
                            onClick = { activeDestination = MessDestination.HISTORY },
                            icon = {
                                Icon(
                                    imageVector = if (activeDestination == MessDestination.HISTORY) Icons.Filled.History else Icons.Outlined.History,
                                    contentDescription = stringResource(R.string.monthly_history)
                                )
                            },
                            label = { Text(stringResource(R.string.history)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = PrimaryCoral,
                                selectedTextColor = PrimaryCoral,
                                indicatorColor = PrimaryCoralSoft,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            ),
                            modifier = Modifier.testTag("rail_history_item")
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.widthIn(max = 760.dp)) {
                            DestinationContent(
                                destination = activeDestination,
                                data = data,
                                isBusy = isBusy,
                                isCheckingUpdates = isCheckingUpdates,
                                isLoadingHistory = isLoadingHistory,
                                viewModel = viewModel,
                                onOpenMenu = openMenu,
                                onNavigateTo = { activeDestination = it },
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            } else {
                Scaffold(
                    containerColor = NeutralCanvas,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        NavigationBar(containerColor = NeutralWhite) {
                            visibleTabs.forEach { tab ->
                                val dest = tab.toDestination()
                                val selected = activeDestination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeDestination = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = PrimaryCoral,
                                        selectedTextColor = PrimaryCoral,
                                        indicatorColor = PrimaryCoralSoft,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                ) { tabPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(tabPadding)
                    ) {
                        DestinationContent(
                            destination = activeDestination,
                            data = data,
                            isBusy = isBusy,
                            isCheckingUpdates = isCheckingUpdates,
                            isLoadingHistory = isLoadingHistory,
                            viewModel = viewModel,
                            onOpenMenu = openMenu,
                            onNavigateTo = { activeDestination = it },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}

private fun MessTab.toDestination(): MessDestination = when (this) {
    MessTab.DASHBOARD -> MessDestination.DASHBOARD
    MessTab.MEAL_SHEET -> MessDestination.MEAL_SHEET
    MessTab.DEPOSITS -> MessDestination.DEPOSITS
    MessTab.SHOPPING -> MessDestination.SHOPPING
    MessTab.SETTINGS -> MessDestination.SETTINGS
}

@Composable
private fun DrawerNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    NavigationDrawerItem(
        label = { Text(label) },
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = label) },
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .testTag(testTag),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = PrimaryCoralSoft,
            selectedIconColor = PrimaryCoral,
            selectedTextColor = PrimaryCoral,
            unselectedIconColor = TextSecondary,
            unselectedTextColor = TextPrimary
        )
    )
}

@Composable
private fun DestinationContent(
    destination: MessDestination,
    data: MessDashboardData,
    isBusy: Boolean,
    isCheckingUpdates: Boolean,
    isLoadingHistory: Boolean,
    viewModel: MessViewModel,
    onOpenMenu: () -> Unit,
    onNavigateTo: (MessDestination) -> Unit,
    onSignOut: () -> Unit
) {
    when (destination) {
        MessDestination.DASHBOARD -> DashboardScreen(
            data = data,
            onOpenMenu = onOpenMenu,
            onOpenMealSheet = { onNavigateTo(MessDestination.MEAL_SHEET) },
            onReviewMealRequest = { req, approve -> viewModel.reviewMealRequest(req, approve) },
            onSubmitMealRequest = { action, date, reason -> viewModel.submitMealRequest(action, date, reason) },
            onSendLowBalanceAlert = { title, msg -> viewModel.sendLowBalanceAlert(title, msg) },
            onPublishMonthlyReport = { viewModel.publishMonthlyReport() },
            onSubmitMonthReview = { month, rating, comment -> viewModel.submitMonthReview(month, rating, comment) },
            onAllowTransferAdmin = { target ->
                viewModel.transferAdminAndLogout(target) {
                    onSignOut()
                }
            },
            onShowMessage = { viewModel.showMessage(it) }
        )
        MessDestination.MEAL_SHEET -> MealSheetScreen(
            data = data,
            onOpenMenu = onOpenMenu,
            onSelectDate = { viewModel.selectDate(it) },
            onUpdateMeal = { date, member, reg, guest, half ->
                viewModel.updateDailyMeal(date, member, reg, guest, half)
            }
        )
        MessDestination.DEPOSITS -> DepositsScreen(
            data = data,
            isBusy = isBusy,
            onOpenMenu = onOpenMenu,
            onAddDeposit = { member, amount, date, note ->
                viewModel.addDeposit(member, amount, date, note)
            },
            onDeleteDeposit = { viewModel.deleteDeposit(it) }
        )
        MessDestination.SHOPPING -> ShoppingScreen(
            data = data,
            isBusy = isBusy,
            onOpenMenu = onOpenMenu,
            onAddShopping = { title, amount, buyer, date ->
                viewModel.addShopping(title, amount, buyer, date)
            },
            onDeleteShopping = { viewModel.deleteShopping(it) }
        )
        MessDestination.HISTORY -> HistoryScreen(
            data = data,
            isLoadingHistory = isLoadingHistory,
            onLoadEarlierMonths = { viewModel.loadEarlierMonths() },
            onOpenMenu = onOpenMenu,
            onBackToDashboard = { onNavigateTo(MessDestination.DASHBOARD) },
            onShowMessage = { viewModel.showMessage(it) }
        )
        MessDestination.SETTINGS -> SettingsScreen(
            data = data,
            isBusy = isBusy,
            isCheckingUpdates = isCheckingUpdates,
            onOpenMenu = onOpenMenu,
            onUpdateProfile = { name, photo -> viewModel.saveProfile(name, photo) },
            onCheckForUpdates = { viewModel.checkForUpdates() },
            onShowMessage = { viewModel.showMessage(it) },
            onSignOut = onSignOut
        )
    }
}
