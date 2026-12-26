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
const ADMIN_UID = "ryan_admin_uid";
const ADMIN_EMAIL = "work.ryan.wright@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated user: cannot read or list user profiles or shifts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("shifts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("rate_settings").get());
});

test("Authenticated user: can create and read own profile with valid schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Client",
      email: "alice@example.com",
      role: "CLIENT",
      createdAt: pastTimestamp(),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
});

test("Privilege escalation: regular user cannot self-assign ADMIN role", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob Hacker",
      email: "bob@example.com",
      role: "ADMIN",
      createdAt: pastTimestamp(),
    })
  );
});

test("Shadow update test: extra unknown ghost field rejected on profile create", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Client",
      email: "alice@example.com",
      role: "CLIENT",
      isSuperUser: true,
      createdAt: pastTimestamp(),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's shifts or rates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shifts").doc("shift_1").set({
      userId: ALICE_UID,
      localId: 1,
      employeeName: "Michael",
      siteName: "Oak Valley",
      clockInTime: 1700000000000,
      clockOutTime: 1700014400000,
      breakMinutes: 30,
      isGeofenceVerified: true,
      workSummary: "Installed faucet",
      status: "PENDING",
      createdAt: pastTimestamp(),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("shifts").doc("shift_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("shifts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("rate_settings").doc("default").get());
});

test("Terminal state lock: non-admin cannot modify an APPROVED shift, while verified admin can", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const shiftRef = aliceDb.collection("users").doc(ALICE_UID).collection("shifts").doc("shift_approved");

  await assertSucceeds(
    shiftRef.set({
      userId: ALICE_UID,
      localId: 2,
      employeeName: "Michael",
      siteName: "Apex Tower",
      clockInTime: 1700000000000,
      clockOutTime: 1700014400000,
      breakMinutes: 30,
      isGeofenceVerified: true,
      workSummary: "Replaced GFCI outlet",
      status: "APPROVED",
      createdAt: pastTimestamp(),
    })
  );

  // Regular user cannot update APPROVED shift
  await assertFails(
    shiftRef.update({
      workSummary: "Tampered summary",
      updatedAt: pastTimestamp(1000),
    })
  );

  // Verified Admin can update
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("shifts").doc("shift_approved").update({
      adminNote: "Verified by Ryan",
      updatedAt: pastTimestamp(1000),
    })
  );
});

test("Email spoofing guard: unverified admin email cannot access another user's records", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rate_settings").doc("handyman_rates").set({
      userId: ALICE_UID,
      plumbingRate: 85.0,
      electricalRate: 95.0,
      carpentryRate: 80.0,
      exteriorRate: 75.0,
      dispatchFee: 45.0,
      createdAt: pastTimestamp(),
    })
  );

  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofedAdminDb.collection("users").doc(ALICE_UID).collection("rate_settings").doc("handyman_rates").get());
});
