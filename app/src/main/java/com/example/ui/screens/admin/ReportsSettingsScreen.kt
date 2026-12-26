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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.export.CsvAndPrintHelper
import com.example.data.model.AttendanceStatus
import com.example.data.model.FeeStatus
import com.example.data.model.formatCurrency
import com.example.ui.components.BadgeTone
import com.example.ui.components.ErpCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.viewmodel.ErpUiData
import com.example.viewmodel.ErpViewModel
import java.util.Locale

@Composable
fun ReportsScreen(uiState: ErpUiData, vm: ErpViewModel) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { SectionHeader("Reports & Analytics", "Live Firestore summaries with CSV export") }

        item {
            ErpCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Student & Class Report", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    ProfileLine("Total Enrolled Students", uiState.stats.totalStudents.toString())
                    ProfileLine("Active Students", uiState.stats.activeStudents.toString())
                    ProfileLine("Active Classes", uiState.stats.totalClasses.toString())
                    uiState.classes.forEach { cls ->
                        val cnt = uiState.students.count { it.classId == cls.id }
                        ProfileLine("  • ${cls.displayName}", "$cnt students")
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            val header = "StudentID,AdmissionNumber,Name,Class,Section,Roll,ParentName,ParentPhone,Status"
                            val rows = uiState.students.joinToString("\n") {
                                listOf(it.studentCode, it.admissionNumber, it.name, it.className, it.section, it.rollNumber, it.parentName, it.parentPhone, it.status)
                                    .joinToString(",") { v -> CsvAndPrintHelper.escapeCsv(v) }
                            }
                            CsvAndPrintHelper.shareCsv(context, "Students_Report.csv", "$header\n$rows")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Students CSV")
                    }
                }
            }
        }

        item {
            ErpCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Attendance Summary Report", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    val total = uiState.attendance.size
                    val present = uiState.attendance.count { it.status == AttendanceStatus.PRESENT.name }
                    val late = uiState.attendance.count { it.status == AttendanceStatus.LATE.name }
                    val absent = uiState.attendance.count { it.status == AttendanceStatus.ABSENT.name }
                    val pct = if (total > 0) ((present + late).toDouble() / total) * 100.0 else 0.0
                    ProfileLine("Total Entries Logged", total.toString())
                    ProfileLine("Present / Late / Absent", "$present / $late / $absent")
                    ProfileLine("Overall Attendance %", String.format(Locale.US, "%.1f%%", pct))
                    OutlinedButton(
                        onClick = {
                            val header = "Date,Student,Class,Section,Roll,Status,Remarks"
                            val rows = uiState.attendance.joinToString("\n") {
                                listOf(it.date, it.studentName, it.classId, it.section, it.rollNumber, it.status, it.remarks)
                                    .joinToString(",") { v -> CsvAndPrintHelper.escapeCsv(v) }
                            }
                            CsvAndPrintHelper.shareCsv(context, "Attendance_Report.csv", "$header\n$rows")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Attendance CSV")
                    }
                }
            }
        }

        item {
            ErpCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Fee Collection & Pending Dues", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    ProfileLine("Total Billed", formatCurrency(uiState.stats.totalFeesBilled))
                    ProfileLine("Total Collected", formatCurrency(uiState.stats.totalFeesCollected))
                    ProfileLine("Pending Dues", formatCurrency(uiState.stats.totalFeesPending))
                    ProfileLine("Pending Invoices", uiState.fees.count { it.status != FeeStatus.PAID.name }.toString())
                    OutlinedButton(
                        onClick = {
                            val header = "Student,Title,Frequency,Total,Paid,Pending,Status,ReceiptNumber,Method,PaymentDate"
                            val rows = uiState.fees.joinToString("\n") {
                                listOf(it.studentName, it.title, it.frequency, it.totalAmount.toString(), it.paidAmount.toString(), it.pendingAmount.toString(), it.status, it.receiptNumber, it.paymentMethod, it.paymentDate)
                                    .joinToString(",") { v -> CsvAndPrintHelper.escapeCsv(v) }
                            }
                            CsvAndPrintHelper.shareCsv(context, "Fee_Collection_Report.csv", "$header\n$rows")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Fees CSV")
                    }
                }
            }
        }

        item {
            ErpCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Exam Performance Report", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    val avg = if (uiState.results.isNotEmpty()) uiState.results.map { it.percentage }.average() else 0.0
                    val passCount = uiState.results.count { it.passed }
                    ProfileLine("Results Published", uiState.results.size.toString())
                    ProfileLine("Pass Rate", if (uiState.results.isNotEmpty()) "${((passCount.toDouble() / uiState.results.size) * 100).toInt()}%" else "—")
                    ProfileLine("School Average", String.format(Locale.US, "%.1f%%", avg))
                    OutlinedButton(
                        onClick = {
                            val header = "Exam,Subject,Student,Marks,MaxMarks,Percentage,Grade,Passed"
                            val rows = uiState.results.joinToString("\n") {
                                listOf(it.examName, it.subject, it.studentName, it.marksObtained.toString(), it.maxMarks.toString(), String.format(Locale.US, "%.1f", it.percentage), it.grade, it.passed.toString())
                                    .joinToString(",") { v -> CsvAndPrintHelper.escapeCsv(v) }
                            }
                            CsvAndPrintHelper.shareCsv(context, "Exam_Results_Report.csv", "$header\n$rows")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Results CSV")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun SettingsScreen(uiState: ErpUiData, vm: ErpViewModel, onSignOut: () -> Unit) {
    var showGrantAdmin by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { SectionHeader("Settings & Security", "School configuration & role governance") }

        item {
            ErpCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Active Session", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    ProfileLine("Display Name", uiState.account?.displayName.orEmpty())
                    ProfileLine("Email", uiState.account?.email.orEmpty())
                    ProfileLine("Role", uiState.account?.userRole?.label.orEmpty())
                    ProfileLine("Firebase Auth UID", uiState.account?.userId.orEmpty().take(16) + "…")
                    ProfileLine("School ID", uiState.account?.schoolId.orEmpty())
                }
            }
        }

        if (uiState.isSuperAdmin) {
            item {
                ErpCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("Provisioned School Admins", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            StatusBadge("Super Admin Only", BadgeTone.WARNING)
                        }
                        Text(
                            text = "Grant School Admin access strictly by verified Firebase Auth UID. Public users can never self-assign admin roles.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { showGrantAdmin = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text("Grant School Admin Role")
                        }
                        uiState.admins.forEach { admin ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(admin.displayName.ifBlank { admin.email }, style = MaterialTheme.typography.titleSmall)
                                    Text("${admin.email} • ${admin.role}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { vm.revokeAdmin(admin.userId) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Revoke admin", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            ErpCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Backend & Security Audit Info", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    ProfileLine("Auth Provider", "Google Sign-In (Credential Manager)")
                    ProfileLine("Database", "Cloud Firestore (Enterprise)")
                    ProfileLine("Rules Enforcement", "Zero-Trust RBAC + Schema Bounds")
                    Text(
                        text = "Note: Email/Password auth and Firebase Storage uploads require manual enablement in the Firebase Console; student photos currently use the zero-permission Android Photo Picker locally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showGrantAdmin) {
        var uid by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGrantAdmin = false },
            title = { Text("Grant School Admin Access") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(uid, { uid = it }, label = { Text("Firebase Auth UID *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(email, { email = it }, label = { Text("Email Address *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(name, { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (uid.isNotBlank() && email.contains("@")) {
                        vm.grantAdmin(uid.trim(), email.trim(), name.trim())
                        showGrantAdmin = false
                    }
                }) { Text("Grant Role") }
            },
            dismissButton = { TextButton(onClick = { showGrantAdmin = false }) { Text("Cancel") } }
        )
    }
}
