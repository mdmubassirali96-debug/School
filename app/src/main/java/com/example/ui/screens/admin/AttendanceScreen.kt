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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceStatus
import com.example.data.model.todayIso
import com.example.ui.components.BadgeTone
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErpCard
import com.example.ui.components.SearchField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.viewmodel.ErpUiData
import com.example.viewmodel.ErpViewModel
import java.util.Locale

@Composable
fun AttendanceScreen(uiState: ErpUiData, vm: ErpViewModel) {
    var selectedClassId by remember(uiState.classes) {
        mutableStateOf(uiState.classes.firstOrNull()?.id.orEmpty())
    }
    var date by remember { mutableStateOf(todayIso()) }
    var search by remember { mutableStateOf("") }
    var modeTab by remember { mutableStateOf("MARK") } // MARK | REPORT

    val roster = remember(uiState.students, selectedClassId, search) {
        val q = search.trim().lowercase()
        uiState.students.filter {
            (selectedClassId.isBlank() || it.classId == selectedClassId) &&
                (q.isEmpty() || it.name.lowercase().contains(q) || it.rollNumber.lowercase().contains(q))
        }
    }

    val draftStatus = remember { mutableStateMapOf<String, AttendanceStatus>() }
    val draftRemarks = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(roster, date, uiState.attendance) {
        roster.forEach { s ->
            val existing = uiState.attendance.firstOrNull { it.studentId == s.id && it.date == date }
            draftStatus[s.id] = existing?.attendanceStatus ?: AttendanceStatus.PRESENT
            draftRemarks[s.id] = existing?.remarks.orEmpty()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Attendance Management",
                subtitle = "Deterministic daily IDs prevent duplicate records"
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = modeTab == "MARK", onClick = { modeTab = "MARK" }, label = { Text("Mark Attendance") })
                FilterChip(selected = modeTab == "REPORT", onClick = { modeTab = "REPORT" }, label = { Text("Summary Reports") })
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                DropdownSelector(
                    label = "Class & Section",
                    selectedText = uiState.classes.firstOrNull { it.id == selectedClassId }?.displayName ?: "All Classes",
                    options = uiState.classes.map { it.id to it.displayName },
                    onSelected = { selectedClassId = it },
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            SearchField(search, { search = it }, "Search student name or roll #…")
        }

        if (modeTab == "MARK") {
            if (roster.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No students in class",
                        message = "Enroll students in this class to mark daily attendance."
                    )
                }
            } else {
                items(roster, key = { it.id }) { s ->
                    val current = draftStatus[s.id] ?: AttendanceStatus.PRESENT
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
                                Column {
                                    Text(s.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text("Roll #${s.rollNumber} • ${s.classLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusBadge(
                                    text = current.label,
                                    tone = when (current) {
                                        AttendanceStatus.PRESENT -> BadgeTone.SUCCESS
                                        AttendanceStatus.LATE -> BadgeTone.WARNING
                                        AttendanceStatus.ABSENT -> BadgeTone.ERROR
                                    }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AttendanceStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = current == st,
                                        onClick = { draftStatus[s.id] = st },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Button(
                        onClick = {
                            vm.saveAttendance(
                                date = date.trim(),
                                statuses = roster.associate { it.id to (draftStatus[it.id] ?: AttendanceStatus.PRESENT) },
                                remarks = draftRemarks.toMap()
                            )
                        },
                        enabled = !uiState.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("save_attendance_button")
                    ) {
                        Text("Save Attendance for $date (${roster.size})")
                    }
                }
            }
        } else {
            val classAtt = uiState.attendance.filter { selectedClassId.isBlank() || it.classId == selectedClassId }
            val byStudent = classAtt.groupBy { it.studentId }
            if (byStudent.isEmpty()) {
                item {
                    EmptyStateView("No attendance records", "Mark daily attendance to see percentages and reports.")
                }
            } else {
                items(roster, key = { "rep_${it.id}" }) { s ->
                    val recs = byStudent[s.id].orEmpty()
                    val p = recs.count { it.status == AttendanceStatus.PRESENT.name }
                    val l = recs.count { it.status == AttendanceStatus.LATE.name }
                    val a = recs.count { it.status == AttendanceStatus.ABSENT.name }
                    val pct = if (recs.isNotEmpty()) ((p + l).toDouble() / recs.size) * 100.0 else 0.0
                    ErpCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.name, style = MaterialTheme.typography.titleMedium)
                                Text("Present: $p • Late: $l • Absent: $a", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(
                                text = String.format(Locale.US, "%.1f%%", pct),
                                tone = if (pct >= 75.0) BadgeTone.SUCCESS else BadgeTone.WARNING
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
