const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_super_1";
const ADMIN_EMAIL = "mdmubassirali96@gmail.com";
const STUDENT_A_UID = "student_alice_1";
const STUDENT_B_UID = "student_bob_2";
const SCHOOL_ID = "edumanage-main";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function studentContext(uid, email = "student@school.edu") {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  });
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("students").get());
  await assertFails(unauth.collection("fees").get());
  await assertFails(unauth.collection("classes").get());
  await assertFails(unauth.collection("announcements").get());
  await assertFails(
    unauth.collection("users").doc("u1").set({
      userId: "u1",
      email: "x@y.com",
      displayName: "Anon",
      role: "STUDENT",
      schoolId: SCHOOL_ID,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("Email spoofing with email_verified=false cannot gain Super Admin access", async () => {
  const spoofed = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofed.collection("students").doc("s_spoof").set({
      studentCode: "STU-999",
      admissionNumber: "ADM-999",
      name: "Spoof",
      classId: "cls_10a",
      className: "Grade 10",
      section: "A",
      rollNumber: "1",
      status: "ACTIVE",
      schoolId: SCHOOL_ID,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("Student cannot self-assign admin role on user creation or update", async () => {
  const studentDb = studentContext(STUDENT_A_UID).firestore();
  const ts = pastTime();

  await assertFails(
    studentDb.collection("users").doc(STUDENT_A_UID).set({
      userId: STUDENT_A_UID,
      email: "alice@school.edu",
      displayName: "Alice",
      role: "SCHOOL_ADMIN",
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    studentDb.collection("users").doc(STUDENT_A_UID).set({
      userId: STUDENT_A_UID,
      email: "alice@school.edu",
      displayName: "Alice",
      role: "STUDENT",
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    studentDb.collection("users").doc(STUDENT_A_UID).update({
      role: "SUPER_ADMIN",
      updatedAt: pastTime(1000),
    })
  );
});

test("Super Admin CRUD on students, teachers, classes, fees, attendance, results", async () => {
  const adminDb = adminContext().firestore();
  const ts = pastTime(10000);

  await assertSucceeds(
    adminDb.collection("classes").doc("cls_10a").set({
      name: "Grade 10",
      section: "A",
      classTeacherName: "Mr. Sharma",
      subjects: ["Mathematics", "Physics"],
      room: "204",
      academicYear: "2026-27",
      studentCount: 1,
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid student payload (no @DocumentId `id` field)
  await assertSucceeds(
    adminDb.collection("students").doc("stu_alice").set({
      studentCode: "STU-1001",
      admissionNumber: "ADM-2026-001",
      name: "Alice Johnson",
      gender: "FEMALE",
      classId: "cls_10a",
      className: "Grade 10",
      section: "A",
      rollNumber: "01",
      parentName: "Robert Johnson",
      parentPhone: "+1-555-0101",
      authUid: STUDENT_A_UID,
      status: "ACTIVE",
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost field / @DocumentId `id` field in payload
  await assertFails(
    adminDb.collection("students").doc("stu_bad").set({
      id: "stu_bad",
      studentCode: "STU-1002",
      admissionNumber: "ADM-2026-002",
      name: "Bad",
      classId: "cls_10a",
      className: "Grade 10",
      section: "A",
      rollNumber: "02",
      status: "ACTIVE",
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp
  await assertFails(
    adminDb.collection("students").doc("stu_future").set({
      studentCode: "STU-1003",
      admissionNumber: "ADM-2026-003",
      name: "Future",
      classId: "cls_10a",
      className: "Grade 10",
      section: "A",
      rollNumber: "03",
      status: "ACTIVE",
      schoolId: SCHOOL_ID,
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Attendance & Fee & Result records
  await assertSucceeds(
    adminDb.collection("attendance").doc("stu_alice_2026-12-25").set({
      studentId: "stu_alice",
      studentName: "Alice Johnson",
      authUid: STUDENT_A_UID,
      classId: "cls_10a",
      section: "A",
      rollNumber: "01",
      date: "2026-12-25",
      status: "PRESENT",
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("fees").doc("fee_alice_q1").set({
      studentId: "stu_alice",
      studentName: "Alice Johnson",
      authUid: STUDENT_A_UID,
      classId: "cls_10a",
      section: "A",
      title: "Q1 Tuition Fee",
      frequency: "QUARTERLY",
      totalAmount: 1200,
      paidAmount: 600,
      dueDate: "2026-12-31",
      status: "PARTIAL",
      paymentMethod: "CASH",
      receiptNumber: "RCP-1001",
      auditLog: ["2026-12-25 | 600 | CASH | RCP-1001"],
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject paidAmount > totalAmount
  await assertFails(
    adminDb.collection("fees").doc("fee_bad").set({
      studentId: "stu_alice",
      studentName: "Alice Johnson",
      authUid: STUDENT_A_UID,
      classId: "cls_10a",
      title: "Invalid Fee",
      frequency: "MONTHLY",
      totalAmount: 500,
      paidAmount: 900,
      status: "PAID",
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Students can only read their own records and cannot mutate protected data", async () => {
  const ts = pastTime(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("students").doc("stu_alice").set({
      studentCode: "STU-1001",
      admissionNumber: "ADM-001",
      name: "Alice",
      classId: "cls_10a",
      className: "Grade 10",
      section: "A",
      rollNumber: "01",
      authUid: STUDENT_A_UID,
      status: "ACTIVE",
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("students").doc("stu_bob").set({
      studentCode: "STU-1002",
      admissionNumber: "ADM-002",
      name: "Bob",
      classId: "cls_10a",
      className: "Grade 10",
      section: "A",
      rollNumber: "02",
      authUid: STUDENT_B_UID,
      status: "ACTIVE",
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("fees").doc("fee_bob").set({
      studentId: "stu_bob",
      studentName: "Bob",
      authUid: STUDENT_B_UID,
      classId: "cls_10a",
      title: "Tuition",
      frequency: "MONTHLY",
      totalAmount: 500,
      paidAmount: 0,
      status: "PENDING",
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("results").doc("res_bob").set({
      examId: "ex_1",
      examName: "Midterm",
      subject: "Math",
      studentId: "stu_bob",
      studentName: "Bob",
      authUid: STUDENT_B_UID,
      classId: "cls_10a",
      marksObtained: 80,
      maxMarks: 100,
      passingMarks: 35,
      percentage: 80,
      grade: "A",
      passed: true,
      schoolId: SCHOOL_ID,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = studentContext(STUDENT_A_UID).firestore();

  // Matches Kotlin query: whereEqualTo("authUid", uid)
  await assertSucceeds(
    aliceDb.collection("students").where("authUid", "==", STUDENT_A_UID).get()
  );
  // Cross-user read & unfiltered list fail
  await assertFails(aliceDb.collection("students").doc("stu_bob").get());
  await assertFails(aliceDb.collection("students").get());
  await assertFails(aliceDb.collection("fees").doc("fee_bob").get());
  await assertFails(aliceDb.collection("results").doc("res_bob").get());
  await assertFails(
    aliceDb.collection("results").doc("res_bob").update({ marksObtained: 100 })
  );
  await assertFails(
    aliceDb.collection("fees").doc("fee_bob").update({ paidAmount: 500, status: "PAID" })
  );
  await assertFails(aliceDb.collection("teachers").get());

  // Student homework submission allowed only for own UID with SUBMITTED status
  await assertSucceeds(
    aliceDb.collection("submissions").doc("hw1_stu_alice").set({
      homeworkId: "hw1",
      studentId: "stu_alice",
      studentName: "Alice",
      authUid: STUDENT_A_UID,
      classId: "cls_10a",
      section: "A",
      answerText: "Completed exercises 1 to 10.",
      status: "SUBMITTED",
      submittedDate: "2026-12-25",
      schoolId: SCHOOL_ID,
      createdAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // Student cannot self-grade submission
  await assertFails(
    aliceDb.collection("submissions").doc("hw1_stu_alice").update({
      status: "GRADED",
      feedback: "Self A+",
      updatedAt: pastTime(500),
    })
  );
});
