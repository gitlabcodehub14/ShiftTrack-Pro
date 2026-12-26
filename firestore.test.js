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

test("Workspace invitation: only the invited verified email can redeem the code", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const inviteRef = adminDb.collection("workspace_invites").doc("EMP-INVITE-ONE");
  await assertSucceeds(
    inviteRef.set({
      workspaceId: ADMIN_UID,
      role: "EMPLOYEE",
      localId: 7,
      targetName: "Alex Employee",
      email: "alex@example.com",
      usedBy: "",
      createdAt: pastTimestamp(),
      expiresAt: new Date(Date.now() + 60_000),
    })
  );

  const wrongEmailDb = testEnv.authenticatedContext("wrong_uid", {
    email: "wrong@example.com",
    email_verified: true,
  }).firestore();
  const wrongInviteRef = wrongEmailDb.collection("workspace_invites").doc("EMP-INVITE-ONE");
  await assertFails(
    wrongEmailDb.runTransaction(async (transaction) => {
      const invite = await transaction.get(wrongInviteRef);
      const memberRef = wrongEmailDb.collection("workspace_members").doc("wrong@example.com");
      await transaction.get(memberRef);
      transaction.set(memberRef, {
        workspaceId: ADMIN_UID,
        authUid: "wrong_uid",
        email: "wrong@example.com",
        role: "EMPLOYEE",
        localId: 7,
        displayName: "Alex Employee",
        inviteCode: invite.id,
        createdAt: pastTimestamp(),
      });
      transaction.update(wrongInviteRef, { usedBy: "wrong_uid", usedAt: pastTimestamp() });
    })
  );

  const employeeDb = testEnv.authenticatedContext("employee_uid", {
    email: "alex@example.com",
    email_verified: true,
  }).firestore();
  const employeeInviteRef = employeeDb.collection("workspace_invites").doc("EMP-INVITE-ONE");
  await assertSucceeds(
    employeeDb.runTransaction(async (transaction) => {
      const invite = await transaction.get(employeeInviteRef);
      const memberRef = employeeDb.collection("workspace_members").doc("alex@example.com");
      await transaction.get(memberRef);
      transaction.set(memberRef, {
        workspaceId: ADMIN_UID,
        authUid: "employee_uid",
        email: "alex@example.com",
        role: invite.get("role"),
        localId: invite.get("localId"),
        displayName: invite.get("targetName"),
        inviteCode: invite.id,
        createdAt: pastTimestamp(),
      });
      transaction.update(employeeInviteRef, {
        usedBy: "employee_uid",
        usedAt: pastTimestamp(),
      });
    })
  );
});

test("Workspace employee: sees only own shifts and cannot approve them", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const users = adminDb.collection("users").doc(ADMIN_UID);
  await assertSucceeds(
    users.collection("job_sites").doc("site_1").set({
      userId: ADMIN_UID,
      localId: 1,
      name: "Pine St",
      clientName: "Oak Valley",
      latitude: 37.7749,
      longitude: -122.4194,
      radiusMeters: 100,
      hourlyBillRate: 85,
      active: true,
      createdAt: pastTimestamp(),
    })
  );
  await assertSucceeds(
    users.collection("employees").doc("employee_7").set({
      userId: ADMIN_UID,
      localId: 7,
      displayName: "Alex Employee",
      email: "alex@example.com",
      hourlyPayRate: 30,
      active: true,
    })
  );

  const inviteRef = adminDb.collection("workspace_invites").doc("EMP-INVITE-TWO");
  await assertSucceeds(
    inviteRef.set({
      workspaceId: ADMIN_UID,
      role: "EMPLOYEE",
      localId: 7,
      targetName: "Alex Employee",
      email: "alex@example.com",
      usedBy: "",
      createdAt: pastTimestamp(),
      expiresAt: new Date(Date.now() + 60_000),
    })
  );
  const employeeDb = testEnv.authenticatedContext("employee_uid", {
    email: "alex@example.com",
    email_verified: true,
  }).firestore();
  const employeeInvite = employeeDb.collection("workspace_invites").doc("EMP-INVITE-TWO");
  await assertSucceeds(
    employeeDb.runTransaction(async (transaction) => {
      const invite = await transaction.get(employeeInvite);
      const memberRef = employeeDb.collection("workspace_members").doc("alex@example.com");
      await transaction.get(memberRef);
      transaction.set(memberRef, {
        workspaceId: ADMIN_UID,
        authUid: "employee_uid",
        email: "alex@example.com",
        role: invite.get("role"),
        localId: invite.get("localId"),
        displayName: invite.get("targetName"),
        inviteCode: invite.id,
        createdAt: pastTimestamp(),
      });
      transaction.update(employeeInvite, {
        usedBy: "employee_uid",
        usedAt: pastTimestamp(),
      });
    })
  );

  const shifts = users.collection("shifts");
  const shiftRef = shifts.doc("shift_987");
  await assertSucceeds(
    shiftRef.set({
      userId: ADMIN_UID,
      localId: 987,
      employeeName: "Alex Employee",
      employeeLocalId: 7,
      employeeEmail: "alex@example.com",
      jobSiteLocalId: 1,
      siteName: "Pine St",
      clockInTime: 1700000000000,
      clockOutTime: 1700014400000,
      breakMinutes: 30,
      isGeofenceVerified: true,
      workSummary: "Repaired sink",
      status: "PENDING",
      createdAt: pastTimestamp(),
    })
  );
  await assertSucceeds(shifts.where("employeeLocalId", "==", 7).get());
  await assertFails(shifts.get());
  await assertFails(
    employeeDb.collection("users").doc(BOB_UID).collection("shifts").get()
  );
  await assertFails(shiftRef.update({ status: "APPROVED" }));
});

test("Workspace client: reads only records assigned to its client ID", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const users = adminDb.collection("users").doc(ADMIN_UID);
  await assertSucceeds(
    users.collection("clients").doc("client_4").set({
      userId: ADMIN_UID,
      localId: 4,
      companyName: "Oak Valley",
      contactPerson: "Taylor Owner",
      createdAt: pastTimestamp(),
    })
  );
  await assertSucceeds(
    users.collection("clients").doc("client_5").set({
      userId: ADMIN_UID,
      localId: 5,
      companyName: "Pine Management",
      contactPerson: "Jamie Owner",
      createdAt: pastTimestamp(),
    })
  );
  await assertSucceeds(
    users.collection("job_sites").doc("site_2").set({
      userId: ADMIN_UID,
      localId: 2,
      name: "Oak Valley Site",
      clientName: "Oak Valley",
      latitude: 37.7749,
      longitude: -122.4194,
      radiusMeters: 100,
      hourlyBillRate: 85,
      active: true,
      clientLocalId: 4,
      createdAt: pastTimestamp(),
    })
  );
  await assertSucceeds(
    users.collection("invoices").doc("invoice_1").set({
      userId: ADMIN_UID,
      localId: 1,
      invoiceNumber: "INV-2026-01-001",
      clientName: "Oak Valley",
      jobSiteLocalId: 2,
      clientLocalId: 4,
      month: 1,
      year: 2026,
      totalHours: 8,
      hourlyRate: 85,
      grossAmount: 680,
      status: "FINALIZED",
      sha256Seal: "abcd1234",
      createdAt: pastTimestamp(),
    })
  );

  const inviteRef = adminDb.collection("workspace_invites").doc("CLI-INVITE-ONE");
  await assertSucceeds(
    inviteRef.set({
      workspaceId: ADMIN_UID,
      role: "CLIENT",
      localId: 4,
      targetName: "Oak Valley",
      email: "client@example.com",
      usedBy: "",
      createdAt: pastTimestamp(),
      expiresAt: new Date(Date.now() + 60_000),
    })
  );
  const clientDb = testEnv.authenticatedContext("client_uid", {
    email: "client@example.com",
    email_verified: true,
  }).firestore();
  const clientInvite = clientDb.collection("workspace_invites").doc("CLI-INVITE-ONE");
  await assertSucceeds(
    clientDb.runTransaction(async (transaction) => {
      const invite = await transaction.get(clientInvite);
      const memberRef = clientDb.collection("workspace_members").doc("client@example.com");
      await transaction.get(memberRef);
      transaction.set(memberRef, {
        workspaceId: ADMIN_UID,
        authUid: "client_uid",
        email: "client@example.com",
        role: invite.get("role"),
        localId: invite.get("localId"),
        displayName: invite.get("targetName"),
        inviteCode: invite.id,
        createdAt: pastTimestamp(),
      });
      transaction.update(clientInvite, {
        usedBy: "client_uid",
        usedAt: pastTimestamp(),
      });
    })
  );

  const clientUsers = clientDb.collection("users").doc(ADMIN_UID);
  await assertSucceeds(clientUsers.collection("clients").where("localId", "==", 4).get());
  await assertFails(clientUsers.collection("clients").get());
  await assertSucceeds(clientUsers.collection("job_sites").where("clientLocalId", "==", 4).get());
  await assertSucceeds(clientUsers.collection("invoices").where("clientLocalId", "==", 4).get());
  await assertFails(clientUsers.collection("invoices").get());
  await assertFails(
    clientDb.collection("users").doc(BOB_UID).collection("invoices")
      .where("clientLocalId", "==", 4).get()
  );
});
