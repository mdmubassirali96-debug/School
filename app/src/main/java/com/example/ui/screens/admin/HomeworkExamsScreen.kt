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
import androidx.compose.material.icons.filled.Grading
import androidx.compose.material.icons.filled.Print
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.export.CsvAndPrintHelper
import com.example.data.model.Exam
import com.example.data.model.Homework
import com.example.data.model.Submission
import com.example.data.model.todayIso
import com.example.ui.components.BadgeTone
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErpCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.viewmodel.ErpUiData
import com.example.viewmodel.ErpViewModel
import java.util.Locale

@Composable
fun HomeworkAdminScreen(uiState: ErpUiData, vm: ErpViewModel) {
    var tab by remember { mutableStateOf("LIST") } // LIST | SUBMISSIONS
    var showEditor by remember { mutableStateOf(false) }
    var grading by remember { mutableStateOf<Submission?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (tab == "LIST") {
                FloatingActionButton(onClick = { showEditor = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "Assign homework")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("Homework Management", "${uiState.homework.size} assigned • ${uiState.submissions.size} submission(s)") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(tab == "LIST", { tab = "LIST" }, label = { Text("Assignments") })
                    FilterChip(tab == "SUBMISSIONS", { tab = "SUBMISSIONS" }, label = { Text("Submissions (${uiState.submissions.size})") })
                }
            }

            if (tab == "LIST") {
                if (uiState.homework.isEmpty()) {
                    item {
                        EmptyStateView("No homework assigned", "Tap + to assign homework to a class.", "Assign Homework") { showEditor = true }
                    }
                } else {
                    items(uiState.homework, key = { it.id }) { hw ->
                        val subCount = uiState.submissions.count { it.homeworkId == hw.id }
                        ErpCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(hw.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                        Text("${hw.subject} • ${hw.className} - ${hw.section}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    StatusBadge("Due ${hw.dueDate}", BadgeTone.INFO)
                                }
                                if (hw.description.isNotBlank()) {
                                    Text(hw.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (hw.attachmentName.isNotBlank()) {
                                    Text("Attachment: ${hw.attachmentName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text("$subCount submission(s) received", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    IconButton(onClick = { vm.deleteHomework(hw.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete homework", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (uiState.submissions.isEmpty()) {
                    item { EmptyStateView("No submissions yet", "Student submissions will appear here automatically.") }
                } else {
                    items(uiState.submissions, key = { it.id }) { sub ->
                        val hwTitle = uiState.homework.firstOrNull { it.id == sub.homeworkId }?.title ?: "Assignment"
                        ErpCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(sub.studentName, style = MaterialTheme.typography.titleMedium)
                                        Text("$hwTitle • ${sub.submittedDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusBadge(sub.status, if (sub.status == "GRADED") BadgeTone.SUCCESS else BadgeTone.WARNING)
                                }
                                Text(sub.answerText, style = MaterialTheme.typography.bodySmall)
                                if (sub.feedback.isNotBlank()) {
                                    Text("Feedback: ${sub.feedback}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                OutlinedButton(onClick = { grading = sub }) {
                                    Icon(Icons.Filled.Grading, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                                    Text(if (sub.status == "GRADED") "Update Feedback" else "Mark Graded")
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
        var classId by remember { mutableStateOf(uiState.classes.firstOrNull()?.id.orEmpty()) }
        var subject by remember { mutableStateOf("Mathematics") }
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var due by remember { mutableStateOf(todayIso()) }
        var attachment by remember { mutableStateOf("") }
        val cls = uiState.classes.firstOrNull { it.id == classId }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text("Assign Homework") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    if (uiState.classes.isNotEmpty()) {
                        DropdownSelector("Class *", cls?.displayName ?: "Select class", uiState.classes.map { it.id to it.displayName }, { classId = it }, Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(subject, { subject = it }, label = { Text("Subject *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(title, { title = it }, label = { Text("Homework Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desc, { desc = it }, label = { Text("Instructions / Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(due, { due = it }, label = { Text("Due Date (YYYY-MM-DD) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(attachment, { attachment = it }, label = { Text("Attachment Filename (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (cls != null && title.isNotBlank() && subject.isNotBlank()) {
                        vm.saveHomework(
                            Homework(
                                classId = cls.id,
                                className = cls.name,
                                section = cls.section,
                                subject = subject.trim(),
                                title = title.trim(),
                                description = desc.trim(),
                                dueDate = due.trim(),
                                attachmentName = attachment.trim(),
                                assignedBy = uiState.account?.displayName ?: "Admin"
                            )
                        )
                        showEditor = false
                    }
                }) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Cancel") } }
        )
    }

    grading?.let { sub ->
        var feedback by remember { mutableStateOf(sub.feedback) }
        AlertDialog(
            onDismissRequest = { grading = null },
            title = { Text("Grade Submission") },
            text = {
                OutlinedTextField(feedback, { feedback = it }, label = { Text("Teacher Feedback / Remarks") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(onClick = { vm.gradeSubmission(sub.id, feedback); grading = null }) { Text("Mark Graded") }
            },
            dismissButton = { TextButton(onClick = { grading = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ExamsScreen(uiState: ErpUiData, vm: ErpViewModel) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf("EXAMS") } // EXAMS | RESULTS
    var showCreateExam by remember { mutableStateOf(false) }
    var enteringForExam by remember { mutableStateOf<Exam?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateExam = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Create exam")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("Exams & Results", "${uiState.exams.size} exam(s) • ${uiState.results.size} result(s)") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(tab == "EXAMS", { tab = "EXAMS" }, label = { Text("Exams Schedule") })
                    FilterChip(tab == "RESULTS", { tab = "RESULTS" }, label = { Text("Result Cards") })
                }
            }
            if (tab == "EXAMS") {
                if (uiState.exams.isEmpty()) {
                    item { EmptyStateView("No exams scheduled", "Tap + to create an exam and record student marks.", "Create Exam") { showCreateExam = true } }
                } else {
                    items(uiState.exams, key = { it.id }) { ex ->
                        ErpCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(ex.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                        Text("${ex.subject} • ${ex.className} - ${ex.section}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    StatusBadge(ex.examDate, BadgeTone.INFO)
                                }
                                Text("Max Marks: ${ex.maxMarks.toInt()} • Passing: ${ex.passingMarks.toInt()} • ${ex.term}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedButton(onClick = { enteringForExam = ex }) {
                                    Text("Enter / Edit Student Marks")
                                }
                            }
                        }
                    }
                }
            } else {
                val grouped = uiState.results.groupBy { it.studentId }
                if (grouped.isEmpty()) {
                    item { EmptyStateView("No results recorded", "Enter student marks under Exams Schedule to generate report cards.") }
                } else {
                    items(grouped.entries.toList(), key = { it.key }) { (_, resList) ->
                        val first = resList.first()
                        val avg = resList.map { it.percentage }.average()
                        ErpCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(first.studentName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                        Text("Avg: ${String.format(Locale.US, "%.1f%%", avg)} • ${resList.size} subject(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = {
                                        val stuClass = uiState.students.firstOrNull { it.id == first.studentId }?.classLabel ?: "Class"
                                        CsvAndPrintHelper.printResultCard(context, first.studentName, stuClass, resList)
                                    }) {
                                        Icon(Icons.Filled.Print, contentDescription = "Print report card", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                resList.forEach { r ->
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                        Text("${r.examName} (${r.subject})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        Text("${r.marksObtained.toInt()}/${r.maxMarks.toInt()} • ${r.grade}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = if (r.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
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

    if (showCreateExam) {
        var name by remember { mutableStateOf("Mid-Term Examination") }
        var classId by remember { mutableStateOf(uiState.classes.firstOrNull()?.id.orEmpty()) }
        var subject by remember { mutableStateOf("Mathematics") }
        var date by remember { mutableStateOf(todayIso()) }
        var maxRaw by remember { mutableStateOf("100") }
        var passRaw by remember { mutableStateOf("35") }
        var term by remember { mutableStateOf("Term 2") }
        val cls = uiState.classes.firstOrNull { it.id == classId }

        AlertDialog(
            onDismissRequest = { showCreateExam = false },
            title = { Text("Create Examination") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    OutlinedTextField(name, { name = it }, label = { Text("Exam Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (uiState.classes.isNotEmpty()) {
                        DropdownSelector("Class *", cls?.displayName ?: "Select class", uiState.classes.map { it.id to it.displayName }, { classId = it }, Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(subject, { subject = it }, label = { Text("Subject *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(date, { date = it }, label = { Text("Exam Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(maxRaw, { maxRaw = it }, label = { Text("Max Marks") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(passRaw, { passRaw = it }, label = { Text("Passing") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(term, { term = it }, label = { Text("Term") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val mx = maxRaw.toDoubleOrNull() ?: 100.0
                    val ps = (passRaw.toDoubleOrNull() ?: 35.0).coerceIn(0.0, mx)
                    if (cls != null && name.isNotBlank() && subject.isNotBlank()) {
                        vm.saveExam(Exam(name = name.trim(), classId = cls.id, className = cls.name, section = cls.section, subject = subject.trim(), examDate = date.trim(), maxMarks = mx, passingMarks = ps, term = term.trim()))
                        showCreateExam = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateExam = false }) { Text("Cancel") } }
        )
    }

    enteringForExam?.let { ex ->
        val classStudents = uiState.students.filter { it.classId == ex.classId }
        var studentId by remember { mutableStateOf(classStudents.firstOrNull()?.id.orEmpty()) }
        var marksRaw by remember { mutableStateOf("80") }
        var remarks by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        val stu = classStudents.firstOrNull { it.id == studentId }

        AlertDialog(
            onDismissRequest = { enteringForExam = null },
            title = { Text("Enter Marks: ${ex.subject}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (classStudents.isEmpty()) {
                        Text("No students enrolled in ${ex.className} - ${ex.section}.")
                    } else {
                        DropdownSelector("Student", stu?.name ?: "Select student", classStudents.map { it.id to "${it.name} (Roll ${it.rollNumber})" }, { studentId = it }, Modifier.fillMaxWidth())
                        OutlinedTextField(marksRaw, { marksRaw = it }, label = { Text("Marks Obtained (0–${ex.maxMarks.toInt()})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = stu != null,
                    onClick = {
                        val m = marksRaw.toDoubleOrNull()
                        if (m == null || m < 0.0 || m > ex.maxMarks) {
                            error = "Marks must be between 0 and ${ex.maxMarks.toInt()}."
                        } else if (stu != null) {
                            vm.saveResult(ex, stu, m, remarks)
                            enteringForExam = null
                        }
                    }
                ) { Text("Save Result") }
            },
            dismissButton = { TextButton(onClick = { enteringForExam = null }) { Text("Cancel") } }
        )
    }
}
