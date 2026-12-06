package com.example.feature.events

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.EoFormatters
import com.example.core.designsystem.EoEmptyCard
import com.example.core.designsystem.EventStatusBadge
import com.example.core.designsystem.MonoTimeTag
import com.example.core.designsystem.PaymentStatusBadge
import com.example.core.designsystem.PriorityBadge
import com.example.core.designsystem.RundownStatusBadge
import com.example.core.designsystem.TaskStatusBadge
import com.example.domain.model.EventDocument
import com.example.domain.model.EventProject
import com.example.domain.model.EventStatus
import com.example.domain.model.EventTask
import com.example.domain.model.EventVendor
import com.example.domain.model.MeetingStatus
import com.example.domain.model.OrganizationMember
import com.example.domain.model.RolePermissions
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskStatus
import com.example.domain.model.TechnicalMeeting
import com.example.domain.model.TransactionType
import com.example.domain.model.UserRole
import com.example.domain.model.Vendor
import com.example.domain.model.VendorPaymentStatus
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEoStatusColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailScreen(
    event: EventProject,
    members: List<OrganizationMember>,
    orgVendors: List<Vendor>,
    currentRole: UserRole,
    currentUserId: String,
    detailViewModel: EventDetailViewModel,
    onBack: () -> Unit,
    onOpenLiveRundown: () -> Unit,
    onArchiveOrDeleteEvent: () -> Unit
) {
    BackHandler(onBack = onBack)

    val tasksState by detailViewModel.tasksState.collectAsStateWithLifecycle()
    val rundownState by detailViewModel.rundownState.collectAsStateWithLifecycle()
    val meetings by detailViewModel.meetings.collectAsStateWithLifecycle()
    val eventVendors by detailViewModel.eventVendors.collectAsStateWithLifecycle()
    val documents by detailViewModel.documents.collectAsStateWithLifecycle()
    val transactionsState by detailViewModel.transactionsState.collectAsStateWithLifecycle()
    val feedback by detailViewModel.feedback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        if (feedback != null) {
            snackbarHostState.showSnackbar(feedback!!)
            detailViewModel.consumeFeedback()
        }
    }

    val canManageEvents = RolePermissions.canManageEvents(currentRole)
    val canViewFinance = RolePermissions.canViewFinance(currentRole)

    val tabs = remember(canViewFinance) {
        buildList {
            add("Ringkasan")
            add("Rundown")
            add("Tugas")
            add("Meeting")
            add("Vendor")
            if (canViewFinance) add("Keuangan")
        }
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showStatusMenu by remember { mutableStateOf(false) }
    var showAddDocDialog by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showAddMeetingDialog by remember { mutableStateOf(false) }
    var showAssignVendorDialog by remember { mutableStateOf(false) }
    var showArchiveConfirm by remember { mutableStateOf(false) }

    val sc = LocalEoStatusColors.current

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("event_detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = event.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${event.eventDate} · ${event.category}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (currentRole == UserRole.OWNER) {
                        IconButton(
                            onClick = { showArchiveConfirm = true },
                            modifier = Modifier.testTag("event_archive_delete_button")
                        ) {
                            Icon(
                                imageVector = if (event.hasTransactions) Icons.Filled.Archive else Icons.Filled.Delete,
                                contentDescription = if (event.hasTransactions) "Arsipkan Acara" else "Hapus Acara"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Event Hub Header Strip + Live Rundown Launcher
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable(enabled = canManageEvents) { showStatusMenu = true }
                            ) {
                                EventStatusBadge(status = event.statusEnum(), liveModeActive = event.liveModeActive)
                                if (canManageEvents) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Ubah status",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showStatusMenu,
                                onDismissRequest = { showStatusMenu = false }
                            ) {
                                EventStatus.entries.forEach { st ->
                                    DropdownMenuItem(
                                        text = { Text(st.label) },
                                        onClick = {
                                            detailViewModel.updateEventStatus(event, st)
                                            showStatusMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onOpenLiveRundown,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (event.liveModeActive) sc.livePulse else MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("open_live_rundown_button")
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (event.liveModeActive) "Live Control" else "Live Rundown")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.LocationOn,
                            contentDescription = "Lokasi",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${event.location} · Koordinator: ${event.managerName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab.coerceAtMost(tabs.lastIndex),
                edgePadding = 16.dp
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) }
                    )
                }
            }

            // Tab Contents
            when (tabs[selectedTab.coerceAtMost(tabs.lastIndex)]) {
                "Ringkasan" -> EventOverviewTab(
                    event = event,
                    documents = documents,
                    canManage = canManageEvents,
                    showBudget = canViewFinance,
                    onAddDocument = { showAddDocDialog = true }
                )
                "Rundown" -> EventRundownPreviewTab(
                    items = rundownState.items,
                    onOpenLiveRundown = onOpenLiveRundown
                )
                "Tugas" -> EventTasksTab(
                    tasks = tasksState.items,
                    currentRole = currentRole,
                    currentUserId = currentUserId,
                    onAddTask = { showAddTaskDialog = true },
                    onToggleDone = { task ->
                        val next = if (task.statusEnum() == TaskStatus.DONE) TaskStatus.IN_PROGRESS else TaskStatus.DONE
                        detailViewModel.updateTaskProgress(task, next, task.checklist, task.completionNote)
                    }
                )
                "Meeting" -> EventMeetingsTab(
                    meetings = meetings,
                    canManage = RolePermissions.canManageMeetings(currentRole),
                    onAddMeeting = { showAddMeetingDialog = true },
                    onMarkCompleted = { m ->
                        detailViewModel.updateMeetingDecisions(m, m.decisions, m.actionItems, MeetingStatus.COMPLETED)
                    }
                )
                "Vendor" -> EventVendorsTab(
                    eventVendors = eventVendors,
                    canManage = RolePermissions.canManageVendors(currentRole),
                    onAssignVendor = { showAssignVendorDialog = true },
                    onCyclePayment = { ev ->
                        val next = when (ev.paymentStatusEnum()) {
                            VendorPaymentStatus.UNPAID -> VendorPaymentStatus.DP_PAID
                            VendorPaymentStatus.DP_PAID -> VendorPaymentStatus.PAID
                            VendorPaymentStatus.PAID -> VendorPaymentStatus.PAID
                        }
                        detailViewModel.updateEventVendorPayment(ev, next)
                    }
                )
                "Keuangan" -> EventFinanceSummaryTab(
                    event = event,
                    transactions = transactionsState.items
                )
            }
        }
    }

    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirm = false },
            title = { Text(if (event.hasTransactions) "Arsipkan Acara (BR-11)" else "Hapus Acara?") },
            text = {
                Text(
                    if (event.hasTransactions) {
                        "Acara ini memiliki riwayat transaksi keuangan sehingga tidak dapat dihapus permanen. Acara akan dipindahkan ke status Arsip."
                    } else {
                        "Yakin ingin menghapus acara \"${event.name}\" secara permanen?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showArchiveConfirm = false
                        onArchiveOrDeleteEvent()
                        onBack()
                    }
                ) {
                    Text(if (event.hasTransactions) "Arsipkan" else "Hapus")
                }
            },
            dismissButton = { TextButton(onClick = { showArchiveConfirm = false }) { Text("Batal") } }
        )
    }

    if (showAddDocDialog) {
        SimpleAddDocumentDialog(
            onDismiss = { showAddDocDialog = false },
            onConfirm = { title, type, url, notes ->
                detailViewModel.addDocument(title, type, url, notes)
                showAddDocDialog = false
            }
        )
    }

    if (showAddTaskDialog) {
        SimpleAddEventTaskDialog(
            members = members,
            onDismiss = { showAddTaskDialog = false },
            onConfirm = { title, desc, picId, picName, priority, deadline, checklist ->
                detailViewModel.createTask(event.name, title, desc, picId, picName, priority, deadline, checklist)
                showAddTaskDialog = false
            }
        )
    }

    if (showAddMeetingDialog) {
        AddMeetingDialog(
            onDismiss = { showAddMeetingDialog = false },
            onConfirm = { title, schedule, location, participants, decisions, actions ->
                detailViewModel.createMeeting(
                    title, schedule, location, participants, decisions, actions, MeetingStatus.SCHEDULED
                )
                showAddMeetingDialog = false
            }
        )
    }

    if (showAssignVendorDialog) {
        AssignVendorDialog(
            orgVendors = orgVendors,
            onDismiss = { showAssignVendorDialog = false },
            onConfirm = { vendorId, name, service, contract, notes ->
                detailViewModel.assignVendor(vendorId, name, service, contract, VendorPaymentStatus.UNPAID, notes)
                showAssignVendorDialog = false
            }
        )
    }
}

@Composable
private fun EventOverviewTab(
    event: EventProject,
    documents: List<EventDocument>,
    canManage: Boolean,
    showBudget: Boolean,
    onAddDocument: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Detail Proyek", style = MaterialTheme.typography.titleMedium)
                    Text("Klien: ${event.clientName ?: "Internal / Belum ditentukan"}", style = MaterialTheme.typography.bodyMedium)
                    Text("Koordinator: ${event.managerName}", style = MaterialTheme.typography.bodyMedium)
                    if (showBudget) {
                        Text(
                            text = "Anggaran Proyek: ${EoFormatters.formatRupiah(event.budget)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (!event.description.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = event.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dokumen & Kebutuhan Acara", style = MaterialTheme.typography.titleMedium)
                if (canManage) {
                    TextButton(onClick = onAddDocument) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tambah")
                    }
                }
            }
        }

        if (documents.isEmpty()) {
            item {
                EoEmptyCard(
                    icon = Icons.Filled.Description,
                    title = "Belum Ada Dokumen",
                    subtitle = "Catat tautan floorplan, kontrak klien, atau daftar kebutuhan teknis acara."
                )
            }
        } else {
            items(documents, key = { it.id }) { doc ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(doc.title, style = MaterialTheme.typography.titleSmall)
                        Text(doc.docType, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (!doc.notes.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(doc.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!doc.fileUrl.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(doc.fileUrl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventRundownPreviewTab(
    items: List<com.example.domain.model.RundownItem>,
    onOpenLiveRundown: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = onOpenLiveRundown,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Filled.PlayCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Buka Layar Penuh Live Rundown Control")
            }
        }
        if (items.isEmpty()) {
            item {
                EoEmptyCard(
                    icon = Icons.Filled.Schedule,
                    title = "Belum Ada Item Rundown",
                    subtitle = "Buka Live Rundown Control untuk menyusun jadwal acara."
                )
            }
        } else {
            items(items, key = { it.id }) { item ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            MonoTimeTag("${item.startTime} – ${item.endTime}")
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(item.activity, style = MaterialTheme.typography.titleSmall)
                            Text("PIC: ${item.responsibleName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RundownStatusBadge(status = item.statusEnum())
                    }
                }
            }
        }
    }
}

@Composable
private fun EventTasksTab(
    tasks: List<EventTask>,
    currentRole: UserRole,
    currentUserId: String,
    onAddTask: () -> Unit,
    onToggleDone: (EventTask) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (RolePermissions.canCreateTasks(currentRole)) {
            item {
                OutlinedButton(
                    onClick = onAddTask,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Tugas Acara")
                }
            }
        }
        if (tasks.isEmpty()) {
            item {
                EoEmptyCard(
                    icon = Icons.Filled.TaskAlt,
                    title = "Belum Ada Tugas",
                    subtitle = "Tambahkan tugas dan checklist persiapan untuk kru acara ini."
                )
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                val canEdit = RolePermissions.canUpdateTask(currentRole, task, currentUserId)
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(task.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Spacer(modifier = Modifier.width(6.dp))
                            TaskStatusBadge(status = task.statusEnum())
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            PriorityBadge(priority = task.priorityEnum())
                            Text(
                                text = "PIC: ${task.assignedToName} · DL: ${task.deadline}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canEdit) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = { onToggleDone(task) }) {
                                Text(if (task.statusEnum() == TaskStatus.DONE) "Tandai Belum Selesai" else "Tandai Selesai")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventMeetingsTab(
    meetings: List<TechnicalMeeting>,
    canManage: Boolean,
    onAddMeeting: () -> Unit,
    onMarkCompleted: (TechnicalMeeting) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (canManage) {
            item {
                OutlinedButton(
                    onClick = onAddMeeting,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Catat Technical Meeting")
                }
            }
        }
        if (meetings.isEmpty()) {
            item {
                EoEmptyCard(
                    icon = Icons.Filled.Groups,
                    title = "Belum Ada Technical Meeting",
                    subtitle = "Dokumentasikan jadwal, peserta, keputusan rapat, dan action items."
                )
            }
        } else {
            items(meetings, key = { it.id }) { m ->
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(m.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(m.statusEnum().label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("${m.schedule} · ${m.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (m.decisions.isNotBlank()) {
                            Text("Keputusan: ${m.decisions}", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (m.actionItems.isNotEmpty()) {
                            Text("Action Items:", style = MaterialTheme.typography.labelLarge)
                            m.actionItems.forEach { ai ->
                                Text("• $ai", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (canManage && m.statusEnum() == MeetingStatus.SCHEDULED) {
                            TextButton(onClick = { onMarkCompleted(m) }) {
                                Text("Tandai Meeting Selesai")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventVendorsTab(
    eventVendors: List<EventVendor>,
    canManage: Boolean,
    onAssignVendor: () -> Unit,
    onCyclePayment: (EventVendor) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (canManage) {
            item {
                OutlinedButton(
                    onClick = onAssignVendor,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tugaskan Vendor ke Acara")
                }
            }
        }
        if (eventVendors.isEmpty()) {
            item {
                EoEmptyCard(
                    icon = Icons.Filled.Storefront,
                    title = "Belum Ada Vendor Acara",
                    subtitle = "Hubungkan vendor internal beserta nilai kontrak dan status pembayarannya."
                )
            }
        } else {
            items(eventVendors, key = { it.id }) { ev ->
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(ev.vendorName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = EoFormatters.formatRupiah(ev.contractValue),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text("${ev.service} · Status: ${ev.paymentStatusEnum().label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!ev.notes.isNullOrBlank()) {
                            Text(ev.notes, style = MaterialTheme.typography.bodySmall)
                        }
                        if (canManage && ev.paymentStatusEnum() != VendorPaymentStatus.PAID) {
                            TextButton(onClick = { onCyclePayment(ev) }) {
                                Text(
                                    if (ev.paymentStatusEnum() == VendorPaymentStatus.UNPAID) "Tandai DP Dibayar" else "Tandai Lunas"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventFinanceSummaryTab(
    event: EventProject,
    transactions: List<com.example.domain.model.EventTransaction>
) {
    val sc = LocalEoStatusColors.current
    val income = transactions.filter { it.typeEnum() == TransactionType.INCOME }.sumOf { it.amount }
    val expense = transactions.filter { it.typeEnum() == TransactionType.EXPENSE }.sumOf { it.amount }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ringkasan Keuangan Acara", style = MaterialTheme.typography.titleMedium)
                    Text("Anggaran: ${EoFormatters.formatRupiah(event.budget)}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
                    Text("Pemasukan: ${EoFormatters.formatRupiah(income)}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono), color = sc.income)
                    Text("Pengeluaran: ${EoFormatters.formatRupiah(expense)}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono), color = sc.expense)
                    Text("Saldo Acara: ${EoFormatters.formatRupiah(income - expense)}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold))
                }
            }
        }
        items(transactions, key = { it.id }) { tx ->
            val isIncome = tx.typeEnum() == TransactionType.INCOME
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.description, style = MaterialTheme.typography.titleSmall)
                        Text("${tx.category} · ${tx.date}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = (if (isIncome) "+" else "-") + EoFormatters.formatRupiah(tx.amount),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = if (isIncome) sc.income else sc.expense
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        PaymentStatusBadge(status = tx.paymentStatusEnum())
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpleAddDocumentDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String?, String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var docType by remember { mutableStateOf("Layout & Teknis") }
    var url by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Dokumen Acara") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Dokumen *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = docType, onValueChange = { docType = it }, label = { Text("Kategori") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Tautan / Referensi File") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.trim().length >= 2) onConfirm(title.trim(), docType.trim(), url.trim().ifEmpty { null }, notes.trim().ifEmpty { null }) }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun SimpleAddEventTaskDialog(
    members: List<OrganizationMember>,
    onDismiss: () -> Unit,
    onConfirm: (String, String?, String, String, TaskPriority, String, List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf("H-2 Acara") }
    var checklistRaw by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var selectedPic by remember { mutableStateOf(members.firstOrNull()) }
    var picExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Tugas Acara") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Tugas *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = deadline, onValueChange = { deadline = it }, label = { Text("Deadline *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (members.isNotEmpty()) {
                    Box {
                        OutlinedButton(onClick = { picExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Penanggung Jawab: ${selectedPic?.name ?: "Pilih"}")
                        }
                        DropdownMenu(expanded = picExpanded, onDismissRequest = { picExpanded = false }) {
                            members.forEach { m ->
                                DropdownMenuItem(text = { Text(m.name) }, onClick = { selectedPic = m; picExpanded = false })
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TaskPriority.LOW, TaskPriority.MEDIUM, TaskPriority.HIGH, TaskPriority.URGENT).forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                    }
                }
                OutlinedTextField(value = checklistRaw, onValueChange = { checklistRaw = it }, label = { Text("Checklist (pisahkan baris baru)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Deskripsi") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length >= 2 && deadline.trim().isNotEmpty()) {
                        onConfirm(
                            title.trim(),
                            desc.trim().ifEmpty { null },
                            selectedPic?.userId?.ifBlank { selectedPic?.id ?: "" } ?: "",
                            selectedPic?.name ?: "Kru",
                            priority,
                            deadline.trim(),
                            checklistRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        )
                    }
                }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun AddMeetingDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, List<String>, String, List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("10 Desember 2026 · 14:00") }
    var location by remember { mutableStateOf("Ruang Meeting EO / Online") }
    var participants by remember { mutableStateOf("Tim Inti, Vendor Utama") }
    var decisions by remember { mutableStateOf("") }
    var actionItems by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Technical Meeting") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Meeting *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = schedule, onValueChange = { schedule = it }, label = { Text("Jadwal *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Lokasi *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = participants, onValueChange = { participants = it }, label = { Text("Peserta (pisah koma)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = decisions, onValueChange = { decisions = it }, label = { Text("Keputusan Meeting") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = actionItems, onValueChange = { actionItems = it }, label = { Text("Action Items (pisah baris)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length >= 2 && schedule.trim().length >= 3 && location.trim().isNotEmpty()) {
                        onConfirm(
                            title.trim(),
                            schedule.trim(),
                            location.trim(),
                            participants.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                            decisions.trim(),
                            actionItems.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        )
                    }
                }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun AssignVendorDialog(
    orgVendors: List<Vendor>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Long, String?) -> Unit
) {
    var selectedVendor by remember { mutableStateOf(orgVendors.firstOrNull()) }
    var customName by remember { mutableStateOf(orgVendors.firstOrNull()?.name ?: "") }
    var customService by remember { mutableStateOf(orgVendors.firstOrNull()?.service ?: "") }
    var contractText by remember { mutableStateOf("5000000") }
    var notes by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tugaskan Vendor Acara") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (orgVendors.isNotEmpty()) {
                    Box {
                        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Dari Direktori: ${selectedVendor?.name ?: "Pilih"}")
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            orgVendors.forEach { v ->
                                DropdownMenuItem(
                                    text = { Text("${v.name} · ${v.service}") },
                                    onClick = {
                                        selectedVendor = v
                                        customName = v.name
                                        customService = v.service
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(value = customName, onValueChange = { customName = it }, label = { Text("Nama Vendor *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = customService, onValueChange = { customService = it }, label = { Text("Layanan *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = contractText,
                    onValueChange = { contractText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nilai Kontrak (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan Kontrak") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (customName.trim().isNotEmpty()) {
                        onConfirm(
                            selectedVendor?.id ?: "",
                            customName.trim(),
                            customService.trim().ifEmpty { "Vendor" },
                            contractText.toLongOrNull() ?: 0L,
                            notes.trim().ifEmpty { null }
                        )
                    }
                }
            ) { Text("Tugaskan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
