const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_player_1";
const BOB_UID = "bob_player_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, createdAt, updatedAt) {
  return {
    userId: uid,
    displayName: "NeonPlayer",
    bestScore: 12500,
    bestLines: 48,
    maxLevel: 6,
    gamesPlayed: 3,
    totalLines: 112,
    totalTetrises: 4,
    totalTSpins: 2,
    soundEnabled: true,
    hapticsEnabled: true,
    ghostPieceEnabled: true,
    createdAt,
    updatedAt,
  };
}

function validRunPayload(uid, createdAt) {
  return {
    userId: uid,
    score: 12500,
    lines: 48,
    level: 6,
    tetrises: 4,
    tSpins: 2,
    maxCombo: 5,
    durationSec: 215,
    mode: "MARATHON",
    createdAt,
  };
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

test("Unauthenticated user cannot read or write profiles or runs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now, now)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("runs").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_1").set(validRunPayload(ALICE_UID, now)));
});

test("Authenticated owner can create and update own profile with allowed action keys", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created, created))
  );

  // Action 1: Update stats
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bestScore: 24000,
      bestLines: 75,
      maxLevel: 9,
      gamesPlayed: 4,
      totalLines: 187,
      totalTetrises: 7,
      totalTSpins: 3,
      updatedAt: updated,
    })
  );

  // Action 2: Update preferences
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      soundEnabled: false,
      hapticsEnabled: true,
      ghostPieceEnabled: false,
      updatedAt: updated,
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: updated,
    })
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacker",
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "FuturePlayer",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated owner can create, list, and delete runs, but cannot update immutable runs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 2000);

  // Empty subcollection list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").orderBy("createdAt", "desc").limit(20).get()
  );

  // Create valid run (no @DocumentId id field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_1").set(validRunPayload(ALICE_UID, created))
  );

  // Reject @DocumentId "id" field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_2").set({
      id: "run_2",
      ...validRunPayload(ALICE_UID, created),
    })
  );

  // Reject invalid mode
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_3").set({
      ...validRunPayload(ALICE_UID, created),
      mode: "CHEAT_MODE",
    })
  );

  // Reject updating immutable run
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_1").update({
      score: 9999999,
    })
  );

  // Delete own run succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_1").delete()
  );
});

test("Cross-user isolation prevents reading or writing another user's profile or runs", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, created, created));
    await db.collection("users").doc(BOB_UID).collection("runs").doc("bob_run_1").set(validRunPayload(BOB_UID, created));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ bestScore: 0, updatedAt: created }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("runs").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("runs").doc("bob_run_1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("runs").doc("bob_run_2").set(validRunPayload(ALICE_UID, created)));
});
