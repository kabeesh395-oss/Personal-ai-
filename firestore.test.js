const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const { serverTimestamp } = require("firebase/firestore");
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

function profile(activeMonthKey) {
  return {
    userId: ALICE_UID,
    displayName: "Kabeesh",
    email: "kabeesh@example.com",
    activeMonthKey,
    approvalRequiredDefault: true,
    starterSeeded: false,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

const invalidMonths = ["2026-00", "2026-13", "2026-99", "2026-1", "2026/01", "20x6-01", "2026-01 ", 202601, null];

test("Profile creation rejects invalid months and accepts December", async () => {
  const ref = testEnv.authenticatedContext(ALICE_UID).firestore().collection("users").doc(ALICE_UID);
  for (const key of invalidMonths) {
    await assertFails(ref.set(profile(key)));
  }
  await assertSucceeds(ref.set(profile("2026-12")));
});

test("Profile rollover rejects invalid keys and accepts every month from 01 to 12", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = db.collection("users").doc(ALICE_UID);
  await assertSucceeds(ref.set(profile("2026-12")));
  const rollover = activeMonthKey => db.batch().update(ref, { activeMonthKey, updatedAt: serverTimestamp() }).commit();
  for (const key of invalidMonths) {
    await assertFails(rollover(key));
  }
  assert.equal((await ref.get()).get("activeMonthKey"), "2026-12");
  for (let month = 1; month <= 12; month++) {
    await assertSucceeds(rollover(`2027-${String(month).padStart(2, "0")}`));
  }
});

test("Owner can create/update profile and cannot list users or tamper immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(profile("2026-12")));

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

function milestones(db) {
  return db.collection("users").doc(ALICE_UID).collection("studyMilestones");
}

function milestoneSeed() {
  return {
    userId: ALICE_UID,
    projectId: "brilliant_re",
    phaseNumber: 1,
    title: "Phase 1: Research",
    summary: "Analyze publicly observable UX",
    status: "NOT_STARTED",
    notes: "",
    deliverables: ["Define target audience", "Map user journeys"],
    completedDeliverables: [],
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

test("Owner can seed, sync and reload study progress in phase order", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = milestones(db).doc("brilliant_p1");
  const seed = milestoneSeed();
  const batch = db.batch();
  batch.set(ref, seed);
  batch.set(milestones(db).doc("brilliant_p2"), { ...seed, phaseNumber: 2, title: "Phase 2: UI/UX Analysis" });
  await assertSucceeds(batch.commit());
  await assertSucceeds(ref.update({
    status: "IN_PROGRESS",
    notes: "Started",
    completedDeliverables: seed.deliverables.slice(0, 1),
    updatedAt: serverTimestamp(),
  }));
  await assertSucceeds(ref.update({
    status: "COMPLETED",
    notes: "Finished",
    completedDeliverables: seed.deliverables,
    updatedAt: serverTimestamp(),
  }));

  const secondDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const result = await assertSucceeds(milestones(secondDb).orderBy("phaseNumber").get());
  assert.deepEqual(result.docs.map(doc => doc.id), ["brilliant_p1", "brilliant_p2"]);
  const saved = result.docs[0].data();
  assert.equal(saved.status, "COMPLETED");
  assert.equal(saved.notes, "Finished");
  assert.deepEqual(saved.completedDeliverables, seed.deliverables);
});

test("Other users and anonymous clients cannot read or change study milestones", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(milestones(db).doc("brilliant_p1").set(milestoneSeed()));
  for (const context of [testEnv.authenticatedContext(BOB_UID), testEnv.unauthenticatedContext()]) {
    const collection = milestones(context.firestore());
    const ref = collection.doc("brilliant_p1");
    await assertFails(collection.orderBy("phaseNumber").get());
    await assertFails(ref.get());
    await assertFails(collection.doc("new_phase").set(milestoneSeed()));
    await assertFails(ref.update({ status: "COMPLETED" }));
    await assertFails(ref.delete());
  }
});

test("Study sync rejects changed identity, invalid progress and extra fields", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = milestones(db).doc("brilliant_p1");
  await assertFails(ref.set({ ...milestoneSeed(), userId: BOB_UID }));
  await assertFails(ref.set({ ...milestoneSeed(), id: ref.id }));
  await assertSucceeds(ref.set(milestoneSeed()));
  for (const change of [
    { userId: BOB_UID }, { projectId: "other" }, { phaseNumber: 2 }, { createdAt: new Date(0) },
    { status: "INVALID" }, { notes: "x".repeat(4001) }, { completedDeliverables: Array(21).fill("x") },
    { completedDeliverables: [42] }, { id: ref.id }, { updatedAt: new Date(Date.now() + 60000) },
  ]) {
    await assertFails(ref.update(change));
  }
});

for (const field of ["deliverables", "completedDeliverables"]) {
  test(`${field} accepts 0 to 20 strings and rejects non-strings on create and update`, async () => {
    const db = testEnv.authenticatedContext(ALICE_UID).firestore();
    const ref = milestones(db).doc("brilliant_p1");
    const items = Array.from({ length: 20 }, (_, i) => `Item ${i + 1}`);
    const invalidLists = [
      ["First", 42],
      [...items.slice(0, 19), null],
      [...items, "Too many"],
      "not a list",
    ];
    for (const value of invalidLists) {
      await assertFails(ref.set({ ...milestoneSeed(), [field]: value }));
    }
    await assertSucceeds(ref.set({ ...milestoneSeed(), deliverables: items, completedDeliverables: items }));
    for (const value of invalidLists) {
      await assertFails(ref.update({ [field]: value }));
    }
    for (let index = 0; index < items.length; index++) {
      const mixed = items.slice();
      mixed[index] = false;
      await assertFails(ref.update({ [field]: mixed }));
    }
    assert.deepEqual((await ref.get()).get(field), items);
    await assertSucceeds(ref.update({ [field]: [] }));
  });
}

test("Integrations and immutable chat messages follow rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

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
