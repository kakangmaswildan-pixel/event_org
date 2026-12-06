package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.common.NetworkMonitor
import com.example.data.local.EoLocalDatabase
import com.example.data.remote.authStateFlow
import com.example.data.remote.performSignOut
import com.example.data.repository.EoEventRepository
import com.example.data.repository.EoWorkspaceRepository
import com.example.domain.model.RolePermissions
import com.example.domain.model.UserRole
import com.example.feature.auth.AuthScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.events.EventDetailScreen
import com.example.feature.events.EventDetailViewModel
import com.example.feature.events.EventsScreen
import com.example.feature.finance.FinanceScreen
import com.example.feature.rundown.LiveRundownScreen
import com.example.feature.tasks.TasksScreen
import com.example.feature.team.TeamResourceScreen
import com.example.feature.workspace.EoWorkspaceViewModel
import com.example.ui.theme.EoManagerTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EoManagerTheme(liveDarkMode = false) {
                EoManagerRoot()
            }
        }
    }
}

private sealed interface WorkspaceRoute {
    data object Tabs : WorkspaceRoute
    data class EventDetail(val eventId: String) : WorkspaceRoute
    data class LiveRundown(val eventId: String, val returnToEventDetail: Boolean) : WorkspaceRoute
}

private data class NavTabItem(
    val index: Int,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun EoManagerRoot() {
    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        if (currentUser == null) {
            AuthScreen(onAuthSuccess = { /* Reactive authStateFlow transitions automatically */ })
        } else {
            val uid = currentUser!!.uid
            key(uid) {
                MainWorkspaceHost(currentUserId = uid)
            }
        }
    }
}

@Composable
private fun MainWorkspaceHost(currentUserId: String) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Named Firestore database bound explicitly from R.string.firestore_database_id
    val repositories = remember(appContext) {
        val db = FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
        val localDao = EoLocalDatabase.getInstance(appContext).eoLocalDao()
        val workspaceRepo = EoWorkspaceRepository(db = db)
        val eventRepo = EoEventRepository(
            db = db,
            localDao = localDao,
            workspaceRepository = workspaceRepo,
            networkMonitor = NetworkMonitor(appContext)
        )
        workspaceRepo to eventRepo
    }
    val workspaceRepo = repositories.first
    val eventRepo = repositories.second

    val workspaceViewModel: EoWorkspaceViewModel = viewModel(
        key = "workspace_$currentUserId",
        factory = viewModelFactory {
            initializer {
                EoWorkspaceViewModel(
                    workspaceRepo = workspaceRepo,
                    eventRepo = eventRepo,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val meta by workspaceViewModel.meta.collectAsStateWithLifecycle()
    val organization by workspaceViewModel.organization.collectAsStateWithLifecycle()
    val currentMember by workspaceViewModel.currentMember.collectAsStateWithLifecycle()
    val members by workspaceViewModel.members.collectAsStateWithLifecycle()
    val clients by workspaceViewModel.clients.collectAsStateWithLifecycle()
    val vendors by workspaceViewModel.vendors.collectAsStateWithLifecycle()
    val inventory by workspaceViewModel.inventory.collectAsStateWithLifecycle()
    val activityLogs by workspaceViewModel.activityLogs.collectAsStateWithLifecycle()
    val events by workspaceViewModel.events.collectAsStateWithLifecycle()
    val eventsHasPendingWrites by workspaceViewModel.eventsHasPendingWrites.collectAsStateWithLifecycle()
    val allTasks by workspaceViewModel.allTasks.collectAsStateWithLifecycle()
    val allTransactions by workspaceViewModel.allTransactions.collectAsStateWithLifecycle()
    val liveOrDelayedRundowns by workspaceViewModel.liveOrDelayedRundowns.collectAsStateWithLifecycle()
    val isOnline by workspaceViewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncs by workspaceViewModel.pendingSyncs.collectAsStateWithLifecycle()

    val currentRole = currentMember?.roleEnum() ?: UserRole.OWNER

    var selectedTab by remember { mutableIntStateOf(0) }
    var teamSubTab by remember { mutableIntStateOf(0) }
    var openCreateEventDialog by remember { mutableStateOf(false) }
    var route by remember { mutableStateOf<WorkspaceRoute>(WorkspaceRoute.Tabs) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(meta.feedbackMessage) {
        val msg = meta.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            workspaceViewModel.consumeFeedback()
        }
    }

    if (meta.isBootstrapping) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(modifier = Modifier.size(36.dp))
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Menyiapkan ruang kerja EO Manager…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    if (meta.errorMessage != null && organization == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Gagal Memuat Ruang Kerja",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = meta.errorMessage ?: "Terjadi kesalahan koneksi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { performSignOut(credentialManager, scope) }) {
                    Text("Keluar & Masuk Ulang")
                }
            }
        }
        return
    }

    when (val activeRoute = route) {
        is WorkspaceRoute.EventDetail -> {
            val event = events.firstOrNull { it.id == activeRoute.eventId }
            if (event == null) {
                LaunchedEffect(Unit) { route = WorkspaceRoute.Tabs }
            } else {
                val detailViewModel: EventDetailViewModel = viewModel(
                    key = "detail_${currentUserId}_${event.id}",
                    factory = viewModelFactory {
                        initializer {
                            EventDetailViewModel(
                                eventRepo = eventRepo,
                                eventId = event.id,
                                currentUserId = currentUserId,
                                canViewFinance = RolePermissions.canViewFinance(currentRole)
                            )
                        }
                    }
                )
                EventDetailScreen(
                    event = event,
                    members = members,
                    orgVendors = vendors,
                    currentRole = currentRole,
                    currentUserId = currentUserId,
                    detailViewModel = detailViewModel,
                    onBack = {
                        workspaceViewModel.refreshLocalCache()
                        route = WorkspaceRoute.Tabs
                    },
                    onOpenLiveRundown = {
                        route = WorkspaceRoute.LiveRundown(eventId = event.id, returnToEventDetail = true)
                    },
                    onArchiveOrDeleteEvent = {
                        workspaceViewModel.deleteOrArchiveEvent(event)
                        route = WorkspaceRoute.Tabs
                    }
                )
            }
        }

        is WorkspaceRoute.LiveRundown -> {
            val event = events.firstOrNull { it.id == activeRoute.eventId }
            if (event == null) {
                LaunchedEffect(Unit) { route = WorkspaceRoute.Tabs }
            } else {
                val detailViewModel: EventDetailViewModel = viewModel(
                    key = "detail_${currentUserId}_${event.id}",
                    factory = viewModelFactory {
                        initializer {
                            EventDetailViewModel(
                                eventRepo = eventRepo,
                                eventId = event.id,
                                currentUserId = currentUserId,
                                canViewFinance = RolePermissions.canViewFinance(currentRole)
                            )
                        }
                    }
                )
                LiveRundownScreen(
                    event = event,
                    members = members,
                    currentRole = currentRole,
                    detailViewModel = detailViewModel,
                    onBack = {
                        workspaceViewModel.refreshLocalCache()
                        route = if (activeRoute.returnToEventDetail) {
                            WorkspaceRoute.EventDetail(event.id)
                        } else {
                            WorkspaceRoute.Tabs
                        }
                    }
                )
            }
        }

        WorkspaceRoute.Tabs -> {
            val navItems = remember {
                listOf(
                    NavTabItem(0, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
                    NavTabItem(1, R.string.nav_events, Icons.Filled.Event, Icons.Outlined.Event, "nav_events"),
                    NavTabItem(2, R.string.nav_tasks, Icons.Filled.TaskAlt, Icons.Outlined.TaskAlt, "nav_tasks"),
                    NavTabItem(3, R.string.nav_finance, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_finance"),
                    NavTabItem(4, R.string.nav_team, Icons.Filled.Groups, Icons.Outlined.Groups, "nav_team")
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
                    Box(modifier = contentModifier) {
                        when (selectedTab) {
                            0 -> DashboardScreen(
                                organization = organization,
                                currentMember = currentMember,
                                events = events,
                                allTasks = allTasks,
                                allTransactions = allTransactions,
                                membersCount = members.size,
                                liveOrDelayedRundowns = liveOrDelayedRundowns,
                                activityLogs = activityLogs,
                                isOnline = isOnline,
                                hasPendingWrites = eventsHasPendingWrites,
                                pendingSyncCount = pendingSyncs.size,
                                isSeedingSample = meta.isSeedingSample,
                                onSeedSampleData = workspaceViewModel::seedSampleData,
                                onOpenEvent = { eventId ->
                                    route = WorkspaceRoute.EventDetail(eventId)
                                },
                                onOpenLiveRundown = { eventId ->
                                    route = WorkspaceRoute.LiveRundown(eventId = eventId, returnToEventDetail = false)
                                },
                                onNavigateTab = { tab -> selectedTab = tab },
                                onOpenTeamSubTab = { sub ->
                                    teamSubTab = sub
                                    selectedTab = 4
                                },
                                onCreateEventClick = {
                                    openCreateEventDialog = true
                                    selectedTab = 1
                                }
                            )

                            1 -> EventsScreen(
                                events = events,
                                clients = clients,
                                members = members,
                                currentMember = currentMember,
                                openCreateDialogImmediately = openCreateEventDialog,
                                onCreateDialogConsumed = { openCreateEventDialog = false },
                                onOpenEventDetail = { eventId ->
                                    route = WorkspaceRoute.EventDetail(eventId)
                                },
                                onOpenClientsDirectory = {
                                    teamSubTab = 3
                                    selectedTab = 4
                                },
                                onCreateEvent = workspaceViewModel::createEvent
                            )

                            2 -> TasksScreen(
                                tasks = allTasks,
                                events = events,
                                members = members,
                                currentRole = currentRole,
                                currentUserId = currentUserId,
                                onCreateTask = workspaceViewModel::createTask,
                                onUpdateTaskProgress = workspaceViewModel::updateTaskProgress
                            )

                            3 -> FinanceScreen(
                                events = events,
                                transactions = allTransactions,
                                tasks = allTasks,
                                currentRole = currentRole,
                                onCreateTransaction = workspaceViewModel::createTransaction,
                                onUpdateTransaction = workspaceViewModel::updateTransaction
                            )

                            4 -> TeamResourceScreen(
                                organization = organization,
                                currentMember = currentMember,
                                currentUserId = currentUserId,
                                members = members,
                                vendors = vendors,
                                inventory = inventory,
                                clients = clients,
                                selectedSubTab = teamSubTab,
                                onSubTabChange = { teamSubTab = it },
                                onUpdateOrganization = workspaceViewModel::updateOrganizationProfile,
                                onAddMember = workspaceViewModel::addTeamMember,
                                onUpdateMemberRole = workspaceViewModel::updateMemberRole,
                                onDeleteMember = workspaceViewModel::deleteTeamMember,
                                onAddVendor = workspaceViewModel::addVendor,
                                onDeleteVendor = workspaceViewModel::deleteVendor,
                                onAddInventory = workspaceViewModel::addInventoryItem,
                                onUpdateInventory = workspaceViewModel::updateInventoryStatus,
                                onDeleteInventory = workspaceViewModel::deleteInventoryItem,
                                onAddClient = workspaceViewModel::addClient,
                                onDeleteClient = workspaceViewModel::deleteClient,
                                onSignOut = { performSignOut(credentialManager, scope) }
                            )
                        }
                    }
                }

                if (useNavigationRail) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            navItems.forEach { item ->
                                val selected = selectedTab == item.index
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTab = item.index },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets.safeDrawing,
                            containerColor = MaterialTheme.colorScheme.background
                        ) { innerPadding ->
                            mainContent(
                                Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            )
                        }
                    }
                } else {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                navItems.forEach { item ->
                                    val selected = selectedTab == item.index
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { selectedTab = item.index },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = stringResource(item.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(item.labelRes)) },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        mainContent(
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        )
                    }
                }
            }
        }
    }
}
