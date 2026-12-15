const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user cannot read or write memories or conversations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("memories").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .doc("mem_1")
      .set({
        userId: ALICE_UID,
        title: "Preferred Language",
        content: "User prefers Hindi voice responses.",
        category: "PREFERENCE",
        source: "USER",
        approved: true,
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Owner can create, update, list, and delete valid memory documents", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const docRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("memories")
    .doc("mem_001");

  await assertSucceeds(
    docRef.set({
      userId: ALICE_UID,
      title: "Morning Briefing",
      content: "Remind me about weather at 8 AM.",
      category: "ROUTINE",
      source: "USER",
      approved: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").get()
  );

  await assertSucceeds(
    docRef.update({
      title: "Morning Briefing Updated",
      content: "Remind me about weather and top news at 8 AM.",
      category: "PREFERENCE",
      approved: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field or @DocumentId 'id' field
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .doc("mem_002")
      .set({
        id: "mem_002",
        userId: ALICE_UID,
        title: "Ghost ID",
        content: "Should fail because @DocumentId id is forbidden",
        category: "FACT",
        source: "USER",
        approved: true,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(docRef.delete());
});

test("Cross-user access and invalid category or future timestamps are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const nowPast = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .set({
        userId: ALICE_UID,
        title: "Hindi Weather Chat",
        summary: "Checked weather and reminders.",
        messageCount: 4,
        createdAt: nowPast,
        updatedAt: nowPast,
      })
  );

  // Bob cannot read or write Alice's conversations or memories
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .doc("mem_future")
      .set({
        userId: ALICE_UID,
        title: "Future",
        content: "Clock skew attack",
        category: "FACT",
        source: "USER",
        approved: true,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Invalid enum category rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .doc("mem_bad_cat")
      .set({
        userId: ALICE_UID,
        title: "Bad Category",
        content: "Invalid category",
        category: "PASSWORD",
        source: "USER",
        approved: true,
        createdAt: nowPast,
        updatedAt: nowPast,
      })
  );
});
