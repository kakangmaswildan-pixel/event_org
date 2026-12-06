package com.example.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.EoFormatters
import com.example.core.designsystem.EoMetricCard
import com.example.core.designsystem.EoSectionHeader
import com.example.core.designsystem.EventStatusBadge
import com.example.core.designsystem.RoleBadge
import com.example.core.designsystem.SyncStatusChip
import com.example.data.local.CachedRundownEntity
import com.example.domain.model.ActivityLog
import com.example.domain.model.EventProject
import com.example.domain.model.EventStatus
import com.example.domain.model.EventTask
import com.example.domain.model.EventTransaction
import com.example.domain.model.Organization
import com.example.domain.model.OrganizationMember
import com.example.domain.model.RolePermissions
import com.example.domain.model.RundownStatus
import com.example.domain.model.TaskStatus
import com.example.domain.model.TransactionType
import com.example.domain.model.UserRole
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEoStatusColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    organization: Organization?,
    currentMember: OrganizationMember?,
    events: List<EventProject>,
    allTasks: List<EventTask>,
    allTransactions: List<EventTransaction>,
    membersCount: Int,
    liveOrDelayedRundowns: List<CachedRundownEntity>,
    activityLogs: List<ActivityLog>,
    isOnline: Boolean,
    hasPendingWrites: Boolean,
    pendingSyncCount: Int,
    isSeedingSample: Boolean,
    onSeedSampleData: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenLiveRundown: (String) -> Unit,
    onNavigateTab: (Int) -> Unit,
    onOpenTeamSubTab: (Int) -> Unit,
    onCreateEventClick: () -> Unit
) {
    val role = currentMember?.roleEnum() ?: UserRole.OWNER
    val canViewFinance = RolePermissions.canViewFinance(role)
    val sc = LocalEoStatusColors.current

    var showNotificationsSheet by remember { mutableStateOf(false) }

    val activeEvents = remember(events) {
        events.filter { it.statusEnum() != EventStatus.ARCHIVED && it.statusEnum() != EventStatus.COMPLETED }
    }
    val completedTasks = remember(allTasks) { allTasks.count { it.statusEnum() == TaskStatus.DONE } }
    val totalIncome = remember(allTransactions) {
        allTransactions.filter { it.typeEnum() == TransactionType.INCOME }.sumOf { it.amount }
    }
    val totalExpense = remember(allTransactions) {
        allTransactions.filter { it.typeEnum() == TransactionType.EXPENSE }.sumOf { it.amount }
    }
    val netBalance = totalIncome - totalExpense
    val delayedRundowns = remember(liveOrDelayedRundowns) {
        liveOrDelayedRundowns.filter { it.status == RundownStatus.DELAYED.name }
    }
    val liveRundownEvent = remember(events, liveOrDelayedRundowns) {
        events.firstOrNull { it.liveModeActive || it.statusEnum() == EventStatus.LIVE }
            ?: liveOrDelayedRundowns.firstOrNull()?.let { rd -> events.firstOrNull { it.id == rd.eventId } }
            ?: activeEvents.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header: Greeting + Role + Sync + Activity Bell
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = organization?.name ?: "EO Manager",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val firstName = currentMember?.name?.substringBefore(" ") ?: "Tim EO"
                        Text(
                            text = "${EoFormatters.greetingByHour()}, $firstName!",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Berikut ringkasan operasional tim EO Anda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = { showNotificationsSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dashboard_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (activityLogs.isNotEmpty()) {
                                    Badge {
                                        Text(
                                            text = activityLogs.size.coerceAtMost(99).toString(),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Notifikasi & Riwayat Aktivitas",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoleBadge(role = role)
                    SyncStatusChip(
                        isOnline = isOnline,
                        hasPendingSync = hasPendingWrites,
                        pendingCount = pendingSyncCount
                    )
                }
            }
        }

        // Decision-Oriented Operational Alert Banner (Delayed or Active Live Rundown)
        if (delayedRundowns.isNotEmpty() || liveOrDelayedRundowns.isNotEmpty()) {
            item {
                val isDelayed = delayedRundowns.isNotEmpty()
                val highlight = delayedRundowns.firstOrNull() ?: liveOrDelayedRundowns.first()
                val targetEvent = events.firstOrNull { it.id == highlight.eventId }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenLiveRundown(highlight.eventId) }
                        .testTag("dashboard_live_alert_card"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDelayed) sc.delayedContainer else MaterialTheme.colorScheme.primaryContainer
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isDelayed) sc.delayed.copy(alpha = 0.45f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isDelayed) sc.delayed else sc.livePulse),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDelayed) Icons.Filled.Warning else Icons.Filled.PlayCircle,
                                contentDescription = "Alert Rundown",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isDelayed) "RUNDOWN TERLAMBAT (${delayedRundowns.size})" else "SEDANG BERLANGSUNG",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDelayed) sc.delayed else sc.livePulse,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${highlight.activity} · ${highlight.startTime}–${highlight.endTime}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (targetEvent != null) {
                                Text(
                                    text = "${targetEvent.name} · PIC: ${highlight.responsibleName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Buka Live Rundown",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 2x2 Operational KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EoMetricCard(
                        title = "Acara Aktif",
                        value = activeEvents.size.toString().padStart(2, '0'),
                        subtitle = "${events.size} total proyek",
                        icon = Icons.Filled.Event,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    EoMetricCard(
                        title = "Tugas Selesai",
                        value = "$completedTasks/${allTasks.size}",
                        subtitle = if (allTasks.isEmpty()) "Belum ada tugas" else "${(completedTasks * 100 / allTasks.size)}% tuntas",
                        icon = Icons.Filled.CheckCircle,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canViewFinance) {
                        EoMetricCard(
                            title = "Saldo Proyek",
                            value = EoFormatters.formatCompactRupiah(netBalance),
                            subtitle = "Masuk ${EoFormatters.formatCompactRupiah(totalIncome)}",
                            icon = Icons.Filled.AccountBalanceWallet,
                            accentColor = if (netBalance >= 0) sc.income else sc.expense,
                            useMonoValue = true,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        EoMetricCard(
                            title = "Live Rundown",
                            value = liveOrDelayedRundowns.size.toString(),
                            subtitle = if (delayedRundowns.isNotEmpty()) "${delayedRundowns.size} terlambat" else "Sesuai jadwal",
                            icon = Icons.Filled.PlayCircle,
                            accentColor = sc.inProgress,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    EoMetricCard(
                        title = "Anggota Tim",
                        value = membersCount.coerceAtLeast(1).toString(),
                        subtitle = "4 role kolaborasi",
                        icon = Icons.Filled.Groups,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Empty Workspace Optional Sample Data Banner (Confirmed Phase 1 choice)
        if (events.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_events_1796528124447),
                            contentDescription = "Ilustrasi ruang kerja kosong EO Manager",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(156.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Ruang Kerja EO Siap Digunakan",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Buat acara pertama Anda atau muat data contoh (Wedding Andi & Sinta, Seminar Teknologi, Live Rundown, Vendor, Inventaris, dan Transaksi).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onSeedSampleData,
                                enabled = !isSeedingSample,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("seed_sample_data_button")
                            ) {
                                if (isSeedingSample) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = "Muat Data Contoh",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Muat Data Contoh", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (RolePermissions.canManageEvents(role)) {
                                OutlinedButton(
                                    onClick = onCreateEventClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("dashboard_create_event_button")
                                ) {
                                    Text("Buat Acara", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Active Events Section
            item {
                EoSectionHeader(
                    title = "Acara Aktif",
                    actionLabel = "Lihat semua",
                    onActionClick = { onNavigateTab(1) }
                )
            }

            items(activeEvents.take(4), key = { it.id }) { event ->
                val eventTasks = allTasks.filter { it.eventId == event.id }
                val progress = if (eventTasks.isEmpty()) {
                    when (event.statusEnum()) {
                        EventStatus.PLANNING -> 0.2f
                        EventStatus.PREPARATION -> 0.65f
                        EventStatus.LIVE -> 0.85f
                        EventStatus.COMPLETED -> 1f
                        EventStatus.ARCHIVED -> 1f
                    }
                } else {
                    eventTasks.count { it.statusEnum() == TaskStatus.DONE }.toFloat() / eventTasks.size
                }
                ActiveEventOverviewCard(
                    event = event,
                    progress = progress,
                    taskSummary = if (eventTasks.isEmpty()) "Belum ada tugas" else "${eventTasks.count { it.statusEnum() == TaskStatus.DONE }}/${eventTasks.size} tugas selesai",
                    onClick = { onOpenEvent(event.id) }
                )
            }
        }

        // Quick Access Grid (Akses Cepat)
        item {
            EoSectionHeader(title = "Akses Cepat")
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickAccessTile(
                        title = "Live Rundown",
                        subtitle = liveRundownEvent?.name ?: "Pilih acara",
                        icon = Icons.Filled.PlayCircle,
                        accent = sc.livePulse,
                        onClick = {
                            if (liveRundownEvent != null) onOpenLiveRundown(liveRundownEvent.id)
                            else onNavigateTab(1)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_live_rundown")
                    )
                    QuickAccessTile(
                        title = "Tugas Tim",
                        subtitle = "${allTasks.count { it.statusEnum() != TaskStatus.DONE }} belum selesai",
                        icon = Icons.Filled.CheckCircle,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigateTab(2) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_tasks")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickAccessTile(
                        title = "Vendor",
                        subtitle = "Direktori internal",
                        icon = Icons.Filled.Storefront,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = { onOpenTeamSubTab(1) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_vendors")
                    )
                    QuickAccessTile(
                        title = "Inventaris",
                        subtitle = "Alat & kondisi",
                        icon = Icons.Filled.Inventory2,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = { onOpenTeamSubTab(2) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_inventory")
                    )
                }
                if (canViewFinance) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickAccessTile(
                            title = "Laporan Keuangan",
                            subtitle = EoFormatters.formatRupiah(netBalance),
                            icon = Icons.Filled.Assessment,
                            accent = sc.income,
                            onClick = { onNavigateTab(3) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_reports")
                        )
                        QuickAccessTile(
                            title = "Kalender & Klien",
                            subtitle = "Jadwal acara",
                            icon = Icons.Filled.CalendarMonth,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = { onNavigateTab(1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_calendar")
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(onDismissRequest = { showNotificationsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Pusat Notifikasi & Activity Log",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Riwayat perubahan operasional real-time organisasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (activityLogs.isEmpty()) {
                    Text(
                        text = "Belum ada aktivitas tercatat.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(360.dp)
                    ) {
                        items(activityLogs, key = { it.id }) { log ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = log.userName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = EoFormatters.formatTimestamp(log.timestamp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = log.summary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveEventOverviewCard(
    event: EventProject,
    progress: Float,
    taskSummary: String,
    onClick: () -> Unit
) {
    val pct = (progress * 100).toInt().coerceIn(0, 100)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("dashboard_event_card_${event.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = event.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                EventStatusBadge(status = event.statusEnum(), liveModeActive = event.liveModeActive)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${event.eventDate} · ${event.category} · ${event.location}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = taskSummary,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun QuickAccessTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
