const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_vansh";
const ADMIN_EMAIL = "vanshsharmaji8126@gmail.com";
const ALICE_UID = "student_alice";
const ALICE_EMAIL = "alice.student@gmail.com";
const BOB_UID = "student_bob";
const BOB_EMAIL = "bob.student@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function adminDb() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
}

function unverifiedAdminDb() {
  return testEnv.authenticatedContext("spoof_admin", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
}

function anonymousDb() {
  return testEnv.authenticatedContext("anon_user", {
    firebase: { sign_in_provider: "anonymous" },
  }).firestore();
}

function studentDb(uid, email) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  }).firestore();
}

function sampleMockPayload(published = true) {
  return {
    title: "SSC CGL Mini Mock",
    examCategory: "SSC",
    durationMinutes: 10,
    positiveMarks: 2,
    negativeMarks: 0.5,
    cutoffMarks: 1,
    nearMargin: 0.5,
    instructions: "Read carefully",
    published,
    questions: [
      {
        id: "q1",
        subject: "Maths",
        textEn: "2 + 2 = ?",
        textHi: "2 + 2 = ?",
        optionsEn: ["3", "4", "5", "6"],
        optionsHi: ["3", "4", "5", "6"],
        correctOptionIndex: 1,
        explanationEn: "Simple addition",
        explanationHi: "सरल जोड़",
      },
    ],
    createdAt: pastDate(10000),
    updatedAt: pastDate(10000),
  };
}

test("Unauthenticated and anonymous users are blocked from all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const anon = anonymousDb();
  for (const db of [unauth, anon]) {
    await assertFails(db.collection("users").doc(ALICE_UID).get());
    await assertFails(db.collection("mockTests").where("published", "==", true).get());
    await assertFails(db.collection("notes").where("published", "==", true).get());
    await assertFails(db.collection("vocabWords").where("published", "==", true).get());
    await assertFails(db.collection("notifications").get());
    await assertFails(db.collection("notices").get());
    await assertFails(db.collection("magazines").get());
    await assertFails(db.collection("scores").get());
    await assertFails(db.collection("attempts").where("studentId", "==", ALICE_UID).get());
  }
});

test("Email spoofing attack (unverified admin email) is blocked", async () => {
  const spoofDb = unverifiedAdminDb();
  await assertFails(spoofDb.collection("mockTests").doc("mock-1").set(sampleMockPayload(true)));
  await assertFails(spoofDb.collection("vocabWords").doc("v1").set({ word: "A", meaning: "B", example: "C", published: true }));
  await assertFails(spoofDb.collection("notices").doc("n1").set({ title: "Notice" }));
  await assertFails(spoofDb.collection("magazines").doc("m1").set({ title: "Mag" }));
  await assertFails(spoofDb.collection("users").get());
});

test("Student profile isolation and role protection", async () => {
  const alice = studentDb(ALICE_UID, ALICE_EMAIL);
  const bob = studentDb(BOB_UID, BOB_EMAIL);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: ALICE_EMAIL,
      role: "STUDENT",
      fullName: "Alice",
      phone: "9876543210",
      targetExam: "SSC",
      preferredLanguage: "BILINGUAL",
      cityState: "Jaipur, Rajasthan",
      onboardingCompleted: true,
      bookmarkedNoteIds: [],
      readNotificationIds: [],
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    })
  );

  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      email: BOB_EMAIL,
      role: "ADMIN",
      fullName: "Bob",
      targetExam: "SSC",
      preferredLanguage: "ENGLISH",
      onboardingCompleted: false,
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    })
  );

  await assertFails(alice.collection("users").doc(ALICE_UID).update({ role: "ADMIN", updatedAt: pastDate(1000) }));
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").get());
  await assertSucceeds(adminDb().collection("users").get());
});

test("Admin manages vocabWords, notices, magazines, scheduled notifications, notes, and mocks", async () => {
  const admin = adminDb();
  const alice = studentDb(ALICE_UID, ALICE_EMAIL);

  // Mocks with cutoffMarks/nearMargin
  await assertSucceeds(admin.collection("mockTests").doc("mock-pub").set(sampleMockPayload(true)));
  await assertSucceeds(admin.collection("mockTests").doc("mock-draft").set(sampleMockPayload(false)));
  await assertSucceeds(alice.collection("mockTests").where("published", "==", true).get());
  await assertFails(alice.collection("mockTests").doc("mock-draft").get());

  // Notes with examName, chapter, storagePath
  await assertSucceeds(
    admin.collection("notes").doc("note-1").set({
      title: "Polity Notes",
      subject: "Polity",
      examCategory: "SSC",
      examName: "SSC CGL",
      chapter: "Constitution",
      summary: "Summary",
      content: "",
      fileName: "polity.pdf",
      fileUrl: "",
      storagePath: "notes/abc-polity.pdf",
      fileType: "PDF",
      published: true,
      uploadedAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(alice.collection("notes").where("published", "==", true).get());
  await assertFails(alice.collection("notes").get());

  // VocabWords
  await assertSucceeds(
    admin.collection("vocabWords").doc("v1").set({
      word: "Resilient",
      meaning: "Able to recover quickly",
      example: "She is resilient under pressure.",
      emoji: "💪",
      published: true,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(alice.collection("vocabWords").where("published", "==", true).get());
  await assertFails(alice.collection("vocabWords").get());
  await assertFails(alice.collection("vocabWords").doc("v1").delete());

  // Notices
  await assertSucceeds(
    admin.collection("notices").doc("nt1").set({
      title: "SSC CGL 2026 Notification",
      desc: "Apply online",
      link: "https://ssc.gov.in",
      lastDate: "2026-12-31",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertFails(
    admin.collection("notices").doc("nt-bad").set({
      title: "Bad link",
      link: "javascript:alert(1)",
    })
  );
  await assertSucceeds(alice.collection("notices").get());
  await assertFails(alice.collection("notices").doc("nt1").delete());

  // Magazines
  await assertSucceeds(
    admin.collection("magazines").doc("mg1").set({
      title: "Current Affairs Dec 2026",
      month: "December 2026",
      fileUrl: "",
      storagePath: "magazines/dec2026.pdf",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(alice.collection("magazines").get());
  await assertFails(alice.collection("magazines").doc("mg1").delete());

  // Scheduled notification with future endAt allowed
  await assertSucceeds(
    admin.collection("notifications").doc("notif-sched").set({
      title: "Scheduled Alert",
      message: "Test starts soon",
      category: "Exam Alert",
      pinned: false,
      startAt: pastDate(5000),
      endAt: new Date(Date.now() + 86400000),
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(alice.collection("notifications").get());
});

test("Attempts with analytics maps & scores collection enforce isolation and rank reads", async () => {
  const admin = adminDb();
  const alice = studentDb(ALICE_UID, ALICE_EMAIL);
  const bob = studentDb(BOB_UID, BOB_EMAIL);

  await assertSucceeds(admin.collection("mockTests").doc("mock-1").set(sampleMockPayload(true)));

  await assertSucceeds(
    alice.collection("attempts").doc("att-1").set({
      mockId: "mock-1",
      mockTitle: "SSC CGL Mini Mock",
      studentId: ALICE_UID,
      studentName: "Alice",
      studentEmail: ALICE_EMAIL,
      responses: { q1: 1 },
      score: 2,
      totalMarks: 2,
      accuracyPercent: 100,
      attemptedCount: 1,
      correctCount: 1,
      incorrectCount: 0,
      unattemptedCount: 0,
      timeSpentSeconds: 45,
      language: "ENGLISH",
      subjectStats: { Maths: { c: 1, w: 0, u: 0, t: 1, time: 45 } },
      topicStats: { Maths: { w: 0, n: 1, s: "Maths" } },
      questionTimes: { q1: 45 },
      submittedAt: pastDate(1000),
    })
  );
  await assertFails(bob.collection("attempts").doc("att-1").get());
  await assertFails(alice.collection("attempts").doc("att-1").update({ score: 99 }));

  // Scores: owner creates own doc matching {mockId}_{uid}; others can read for rank/percentile, NOT overwrite!
  await assertSucceeds(
    alice.collection("scores").doc(`mock-1_${ALICE_UID}`).set({
      mockId: "mock-1",
      studentId: ALICE_UID,
      score: 2,
      totalMarks: 2,
      submittedAt: pastDate(1000),
    })
  );
  // Wrong doc ID rejected
  await assertFails(
    alice.collection("scores").doc("wrong_id").set({
      mockId: "mock-1",
      studentId: ALICE_UID,
      score: 2,
      totalMarks: 2,
      submittedAt: pastDate(1000),
    })
  );
  // Cross-user overwrite rejected
  await assertFails(
    bob.collection("scores").doc(`mock-1_${ALICE_UID}`).set({
      mockId: "mock-1",
      studentId: ALICE_UID,
      score: 0,
      totalMarks: 2,
      submittedAt: pastDate(500),
    })
  );
  // Signed-in peer CAN read scores for rank/percentile
  await assertSucceeds(bob.collection("scores").where("mockId", "==", "mock-1").get());
});

test("Extended vocabWords, vocabQuizzes, vocabAttempts, vocabScores, and pushTokens enforce access control", async () => {
  const admin = adminDb();
  const alice = studentDb(ALICE_UID, ALICE_EMAIL);
  const bob = studentDb(BOB_UID, BOB_EMAIL);

  await assertSucceeds(
    admin.collection("vocabWords").doc("v-rich").set({
      word: "Ubiquitous",
      meaning: "Present everywhere",
      meaningEn: "Present everywhere",
      meaningHi: "सर्वव्यापी",
      example: "Smartphones are ubiquitous.",
      exampleEn: "Smartphones are ubiquitous.",
      exampleHi: "स्मार्टफोन सर्वव्यापी हैं।",
      synonym: "Omnipresent",
      antonym: "Rare",
      trick: "Ubi = everywhere",
      emoji: "🌍",
      examTags: ["SSC", "CDS"],
      publishDate: "2026-12-20",
      objectKey: "materials/abc-vocab.png",
      storagePath: "materials/abc-vocab.png",
      fileName: "vocab.png",
      fileType: "image/png",
      fileSize: 20480,
      published: true,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertFails(alice.collection("vocabWords").doc("v-rich").update({ word: "Hacked" }));

  // Vocab quiz
  await assertSucceeds(
    admin.collection("vocabQuizzes").doc("vq1").set({
      title: "Daily Vocab Quiz",
      publishDate: "2026-12-20",
      durationMinutes: 10,
      positiveMarks: 2,
      negativeMarks: 0.5,
      published: true,
      questions: [
        {
          id: "vq_1",
          word: "Ubiquitous",
          textEn: "Choose synonym of Ubiquitous",
          textHi: "Ubiquitous का समानार्थी चुनें",
          optionsEn: ["Rare", "Omnipresent", "Tiny", "Slow"],
          optionsHi: ["दुर्लभ", "सर्वव्यापी", "छोटा", "धीमा"],
          correctOptionIndex: 1,
          explanationEn: "Ubiquitous means present everywhere.",
          explanationHi: "Ubiquitous का अर्थ सर्वव्यापी होता है।",
        },
      ],
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertSucceeds(alice.collection("vocabQuizzes").where("published", "==", true).get());
  await assertFails(alice.collection("vocabQuizzes").doc("vq1").delete());

  // Vocab attempt isolation
  await assertSucceeds(
    alice.collection("vocabAttempts").doc("va1").set({
      quizId: "vq1",
      quizTitle: "Daily Vocab Quiz",
      studentId: ALICE_UID,
      studentName: "Alice",
      studentEmail: ALICE_EMAIL,
      responses: { vq_1: 1 },
      score: 2,
      totalMarks: 2,
      accuracyPercent: 100,
      attemptPercent: 100,
      attemptedCount: 1,
      correctCount: 1,
      incorrectCount: 0,
      unattemptedCount: 0,
      timeSpentSeconds: 20,
      wrongWords: [],
      language: "ENGLISH",
      submittedAt: pastDate(1000),
    })
  );
  await assertFails(bob.collection("vocabAttempts").doc("va1").get());
  await assertSucceeds(alice.collection("vocabAttempts").where("studentId", "==", ALICE_UID).get());

  // Vocab scores rank read
  await assertSucceeds(
    alice.collection("vocabScores").doc(`vq1_${ALICE_UID}`).set({
      quizId: "vq1",
      studentId: ALICE_UID,
      score: 2,
      totalMarks: 2,
      submittedAt: pastDate(1000),
    })
  );
  await assertSucceeds(bob.collection("vocabScores").where("quizId", "==", "vq1").get());
  await assertFails(
    bob.collection("vocabScores").doc(`vq1_${ALICE_UID}`).set({
      quizId: "vq1",
      studentId: ALICE_UID,
      score: 0,
      totalMarks: 2,
      submittedAt: pastDate(500),
    })
  );

  // User weakVocabWords & fcmTokens self-update allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: ALICE_EMAIL,
      role: "STUDENT",
      fullName: "Alice",
      targetExam: "SSC",
      preferredLanguage: "BILINGUAL",
      onboardingCompleted: true,
      weakVocabWords: ["Ubiquitous"],
      fcmTokens: ["tok_abc"],
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      weakVocabWords: [],
      fcmTokens: ["tok_xyz"],
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      fcmTokens: ["spoof"],
      updatedAt: pastDate(500),
    })
  );
});
