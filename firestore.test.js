const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_001";
const MANAGER_UID = "manager_002";
const STAFF_UID = "staff_003";
const FINANCE_UID = "finance_004";
const OUTSIDER_UID = "outsider_999";

const ALL_MEMBERS = [OWNER_UID, MANAGER_UID, STAFF_UID, FINANCE_UID];
const FINANCE_VIEWERS = [OWNER_UID, MANAGER_UID, FINANCE_UID];

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

async function seedOrganizationAndMembers() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastDate(10000);
    await db.collection("organization").doc("main").set({
      name: "Nusantara EO Studio",
      ownerId: OWNER_UID,
      description: "Event Organizer Kolaboratif",
      memberUids: ALL_MEMBERS,
      createdAt: now,
      updatedAt: now,
    });

    const roles = [
      { uid: OWNER_UID, name: "Andi Owner", email: "andi@eo.id", role: "OWNER" },
      { uid: MANAGER_UID, name: "Budi Manager", email: "budi@eo.id", role: "MANAGER" },
      { uid: STAFF_UID, name: "Citra Staff", email: "citra@eo.id", role: "STAFF" },
      { uid: FINANCE_UID, name: "Dina Finance", email: "dina@eo.id", role: "FINANCE" },
    ];

    for (const r of roles) {
      await db
        .collection("organization")
        .doc("main")
        .collection("members")
        .doc(r.uid)
        .set({
          userId: r.uid,
          name: r.name,
          email: r.email,
          role: r.role,
          status: "ACTIVE",
          memberUids: ALL_MEMBERS,
          joinedAt: now,
          updatedAt: now,
        });
    }
  });
}

async function seedEvent(eventId = "evt_1", overrides = {}) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastDate(10000);
    await db
      .collection("organization")
      .doc("main")
      .collection("events")
      .doc(eventId)
      .set({
        name: "Wedding Andi & Sinta",
        category: "Pernikahan",
        clientId: "cli_1",
        clientName: "Keluarga Andi",
        managerId: MANAGER_UID,
        managerName: "Budi Manager",
        eventDate: "12 Desember 2026",
        location: "Grand Ballroom Jakarta",
        description: "Resepsi 500 tamu",
        budget: 50000000,
        status: "PREPARATION",
        liveModeActive: false,
        hasTransactions: false,
        memberUids: ALL_MEMBERS,
        createdBy: OWNER_UID,
        createdAt: now,
        updatedAt: now,
        ...overrides,
      });
  });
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

// ---------------------------------------------------------------------------
// 1. Unauthenticated & Cross-User / PII Isolation
// ---------------------------------------------------------------------------
test("Unauthenticated users are blocked from all collections", async () => {
  await seedOrganizationAndMembers();
  await seedEvent();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
  await assertFails(unauthDb.collection("organization").doc("main").get());
  await assertFails(
    unauthDb
      .collection("organization")
      .doc("main")
      .collection("events")
      .where("memberUids", "array-contains", OWNER_UID)
      .get()
  );
});

test("User profile PII is strictly isolated to self", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      name: "Andi Owner",
      email: "andi@eo.id",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider cannot read or modify Owner's profile
  await assertFails(outsiderDb.collection("users").doc(OWNER_UID).get());
  await assertFails(
    outsiderDb.collection("users").doc(OWNER_UID).update({
      name: "Hacked",
      updatedAt: pastDate(1000),
    })
  );
  // Shadow field rejected
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("First user can bootstrap single organization & OWNER membership atomically", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = pastDate(2000);

  const batch = ownerDb.batch();
  batch.set(ownerDb.collection("organization").doc("main"), {
    name: "Studio EO",
    ownerId: OWNER_UID,
    description: "Workspace utama",
    memberUids: [OWNER_UID],
    createdAt: now,
    updatedAt: now,
  });
  batch.set(
    ownerDb.collection("organization").doc("main").collection("members").doc(OWNER_UID),
    {
      userId: OWNER_UID,
      name: "Andi Owner",
      email: "andi@eo.id",
      role: "OWNER",
      status: "ACTIVE",
      memberUids: [OWNER_UID],
      joinedAt: now,
      updatedAt: now,
    }
  );
  await assertSucceeds(batch.commit());

  // Outsider cannot self-assign OWNER once org exists
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  await assertFails(
    outsiderDb
      .collection("organization")
      .doc("main")
      .collection("members")
      .doc(OUTSIDER_UID)
      .set({
        userId: OUTSIDER_UID,
        name: "Intruder",
        email: "bad@eo.id",
        role: "OWNER",
        status: "ACTIVE",
        memberUids: [OUTSIDER_UID],
        joinedAt: pastDate(1000),
        updatedAt: pastDate(1000),
      })
  );
});

// ---------------------------------------------------------------------------
// 2. Events, Query Alignment, BR-06 (Live Mode) & BR-11 (Archive vs Delete)
// ---------------------------------------------------------------------------
test("Events: filtered memberUids query succeeds, unfiltered query fails, BR-06 & BR-11 enforced", async () => {
  await seedOrganizationAndMembers();
  await seedEvent("evt_planning", { status: "PLANNING", hasTransactions: true });
  await seedEvent("evt_prep", { status: "PREPARATION", hasTransactions: false });

  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const eventsCol = (db) =>
    db.collection("organization").doc("main").collection("events");

  // Aligned query succeeds for org member
  await assertSucceeds(
    eventsCol(ownerDb).where("memberUids", "array-contains", OWNER_UID).get()
  );
  // Unfiltered query fails
  await assertFails(eventsCol(ownerDb).get());
  // Outsider cannot read event
  await assertFails(eventsCol(outsiderDb).doc("evt_prep").get());

  // Staff cannot create event
  await assertFails(
    eventsCol(staffDb).doc("evt_staff").set({
      name: "Unauthorized Event",
      category: "Seminar",
      managerId: STAFF_UID,
      managerName: "Citra",
      eventDate: "20 Des 2026",
      location: "Aula",
      budget: 1000000,
      status: "PLANNING",
      liveModeActive: false,
      hasTransactions: false,
      memberUids: ALL_MEMBERS,
      createdBy: STAFF_UID,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // BR-06: Cannot activate liveModeActive while status is PLANNING
  await assertFails(
    eventsCol(ownerDb).doc("evt_planning").update({
      liveModeActive: true,
      updatedAt: pastDate(1000),
    })
  );

  // BR-06: Can activate liveModeActive when status is PREPARATION -> LIVE
  await assertSucceeds(
    eventsCol(ownerDb).doc("evt_prep").update({
      status: "LIVE",
      liveModeActive: true,
      updatedAt: pastDate(1000),
    })
  );

  // BR-11: Cannot delete event that hasTransactions == true; must archive instead
  await assertFails(eventsCol(ownerDb).doc("evt_planning").delete());
  await assertSucceeds(
    eventsCol(ownerDb).doc("evt_planning").update({
      status: "ARCHIVED",
      updatedAt: pastDate(1000),
    })
  );

  // Can delete event without transactions as Owner
  await assertSucceeds(eventsCol(ownerDb).doc("evt_prep").delete());
});

// ---------------------------------------------------------------------------
// 3. Tasks & BR-03 (Staff updates only assigned tasks)
// ---------------------------------------------------------------------------
test("Tasks: Manager creates task, assigned Staff updates progress only, unassigned Staff blocked", async () => {
  await seedOrganizationAndMembers();
  await seedEvent("evt_1");

  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const financeDb = testEnv.authenticatedContext(FINANCE_UID).firestore();
  const now = pastDate(3000);

  const taskRef = (db, id) =>
    db
      .collection("organization")
      .doc("main")
      .collection("events")
      .doc("evt_1")
      .collection("tasks")
      .doc(id);

  // Manager creates task assigned to STAFF_UID (NO `id` field!)
  await assertSucceeds(
    taskRef(managerDb, "task_1").set({
      eventId: "evt_1",
      eventName: "Wedding Andi & Sinta",
      title: "Cek Sound System",
      description: "Uji mikrofon panggung",
      assignedTo: STAFF_UID,
      assignedToName: "Citra Staff",
      priority: "HIGH",
      deadline: "11 Des 2026",
      status: "TODO",
      checklist: ["[ ] Mic MC", "[ ] Speaker Utama"],
      memberUids: ALL_MEMBERS,
      createdBy: MANAGER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Assigned Staff can update status, checklist, completionNote
  await assertSucceeds(
    taskRef(staffDb, "task_1").update({
      status: "IN_PROGRESS",
      checklist: ["[x] Mic MC", "[ ] Speaker Utama"],
      completionNote: "Mic MC aman",
      updatedAt: pastDate(1000),
    })
  );

  // Assigned Staff CANNOT reassign task or change priority
  await assertFails(
    taskRef(staffDb, "task_1").update({
      priority: "LOW",
      updatedAt: pastDate(1000),
    })
  );

  // Unassigned user (Finance) CANNOT update Staff's task
  await assertFails(
    taskRef(financeDb, "task_1").update({
      status: "DONE",
      updatedAt: pastDate(1000),
    })
  );
});

// ---------------------------------------------------------------------------
// 4. Live Rundown, BR-05 (endMinutes > startMinutes) & BR-07/08 History
// ---------------------------------------------------------------------------
test("Rundown: enforces endMinutes > startMinutes, revision tracking, and append-only history", async () => {
  await seedOrganizationAndMembers();
  await seedEvent("evt_1");

  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const now = pastDate(3000);

  const rundownRef = (db, id) =>
    db
      .collection("organization")
      .doc("main")
      .collection("events")
      .doc("evt_1")
      .collection("rundown")
      .doc(id);

  // BR-05: endMinutes <= startMinutes MUST fail
  await assertFails(
    rundownRef(managerDb, "rd_invalid").set({
      eventId: "evt_1",
      activity: "Salah Waktu",
      startTime: "10:00",
      endTime: "09:30",
      startMinutes: 600,
      endMinutes: 570,
      responsibleId: STAFF_UID,
      responsibleName: "Citra Staff",
      sequence: 1,
      status: "UPCOMING",
      revision: 1,
      memberUids: ALL_MEMBERS,
      updatedBy: MANAGER_UID,
      updatedByName: "Budi Manager",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid rundown creation
  await assertSucceeds(
    rundownRef(managerDb, "rd_1").set({
      eventId: "evt_1",
      activity: "Registrasi Tamu",
      description: "Meja registrasi lobby utama",
      startTime: "08:00",
      endTime: "09:00",
      startMinutes: 480,
      endMinutes: 540,
      responsibleId: STAFF_UID,
      responsibleName: "Citra Staff",
      sequence: 1,
      status: "UPCOMING",
      revision: 1,
      memberUids: ALL_MEMBERS,
      updatedBy: MANAGER_UID,
      updatedByName: "Budi Manager",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff cannot mutate rundown status (read-only)
  await assertFails(
    rundownRef(staffDb, "rd_1").update({
      status: "IN_PROGRESS",
      revision: 2,
      updatedBy: STAFF_UID,
      updatedByName: "Citra Staff",
      updatedAt: pastDate(1000),
    })
  );

  // Manager updates live status + writes immutable rundownHistory
  await assertSucceeds(
    rundownRef(managerDb, "rd_1").update({
      status: "IN_PROGRESS",
      revision: 2,
      updatedBy: MANAGER_UID,
      updatedByName: "Budi Manager",
      updatedAt: pastDate(1000),
    })
  );

  const histRef = managerDb
    .collection("organization")
    .doc("main")
    .collection("events")
    .doc("evt_1")
    .collection("rundownHistory")
    .doc("hist_1");

  await assertSucceeds(
    histRef.set({
      eventId: "evt_1",
      rundownItemId: "rd_1",
      activity: "Registrasi Tamu",
      previousStatus: "UPCOMING",
      newStatus: "IN_PROGRESS",
      note: "Dimulai tepat waktu",
      changedBy: MANAGER_UID,
      changedByName: "Budi Manager",
      revision: 2,
      memberUids: ALL_MEMBERS,
      changedAt: pastDate(1000),
    })
  );

  // History is append-only (update/delete forbidden)
  await assertFails(histRef.delete());
});

// ---------------------------------------------------------------------------
// 5. Finance Transactions, Role Isolation & BR-10 (Audit Note on Approved)
// ---------------------------------------------------------------------------
test("Transactions: Finance/Owner write, Staff blocked, BR-10 requires auditNote for approved expenses", async () => {
  await seedOrganizationAndMembers();
  await seedEvent("evt_1");

  const financeDb = testEnv.authenticatedContext(FINANCE_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const now = pastDate(3000);

  const txCol = (db) =>
    db
      .collection("organization")
      .doc("main")
      .collection("events")
      .doc("evt_1")
      .collection("transactions");

  // Finance creates an APPROVED expense
  await assertSucceeds(
    txCol(financeDb).doc("tx_1").set({
      eventId: "evt_1",
      eventName: "Wedding Andi & Sinta",
      type: "EXPENSE",
      category: "Dekorasi",
      amount: 12000000,
      description: "DP Dekorasi Pelaminan",
      date: "05 Des 2026",
      paymentStatus: "APPROVED",
      memberUids: ALL_MEMBERS,
      financeAccessUids: FINANCE_VIEWERS,
      createdBy: FINANCE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff cannot read transaction
  await assertFails(txCol(staffDb).doc("tx_1").get());

  // Finance query aligned with financeAccessUids succeeds
  await assertSucceeds(
    txCol(financeDb).where("financeAccessUids", "array-contains", FINANCE_UID).get()
  );

  // BR-10: Updating APPROVED expense WITHOUT auditNote MUST fail
  await assertFails(
    txCol(financeDb).doc("tx_1").update({
      amount: 12500000,
      updatedAt: pastDate(1000),
    })
  );

  // BR-10: Updating APPROVED expense WITH auditNote succeeds
  await assertSucceeds(
    txCol(financeDb).doc("tx_1").update({
      amount: 12500000,
      auditNote: "Revisi penambahan bunga panggung disetujui Owner",
      updatedAt: pastDate(1000),
    })
  );

  // Cannot delete APPROVED expense
  await assertFails(txCol(financeDb).doc("tx_1").delete());

  // Future timestamp rejected
  await assertFails(
    txCol(financeDb).doc("tx_future").set({
      eventId: "evt_1",
      eventName: "Wedding Andi & Sinta",
      type: "INCOME",
      category: "Termin Klien",
      amount: 20000000,
      description: "Future timestamp test",
      date: "05 Des 2026",
      paymentStatus: "PAID",
      memberUids: ALL_MEMBERS,
      financeAccessUids: FINANCE_VIEWERS,
      createdBy: FINANCE_UID,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
