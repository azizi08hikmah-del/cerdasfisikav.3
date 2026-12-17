const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_guru_01";
const ADMIN_EMAIL = "arsipskpazizi@gmail.com";
const ALICE_UID = "alice_student_123";
const BOB_UID = "bob_student_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Email spoofing & privilege escalation: unverified admin email or self-assigned admin is denied", async () => {
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  const now = new Date(Date.now() - 1000);
  await assertFails(
    spoofedDb.collection("app_config").doc("quiz_exam").set({
      ulanganQuestionCount: 15,
      quizCardCount: 30,
      examDurationMinutes: 20,
      passingScore: 75,
      updatedBy: "spoof_uid",
      updatedAt: now,
    })
  );

  // Regular student cannot self-assign admin or write materials/questions/students
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@student.sch.id",
    email_verified: true,
  }).firestore();

  const crypto = require("node:crypto");
  const badProof = crypto.createHash("sha256").update("wrong_password").digest("hex");

  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@student.sch.id",
      authProof: badProof,
      createdAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("students").doc("s1").set({
      nis: "1001",
      fullName: "Alice",
      classLevel: "X",
      classRoom: "X IPA 1",
      email: "alice@student.sch.id",
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Any account can unlock Admin with default password guru123, update password, and master password Azimut08 always works", async () => {
  const crypto = require("node:crypto");
  const guruUid = "guru_any_account";
  const secondGuruUid = "guru_second_account";
  const guruDb = testEnv.authenticatedContext(guruUid, {
    email: "guru.fisika@gmail.com",
    email_verified: true,
  }).firestore();
  const secondDb = testEnv.authenticatedContext(secondGuruUid, {
    email: "kepala.lab@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Regular student CANNOT read admin_security
  await assertFails(guruDb.collection("app_config").doc("admin_security").get());

  // Unlock with default password "guru123"
  const guru123Hash = crypto.createHash("sha256").update("guru123").digest("hex");
  await assertSucceeds(
    guruDb.collection("admins").doc(guruUid).set({
      userId: guruUid,
      email: "guru.fisika@gmail.com",
      authProof: guru123Hash,
      createdAt: now,
    })
  );

  // Now guruDb can change admin password to "fisikabaru"
  const newPassHash = crypto.createHash("sha256").update("fisikabaru").digest("hex");
  await assertSucceeds(
    guruDb.collection("app_config").doc("admin_security").set({
      passwordHash: newPassHash,
      updatedBy: guruUid,
      updatedAt: now,
    })
  );

  // Old password "guru123" is now rejected for second account
  await assertFails(
    secondDb.collection("admins").doc(secondGuruUid).set({
      userId: secondGuruUid,
      email: "kepala.lab@gmail.com",
      authProof: guru123Hash,
      createdAt: now,
    })
  );

  // New password "fisikabaru" works, AND master password "Azimut08" STILL works even after password change!
  const masterHash = crypto.createHash("sha256").update("Azimut08").digest("hex");
  const masterProof = crypto.createHash("sha256").update(`${secondGuruUid}:${masterHash}`).digest("hex");
  await assertSucceeds(
    secondDb.collection("admins").doc(secondGuruUid).set({
      userId: secondGuruUid,
      email: "kepala.lab@gmail.com",
      authProof: masterProof,
      createdAt: now,
    })
  );
});

test("Verified Admin: can manage config, students, Physics materials, and questions; students can read curriculum & config", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@student.sch.id",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Admin writes quiz/exam config
  await assertSucceeds(
    adminDb.collection("app_config").doc("quiz_exam").set({
      ulanganQuestionCount: 12,
      quizCardCount: 30,
      examDurationMinutes: 20,
      passingScore: 75,
      shuffleQuestions: true,
      shuffleOptions: true,
      updatedBy: ADMIN_UID,
      updatedAt: now,
    })
  );

  // Student reads config
  await assertSucceeds(aliceDb.collection("app_config").doc("quiz_exam").get());

  // Admin inputs student with gender
  await assertSucceeds(
    adminDb.collection("students").doc("st_01").set({
      nis: "20261001",
      fullName: "Budi Santoso",
      gender: "L",
      classLevel: "XI",
      classRoom: "XI IPA 2",
      email: "budi@student.sch.id",
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student CANNOT read other students' roster PII
  await assertFails(aliceDb.collection("students").get());

  // Admin inputs Physics material with ONLY chapterTitle and subChapterTitle required (summary & contentBody optional!)
  await assertSucceeds(
    adminDb.collection("materials").doc("mat_01").set({
      classLevel: "XI",
      chapterTitle: "Fluida Dinamis",
      subChapterTitle: "Asas Bernoulli",
      summary: "",
      contentBody: "",
      formula: "P + ½ρv² + ρgh = konstan",
      imageUri: "https://example.com/bernoulli.png",
      videoUri: "https://example.com/video_bernoulli.mp4",
      simulationUrl: "https://phet.colorado.edu/sims/html/fluid-pressure-and-flow/latest/fluid-pressure-and-flow_en.html",
      estimatedMinutes: 10,
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin inputs complex multiple-choice question with imageUri and optional explanation
  await assertSucceeds(
    adminDb.collection("questions").doc("q_01").set({
      classLevel: "X",
      chapterId: "x_gerak",
      subChapterId: "x_glbb",
      questionType: "KOMPLEKS",
      difficultyLevel: "SULIT",
      points: 35,
      prompt: "Pilih 2 pernyataan yang benar tentang GLBB dipercepat:",
      imageUri: "https://example.com/grafik_glbb.png",
      options: ["Percepatan konstan", "Kecepatan tetap", "Kecepatan bertambah teratur", "Gaya total nol", "Grafik v-t mendatar"],
      correctIndices: [0, 2],
      hint: "Ingat arti percepatan konstan positif.",
      explanation: "",
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student can read materials and questions
  await assertSucceeds(aliceDb.collection("materials").get());
  await assertSucceeds(aliceDb.collection("questions").get());

  // Student cannot modify or delete questions
  await assertFails(aliceDb.collection("questions").doc("q_01").delete());
});

test("Student ownership isolation: progress, assessments, and private study notes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      totalXp: 100,
      completedModuleIds: ["x_besaran_1"],
      bookmarkedModuleIds: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("assessments").doc("att_1").set({
      userId: ALICE_UID,
      mode: "QUIZ",
      subjectId: "fisika",
      moduleId: "quiz_30_kartu",
      title: "Kuis 30 Kartu Fisika",
      score: 420,
      correctCount: 20,
      totalQuestions: 30,
      durationSeconds: 310,
      passed: true,
      weakTopics: ["Hukum Newton"],
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("x_besaran_1").set({
      userId: ALICE_UID,
      moduleId: "x_besaran_1",
      moduleTitle: "Besaran & Satuan SI",
      content: "7 besaran pokok SI: panjang, massa, waktu, suhu, kuat arus, intensitas cahaya, jumlah zat.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot access Alice's user doc, assessments, or notes
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("assessments").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
});

test("NIS verification directory & student_session: denies listing directory, verifies registered NIS, blocks forged classLevel or unregistered NIS", async () => {
  const crypto = require("node:crypto");
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@student.sch.id",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  const nisHash = crypto.createHash("sha256").update("nis:20261001").digest("hex");
  const fakeNisHash = crypto.createHash("sha256").update("nis:99999999").digest("hex");

  // Admin writes student_directory entry
  await assertSucceeds(
    adminDb.collection("student_directory").doc(nisHash).set({
      nis: "20261001",
      fullName: "Alice Fisika",
      gender: "P",
      classLevel: "XI",
      classRoom: "XI IPA 1",
      updatedBy: ADMIN_UID,
      updatedAt: now,
    })
  );

  // Student CANNOT list student_directory (prevents scraping)
  await assertFails(aliceDb.collection("student_directory").get());

  // Student CAN look up exact hashed NIS doc
  await assertSucceeds(aliceDb.collection("student_directory").doc(nisHash).get());

  // Student CANNOT activate SISWA_AKTIF with unregistered NIS
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("student_session").doc("active").set({
      userId: ALICE_UID,
      role: "SISWA_AKTIF",
      nis: "99999999",
      nisHash: fakeNisHash,
      fullName: "Fake",
      classLevel: "XI",
      classRoom: "XI IPA 1",
      updatedAt: now,
    })
  );

  // Student CANNOT forge a different classLevel than registered in student_directory
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("student_session").doc("active").set({
      userId: ALICE_UID,
      role: "SISWA_AKTIF",
      nis: "20261001",
      nisHash,
      fullName: "Alice Fisika",
      classLevel: "XII",
      classRoom: "XI IPA 1",
      updatedAt: now,
    })
  );

  // Valid registered NIS activation with gender, email, and photoUri succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("student_session").doc("active").set({
      userId: ALICE_UID,
      role: "SISWA_AKTIF",
      nis: "20261001",
      nisHash,
      fullName: "Alice Fisika",
      gender: "P",
      classLevel: "XI",
      classRoom: "XI IPA 1",
      email: "alice@student.sch.id",
      photoUri: "https://drive.google.com/uc?export=view&id=1AbCDef_234xyz",
      updatedAt: now,
    })
  );

  // Student can update their own profile email and photoUri on users/{uid}
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Fisika",
      email: "alice.baru@student.sch.id",
      photoUri: "https://drive.google.com/uc?export=view&id=1AbCDef_234xyz",
      totalXp: 100,
      completedModuleIds: ["x_besaran_1"],
      bookmarkedModuleIds: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Switching back to TAMU succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("student_session").doc("active").set({
      userId: ALICE_UID,
      role: "TAMU",
      nis: "",
      nisHash: "",
      fullName: "",
      gender: "",
      classLevel: "X",
      classRoom: "",
      email: "alice.baru@student.sch.id",
      photoUri: "",
      updatedAt: now,
    })
  );
});

test("Student presence, activity logs, and separated exam cheat logs: owner write-only logs, admin full read/delete, zero spoofing", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@student.sch.id",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@student.sch.id",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Alice writes her live presence (e.g., ULANGAN_AKTIF)
  await assertSucceeds(
    aliceDb.collection("student_presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@student.sch.id",
      nis: "20261001",
      fullName: "Alice Fisika",
      classLevel: "XI",
      classRoom: "XI IPA 1",
      photoUri: "https://example.com/alice.jpg",
      status: "ULANGAN_AKTIF",
      activeActivityTitle: "Ulangan Bab 1",
      cheatCount: 1,
      lastEventType: "MULAI_ULANGAN",
      lastEventDetail: "Memulai ulangan Bab 1",
      updatedAt: now,
    })
  );

  // Bob cannot list presences or overwrite Alice's presence
  await assertFails(bobDb.collection("student_presence").get());
  await assertFails(
    bobDb.collection("student_presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacked",
      email: "bob@student.sch.id",
      nis: "",
      fullName: "",
      classLevel: "X",
      classRoom: "",
      photoUri: "",
      status: "OFFLINE",
      activeActivityTitle: "",
      cheatCount: 0,
      lastEventType: "LOGOUT",
      lastEventDetail: "Fake",
      updatedAt: now,
    })
  );

  // Alice writes a profile photo change log and an exam cheat log
  await assertSucceeds(
    aliceDb.collection("student_logs").doc("log_photo_1").set({
      userId: ALICE_UID,
      nis: "20261001",
      studentName: "Alice Fisika",
      classLevel: "XI",
      classRoom: "XI IPA 1",
      email: "alice@student.sch.id",
      photoUri: "https://example.com/alice_new.jpg",
      eventType: "GANTI_FOTO",
      title: "Ganti Foto Profil",
      description: "Siswa memperbarui foto profil.",
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("exam_cheat_logs").doc("cheat_1").set({
      userId: ALICE_UID,
      nis: "20261001",
      studentName: "Alice Fisika",
      classLevel: "XI",
      classRoom: "XI IPA 1",
      email: "alice@student.sch.id",
      examModuleId: "xi_bab1|nis:20261001",
      examTitle: "Ulangan Bab 1",
      violationType: "PINDAH_APP_TAB",
      violationCount: 1,
      maxViolations: 3,
      autoSubmitted: false,
      description: "Keluar aplikasi atau berpindah tab saat ulangan berlangsung.",
      createdAt: now,
    })
  );

  // Alice cannot spoof Bob, cannot update or delete her own cheat log, and students cannot list logs
  await assertFails(
    aliceDb.collection("exam_cheat_logs").doc("cheat_spoof").set({
      userId: BOB_UID,
      nis: "20261002",
      studentName: "Bob",
      classLevel: "XI",
      classRoom: "XI IPA 1",
      email: "bob@student.sch.id",
      examModuleId: "xi_bab1",
      examTitle: "Ulangan Bab 1",
      violationType: "SPLIT_SCREEN",
      violationCount: 1,
      maxViolations: 3,
      autoSubmitted: false,
      description: "Spoof",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("exam_cheat_logs").doc("cheat_1").update({ violationCount: 0 }));
  await assertFails(aliceDb.collection("exam_cheat_logs").doc("cheat_1").delete());
  await assertFails(aliceDb.collection("student_logs").get());
  await assertFails(aliceDb.collection("exam_cheat_logs").get());

  // Admin can read all presence, activity logs, and separated cheat logs, and can delete logs
  await assertSucceeds(adminDb.collection("student_presence").get());
  await assertSucceeds(adminDb.collection("student_logs").get());
  await assertSucceeds(adminDb.collection("exam_cheat_logs").get());
  await assertSucceeds(adminDb.collection("exam_cheat_logs").doc("cheat_1").delete());
});

test("Client device auto-sync & client_reports without Google sign-in: allows public curriculum read and admin-only report reading", async () => {
  const crypto = require("node:crypto");
  const studioAdminDb = testEnv.authenticatedContext("studio_admin", {
    email: "studio08digital@gmail.com",
    email_verified: true,
  }).firestore();
  const anonClientDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@student.sch.id",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);
  const nisHash = crypto.createHash("sha256").update("nis:202601").digest("hex");

  await assertSucceeds(
    studioAdminDb.collection("student_directory").doc(nisHash).set({
      nis: "202601",
      fullName: "Andi Pratama",
      gender: "L",
      classLevel: "X",
      classRoom: "X IPA 1",
      updatedBy: "studio_admin",
      updatedAt: now,
    })
  );

  // Unauthenticated client can fetch public curriculum config & exact hashed NIS entry (list still denied)
  await assertSucceeds(anonClientDb.collection("materials").get());
  await assertSucceeds(anonClientDb.collection("questions").get());
  await assertSucceeds(anonClientDb.collection("student_directory").doc(nisHash).get());
  await assertFails(anonClientDb.collection("student_directory").get());
  await assertFails(anonClientDb.collection("students").get());

  // Client phone uploads consolidated student report with pending profile photo <nis>_<nama siswa>.jpg
  await assertSucceeds(
    anonClientDb.collection("client_reports").doc(nisHash).set({
      reportId: nisHash,
      clientDeviceId: "dev_abc123456789",
      role: "SISWA_AKTIF",
      nis: "202601",
      nisHash,
      fullName: "Andi Pratama",
      classLevel: "X",
      classRoom: "X IPA 1",
      email: "",
      photoUri: "file:///data/user/0/app/files/profile_photos/202601_Andi Pratama.jpg",
      photoFileName: "202601_Andi Pratama.jpg",
      photoDriveUrl: "",
      photoDriveStatus: "PENDING_UPLOAD",
      pendingPhotoBase64: "/9j/4AAQSkZJRgABAQ==",
      totalXp: 120,
      completedModulesCount: 2,
      completedModuleIds: ["x_bab1_1", "x_bab1_2"],
      notesCount: 1,
      assessmentCount: 1,
      bestQuizScore: 0,
      avgExamScore: 90,
      assessmentSummaries: ["Latihan: 90"],
      lastActivityTitle: "Menyelesaikan Latihan",
      updatedAtMillis: Date.now(),
      updatedAt: now,
    })
  );

  // Unauthenticated client and other students CANNOT read client_reports (privacy isolation)
  await assertFails(anonClientDb.collection("client_reports").get());
  await assertFails(aliceDb.collection("client_reports").get());
  await assertFails(aliceDb.collection("client_reports").doc(nisHash).get());

  // studio08digital@gmail.com Admin can read and update photoDriveUrl after uploading to Drive
  await assertSucceeds(studioAdminDb.collection("client_reports").get());
  await assertSucceeds(
    studioAdminDb.collection("client_reports").doc(nisHash).update({
      photoDriveUrl: "https://drive.google.com/uc?export=view&id=drive123",
      photoDriveStatus: "UPLOADED",
      pendingPhotoBase64: "",
      updatedAt: now,
    })
  );
});



