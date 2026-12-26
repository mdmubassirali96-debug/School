package com.example.ui.screens.admin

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementPriority
import com.example.data.model.DayCode
import com.example.data.model.TimetableSlot
import com.example.data.model.todayIso
import com.example.ui.components.BadgeTone
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErpCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.viewmodel.ErpUiData
import com.example.viewmodel.ErpViewModel

@Composable
fun TimetableAdminScreen(uiState: ErpUiData, vm: ErpViewModel) {
    var selectedClassId by remember(uiState.classes) {
        mutableStateOf(uiState.classes.firstOrNull()?.id.orEmpty())
    }
    var selectedDay by remember { mutableStateOf(DayCode.MON.name) }
    var showEditor by remember { mutableStateOf(false) }

    val slots = remember(uiState.timetable, selectedClassId, selectedDay) {
        uiState.timetable.filter {
            (selectedClassId.isBlank() || it.classId == selectedClassId) &&
                it.dayOfWeek == selectedDay
        }.sortedBy { it.periodNumber }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(onClick = { showEditor = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add timetable period")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("Class Timetable", "Assign subjects, teachers & periods") }
            if (uiState.classes.isNotEmpty()) {
                item {
                    DropdownSelector(
                        label = "Class & Section",
                        selectedText = uiState.classes.firstOrNull { it.id == selectedClassId }?.displayName ?: "Select class",
                        options = uiState.classes.map { it.id to it.displayName },
                        onSelected = { selectedClassId = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DayCode.entries.forEach { d ->
                        FilterChip(
                            selected = selectedDay == d.name,
                            onClick = { selectedDay = d.name },
                            label = { Text(d.short) }
                        )
                    }
                }
            }
            if (slots.isEmpty()) {
                item {
                    EmptyStateView("No periods scheduled", "Tap + to add a class period for ${DayCode.safeFrom(selectedDay).label}.")
                }
            } else {
                items(slots, key = { it.id }) { slot ->
                    ErpCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatusBadge("P${slot.periodNumber}", BadgeTone.INFO)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(slot.subject, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text("${slot.startTime} – ${slot.endTime} • ${slot.teacherName.ifBlank { "Faculty TBD" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(slot.room.ifBlank { "Room TBD" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { vm.deleteTimetableSlot(slot.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete period", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        var subject by remember { mutableStateOf("Mathematics") }
        var period by remember { mutableStateOf("1") }
        var start by remember { mutableStateOf("08:30") }
        var end by remember { mutableStateOf("09:15") }
        var room by remember { mutableStateOf("Room 201") }
        var teacherId by remember { mutableStateOf(uiState.teachers.firstOrNull()?.id.orEmpty()) }
        val cls = uiState.classes.firstOrNull { it.id == selectedClassId }
        val teacher = uiState.teachers.firstOrNull { it.id == teacherId }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text("Add Period (${DayCode.safeFrom(selectedDay).label})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    OutlinedTextField(subject, { subject = it }, label = { Text("Subject *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(period, { period = it }, label = { Text("Period # (1–12)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(start, { start = it }, label = { Text("Start") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(end, { end = it }, label = { Text("End") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    if (uiState.teachers.isNotEmpty()) {
                        DropdownSelector("Teacher", teacher?.name ?: "TBD", listOf("" to "TBD") + uiState.teachers.map { it.id to it.name }, { teacherId = it }, Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(room, { room = it }, label = { Text("Room") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (cls != null && subject.isNotBlank()) {
                        vm.saveTimetableSlot(
                            TimetableSlot(
                                classId = cls.id,
                                className = cls.name,
                                section = cls.section,
                                dayOfWeek = selectedDay,
                                periodNumber = (period.toLongOrNull() ?: 1L).coerceIn(1L, 12L),
                                startTime = start.trim(),
                                endTime = end.trim(),
                                subject = subject.trim(),
                                teacherId = teacherId,
                                teacherName = teacher?.name.orEmpty(),
                                room = room.trim()
                            )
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
fun AnnouncementsAdminScreen(uiState: ErpUiData, vm: ErpViewModel) {
    var showEditor by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(onClick = { showEditor = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Publish announcement")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("School Announcements", "${uiState.announcements.size} published notice(s)") }
            if (uiState.announcements.isEmpty()) {
                item {
                    EmptyStateView("No announcements yet", "Publish notices for all students or specific classes.", "Publish Notice") { showEditor = true }
                }
            } else {
                items(uiState.announcements, key = { it.id }) { a ->
                    ErpCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                StatusBadge(
                                    text = a.priority,
                                    tone = when (a.priorityLevel) {
                                        AnnouncementPriority.URGENT -> BadgeTone.ERROR
                                        AnnouncementPriority.IMPORTANT -> BadgeTone.WARNING
                                        AnnouncementPriority.NORMAL -> BadgeTone.INFO
                                    }
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(a.publishDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    IconButton(onClick = { vm.deleteAnnouncement(a.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete notice", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            Text(a.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(a.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "Audience: ${if (a.targetType == "ALL") "All Students" else a.targetClassName} • Expires: ${a.expiryDate.ifBlank { "No expiry" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        var title by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var priority by remember { mutableStateOf(AnnouncementPriority.NORMAL.name) }
        var targetType by remember { mutableStateOf("ALL") }
        var targetClassId by remember { mutableStateOf(uiState.classes.firstOrNull()?.id.orEmpty()) }
        var expiry by remember { mutableStateOf("") }
        val cls = uiState.classes.firstOrNull { it.id == targetClassId }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text("Publish Announcement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(message, { message = it }, label = { Text("Message *") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    DropdownSelector("Priority", priority, AnnouncementPriority.entries.map { it.name to it.label }, { priority = it }, Modifier.fillMaxWidth())
                    DropdownSelector("Audience", if (targetType == "ALL") "All Students" else "Selected Class", listOf("ALL" to "All Students", "CLASS" to "Selected Class"), { targetType = it }, Modifier.fillMaxWidth())
                    if (targetType == "CLASS" && uiState.classes.isNotEmpty()) {
                        DropdownSelector("Target Class", cls?.displayName ?: "Select class", uiState.classes.map { it.id to it.displayName }, { targetClassId = it }, Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(expiry, { expiry = it }, label = { Text("Expiry Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && message.isNotBlank()) {
                        vm.saveAnnouncement(
                            Announcement(
                                title = title.trim(),
                                message = message.trim(),
                                publishDate = todayIso(),
                                expiryDate = expiry.trim(),
                                targetType = targetType,
                                targetClassId = if (targetType == "CLASS") targetClassId else "",
                                targetClassName = if (targetType == "CLASS") cls?.displayName.orEmpty() else "All Classes",
                                priority = priority,
                                authorName = uiState.account?.displayName ?: "Principal Office"
                            )
                        )
                        showEditor = false
                    }
                }) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Cancel") } }
        )
    }
}
