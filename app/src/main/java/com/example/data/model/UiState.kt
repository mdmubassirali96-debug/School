package com.example.data.model

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PortalMode(val label: String) {
    ADMIN("Admin Portal"),
    STUDENT("Student Portal")
}

enum class AdminRoute(val label: String, val shortLabel: String) {
    DASHBOARD("Dashboard", "Home"),
    STUDENTS("Students", "Students"),
    TEACHERS("Teachers", "Teachers"),
    CLASSES("Classes & Sections", "Classes"),
    ATTENDANCE("Attendance", "Attend."),
    FEES("Fees Management", "Fees"),
    EXAMS("Exams & Results", "Exams"),
    HOMEWORK("Homework", "Homework"),
    TIMETABLE("Timetable", "Schedule"),
    ANNOUNCEMENTS("Announcements", "Notices"),
    REPORTS("Reports", "Reports"),
    SETTINGS("Settings", "Settings")
}

enum class StudentRoute(val label: String, val shortLabel: String) {
    DASHBOARD("Dashboard", "Home"),
    PROFILE("My Profile", "Profile"),
    ATTENDANCE("My Attendance", "Attend."),
    FEES("My Fees", "Fees"),
    HOMEWORK("Homework", "Homework"),
    RESULTS("Exam Results", "Results"),
    TIMETABLE("My Timetable", "Schedule"),
    ANNOUNCEMENTS("Announcements", "Notices")
}

data class BannerMessage(
    val text: String,
    val isError: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class RecentActivity(
    val title: String,
    val subtitle: String,
    val category: String
)

data class DashboardStats(
    val totalStudents: Int = 0,
    val activeStudents: Int = 0,
    val totalTeachers: Int = 0,
    val totalClasses: Int = 0,
    val todayPresent: Int = 0,
    val todayAbsent: Int = 0,
    val todayLate: Int = 0,
    val todayAttendancePercent: Double = 0.0,
    val totalFeesBilled: Double = 0.0,
    val totalFeesCollected: Double = 0.0,
    val totalFeesPending: Double = 0.0,
    val paidCount: Int = 0,
    val partialCount: Int = 0,
    val pendingCount: Int = 0,
    val activeHomeworkCount: Int = 0,
    val upcomingExamsCount: Int = 0
)
