import { createRequire } from "node:module";
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";

const require = createRequire(import.meta.url);
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const [host, portStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const ALICE = "alice_seller", BOB = "bob_buyer", CAROL = "carol_other", MOD = "mod_user";

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: fs.readFileSync("./firestore.rules", "utf8"), host, port: parseInt(portStr, 10) },
  });
});
after(async () => { if (testEnv) await testEnv.cleanup(); });
beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("marketModerators").doc(MOD).set({ since: 1 });
  });
});

const past = () => new Date(Date.now() - 5000);
const db = (uid) => testEnv.authenticatedContext(uid).firestore();

const listing = (over = {}) => ({
  sellerId: ALICE, sellerName: "Alice Farm", category: "POULTRY", title: "Layer hens point of lay",
  description: "Healthy", priceMinor: 2500000, currency: "UGX", unit: "bird", quantity: 40, district: "Wakiso",
  locationText: "Kasangati", status: "ACTIVE", moderationStatus: "OK", clientUpdatedAt: 1700000000000,
  createdAt: past(), updatedAt: past(), ...over,
});

async function seedListing(id = "l1", over = {}) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => { await ctx.firestore().collection("marketListings").doc(id).set(listing(over)); });
}

// ── Listings ───────────────────────────────────────────────────────────────────────
test("unauthenticated users cannot read marketplace data", async () => {
  await seedListing();
  const anon = testEnv.unauthenticatedContext().firestore();
  await assertFails(anon.collection("marketListings").doc("l1").get());
  await assertFails(anon.collection("marketListings").where("moderationStatus", "==", "OK").get());
});

test("a seller can create a valid listing; spoofing or invalid data is rejected", async () => {
  const a = db(ALICE);
  await assertSucceeds(a.collection("marketListings").doc("l1").set(listing()));
  await assertFails(a.collection("marketListings").doc("l2").set(listing({ sellerId: BOB })));
  await assertFails(a.collection("marketListings").doc("l3").set(listing({ moderationStatus: "REMOVED" })));
  await assertFails(a.collection("marketListings").doc("l4").set(listing({ category: "WEAPONS" })));
  await assertFails(a.collection("marketListings").doc("l5").set(listing({ priceMinor: -1 })));
  await assertFails(a.collection("marketListings").doc("l6").set(listing({ title: "ab" })));
  await assertFails(a.collection("marketListings").doc("l7").set(listing({ currency: "EUR" })));
  await assertFails(a.collection("marketListings").doc("l8").set(listing({ extra: "x" })));
  await assertFails(a.collection("marketListings").doc("l9").set(listing({ moderationNote: "approved" })));
});

test("other signed-in users can browse OK listings but only with a constrained query", async () => {
  await seedListing("l1"); await seedListing("l2", { moderationStatus: "REMOVED", title: "Bad listing" });
  const b = db(BOB);
  await assertSucceeds(b.collection("marketListings").doc("l1").get());
  await assertFails(b.collection("marketListings").doc("l2").get());
  await assertSucceeds(b.collection("marketListings").where("moderationStatus", "==", "OK").get());
  await assertFails(b.collection("marketListings").get());
  // Seller still sees their own removed listing; moderator sees it too.
  await assertSucceeds(db(ALICE).collection("marketListings").doc("l2").get());
  await assertSucceeds(db(ALICE).collection("marketListings").where("sellerId", "==", ALICE).get());
  await assertSucceeds(db(MOD).collection("marketListings").doc("l2").get());
});

test("only the seller can edit or delete a listing, and never the moderation fields", async () => {
  await seedListing();
  await assertSucceeds(db(ALICE).collection("marketListings").doc("l1").update({ quantity: 10, status: "PAUSED", clientUpdatedAt: 1700000000001, updatedAt: past() }));
  await assertFails(db(ALICE).collection("marketListings").doc("l1").update({ moderationStatus: "OK", moderationNote: "fine", updatedAt: past() }));
  await assertFails(db(ALICE).collection("marketListings").doc("l1").update({ sellerId: BOB, updatedAt: past() }));
  await assertFails(db(BOB).collection("marketListings").doc("l1").update({ quantity: 1, clientUpdatedAt: 1, updatedAt: past() }));
  await assertFails(db(BOB).collection("marketListings").doc("l1").delete());
  await assertSucceeds(db(ALICE).collection("marketListings").doc("l1").delete());
});

test("moderators can only change moderation fields; clients cannot grant moderator rights", async () => {
  await seedListing();
  const m = db(MOD);
  await assertSucceeds(m.collection("marketListings").doc("l1").update({ moderationStatus: "REMOVED", moderationNote: "Misleading", updatedAt: past() }));
  await assertFails(m.collection("marketListings").doc("l1").update({ priceMinor: 1, updatedAt: past() }));
  await assertFails(m.collection("marketListings").doc("l1").update({ moderationStatus: "BANNED", updatedAt: past() }));
  await assertFails(db(BOB).collection("marketListings").doc("l1").update({ moderationStatus: "REMOVED", updatedAt: past() }));
  await assertFails(db(BOB).collection("marketModerators").doc(BOB).set({ since: 1 }));
  await assertSucceeds(db(MOD).collection("marketModerators").doc(MOD).get());
  await assertFails(db(BOB).collection("marketModerators").doc(MOD).get());
});

// ── Enquiries ──────────────────────────────────────────────────────────────────────
const enquiry = (over = {}) => ({
  listingId: "l1", listingTitle: "Layer hens", sellerId: ALICE, buyerId: BOB, buyerName: "Bob", buyerContact: "+256700000001",
  message: "Is delivery possible?", status: "OPEN", clientUpdatedAt: 1700000000000, createdAt: past(), updatedAt: past(), ...over,
});

test("enquiries: buyer creates, seller replies, outsiders see nothing", async () => {
  await assertSucceeds(db(BOB).collection("marketEnquiries").doc("e1").set(enquiry()));
  await assertFails(db(BOB).collection("marketEnquiries").doc("e2").set(enquiry({ buyerId: CAROL })));
  await assertFails(db(ALICE).collection("marketEnquiries").doc("e3").set(enquiry({ buyerId: ALICE })));
  await assertFails(db(BOB).collection("marketEnquiries").doc("e4").set(enquiry({ status: "REPLIED" })));
  await assertFails(db(BOB).collection("marketEnquiries").doc("e5").set(enquiry({ message: "" })));
  await assertSucceeds(db(ALICE).collection("marketEnquiries").doc("e1").get());
  await assertSucceeds(db(ALICE).collection("marketEnquiries").where("sellerId", "==", ALICE).get());
  await assertFails(db(CAROL).collection("marketEnquiries").doc("e1").get());
  await assertFails(db(CAROL).collection("marketEnquiries").where("sellerId", "==", ALICE).get());
  await assertFails(db(BOB).collection("marketEnquiries").doc("e1").update({ reply: "self reply", status: "REPLIED", updatedAt: past() }));
  await assertSucceeds(db(ALICE).collection("marketEnquiries").doc("e1").update({ reply: "Yes, within Wakiso", status: "REPLIED", clientUpdatedAt: 2, updatedAt: past() }));
  await assertFails(db(BOB).collection("marketEnquiries").doc("e1").update({ reply: "tampered", status: "CLOSED", updatedAt: past() }));
  await assertSucceeds(db(BOB).collection("marketEnquiries").doc("e1").update({ status: "CLOSED", clientUpdatedAt: 3, updatedAt: past() }));
  await assertFails(db(BOB).collection("marketEnquiries").doc("e1").delete());
});

// ── Orders ─────────────────────────────────────────────────────────────────────────
const order = (over = {}) => ({
  listingId: "l1", listingTitle: "Layer hens", sellerId: ALICE, sellerName: "Alice Farm", buyerId: BOB, buyerName: "Bob",
  buyerContact: "+256700000001", quantity: 4, unit: "bird", unitPriceMinor: 2500000, totalMinor: 10000000, currency: "UGX",
  deliveryNote: "Deliver to Ntinda", status: "REQUESTED", clientUpdatedAt: 1700000000000, createdAt: past(), updatedAt: past(), ...over,
});
const upd = (o) => ({ clientUpdatedAt: 5, updatedAt: past(), ...o });

test("orders: creation rules (identity, totals, initial status, no seller-owned fields)", async () => {
  const b = db(BOB);
  await assertSucceeds(b.collection("marketOrders").doc("o1").set(order()));
  await assertFails(b.collection("marketOrders").doc("o2").set(order({ totalMinor: 1 })));
  await assertFails(b.collection("marketOrders").doc("o3").set(order({ status: "ACCEPTED" })));
  await assertFails(b.collection("marketOrders").doc("o4").set(order({ quantity: 0, totalMinor: 0 })));
  await assertFails(b.collection("marketOrders").doc("o5").set(order({ buyerId: CAROL })));
  await assertFails(b.collection("marketOrders").doc("o6").set(order({ sellerContact: "+256700000009" })));
  await assertFails(db(ALICE).collection("marketOrders").doc("o7").set(order({ buyerId: ALICE })));
  await assertFails(b.collection("marketOrders").doc("o8").set(order({ currency: "BTC" })));
});

test("orders: only valid transitions by the right party; privacy of other users' orders", async () => {
  await assertSucceeds(db(BOB).collection("marketOrders").doc("o1").set(order()));
  await assertFails(db(CAROL).collection("marketOrders").doc("o1").get());
  await assertFails(db(CAROL).collection("marketOrders").where("sellerId", "==", ALICE).get());
  await assertSucceeds(db(ALICE).collection("marketOrders").where("sellerId", "==", ALICE).get());
  // Seller cannot skip steps; buyer cannot accept.
  await assertFails(db(ALICE).collection("marketOrders").doc("o1").update(upd({ status: "DELIVERED" })));
  await assertFails(db(BOB).collection("marketOrders").doc("o1").update(upd({ status: "ACCEPTED" })));
  await assertFails(db(BOB).collection("marketOrders").doc("o1").update(upd({ status: "CANCELLED", sellerNote: "forged" })));
  await assertFails(db(ALICE).collection("marketOrders").doc("o1").update(upd({ status: "ACCEPTED", totalMinor: 1 })));
  await assertSucceeds(db(ALICE).collection("marketOrders").doc("o1").update(upd({ status: "ACCEPTED", sellerContact: "+256700000009", sellerNote: "Ready Friday" })));
  // After acceptance the buyer can no longer cancel; seller moves it forward.
  await assertFails(db(BOB).collection("marketOrders").doc("o1").update(upd({ status: "CANCELLED" })));
  await assertSucceeds(db(ALICE).collection("marketOrders").doc("o1").update(upd({ status: "IN_TRANSIT" })));
  await assertSucceeds(db(ALICE).collection("marketOrders").doc("o1").update(upd({ status: "DELIVERED" })));
  await assertFails(db(ALICE).collection("marketOrders").doc("o1").update(upd({ status: "CANCELLED" })));
  await assertFails(db(ALICE).collection("marketOrders").doc("o1").delete());
});

test("orders: buyer can cancel while still requested", async () => {
  await assertSucceeds(db(BOB).collection("marketOrders").doc("o1").set(order()));
  await assertSucceeds(db(BOB).collection("marketOrders").doc("o1").update(upd({ status: "CANCELLED" })));
});

// ── Reports ────────────────────────────────────────────────────────────────────────
const report = (over = {}) => ({
  listingId: "l1", listingTitle: "Layer hens", sellerId: ALICE, reporterId: BOB, reason: "Looks like a scam",
  status: "OPEN", createdAt: past(), updatedAt: past(), ...over,
});

test("reports: one per reporter per listing, private to reporter and moderators", async () => {
  await assertSucceeds(db(BOB).collection("marketReports").doc(`l1_${BOB}`).set(report()));
  await assertFails(db(BOB).collection("marketReports").doc("random_id").set(report()));
  await assertFails(db(CAROL).collection("marketReports").doc(`l1_${CAROL}`).set(report({ reporterId: BOB })));
  await assertFails(db(ALICE).collection("marketReports").doc(`l1_${ALICE}`).set(report({ reporterId: ALICE })));
  await assertFails(db(BOB).collection("marketReports").doc(`l1_${BOB}`).set(report({ reason: "second report" }))); // duplicate = update, denied
  await assertSucceeds(db(BOB).collection("marketReports").doc(`l1_${BOB}`).get());
  await assertFails(db(CAROL).collection("marketReports").doc(`l1_${BOB}`).get());
  await assertFails(db(ALICE).collection("marketReports").doc(`l1_${BOB}`).get());
  await assertSucceeds(db(MOD).collection("marketReports").where("status", "==", "OPEN").get());
  await assertFails(db(BOB).collection("marketReports").doc(`l1_${BOB}`).update({ status: "DISMISSED", updatedAt: past() }));
  await assertSucceeds(db(MOD).collection("marketReports").doc(`l1_${BOB}`).update({ status: "ACTIONED", updatedAt: past() }));
});
