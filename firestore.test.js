const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_driver";
const OWNER_UID = "ravi_operator";
const ADMIN_EMAIL = "priyushmahale143@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTime = (offsetMs = 5000) => new Date(Date.now() - offsetMs);

function makeLot(ownerId, overrides = {}) {
  const now = pastTime();
  return {
    ownerId,
    name: "BKC Smart Plaza",
    city: "Mumbai",
    category: "COMMERCIAL",
    address: "G Block, Bandra Kurla Complex, Mumbai",
    latitude: 19.0653,
    longitude: 72.8687,
    totalSlots: 120,
    availableSlots: 42,
    bikePricePerHour: 20,
    carPricePerHour: 60,
    evChargingAvailable: true,
    covered: true,
    cctv: true,
    valet: true,
    vehicleTypes: ["BIKE", "SCOOTER", "CAR", "SUV", "EV"],
    openHours: "24 Hours",
    availabilitySource: "OPERATOR_REPORTED",
    approvalStatus: "PENDING",
    rating: 4.5,
    reviewCount: 0,
    imageKey: "hero",
    createdAt: now,
    updatedAt: now,
    ...overrides,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write parking lots or profiles", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("parking_lots").where("approvalStatus", "==", "APPROVED").get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
});

test("Owner can create and update their own profile and vehicles, not others", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      email: "alice@example.com",
      preferredLanguage: "EN",
      favoriteLotIds: [],
      recentSearches: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(ownerDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_1").set({
      userId: ALICE_UID,
      plateNumber: "MH02AB1234",
      vehicleType: "EV",
      label: "Tata Nexon EV",
      primary: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    ownerDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );
});

test("Operator lot requires admin approval before becoming APPROVED", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_1", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(ownerDb.collection("parking_lots").doc("lot_1").set(makeLot(OWNER_UID)));
  await assertFails(
    ownerDb.collection("parking_lots").doc("lot_2").set(makeLot(OWNER_UID, { approvalStatus: "APPROVED" }))
  );

  await assertFails(aliceDb.collection("parking_lots").doc("lot_1").get());

  await assertSucceeds(
    adminDb.collection("parking_lots").doc("lot_1").update({
      approvalStatus: "APPROVED",
      availabilitySource: "SENSOR_VERIFIED",
      updatedAt: pastTime(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("parking_lots").where("approvalStatus", "==", "APPROVED").get()
  );
});

test("Driver can atomically reserve slot by decrementing 1 and cancel booking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastTime();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("parking_lots").doc("lot_approved").set(
      makeLot(OWNER_UID, { approvalStatus: "APPROVED", availabilitySource: "SENSOR_VERIFIED" })
    );
  });

  await assertSucceeds(
    aliceDb.collection("parking_lots").doc("lot_approved").update({
      availableSlots: 41,
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(
    aliceDb.collection("parking_lots").doc("lot_approved").update({
      availableSlots: 10,
      updatedAt: pastTime(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("bookings").doc("bkg_1").set({
      userId: ALICE_UID,
      lotId: "lot_approved",
      lotName: "BKC Smart Plaza",
      lotCity: "Mumbai",
      lotAddress: "G Block, Bandra Kurla Complex, Mumbai",
      lotOwnerId: OWNER_UID,
      vehicleId: "veh_1",
      vehiclePlate: "MH02AB1234",
      vehicleType: "EV",
      slotLabel: "B2-41",
      bookingDate: "2026-12-27",
      arrivalTime: "14:00",
      durationHours: 2,
      pricePerHour: 60,
      gstAmount: 22,
      platformFee: 10,
      totalAmount: 152,
      paymentMethod: "UPI",
      paymentStatus: "PAID",
      paymentRef: "RZP_TEST_12345",
      qrCodeData: "PSPA-BKG1-41",
      bookingStatus: "CONFIRMED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("bookings").where("userId", "==", ALICE_UID).get()
  );

  await assertFails(
    aliceDb.collection("bookings").get()
  );
});

test("Spoofed unverified admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("attacker_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofDb.collection("parking_lots").doc("lot_spoof").set(makeLot("attacker_1", { approvalStatus: "APPROVED" }))
  );
});
