package com.example.ui.screens.student

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.export.CsvAndPrintHelper
import com.example.data.model.AttendanceStatus
import com.example.data.model.DayCode
import com.example.data.model.FeeStatus
import com.example.data.model.Homework
import com.example.data.model.Student
import com.example.data.model.StudentRoute
import com.example.data.model.currentYearMonth
import com.example.data.model.formatCurrency
import com.example.data.model.todayIso
import com.example.ui.components.AvatarBadge
import com.example.ui.components.BadgeTone
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErpCard
import com.example.ui.components.KpiStatCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.screens.admin.ProfileLine
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandSky
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.IceBlue
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.viewmodel.ErpUiData
import com.example.viewmodel.ErpViewModel
import java.util.Calendar
import java.util.Locale

@Composable
fun StudentPortalContent(uiState: ErpUiData, vm: ErpViewModel) {
    val student = uiState.currentStudent
    when (uiState.studentRoute) {
        StudentRoute.DASHBOARD -> StudentDashboard(uiState, student, vm)
        StudentRoute.PROFILE -> StudentProfileView(uiState, student)
        StudentRoute.ATTENDANCE -> StudentAttendanceView(uiState, student)
        StudentRoute.FEES -> StudentFeesView(uiState, student)
        StudentRoute.HOMEWORK -> StudentHomeworkView(uiState, student, vm)
        StudentRoute.RESULTS -> StudentResultsView(uiState, student)
        StudentRoute.TIMETABLE -> StudentTimetableView(uiState, student)
        StudentRoute.ANNOUNCEMENTS -> StudentAnnouncementsView(uiState, student)
    }
}

@Composable
private fun StudentDashboard(uiState: ErpUiData, student: Student?, vm: ErpViewModel) {
    val myAttendance = remember(uiState.attendance, student) {
        if (student == null) emptyList() else uiState.attendance.filter { it.studentId == student.id }
    }
    val presentCount = myAttendance.count { it.status == AttendanceStatus.PRESENT.name }
    val lateCount = myAttendance.count { it.status == AttendanceStatus.LATE.name }
    val absentCount = myAttendance.count { it.status == AttendanceStatus.ABSENT.name }
    val attPct = if (myAttendance.isNotEmpty()) ((presentCount + lateCount).toDouble() / myAttendance.size) * 100.0 else 0.0

    val myFees = remember(uiState.fees, student) {
        if (student == null) emptyList() else uiState.fees.filter { it.studentId == student.id }
    }
    val pendingFees = myFees.sumOf { it.pendingAmount }

    val myHomework = remember(uiState.homework, student) {
        if (student == null) emptyList() else uiState.homework.filter { it.classId == student.classId }
    }
    val myExams = remember(uiState.exams, student) {
        if (student == null) emptyList() else uiState.exams.filter { it.classId == student.classId && it.examDate >= todayIso() }
    }
    val myResults = remember(uiState.results, student) {
        if (student == null) emptyList() else uiState.results.filter { it.studentId == student.id }
    }
    val myNotices = remember(uiState.announcements, student) {
        uiState.announcements.filter { it.targetType == "ALL" || (student != null && it.targetClassId == student.classId) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Admin preview switcher
        if (uiState.isAdmin && uiState.students.isNotEmpty()) {
            item {
                DropdownSelector(
                    label = "Admin Previewing Student",
                    selectedText = student?.let { "${it.name} (${it.classLabel})" } ?: "Select student",
                    options = uiState.students.map { it.id to "${it.name} (${it.classLabel})" },
                    onSelected = vm::setPreviewStudent,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (student == null) {
            item {
                EmptyStateView(
                    title = "Student Profile Not Linked",
                    message = "Ask your school administrator to link your Google account UID (${uiState.account?.userId?.take(12)}…) to your student enrollment record."
                )
            }
            return@LazyColumn
        }

        // Personalized Hero Banner
        item {
            Surface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, BrandSky)))
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        AvatarBadge(student.name, sizeDp = 54)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Welcome, ${student.name}",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${student.studentCode} • ${student.classLabel} • Roll #${student.rollNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }
        }

        // KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                    KpiStatCard(
                        label = "Attendance",
                        value = String.format(Locale.US, "%.0f%%", attPct),
                        subtitle = "${presentCount + lateCount} present • $absentCount absent",
                        icon = Icons.AutoMirrored.Filled.FactCheck,
                        tint = SuccessGreen,
                        containerTint = SuccessContainer,
                        modifier = Modifier.weight(1f).clickable { vm.setStudentRoute(StudentRoute.ATTENDANCE) }
                    )
                    KpiStatCard(
                        label = "Pending Fees",
                        value = formatCurrency(pendingFees),
                        subtitle = "${myFees.count { it.pendingAmount > 0 }} invoice(s) due",
                        icon = Icons.Filled.AccountBalanceWallet,
                        tint = if (pendingFees > 0) WarningAmber else BrandBlue,
                        containerTint = if (pendingFees > 0) WarningContainer else IceBlue,
                        modifier = Modifier.weight(1f).clickable { vm.setStudentRoute(StudentRoute.FEES) }
                    )
                }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                    KpiStatCard(
                        label = "Homework",
                        value = myHomework.size.toString(),
                        subtitle = "Active assignments",
                        icon = Icons.AutoMirrored.Filled.Assignment,
                        tint = BrandIndigo,
                        containerTint = IndigoContainer,
                        modifier = Modifier.weight(1f).clickable { vm.setStudentRoute(StudentRoute.HOMEWORK) }
                    )
                    KpiStatCard(
                        label = "Upcoming Exams",
                        value = myExams.size.toString(),
                        subtitle = "${myResults.size} result(s) published",
                        icon = Icons.Filled.Quiz,
                        tint = BrandSky,
                        containerTint = IceBlue,
                        modifier = Modifier.weight(1f).clickable { vm.setStudentRoute(StudentRoute.RESULTS) }
                    )
                }
            }
        }

        // Latest Results snapshot
        item {
            ErpCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Latest Exam Results", action = {
                        TextButton(onClick = { vm.setStudentRoute(StudentRoute.RESULTS) }) { Text("View All") }
                    })
                    if (myResults.isEmpty()) {
                        Text("No results published yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        myResults.take(3).forEach { r ->
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(r.subject, style = MaterialTheme.typography.titleSmall)
                                    Text(r.examName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusBadge("${r.marksObtained.toInt()}/${r.maxMarks.toInt()} • ${r.grade}", if (r.passed) BadgeTone.SUCCESS else BadgeTone.ERROR)
                            }
                        }
                    }
                }
            }
        }

        // Recent Announcements snapshot
        item {
            ErpCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("School Announcements", action = {
                        TextButton(onClick = { vm.setStudentRoute(StudentRoute.ANNOUNCEMENTS) }) { Text("All Notices") }
                    })
                    if (myNotices.isEmpty()) {
                        Text("No active notices.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        myNotices.take(2).forEach { a ->
                            Text(a.title, style = MaterialTheme.typography.titleSmall)
                            Text(a.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun StudentProfileView(uiState: ErpUiData, student: Student?) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (student == null) {
            item { EmptyStateView("No profile linked", "Contact your school administrator to link your Google UID.") }
            return@LazyColumn
        }
        item {
            ErpCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        AvatarBadge(student.name, sizeDp = 56)
                        Column {
                            Text(student.name, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                            Text("${student.classLabel} • Roll #${student.rollNumber}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            StatusBadge(student.status, BadgeTone.SUCCESS)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileLine("Student ID", student.studentCode)
                    ProfileLine("Admission Number", student.admissionNumber)
                    ProfileLine("Date of Birth", student.dob.ifBlank { "—" })
                    ProfileLine("Gender", student.gender)
                    ProfileLine("Admission Date", student.admissionDate.ifBlank { "—" })
                    ProfileLine("Student Email", student.studentEmail.ifBlank { uiState.account?.email.orEmpty() })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Parent / Guardian Details", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    ProfileLine("Parent Name", student.parentName.ifBlank { "—" })
                    ProfileLine("Parent Phone", student.parentPhone.ifBlank { "—" })
                    ProfileLine("Parent Email", student.parentEmail.ifBlank { "—" })
                    ProfileLine("Address", student.address.ifBlank { "—" })
                }
            }
        }
    }
}

@Composable
private fun StudentAttendanceView(uiState: ErpUiData, student: Student?) {
    val myRecords = remember(uiState.attendance, student) {
        if (student == null) emptyList() else uiState.attendance.filter { it.studentId == student.id }
    }
    val ym = remember { currentYearMonth() }
    val cal = remember { Calendar.getInstance() }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val byDate = remember(myRecords) { myRecords.associateBy { it.date } }

    val present = myRecords.count { it.status == AttendanceStatus.PRESENT.name }
    val late = myRecords.count { it.status == AttendanceStatus.LATE.name }
    val absent = myRecords.count { it.status == AttendanceStatus.ABSENT.name }
    val pct = if (myRecords.isNotEmpty()) ((present + late).toDouble() / myRecords.size) * 100.0 else 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("My Attendance", "Read-only attendance record for $ym") }
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                ErpCard(modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(String.format(Locale.US, "%.1f%%", pct), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = BrandBlue)
                        Text("Percentage", style = MaterialTheme.typography.bodySmall)
                    }
                }
                ErpCard(modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$present", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = SuccessGreen)
                        Text("Present", style = MaterialTheme.typography.bodySmall)
                    }
                }
                ErpCard(modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$absent", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = ErrorRose)
                        Text("Absent", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        // Monthly Calendar Grid
        item {
            ErpCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Monthly Calendar ($ym)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    val rows = (1..daysInMonth).chunked(7)
                    rows.forEach { week ->
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                            week.forEach { day ->
                                val key = "$ym-${day.toString().padStart(2, '0')}"
                                val rec = byDate[key]
                                val bg = when (rec?.attendanceStatus) {
                                    AttendanceStatus.PRESENT -> SuccessContainer
                                    AttendanceStatus.LATE -> WarningContainer
                                    AttendanceStatus.ABSENT -> ErrorContainer
                                    null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                }
                                val fg = when (rec?.attendanceStatus) {
                                    AttendanceStatus.PRESENT -> SuccessGreen
                                    AttendanceStatus.LATE -> WarningAmber
                                    AttendanceStatus.ABSENT -> ErrorRose
                                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(day.toString(), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = fg)
                                }
                            }
                            repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
                        StatusBadge("Present", BadgeTone.SUCCESS)
                        StatusBadge("Late ($late)", BadgeTone.WARNING)
                        StatusBadge("Absent", BadgeTone.ERROR)
                    }
                }
            }
        }
        if (myRecords.isEmpty()) {
            item { EmptyStateView("No attendance history", "Records marked by your teacher will appear here.") }
        } else {
            items(myRecords, key = { it.id }) { rec ->
                ErpCard {
                    Row(Modifier.fillMaxWidth().padding(14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column {
                            Text(rec.date, style = MaterialTheme.typography.titleSmall)
                            if (rec.remarks.isNotBlank()) Text(rec.remarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(
                            rec.status,
                            when (rec.attendanceStatus) {
                                AttendanceStatus.PRESENT -> BadgeTone.SUCCESS
                                AttendanceStatus.LATE -> BadgeTone.WARNING
                                AttendanceStatus.ABSENT -> BadgeTone.ERROR
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentFeesView(uiState: ErpUiData, student: Student?) {
    val context = LocalContext.current
    val myFees = remember(uiState.fees, student) {
        if (student == null) emptyList() else uiState.fees.filter { it.studentId == student.id }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("My Fees & Receipts", "Manual offline fee ledger") }
        item {
            ErpCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.SpaceBetween) {
                    Column {
                        Text("Total Paid", style = MaterialTheme.typography.bodySmall)
                        Text(formatCurrency(myFees.sumOf { it.paidAmount }), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = BrandBlue)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Pending Dues", style = MaterialTheme.typography.bodySmall)
                        Text(formatCurrency(myFees.sumOf { it.pendingAmount }), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = WarningAmber)
                    }
                }
            }
        }
        if (myFees.isEmpty()) {
            item { EmptyStateView("No fee invoices", "Your fee structure and payment receipts will appear here.") }
        } else {
            items(myFees, key = { it.id }) { fee ->
                ErpCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(fee.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text("${fee.frequency} • Due: ${fee.dueDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(fee.status, when (fee.feeStatus) {
                                FeeStatus.PAID -> BadgeTone.SUCCESS
                                FeeStatus.PARTIAL -> BadgeTone.WARNING
                                FeeStatus.PENDING -> BadgeTone.ERROR
                            })
                        }
                        ProfileLine("Total Billed", formatCurrency(fee.totalAmount))
                        ProfileLine("Paid Amount", formatCurrency(fee.paidAmount))
                        ProfileLine("Pending", formatCurrency(fee.pendingAmount))
                        if (fee.auditLog.isNotEmpty()) {
                            Text("History: ${fee.auditLog.joinToString(" • ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { CsvAndPrintHelper.printFeeReceipt(context, fee) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Print, contentDescription = null)
                            Text("  Print / Save Receipt")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentHomeworkView(uiState: ErpUiData, student: Student?, vm: ErpViewModel) {
    val myHomework = remember(uiState.homework, student) {
        if (student == null) emptyList() else uiState.homework.filter { it.classId == student.classId }
    }
    var submitting by remember { mutableStateOf<Homework?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("My Homework", "${myHomework.size} assignment(s)") }
        if (myHomework.isEmpty()) {
            item { EmptyStateView("No homework assigned", "Assignments from your teachers will show up here.") }
        } else {
            items(myHomework, key = { it.id }) { hw ->
                val sub = student?.let { st ->
                    uiState.submissions.firstOrNull { it.homeworkId == hw.id && it.studentId == st.id }
                }
                ErpCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(hw.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text("${hw.subject} • Due ${hw.dueDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            StatusBadge(
                                text = sub?.status ?: "PENDING",
                                tone = when (sub?.status) {
                                    "GRADED" -> BadgeTone.SUCCESS
                                    "SUBMITTED" -> BadgeTone.INFO
                                    else -> BadgeTone.WARNING
                                }
                            )
                        }
                        if (hw.description.isNotBlank()) Text(hw.description, style = MaterialTheme.typography.bodySmall)
                        if (sub?.feedback?.isNotBlank() == true) {
                            Text("Teacher Feedback: ${sub.feedback}", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                        }
                        if (sub?.status != "GRADED") {
                            Button(onClick = { submitting = hw }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(if (sub == null) "  Submit Homework" else "  Update Submission")
                            }
                        }
                    }
                }
            }
        }
    }

    submitting?.let { hw ->
        val existing = student?.let { st -> uiState.submissions.firstOrNull { it.homeworkId == hw.id && it.studentId == st.id } }
        var answer by remember { mutableStateOf(existing?.answerText.orEmpty()) }
        var attach by remember { mutableStateOf(existing?.attachmentName.orEmpty()) }
        AlertDialog(
            onDismissRequest = { submitting = null },
            title = { Text("Submit: ${hw.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(answer, { answer = it }, label = { Text("Your Answer / Solution *") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(attach, { attach = it }, label = { Text("Attachment Filename (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (answer.isNotBlank()) {
                        vm.submitHomework(hw, answer, attach)
                        submitting = null
                    }
                }) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { submitting = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StudentResultsView(uiState: ErpUiData, student: Student?) {
    val context = LocalContext.current
    val myResults = remember(uiState.results, student) {
        if (student == null) emptyList() else uiState.results.filter { it.studentId == student.id }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Exam Results",
                subtitle = if (myResults.isNotEmpty()) "Average: ${String.format(Locale.US, "%.1f%%", myResults.map { it.percentage }.average())}" else "Official marks & grades",
                action = if (student != null && myResults.isNotEmpty()) {
                    {
                        IconButton(onClick = { CsvAndPrintHelper.printResultCard(context, student.name, student.classLabel, myResults) }) {
                            Icon(Icons.Filled.Print, contentDescription = "Print report card", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                } else null
            )
        }
        if (myResults.isEmpty()) {
            item { EmptyStateView("No results published", "Your marks and grades will appear once released by teachers.") }
        } else {
            items(myResults, key = { it.id }) { r ->
                ErpCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.subject, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                Text(r.examName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge("${r.grade} • ${if (r.passed) "PASS" else "FAIL"}", if (r.passed) BadgeTone.SUCCESS else BadgeTone.ERROR)
                        }
                        ProfileLine("Marks", "${r.marksObtained.toInt()} / ${r.maxMarks.toInt()}")
                        ProfileLine("Percentage", String.format(Locale.US, "%.1f%%", r.percentage))
                        if (r.remarks.isNotBlank()) ProfileLine("Remarks", r.remarks)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentTimetableView(uiState: ErpUiData, student: Student?) {
    var selectedDay by remember { mutableStateOf(DayCode.MON.name) }
    val slots = remember(uiState.timetable, student, selectedDay) {
        if (student == null) emptyList()
        else uiState.timetable.filter { it.classId == student.classId && it.dayOfWeek == selectedDay }.sortedBy { it.periodNumber }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("My Timetable", student?.classLabel ?: "Class schedule") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayCode.entries.forEach { d ->
                    FilterChip(selected = selectedDay == d.name, onClick = { selectedDay = d.name }, label = { Text(d.short) })
                }
            }
        }
        if (slots.isEmpty()) {
            item { EmptyStateView("No classes on ${DayCode.safeFrom(selectedDay).label}", "Select another weekday to inspect your schedule.") }
        } else {
            items(slots, key = { it.id }) { slot ->
                ErpCard {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatusBadge("P${slot.periodNumber}", BadgeTone.INFO)
                        Column(Modifier.weight(1f)) {
                            Text(slot.subject, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text("${slot.startTime} – ${slot.endTime} • ${slot.teacherName.ifBlank { "Faculty" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(slot.room, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentAnnouncementsView(uiState: ErpUiData, student: Student?) {
    val notices = remember(uiState.announcements, student) {
        uiState.announcements.filter { it.targetType == "ALL" || (student != null && it.targetClassId == student.classId) }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Announcements", "${notices.size} active notice(s)") }
        if (notices.isEmpty()) {
            item { EmptyStateView("No announcements", "School notices relevant to your class will appear here.") }
        } else {
            items(notices, key = { it.id }) { a ->
                ErpCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            StatusBadge(a.priority, BadgeTone.INFO)
                            Text(a.publishDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(a.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(a.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("By ${a.authorName.ifBlank { "School Office" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
