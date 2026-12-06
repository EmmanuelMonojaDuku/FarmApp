import { createRequire } from "node:module";
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";

const require = createRequire(import.meta.url);
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { serverTimestamp, doc, setDoc, getDoc, getDocs, updateDoc, deleteDoc, collection } = require("firebase/firestore");

let env;
const [host, portStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
before(async () => {
  env = await initializeTestEnvironment({ projectId: process.env.GCP_PROJECT || "demo-no-project", firestore: { rules: fs.readFileSync("./firestore.rules", "utf8"), host, port: parseInt(portStr, 10) } });
});
after(async () => { if (env) await env.cleanup(); });

const F = "farm_1";
const G = (email) => ({ email, email_verified: true, firebase: { sign_in_provider: "google.com" } });
const as = (uid) => env.authenticatedContext(uid, G(uid + "@x.ug")).firestore();
const NONE = { canManagePoultry: false, canRecordFeed: false, canRecordHealth: false, canRecordMortality: false, canRecordEggs: false, canViewFinance: false, canManageSettings: false };
const ROLES = {
  owner: { roleLabel: "Owner", ...Object.fromEntries(Object.keys(NONE).map((k) => [k, true])) },
  accountant: { roleLabel: "Accountant", ...NONE, canViewFinance: true },
  worker: { roleLabel: "Farm Worker", ...NONE, canManagePoultry: true, canRecordFeed: true, canRecordMortality: true, canRecordEggs: true },
  vet: { roleLabel: "Veterinary Professional", ...NONE, canManagePoultry: true, canRecordFeed: true, canRecordHealth: true, canRecordMortality: true },
  viewer: { roleLabel: "Viewer", ...NONE },
};

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "sharedFarms", F), { name: "Hill", ownerUid: "owner", currency: "UGX", createdAt: new Date(), updatedAt: new Date() });
    for (const [uid, r] of Object.entries(ROLES)) {
      await setDoc(doc(db, "sharedFarms", F, "members", uid), { uid, email: uid + "@x.ug", name: uid, addedBy: "owner", createdAt: new Date(), updatedAt: new Date(), ...r });
    }
  });
});

const base = (uid, over = {}) => ({ userId: uid, farmId: F, clientUpdatedAt: 1700000000000, createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...over });
const batch = (uid, over = {}) => base(uid, { batchName: "ISA 1", breedId: "b1", breedName: "ISA Brown", birdType: "LAYERS", initialQuantity: 500, currentQuantity: 490, acquisitionDate: 1700000000000, ageInWeeksAtAcquisition: 1, housingLocation: "A", costPerBird: 4200.0, totalAcquisitionCost: 2100000.0, supplier: "U", status: "ACTIVE", notes: "", ...over });
const tx = (uid, over = {}) => base(uid, { enterpriseId: "e1", type: "INCOME", category: "Eggs", description: "20 trays", amount: 260000.0, amountMinor: 26000000, paymentMethod: "Cash", counterpartyName: "Bakery", referenceCode: "R1", taxable: false, taxAmountMinor: 0, date: 1700000000000, ...over });
const task = (uid, over = {}) => base(uid, { title: "Footbath", description: "", category: "CLEANING_BIOSECURITY", priority: "URGENT", assigneeName: "Kato", dueAtMillis: 1700005000000, recurringDaily: false, completed: false, ...over });
const put = (db, col, id, data) => setDoc(doc(db, "sharedFarms", F, col, id), data);
const seed = (col, id, data) => env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), "sharedFarms", F, col, id), { ...data, createdAt: new Date(), updatedAt: new Date() }));

test("finance is for people with the finance switch; poultry for the livestock switch", async () => {
  await assertSucceeds(put(as("accountant"), "financialTransactions", "t1", tx("accountant")));
  await assertSucceeds(put(as("owner"), "financialTransactions", "t2", tx("owner")));
  await assertFails(put(as("worker"), "financialTransactions", "t3", tx("worker")));
  await assertFails(put(as("viewer"), "financialTransactions", "t4", tx("viewer")));
  await assertFails(put(as("accountant"), "poultryBatches", "b1", batch("accountant")));
  await assertSucceeds(put(as("worker"), "poultryBatches", "b1", batch("worker")));
  await assertSucceeds(put(as("vet"), "poultryBatches", "b2", batch("vet")));
});

test("reads follow the same switches", async () => {
  await seed("financialTransactions", "t1", tx("owner"));
  await seed("poultryBatches", "b1", batch("owner"));
  await assertSucceeds(getDoc(doc(as("accountant"), "sharedFarms", F, "financialTransactions", "t1")));
  await assertSucceeds(getDocs(collection(as("owner"), "sharedFarms", F, "financialTransactions")));
  await assertFails(getDoc(doc(as("worker"), "sharedFarms", F, "financialTransactions", "t1")));
  await assertFails(getDocs(collection(as("viewer"), "sharedFarms", F, "financialTransactions")));
  await assertFails(getDoc(doc(as("accountant"), "sharedFarms", F, "poultryBatches", "b1")));
  await assertSucceeds(getDoc(doc(as("worker"), "sharedFarms", F, "poultryBatches", "b1")));
  await assertFails(getDoc(doc(as("viewer"), "sharedFarms", F, "poultryBatches", "b1")));
});

test("tasks are visible to every member; only people with an operational switch can write them", async () => {
  await seed("farmTasks", "k1", task("owner"));
  for (const u of ["viewer", "accountant", "worker", "owner"]) await assertSucceeds(getDoc(doc(as(u), "sharedFarms", F, "farmTasks", "k1")));
  await assertSucceeds(put(as("worker"), "farmTasks", "k2", task("worker")));
  await assertFails(put(as("viewer"), "farmTasks", "k3", task("viewer")));
});

test("non-members and anonymous sessions see nothing and write nothing", async () => {
  await seed("poultryBatches", "b1", batch("owner"));
  await assertFails(getDoc(doc(as("eve"), "sharedFarms", F, "poultryBatches", "b1")));
  await assertFails(put(as("eve"), "poultryBatches", "b9", batch("eve")));
  const anon = env.authenticatedContext("worker", { firebase: { sign_in_provider: "anonymous" } }).firestore();
  await assertFails(getDoc(doc(anon, "sharedFarms", F, "poultryBatches", "b1")));
  await assertFails(put(anon, "poultryBatches", "b9", batch("worker")));
  await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), "sharedFarms", F, "poultryBatches", "b1")));
});

test("a record must name this farm and its true author", async () => {
  await assertFails(put(as("worker"), "poultryBatches", "b1", batch("worker", { farmId: "other_farm" })));
  await assertFails(put(as("worker"), "poultryBatches", "b1", batch("owner")));            // forged author
  await assertSucceeds(put(as("worker"), "poultryBatches", "b1", batch("worker")));
});

test("typed validation and the key whitelist still apply", async () => {
  await assertFails(put(as("accountant"), "financialTransactions", "t1", tx("accountant", { amountMinor: -5 })));
  await assertFails(put(as("accountant"), "financialTransactions", "t1", tx("accountant", { junk: "x".repeat(50) })));
  await assertFails(put(as("accountant"), "financialTransactions", "t1", tx("accountant", { createdAt: new Date("2031-01-01") })));
  await assertFails(put(as("worker"), "poultryBatches", "b1", batch("worker", { status: "WHATEVER" })));
  await assertFails(put(as("worker"), "notARealCollection", "x", { userId: "worker", farmId: F }));
});

test("another member may edit a record but cannot change its author, farm or creation time", async () => {
  await seed("poultryBatches", "b1", batch("worker"));
  const vet = as("vet");
  const ref = doc(vet, "sharedFarms", F, "poultryBatches", "b1");
  await assertSucceeds(updateDoc(ref, { currentQuantity: 480, clientUpdatedAt: 1700000001000, updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { userId: "vet", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { farmId: "other", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(ref, { createdAt: new Date("2020-01-01"), updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(as("accountant"), "sharedFarms", F, "poultryBatches", "b1"), { currentQuantity: 1, clientUpdatedAt: 1700000002000, updatedAt: serverTimestamp() }));
});

test("delete follows the write switch", async () => {
  await seed("financialTransactions", "t1", tx("owner"));
  await assertFails(deleteDoc(doc(as("worker"), "sharedFarms", F, "financialTransactions", "t1")));
  await assertFails(deleteDoc(doc(as("viewer"), "sharedFarms", F, "financialTransactions", "t1")));
  await assertSucceeds(deleteDoc(doc(as("accountant"), "sharedFarms", F, "financialTransactions", "t1")));
});

test("a removed member loses access to records at once", async () => {
  await seed("poultryBatches", "b1", batch("owner"));
  await assertSucceeds(getDoc(doc(as("worker"), "sharedFarms", F, "poultryBatches", "b1")));
  await env.withSecurityRulesDisabled((ctx) => deleteDoc(doc(ctx.firestore(), "sharedFarms", F, "members", "worker")));
  await assertFails(getDoc(doc(as("worker"), "sharedFarms", F, "poultryBatches", "b1")));
});

test("a role downgrade takes effect on the next request", async () => {
  await seed("financialTransactions", "t1", tx("owner"));
  await assertSucceeds(getDoc(doc(as("accountant"), "sharedFarms", F, "financialTransactions", "t1")));
  await env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), "sharedFarms", F, "members", "accountant"), { canViewFinance: false }));
  await assertFails(getDoc(doc(as("accountant"), "sharedFarms", F, "financialTransactions", "t1")));
});
