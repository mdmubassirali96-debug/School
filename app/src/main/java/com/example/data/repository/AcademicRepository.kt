package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementPriority
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.DEFAULT_SCHOOL_ID
import com.example.data.model.DayCode
import com.example.data.model.Exam
import com.example.data.model.ExamResult
import com.example.data.model.FeeFrequency
import com.example.data.model.FeeRecord
import com.example.data.model.FeeStatus
import com.example.data.model.FeeStructure
import com.example.data.model.Homework
import com.example.data.model.PaymentMethod
import com.example.data.model.Student
import com.example.data.model.Submission
import com.example.data.model.SubmissionStatus
import com.example.data.model.TimetableSlot
import com.example.data.model.calculateGrade
import com.example.data.model.todayIso
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AcademicRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logStreamErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- Attendance ---
    fun observeAttendance(uid: String, isAdmin: Boolean): Flow<List<AttendanceRecord>> {
        val query = if (isAdmin) {
            db.collection("attendance").whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
        } else {
            db.collection("attendance").whereEqualTo("authUid", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<AttendanceRecord> { it.date }.thenBy { it.rollNumber })
            }
            .logStreamErrors(OperationType.LIST, "attendance", uid)
    }

    suspend fun saveAttendanceBatch(
        date: String,
        entries: List<Pair<Student, AttendanceStatus>>,
        remarksByStudentId: Map<String, String> = emptyMap(),
        existingIds: Set<String> = emptySet()
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(date.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Date must be YYYY-MM-DD format." }
            require(entries.isNotEmpty()) { "No students selected for attendance." }

            val batch = db.batch()
            entries.forEach { (student, status) ->
                // Deterministic doc ID prevents duplicates for the same student + date
                val docId = "${student.id}_$date"
                val ref = db.collection("attendance").document(docId)
                val remarks = remarksByStudentId[student.id].orEmpty().take(240)
                if (existingIds.contains(docId)) {
                    batch.update(
                        ref,
                        mapOf(
                            "status" to status.name,
                            "remarks" to remarks,
                            "markedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        ref,
                        mapOf(
                            "studentId" to student.id,
                            "studentName" to student.name.take(120),
                            "authUid" to student.authUid.take(128),
                            "classId" to student.classId,
                            "section" to student.section.take(20),
                            "rollNumber" to student.rollNumber.take(30),
                            "date" to date,
                            "status" to status.name,
                            "remarks" to remarks,
                            "markedBy" to uid,
                            "schoolId" to DEFAULT_SCHOOL_ID,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "attendance")
            Result.failure(e)
        }
    }

    // --- Fee Structures & Fees Ledger ---
    fun observeFeeStructures(uid: String): Flow<List<FeeStructure>> =
        db.collection("fee_structures")
            .whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
            .snapshots()
            .map { it.toObjects(FeeStructure::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logStreamErrors(OperationType.LIST, "fee_structures", uid)

    suspend fun saveFeeStructure(structure: FeeStructure): Result<Unit> {
        val docId = structure.id.ifBlank { "fstr_${UUID.randomUUID().toString().take(10)}" }
        val path = "fee_structures/$docId"
        return try {
            requireUserId()
            require(structure.classId.isNotBlank()) { "Please select a class." }
            require(structure.tuitionFee >= 0.0) { "Tuition fee cannot be negative." }
            db.collection("fee_structures").document(docId).set(
                mapOf(
                    "classId" to structure.classId,
                    "className" to structure.className.take(80),
                    "tuitionFee" to structure.tuitionFee,
                    "transportFee" to structure.transportFee.coerceAtLeast(0.0),
                    "examFee" to structure.examFee.coerceAtLeast(0.0),
                    "miscFee" to structure.miscFee.coerceAtLeast(0.0),
                    "frequency" to FeeFrequency.safeFrom(structure.frequency).name,
                    "academicYear" to structure.academicYear.ifBlank { "2026-27" }.take(30),
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeFees(uid: String, isAdmin: Boolean): Flow<List<FeeRecord>> {
        val query = if (isAdmin) {
            db.collection("fees").whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
        } else {
            db.collection("fees").whereEqualTo("authUid", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(FeeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ it.status == FeeStatus.PAID.name }, { it.dueDate }, { it.studentName }))
            }
            .logStreamErrors(OperationType.LIST, "fees", uid)
    }

    suspend fun createFeeRecord(fee: FeeRecord): Result<Unit> {
        val docId = "fee_${UUID.randomUUID().toString().take(12)}"
        val path = "fees/$docId"
        return try {
            requireUserId()
            require(fee.studentId.isNotBlank()) { "Please select a student." }
            require(fee.title.isNotBlank()) { "Fee title is required." }
            require(fee.totalAmount > 0.0) { "Total amount must be greater than 0." }
            val safePaid = fee.paidAmount.coerceIn(0.0, fee.totalAmount)
            val status = when {
                safePaid >= fee.totalAmount -> FeeStatus.PAID.name
                safePaid > 0.0 -> FeeStatus.PARTIAL.name
                else -> FeeStatus.PENDING.name
            }
            val audit = if (safePaid > 0.0) {
                listOf("${todayIso()} | $${safePaid.toInt()} | ${fee.paymentMethod} | ${fee.receiptNumber.ifBlank { "RCP-${(1000..9999).random()}" }}")
            } else {
                emptyList()
            }
            db.collection("fees").document(docId).set(
                mapOf(
                    "studentId" to fee.studentId,
                    "studentName" to fee.studentName.take(120),
                    "authUid" to fee.authUid.take(128),
                    "classId" to fee.classId,
                    "section" to fee.section.take(20),
                    "title" to fee.title.trim().take(120),
                    "frequency" to FeeFrequency.safeFrom(fee.frequency).name,
                    "totalAmount" to fee.totalAmount,
                    "paidAmount" to safePaid,
                    "dueDate" to fee.dueDate.ifBlank { todayIso() }.take(30),
                    "status" to status,
                    "receiptNumber" to fee.receiptNumber.take(60),
                    "paymentMethod" to PaymentMethod.safeFrom(fee.paymentMethod).name,
                    "paymentDate" to if (safePaid > 0.0) todayIso() else "",
                    "auditLog" to audit,
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordOfflinePayment(
        fee: FeeRecord,
        paymentAmount: Double,
        method: PaymentMethod,
        receiptNumber: String,
        paymentDate: String
    ): Result<Unit> {
        val path = "fees/${fee.id}"
        return try {
            requireUserId()
            require(paymentAmount > 0.0) { "Payment amount must be greater than 0." }
            require(paymentAmount <= fee.pendingAmount + 0.001) {
                "Payment exceeds pending balance ($${String.format(java.util.Locale.US, "%.2f", fee.pendingAmount)})."
            }
            val cleanReceipt = receiptNumber.trim().ifBlank { "RCP-${(10000..99999).random()}" }.take(60)
            require(fee.auditLog.none { it.contains(cleanReceipt) }) {
                "Duplicate receipt number detected. Use a unique receipt number."
            }
            val newPaid = (fee.paidAmount + paymentAmount).coerceAtMost(fee.totalAmount)
            val newStatus = if (newPaid >= fee.totalAmount - 0.001) FeeStatus.PAID.name else FeeStatus.PARTIAL.name
            val date = paymentDate.ifBlank { todayIso() }.take(30)
            val newAudit = (fee.auditLog + "$date | $${String.format(java.util.Locale.US, "%.2f", paymentAmount)} | ${method.name} | $cleanReceipt").takeLast(30)

            db.collection("fees").document(fee.id).update(
                mapOf(
                    "paidAmount" to newPaid,
                    "status" to newStatus,
                    "receiptNumber" to cleanReceipt,
                    "paymentMethod" to method.name,
                    "paymentDate" to date,
                    "auditLog" to newAudit,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Homework & Submissions ---
    fun observeHomework(uid: String): Flow<List<Homework>> =
        db.collection("homework")
            .whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
            .snapshots()
            .map { snap ->
                snap.toObjects(Homework::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.dueDate }
            }
            .logStreamErrors(OperationType.LIST, "homework", uid)

    suspend fun saveHomework(hw: Homework): Result<Unit> {
        val docId = hw.id.ifBlank { "hw_${UUID.randomUUID().toString().take(10)}" }
        val path = "homework/$docId"
        return try {
            requireUserId()
            require(hw.classId.isNotBlank()) { "Please select a class." }
            require(hw.subject.isNotBlank()) { "Subject is required." }
            require(hw.title.isNotBlank()) { "Homework title is required." }
            require(hw.dueDate.length >= 8) { "Due date is required (YYYY-MM-DD)." }
            db.collection("homework").document(docId).set(
                mapOf(
                    "classId" to hw.classId,
                    "className" to hw.className.take(80),
                    "section" to hw.section.take(20),
                    "subject" to hw.subject.trim().take(80),
                    "title" to hw.title.trim().take(140),
                    "description" to hw.description.trim().take(1500),
                    "dueDate" to hw.dueDate.trim().take(30),
                    "attachmentName" to hw.attachmentName.trim().take(200),
                    "assignedBy" to hw.assignedBy.trim().take(120),
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHomework(hwId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("homework").document(hwId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "homework/$hwId")
            Result.failure(e)
        }

    fun observeSubmissions(uid: String, isAdmin: Boolean): Flow<List<Submission>> {
        val query = if (isAdmin) {
            db.collection("submissions").whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
        } else {
            db.collection("submissions").whereEqualTo("authUid", uid)
        }
        return query.snapshots()
            .map { it.toObjects(Submission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logStreamErrors(OperationType.LIST, "submissions", uid)
    }

    suspend fun submitHomework(
        homework: Homework,
        student: Student,
        answerText: String,
        attachmentName: String,
        existingSubmissionId: String? = null
    ): Result<Unit> {
        val docId = existingSubmissionId?.takeIf { it.isNotBlank() } ?: "${homework.id}_${student.id}"
        val path = "submissions/$docId"
        return try {
            val uid = requireUserId()
            require(answerText.isNotBlank() && answerText.length <= 2000) { "Answer text is required (max 2000 chars)." }
            val ref = db.collection("submissions").document(docId)
            if (existingSubmissionId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "homeworkId" to homework.id,
                        "studentId" to student.id,
                        "studentName" to student.name.take(120),
                        "authUid" to uid,
                        "classId" to student.classId,
                        "section" to student.section.take(20),
                        "answerText" to answerText.trim().take(2000),
                        "attachmentName" to attachmentName.trim().take(200),
                        "status" to SubmissionStatus.SUBMITTED.name,
                        "feedback" to "",
                        "submittedDate" to todayIso(),
                        "schoolId" to DEFAULT_SCHOOL_ID,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "answerText" to answerText.trim().take(2000),
                        "attachmentName" to attachmentName.trim().take(200),
                        "submittedDate" to todayIso(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun gradeSubmission(submissionId: String, feedback: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("submissions").document(submissionId).update(
                mapOf(
                    "status" to SubmissionStatus.GRADED.name,
                    "feedback" to feedback.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "submissions/$submissionId")
            Result.failure(e)
        }

    // --- Exams & Results ---
    fun observeExams(uid: String): Flow<List<Exam>> =
        db.collection("exams")
            .whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
            .snapshots()
            .map { snap ->
                snap.toObjects(Exam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.examDate }
            }
            .logStreamErrors(OperationType.LIST, "exams", uid)

    suspend fun saveExam(exam: Exam): Result<Unit> {
        val docId = exam.id.ifBlank { "ex_${UUID.randomUUID().toString().take(10)}" }
        val path = "exams/$docId"
        return try {
            requireUserId()
            require(exam.name.isNotBlank()) { "Exam name is required." }
            require(exam.classId.isNotBlank()) { "Please select a class." }
            require(exam.subject.isNotBlank()) { "Subject is required." }
            require(exam.maxMarks in 1.0..1000.0) { "Max marks must be between 1 and 1000." }
            require(exam.passingMarks in 0.0..exam.maxMarks) { "Passing marks cannot exceed max marks." }
            db.collection("exams").document(docId).set(
                mapOf(
                    "name" to exam.name.trim().take(120),
                    "classId" to exam.classId,
                    "className" to exam.className.take(80),
                    "section" to exam.section.take(20),
                    "subject" to exam.subject.trim().take(80),
                    "examDate" to exam.examDate.ifBlank { todayIso() }.take(30),
                    "maxMarks" to exam.maxMarks,
                    "passingMarks" to exam.passingMarks,
                    "term" to exam.term.ifBlank { "Term 1" }.take(60),
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeResults(uid: String, isAdmin: Boolean): Flow<List<ExamResult>> {
        val query = if (isAdmin) {
            db.collection("results").whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
        } else {
            db.collection("results").whereEqualTo("authUid", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(ExamResult::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ it.examName }, { it.studentName }))
            }
            .logStreamErrors(OperationType.LIST, "results", uid)
    }

    suspend fun saveExamResult(
        exam: Exam,
        student: Student,
        marksObtained: Double,
        remarks: String,
        isUpdate: Boolean
    ): Result<Unit> {
        val docId = "${exam.id}_${student.id}"
        val path = "results/$docId"
        return try {
            requireUserId()
            require(marksObtained in 0.0..exam.maxMarks) {
                "Marks must be between 0 and ${exam.maxMarks.toInt()}."
            }
            val pct = ((marksObtained / exam.maxMarks) * 100.0).coerceIn(0.0, 100.0)
            val grade = calculateGrade(pct)
            val passed = marksObtained >= exam.passingMarks
            val ref = db.collection("results").document(docId)
            if (isUpdate) {
                ref.update(
                    mapOf(
                        "marksObtained" to marksObtained,
                        "percentage" to pct,
                        "grade" to grade,
                        "passed" to passed,
                        "remarks" to remarks.trim().take(240),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "examId" to exam.id,
                        "examName" to exam.name.take(120),
                        "subject" to exam.subject.take(80),
                        "studentId" to student.id,
                        "studentName" to student.name.take(120),
                        "authUid" to student.authUid.take(128),
                        "classId" to student.classId,
                        "section" to student.section.take(20),
                        "marksObtained" to marksObtained,
                        "maxMarks" to exam.maxMarks,
                        "passingMarks" to exam.passingMarks,
                        "percentage" to pct,
                        "grade" to grade,
                        "passed" to passed,
                        "remarks" to remarks.trim().take(240),
                        "schoolId" to DEFAULT_SCHOOL_ID,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isUpdate) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Timetable ---
    fun observeTimetable(uid: String): Flow<List<TimetableSlot>> =
        db.collection("timetables")
            .whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
            .snapshots()
            .map { snap ->
                snap.toObjects(TimetableSlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ DayCode.safeFrom(it.dayOfWeek).ordinal }, { it.periodNumber }))
            }
            .logStreamErrors(OperationType.LIST, "timetables", uid)

    suspend fun saveTimetableSlot(slot: TimetableSlot): Result<Unit> {
        val docId = slot.id.ifBlank { "tt_${UUID.randomUUID().toString().take(10)}" }
        val path = "timetables/$docId"
        return try {
            requireUserId()
            require(slot.classId.isNotBlank()) { "Please select a class." }
            require(slot.subject.isNotBlank()) { "Subject is required." }
            require(slot.periodNumber in 1L..12L) { "Period must be between 1 and 12." }
            db.collection("timetables").document(docId).set(
                mapOf(
                    "classId" to slot.classId,
                    "className" to slot.className.take(80),
                    "section" to slot.section.take(20),
                    "dayOfWeek" to DayCode.safeFrom(slot.dayOfWeek).name,
                    "periodNumber" to slot.periodNumber,
                    "startTime" to slot.startTime.trim().take(10),
                    "endTime" to slot.endTime.trim().take(10),
                    "subject" to slot.subject.trim().take(80),
                    "teacherId" to slot.teacherId.take(128),
                    "teacherName" to slot.teacherName.trim().take(120),
                    "room" to slot.room.trim().take(40),
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTimetableSlot(slotId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("timetables").document(slotId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "timetables/$slotId")
            Result.failure(e)
        }

    // --- Announcements ---
    fun observeAnnouncements(uid: String): Flow<List<Announcement>> =
        db.collection("announcements")
            .whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
            .snapshots()
            .map { snap ->
                snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.publishDate }
            }
            .logStreamErrors(OperationType.LIST, "announcements", uid)

    suspend fun saveAnnouncement(notice: Announcement): Result<Unit> {
        val docId = notice.id.ifBlank { "ann_${UUID.randomUUID().toString().take(10)}" }
        val path = "announcements/$docId"
        return try {
            requireUserId()
            require(notice.title.isNotBlank() && notice.title.length <= 140) { "Announcement title is required." }
            require(notice.message.isNotBlank() && notice.message.length <= 2000) { "Announcement message is required." }
            db.collection("announcements").document(docId).set(
                mapOf(
                    "title" to notice.title.trim().take(140),
                    "message" to notice.message.trim().take(2000),
                    "publishDate" to notice.publishDate.ifBlank { todayIso() }.take(30),
                    "expiryDate" to notice.expiryDate.trim().take(30),
                    "targetType" to if (notice.targetType == "CLASS") "CLASS" else "ALL",
                    "targetClassId" to notice.targetClassId.take(128),
                    "targetClassName" to notice.targetClassName.trim().take(80),
                    "priority" to AnnouncementPriority.safeFrom(notice.priority).name,
                    "authorName" to notice.authorName.ifBlank { "Admin Office" }.take(120),
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(id: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("announcements").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "announcements/$id")
            Result.failure(e)
        }
}
