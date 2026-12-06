package com.example.feature.team

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EoEmptyCard
import com.example.core.designsystem.RoleBadge
import com.example.core.designsystem.StatusPill
import com.example.domain.model.Client
import com.example.domain.model.InventoryAvailability
import com.example.domain.model.InventoryCondition
import com.example.domain.model.InventoryItem
import com.example.domain.model.Organization
import com.example.domain.model.OrganizationMember
import com.example.domain.model.RolePermissions
import com.example.domain.model.UserRole
import com.example.domain.model.Vendor
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEoStatusColors

@Composable
fun TeamResourceScreen(
    organization: Organization?,
    currentMember: OrganizationMember?,
    currentUserId: String,
    members: List<OrganizationMember>,
    vendors: List<Vendor>,
    inventory: List<InventoryItem>,
    clients: List<Client>,
    selectedSubTab: Int,
    onSubTabChange: (Int) -> Unit,
    onUpdateOrganization: (name: String, description: String) -> Unit,
    onAddMember: (name: String, email: String, phone: String?, role: UserRole) -> Unit,
    onUpdateMemberRole: (memberId: String, role: UserRole, status: String) -> Unit,
    onDeleteMember: (memberId: String, name: String) -> Unit,
    onAddVendor: (name: String, service: String, contact: String, phone: String, notes: String?) -> Unit,
    onDeleteVendor: (vendorId: String, name: String) -> Unit,
    onAddInventory: (
        name: String,
        category: String,
        quantity: Long,
        condition: InventoryCondition,
        availability: InventoryAvailability,
        notes: String?
    ) -> Unit,
    onUpdateInventory: (
        itemId: String,
        quantity: Long,
        condition: InventoryCondition,
        availability: InventoryAvailability
    ) -> Unit,
    onDeleteInventory: (itemId: String, name: String) -> Unit,
    onAddClient: (name: String, phone: String, email: String?, address: String?, notes: String?) -> Unit,
    onDeleteClient: (clientId: String, name: String) -> Unit,
    onSignOut: () -> Unit
) {
    val role = currentMember?.roleEnum() ?: UserRole.OWNER
    val canManageTeam = RolePermissions.canManageTeam(role)
    val canViewTeam = RolePermissions.canViewTeam(role)
    val canManageVendors = RolePermissions.canManageVendors(role)
    val canManageInventory = RolePermissions.canManageInventory(role)
    val canManageClients = RolePermissions.canManageEvents(role)

    var showEditOrgDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<OrganizationMember?>(null) }
    var showAddVendorDialog by remember { mutableStateOf(false) }
    var showAddInventoryDialog by remember { mutableStateOf(false) }
    var editingInventory by remember { mutableStateOf<InventoryItem?>(null) }
    var showAddClientDialog by remember { mutableStateOf(false) }

    val canShowFab = when (selectedSubTab) {
        0 -> canManageTeam
        1 -> canManageVendors
        2 -> canManageInventory
        3 -> canManageClients
        else -> false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Single Organization Profile Header
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Business,
                                contentDescription = "Organisasi EO",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = organization?.name ?: "EO Manager Studio",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = organization?.description?.takeIf { it.isNotBlank() }
                                    ?: "Ruang kerja internal Single Organization",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (canManageTeam) {
                            IconButton(
                                onClick = { showEditOrgDialog = true },
                                modifier = Modifier.testTag("edit_org_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Ubah Profil Organisasi",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { showSignOutDialog = true },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Keluar Akun",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentMember?.let { "${it.name} · ${it.email}" } ?: "Sesi Aktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        RoleBadge(role)
                    }
                }
            }

            // Sub-module tabs
            ScrollableTabRow(
                selectedTabIndex = selectedSubTab.coerceIn(0, 3),
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                Tab(
                    selected = selectedSubTab == 0,
                    onClick = { onSubTabChange(0) },
                    modifier = Modifier.testTag("resource_tab_team"),
                    text = { Text("Tim & Role (${members.size})") }
                )
                Tab(
                    selected = selectedSubTab == 1,
                    onClick = { onSubTabChange(1) },
                    modifier = Modifier.testTag("resource_tab_vendors"),
                    text = { Text("Vendor (${vendors.size})") }
                )
                Tab(
                    selected = selectedSubTab == 2,
                    onClick = { onSubTabChange(2) },
                    modifier = Modifier.testTag("resource_tab_inventory"),
                    text = { Text("Inventaris (${inventory.size})") }
                )
                Tab(
                    selected = selectedSubTab == 3,
                    onClick = { onSubTabChange(3) },
                    modifier = Modifier.testTag("resource_tab_clients"),
                    text = { Text("Klien (${clients.size})") }
                )
            }

            when (selectedSubTab) {
                0 -> TeamTabContent(
                    members = members,
                    currentUserId = currentUserId,
                    canViewTeam = canViewTeam,
                    canManageTeam = canManageTeam,
                    onEditMember = { editingMember = it },
                    onDeleteMember = onDeleteMember
                )
                1 -> VendorsTabContent(
                    vendors = vendors,
                    canManage = canManageVendors,
                    onDeleteVendor = onDeleteVendor
                )
                2 -> InventoryTabContent(
                    inventory = inventory,
                    canManage = canManageInventory,
                    onEditItem = { editingInventory = it },
                    onDeleteItem = onDeleteInventory
                )
                3 -> ClientsTabContent(
                    clients = clients,
                    canManage = canManageClients,
                    onDeleteClient = onDeleteClient
                )
            }
        }

        if (canShowFab) {
            FloatingActionButton(
                onClick = {
                    when (selectedSubTab) {
                        0 -> showAddMemberDialog = true
                        1 -> showAddVendorDialog = true
                        2 -> showAddInventoryDialog = true
                        3 -> showAddClientDialog = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_resource_fab")
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "Tambah Data")
            }
        }
    }

    if (showEditOrgDialog) {
        EditOrganizationDialog(
            initialName = organization?.name ?: "EO Manager Studio",
            initialDescription = organization?.description ?: "",
            onDismiss = { showEditOrgDialog = false },
            onSave = { name, desc ->
                onUpdateOrganization(name, desc)
                showEditOrgDialog = false
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Keluar dari EO Manager?") },
            text = { Text("Anda akan keluar dari akun Google pada perangkat ini. Data yang sudah tersinkron tetap aman di Cloud Firestore.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("Keluar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showAddMemberDialog) {
        AddMemberDialog(
            onDismiss = { showAddMemberDialog = false },
            onAdd = { name, email, phone, userRole ->
                onAddMember(name, email, phone, userRole)
                showAddMemberDialog = false
            }
        )
    }

    if (editingMember != null) {
        EditMemberRoleDialog(
            member = editingMember!!,
            onDismiss = { editingMember = null },
            onSave = { newRole, newStatus ->
                onUpdateMemberRole(editingMember!!.id, newRole, newStatus)
                editingMember = null
            }
        )
    }

    if (showAddVendorDialog) {
        AddVendorDialog(
            onDismiss = { showAddVendorDialog = false },
            onAdd = { name, service, contact, phone, notes ->
                onAddVendor(name, service, contact, phone, notes)
                showAddVendorDialog = false
            }
        )
    }

    if (showAddInventoryDialog) {
        AddInventoryDialog(
            onDismiss = { showAddInventoryDialog = false },
            onAdd = { name, cat, qty, cond, avail, notes ->
                onAddInventory(name, cat, qty, cond, avail, notes)
                showAddInventoryDialog = false
            }
        )
    }

    if (editingInventory != null) {
        EditInventoryDialog(
            item = editingInventory!!,
            onDismiss = { editingInventory = null },
            onSave = { qty, cond, avail ->
                onUpdateInventory(editingInventory!!.id, qty, cond, avail)
                editingInventory = null
            }
        )
    }

    if (showAddClientDialog) {
        AddClientDialog(
            onDismiss = { showAddClientDialog = false },
            onAdd = { name, phone, email, address, notes ->
                onAddClient(name, phone, email, address, notes)
                showAddClientDialog = false
            }
        )
    }
}

@Composable
private fun TeamTabContent(
    members: List<OrganizationMember>,
    currentUserId: String,
    canViewTeam: Boolean,
    canManageTeam: Boolean,
    onEditMember: (OrganizationMember) -> Unit,
    onDeleteMember: (String, String) -> Unit
) {
    if (!canViewTeam) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            EoEmptyCard(
                icon = Icons.Filled.Lock,
                title = "Manajemen Tim Terbatas",
                subtitle = "Daftar dan pengaturan peran anggota hanya tersedia bagi Owner dan Event Manager."
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (members.isEmpty()) {
            item {
                EoEmptyCard(
                    icon = Icons.Filled.Groups,
                    title = "Belum Ada Anggota Tim",
                    subtitle = "Tambahkan Event Manager, Staff/Crew, atau Finance untuk kolaborasi proyek."
                )
            }
        } else {
            items(members, key = { it.id }) { member ->
                val isSelf = member.userId == currentUserId || member.id == currentUserId
                val sc = LocalEoStatusColors.current
                val isActive = member.status.equals("ACTIVE", ignoreCase = true)

                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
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
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = member.name.take(1).uppercase().ifBlank { "E" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (isSelf) "${member.name} (Anda)" else member.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = member.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!member.phone.isNullOrBlank()) {
                                    Text(
                                        text = member.phone,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            RoleBadge(member.roleEnum())
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = if (isActive) "Aktif" else "Nonaktif",
                                containerColor = if (isActive) sc.completedContainer else sc.skippedContainer,
                                contentColor = if (isActive) sc.completed else sc.skipped
                            )

                            if (canManageTeam && !isSelf) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { onEditMember(member) }) {
                                        Text("Ubah Role")
                                    }
                                    IconButton(onClick = { onDeleteMember(member.id, member.name) }) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Hapus Anggota",
                                            tint = MaterialTheme.colorScheme.error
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
}

@Composable
private fun VendorsTabContent(
    vendors: List<Vendor>,
    canManage: Boolean,
    onDeleteVendor: (String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Direktori vendor dikelola internal oleh tim EO (vendor tidak memerlukan akun login).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (vendors.isEmpty()) {
            item {
                EoEmptyCard(
                    icon = Icons.Filled.Storefront,
                    title = "Belum Ada Vendor",
                    subtitle = "Catat vendor sound system, dekorasi, lighting, katering, atau dokumentasi tim Anda."
                )
            }
        } else {
            items(vendors, key = { it.id }) { vendor ->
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = vendor.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                StatusPill(
                                    label = vendor.service,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (canManage) {
                                IconButton(onClick = { onDeleteVendor(vendor.id, vendor.name) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Hapus Vendor",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = "Kontak Vendor",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "PIC: ${vendor.contact} · ${vendor.phone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!vendor.notes.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = vendor.notes,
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

@Composable
private fun InventoryTabContent(
    inventory: List<InventoryItem>,
    canManage: Boolean,
    onEditItem: (InventoryItem) -> Unit,
    onDeleteItem: (String, String) -> Unit
) {
    val sc = LocalEoStatusColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (inventory.isEmpty()) {
            item {
                EoEmptyCard(
                    icon = Icons.Filled.Inventory2,
                    title = "Inventaris Masih Kosong",
                    subtitle = "Catat perlengkapan internal seperti Handy Talky, mic wireless, kabel, atau proyektor."
                )
            }
        } else {
            items(inventory, key = { it.id }) { item ->
                val cond = item.conditionEnum()
                val avail = item.availabilityEnum()
                val (condBg, condFg) = when (cond) {
                    InventoryCondition.GOOD -> sc.completedContainer to sc.completed
                    InventoryCondition.MAINTENANCE -> sc.delayedContainer to sc.delayed
                    InventoryCondition.DAMAGED -> sc.expenseContainer to sc.expense
                }
                val (availBg, availFg) = when (avail) {
                    InventoryAvailability.AVAILABLE -> sc.completedContainer to sc.completed
                    InventoryAvailability.IN_USE -> sc.inProgressContainer to sc.inProgress
                    InventoryAvailability.RESERVED -> sc.upcomingContainer to sc.upcoming
                }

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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = item.category,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${item.quantity} unit",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(label = cond.label, containerColor = condBg, contentColor = condFg)
                                StatusPill(label = avail.label, containerColor = availBg, contentColor = availFg)
                            }
                            if (canManage) {
                                Row {
                                    TextButton(onClick = { onEditItem(item) }) { Text("Update") }
                                    IconButton(onClick = { onDeleteItem(item.id, item.name) }) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Hapus Inventaris",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                        if (!item.notes.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.notes,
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

@Composable
private fun ClientsTabContent(
    clients: List<Client>,
    canManage: Boolean,
    onDeleteClient: (String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (clients.isEmpty()) {
            item {
                EoEmptyCard(
                    icon = Icons.Filled.Person,
                    title = "Belum Ada Klien Terdaftar",
                    subtitle = "Simpan data kontak klien perusahaan, komunitas, atau personal untuk dihubungkan ke acara."
                )
            }
        } else {
            items(clients, key = { it.id }) { client ->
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = client.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = listOfNotNull(client.phone, client.email).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canManage) {
                                IconButton(onClick = { onDeleteClient(client.id, client.name) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Hapus Klien",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                        if (!client.address.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = client.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!client.notes.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = client.notes,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditOrganizationDialog(
    initialName: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var desc by remember { mutableStateOf(initialDescription) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profil Organisasi EO") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Organisasi EO") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Deskripsi Singkat / Tagline") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), desc.trim()) },
                enabled = name.isNotBlank()
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun AddMemberDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String?, UserRole) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(UserRole.STAFF) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Anggota Tim") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Lengkap") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Google Anggota") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("No. HP / WhatsApp (Opsional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Peran Operasional", style = MaterialTheme.typography.labelMedium)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(UserRole.MANAGER, UserRole.STAFF).forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(r.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(UserRole.FINANCE, UserRole.OWNER).forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(r.label) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name.trim(), email.trim(), phone.trim().ifBlank { null }, role) },
                enabled = name.isNotBlank() && email.contains("@")
            ) { Text("Tambah") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun EditMemberRoleDialog(
    member: OrganizationMember,
    onDismiss: () -> Unit,
    onSave: (UserRole, String) -> Unit
) {
    var role by remember { mutableStateOf(member.roleEnum()) }
    var status by remember { mutableStateOf(member.status.ifBlank { "ACTIVE" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Peran: ${member.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pilih Peran", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(UserRole.MANAGER, UserRole.STAFF).forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(UserRole.FINANCE, UserRole.OWNER).forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.label) })
                    }
                }
                Text("Status Akun", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = status == "ACTIVE",
                        onClick = { status = "ACTIVE" },
                        label = { Text("Aktif") }
                    )
                    FilterChip(
                        selected = status == "INACTIVE",
                        onClick = { status = "INACTIVE" },
                        label = { Text("Nonaktif") }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(role, status) }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun AddVendorDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var service by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Vendor Internal") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Vendor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = service, onValueChange = { service = it }, label = { Text("Layanan (Sound, Dekor, Lighting)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Nama Kontak / PIC") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("No. Telepon / WA") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan (Opsional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name.trim(), service.trim(), contact.trim(), phone.trim(), notes.trim().ifBlank { null }) },
                enabled = name.isNotBlank() && service.isNotBlank() && contact.isNotBlank() && phone.isNotBlank()
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun AddInventoryDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, Long, InventoryCondition, InventoryAvailability, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Komunikasi") }
    var qtyText by remember { mutableStateOf("1") }
    var condition by remember { mutableStateOf(InventoryCondition.GOOD) }
    var availability by remember { mutableStateOf(InventoryAvailability.AVAILABLE) }
    var notes by remember { mutableStateOf("") }

    val qty = qtyText.filter { it.isDigit() }.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Inventaris EO") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Peralatan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Kategori (Audio, Komunikasi, Stage)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = qtyText, onValueChange = { qtyText = it.filter { c -> c.isDigit() } }, label = { Text("Jumlah Unit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Kondisi", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InventoryCondition.entries.forEach { c ->
                        FilterChip(selected = condition == c, onClick = { condition = c }, label = { Text(c.label) })
                    }
                }
                Text("Ketersediaan", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InventoryAvailability.entries.forEach { a ->
                        FilterChip(selected = availability == a, onClick = { availability = a }, label = { Text(a.label) })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan Lokasi / Penyimpanan") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name.trim(), category.trim(), qty, condition, availability, notes.trim().ifBlank { null }) },
                enabled = name.isNotBlank() && category.isNotBlank() && qty >= 0L
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun EditInventoryDialog(
    item: InventoryItem,
    onDismiss: () -> Unit,
    onSave: (Long, InventoryCondition, InventoryAvailability) -> Unit
) {
    var qtyText by remember { mutableStateOf(item.quantity.toString()) }
    var condition by remember { mutableStateOf(item.conditionEnum()) }
    var availability by remember { mutableStateOf(item.availabilityEnum()) }
    val qty = qtyText.filter { it.isDigit() }.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update: ${item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter { c -> c.isDigit() } },
                    label = { Text("Jumlah Unit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Kondisi", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InventoryCondition.entries.forEach { c ->
                        FilterChip(selected = condition == c, onClick = { condition = c }, label = { Text(c.label) })
                    }
                }
                Text("Ketersediaan", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InventoryAvailability.entries.forEach { a ->
                        FilterChip(selected = availability == a, onClick = { availability = a }, label = { Text(a.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(qty, condition, availability) }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun AddClientDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String?, String?, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Klien Baru") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Klien / Perusahaan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("No. Telepon / WA") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (Opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Alamat (Opsional)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan Preferensi (Opsional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        name.trim(),
                        phone.trim(),
                        email.trim().ifBlank { null },
                        address.trim().ifBlank { null },
                        notes.trim().ifBlank { null }
                    )
                },
                enabled = name.isNotBlank() && phone.isNotBlank()
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
