package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyErrorMessage
import com.example.data.model.AdminRegistry
import com.example.data.model.AdminRoute
import com.example.data.model.Announcement
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BannerMessage
import com.example.data.model.DashboardStats
import com.example.data.model.Exam
import com.example.data.model.ExamResult
import com.example.data.model.FeeRecord
import com.example.data.model.FeeStatus
import com.example.data.model.FeeStructure
import com.example.data.model.Homework
import com.example.data.model.PaymentMethod
import com.example.data.model.PortalMode
import com.example.data.model.RecentActivity
import com.example.data.model.RecordStatus
import com.example.data.model.SUPER_ADMIN_EMAIL
import com.example.data.model.SchoolClass
import com.example.data.model.Student
import com.example.data.model.StudentRoute
import com.example.data.model.Submission
import com.example.data.model.Teacher
import com.example.data.model.TimetableSlot
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.model.todayIso
import com.example.data.repository.AcademicRepository
import com.example.data.repository.ErpRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class ErpUiData(
    val isLoadingProfile: Boolean = true,
    val isBusy: Boolean = false,
    val profileError: String? = null,
    val streamError: String? = null,
    val account: UserAccount? = null,
    val portalMode: PortalMode = PortalMode.STUDENT,
    val adminRoute: AdminRoute = AdminRoute.DASHBOARD,
    val studentRoute: StudentRoute = StudentRoute.DASHBOARD,
    val previewStudentId: String = "",
    val students: List<Student> = emptyList(),
    val teachers: List<Teacher> = emptyList(),
    val classes: List<SchoolClass> = emptyList(),
    val admins: List<AdminRegistry> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val feeStructures: List<FeeStructure> = emptyList(),
    val fees: List<FeeRecord> = emptyList(),
    val homework: List<Homework> = emptyList(),
    val submissions: List<Submission> = emptyList(),
    val exams: List<Exam> = emptyList(),
    val results: List<ExamResult> = emptyList(),
    val timetable: List<TimetableSlot> = emptyList(),
    val announcements: List<Announcement> = emptyList(),
    val stats: DashboardStats = DashboardStats(),
    val recentActivities: List<RecentActivity> = emptyList(),
    val banner: BannerMessage? = null
) {
    val isAdmin: Boolean get() = account?.userRole?.isAdminRole == true
    val isSuperAdmin: Boolean get() = account?.userRole == UserRole.SUPER_ADMIN
    val currentStudent: Student?
        get() = when {
            isAdmin && previewStudentId.isNotBlank() -> students.firstOrNull { it.id == previewStudentId }
            else -> students.firstOrNull { it.authUid == account?.userId } ?: students.firstOrNull()
        }
}

class ErpViewModel(
    private val erpRepo: ErpRepository,
    private val academicRepo: AcademicRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _state = MutableStateFlow(ErpUiData())
    val state: StateFlow<ErpUiData> = _state.asStateFlow()

    private val listenerJobs = mutableListOf<Job>()

    init {
        bootstrapSession()
    }

    private fun bootstrapSession() {
        val user = Firebase.auth.currentUser
        if (user == null || user.uid != currentUserId) {
            _state.value = _state.value.copy(
                isLoadingProfile = false,
                profileError = "Session not active. Please sign in with Google."
            )
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoadingProfile = true, profileError = null)
            erpRepo.ensureUserProfile(user).fold(
                onSuccess = { account ->
                    val isAdmin = account.userRole.isAdminRole
                    _state.value = _state.value.copy(
                        isLoadingProfile = false,
                        account = account,
                        portalMode = if (isAdmin) PortalMode.ADMIN else PortalMode.STUDENT
                    )
                    attachStreams(isAdmin, account.userRole == UserRole.SUPER_ADMIN)
                },
                onFailure = { err ->
                    // Fallback display for verified super admin if initial doc fetch had transient error
                    val verifiedSuper = user.isEmailVerified && user.email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true)
                    _state.value = _state.value.copy(
                        isLoadingProfile = false,
                        profileError = friendlyErrorMessage(err, "Could not load account profile."),
                        account = UserAccount(
                            id = user.uid,
                            userId = user.uid,
                            email = user.email.orEmpty(),
                            displayName = user.displayName ?: "EduManage User",
                            role = if (verifiedSuper) UserRole.SUPER_ADMIN.name else UserRole.STUDENT.name
                        )
                    )
                }
            )
        }
    }

    private fun <T> launchStream(
        flow: kotlinx.coroutines.flow.Flow<T>,
        onData: (ErpUiData, T) -> ErpUiData
    ) {
        val job = viewModelScope.launch {
            flow.catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                _state.value = _state.value.copy(
                    streamError = friendlyErrorMessage(root, "Unable to sync school data.")
                )
            }.collect { data ->
                val updated = recomputeDerived(onData(_state.value.copy(streamError = null), data))
                _state.value = updated
            }
        }
        listenerJobs.add(job)
    }

    private fun attachStreams(isAdmin: Boolean, isSuperAdmin: Boolean) {
        cancelStreams()
        launchStream(erpRepo.observeStudents(currentUserId, isAdmin)) { s, list ->
            val preview = if (s.previewStudentId.isBlank()) list.firstOrNull()?.id.orEmpty() else s.previewStudentId
            s.copy(students = list, previewStudentId = preview)
        }
        launchStream(erpRepo.observeClasses(currentUserId)) { s, list -> s.copy(classes = list) }
        if (isAdmin) {
            launchStream(erpRepo.observeTeachers(currentUserId)) { s, list -> s.copy(teachers = list) }
        }
        if (isSuperAdmin) {
            launchStream(erpRepo.observeAdmins(currentUserId)) { s, list -> s.copy(admins = list) }
        }
        launchStream(academicRepo.observeAttendance(currentUserId, isAdmin)) { s, list -> s.copy(attendance = list) }
        launchStream(academicRepo.observeFeeStructures(currentUserId)) { s, list -> s.copy(feeStructures = list) }
        launchStream(academicRepo.observeFees(currentUserId, isAdmin)) { s, list -> s.copy(fees = list) }
        launchStream(academicRepo.observeHomework(currentUserId)) { s, list -> s.copy(homework = list) }
        launchStream(academicRepo.observeSubmissions(currentUserId, isAdmin)) { s, list -> s.copy(submissions = list) }
        launchStream(academicRepo.observeExams(currentUserId)) { s, list -> s.copy(exams = list) }
        launchStream(academicRepo.observeResults(currentUserId, isAdmin)) { s, list -> s.copy(results = list) }
        launchStream(academicRepo.observeTimetable(currentUserId)) { s, list -> s.copy(timetable = list) }
        launchStream(academicRepo.observeAnnouncements(currentUserId)) { s, list -> s.copy(announcements = list) }
    }

    private fun cancelStreams() {
        listenerJobs.forEach { it.cancel() }
        listenerJobs.clear()
    }

    override fun onCleared() {
        cancelStreams()
        super.onCleared()
    }

    private fun recomputeDerived(data: ErpUiData): ErpUiData {
        val today = todayIso()
        val todayAtt = data.attendance.filter { it.date == today }
        val present = todayAtt.count { it.status == AttendanceStatus.PRESENT.name }
        val absent = todayAtt.count { it.status == AttendanceStatus.ABSENT.name }
        val late = todayAtt.count { it.status == AttendanceStatus.LATE.name }
        val attPct = if (todayAtt.isNotEmpty()) {
            ((present + late).toDouble() / todayAtt.size.toDouble()) * 100.0
        } else 0.0

        val billed = data.fees.sumOf { it.totalAmount }
        val collected = data.fees.sumOf { it.paidAmount }
        val pending = data.fees.sumOf { it.pendingAmount }

        val stats = DashboardStats(
            totalStudents = data.students.size,
            activeStudents = data.students.count { it.status == RecordStatus.ACTIVE.name },
            totalTeachers = data.teachers.count { it.status == RecordStatus.ACTIVE.name },
            totalClasses = data.classes.size,
            todayPresent = present,
            todayAbsent = absent,
            todayLate = late,
            todayAttendancePercent = attPct,
            totalFeesBilled = billed,
            totalFeesCollected = collected,
            totalFeesPending = pending,
            paidCount = data.fees.count { it.status == FeeStatus.PAID.name },
            partialCount = data.fees.count { it.status == FeeStatus.PARTIAL.name },
            pendingCount = data.fees.count { it.status == FeeStatus.PENDING.name },
            activeHomeworkCount = data.homework.count { it.dueDate >= today },
            upcomingExamsCount = data.exams.count { it.examDate >= today }
        )

        val activities = buildList {
            data.announcements.take(2).forEach {
                add(RecentActivity(it.title, "Notice • ${it.publishDate}", "NOTICE"))
            }
            data.fees.filter { it.paidAmount > 0 }.take(2).forEach {
                add(RecentActivity("Fee received: ${it.studentName}", "${it.receiptNumber.ifBlank { "Offline" }} • ${it.paymentDate}", "FEE"))
            }
            data.homework.take(2).forEach {
                add(RecentActivity("Homework: ${it.subject}", "${it.title} • Due ${it.dueDate}", "HOMEWORK"))
            }
            data.exams.take(2).forEach {
                add(RecentActivity("Exam: ${it.name}", "${it.subject} • ${it.examDate}", "EXAM"))
            }
        }.take(6)

        return data.copy(stats = stats, recentActivities = activities)
    }

    // --- Navigation & Shell Actions ---
    fun setPortalMode(mode: PortalMode) {
        if (mode == PortalMode.ADMIN && !_state.value.isAdmin) {
            showBanner("Admin Portal requires authorized administrator privileges.", isError = true)
            return
        }
        _state.value = _state.value.copy(portalMode = mode)
    }

    fun setAdminRoute(route: AdminRoute) {
        _state.value = _state.value.copy(adminRoute = route)
    }

    fun setStudentRoute(route: StudentRoute) {
        _state.value = _state.value.copy(studentRoute = route)
    }

    fun setPreviewStudent(studentId: String) {
        _state.value = _state.value.copy(previewStudentId = studentId)
    }

    fun clearBanner() {
        _state.value = _state.value.copy(banner = null)
    }

    fun showBanner(text: String, isError: Boolean = false) {
        _state.value = _state.value.copy(banner = BannerMessage(text = text, isError = isError))
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            val res = block()
            _state.value = _state.value.copy(isBusy = false)
            res.fold(
                onSuccess = { showBanner(successMessage, isError = false) },
                onFailure = { err -> showBanner(friendlyErrorMessage(err, "Operation failed."), isError = true) }
            )
        }
    }

    // --- Admin Actions ---
    fun seedSampleData() = runMutation("Sample school records added to Firestore.") {
        erpRepo.seedSampleSchoolData()
    }

    fun grantAdmin(uid: String, email: String, name: String) = runMutation("Admin access granted.") {
        erpRepo.grantAdminRole(uid, email, name, UserRole.SCHOOL_ADMIN)
    }

    fun revokeAdmin(uid: String) = runMutation("Admin access revoked.") {
        erpRepo.revokeAdminRole(uid)
    }

    fun saveStudent(student: Student, existingId: String? = null) {
        // Duplicate admission number check within school
        val dup = _state.value.students.any {
            it.admissionNumber.equals(student.admissionNumber.trim(), ignoreCase = true) && it.id != existingId
        }
        if (dup) {
            showBanner("Duplicate admission number: ${student.admissionNumber} already exists.", isError = true)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            val res = erpRepo.saveStudent(student, existingId)
            _state.value = _state.value.copy(isBusy = false)
            res.fold(
                onSuccess = {
                    showBanner(if (existingId == null) "Student added to Firestore." else "Student profile updated.")
                },
                onFailure = { showBanner(friendlyErrorMessage(it, "Could not save student."), isError = true) }
            )
        }
    }

    fun deleteStudent(studentId: String) = runMutation("Student removed.") {
        erpRepo.deleteStudent(studentId)
    }

    fun saveTeacher(teacher: Teacher, existingId: String? = null) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            val res = erpRepo.saveTeacher(teacher, existingId)
            _state.value = _state.value.copy(isBusy = false)
            res.fold(
                onSuccess = { showBanner(if (existingId == null) "Teacher added." else "Teacher updated.") },
                onFailure = { showBanner(friendlyErrorMessage(it, "Could not save teacher."), isError = true) }
            )
        }
    }

    fun toggleTeacherStatus(teacher: Teacher) = runMutation("Teacher status updated.") {
        erpRepo.toggleTeacherStatus(teacher)
    }

    fun saveClass(schoolClass: SchoolClass, existingId: String? = null) {
        val dup = _state.value.classes.any {
            it.name.equals(schoolClass.name.trim(), ignoreCase = true) &&
                it.section.equals(schoolClass.section.trim(), ignoreCase = true) &&
                it.id != existingId
        }
        if (dup) {
            showBanner("Class ${schoolClass.name} - ${schoolClass.section} already exists.", isError = true)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            val res = erpRepo.saveClass(schoolClass, existingId)
            _state.value = _state.value.copy(isBusy = false)
            res.fold(
                onSuccess = { showBanner(if (existingId == null) "Class created." else "Class updated.") },
                onFailure = { showBanner(friendlyErrorMessage(it, "Could not save class."), isError = true) }
            )
        }
    }

    fun deleteClass(schoolClass: SchoolClass) {
        val enrolled = _state.value.students.count { it.classId == schoolClass.id }
        if (enrolled > 0) {
            showBanner("Cannot delete ${schoolClass.displayName}: $enrolled students enrolled.", isError = true)
            return
        }
        runMutation("Class deleted.") { erpRepo.deleteClass(schoolClass.id) }
    }

    fun saveAttendance(
        date: String,
        statuses: Map<String, AttendanceStatus>,
        remarks: Map<String, String>
    ) {
        val entries = _state.value.students
            .filter { statuses.containsKey(it.id) }
            .map { it to (statuses[it.id] ?: AttendanceStatus.PRESENT) }
        val existingIds = _state.value.attendance.map { it.id }.toSet()
        runMutation("Attendance saved for $date (${entries.size} students).") {
            academicRepo.saveAttendanceBatch(date, entries, remarks, existingIds)
        }
    }

    fun saveFeeStructure(structure: FeeStructure) = runMutation("Fee structure saved.") {
        academicRepo.saveFeeStructure(structure)
    }

    fun createFeeRecord(fee: FeeRecord) = runMutation("Fee invoice created.") {
        academicRepo.createFeeRecord(fee)
    }

    fun recordPayment(fee: FeeRecord, amount: Double, method: PaymentMethod, receipt: String, date: String) =
        runMutation("Payment recorded successfully.") {
            academicRepo.recordOfflinePayment(fee, amount, method, receipt, date)
        }

    fun saveHomework(hw: Homework) = runMutation("Homework saved.") {
        academicRepo.saveHomework(hw)
    }

    fun deleteHomework(id: String) = runMutation("Homework removed.") {
        academicRepo.deleteHomework(id)
    }

    fun gradeSubmission(id: String, feedback: String) = runMutation("Submission graded.") {
        academicRepo.gradeSubmission(id, feedback)
    }

    fun saveExam(exam: Exam) = runMutation("Exam scheduled.") {
        academicRepo.saveExam(exam)
    }

    fun saveResult(exam: Exam, student: Student, marks: Double, remarks: String) {
        val exists = _state.value.results.any { it.examId == exam.id && it.studentId == student.id }
        runMutation("Marks saved for ${student.name}.") {
            academicRepo.saveExamResult(exam, student, marks, remarks, isUpdate = exists)
        }
    }

    fun saveTimetableSlot(slot: TimetableSlot) = runMutation("Timetable period saved.") {
        academicRepo.saveTimetableSlot(slot)
    }

    fun deleteTimetableSlot(id: String) = runMutation("Period removed.") {
        academicRepo.deleteTimetableSlot(id)
    }

    fun saveAnnouncement(notice: Announcement) = runMutation("Announcement published.") {
        academicRepo.saveAnnouncement(notice)
    }

    fun deleteAnnouncement(id: String) = runMutation("Announcement deleted.") {
        academicRepo.deleteAnnouncement(id)
    }

    // --- Student Actions ---
    fun submitHomework(hw: Homework, answer: String, attachment: String) {
        val student = _state.value.currentStudent
        if (student == null) {
            showBanner("Your account is not linked to a student record yet.", isError = true)
            return
        }
        val existing = _state.value.submissions.firstOrNull {
            it.homeworkId == hw.id && it.studentId == student.id
        }
        if (existing?.status == "GRADED") {
            showBanner("This submission has already been graded and cannot be edited.", isError = true)
            return
        }
        runMutation("Homework submitted!") {
            academicRepo.submitHomework(hw, student, answer, attachment, existing?.id)
        }
    }
}
