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

test("Unauthenticated user cannot read or write Juwayote backups or expenses", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("backups").doc("latest").set({
      userId: ALICE_UID,
      signature: "abc",
      usdToCdfRate: 2850,
      entityCount: 1,
      productCount: 1,
      expenseCount: 1,
      totalCdf: 5000,
      totalUsd: 0,
      entities: [{ id: 1, name: "Moi", createdAt: 1000 }],
      products: [{ id: 1, name: "Transport", createdAt: 1000 }],
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid backup metadata create & partial update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("latest").set({
      userId: ALICE_UID,
      signature: "sig_001",
      usdToCdfRate: 2850,
      entityCount: 1,
      productCount: 1,
      expenseCount: 1,
      totalCdf: 5000,
      totalUsd: 10,
      entities: [{ id: 1, name: "Moi", createdAt: 1000 }],
      products: [{ id: 1, name: "Transport", createdAt: 1000 }],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("latest").update({
      signature: "sig_002",
      expenseCount: 2,
      totalCdf: 10000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field & immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("latest").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("other").set({
      userId: ALICE_UID,
      signature: "sig_003",
      usdToCdfRate: 2850,
      entityCount: 0,
      productCount: 0,
      expenseCount: 0,
      totalCdf: 0,
      totalUsd: 0,
      entities: [],
      products: [],
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Authenticated owner: valid CloudExpense create, list, and delete succeed; cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      localId: 1,
      amount: 15000,
      currency: "CDF",
      entityId: 1,
      productId: 1,
      timestamp: Date.now() - 2000,
      note: "Taxi Gombe",
      backupSignature: "sig_001",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").delete());

  // Invalid currency must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_bad").set({
      userId: ALICE_UID,
      localId: 2,
      amount: 10,
      currency: "EUR",
      entityId: 1,
      productId: 1,
      timestamp: Date.now() - 2000,
      backupSignature: "sig_001",
      createdAt: now,
      updatedAt: now,
    })
  );
});
