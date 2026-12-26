package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminRegistry
import com.example.data.model.DEFAULT_SCHOOL_ID
import com.example.data.model.RecordStatus
import com.example.data.model.SUPER_ADMIN_EMAIL
import com.example.data.model.SchoolClass
import com.example.data.model.Student
import com.example.data.model.Teacher
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.model.calculateGrade
import com.example.data.model.todayIso
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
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

class ErpRepository(private val db: FirebaseFirestore) {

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

    // --- User Profile & Role Bootstrap ---
    suspend fun ensureUserProfile(user: FirebaseUser): Result<UserAccount> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            val isVerifiedSuperAdmin = user.isEmailVerified &&
                user.email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true)

            if (snap.exists()) {
                val existing = snap.toObject(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null) {
                    // Check if user has an admin registry grant
                    val adminSnap = try {
                        db.collection("admins").document(user.uid).get().await()
                    } catch (_: Exception) {
                        null
                    }
                    val effectiveRole = when {
                        isVerifiedSuperAdmin -> UserRole.SUPER_ADMIN.name
                        adminSnap != null && adminSnap.exists() ->
                            adminSnap.getString("role") ?: UserRole.SCHOOL_ADMIN.name
                        else -> existing.role
                    }
                    return Result.success(existing.copy(role = effectiveRole))
                }
            }

            // Create initial profile: ONLY verified Super Admin email gets SUPER_ADMIN;
            // all others default strictly to STUDENT (never trust client role).
            val role = if (isVerifiedSuperAdmin) UserRole.SUPER_ADMIN.name else UserRole.STUDENT.name
            val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "User").take(120)
            val email = (user.email ?: "unknown@school.edu").take(160)

            val payload = linkedMapOf<String, Any?>(
                "userId" to user.uid,
                "email" to email,
                "displayName" to displayName,
                "photoUrl" to (user.photoUrl?.toString()?.take(600) ?: ""),
                "role" to role,
                "schoolId" to DEFAULT_SCHOOL_ID,
                "linkedStudentId" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(
                UserAccount(
                    id = user.uid,
                    userId = user.uid,
                    email = email,
                    displayName = displayName,
                    photoUrl = user.photoUrl?.toString().orEmpty(),
                    role = role,
                    schoolId = DEFAULT_SCHOOL_ID
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAdmins(uid: String): Flow<List<AdminRegistry>> =
        db.collection("admins")
            .snapshots()
            .map { it.toObjects(AdminRegistry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logStreamErrors(OperationType.LIST, "admins", uid)

    suspend fun grantAdminRole(
        targetUid: String,
        email: String,
        displayName: String,
        role: UserRole = UserRole.SCHOOL_ADMIN
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        val path = "admins/$cleanUid"
        return try {
            requireUserId()
            require(cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]{4,128}$"))) {
                "Enter a valid Firebase Auth UID (alphanumeric, 4–128 chars)."
            }
            require(email.contains("@") && email.length <= 160) { "Enter a valid email address." }
            val safeRole = if (role == UserRole.SUPER_ADMIN) UserRole.SUPER_ADMIN else UserRole.SCHOOL_ADMIN
            val payload = linkedMapOf<String, Any>(
                "userId" to cleanUid,
                "email" to email.trim().take(160),
                "displayName" to displayName.trim().ifBlank { email.substringBefore("@") }.take(120),
                "role" to safeRole.name,
                "schoolId" to DEFAULT_SCHOOL_ID,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("admins").document(cleanUid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeAdminRole(targetUid: String): Result<Unit> {
        val path = "admins/$targetUid"
        return try {
            requireUserId()
            db.collection("admins").document(targetUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Students ---
    fun observeStudents(uid: String, isAdmin: Boolean): Flow<List<Student>> {
        val query = if (isAdmin) {
            db.collection("students").whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
        } else {
            db.collection("students").whereEqualTo("authUid", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(Student::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ it.className }, { it.section }, { it.rollNumber }))
            }
            .logStreamErrors(OperationType.LIST, "students", uid)
    }

    suspend fun saveStudent(student: Student, existingId: String? = null): Result<String> {
        val docId = existingId?.takeIf { it.isNotBlank() } ?: "stu_${UUID.randomUUID().toString().take(12)}"
        val path = "students/$docId"
        return try {
            requireUserId()
            require(student.name.isNotBlank() && student.name.length <= 120) { "Student name is required (max 120 chars)." }
            require(student.admissionNumber.isNotBlank() && student.admissionNumber.length <= 60) { "Admission number is required." }
            require(student.classId.isNotBlank()) { "Please select a class." }
            require(student.rollNumber.isNotBlank()) { "Roll number is required." }

            val docRef = db.collection("students").document(docId)
            if (existingId.isNullOrBlank()) {
                val payload = linkedMapOf<String, Any?>(
                    "studentCode" to student.studentCode.ifBlank { "STU-${(1000..9999).random()}" }.take(40),
                    "admissionNumber" to student.admissionNumber.trim().take(60),
                    "name" to student.name.trim().take(120),
                    "dob" to student.dob.trim().take(30),
                    "gender" to student.gender.ifBlank { "OTHER" },
                    "classId" to student.classId,
                    "className" to student.className.take(80),
                    "section" to student.section.ifBlank { "A" }.take(20),
                    "rollNumber" to student.rollNumber.trim().take(30),
                    "parentName" to student.parentName.trim().take(120),
                    "parentPhone" to student.parentPhone.trim().take(40),
                    "parentEmail" to student.parentEmail.trim().take(160),
                    "studentEmail" to student.studentEmail.trim().take(160),
                    "authUid" to student.authUid.trim().take(128),
                    "address" to student.address.trim().take(300),
                    "admissionDate" to student.admissionDate.ifBlank { todayIso() }.take(30),
                    "status" to RecordStatus.safeFrom(student.status).name,
                    "photoUri" to student.photoUri.take(600),
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = linkedMapOf<String, Any>(
                    "admissionNumber" to student.admissionNumber.trim().take(60),
                    "name" to student.name.trim().take(120),
                    "dob" to student.dob.trim().take(30),
                    "gender" to student.gender.ifBlank { "OTHER" },
                    "classId" to student.classId,
                    "className" to student.className.take(80),
                    "section" to student.section.ifBlank { "A" }.take(20),
                    "rollNumber" to student.rollNumber.trim().take(30),
                    "parentName" to student.parentName.trim().take(120),
                    "parentPhone" to student.parentPhone.trim().take(40),
                    "parentEmail" to student.parentEmail.trim().take(160),
                    "studentEmail" to student.studentEmail.trim().take(160),
                    "authUid" to student.authUid.trim().take(128),
                    "address" to student.address.trim().take(300),
                    "admissionDate" to student.admissionDate.ifBlank { todayIso() }.take(30),
                    "status" to RecordStatus.safeFrom(student.status).name,
                    "photoUri" to student.photoUri.take(600),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(studentId: String): Result<Unit> {
        val path = "students/$studentId"
        return try {
            requireUserId()
            require(studentId.isNotBlank()) { "Invalid student ID" }
            db.collection("students").document(studentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Teachers ---
    fun observeTeachers(uid: String): Flow<List<Teacher>> =
        db.collection("teachers")
            .whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
            .snapshots()
            .map { snap ->
                snap.toObjects(Teacher::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name }
            }
            .logStreamErrors(OperationType.LIST, "teachers", uid)

    suspend fun saveTeacher(teacher: Teacher, existingId: String? = null): Result<String> {
        val docId = existingId?.takeIf { it.isNotBlank() } ?: "tch_${UUID.randomUUID().toString().take(12)}"
        val path = "teachers/$docId"
        return try {
            requireUserId()
            require(teacher.name.isNotBlank() && teacher.name.length <= 120) { "Teacher name is required." }
            require(teacher.subject.isNotBlank() && teacher.subject.length <= 80) { "Primary subject is required." }
            val docRef = db.collection("teachers").document(docId)
            val safeClasses = teacher.assignedClassIds.take(20)
            if (existingId.isNullOrBlank()) {
                val payload = linkedMapOf<String, Any>(
                    "teacherCode" to teacher.teacherCode.ifBlank { "TCH-${(100..999).random()}" }.take(40),
                    "name" to teacher.name.trim().take(120),
                    "email" to teacher.email.trim().take(160),
                    "phone" to teacher.phone.trim().take(40),
                    "qualification" to teacher.qualification.trim().take(120),
                    "subject" to teacher.subject.trim().take(80),
                    "assignedClassIds" to safeClasses,
                    "status" to RecordStatus.safeFrom(teacher.status).name,
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    linkedMapOf<String, Any>(
                        "name" to teacher.name.trim().take(120),
                        "email" to teacher.email.trim().take(160),
                        "phone" to teacher.phone.trim().take(40),
                        "qualification" to teacher.qualification.trim().take(120),
                        "subject" to teacher.subject.trim().take(80),
                        "assignedClassIds" to safeClasses,
                        "status" to RecordStatus.safeFrom(teacher.status).name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTeacherStatus(teacher: Teacher): Result<Unit> {
        val next = if (teacher.status == RecordStatus.ACTIVE.name) RecordStatus.INACTIVE.name else RecordStatus.ACTIVE.name
        return try {
            requireUserId()
            db.collection("teachers").document(teacher.id)
                .update(mapOf("status" to next, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "teachers/${teacher.id}")
            Result.failure(e)
        }
    }

    // --- Classes ---
    fun observeClasses(uid: String): Flow<List<SchoolClass>> =
        db.collection("classes")
            .whereEqualTo("schoolId", DEFAULT_SCHOOL_ID)
            .snapshots()
            .map { snap ->
                snap.toObjects(SchoolClass::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ it.name }, { it.section }))
            }
            .logStreamErrors(OperationType.LIST, "classes", uid)

    suspend fun saveClass(schoolClass: SchoolClass, existingId: String? = null): Result<String> {
        val docId = existingId?.takeIf { it.isNotBlank() } ?: "cls_${UUID.randomUUID().toString().take(10)}"
        val path = "classes/$docId"
        return try {
            requireUserId()
            require(schoolClass.name.isNotBlank() && schoolClass.name.length <= 80) { "Class name is required." }
            require(schoolClass.section.isNotBlank() && schoolClass.section.length <= 20) { "Section is required." }
            val docRef = db.collection("classes").document(docId)
            val safeSubjects = schoolClass.subjects.map { it.trim() }.filter { it.isNotBlank() }.take(20)
            if (existingId.isNullOrBlank()) {
                val payload = linkedMapOf<String, Any>(
                    "name" to schoolClass.name.trim().take(80),
                    "section" to schoolClass.section.trim().uppercase().take(20),
                    "classTeacherId" to schoolClass.classTeacherId.take(128),
                    "classTeacherName" to schoolClass.classTeacherName.trim().take(120),
                    "subjects" to safeSubjects,
                    "room" to schoolClass.room.trim().take(40),
                    "academicYear" to schoolClass.academicYear.ifBlank { "2026-27" }.take(30),
                    "studentCount" to schoolClass.studentCount.coerceIn(0L, 5000L),
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    linkedMapOf<String, Any>(
                        "name" to schoolClass.name.trim().take(80),
                        "section" to schoolClass.section.trim().uppercase().take(20),
                        "classTeacherId" to schoolClass.classTeacherId.take(128),
                        "classTeacherName" to schoolClass.classTeacherName.trim().take(120),
                        "subjects" to safeSubjects,
                        "room" to schoolClass.room.trim().take(40),
                        "academicYear" to schoolClass.academicYear.ifBlank { "2026-27" }.take(30),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteClass(classId: String): Result<Unit> {
        val path = "classes/$classId"
        return try {
            requireUserId()
            db.collection("classes").document(classId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- One-Tap Sample School Data Seeder (Writes real documents into Cloud Firestore) ---
    suspend fun seedSampleSchoolData(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val today = todayIso()
            val batch = db.batch()
            val ts = FieldValue.serverTimestamp()

            // Teachers
            val teachers = listOf(
                Triple("tch_sharma", "Dr. Rajesh Sharma", "Mathematics"),
                Triple("tch_patel", "Ms. Priya Patel", "Physics"),
                Triple("tch_khan", "Mr. Imran Khan", "English Literature"),
                Triple("tch_chen", "Ms. Mei Chen", "Computer Science")
            )
            teachers.forEachIndexed { idx, (id, name, subject) ->
                batch.set(
                    db.collection("teachers").document(id),
                    mapOf(
                        "teacherCode" to "TCH-10${idx + 1}",
                        "name" to name,
                        "email" to "${name.lowercase().replace(Regex("[^a-z]"), "")}@edumanage.edu",
                        "phone" to "+1-555-014$idx",
                        "qualification" to if (idx == 0) "Ph.D. Education" else "M.Sc. / B.Ed.",
                        "subject" to subject,
                        "assignedClassIds" to listOf("cls_10a", "cls_10b"),
                        "status" to "ACTIVE",
                        "schoolId" to DEFAULT_SCHOOL_ID,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }

            // Classes
            val classes = listOf(
                Triple("cls_10a", "Grade 10", "A") to ("tch_sharma" to "Dr. Rajesh Sharma"),
                Triple("cls_10b", "Grade 10", "B") to ("tch_patel" to "Ms. Priya Patel"),
                Triple("cls_9a", "Grade 9", "A") to ("tch_khan" to "Mr. Imran Khan")
            )
            classes.forEachIndexed { idx, (triple, teacherPair) ->
                val (cid, cname, sec) = triple
                batch.set(
                    db.collection("classes").document(cid),
                    mapOf(
                        "name" to cname,
                        "section" to sec,
                        "classTeacherId" to teacherPair.first,
                        "classTeacherName" to teacherPair.second,
                        "subjects" to listOf("Mathematics", "Physics", "English Literature", "Computer Science", "History"),
                        "room" to "Room 20${idx + 1}",
                        "academicYear" to "2026-27",
                        "studentCount" to 2L,
                        "schoolId" to DEFAULT_SCHOOL_ID,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }

            // Students (first student linked to current admin UID so Preview Student View has full data too)
            val students = listOf(
                Student("stu_01", "STU-1001", "ADM-2026-001", "Aarav Mehta", "2010-05-14", "MALE", "cls_10a", "Grade 10", "A", "01", "Suresh Mehta", "+1-555-0201", "suresh.m@example.com", "aarav.m@edumanage.edu", uid, "42 Oak Avenue, Springfield", "2024-04-10"),
                Student("stu_02", "STU-1002", "ADM-2026-002", "Sophia Rivera", "2010-08-22", "FEMALE", "cls_10a", "Grade 10", "A", "02", "Elena Rivera", "+1-555-0202", "elena.r@example.com", "sophia.r@edumanage.edu", "", "18 Maple Drive, Springfield", "2024-04-12"),
                Student("stu_03", "STU-1003", "ADM-2026-003", "Noah Williams", "2010-03-09", "MALE", "cls_10b", "Grade 10", "B", "01", "David Williams", "+1-555-0203", "david.w@example.com", "noah.w@edumanage.edu", "", "71 Pine Street, Springfield", "2024-04-15"),
                Student("stu_04", "STU-1004", "ADM-2026-004", "Zara Ahmed", "2010-11-30", "FEMALE", "cls_10b", "Grade 10", "B", "02", "Farhan Ahmed", "+1-555-0204", "farhan.a@example.com", "zara.a@edumanage.edu", "", "9 Cedar Lane, Springfield", "2024-04-16"),
                Student("stu_05", "STU-1005", "ADM-2026-005", "Liam O'Connor", "2011-01-19", "MALE", "cls_9a", "Grade 9", "A", "01", "Claire O'Connor", "+1-555-0205", "claire.o@example.com", "liam.o@edumanage.edu", "", "103 Birch Blvd, Springfield", "2025-04-08"),
                Student("stu_06", "STU-1006", "ADM-2026-006", "Ananya Rao", "2011-07-04", "FEMALE", "cls_9a", "Grade 9", "A", "02", "Vikram Rao", "+1-555-0206", "vikram.r@example.com", "ananya.r@edumanage.edu", "", "55 Willow Court, Springfield", "2025-04-09")
            )
            students.forEach { s ->
                batch.set(
                    db.collection("students").document(s.id),
                    mapOf(
                        "studentCode" to s.studentCode,
                        "admissionNumber" to s.admissionNumber,
                        "name" to s.name,
                        "dob" to s.dob,
                        "gender" to s.gender,
                        "classId" to s.classId,
                        "className" to s.className,
                        "section" to s.section,
                        "rollNumber" to s.rollNumber,
                        "parentName" to s.parentName,
                        "parentPhone" to s.parentPhone,
                        "parentEmail" to s.parentEmail,
                        "studentEmail" to s.studentEmail,
                        "authUid" to s.authUid,
                        "address" to s.address,
                        "admissionDate" to s.admissionDate,
                        "status" to "ACTIVE",
                        "photoUri" to "",
                        "schoolId" to DEFAULT_SCHOOL_ID,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }

            // Attendance for today
            val statuses = listOf("PRESENT", "PRESENT", "LATE", "PRESENT", "ABSENT", "PRESENT")
            students.forEachIndexed { idx, s ->
                batch.set(
                    db.collection("attendance").document("${s.id}_$today"),
                    mapOf(
                        "studentId" to s.id,
                        "studentName" to s.name,
                        "authUid" to s.authUid,
                        "classId" to s.classId,
                        "section" to s.section,
                        "rollNumber" to s.rollNumber,
                        "date" to today,
                        "status" to statuses[idx],
                        "remarks" to if (statuses[idx] == "LATE") "Arrived 10 mins late" else "",
                        "markedBy" to uid,
                        "schoolId" to DEFAULT_SCHOOL_ID,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }

            // Fee Structure
            batch.set(
                db.collection("fee_structures").document("fstr_10a"),
                mapOf(
                    "classId" to "cls_10a",
                    "className" to "Grade 10 - A",
                    "tuitionFee" to 1200.0,
                    "transportFee" to 250.0,
                    "examFee" to 100.0,
                    "miscFee" to 50.0,
                    "frequency" to "QUARTERLY",
                    "academicYear" to "2026-27",
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )

            // Fees Ledger
            val fees = listOf(
                Triple("fee_01", students[0], Triple(1600.0, 1600.0, "PAID")),
                Triple("fee_02", students[1], Triple(1600.0, 800.0, "PARTIAL")),
                Triple("fee_03", students[2], Triple(1600.0, 0.0, "PENDING")),
                Triple("fee_04", students[3], Triple(1600.0, 1600.0, "PAID"))
            )
            fees.forEachIndexed { idx, (fid, s, amtStatus) ->
                val (total, paid, status) = amtStatus
                batch.set(
                    db.collection("fees").document(fid),
                    mapOf(
                        "studentId" to s.id,
                        "studentName" to s.name,
                        "authUid" to s.authUid,
                        "classId" to s.classId,
                        "section" to s.section,
                        "title" to "Q4 Tuition & Academic Fee",
                        "frequency" to "QUARTERLY",
                        "totalAmount" to total,
                        "paidAmount" to paid,
                        "dueDate" to "2027-01-15",
                        "status" to status,
                        "receiptNumber" to if (paid > 0) "RCP-2026-10${idx + 1}" else "",
                        "paymentMethod" to if (paid > 0) (if (idx % 2 == 0) "BANK_TRANSFER" else "CASH") else "NONE",
                        "paymentDate" to if (paid > 0) today else "",
                        "auditLog" to if (paid > 0) listOf("$today | $${paid.toInt()} | ${if (idx % 2 == 0) "BANK_TRANSFER" else "CASH"} | RCP-2026-10${idx + 1}") else emptyList(),
                        "schoolId" to DEFAULT_SCHOOL_ID,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }

            // Homework
            batch.set(
                db.collection("homework").document("hw_math_1"),
                mapOf(
                    "classId" to "cls_10a",
                    "className" to "Grade 10",
                    "section" to "A",
                    "subject" to "Mathematics",
                    "title" to "Quadratic Equations Problem Set 4",
                    "description" to "Solve exercises 4.2 (Q1 to Q10) showing all factorization and discriminant steps.",
                    "dueDate" to "2026-12-30",
                    "attachmentName" to "quadratic_worksheet_4.pdf",
                    "assignedBy" to "Dr. Rajesh Sharma",
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )
            batch.set(
                db.collection("homework").document("hw_phy_1"),
                mapOf(
                    "classId" to "cls_10a",
                    "className" to "Grade 10",
                    "section" to "A",
                    "subject" to "Physics",
                    "title" to "Refraction & Lens Ray Diagrams",
                    "description" to "Draw neat ray diagrams for convex lenses at 2F, between F and 2F, and within focal length.",
                    "dueDate" to "2027-01-03",
                    "attachmentName" to "optics_lab_guide.pdf",
                    "assignedBy" to "Ms. Priya Patel",
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )

            // Exams & Results
            val exams = listOf(
                Triple("ex_math_mid", "Mid-Term Examination", "Mathematics"),
                Triple("ex_phy_mid", "Mid-Term Examination", "Physics")
            )
            exams.forEachIndexed { idx, (exId, exName, subj) ->
                batch.set(
                    db.collection("exams").document(exId),
                    mapOf(
                        "name" to exName,
                        "classId" to "cls_10a",
                        "className" to "Grade 10",
                        "section" to "A",
                        "subject" to subj,
                        "examDate" to if (idx == 0) "2026-12-20" else "2026-12-28",
                        "maxMarks" to 100.0,
                        "passingMarks" to 35.0,
                        "term" to "Term 2",
                        "schoolId" to DEFAULT_SCHOOL_ID,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }
            val pct1 = 92.0
            batch.set(
                db.collection("results").document("ex_math_mid_stu_01"),
                mapOf(
                    "examId" to "ex_math_mid",
                    "examName" to "Mid-Term Examination",
                    "subject" to "Mathematics",
                    "studentId" to "stu_01",
                    "studentName" to "Aarav Mehta",
                    "authUid" to uid,
                    "classId" to "cls_10a",
                    "section" to "A",
                    "marksObtained" to pct1,
                    "maxMarks" to 100.0,
                    "passingMarks" to 35.0,
                    "percentage" to pct1,
                    "grade" to calculateGrade(pct1),
                    "passed" to true,
                    "remarks" to "Outstanding analytical clarity",
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )
            val pct2 = 84.0
            batch.set(
                db.collection("results").document("ex_math_mid_stu_02"),
                mapOf(
                    "examId" to "ex_math_mid",
                    "examName" to "Mid-Term Examination",
                    "subject" to "Mathematics",
                    "studentId" to "stu_02",
                    "studentName" to "Sophia Rivera",
                    "authUid" to "",
                    "classId" to "cls_10a",
                    "section" to "A",
                    "marksObtained" to pct2,
                    "maxMarks" to 100.0,
                    "passingMarks" to 35.0,
                    "percentage" to pct2,
                    "grade" to calculateGrade(pct2),
                    "passed" to true,
                    "remarks" to "Very strong problem solving",
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )

            // Timetable
            val slots = listOf(
                Triple("tt_mon_1", "MON", Triple(1L, "08:30", "09:15")) to ("Mathematics" to "Dr. Rajesh Sharma"),
                Triple("tt_mon_2", "MON", Triple(2L, "09:20", "10:05")) to ("Physics" to "Ms. Priya Patel"),
                Triple("tt_mon_3", "MON", Triple(3L, "10:20", "11:05")) to ("English Literature" to "Mr. Imran Khan"),
                Triple("tt_tue_1", "TUE", Triple(1L, "08:30", "09:15")) to ("Computer Science" to "Ms. Mei Chen"),
                Triple("tt_wed_1", "WED", Triple(1L, "08:30", "09:15")) to ("Mathematics" to "Dr. Rajesh Sharma")
            )
            slots.forEach { (info, sp) ->
                val (tid, day, periodInfo) = info
                batch.set(
                    db.collection("timetables").document(tid),
                    mapOf(
                        "classId" to "cls_10a",
                        "className" to "Grade 10",
                        "section" to "A",
                        "dayOfWeek" to day,
                        "periodNumber" to periodInfo.first,
                        "startTime" to periodInfo.second,
                        "endTime" to periodInfo.third,
                        "subject" to sp.first,
                        "teacherId" to "",
                        "teacherName" to sp.second,
                        "room" to "Room 201",
                        "schoolId" to DEFAULT_SCHOOL_ID,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }

            // Announcements
            batch.set(
                db.collection("announcements").document("ann_01"),
                mapOf(
                    "title" to "Winter Science Exhibition Registration",
                    "message" to "All Grade 9 and 10 teams must submit their working model synopsis to the Physics lab coordinator before January 5.",
                    "publishDate" to today,
                    "expiryDate" to "2027-01-10",
                    "targetType" to "ALL",
                    "targetClassId" to "",
                    "targetClassName" to "All Classes",
                    "priority" to "IMPORTANT",
                    "authorName" to "Principal Office",
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )
            batch.set(
                db.collection("announcements").document("ann_02"),
                mapOf(
                    "title" to "Q4 Fee Submission Reminder",
                    "message" to "Parents are kindly requested to settle pending quarterly tuition dues at the school accounts office before January 15.",
                    "publishDate" to today,
                    "expiryDate" to "2027-01-15",
                    "targetType" to "ALL",
                    "targetClassId" to "",
                    "targetClassName" to "All Classes",
                    "priority" to "URGENT",
                    "authorName" to "Accounts Dept.",
                    "schoolId" to DEFAULT_SCHOOL_ID,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "seed_batch")
            Result.failure(e)
        }
    }
}
