package com.example.feature.tasks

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EoEmptyCard
import com.example.core.designsystem.PriorityBadge
import com.example.core.designsystem.TaskStatusBadge
import com.example.domain.model.EventProject
import com.example.domain.model.EventTask
import com.example.domain.model.OrganizationMember
import com.example.domain.model.RolePermissions
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskStatus
import com.example.domain.model.UserRole

@Composable
fun TasksScreen(
    tasks: List<EventTask>,
    events: List<EventProject>,
    members: List<OrganizationMember>,
    currentRole: UserRole,
    currentUserId: String,
    onCreateTask: (
        eventId: String,
        eventName: String,
        title: String,
        description: String?,
        assignedTo: String,
        assignedToName: String,
        priority: TaskPriority,
        deadline: String,
        checklist: List<String>
    ) -> Unit,
    onUpdateTaskProgress: (
        task: EventTask,
        newStatus: TaskStatus,
        newChecklist: List<String>,
        completionNote: String?
    ) -> Unit
) {
    val canViewTasks = RolePermissions.canViewTasks(currentRole)
    val canCreateTasks = RolePermissions.canCreateTasks(currentRole)

    var filterMode by remember { mutableStateOf("ALL") } // ALL, MINE, TODO, IN_PROGRESS, DONE
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeTaskForEdit by remember { mutableStateOf<EventTask?>(null) }

    val filteredTasks = remember(tasks, filterMode, currentUserId) {
        tasks.filter { task ->
            when (filterMode) {
                "MINE" -> task.assignedTo == currentUserId
                "TODO" -> task.statusEnum() == TaskStatus.TODO
                "IN_PROGRESS" -> task.statusEnum() == TaskStatus.IN_PROGRESS
                "DONE" -> task.statusEnum() == TaskStatus.DONE
                else -> true
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!canViewTasks) {
            Column(modifier = Modifier.padding(16.dp)) {
                EoEmptyCard(
                    icon = Icons.Filled.Lock,
                    title = "Akses Terbatas (Role Finance)",
                    subtitle = "Sesuai matriks hak akses EO Manager, manajemen tugas operasional dikelola oleh Owner, Event Manager, dan Staff/Crew."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column {
                        Text(
                            text = "Tasks & Checklist",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val done = tasks.count { it.statusEnum() == TaskStatus.DONE }
                        Text(
                            text = "$done dari ${tasks.size} tugas selesai lintas acara",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val filters = listOf(
                            "ALL" to "Semua",
                            "MINE" to "Tugas Saya",
                            "TODO" to "Belum Mulai",
                            "IN_PROGRESS" to "Dikerjakan",
                            "DONE" to "Selesai"
                        )
                        items(filters) { (key, label) ->
                            FilterChip(
                                selected = filterMode == key,
                                onClick = { filterMode = key },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                if (filteredTasks.isEmpty()) {
                    item {
                        EoEmptyCard(
                            icon = Icons.Filled.TaskAlt,
                            title = "Belum Ada Tugas",
                            subtitle = if (events.isEmpty()) {
                                "Buat acara terlebih dahulu sebelum menambahkan tugas (BR-02)."
                            } else {
                                "Tambahkan tugas baru lengkap dengan checklist dan penanggung jawab."
                            }
                        )
                    }
                } else {
                    items(filteredTasks, key = { it.id }) { task ->
                        val canEdit = RolePermissions.canUpdateTask(currentRole, task, currentUserId)
                        TaskCardItem(
                            task = task,
                            canEdit = canEdit,
                            onClick = { activeTaskForEdit = task }
                        )
                    }
                }
            }

            if (canCreateTasks && events.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .testTag("create_task_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Tambah Tugas")
                }
            }
        }
    }

    if (showCreateDialog && events.isNotEmpty()) {
        CreateCrossEventTaskDialog(
            events = events,
            members = members,
            onDismiss = { showCreateDialog = false },
            onConfirm = { evtId, evtName, title, desc, picId, picName, priority, deadline, checklist ->
                onCreateTask(evtId, evtName, title, desc, picId, picName, priority, deadline, checklist)
                showCreateDialog = false
            }
        )
    }

    activeTaskForEdit?.let { task ->
        val canEdit = RolePermissions.canUpdateTask(currentRole, task, currentUserId)
        TaskDetailChecklistDialog(
            task = task,
            canEdit = canEdit,
            onDismiss = { activeTaskForEdit = null },
            onSave = { newStatus, newChecklist, note ->
                onUpdateTaskProgress(task, newStatus, newChecklist, note)
                activeTaskForEdit = null
            }
        )
    }
}

@Composable
private fun TaskCardItem(
    task: EventTask,
    canEdit: Boolean,
    onClick: () -> Unit
) {
    val checkedCount = task.checklist.count { it.startsWith("[x]") }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("task_item_card_${task.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = task.eventName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TaskStatusBadge(status = task.statusEnum())
            }
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                textDecoration = if (task.statusEnum() == TaskStatus.DONE) TextDecoration.LineThrough else TextDecoration.None
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PriorityBadge(priority = task.priorityEnum())
                Text(
                    text = "PIC: ${task.assignedToName} · DL: ${task.deadline}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (task.checklist.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (checkedCount == task.checklist.size) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                        contentDescription = "Checklist",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Checklist: $checkedCount/${task.checklist.size} selesai" +
                            if (!canEdit) " (Hanya baca · BR-03)" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskDetailChecklistDialog(
    task: EventTask,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onSave: (TaskStatus, List<String>, String?) -> Unit
) {
    var status by remember { mutableStateOf(task.statusEnum()) }
    var checklist by remember { mutableStateOf(task.checklist) }
    var note by remember { mutableStateOf(task.completionNote ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(task.title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${task.eventName} · PIC: ${task.assignedToName} · Deadline: ${task.deadline}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!task.description.isNullOrBlank()) {
                    Text(task.description, style = MaterialTheme.typography.bodyMedium)
                }
                if (!canEdit) {
                    Text(
                        text = "BR-03: Tugas ini hanya dapat diperbarui oleh penanggung jawab terkait atau Event Manager/Owner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Text("Status Pekerjaan", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { if (canEdit) status = st },
                            label = { Text(st.label) }
                        )
                    }
                }

                if (checklist.isNotEmpty()) {
                    Text("Checklist Subtugas", style = MaterialTheme.typography.labelLarge)
                    checklist.forEachIndexed { index, rawItem ->
                        val checked = rawItem.startsWith("[x]")
                        val label = rawItem.removePrefix("[x]").removePrefix("[ ]").trim()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canEdit) {
                                    val updated = checklist.toMutableList()
                                    updated[index] = if (checked) "[ ] $label" else "[x] $label"
                                    checklist = updated
                                }
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (canEdit) {
                                        val updated = checklist.toMutableList()
                                        updated[index] = if (isChecked) "[x] $label" else "[ ] $label"
                                        checklist = updated
                                    }
                                },
                                enabled = canEdit
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (canEdit) note = it },
                    enabled = canEdit,
                    label = { Text("Catatan Penyelesaian / Progres") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            if (canEdit) {
                Button(
                    onClick = { onSave(status, checklist, note.trim().ifEmpty { null }) },
                    modifier = Modifier.testTag("save_task_progress_button")
                ) {
                    Text("Simpan Progres")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun CreateCrossEventTaskDialog(
    events: List<EventProject>,
    members: List<OrganizationMember>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String?, String, String, TaskPriority, String, List<String>) -> Unit
) {
    var selectedEvent by remember { mutableStateOf(events.first()) }
    var eventMenuExpanded by remember { mutableStateOf(false) }
    var selectedPic by remember { mutableStateOf(members.firstOrNull()) }
    var picMenuExpanded by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf("10 Desember 2026") }
    var checklistRaw by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(TaskPriority.HIGH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Tugas Baru") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    OutlinedButton(onClick = { eventMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Acara (BR-02): ${selectedEvent.name}")
                    }
                    DropdownMenu(expanded = eventMenuExpanded, onDismissRequest = { eventMenuExpanded = false }) {
                        events.forEach { evt ->
                            DropdownMenuItem(text = { Text(evt.name) }, onClick = { selectedEvent = evt; eventMenuExpanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Tugas *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_title_input")
                )
                OutlinedTextField(
                    value = deadline,
                    onValueChange = { deadline = it },
                    label = { Text("Deadline *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (members.isNotEmpty()) {
                    Box {
                        OutlinedButton(onClick = { picMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Penanggung Jawab: ${selectedPic?.name ?: "Pilih"}")
                        }
                        DropdownMenu(expanded = picMenuExpanded, onDismissRequest = { picMenuExpanded = false }) {
                            members.forEach { m ->
                                DropdownMenuItem(text = { Text("${m.name} (${m.roleEnum().label})") }, onClick = { selectedPic = m; picMenuExpanded = false })
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TaskPriority.LOW, TaskPriority.MEDIUM, TaskPriority.HIGH, TaskPriority.URGENT).forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                    }
                }
                OutlinedTextField(
                    value = checklistRaw,
                    onValueChange = { checklistRaw = it },
                    label = { Text("Item Checklist (1 per baris)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Deskripsi") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length >= 2 && deadline.trim().isNotEmpty()) {
                        onConfirm(
                            selectedEvent.id,
                            selectedEvent.name,
                            title.trim(),
                            desc.trim().ifEmpty { null },
                            selectedPic?.userId?.ifBlank { selectedPic?.id ?: "" } ?: "",
                            selectedPic?.name ?: "Kru EO",
                            priority,
                            deadline.trim(),
                            checklistRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        )
                    }
                },
                modifier = Modifier.testTag("submit_task_button")
            ) { Text("Simpan Tugas") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
