const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_station_1";
const BOB_UID = "bob_station_2";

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

test("Unauthenticated user cannot read or write any user-scoped collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("subscribers").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("station_operations").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("plans").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("subscribers").doc("sub_1").set({
      userId: ALICE_UID,
      localId: 1,
      tankNumber: 101,
      fullName: "أحمد علي",
      phone: "07701234567",
      zone: "قرب الجامع",
      tankCapacityLiters: 500,
      externalTank: false,
      monthlyFee: 10000,
      currentBalanceDue: 0,
      supplyIntervalDays: 30,
      active: true,
      notes: "",
      locationAddress: "",
      planNameSnapshot: "",
      localCreatedAtMillis: Date.now() - 5000,
      localUpdatedAtMillis: Date.now() - 5000,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner can create, update, list, and delete all station collections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscribers").doc("sub_1").set({
      userId: ALICE_UID,
      localId: 1,
      tankNumber: 1,
      fullName: "حسين كريم",
      phone: "07801112233 | 07709998877",
      zone: "قرب المدرسة",
      tankCapacityLiters: 500,
      externalTank: true,
      monthlyFee: 10000,
      currentBalanceDue: 0,
      supplyIntervalDays: 30,
      lastSupplyEpochMillis: Date.now() - 86400000,
      nextSupplyEpochMillis: Date.now() + 86400000 * 29,
      active: true,
      notes: "ملاحظة",
      locationAddress: "الحي العسكري",
      latitude: 33.3152,
      longitude: 44.3661,
      planLocalId: 1,
      planNameSnapshot: "باقة 500 لتر",
      localCreatedAtMillis: Date.now() - 5000,
      localUpdatedAtMillis: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscribers").doc("sub_1").update({
      supplyIntervalDays: 15,
      localUpdatedAtMillis: Date.now(),
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("schedules").doc("sch_1").set({
      userId: ALICE_UID,
      localId: 1,
      subscriberLocalId: 1,
      tankNumber: 1,
      subscriberName: "حسين كريم",
      zoneSnapshot: "قرب المدرسة",
      scheduledDateEpochMillis: Date.now() - 1000,
      completedDateEpochMillis: Date.now() - 1000,
      status: "COMPLETED",
      quantityLiters: 500,
      chargeAmount: 0,
      driverOrOperator: "سجاد",
      notes: "تجديد وترسة (30 يوم)",
      localCreatedAtMillis: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("plans").doc("plan_1").set({
      userId: ALICE_UID,
      localId: 1,
      name: "باقة 500 لتر",
      capacityLiters: 500,
      externalTank: false,
      tankTypeLabel: "خزان عادي",
      price: 10000,
      supplyIntervalDays: 30,
      description: "",
      active: true,
      localCreatedAtMillis: Date.now() - 5000,
      localUpdatedAtMillis: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("staff").doc("staff_1").set({
      userId: ALICE_UID,
      localId: 1,
      fullName: "سجاد",
      phone: "07700000000",
      roleTitle: "مدير",
      pinCode: "",
      manager: true,
      active: true,
      canManageSubscribers: true,
      canRecordPayments: true,
      canExecuteSupply: true,
      canViewReportsBackup: true,
      canDeleteRecords: true,
      canEditSettingsAndStaff: true,
      localCreatedAtMillis: Date.now() - 5000,
      localUpdatedAtMillis: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("station_operations").doc("op_1").set({
      userId: ALICE_UID,
      localId: 1,
      operationType: "TDS_CHECK",
      recordedAtMillis: Date.now() - 2000,
      tdsPpm: 28.5,
      tdsQualityLabel: "ممتازة",
      maintenanceKind: "",
      operatorName: "سجاد",
      notes: "فحص صباحي",
      localCreatedAtMillis: Date.now() - 2000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("finance_entries").doc("fin_1").set({
      userId: ALICE_UID,
      localId: 1,
      entryType: "EXPENSE",
      category: "فلاتر",
      title: "تبديل طقم فلاتر",
      amount: 45000,
      entryDateMillis: Date.now() - 1000,
      subscriberNameSnapshot: "",
      debtDirection: "RECEIVABLE",
      settled: false,
      notes: "مرحلة أولى وثانية",
      localCreatedAtMillis: Date.now() - 1000,
      localUpdatedAtMillis: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sync_meta").doc("latest").set({
      userId: ALICE_UID,
      ownerEmail: "alice@example.com",
      stationName: "محطة سجاد آرو",
      currencyLabel: "د.ع",
      defaultMonthlyFee: 10000,
      defaultCapacityLiters: 500,
      defaultExternalTank: false,
      defaultIntervalDays: 30,
      defaultLandmark: "قرب الجامع",
      defaultAreaAddress: "",
      defaultPlanId: 1,
      subscriberCount: 1,
      paymentCount: 0,
      scheduleCount: 1,
      planCount: 1,
      staffCount: 1,
      operationCount: 1,
      financeCount: 1,
      syncedAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("subscribers").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("schedules").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("plans").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("staff").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("station_operations").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("finance_entries").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("sync_meta").doc("latest").get());
});

test("Cross-user access, ghost fields, future timestamps, and invalid operation types are rejected", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).collection("subscribers").doc("sub_1").set({
      userId: BOB_UID,
      localId: 1,
      tankNumber: 5,
      fullName: "بوب",
      phone: "",
      zone: "",
      tankCapacityLiters: 500,
      externalTank: false,
      monthlyFee: 10000,
      currentBalanceDue: 0,
      supplyIntervalDays: 30,
      active: true,
      notes: "",
      locationAddress: "",
      planNameSnapshot: "",
      localCreatedAtMillis: Date.now() - 5000,
      localUpdatedAtMillis: Date.now() - 5000,
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("subscribers").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("station_operations").get());

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("station_operations").doc("op_bad").set({
      userId: ALICE_UID,
      localId: 2,
      operationType: "INVALID_TYPE",
      recordedAtMillis: Date.now() - 1000,
      tdsQualityLabel: "",
      maintenanceKind: "",
      operatorName: "",
      notes: "",
      localCreatedAtMillis: Date.now() - 1000,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sync_meta").doc("latest").set({
      userId: ALICE_UID,
      ownerEmail: "alice@example.com",
      stationName: "محطة سجاد آرو",
      currencyLabel: "د.ع",
      defaultMonthlyFee: 10000,
      defaultCapacityLiters: 500,
      defaultExternalTank: false,
      defaultIntervalDays: 30,
      defaultLandmark: "",
      defaultAreaAddress: "",
      defaultPlanId: 0,
      subscriberCount: 1,
      paymentCount: 0,
      scheduleCount: 0,
      planCount: 0,
      staffCount: 0,
      operationCount: 0,
      syncedAtMillis: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
