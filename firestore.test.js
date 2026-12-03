import { createRequire } from "node:module";
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";

const require = createRequire(import.meta.url);
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_farmer_123";
const BOB_UID = "bob_farmer_456";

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write any ShambaHub collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("farms").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@shambahub.ug",
      fullName: "Alice Farmer",
      role: "FARMER",
      lastSyncedAtMillis: Date.now(),
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile create, partial update, immutable guards, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@shambahub.ug",
      fullName: "Alice Namukasa",
      role: "FARMER",
      activeFarmId: "farm_1",
      lastSyncedAtMillis: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lastSyncedAtMillis: 1700000050000,
      updatedAt: pastDate(1000),
    })
  );

  // Reject modifying immutable createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field / @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      email: "bob@shambahub.ug",
      fullName: "Bob",
      role: "FARMER",
      lastSyncedAtMillis: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation: Bob cannot read or overwrite Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ fullName: "Hijacked", updatedAt: pastDate() }));
});

test("Farm & Enterprise subcollections support empty list, Kotlin-aligned create/update, and reject future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Subcollection empty list query succeeds for owner, fails for other user
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("farms").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("farms").get());

  // Valid farm creation mirroring CloudFarm map
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("farms").doc("farm_wakiso").set({
      userId: ALICE_UID,
      name: "Wakiso Sunrise Farm",
      location: "Matugga",
      district: "Wakiso",
      farmType: "MIXED",
      primaryPoultryType: "LAYERS",
      approximateBirds: 750,
      productionGoal: "Fresh trays for Kampala",
      currency: "UGX",
      farmSize: 6.5,
      sizeUnit: "Acres",
      ownershipType: "Owner-Operated",
      managerName: "Mukasa Daniel",
      archived: false,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update on farm succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("farms").doc("farm_wakiso").update({
      currency: "KES",
      clientUpdatedAt: 1700000010000,
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp fails `<= request.time`
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("farms").doc("farm_future").set({
      userId: ALICE_UID,
      name: "Future Farm",
      location: "",
      district: "Kampala",
      farmType: "LAYER",
      primaryPoultryType: "LAYERS",
      approximateBirds: 100,
      productionGoal: "",
      currency: "UGX",
      farmSize: 1.0,
      sizeUnit: "Acres",
      ownershipType: "Owner-Operated",
      managerName: "",
      archived: false,
      clientUpdatedAt: 1700000000000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Invalid ID poisoning rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("farms").doc("bad.id$hack").get()
  );

  // Enterprise create without `id` field
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("enterprises").doc("ent_poultry_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      name: "Layer Unit",
      category: "POULTRY",
      description: "Commercial layers",
      locationOrArea: "House A",
      startDate: 1700000000000,
      status: "ACTIVE",
      assignedManagerName: "Kato Joseph",
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject enterprise update changing immutable farmId
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("enterprises").doc("ent_poultry_1").update({
      farmId: "other_farm",
      updatedAt: pastDate(500),
    })
  );
});

test("Module 1 & 2 subcollections (Livestock, Crops, Poultry, Finance, Activities) enforce strict typed validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  // Poultry batch with optional enterpriseId omitted
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("poultryBatches").doc("batch_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      batchName: "ISA Brown Batch 1",
      breedId: "breed_isa_brown",
      breedName: "ISA Brown",
      birdType: "LAYERS",
      initialQuantity: 500,
      currentQuantity: 492,
      acquisitionDate: 1700000000000,
      ageInWeeksAtAcquisition: 1,
      housingLocation: "House A",
      costPerBird: 4200.0,
      totalAcquisitionCost: 2100000.0,
      supplier: "Ugachick",
      status: "ACTIVE",
      notes: "",
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Financial transaction with minor units
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("financialTransactions").doc("tx_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      enterpriseId: "ent_poultry_1",
      type: "INCOME",
      category: "Egg Sales",
      description: "Sold 20 trays",
      amount: 260000.0,
      amountMinor: 26000000,
      paymentMethod: "Mobile Money",
      counterpartyName: "Kampala Bakery",
      referenceCode: "INV-001",
      taxable: false,
      taxAmountMinor: 0,
      date: 1700000000000,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject negative minor amount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("financialTransactions").doc("tx_bad").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      type: "INCOME",
      category: "Egg Sales",
      description: "Negative exploit",
      amount: -100,
      amountMinor: -10000,
      paymentMethod: "Cash",
      counterpartyName: "",
      referenceCode: "",
      taxable: false,
      taxAmountMinor: 0,
      date: 1700000000000,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Budget & Invoice & Activity create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("financialBudgets").doc("bud_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      category: "Poultry Feed",
      periodLabel: "December 2026",
      allocatedMinor: 35000000,
      alertThresholdPct: 80,
      notes: "",
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("financialInvoices").doc("inv_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      invoiceType: "RECEIVABLE",
      invoiceNumber: "INV-001",
      counterpartyName: "Bakery Ltd",
      counterpartyPhone: "+256700000000",
      description: "Egg supply",
      totalMinor: 32500000,
      paidMinor: 12500000,
      dueDate: 1700500000000,
      status: "PARTIAL",
      notes: "",
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("farmActivities").doc("act_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      activityType: "EGG_COLLECTION",
      title: "ISA Brown Layers - House A",
      subtitle: "batch_1",
      referenceId: "batch_1",
      primaryMetric: 415,
      secondaryMetric: 6,
      tertiaryMetric: 2,
      unitCost: 0,
      completed: true,
      notes: "Morning pickup",
      activityDate: 1700000000000,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("livestockGroups").doc("lg_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      enterpriseId: "ent_poultry_1",
      name: "Sows",
      species: "PIGS",
      categoryLabel: "Camborough",
      initialCount: 20,
      currentCount: 20,
      breedingCount: 5,
      offspringCount: 10,
      avgWeightKg: 65.0,
      feedConsumedKg: 100.0,
      housingArea: "Pen 1",
      healthStatus: "Healthy",
      notes: "",
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cropCycles").doc("crop_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      enterpriseId: "ent_poultry_1",
      cropName: "Maize",
      variety: "Longe 10H",
      fieldLocation: "Block A",
      cultivatedArea: 3.0,
      areaUnit: "Acres",
      plantingDate: 1700000000000,
      fertilizerApplied: "DAP",
      irrigationSchedule: "Rain-fed",
      pestDiseaseNotes: "Clean",
      harvestedQuantityKg: 0.0,
      status: "GROWING",
      notes: "",
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Module 4 subcollections (Health, Tasks, Supplies, CustomerAccounts) enforce strict validation and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("healthRecords").doc("health_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      enterpriseId: "ent_poultry_1",
      subjectLabel: "Layer House A",
      recordType: "MEDICATION",
      conditionOrTreatment: "Vitamin boost",
      symptoms: "Heat stress",
      medicationName: "Aliseryl",
      dosage: "1g/2L",
      vetName: "Dr. Ssemogerere",
      withdrawalDays: 0,
      costMinor: 3500000,
      status: "MONITORING",
      notes: "Hydration improved",
      recordedBy: "Kato",
      recordedAt: 1700000000000,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("farmTasks").doc("task_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      title: "Sanitize footbath",
      description: "House A & B",
      category: "CLEANING_BIOSECURITY",
      priority: "URGENT",
      assigneeName: "Kato",
      dueAtMillis: 1700005000000,
      recurringDaily: true,
      completed: false,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("farmTasks").doc("task_1").update({
      completed: true,
      completedAtMillis: 1700006000000,
      clientUpdatedAt: 1700006000000,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("supplyItems").doc("sup_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      name: "Virukill",
      category: "DISINFECTANT",
      quantity: 3.0,
      unit: "liters",
      reorderLevel: 5.0,
      unitCostMinor: 4200000,
      supplierName: "Kaffi",
      notes: "",
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customerAccounts").doc("acc_1").set({
      userId: ALICE_UID,
      farmId: "farm_wakiso",
      name: "Kampala Bakery",
      phone: "+256772884120",
      accountType: "CUSTOMER",
      location: "Ntinda",
      notes: "Weekly buyer",
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read or mutate Alice's Module 4 collections
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("healthRecords").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("farmTasks").doc("task_1").delete());
});
