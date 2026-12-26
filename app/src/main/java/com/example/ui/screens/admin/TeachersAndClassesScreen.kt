package com.example.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ToggleOff
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.RecordStatus
import com.example.data.model.SchoolClass
import com.example.data.model.Teacher
import com.example.ui.components.AvatarBadge
import com.example.ui.components.BadgeTone
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErpCard
import com.example.ui.components.SearchField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.viewmodel.ErpUiData
import com.example.viewmodel.ErpViewModel

@Composable
fun TeachersScreen(uiState: ErpUiData, vm: ErpViewModel) {
    var search by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Teacher?>(null) }

    val filtered = remember(uiState.teachers, search) {
        val q = search.trim().lowercase()
        uiState.teachers.filter {
            q.isEmpty() || it.name.lowercase().contains(q) ||
                it.subject.lowercase().contains(q) || it.teacherCode.lowercase().contains(q)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = null; showEditor = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add teacher")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader("Faculty & Teachers", "${filtered.size} teacher record(s)")
            }
            item {
                SearchField(search, { search = it }, "Search name, subject, or teacher ID…")
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No teachers found",
                        message = "Add teachers to assign them to classes, subjects, and timetable slots.",
                        actionLabel = "Add Teacher",
                        onAction = { editing = null; showEditor = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { t ->
                    ErpCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AvatarBadge(t.name)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text("${t.teacherCode} • ${t.subject}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    Text(t.qualification.ifBlank { "Faculty Member" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusBadge(
                                    text = t.status,
                                    tone = if (t.status == RecordStatus.ACTIVE.name) BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = t.email.ifBlank { t.phone.ifBlank { "No contact info" } },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Row {
                                    IconButton(onClick = { vm.toggleTeacherStatus(t) }) {
                                        Icon(
                                            imageVector = if (t.status == RecordStatus.ACTIVE.name) Icons.Filled.ToggleOn else Icons.Filled.ToggleOff,
                                            contentDescription = "Toggle active status",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { editing = t; showEditor = true }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit teacher")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        var name by remember { mutableStateOf(editing?.name.orEmpty()) }
        var email by remember { mutableStateOf(editing?.email.orEmpty()) }
        var phone by remember { mutableStateOf(editing?.phone.orEmpty()) }
        var qualification by remember { mutableStateOf(editing?.qualification.orEmpty()) }
        var subject by remember { mutableStateOf(editing?.subject.orEmpty()) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editing == null) "Add Teacher" else "Edit Teacher") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(name, { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(subject, { subject = it }, label = { Text("Primary Subject *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(qualification, { qualification = it }, label = { Text("Qualification") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank() || subject.isBlank()) {
                        error = "Name and subject are required."
                    } else {
                        vm.saveTeacher(
                            Teacher(
                                id = editing?.id.orEmpty(),
                                teacherCode = editing?.teacherCode.orEmpty(),
                                name = name.trim(),
                                email = email.trim(),
                                phone = phone.trim(),
                                qualification = qualification.trim(),
                                subject = subject.trim(),
                                assignedClassIds = editing?.assignedClassIds ?: emptyList(),
                                status = editing?.status ?: RecordStatus.ACTIVE.name
                            ),
                            editing?.id
                        )
                        showEditor = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ClassesScreen(uiState: ErpUiData, vm: ErpViewModel) {
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SchoolClass?>(null) }
    var deleting by remember { mutableStateOf<SchoolClass?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = null; showEditor = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add class")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader("Classes & Sections", "${uiState.classes.size} active classes")
            }
            if (uiState.classes.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No classes created",
                        message = "Create classes and sections to enroll students and schedule subjects.",
                        actionLabel = "Create Class",
                        onAction = { editing = null; showEditor = true }
                    )
                }
            } else {
                items(uiState.classes, key = { it.id }) { cls ->
                    val enrolledCount = uiState.students.count { it.classId == cls.id }
                    ErpCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cls.displayName, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        text = "Teacher: ${cls.classTeacherName.ifBlank { "Unassigned" }} • ${cls.room.ifBlank { "Room TBD" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge("$enrolledCount Students", BadgeTone.INFO)
                            }
                            if (cls.subjects.isNotEmpty()) {
                                Text(
                                    text = "Subjects: ${cls.subjects.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Academic Year ${cls.academicYear}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row {
                                    IconButton(onClick = { editing = cls; showEditor = true }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit class")
                                    }
                                    IconButton(onClick = { deleting = cls }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete class", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        var name by remember { mutableStateOf(editing?.name.orEmpty()) }
        var section by remember { mutableStateOf(editing?.section ?: "A") }
        var room by remember { mutableStateOf(editing?.room.orEmpty()) }
        var year by remember { mutableStateOf(editing?.academicYear ?: "2026-27") }
        var subjectsRaw by remember { mutableStateOf(editing?.subjects?.joinToString(", ") ?: "Mathematics, Science, English") }
        var teacherId by remember { mutableStateOf(editing?.classTeacherId.orEmpty()) }
        var error by remember { mutableStateOf<String?>(null) }

        val selectedTeacher = uiState.teachers.firstOrNull { it.id == teacherId }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editing == null) "Create Class & Section" else "Edit Class") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(name, { name = it }, label = { Text("Class Name (e.g. Grade 10) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(section, { section = it }, label = { Text("Section (e.g. A) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (uiState.teachers.isNotEmpty()) {
                        DropdownSelector(
                            label = "Class Teacher",
                            selectedText = selectedTeacher?.name ?: "Unassigned",
                            options = listOf("" to "Unassigned") + uiState.teachers.map { it.id to "${it.name} (${it.subject})" },
                            onSelected = { teacherId = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(subjectsRaw, { subjectsRaw = it }, label = { Text("Subjects (comma-separated)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(room, { room = it }, label = { Text("Room") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(year, { year = it }, label = { Text("Year") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank() || section.isBlank()) {
                        error = "Class name and section are required."
                    } else {
                        vm.saveClass(
                            SchoolClass(
                                id = editing?.id.orEmpty(),
                                name = name.trim(),
                                section = section.trim().uppercase(),
                                classTeacherId = teacherId,
                                classTeacherName = selectedTeacher?.name ?: editing?.classTeacherName.orEmpty(),
                                subjects = subjectsRaw.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                room = room.trim(),
                                academicYear = year.trim()
                            ),
                            editing?.id
                        )
                        showEditor = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Cancel") } }
        )
    }

    deleting?.let { cls ->
        ConfirmDeleteDialog(
            title = "Delete ${cls.displayName}?",
            message = "Classes with enrolled students cannot be deleted.",
            onConfirm = { vm.deleteClass(cls) },
            onDismiss = { deleting = null }
        )
    }
}
