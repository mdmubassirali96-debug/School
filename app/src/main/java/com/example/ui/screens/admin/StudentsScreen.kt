package com.example.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RecordStatus
import com.example.data.model.Student
import com.example.data.model.todayIso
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
fun StudentsScreen(uiState: ErpUiData, vm: ErpViewModel) {
    var search by remember { mutableStateOf("") }
    var classFilter by remember { mutableStateOf("ALL") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var page by remember { mutableIntStateOf(0) }
    val pageSize = 8

    var showEditor by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var viewingStudent by remember { mutableStateOf<Student?>(null) }
    var deletingStudent by remember { mutableStateOf<Student?>(null) }

    val filtered = remember(uiState.students, search, classFilter, statusFilter) {
        uiState.students.filter { s ->
            val q = search.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                s.name.lowercase().contains(q) ||
                s.admissionNumber.lowercase().contains(q) ||
                s.studentCode.lowercase().contains(q) ||
                s.rollNumber.lowercase().contains(q)
            val matchesClass = classFilter == "ALL" || s.classId == classFilter
            val matchesStatus = statusFilter == "ALL" || s.status == statusFilter
            matchesQuery && matchesClass && matchesStatus
        }
    }
    val totalPages = ((filtered.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = page.coerceIn(0, totalPages - 1)
    val pageItems = filtered.drop(safePage * pageSize).take(pageSize)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingStudent = null
                    showEditor = true
                },
                modifier = Modifier.testTag("add_student_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add new student")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Student Directory",
                    subtitle = "${filtered.size} matching student(s) • Firestore synced"
                )
            }
            item {
                SearchField(
                    query = search,
                    onQueryChange = { search = it; page = 0 },
                    placeholder = "Search name, admission #, or student ID…"
                )
            }
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = statusFilter == "ALL",
                        onClick = { statusFilter = "ALL"; page = 0 },
                        label = { Text("All Status") }
                    )
                    FilterChip(
                        selected = statusFilter == "ACTIVE",
                        onClick = { statusFilter = "ACTIVE"; page = 0 },
                        label = { Text("Active") }
                    )
                    FilterChip(
                        selected = statusFilter == "INACTIVE",
                        onClick = { statusFilter = "INACTIVE"; page = 0 },
                        label = { Text("Inactive") }
                    )
                    FilterChip(
                        selected = classFilter == "ALL",
                        onClick = { classFilter = "ALL"; page = 0 },
                        label = { Text("All Classes") }
                    )
                    uiState.classes.forEach { cls ->
                        FilterChip(
                            selected = classFilter == cls.id,
                            onClick = { classFilter = cls.id; page = 0 },
                            label = { Text(cls.displayName) }
                        )
                    }
                }
            }

            if (pageItems.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No students found",
                        message = if (uiState.classes.isEmpty()) {
                            "Create a class first or seed sample records from the Dashboard."
                        } else {
                            "Tap + to enroll a new student or clear active search filters."
                        },
                        actionLabel = if (uiState.classes.isNotEmpty()) "Add Student" else null,
                        onAction = { editingStudent = null; showEditor = true }
                    )
                }
            } else {
                items(pageItems, key = { it.id }) { student ->
                    ErpCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AvatarBadge(student.name)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${student.studentCode} • Adm: ${student.admissionNumber}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${student.classLabel} • Roll #${student.rollNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                StatusBadge(
                                    text = student.status,
                                    tone = if (student.status == RecordStatus.ACTIVE.name) BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = student.parentName.ifBlank { "Parent not listed" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row {
                                    IconButton(onClick = { viewingStudent = student }) {
                                        Icon(Icons.Filled.Visibility, contentDescription = "View profile")
                                    }
                                    IconButton(onClick = { editingStudent = student; showEditor = true }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit student", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { deletingStudent = student }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete student", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                // Pagination Bar
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { page = (safePage - 1).coerceAtLeast(0) },
                            enabled = safePage > 0
                        ) { Text("Previous") }
                        Text(
                            text = "Page ${safePage + 1} of $totalPages",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { page = (safePage + 1).coerceAtMost(totalPages - 1) },
                            enabled = safePage < totalPages - 1
                        ) { Text("Next") }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        StudentEditorDialog(
            initial = editingStudent,
            uiState = uiState,
            onDismiss = { showEditor = false },
            onSave = { student ->
                vm.saveStudent(student, editingStudent?.id)
                showEditor = false
            }
        )
    }

    viewingStudent?.let { s ->
        AlertDialog(
            onDismissRequest = { viewingStudent = null },
            title = { Text(s.name) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProfileLine("Student ID", s.studentCode)
                    ProfileLine("Admission #", s.admissionNumber)
                    ProfileLine("Class & Section", s.classLabel)
                    ProfileLine("Roll Number", s.rollNumber)
                    ProfileLine("Gender", s.gender)
                    ProfileLine("Date of Birth", s.dob.ifBlank { "—" })
                    ProfileLine("Admission Date", s.admissionDate.ifBlank { "—" })
                    ProfileLine("Status", s.status)
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    ProfileLine("Parent Name", s.parentName.ifBlank { "—" })
                    ProfileLine("Parent Phone", s.parentPhone.ifBlank { "—" })
                    ProfileLine("Parent Email", s.parentEmail.ifBlank { "—" })
                    ProfileLine("Student Email", s.studentEmail.ifBlank { "—" })
                    ProfileLine("Linked Auth UID", s.authUid.ifBlank { "Not linked yet" })
                    ProfileLine("Address", s.address.ifBlank { "—" })
                }
            },
            confirmButton = {
                Button(onClick = { viewingStudent = null }) { Text("Close") }
            }
        )
    }

    deletingStudent?.let { s ->
        ConfirmDeleteDialog(
            title = "Delete Student?",
            message = "Remove ${s.name} (${s.admissionNumber}) from Firestore? This cannot be undone.",
            onConfirm = { vm.deleteStudent(s.id) },
            onDismiss = { deletingStudent = null }
        )
    }
}

@Composable
fun ProfileLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.55f)
        )
    }
}

@Composable
private fun StudentEditorDialog(
    initial: Student?,
    uiState: ErpUiData,
    onDismiss: () -> Unit,
    onSave: (Student) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var admissionNumber by remember { mutableStateOf(initial?.admissionNumber.orEmpty()) }
    var dob by remember { mutableStateOf(initial?.dob.orEmpty()) }
    var gender by remember { mutableStateOf(initial?.gender ?: "MALE") }
    var selectedClassId by remember { mutableStateOf(initial?.classId ?: uiState.classes.firstOrNull()?.id.orEmpty()) }
    var rollNumber by remember { mutableStateOf(initial?.rollNumber.orEmpty()) }
    var parentName by remember { mutableStateOf(initial?.parentName.orEmpty()) }
    var parentPhone by remember { mutableStateOf(initial?.parentPhone.orEmpty()) }
    var parentEmail by remember { mutableStateOf(initial?.parentEmail.orEmpty()) }
    var studentEmail by remember { mutableStateOf(initial?.studentEmail.orEmpty()) }
    var authUid by remember { mutableStateOf(initial?.authUid.orEmpty()) }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    var admissionDate by remember { mutableStateOf(initial?.admissionDate ?: todayIso()) }
    var status by remember { mutableStateOf(initial?.status ?: RecordStatus.ACTIVE.name) }
    var photoUri by remember { mutableStateOf(initial?.photoUri.orEmpty()) }
    var formError by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) photoUri = uri.toString()
    }

    val selectedClass = uiState.classes.firstOrNull { it.id == selectedClassId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add New Student" else "Edit Student") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (photoUri.isBlank()) "Pick Profile Photo (Device)" else "Photo Selected ✓")
                }
                OutlinedTextField(name, { name = it }, label = { Text("Student Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(admissionNumber, { admissionNumber = it }, label = { Text("Admission Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (uiState.classes.isNotEmpty()) {
                    DropdownSelector(
                        label = "Class & Section *",
                        selectedText = selectedClass?.displayName ?: "Select Class",
                        options = uiState.classes.map { it.id to it.displayName },
                        onSelected = { selectedClassId = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(rollNumber, { rollNumber = it }, label = { Text("Roll # *") }, singleLine = true, modifier = Modifier.weight(1f))
                    DropdownSelector(
                        label = "Gender",
                        selectedText = gender,
                        options = listOf("MALE" to "MALE", "FEMALE" to "FEMALE", "OTHER" to "OTHER"),
                        onSelected = { gender = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(dob, { dob = it }, label = { Text("Date of Birth (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(admissionDate, { admissionDate = it }, label = { Text("Admission Date") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(parentName, { parentName = it }, label = { Text("Parent Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(parentPhone, { parentPhone = it }, label = { Text("Parent Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(parentEmail, { parentEmail = it }, label = { Text("Parent Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(studentEmail, { studentEmail = it }, label = { Text("Student Google Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    authUid,
                    { authUid = it },
                    label = { Text("Student Firebase Auth UID (Links Portal)") },
                    supportingText = { Text("Students see only records matching their signed-in UID.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(address, { address = it }, label = { Text("Address") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                DropdownSelector(
                    label = "Student Status",
                    selectedText = status,
                    options = listOf("ACTIVE" to "ACTIVE", "INACTIVE" to "INACTIVE"),
                    onSelected = { status = it },
                    modifier = Modifier.fillMaxWidth()
                )
                if (formError != null) {
                    Text(formError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.isBlank() -> formError = "Student name is required."
                        admissionNumber.isBlank() -> formError = "Admission number is required."
                        selectedClass == null -> formError = "Create and select a class first."
                        rollNumber.isBlank() -> formError = "Roll number is required."
                        else -> onSave(
                            Student(
                                id = initial?.id.orEmpty(),
                                studentCode = initial?.studentCode.orEmpty(),
                                admissionNumber = admissionNumber.trim(),
                                name = name.trim(),
                                dob = dob.trim(),
                                gender = gender,
                                classId = selectedClass.id,
                                className = selectedClass.name,
                                section = selectedClass.section,
                                rollNumber = rollNumber.trim(),
                                parentName = parentName.trim(),
                                parentPhone = parentPhone.trim(),
                                parentEmail = parentEmail.trim(),
                                studentEmail = studentEmail.trim(),
                                authUid = authUid.trim(),
                                address = address.trim(),
                                admissionDate = admissionDate.trim(),
                                status = status,
                                photoUri = photoUri
                            )
                        )
                    }
                }
            ) {
                Text(if (initial == null) "Enroll Student" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
