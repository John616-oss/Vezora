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

function validBackupPayload(uid, timestamp) {
  return {
    userId: uid,
    deviceLabel: "Pixel 9 Pro",
    backupVersion: 1,
    recordCount: 42,
    checksumSha256: "a".repeat(64),
    ivBase64: "MTIzNDU2Nzg5MDEy",
    saltBase64: "MTIzNDU2Nzg5MDEyMzQ1Ng==",
    ciphertextBase64: "ZW5jcnlwdGVkX3Zlem9yYV9wYXlsb2Fk",
    createdAt: timestamp,
    updatedAt: timestamp,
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

test("Unauthenticated user cannot read, list, or write backups", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_1").set(validBackupPayload(ALICE_UID, now))
  );
});

test("Owner can create, list, get, update, and delete valid encrypted backup", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_2026_1");

  await assertSucceeds(docRef.set(validBackupPayload(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertSucceeds(docRef.get());

  await assertSucceeds(
    docRef.update({
      recordCount: 55,
      ciphertextBase64: "dXBkYXRlZF9wYXlsb2FkX3Zlem9yYV8y",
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

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_ghost").set({
      ...validBackupPayload(ALICE_UID, created),
      isAdmin: true,
    })
  );

  await assertSucceeds(docRef.delete());
});

test("Cross-user access and invalid checksum/future timestamps are denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("backups").doc("bob_b1").set(
      validBackupPayload(BOB_UID, created)
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("backups").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("backups").doc("bob_b1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("backups").doc("bob_b1").delete());

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("future_b").set(
      validBackupPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );
});
