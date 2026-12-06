package com.example.feature.rundown

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.EoFormatters
import com.example.core.designsystem.EoEmptyCard
import com.example.core.designsystem.MonoTimeTag
import com.example.core.designsystem.RundownStatusBadge
import com.example.core.designsystem.SyncStatusChip
import com.example.domain.model.EventProject
import com.example.domain.model.OrganizationMember
import com.example.domain.model.RolePermissions
import com.example.domain.model.RundownHistory
import com.example.domain.model.RundownItem
import com.example.domain.model.RundownStatus
import com.example.domain.model.UserRole
import com.example.feature.events.EventDetailViewModel
import com.example.ui.theme.EoManagerTheme
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEoStatusColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LiveRundownScreen(
    event: EventProject,
    members: List<OrganizationMember>,
    currentRole: UserRole,
    detailViewModel: EventDetailViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val rundownState by detailViewModel.rundownState.collectAsStateWithLifecycle()
    val history by detailViewModel.rundownHistory.collectAsStateWithLifecycle()
    val isOnline by detailViewModel.isOnline.collectAsStateWithLifecycle()
    val feedback by detailViewModel.feedback.collectAsStateWithLifecycle()

    val canControl = RolePermissions.canControlRundown(currentRole)
    val isLiveMode = event.liveModeActive

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        if (feedback != null) {
            snackbarHostState.showSnackbar(feedback!!)
            detailViewModel.consumeFeedback()
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }

    // Switch seamlessly into Dark Control Room theme when Live Mode is active!
    EoManagerTheme(liveDarkMode = isLiveMode) {
        val sc = LocalEoStatusColors.current
        val bgColor by animateColorAsState(
            targetValue = MaterialTheme.colorScheme.background,
            animationSpec = tween(260),
            label = "rundownBg"
        )

        val items = rundownState.items
        val activeItem = remember(items) {
            items.firstOrNull { it.statusEnum() == RundownStatus.IN_PROGRESS }
                ?: items.firstOrNull { it.statusEnum() == RundownStatus.DELAYED }
                ?: items.firstOrNull { it.statusEnum() == RundownStatus.UPCOMING }
        }
        val completedCount = remember(items) {
            items.count { it.statusEnum() == RundownStatus.COMPLETED || it.statusEnum() == RundownStatus.SKIPPED }
        }
        val delayedCount = remember(items) {
            items.count { it.statusEnum() == RundownStatus.DELAYED }
        }

        Scaffold(
            containerColor = bgColor,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("live_rundown_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                        }
                    },
                    title = {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isLiveMode) {
                                    PulsingLiveDot(color = sc.livePulse)
                                }
                                Text(
                                    text = if (isLiveMode) "LIVE RUNDOWN CONTROL" else "Persiapan Rundown",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = event.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showHistorySheet = true },
                            modifier = Modifier.testTag("rundown_history_button")
                        ) {
                            Icon(Icons.Filled.History, contentDescription = "Riwayat Perubahan Rundown")
                        }
                    }
                )
            },
            floatingActionButton = {
                if (canControl) {
                    FloatingActionButton(
                        onClick = { showAddDialog = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .testTag("add_rundown_fab")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Tambah Kegiatan Rundown")
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Mode Toggle + Honest Sync Header
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (isLiveMode) sc.livePulse.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isLiveMode) "Mode Pelaksanaan Langsung (Venue Dark)" else "Mode Persiapan Jadwal",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (event.statusEnum().canEnableLiveMode()) {
                                            "Status acara: ${event.statusEnum().label} · Siap Live Control"
                                        } else {
                                            "BR-06: Ubah status acara ke Persiapan/Berlangsung untuk Live Mode."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (canControl) {
                                    Switch(
                                        checked = isLiveMode,
                                        onCheckedChange = { enable ->
                                            detailViewModel.toggleLiveMode(event, enable)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedTrackColor = sc.livePulse,
                                            checkedThumbColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("live_mode_switch")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SyncStatusChip(
                                    isOnline = isOnline,
                                    hasPendingSync = rundownState.hasPendingWrites
                                )
                                Text(
                                    text = "$completedCount/${items.size} selesai" +
                                        if (delayedCount > 0) " · $delayedCount terlambat" else "",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                    color = if (delayedCount > 0) sc.delayed else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Honest Offline / Unsynced Warning Banner (SRS NFR Technical Note)
                if (!isOnline || rundownState.hasPendingWrites) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = sc.offlineWarningContainer),
                            border = BorderStroke(1.dp, sc.offlineWarning.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudOff,
                                    contentDescription = "Belum Tersinkronisasi",
                                    tint = sc.offlineWarning,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Perubahan disimpan di antrean lokal (Belum Tersinkronisasi). Pembaruan belum dikonfirmasi ke seluruh anggota tim hingga koneksi pulih.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Spotlight Active Cue Card in Live Mode
                if (isLiveMode && activeItem != null) {
                    item {
                        LiveSpotlightCard(
                            item = activeItem,
                            canControl = canControl,
                            onStatusChange = { status -> detailViewModel.updateRundownStatus(activeItem, status) }
                        )
                    }
                }

                if (items.isEmpty()) {
                    item {
                        EoEmptyCard(
                            icon = Icons.Filled.Schedule,
                            title = "Rundown Belum Disusun",
                            subtitle = "Tambahkan rangkaian kegiatan dengan waktu mulai, selesai (BR-04/BR-05), dan penanggung jawab.",
                            action = if (canControl) {
                                {
                                    Button(onClick = { showAddDialog = true }) {
                                        Text("Tambah Kegiatan Pertama")
                                    }
                                }
                            } else null
                        )
                    }
                } else {
                    items(items, key = { it.id }) { item ->
                        RundownTimelineCard(
                            item = item,
                            isLiveMode = isLiveMode,
                            canControl = canControl,
                            hasPendingSync = rundownState.hasPendingWrites || !isOnline,
                            onStatusChange = { newStatus ->
                                detailViewModel.updateRundownStatus(item, newStatus)
                            },
                            onDelete = { detailViewModel.deleteRundownItem(item) }
                        )
                    }
                }
            }
        }

        if (showAddDialog) {
            AddRundownDialog(
                members = members,
                onDismiss = { showAddDialog = false },
                onConfirm = { activity, desc, start, end, picId, picName ->
                    detailViewModel.createRundownItem(activity, desc, start, end, picId, picName)
                    showAddDialog = false
                }
            )
        }

        if (showHistorySheet) {
            ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
                RundownHistorySheetContent(history = history)
            }
        }
    }
}

@Composable
private fun PulsingLiveDot(color: Color) {
    val infiniteTransition = rememberInfiniteTransition(label = "livePulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    Box(
        modifier = Modifier
            .size(10.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveSpotlightCard(
    item: RundownItem,
    canControl: Boolean,
    onStatusChange: (RundownStatus) -> Unit
) {
    val sc = LocalEoStatusColors.current
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PulsingLiveDot(
                        color = if (item.statusEnum() == RundownStatus.DELAYED) sc.delayed else sc.livePulse
                    )
                    Text(
                        text = if (item.statusEnum() == RundownStatus.IN_PROGRESS) "KEGIATAN AKTIF SEKARANG" else "ANTREAN BERIKUTNYA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                RundownStatusBadge(status = item.statusEnum())
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "${item.startTime} – ${item.endTime}",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.activity,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!item.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "PIC: ${item.responsibleName} · Revisi #${item.revision} · Diubah oleh ${item.updatedByName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (canControl) {
                Spacer(modifier = Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onStatusChange(RundownStatus.IN_PROGRESS) },
                        colors = ButtonDefaults.buttonColors(containerColor = sc.inProgress),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("spotlight_start_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Mulai")
                    }
                    Button(
                        onClick = { onStatusChange(RundownStatus.COMPLETED) },
                        colors = ButtonDefaults.buttonColors(containerColor = sc.completed),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("spotlight_complete_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Selesai")
                    }
                    FilledTonalButton(
                        onClick = { onStatusChange(RundownStatus.DELAYED) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("spotlight_delay_button")
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delayed")
                    }
                    OutlinedButton(
                        onClick = { onStatusChange(RundownStatus.SKIPPED) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("spotlight_skip_button")
                    ) {
                        Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Lewati")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RundownTimelineCard(
    item: RundownItem,
    isLiveMode: Boolean,
    canControl: Boolean,
    hasPendingSync: Boolean,
    onStatusChange: (RundownStatus) -> Unit,
    onDelete: () -> Unit
) {
    val sc = LocalEoStatusColors.current
    val status = item.statusEnum()
    val borderColor = when (status) {
        RundownStatus.IN_PROGRESS -> sc.inProgress
        RundownStatus.DELAYED -> sc.delayed
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (status == RundownStatus.IN_PROGRESS || status == RundownStatus.DELAYED) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier.testTag("rundown_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonoTimeTag("${item.startTime} – ${item.endTime}")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RundownStatusBadge(status = status)
                    if (canControl && !isLiveMode) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Hapus kegiatan rundown",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.activity,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!item.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PIC: ${item.responsibleName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "rev.${item.revision} · ${EoFormatters.formatTimestamp(item.updatedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasPendingSync) sc.offlineWarning else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (canControl) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RundownStatus.entries.forEach { target ->
                        val selected = target == status
                        Surface(
                            onClick = { if (!selected) onStatusChange(target) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("rundown_status_${item.id}_${target.name}")
                        ) {
                            Text(
                                text = target.label,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddRundownDialog(
    members: List<OrganizationMember>,
    onDismiss: () -> Unit,
    onConfirm: (
        activity: String,
        description: String?,
        startTime: String,
        endTime: String,
        responsibleId: String,
        responsibleName: String
    ) -> Unit
) {
    var activity by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("09:00") }
    var endTime by remember { mutableStateOf("10:00") }
    var selectedMember by remember { mutableStateOf(members.firstOrNull()) }
    var picMenuExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Kegiatan Rundown") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = activity,
                    onValueChange = { activity = it; errorMsg = null },
                    label = { Text("Nama Kegiatan *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rundown_activity_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it; errorMsg = null },
                        label = { Text("Mulai (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("rundown_start_input")
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it; errorMsg = null },
                        label = { Text("Selesai (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("rundown_end_input")
                    )
                }
                if (members.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { picMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("PIC: ${selectedMember?.name ?: "Pilih PIC"}")
                        }
                        DropdownMenu(
                            expanded = picMenuExpanded,
                            onDismissRequest = { picMenuExpanded = false }
                        ) {
                            members.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text("${m.name} (${m.roleEnum().label})") },
                                    onClick = { selectedMember = m; picMenuExpanded = false }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Instruksi / Cue Panggung") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sMin = EoFormatters.parseTimeToMinutes(startTime)
                    val eMin = EoFormatters.parseTimeToMinutes(endTime)
                    when {
                        activity.trim().length < 2 -> errorMsg = "Nama kegiatan minimal 2 karakter."
                        sMin == null || eMin == null -> errorMsg = "BR-04: Gunakan format jam HH:mm (contoh 08:30)."
                        eMin <= sMin -> errorMsg = "BR-05: Waktu selesai harus lebih besar dari waktu mulai."
                        else -> onConfirm(
                            activity.trim(),
                            description.trim().ifEmpty { null },
                            startTime.trim(),
                            endTime.trim(),
                            selectedMember?.userId?.ifBlank { selectedMember?.id ?: "" } ?: "",
                            selectedMember?.name ?: "Koordinator"
                        )
                    }
                },
                modifier = Modifier.testTag("submit_rundown_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun RundownHistorySheetContent(history: List<RundownHistory>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(
            text = "Riwayat Perubahan Rundown",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Jejak audit otomatis (BR-07 & BR-08): mencatat pelaku, status, revisi, dan waktu server.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (history.isEmpty()) {
            Text(
                text = "Belum ada perubahan status rundown tercatat.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.height(340.dp)
            ) {
                items(history, key = { it.id }) { h ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = h.activity,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "rev.${h.revision}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${RundownStatus.fromRaw(h.previousStatus).label}  →  ${RundownStatus.fromRaw(h.newStatus).label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Oleh ${h.changedByName} · ${EoFormatters.formatTimestamp(h.changedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
