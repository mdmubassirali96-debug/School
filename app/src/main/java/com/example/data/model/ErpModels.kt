package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val DEFAULT_SCHOOL_ID = "edumanage-main"
const val SUPER_ADMIN_EMAIL = "mdmubassirali96@gmail.com"

enum class UserRole(val label: String) {
    SUPER_ADMIN("Super Admin"),
    SCHOOL_ADMIN("School Admin"),
    STUDENT("Student");

    val isAdminRole: Boolean get() = this == SUPER_ADMIN || this == SCHOOL_ADMIN

    companion object {
        fun safeFrom(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: STUDENT
    }
}

enum class RecordStatus(val label: String) {
    ACTIVE("Active"),
    INACTIVE("Inactive");
    companion object {
        fun safeFrom(raw: String?): RecordStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class AttendanceStatus(val label: String) {
    PRESENT("Present"),
    ABSENT("Absent"),
    LATE("Late");
    companion object {
        fun safeFrom(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: PRESENT
    }
}

enum class FeeFrequency(val label: String) {
    MONTHLY("Monthly"),
    QUARTERLY("Quarterly"),
    ANNUAL("Annual");
    companion object {
        fun safeFrom(raw: String?): FeeFrequency =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class FeeStatus(val label: String) {
    PAID("Paid"),
    PARTIAL("Partial"),
    PENDING("Pending");
    companion object {
        fun safeFrom(raw: String?): FeeStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentMethod(val label: String) {
    NONE("None"),
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    CHEQUE("Cheque"),
    OTHER("Other");
    companion object {
        fun safeFrom(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class SubmissionStatus(val label: String) {
    SUBMITTED("Submitted"),
    GRADED("Graded"),
    LATE("Late");
    companion object {
        fun safeFrom(raw: String?): SubmissionStatus =
            entries.firstOrNull { it.name == raw } ?: SUBMITTED
    }
}

enum class DayCode(val label: String, val short: String) {
    MON("Monday", "Mon"),
    TUE("Tuesday", "Tue"),
    WED("Wednesday", "Wed"),
    THU("Thursday", "Thu"),
    FRI("Friday", "Fri"),
    SAT("Saturday", "Sat");
    companion object {
        fun safeFrom(raw: String?): DayCode =
            entries.firstOrNull { it.name == raw } ?: MON
    }
}

enum class AnnouncementPriority(val label: String) {
    NORMAL("Normal"),
    IMPORTANT("Important"),
    URGENT("Urgent");
    companion object {
        fun safeFrom(raw: String?): AnnouncementPriority =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

fun todayIso(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun currentYearMonth(): String =
    SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

fun calculateGrade(percentage: Double): String = when {
    percentage >= 90.0 -> "A+"
    percentage >= 80.0 -> "A"
    percentage >= 70.0 -> "B+"
    percentage >= 60.0 -> "B"
    percentage >= 50.0 -> "C"
    percentage >= 35.0 -> "D"
    else -> "F"
}

fun formatCurrency(amount: Double): String =
    String.format(Locale.US, "$%,.2f", amount)

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val role: String = UserRole.STUDENT.name,
    val schoolId: String = DEFAULT_SCHOOL_ID,
    val linkedStudentId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val userRole: UserRole get() = UserRole.safeFrom(role)
}

@Keep
@IgnoreExtraProperties
data class AdminRegistry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.SCHOOL_ADMIN.name,
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val studentCode: String = "",
    val admissionNumber: String = "",
    val name: String = "",
    val dob: String = "",
    val gender: String = "OTHER",
    val classId: String = "",
    val className: String = "",
    val section: String = "A",
    val rollNumber: String = "",
    val parentName: String = "",
    val parentPhone: String = "",
    val parentEmail: String = "",
    val studentEmail: String = "",
    val authUid: String = "",
    val address: String = "",
    val admissionDate: String = "",
    val status: String = RecordStatus.ACTIVE.name,
    val photoUri: String = "",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val classLabel: String get() = "$className - $section"
}

@Keep
@IgnoreExtraProperties
data class Teacher(
    @DocumentId val id: String = "",
    val teacherCode: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val qualification: String = "",
    val subject: String = "",
    val assignedClassIds: List<String> = emptyList(),
    val status: String = RecordStatus.ACTIVE.name,
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SchoolClass(
    @DocumentId val id: String = "",
    val name: String = "",
    val section: String = "A",
    val classTeacherId: String = "",
    val classTeacherName: String = "",
    val subjects: List<String> = emptyList(),
    val room: String = "",
    val academicYear: String = "2026-27",
    val studentCount: Long = 0L,
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val displayName: String get() = "$name - $section"
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val authUid: String = "",
    val classId: String = "",
    val section: String = "A",
    val rollNumber: String = "",
    val date: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val remarks: String = "",
    val markedBy: String = "",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val attendanceStatus: AttendanceStatus get() = AttendanceStatus.safeFrom(status)
}

@Keep
@IgnoreExtraProperties
data class FeeStructure(
    @DocumentId val id: String = "",
    val classId: String = "",
    val className: String = "",
    val tuitionFee: Double = 0.0,
    val transportFee: Double = 0.0,
    val examFee: Double = 0.0,
    val miscFee: Double = 0.0,
    val frequency: String = FeeFrequency.QUARTERLY.name,
    val academicYear: String = "2026-27",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalFee: Double get() = tuitionFee + transportFee + examFee + miscFee
}

@Keep
@IgnoreExtraProperties
data class FeeRecord(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val authUid: String = "",
    val classId: String = "",
    val section: String = "A",
    val title: String = "",
    val frequency: String = FeeFrequency.QUARTERLY.name,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueDate: String = "",
    val status: String = FeeStatus.PENDING.name,
    val receiptNumber: String = "",
    val paymentMethod: String = PaymentMethod.NONE.name,
    val paymentDate: String = "",
    val auditLog: List<String> = emptyList(),
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val pendingAmount: Double get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
    val feeStatus: FeeStatus get() = FeeStatus.safeFrom(status)
}

@Keep
@IgnoreExtraProperties
data class Homework(
    @DocumentId val id: String = "",
    val classId: String = "",
    val className: String = "",
    val section: String = "A",
    val subject: String = "",
    val title: String = "",
    val description: String = "",
    val dueDate: String = "",
    val attachmentName: String = "",
    val assignedBy: String = "",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Submission(
    @DocumentId val id: String = "",
    val homeworkId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val authUid: String = "",
    val classId: String = "",
    val section: String = "A",
    val answerText: String = "",
    val attachmentName: String = "",
    val status: String = SubmissionStatus.SUBMITTED.name,
    val feedback: String = "",
    val submittedDate: String = "",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Exam(
    @DocumentId val id: String = "",
    val name: String = "",
    val classId: String = "",
    val className: String = "",
    val section: String = "A",
    val subject: String = "",
    val examDate: String = "",
    val maxMarks: Double = 100.0,
    val passingMarks: Double = 35.0,
    val term: String = "Term 1",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExamResult(
    @DocumentId val id: String = "",
    val examId: String = "",
    val examName: String = "",
    val subject: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val authUid: String = "",
    val classId: String = "",
    val section: String = "A",
    val marksObtained: Double = 0.0,
    val maxMarks: Double = 100.0,
    val passingMarks: Double = 35.0,
    val percentage: Double = 0.0,
    val grade: String = "F",
    val passed: Boolean = false,
    val remarks: String = "",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TimetableSlot(
    @DocumentId val id: String = "",
    val classId: String = "",
    val className: String = "",
    val section: String = "A",
    val dayOfWeek: String = DayCode.MON.name,
    val periodNumber: Long = 1L,
    val startTime: String = "08:30",
    val endTime: String = "09:15",
    val subject: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val room: String = "",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val publishDate: String = "",
    val expiryDate: String = "",
    val targetType: String = "ALL",
    val targetClassId: String = "",
    val targetClassName: String = "",
    val priority: String = AnnouncementPriority.NORMAL.name,
    val authorName: String = "",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val priorityLevel: AnnouncementPriority get() = AnnouncementPriority.safeFrom(priority)
}
