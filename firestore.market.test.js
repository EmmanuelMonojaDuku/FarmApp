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
  deliveryNote: "Deliver to Ntinda", paymentMethod: "MOBILE_MONEY", paymentStatus: "UNPAID", status: "REQUESTED", clientUpdatedAt: 1700000000000, createdAt: past(), updatedAt: past(), ...over,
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

// ── Payments (tracking only, no processing) ───────────────────────────────────────────
async function acceptedOrder(id = "o1", over = {}) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("marketOrders").doc(id).set(order({ status: "ACCEPTED", ...over }));
  });
}

test("payments: order creation must start unpaid with a valid method and no seller-owned payment fields", async () => {
  const b = db(BOB);
  await assertFails(b.collection("marketOrders").doc("p1").set(order({ paymentStatus: "SELLER_CONFIRMED" })));
  await assertFails(b.collection("marketOrders").doc("p2").set(order({ paymentMethod: "BITCOIN" })));
  await assertFails(b.collection("marketOrders").doc("p3").set(order({ paymentRef: "TX1" })));
  await assertFails(b.collection("marketOrders").doc("p4").set(order({ payoutInfo: "send it here" })));
  const { paymentMethod, paymentStatus, ...legacy } = order();
  await assertFails(b.collection("marketOrders").doc("p5").set(legacy));
});

test("payments: buyer marks paid, seller confirms or disputes; nobody else can touch payment", async () => {
  await acceptedOrder();
  const ref = (uid) => db(uid).collection("marketOrders").doc("o1");
  // Seller cannot claim the buyer paid, buyer cannot confirm their own payment, outsiders cannot do either.
  await assertFails(ref(ALICE).update(upd({ paymentStatus: "BUYER_MARKED_PAID" })));
  await assertFails(ref(BOB).update(upd({ paymentStatus: "SELLER_CONFIRMED" })));
  await assertFails(ref(CAROL).update(upd({ paymentStatus: "BUYER_MARKED_PAID", paymentRef: "X" })));
  await assertFails(ref(BOB).update(upd({ paymentStatus: "BUYER_MARKED_PAID", paymentMethod: "BITCOIN" })));
  await assertFails(ref(BOB).update(upd({ paymentStatus: "BUYER_MARKED_PAID", paymentRef: "x".repeat(81) })));
  await assertFails(ref(BOB).update(upd({ paymentStatus: "BUYER_MARKED_PAID", totalMinor: 1 })));
  await assertSucceeds(ref(BOB).update(upd({ paymentStatus: "BUYER_MARKED_PAID", paymentMethod: "MOBILE_MONEY", paymentRef: "MP240101.1234" })));
  // Once marked, the buyer cannot flip it back or edit the reference; the seller decides.
  await assertFails(ref(BOB).update(upd({ paymentStatus: "UNPAID" })));
  await assertSucceeds(ref(ALICE).update(upd({ paymentStatus: "UNPAID" })));
  await assertSucceeds(ref(BOB).update(upd({ paymentStatus: "BUYER_MARKED_PAID", paymentRef: "MP240101.9999" })));
  await assertSucceeds(ref(ALICE).update(upd({ paymentStatus: "SELLER_CONFIRMED" })));
  await assertFails(ref(ALICE).update(upd({ paymentStatus: "UNPAID" })));
  await assertFails(ref(BOB).update(upd({ paymentStatus: "BUYER_MARKED_PAID" })));
});

test("payments: only the seller edits payout instructions; payment is blocked before acceptance", async () => {
  await acceptedOrder();
  await assertSucceeds(db(ALICE).collection("marketOrders").doc("o1").update(upd({ payoutInfo: "MTN MoMo 0772 123 456" })));
  await assertFails(db(BOB).collection("marketOrders").doc("o1").update(upd({ payoutInfo: "pay my account instead" })));
  await assertFails(db(ALICE).collection("marketOrders").doc("o1").update(upd({ payoutInfo: "x".repeat(201) })));
  await testEnv.withSecurityRulesDisabled(async (ctx) => { await ctx.firestore().collection("marketOrders").doc("o2").set(order()); });
  await assertFails(db(BOB).collection("marketOrders").doc("o2").update(upd({ paymentStatus: "BUYER_MARKED_PAID" })));
  await assertFails(db(ALICE).collection("marketOrders").doc("o2").update(upd({ paymentStatus: "SELLER_CONFIRMED" })));
});

test("payments: orders created before payment tracking existed still work (missing field reads as unpaid)", async () => {
  const { paymentMethod, paymentStatus, ...legacy } = order({ status: "ACCEPTED" });
  await testEnv.withSecurityRulesDisabled(async (ctx) => { await ctx.firestore().collection("marketOrders").doc("old").set(legacy); });
  await assertSucceeds(db(BOB).collection("marketOrders").doc("old").update(upd({ paymentStatus: "BUYER_MARKED_PAID", paymentMethod: "CASH" })));
});

// ── Guests (anonymous sessions) ─────────────────────────────────────────────────────
const guest = () => testEnv.authenticatedContext("guest_1", { firebase: { sign_in_provider: "anonymous" } }).firestore();

test("guests can browse listings but cannot list, enquire, order, report or edit", async () => {
  await seedListing("l1");
  const g = guest();
  await assertSucceeds(g.collection("marketListings").doc("l1").get());
  await assertSucceeds(g.collection("marketListings").where("moderationStatus", "==", "OK").orderBy("createdAt", "desc").limit(30).get());
  await assertFails(g.collection("marketListings").doc("g1").set(listing({ sellerId: "guest_1" })));
  await assertFails(g.collection("marketEnquiries").doc("ge").set(enquiry({ buyerId: "guest_1" })));
  await assertFails(g.collection("marketOrders").doc("go").set(order({ buyerId: "guest_1" })));
  await assertFails(g.collection("marketReports").doc("l1_guest_1").set(report({ reporterId: "guest_1" })));
  // A listing a guest somehow owns (e.g. the same uid before it was an anonymous session) cannot be changed or deleted either.
  await assertFails(g.collection("marketListings").doc("l1").update({ quantity: 1, clientUpdatedAt: 1, updatedAt: past() }));
  await assertFails(g.collection("marketListings").doc("l1").delete());
});

// ── Photos and search tokens ───────────────────────────────────────────────────────
const photo = (n) => `https://firebasestorage.googleapis.com/v0/b/demo.appspot.com/o/marketListings%2F${ALICE}%2Fl1%2F${n}.jpg?alt=media&token=t${n}`;

test("listing photos: up to five https URLs; anything else is rejected", async () => {
  const a = db(ALICE);
  await assertSucceeds(a.collection("marketListings").doc("l1").set(listing({ photoUrls: [photo(1), photo(2), photo(3), photo(4), photo(5)] })));
  await assertFails(a.collection("marketListings").doc("l2").set(listing({ photoUrls: [photo(1), photo(2), photo(3), photo(4), photo(5), photo(6)] })));
  await assertFails(a.collection("marketListings").doc("l3").set(listing({ photoUrls: ["http://evil.example/x.jpg"] })));
  await assertFails(a.collection("marketListings").doc("l4").set(listing({ photoUrls: [123] })));
  await assertFails(a.collection("marketListings").doc("l5").set(listing({ photoUrls: "https://x" })));
  await assertFails(a.collection("marketListings").doc("l6").set(listing({ photoUrls: ["https://" + "a".repeat(800)] })));
  await assertSucceeds(a.collection("marketListings").doc("l1").update({ photoUrls: [photo(1)], clientUpdatedAt: 2, updatedAt: past() }));
  await assertFails(db(BOB).collection("marketListings").doc("l1").update({ photoUrls: [], clientUpdatedAt: 2, updatedAt: past() }));
});

test("search tokens: bounded list, writable only by the seller", async () => {
  const a = db(ALICE);
  const tokens = ["la", "lay", "laye", "layer", "he", "hen", "hens"];
  await assertSucceeds(a.collection("marketListings").doc("l1").set(listing({ searchTokens: tokens })));
  await assertFails(a.collection("marketListings").doc("l2").set(listing({ searchTokens: Array.from({ length: 81 }, (_, i) => `t${i}`) })));
  await assertFails(a.collection("marketListings").doc("l3").set(listing({ searchTokens: "layer" })));
  await assertFails(db(BOB).collection("marketListings").doc("l1").update({ searchTokens: ["hacked"], clientUpdatedAt: 2, updatedAt: past() }));
  await assertSucceeds(db(BOB).collection("marketListings").where("moderationStatus", "==", "OK").where("searchTokens", "array-contains", "lay").orderBy("createdAt", "desc").limit(30).get());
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
