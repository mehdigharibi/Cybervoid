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

function buildValidProfile(uid, ts) {
  return {
    userId: uid,
    callsign: "agent",
    xp: 25,
    streak: 1,
    rankTitle: "SCRIPT KIDDIE",
    completedMissions: [],
    completedModules: [],
    unlockedBadges: [],
    commandsExecuted: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildValidProgress(uid, missionId, ts) {
  return {
    userId: uid,
    missionId: missionId,
    currentStepIndex: 0,
    solvedSteps: 0,
    completed: false,
    discoveredNodes: 1,
    lastCommand: "",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user: cannot read or write profile or missionProgress", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(buildValidProfile(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("missionProgress").get()
  );
});

test("Authenticated owner: valid AgentProfile create & partial update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildValidProfile(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      xp: 75,
      rankTitle: "SCRIPT KIDDIE",
      commandsExecuted: 3,
      unlockedBadges: ["first_recon"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      xp: 100,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated owner: valid MissionProgress create, update, and list query succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("missionProgress")
      .doc("SIM_UNIT_01")
      .set(buildValidProgress(ALICE_UID, "SIM_UNIT_01", created))
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("missionProgress")
      .doc("SIM_UNIT_01")
      .update({
        currentStepIndex: 1,
        solvedSteps: 1,
        discoveredNodes: 2,
        lastCommand: "nmap -sV blog.lab",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // List subcollection succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("missionProgress").get()
  );

  // Reject @DocumentId 'id' leakage in create payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("missionProgress")
      .doc("SIM_UNIT_02")
      .set({
        id: "SIM_UNIT_02",
        ...buildValidProgress(ALICE_UID, "SIM_UNIT_02", created),
      })
  );
});

test("Cross-user isolation: Bob cannot read, list, or modify Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const ts = new Date(Date.now() - 10000);
    await context.firestore().collection("users").doc(ALICE_UID).set(buildValidProfile(ALICE_UID, ts));
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("missionProgress")
      .doc("SIM_UNIT_01")
      .set(buildValidProgress(ALICE_UID, "SIM_UNIT_01", ts));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ xp: 999, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("missionProgress").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("missionProgress")
      .doc("SIM_UNIT_01")
      .update({ completed: true, updatedAt: new Date(Date.now() - 500) })
  );
});
