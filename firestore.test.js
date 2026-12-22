const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

test("Unauthenticated user cannot read or write any workspace path", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      userId: ALICE_UID,
      title: "Bad",
      category: "PERMANENT",
      recurrence: "DAILY",
      priority: "HIGH",
      completed: false,
      paused: false,
      archived: false,
      monthKey: "",
      streakCount: 0,
      bestStreak: 0,
      assignedAgent: "DAILY_TASK",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create/update profile and cannot list users or tamper immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Kabeesh",
      email: "kabeesh@example.com",
      activeMonthKey: "2026-12",
      approvalRequiredDefault: true,
      starterSeeded: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Kabeesh Dev",
      approvalRequiredDefault: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can CRUD permanent & monthly tasks, cross-user denied, @DocumentId rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Daily study for 30 minutes",
      description: "Focus on Kotlin and AI",
      category: "PERMANENT",
      recurrence: "DAILY",
      priority: "HIGH",
      completed: false,
      paused: false,
      archived: false,
      monthKey: "",
      streakCount: 0,
      bestStreak: 0,
      assignedAgent: "STUDY",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update toggling completion & streak
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: true,
      streakCount: 1,
      bestStreak: 1,
      lastCompletedDate: "2026-12-20",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Subcollection list works even when empty or populated
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get());

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject writing @DocumentId key `id`
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set({
      id: "task_2",
      userId: ALICE_UID,
      title: "Bad id field",
      category: "MONTHLY",
      recurrence: "NONE",
      priority: "LOW",
      completed: false,
      paused: false,
      archived: false,
      monthKey: "2026-12",
      streakCount: 0,
      bestStreak: 0,
      assignedAgent: "CAREER",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_future").set({
      userId: ALICE_UID,
      title: "Future timestamp",
      category: "MONTHLY",
      recurrence: "NONE",
      priority: "LOW",
      completed: false,
      paused: false,
      archived: false,
      monthKey: "2026-12",
      streakCount: 0,
      bestStreak: 0,
      assignedAgent: "CAREER",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Study milestones, integrations, and immutable chat messages follow rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studyMilestones").doc("brilliant_p1").set({
      userId: ALICE_UID,
      projectId: "brilliant_re",
      phaseNumber: 1,
      title: "Phase 1: Research",
      summary: "Analyze publicly observable UX",
      status: "IN_PROGRESS",
      notes: "Initial observations",
      deliverables: ["Define target audience"],
      completedDeliverables: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("integrations").doc("github").set({
      userId: ALICE_UID,
      platform: "GITHUB",
      handle: "kabeesh-dev",
      connectionStatus: "PROFILE_LINKED_ONLY",
      requireApproval: true,
      notes: "Personal repos",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatMessages").doc("msg_1").set({
      userId: ALICE_UID,
      agentId: "MANAGER",
      role: "USER",
      content: "Give me today's tasks.",
      requiresApproval: false,
      createdAt: created,
    })
  );

  // Chat messages are append-only (no update)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatMessages").doc("msg_1").update({
      content: "Tampered",
    })
  );
});

test("Personal memories enforce owner isolation, valid schema, and conflict metadata", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const hash = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

  const memPayload = {
    userId: ALICE_UID,
    category: "LEARNING_GOALS",
    title: "Finish Kotlin Coroutines",
    content: "Practice StateFlow and structured concurrency.",
    confidence: "CONFIRMED",
    source: "USER",
    tagsCsv: "kotlin,async",
    pinned: true,
    contentHash: hash,
    clientUpdatedAtMs: Date.now() - 5000,
    deleted: false,
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("personalMemories").doc("mem_1").set(memPayload));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("personalMemories").doc("mem_1").set(memPayload));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("personalMemories").get());

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("personalMemories").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("personalMemories").doc("mem_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("personalMemories").doc("mem_1").delete());

  // Owner partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("personalMemories").doc("mem_1").update({
      title: "Finish Kotlin Flow",
      contentHash: "a3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
      clientUpdatedAtMs: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / tampered userId
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("personalMemories").doc("mem_1").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("personalMemories").doc("mem_bad").set({
      ...memPayload,
      secretToken: "nope",
    })
  );
});

test("Practice flags are private, typed and scoped to the current catalog", async () => {
  const path = "users/" + ALICE_UID + "/practiceV1";
  const flags = testEnv.authenticatedContext(ALICE_UID).firestore().collection(path);
  await assertSucceeds(flags.doc("solved_11").set({value: true}));
  await assertSucceeds(flags.doc("search_2").set({value: true}));
  await assertSucceeds(flags.doc("review_0").set({value: true}));
  await assertSucceeds(flags.doc("review_0").set({value: false}));
  await assertSucceeds(flags.get());
  await assertFails(flags.doc("solved_11").set({value: false}));
  await assertFails(flags.doc("search_3").set({value: true}));
  await assertFails(flags.doc("review_12").set({value: true}));
  await assertFails(flags.doc("review_1").set({value: "yes"}));
  await assertFails(flags.doc("review_1").set({value: true, xp: 100}));
  await assertFails(flags.doc("solved_11").delete());
  for (const other of [testEnv.authenticatedContext(BOB_UID), testEnv.unauthenticatedContext()]) {
    const forbidden = other.firestore().collection(path);
    await assertFails(forbidden.get());
    await assertFails(forbidden.doc("review_1").set({value: true}));
  }
});
