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
import androidx.compose.material.icons.filled.Payments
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
import com.example.data.model.FeeFrequency
import com.example.data.model.FeeRecord
import com.example.data.model.FeeStatus
import com.example.data.model.FeeStructure
import com.example.data.model.PaymentMethod
import com.example.data.model.formatCurrency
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

@Composable
fun FeesScreen(uiState: ErpUiData, vm: ErpViewModel) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf("LEDGER") } // LEDGER | STRUCTURES
    var statusFilter by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }

    var showCreateFee by remember { mutableStateOf(false) }
    var showCreateStructure by remember { mutableStateOf(false) }
    var payingFee by remember { mutableStateOf<FeeRecord?>(null) }

    val filteredFees = remember(uiState.fees, statusFilter, search) {
        val q = search.trim().lowercase()
        uiState.fees.filter { f ->
            (statusFilter == "ALL" || f.status == statusFilter) &&
                (q.isEmpty() || f.studentName.lowercase().contains(q) || f.title.lowercase().contains(q) || f.receiptNumber.lowercase().contains(q))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (tab == "LEDGER") showCreateFee = true else showCreateStructure = true }
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add fee record or structure")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Fees Management",
                    subtitle = "Manual offline ledger • Collected ${formatCurrency(uiState.stats.totalFeesCollected)}"
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == "LEDGER", onClick = { tab = "LEDGER" }, label = { Text("Student Fees") })
                    FilterChip(selected = tab == "STRUCTURES", onClick = { tab = "STRUCTURES" }, label = { Text("Fee Structures") })
                }
            }

            if (tab == "LEDGER") {
                item {
                    SearchField(search, { search = it }, "Search student, invoice, or receipt #…")
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("ALL", "PENDING", "PARTIAL", "PAID").forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text(st) }
                            )
                        }
                    }
                }
                if (filteredFees.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = "No fee records",
                            message = "Tap + to assign a fee invoice to a student.",
                            actionLabel = if (uiState.students.isNotEmpty()) "Create Invoice" else null,
                            onAction = { showCreateFee = true }
                        )
                    }
                } else {
                    items(filteredFees, key = { it.id }) { fee ->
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
                                        Text(fee.studentName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                        Text("${fee.title} • ${fee.frequency}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusBadge(
                                        text = fee.status,
                                        tone = when (fee.feeStatus) {
                                            FeeStatus.PAID -> BadgeTone.SUCCESS
                                            FeeStatus.PARTIAL -> BadgeTone.WARNING
                                            FeeStatus.PENDING -> BadgeTone.ERROR
                                        }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatCurrency(fee.totalAmount), style = MaterialTheme.typography.titleSmall)
                                    }
                                    Column {
                                        Text("Paid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatCurrency(fee.paidAmount), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Column {
                                        Text("Pending", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatCurrency(fee.pendingAmount), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                if (fee.auditLog.isNotEmpty()) {
                                    Text(
                                        text = "Latest: ${fee.auditLog.last()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Due: ${fee.dueDate.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (fee.pendingAmount > 0.0) {
                                            OutlinedButton(onClick = { payingFee = fee }) {
                                                Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                                                Text("Record Pay")
                                            }
                                        }
                                        IconButton(onClick = { CsvAndPrintHelper.printFeeReceipt(context, fee) }) {
                                            Icon(Icons.Filled.Print, contentDescription = "Print receipt", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (uiState.feeStructures.isEmpty()) {
                    item {
                        EmptyStateView("No fee structures", "Tap + to configure class-wise tuition, transport, and exam fees.")
                    }
                } else {
                    items(uiState.feeStructures, key = { it.id }) { st ->
                        ErpCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(st.className, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    StatusBadge(st.frequency, BadgeTone.INFO)
                                }
                                ProfileLine("Tuition", formatCurrency(st.tuitionFee))
                                ProfileLine("Transport", formatCurrency(st.transportFee))
                                ProfileLine("Exam Fee", formatCurrency(st.examFee))
                                ProfileLine("Misc", formatCurrency(st.miscFee))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                ProfileLine("Total Package", formatCurrency(st.totalFee))
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showCreateFee) {
        var studentId by remember { mutableStateOf(uiState.students.firstOrNull()?.id.orEmpty()) }
        var title by remember { mutableStateOf("Tuition & Academic Fee") }
        var freq by remember { mutableStateOf(FeeFrequency.QUARTERLY.name) }
        var totalRaw by remember { mutableStateOf("1200") }
        var dueDate by remember { mutableStateOf(todayIso()) }
        var error by remember { mutableStateOf<String?>(null) }

        val stu = uiState.students.firstOrNull { it.id == studentId }
        AlertDialog(
            onDismissRequest = { showCreateFee = false },
            title = { Text("Add Student Fee Record") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (uiState.students.isNotEmpty()) {
                        DropdownSelector(
                            label = "Student *",
                            selectedText = stu?.let { "${it.name} (${it.classLabel})" } ?: "Select student",
                            options = uiState.students.map { it.id to "${it.name} (${it.classLabel})" },
                            onSelected = { studentId = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(title, { title = it }, label = { Text("Fee Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    DropdownSelector("Frequency", freq, FeeFrequency.entries.map { it.name to it.label }, { freq = it }, Modifier.fillMaxWidth())
                    OutlinedTextField(totalRaw, { totalRaw = it }, label = { Text("Total Amount ($) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(dueDate, { dueDate = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = totalRaw.toDoubleOrNull() ?: 0.0
                    if (stu == null || title.isBlank() || amt <= 0.0) {
                        error = "Select a student, enter title, and amount > 0."
                    } else {
                        vm.createFeeRecord(
                            FeeRecord(
                                studentId = stu.id,
                                studentName = stu.name,
                                authUid = stu.authUid,
                                classId = stu.classId,
                                section = stu.section,
                                title = title.trim(),
                                frequency = freq,
                                totalAmount = amt,
                                paidAmount = 0.0,
                                dueDate = dueDate.trim(),
                                status = FeeStatus.PENDING.name,
                                paymentMethod = PaymentMethod.NONE.name
                            )
                        )
                        showCreateFee = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateFee = false }) { Text("Cancel") } }
        )
    }

    if (showCreateStructure) {
        var classId by remember { mutableStateOf(uiState.classes.firstOrNull()?.id.orEmpty()) }
        var tuition by remember { mutableStateOf("1200") }
        var transport by remember { mutableStateOf("200") }
        var exam by remember { mutableStateOf("100") }
        var misc by remember { mutableStateOf("50") }
        var freq by remember { mutableStateOf(FeeFrequency.QUARTERLY.name) }
        val cls = uiState.classes.firstOrNull { it.id == classId }

        AlertDialog(
            onDismissRequest = { showCreateStructure = false },
            title = { Text("Class Fee Structure") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    if (uiState.classes.isNotEmpty()) {
                        DropdownSelector(
                            label = "Class *",
                            selectedText = cls?.displayName ?: "Select class",
                            options = uiState.classes.map { it.id to it.displayName },
                            onSelected = { classId = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(tuition, { tuition = it }, label = { Text("Tuition Fee ($)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(transport, { transport = it }, label = { Text("Transport Fee ($)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(exam, { exam = it }, label = { Text("Exam Fee ($)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(misc, { misc = it }, label = { Text("Misc Fee ($)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    DropdownSelector("Frequency", freq, FeeFrequency.entries.map { it.name to it.label }, { freq = it }, Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (cls != null) {
                        vm.saveFeeStructure(
                            FeeStructure(
                                classId = cls.id,
                                className = cls.displayName,
                                tuitionFee = tuition.toDoubleOrNull() ?: 0.0,
                                transportFee = transport.toDoubleOrNull() ?: 0.0,
                                examFee = exam.toDoubleOrNull() ?: 0.0,
                                miscFee = misc.toDoubleOrNull() ?: 0.0,
                                frequency = freq
                            )
                        )
                        showCreateStructure = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreateStructure = false }) { Text("Cancel") } }
        )
    }

    payingFee?.let { fee ->
        var amountRaw by remember { mutableStateOf(fee.pendingAmount.toInt().toString()) }
        var method by remember { mutableStateOf(PaymentMethod.CASH.name) }
        var receipt by remember { mutableStateOf("RCP-${(10000..99999).random()}") }
        var date by remember { mutableStateOf(todayIso()) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { payingFee = null },
            title = { Text("Record Offline Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${fee.studentName} • Pending: ${formatCurrency(fee.pendingAmount)}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(amountRaw, { amountRaw = it }, label = { Text("Payment Amount ($)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    DropdownSelector(
                        label = "Payment Method",
                        selectedText = PaymentMethod.safeFrom(method).label,
                        options = PaymentMethod.entries.filter { it != PaymentMethod.NONE }.map { it.name to it.label },
                        onSelected = { method = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(receipt, { receipt = it }, label = { Text("Receipt Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(date, { date = it }, label = { Text("Payment Date") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountRaw.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0 || amt > fee.pendingAmount + 0.001) {
                        error = "Enter an amount between 0.01 and ${formatCurrency(fee.pendingAmount)}."
                    } else {
                        vm.recordPayment(fee, amt, PaymentMethod.safeFrom(method), receipt, date)
                        payingFee = null
                    }
                }) { Text("Confirm Payment") }
            },
            dismissButton = { TextButton(onClick = { payingFee = null }) { Text("Cancel") } }
        )
    }
}
