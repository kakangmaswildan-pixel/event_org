package com.example.feature.events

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.EoFormatters
import com.example.core.designsystem.EoEmptyCard
import com.example.core.designsystem.EventStatusBadge
import com.example.domain.model.Client
import com.example.domain.model.EventProject
import com.example.domain.model.EventStatus
import com.example.domain.model.OrganizationMember
import com.example.domain.model.RolePermissions
import com.example.domain.model.UserRole
import com.example.ui.theme.JetBrainsMono

@Composable
fun EventsScreen(
    events: List<EventProject>,
    clients: List<Client>,
    members: List<OrganizationMember>,
    currentMember: OrganizationMember?,
    openCreateDialogImmediately: Boolean,
    onCreateDialogConsumed: () -> Unit,
    onOpenEventDetail: (String) -> Unit,
    onOpenClientsDirectory: () -> Unit,
    onCreateEvent: (
        name: String,
        category: String,
        clientId: String?,
        clientName: String?,
        managerId: String,
        managerName: String,
        eventDate: String,
        location: String,
        description: String?,
        budget: Long,
        status: EventStatus
    ) -> Unit
) {
    val role = currentMember?.roleEnum() ?: UserRole.OWNER
    val canCreate = RolePermissions.canManageEvents(role)

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<EventStatus?>(null) }
    var showCreateDialog by remember(openCreateDialogImmediately) { mutableStateOf(openCreateDialogImmediately) }

    val filteredEvents = remember(events, searchQuery, selectedStatus) {
        events.filter { evt ->
            val matchesStatus = selectedStatus == null || evt.statusEnum() == selectedStatus
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                evt.name.lowercase().contains(q) ||
                evt.location.lowercase().contains(q) ||
                evt.category.lowercase().contains(q) ||
                (evt.clientName?.lowercase()?.contains(q) == true)
            matchesStatus && matchesSearch
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Events & Jadwal",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${events.size} proyek acara dalam organisasi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenClientsDirectory,
                        modifier = Modifier.testTag("events_open_clients_button")
                    ) {
                        Text("Klien (${clients.size})")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama acara, lokasi, kategori, klien…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Cari acara") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("events_search_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedStatus == null,
                            onClick = { selectedStatus = null },
                            label = { Text("Semua") }
                        )
                    }
                    items(EventStatus.entries) { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = if (selectedStatus == status) null else status },
                            label = { Text(status.label) }
                        )
                    }
                }
            }

            if (filteredEvents.isEmpty()) {
                item {
                    EoEmptyCard(
                        icon = Icons.Filled.Event,
                        title = "Belum Ada Acara Ditemukan",
                        subtitle = if (events.isEmpty()) {
                            "Mulai buat proyek acara pertama lengkap dengan tanggal, lokasi, dan koordinator."
                        } else {
                            "Coba ubah filter status atau kata kunci pencarian."
                        },
                        action = if (canCreate) {
                            {
                                Button(onClick = { showCreateDialog = true }) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Buat Acara Baru")
                                }
                            }
                        } else null
                    )
                }
            } else {
                items(filteredEvents, key = { it.id }) { event ->
                    EventListCard(
                        event = event,
                        showBudget = RolePermissions.canViewFinance(role),
                        onClick = { onOpenEventDetail(event.id) }
                    )
                }
            }
        }

        if (canCreate) {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("create_event_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah Acara")
            }
        }
    }

    if (showCreateDialog) {
        CreateEventDialog(
            clients = clients,
            members = members,
            currentMember = currentMember,
            onDismiss = {
                showCreateDialog = false
                onCreateDialogConsumed()
            },
            onConfirm = { name, category, clientId, clientName, managerId, managerName, date, location, desc, budget, status ->
                onCreateEvent(name, category, clientId, clientName, managerId, managerName, date, location, desc, budget, status)
                showCreateDialog = false
                onCreateDialogConsumed()
            }
        )
    }
}

@Composable
private fun EventListCard(
    event: EventProject,
    showBudget: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("event_item_card_${event.id}"),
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
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = "Tanggal",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${event.eventDate} · ${event.category}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = "Lokasi",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = event.location,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = "Koordinator",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "PIC: ${event.managerName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (showBudget) {
                    Text(
                        text = EoFormatters.formatRupiah(event.budget),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateEventDialog(
    clients: List<Client>,
    members: List<OrganizationMember>,
    currentMember: OrganizationMember?,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        category: String,
        clientId: String?,
        clientName: String?,
        managerId: String,
        managerName: String,
        eventDate: String,
        location: String,
        description: String?,
        budget: Long,
        status: EventStatus
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Pernikahan") }
    var eventDate by remember { mutableStateOf("20 Desember 2026") }
    var location by remember { mutableStateOf("") }
    var budgetText by remember { mutableStateOf("25000000") }
    var description by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(EventStatus.PLANNING) }

    var selectedClient by remember { mutableStateOf<Client?>(clients.firstOrNull()) }
    var clientMenuExpanded by remember { mutableStateOf(false) }

    val defaultManagerId = currentMember?.userId?.ifBlank { currentMember.id } ?: members.firstOrNull()?.id ?: ""
    val defaultManagerName = currentMember?.name ?: members.firstOrNull()?.name ?: "Koordinator"
    var selectedManagerId by remember { mutableStateOf(defaultManagerId) }
    var selectedManagerName by remember { mutableStateOf(defaultManagerName) }
    var managerMenuExpanded by remember { mutableStateOf(false) }

    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Acara Baru") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text("Nama Acara *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("event_name_input")
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori (Pernikahan, Seminar, Konser…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = eventDate,
                    onValueChange = { eventDate = it; validationError = null },
                    label = { Text("Tanggal Acara *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("event_date_input")
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it; validationError = null },
                    label = { Text("Lokasi Venue *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Anggaran (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Coordinator Picker (BR-01)
                Box {
                    OutlinedButton(
                        onClick = { managerMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Koordinator: $selectedManagerName")
                    }
                    DropdownMenu(
                        expanded = managerMenuExpanded,
                        onDismissRequest = { managerMenuExpanded = false }
                    ) {
                        members.forEach { m ->
                            DropdownMenuItem(
                                text = { Text("${m.name} (${m.roleEnum().label})") },
                                onClick = {
                                    selectedManagerId = m.userId.ifBlank { m.id }
                                    selectedManagerName = m.name
                                    managerMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                // Optional Client Picker
                if (clients.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { clientMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Klien: ${selectedClient?.name ?: "Tanpa klien"}")
                        }
                        DropdownMenu(
                            expanded = clientMenuExpanded,
                            onDismissRequest = { clientMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Tanpa klien") },
                                onClick = { selectedClient = null; clientMenuExpanded = false }
                            )
                            clients.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.name) },
                                    onClick = { selectedClient = c; clientMenuExpanded = false }
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(EventStatus.PLANNING, EventStatus.PREPARATION).forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Catatan / Deskripsi Acara") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.trim().length < 2 -> validationError = "BR-01: Nama acara wajib diisi (min. 2 karakter)."
                        eventDate.trim().length < 4 -> validationError = "BR-01: Tanggal acara wajib diisi."
                        location.trim().isEmpty() -> validationError = "Lokasi acara wajib diisi."
                        selectedManagerName.isBlank() -> validationError = "BR-01: Koordinator acara wajib dipilih."
                        else -> onConfirm(
                            name.trim(),
                            category.trim().ifEmpty { "Umum" },
                            selectedClient?.id,
                            selectedClient?.name,
                            selectedManagerId.ifBlank { "owner" },
                            selectedManagerName,
                            eventDate.trim(),
                            location.trim(),
                            description.trim().ifEmpty { null },
                            budgetText.toLongOrNull() ?: 0L,
                            status
                        )
                    }
                },
                modifier = Modifier.testTag("submit_create_event_button")
            ) {
                Text("Simpan Acara")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
