package com.example.feature.finance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.common.EoFormatters
import com.example.core.designsystem.EoEmptyCard
import com.example.core.designsystem.EoSectionHeader
import com.example.core.designsystem.PaymentStatusBadge
import com.example.domain.model.EventProject
import com.example.domain.model.EventStatus
import com.example.domain.model.EventTask
import com.example.domain.model.EventTransaction
import com.example.domain.model.PaymentStatus
import com.example.domain.model.RolePermissions
import com.example.domain.model.TaskStatus
import com.example.domain.model.TransactionType
import com.example.domain.model.UserRole
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEoStatusColors

@Composable
fun FinanceScreen(
    events: List<EventProject>,
    transactions: List<EventTransaction>,
    tasks: List<EventTask>,
    currentRole: UserRole,
    onCreateTransaction: (
        eventId: String,
        eventName: String,
        type: TransactionType,
        category: String,
        amount: Long,
        description: String,
        date: String,
        paymentStatus: PaymentStatus,
        receiptUri: String?,
        receiptNote: String?
    ) -> Unit,
    onUpdateTransaction: (
        tx: EventTransaction,
        newAmount: Long,
        newPaymentStatus: PaymentStatus,
        auditNote: String?
    ) -> Unit
) {
    val canViewFinance = RolePermissions.canViewFinance(currentRole)
    val canManageFinance = RolePermissions.canManageFinance(currentRole)

    if (!canViewFinance) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            EoEmptyCard(
                icon = Icons.Filled.Lock,
                title = "Akses Keuangan Terbatas",
                subtitle = "Sesuai matriks hak akses EO Manager, modul Anggaran, Transaksi, dan Laporan Keuangan hanya dapat diakses oleh Owner, Finance, dan Event Manager."
            )
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var selectedEventFilterId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<EventTransaction?>(null) }

    val totalBudget = remember(events) { events.sumOf { it.budget } }
    val totalIncome = remember(transactions) {
        transactions.filter { it.typeEnum() == TransactionType.INCOME }.sumOf { it.amount }
    }
    val totalExpense = remember(transactions) {
        transactions.filter { it.typeEnum() == TransactionType.EXPENSE }.sumOf { it.amount }
    }
    val netBalance = totalIncome - totalExpense

    val filteredTransactions = remember(transactions, typeFilter, selectedEventFilterId) {
        transactions.filter { tx ->
            val matchType = typeFilter == null || tx.typeEnum() == typeFilter
            val matchEvent = selectedEventFilterId == null || tx.eventId == selectedEventFilterId
            matchType && matchEvent
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Keuangan & Laporan",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (canManageFinance) {
                        "Kelola anggaran, arus kas acara, bukti transaksi, dan laporan."
                    } else {
                        "Mode pemantauan keuangan untuk Event Manager (read-only)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Segmented Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.testTag("finance_tab_transactions"),
                    text = { Text("Transaksi (${transactions.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.testTag("finance_tab_reports"),
                    text = { Text("Laporan & Grafik") }
                )
            }

            if (selectedTab == 0) {
                TransactionsTabContent(
                    events = events,
                    transactions = filteredTransactions,
                    totalBudget = totalBudget,
                    totalIncome = totalIncome,
                    totalExpense = totalExpense,
                    netBalance = netBalance,
                    typeFilter = typeFilter,
                    onTypeFilterChange = { typeFilter = it },
                    selectedEventFilterId = selectedEventFilterId,
                    onEventFilterChange = { selectedEventFilterId = it },
                    canManageFinance = canManageFinance,
                    onEditTransaction = { editingTx = it }
                )
            } else {
                ReportsTabContent(
                    events = events,
                    transactions = transactions,
                    tasks = tasks,
                    totalBudget = totalBudget,
                    totalIncome = totalIncome,
                    totalExpense = totalExpense,
                    netBalance = netBalance
                )
            }
        }

        if (canManageFinance && selectedTab == 0 && events.isNotEmpty()) {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_transaction_fab")
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "Catat Transaksi")
            }
        }
    }

    if (showCreateDialog) {
        CreateTransactionDialog(
            events = events,
            onDismiss = { showCreateDialog = false },
            onSubmit = { eventId, eventName, type, category, amount, desc, date, status, receiptUri, receiptNote ->
                onCreateTransaction(eventId, eventName, type, category, amount, desc, date, status, receiptUri, receiptNote)
                showCreateDialog = false
            }
        )
    }

    if (editingTx != null) {
        EditTransactionDialog(
            tx = editingTx!!,
            onDismiss = { editingTx = null },
            onSave = { amount, status, auditNote ->
                onUpdateTransaction(editingTx!!, amount, status, auditNote)
                editingTx = null
            }
        )
    }
}

@Composable
private fun TransactionsTabContent(
    events: List<EventProject>,
    transactions: List<EventTransaction>,
    totalBudget: Long,
    totalIncome: Long,
    totalExpense: Long,
    netBalance: Long,
    typeFilter: TransactionType?,
    onTypeFilterChange: (TransactionType?) -> Unit,
    selectedEventFilterId: String?,
    onEventFilterChange: (String?) -> Unit,
    canManageFinance: Boolean,
    onEditTransaction: (EventTransaction) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinanceSummaryBannerCard(
                totalBudget = totalBudget,
                totalIncome = totalIncome,
                totalExpense = totalExpense,
                netBalance = netBalance
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = typeFilter == null,
                            onClick = { onTypeFilterChange(null) },
                            label = { Text("Semua") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = typeFilter == TransactionType.INCOME,
                            onClick = { onTypeFilterChange(TransactionType.INCOME) },
                            label = { Text("Pemasukan") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = typeFilter == TransactionType.EXPENSE,
                            onClick = { onTypeFilterChange(TransactionType.EXPENSE) },
                            label = { Text("Pengeluaran") }
                        )
                    }
                }

                if (events.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedEventFilterId == null,
                                onClick = { onEventFilterChange(null) },
                                label = { Text("Semua Acara") }
                            )
                        }
                        items(events, key = { it.id }) { ev ->
                            FilterChip(
                                selected = selectedEventFilterId == ev.id,
                                onClick = {
                                    onEventFilterChange(if (selectedEventFilterId == ev.id) null else ev.id)
                                },
                                label = {
                                    Text(
                                        text = ev.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        if (transactions.isEmpty()) {
            item {
                EoEmptyCard(
                    icon = Icons.Filled.ReceiptLong,
                    title = "Belum Ada Transaksi",
                    subtitle = if (events.isEmpty()) {
                        "Buat acara terlebih dahulu sebelum mencatat pemasukan atau pengeluaran."
                    } else {
                        "Catat pemasukan sponsor/klien atau pengeluaran vendor menggunakan tombol +."
                    }
                )
            }
        } else {
            items(transactions, key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    canEdit = canManageFinance,
                    onEditClick = { onEditTransaction(tx) }
                )
            }
        }
    }
}

@Composable
private fun FinanceSummaryBannerCard(
    totalBudget: Long,
    totalIncome: Long,
    totalExpense: Long,
    netBalance: Long
) {
    val sc = LocalEoStatusColors.current
    val utilization = if (totalBudget > 0L) {
        (totalExpense.toFloat() / totalBudget.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val utilizationPct = if (totalBudget > 0L) ((totalExpense * 100) / totalBudget).toInt() else 0

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Saldo Bersih Operasional",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = EoFormatters.formatRupiah(netBalance),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                        color = if (netBalance >= 0L) sc.income else sc.expense
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = "Ringkasan Keuangan",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FinanceMiniStat(
                    label = "Total Anggaran",
                    value = EoFormatters.formatCompactRupiah(totalBudget),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                FinanceMiniStat(
                    label = "Pemasukan",
                    value = EoFormatters.formatCompactRupiah(totalIncome),
                    color = sc.income,
                    modifier = Modifier.weight(1f)
                )
                FinanceMiniStat(
                    label = "Pengeluaran",
                    value = EoFormatters.formatCompactRupiah(totalExpense),
                    color = sc.expense,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Realisasi Anggaran",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$utilizationPct%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = if (utilizationPct > 100) sc.expense else MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { utilization },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = if (utilizationPct > 95) sc.expense else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun FinanceMiniStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TransactionRowCard(
    tx: EventTransaction,
    canEdit: Boolean,
    onEditClick: () -> Unit
) {
    val sc = LocalEoStatusColors.current
    val isIncome = tx.typeEnum() == TransactionType.INCOME
    val accent = if (isIncome) sc.income else sc.expense
    val accentBg = if (isIncome) sc.incomeContainer else sc.expenseContainer

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (canEdit) Modifier.clickable(onClick = onEditClick) else Modifier)
            .testTag("transaction_card_${tx.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isIncome) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                        contentDescription = tx.typeEnum().label,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.category,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${tx.eventName} · ${tx.date}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${if (isIncome) "+" else "-"}${EoFormatters.formatRupiah(tx.amount)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    PaymentStatusBadge(tx.paymentStatusEnum())
                }
            }

            if (tx.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = tx.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!tx.receiptUri.isNullOrBlank() || !tx.receiptNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!tx.receiptUri.isNullOrBlank()) {
                            AsyncImage(
                                model = tx.receiptUri,
                                contentDescription = "Bukti transaksi",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AttachFile,
                                contentDescription = "Lampiran bukti",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = tx.receiptNote?.takeIf { it.isNotBlank() } ?: "Foto bukti transaksi terlampir",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (!tx.auditNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = "Catatan Audit",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Audit BR-10: ${tx.auditNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (canEdit) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onEditClick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Ubah Transaksi",
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Revisi / Status", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportsTabContent(
    events: List<EventProject>,
    transactions: List<EventTransaction>,
    tasks: List<EventTask>,
    totalBudget: Long,
    totalIncome: Long,
    totalExpense: Long,
    netBalance: Long
) {
    val sc = LocalEoStatusColors.current
    val eventFinancials = remember(events, transactions) {
        events.map { ev ->
            val evTx = transactions.filter { it.eventId == ev.id }
            val inc = evTx.filter { it.typeEnum() == TransactionType.INCOME }.sumOf { it.amount }
            val exp = evTx.filter { it.typeEnum() == TransactionType.EXPENSE }.sumOf { it.amount }
            EventFinanceReportRow(ev, inc, exp)
        }
    }

    val totalTasks = tasks.size
    val doneTasks = tasks.count { it.statusEnum() == TaskStatus.DONE }
    val taskRate = if (totalTasks > 0) (doneTasks * 100) / totalTasks else 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            FinanceSummaryBannerCard(
                totalBudget = totalBudget,
                totalIncome = totalIncome,
                totalExpense = totalExpense,
                netBalance = netBalance
            )
        }

        item {
            EoSectionHeader(title = "Perbandingan Anggaran vs Realisasi")
        }

        if (eventFinancials.isEmpty()) {
            item {
                EoEmptyCard(
                    icon = Icons.Filled.Assessment,
                    title = "Belum Ada Data Laporan",
                    subtitle = "Buat proyek acara dan transaksi untuk menampilkan grafik keuangan."
                )
            }
        } else {
            item {
                EventBudgetChartCard(rows = eventFinancials.take(5))
            }

            item {
                EoSectionHeader(title = "Rincian Keuangan per Acara")
            }

            items(eventFinancials, key = { it.event.id }) { row ->
                val net = row.income - row.expense
                val usage = if (row.event.budget > 0L) {
                    (row.expense.toFloat() / row.event.budget.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.event.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = EoFormatters.formatCompactRupiah(net),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                color = if (net >= 0L) sc.income else sc.expense
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Budget: ${EoFormatters.formatCompactRupiah(row.event.budget)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Masuk: ${EoFormatters.formatCompactRupiah(row.income)} · Keluar: ${EoFormatters.formatCompactRupiah(row.expense)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { usage },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (row.expense > row.event.budget && row.event.budget > 0L) sc.expense else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }

        item {
            EoSectionHeader(title = "Ringkasan Operasional Organisasi")
        }

        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReportLine("Total Proyek Acara", "${events.size} acara")
                    ReportLine(
                        "Acara Aktif / Persiapan / Live",
                        "${events.count { it.statusEnum() in listOf(EventStatus.PLANNING, EventStatus.PREPARATION, EventStatus.LIVE) }} acara"
                    )
                    ReportLine(
                        "Acara Selesai / Arsip",
                        "${events.count { it.statusEnum() in listOf(EventStatus.COMPLETED, EventStatus.ARCHIVED) }} acara"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ReportLine("Penyelesaian Tugas Tim", "$doneTasks / $totalTasks ($taskRate%)")
                    ReportLine(
                        "Transaksi Pending",
                        "${transactions.count { it.paymentStatusEnum() == PaymentStatus.PENDING }} transaksi"
                    )
                    ReportLine(
                        "Transaksi Disetujui / Lunas",
                        "${transactions.count { it.paymentStatusEnum() != PaymentStatus.PENDING }} transaksi"
                    )
                }
            }
        }
    }
}

private data class EventFinanceReportRow(
    val event: EventProject,
    val income: Long,
    val expense: Long
)

@Composable
private fun EventBudgetChartCard(rows: List<EventFinanceReportRow>) {
    val sc = LocalEoStatusColors.current
    val budgetColor = MaterialTheme.colorScheme.primary
    val incomeColor = sc.income
    val expenseColor = sc.expense
    val maxVal = remember(rows) {
        rows.maxOfOrNull { maxOf(it.event.budget, it.income, it.expense) }?.coerceAtLeast(1L) ?: 1L
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ChartLegendItem("Anggaran", budgetColor)
                ChartLegendItem("Pemasukan", incomeColor)
                ChartLegendItem("Pengeluaran", expenseColor)
            }
            Spacer(modifier = Modifier.height(14.dp))

            rows.forEach { row ->
                Text(
                    text = row.event.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                ) {
                    val barHeight = size.height / 3.6f
                    val gap = barHeight * 0.25f
                    val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                    val bWidth = (row.event.budget.toFloat() / maxVal.toFloat()) * size.width
                    val iWidth = (row.income.toFloat() / maxVal.toFloat()) * size.width
                    val eWidth = (row.expense.toFloat() / maxVal.toFloat()) * size.width

                    drawRoundRect(
                        color = budgetColor,
                        topLeft = Offset(0f, 0f),
                        size = Size(bWidth.coerceAtLeast(6f), barHeight),
                        cornerRadius = radius
                    )
                    drawRoundRect(
                        color = incomeColor,
                        topLeft = Offset(0f, barHeight + gap),
                        size = Size(iWidth.coerceAtLeast(6f), barHeight),
                        cornerRadius = radius
                    )
                    drawRoundRect(
                        color = expenseColor,
                        topLeft = Offset(0f, (barHeight + gap) * 2f),
                        size = Size(eWidth.coerceAtLeast(6f), barHeight),
                        cornerRadius = radius
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ChartLegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ReportLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CreateTransactionDialog(
    events: List<EventProject>,
    onDismiss: () -> Unit,
    onSubmit: (
        eventId: String,
        eventName: String,
        type: TransactionType,
        category: String,
        amount: Long,
        description: String,
        date: String,
        paymentStatus: PaymentStatus,
        receiptUri: String?,
        receiptNote: String?
    ) -> Unit
) {
    var selectedEvent by remember { mutableStateOf(events.first()) }
    var eventMenuExpanded by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var category by remember { mutableStateOf("Vendor & Produksi") }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(EoFormatters.todayDateLabel()) }
    var status by remember { mutableStateOf(PaymentStatus.PENDING) }
    var receiptUri by remember { mutableStateOf<String?>(null) }
    var receiptNote by remember { mutableStateOf("") }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            receiptUri = uri.toString()
        }
    }

    val amount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val canSubmit = category.isNotBlank() && description.isNotBlank() && amount > 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Transaksi Acara") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box {
                    OutlinedButton(
                        onClick = { eventMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Acara: ${selectedEvent.name}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = eventMenuExpanded,
                        onDismissRequest = { eventMenuExpanded = false }
                    ) {
                        events.forEach { ev ->
                            DropdownMenuItem(
                                text = { Text(ev.name) },
                                onClick = {
                                    selectedEvent = ev
                                    eventMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransactionType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori (mis. Sponsor, Sound, Venue)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Keterangan Transaksi") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Tanggal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Status Pembayaran",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentStatus.entries.forEach { ps ->
                        FilterChip(
                            selected = status == ps,
                            onClick = { status = ps },
                            label = { Text(ps.label) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_receipt_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Image,
                        contentDescription = "Pilih Foto Bukti",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (receiptUri == null) "Lampirkan Foto Bukti / Nota" else "Foto Bukti Terpilih (Ganti)")
                }

                if (receiptUri != null) {
                    AsyncImage(
                        model = receiptUri,
                        contentDescription = "Preview bukti transaksi",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }

                OutlinedTextField(
                    value = receiptNote,
                    onValueChange = { receiptNote = it },
                    label = { Text("Nomor Invoice / Catatan Bukti (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        selectedEvent.id,
                        selectedEvent.name,
                        type,
                        category.trim(),
                        amount,
                        description.trim(),
                        date.trim().ifBlank { EoFormatters.todayDateLabel() },
                        status,
                        receiptUri,
                        receiptNote.trim().ifBlank { null }
                    )
                },
                enabled = canSubmit,
                modifier = Modifier.testTag("confirm_create_transaction_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun EditTransactionDialog(
    tx: EventTransaction,
    onDismiss: () -> Unit,
    onSave: (newAmount: Long, newStatus: PaymentStatus, auditNote: String?) -> Unit
) {
    var amountText by remember { mutableStateOf(tx.amount.toString()) }
    var status by remember { mutableStateOf(tx.paymentStatusEnum()) }
    var auditNote by remember { mutableStateOf(tx.auditNote ?: "") }

    val requiresAudit = tx.typeEnum() == TransactionType.EXPENSE &&
        (tx.paymentStatusEnum() == PaymentStatus.APPROVED || tx.paymentStatusEnum() == PaymentStatus.PAID)
    val parsedAmount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val isAuditValid = !requiresAudit || auditNote.trim().length >= 3

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Revisi Transaksi") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${tx.category} · ${tx.eventName}",
                    style = MaterialTheme.typography.titleSmall
                )
                if (requiresAudit) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Aturan BR-10: Pengeluaran yang sudah Disetujui/Lunas tidak dapat dihapus dan wajib menyertakan catatan audit (minimal 3 karakter) untuk perubahan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Status Pembayaran",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentStatus.entries.forEach { ps ->
                        FilterChip(
                            selected = status == ps,
                            onClick = { status = ps },
                            label = { Text(ps.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = auditNote,
                    onValueChange = { auditNote = it },
                    label = {
                        Text(if (requiresAudit) "Catatan Audit Wajib (min. 3 karakter)" else "Catatan Audit (Opsional)")
                    },
                    isError = requiresAudit && auditNote.trim().length < 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_audit_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(parsedAmount, status, auditNote.trim().ifBlank { null })
                },
                enabled = parsedAmount > 0L && isAuditValid,
                modifier = Modifier.testTag("confirm_edit_transaction_button")
            ) {
                Text("Simpan Revisi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
