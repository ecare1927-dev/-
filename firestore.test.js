const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-2f879843-35f3-4ed2-a6c4-50ad6e51ee63";

const OWNER_UID = "owner-uid-1";
const OWNER_EMAIL = "ecare1927@gmail.com";
const MASTER_UID = "master-uid-2";
const CLIENT_A_UID = "client-a-uid";
const CLIENT_B_UID = "client-b-uid";

const pastTs = () => new Date(Date.now() - 2000);
const futureTs = () => new Date(Date.now() + 3600_000);

let testEnv;

function validService(overrides = {}) {
  return {
    name: "Комби-маникюр + гель-лак",
    category: "NAILS",
    description: "Аккуратный маникюр и покрытие в один тон.",
    priceUah: 750,
    durationMinutes: 90,
    popular: true,
    createdAt: pastTs(),
    updatedAt: pastTs(),
    ...overrides,
  };
}

function validBooking(clientUserId, overrides = {}) {
  return {
    clientUserId,
    clientName: "Ольга Тест",
    clientPhone: "+380 (67) 123-45-67",
    masterId: "master_anna",
    serviceId: "service_mani",
    dateIso: "2026-12-22",
    startMinutes: 720,
    endMinutes: 810,
    status: "CONFIRMED",
    createdByClient: true,
    createdAt: pastTs(),
    updatedAt: pastTs(),
    ...overrides,
  };
}

function validBusySlot(clientUserId, overrides = {}) {
  return {
    masterId: "master_anna",
    dateIso: "2026-12-22",
    startMinutes: 720,
    endMinutes: 810,
    clientUserId,
    status: "CONFIRMED",
    createdAt: pastTs(),
    updatedAt: pastTs(),
    ...overrides,
  };
}

function ownerCtx() {
  return testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  });
}

function spoofedOwnerCtx() {
  return testEnv.authenticatedContext("spoof-uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  });
}

function masterCtx() {
  return testEnv.authenticatedContext(MASTER_UID, {
    email: "master@salon.ua",
    email_verified: true,
  });
}

function clientCtx(uid) {
  return testEnv.authenticatedContext(uid, {
    email: `${uid}@gmail.com`,
    email_verified: true,
  });
}

function dbFor(ctx) {
  return ctx.firestore();
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(MASTER_UID).set({
      email: "master@salon.ua",
      name: "Анна Соколова",
      createdAt: pastTs(),
    });
    await db.collection("services").doc("service_mani").set(validService());
    await db.collection("bookings").doc("booking_a").set(validBooking(CLIENT_A_UID));
    await db.collection("busy_slots").doc("booking_a").set(validBusySlot(CLIENT_A_UID));
    await db.collection("bookings").doc("booking_b").set(validBooking(CLIENT_B_UID, {
      clientName: "Ирина Скрытая",
      clientPhone: "+380 (50) 999-88-77",
      startMinutes: 840,
      endMinutes: 930,
    }));
    await db.collection("busy_slots").doc("booking_b").set(validBusySlot(CLIENT_B_UID, {
      startMinutes: 840,
      endMinutes: 930,
    }));
  });
});

test("unauthenticated users cannot read or write any collection", async () => {
  const unauth = dbFor(testEnv.unauthenticatedContext());
  await assertFails(unauth.collection("services").get());
  await assertFails(unauth.collection("bookings").get());
  await assertFails(unauth.collection("busy_slots").get());
  await assertFails(unauth.collection("services").doc("s2").set(validService()));
});

test("spoofed unverified owner email cannot act as master", async () => {
  const db = dbFor(spoofedOwnerCtx());
  await assertFails(db.collection("services").doc("service_mani").update({
    priceUah: 1,
    updatedAt: pastTs(),
  }));
  await assertFails(db.collection("bookings").get());
});

test("client can read catalog and busy_slots but cannot edit prices or schedules", async () => {
  const db = dbFor(clientCtx(CLIENT_A_UID));
  await assertSucceeds(db.collection("services").get());
  await assertSucceeds(db.collection("busy_slots").get());
  await assertFails(db.collection("services").doc("service_mani").update({
    priceUah: 100,
    updatedAt: pastTs(),
  }));
  await assertFails(db.collection("services").doc("new_service").set(validService()));
  await assertFails(db.collection("day_schedules").doc("m1_2026-12-22").set({
    masterId: "m1",
    dateIso: "2026-12-22",
    startMinutes: 540,
    endMinutes: 1200,
    dayOff: true,
    createdAt: pastTs(),
    updatedAt: pastTs(),
  }));
  await assertFails(db.collection("blocked_slots").doc("b1").set({
    masterId: "m1",
    dateIso: "2026-12-22",
    startMinutes: 600,
    endMinutes: 630,
    createdAt: pastTs(),
    updatedAt: pastTs(),
  }));
});

test("client sees ONLY their own bookings and cannot read other clients' PII", async () => {
  const dbA = dbFor(clientCtx(CLIENT_A_UID));
  await assertSucceeds(dbA.collection("bookings").doc("booking_a").get());
  await assertSucceeds(
    dbA.collection("bookings").where("clientUserId", "==", CLIENT_A_UID).get()
  );
  // Cannot read client B's booking
  await assertFails(dbA.collection("bookings").doc("booking_b").get());
  // Cannot run unfiltered bookings list
  await assertFails(dbA.collection("bookings").get());
});

test("client creates booking + matching busy_slot atomically in a batch", async () => {
  const dbA = dbFor(clientCtx(CLIENT_A_UID));
  const id = "booking_new_1";
  const batch = dbA.batch();
  batch.set(dbA.collection("bookings").doc(id), validBooking(CLIENT_A_UID, {
    startMinutes: 960,
    endMinutes: 1050,
  }));
  batch.set(dbA.collection("busy_slots").doc(id), validBusySlot(CLIENT_A_UID, {
    startMinutes: 960,
    endMinutes: 1050,
  }));
  await assertSucceeds(batch.commit());
});

test("client cannot forge busy_slot without booking, hijack booking, or cancel/edit bookings", async () => {
  const dbA = dbFor(clientCtx(CLIENT_A_UID));
  // Orphan busy_slot without matching booking doc
  await assertFails(
    dbA.collection("busy_slots").doc("orphan_slot").set(validBusySlot(CLIENT_A_UID))
  );
  // Mismatched busy_slot time vs booking doc
  const mismatchBatch = dbA.batch();
  mismatchBatch.set(dbA.collection("bookings").doc("mismatch_1"), validBooking(CLIENT_A_UID, {
    startMinutes: 600,
    endMinutes: 690,
  }));
  mismatchBatch.set(dbA.collection("busy_slots").doc("mismatch_1"), validBusySlot(CLIENT_A_UID, {
    startMinutes: 900,
    endMinutes: 990,
  }));
  await assertFails(mismatchBatch.commit());
  // Booking for another user
  await assertFails(
    dbA.collection("bookings").doc("hijack").set(validBooking(CLIENT_B_UID))
  );
  // Extra ghost field
  await assertFails(
    dbA.collection("bookings").doc("ghost").set(validBooking(CLIENT_A_UID, { notes: "spam" }))
  );
  // Future timestamp
  await assertFails(
    dbA.collection("bookings").doc("future").set(validBooking(CLIENT_A_UID, { createdAt: futureTs() }))
  );
  // Client cannot update or delete existing booking
  await assertFails(
    dbA.collection("bookings").doc("booking_a").update({
      status: "CANCELLED",
      updatedAt: pastTs(),
    })
  );
  await assertFails(dbA.collection("bookings").doc("booking_a").delete());
});

test("bootstrapped owner and admin master can read all bookings, edit prices, and update statuses", async () => {
  const ownerDb = dbFor(ownerCtx());
  const allOwner = await assertSucceeds(ownerDb.collection("bookings").get());
  assert.equal(allOwner.size, 2);

  await assertSucceeds(ownerDb.collection("services").doc("service_mani").update({
    priceUah: 850,
    updatedAt: pastTs(),
  }));

  await assertSucceeds(ownerDb.collection("bookings").doc("booking_a").update({
    status: "COMPLETED",
    updatedAt: pastTs(),
  }));

  await assertSucceeds(ownerDb.collection("busy_slots").doc("booking_a").update({
    status: "COMPLETED",
    updatedAt: pastTs(),
  }));

  const mDb = dbFor(masterCtx());
  const allMaster = await assertSucceeds(mDb.collection("bookings").get());
  assert.equal(allMaster.size, 2);
  await assertSucceeds(mDb.collection("portfolio_items").doc("p1").set({
    masterId: "master_anna",
    title: "Коралловый френч",
    category: "NAILS",
    imageResKey: "nails_coral",
    priceLabel: "950 ₴",
    createdAt: pastTs(),
    updatedAt: pastTs(),
  }));
});

test("admins collection protects role escalation", async () => {
  const dbA = dbFor(clientCtx(CLIENT_A_UID));
  await assertFails(dbA.collection("admins").doc(CLIENT_A_UID).set({
    email: "client@gmail.com",
    name: "Hacker",
    createdAt: pastTs(),
  }));
  // Client can read own missing admin doc to check role
  await assertSucceeds(dbA.collection("admins").doc(CLIENT_A_UID).get());
  // Client cannot read another user's admin doc or list admins
  await assertFails(dbA.collection("admins").doc(MASTER_UID).get());
  await assertFails(dbA.collection("admins").get());
});
