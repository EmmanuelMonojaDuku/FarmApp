import { createRequire } from "node:module";
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";

const require = createRequire(import.meta.url);
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { serverTimestamp, doc, setDoc, getDoc, getDocs, updateDoc, deleteDoc, writeBatch, collection, collectionGroup, query, where } =
  require("firebase/firestore");

let env;
const [host, portStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
before(async () => {
  env = await initializeTestEnvironment({ projectId: process.env.GCP_PROJECT || "demo-no-project", firestore: { rules: fs.readFileSync("./firestore.rules", "utf8"), host, port: parseInt(portStr, 10) } });
});
after(async () => { if (env) await env.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); });

const GOOGLE = (email) => ({ email, email_verified: true, firebase: { sign_in_provider: "google.com" } });
const ANON = { firebase: { sign_in_provider: "anonymous" } };
const as = (uid, email) => env.authenticatedContext(uid, GOOGLE(email)).firestore();
const F = "farm_1";
const ALL = { canManagePoultry: true, canRecordFeed: true, canRecordHealth: true, canRecordMortality: true, canRecordEggs: true, canViewFinance: true, canManageSettings: true };
const NONE = Object.fromEntries(Object.keys(ALL).map((k) => [k, false]));
const FLAGS = { Accountant: { ...NONE, canViewFinance: true }, Viewer: NONE, "Farm Worker": { ...NONE, canManagePoultry: true, canRecordFeed: true } };

async function createFarm(db = as("owner", "owner@x.ug")) {
  const b = writeBatch(db);
  b.set(doc(db, "sharedFarms", F), { name: "Hill Farm", ownerUid: "owner", currency: "UGX", createdAt: serverTimestamp(), updatedAt: serverTimestamp() });
  b.set(doc(db, "sharedFarms", F, "members", "owner"), { uid: "owner", email: "owner@x.ug", name: "Owner", roleLabel: "Owner", addedBy: "owner", ...ALL, createdAt: serverTimestamp(), updatedAt: serverTimestamp() });
  return b.commit();
}
const invite = (db, email, roleLabel, flags = FLAGS[roleLabel]) =>
  setDoc(doc(db, "sharedFarms", F, "invites", email), { email, roleLabel, invitedBy: "owner", ...flags, createdAt: serverTimestamp() });
function accept(db, uid, email, roleLabel, flags = FLAGS[roleLabel], over = {}) {
  const b = writeBatch(db);
  b.set(doc(db, "sharedFarms", F, "members", uid), { uid, email, name: "Joiner", roleLabel, addedBy: "owner", ...flags, createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...over });
  b.delete(doc(db, "sharedFarms", F, "invites", email));
  return b.commit();
}
async function seedMember(uid, email, roleLabel) {
  await createFarm();
  await invite(as("owner", "owner@x.ug"), email, roleLabel);
  await accept(as(uid, email), uid, email, roleLabel);
}

test("a signed-in user can create a farm they own, with their owner membership; anonymous and impersonation cannot", async () => {
  await assertSucceeds(createFarm());
  await env.clearFirestore();
  const anon = env.authenticatedContext("v", ANON).firestore();
  await assertFails(setDoc(doc(anon, "sharedFarms", "f2"), { name: "x", ownerUid: "v", currency: "UGX", createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
  const eve = as("eve", "eve@x.ug");
  await assertFails(setDoc(doc(eve, "sharedFarms", "f3"), { name: "x", ownerUid: "owner", currency: "UGX", createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
  await assertFails(setDoc(doc(eve, "sharedFarms", "f4"), { name: "", ownerUid: "eve", currency: "UGX", createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
});

test("a farm cannot be created without the owner membership, and the owner member doc must be Owner with all switches", async () => {
  const db = as("owner", "owner@x.ug");
  await assertFails(setDoc(doc(db, "sharedFarms", F, "members", "owner"), { uid: "owner", email: "o@x.ug", name: "O", roleLabel: "Owner", addedBy: "owner", ...ALL, createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
  const b = writeBatch(db);
  b.set(doc(db, "sharedFarms", F), { name: "Hill", ownerUid: "owner", currency: "UGX", createdAt: serverTimestamp(), updatedAt: serverTimestamp() });
  b.set(doc(db, "sharedFarms", F, "members", "owner"), { uid: "owner", email: "o@x.ug", name: "O", roleLabel: "Viewer", addedBy: "owner", ...NONE, createdAt: serverTimestamp(), updatedAt: serverTimestamp() });
  await assertFails(b.commit());
});

test("strangers cannot read a farm, its members or invites; members can read farm and team", async () => {
  await seedMember("acc", "acc@x.ug", "Accountant");
  const stranger = as("eve", "eve@x.ug");
  await assertFails(getDoc(doc(stranger, "sharedFarms", F)));
  await assertFails(getDocs(collection(stranger, "sharedFarms", F, "members")));
  await assertFails(getDocs(collection(stranger, "sharedFarms", F, "invites")));
  const acc = as("acc", "acc@x.ug");
  await assertSucceeds(getDoc(doc(acc, "sharedFarms", F)));
  await assertSucceeds(getDocs(collection(acc, "sharedFarms", F, "members")));
  await assertFails(getDocs(collection(acc, "sharedFarms", F, "invites")));
  await assertFails(getDocs(collection(acc, "sharedFarms")));
});

test("only the owner can invite; the invite must match its id, a real role, and can never grant Owner", async () => {
  await createFarm();
  const owner = as("owner", "owner@x.ug");
  await assertSucceeds(invite(owner, "kato@x.ug", "Farm Worker"));
  await assertFails(invite(owner, "Kato@x.ug", "Farm Worker"));            // upper case id
  await assertFails(invite(owner, "kato2@x.ug", "Owner", ALL));            // cannot invite an owner
  await assertFails(invite(owner, "kato3@x.ug", "Chief", NONE));           // unknown role
  await assertFails(invite(owner, "kato4@x.ug", "Viewer", { ...NONE, canViewFinance: "yes" }));
  await assertFails(setDoc(doc(owner, "sharedFarms", F, "invites", "a@x.ug"), { email: "b@x.ug", roleLabel: "Viewer", invitedBy: "owner", ...NONE, createdAt: serverTimestamp() }));
  const worker = as("w", "w@x.ug");
  await assertFails(invite(worker, "z@x.ug", "Viewer"));                   // not even a member
});

test("the invited verified email can accept exactly what was granted, once", async () => {
  await createFarm();
  await invite(as("owner", "owner@x.ug"), "acc@x.ug", "Accountant");
  const acc = as("acc", "acc@x.ug");
  await assertSucceeds(accept(acc, "acc", "acc@x.ug", "Accountant"));
  await assertSucceeds(getDoc(doc(acc, "sharedFarms", F)));
  await assertFails(accept(acc, "acc", "acc@x.ug", "Accountant"));         // invite already consumed
});

test("acceptance cannot escalate role or switches, use someone else's uid or email, or skip deleting the invite", async () => {
  await createFarm();
  await invite(as("owner", "owner@x.ug"), "acc@x.ug", "Accountant");
  const acc = as("acc", "acc@x.ug");
  await assertFails(accept(acc, "acc", "acc@x.ug", "Farm Manager"));                       // different role
  await assertFails(accept(acc, "acc", "acc@x.ug", "Accountant", ALL));                    // more switches
  await assertFails(accept(acc, "acc", "acc@x.ug", "Accountant", FLAGS.Accountant, { email: "other@x.ug" }));
  await assertFails(accept(acc, "acc", "acc@x.ug", "Accountant", FLAGS.Accountant, { addedBy: "acc" }));
  const other = as("mallory", "mallory@x.ug");
  await assertFails(accept(other, "mallory", "mallory@x.ug", "Accountant"));              // no invite for her
});

test("an unverified email or anonymous session cannot accept an invite", async () => {
  await createFarm();
  await invite(as("owner", "owner@x.ug"), "acc@x.ug", "Accountant");
  const unverified = env.authenticatedContext("acc", { email: "acc@x.ug", email_verified: false, firebase: { sign_in_provider: "password" } }).firestore();
  await assertFails(accept(unverified, "acc", "acc@x.ug", "Accountant"));
  const anon = env.authenticatedContext("acc", ANON).firestore();
  await assertFails(accept(anon, "acc", "acc@x.ug", "Accountant"));
});

test("invitees find their invitations; others do not see them", async () => {
  await createFarm();
  await invite(as("owner", "owner@x.ug"), "acc@x.ug", "Accountant");
  const acc = as("acc", "acc@x.ug");
  const res = await assertSucceeds(getDocs(query(collectionGroup(acc, "invites"), where("email", "==", "acc@x.ug"))));
  if (res.size !== 1) throw new Error("expected one invite, got " + res.size);
  await assertFails(getDocs(query(collectionGroup(as("eve", "eve@x.ug"), "invites"), where("email", "==", "acc@x.ug"))));
});

test("members find their own memberships across farms but not other people's", async () => {
  await seedMember("acc", "acc@x.ug", "Accountant");
  const acc = as("acc", "acc@x.ug");
  const mine = await assertSucceeds(getDocs(query(collectionGroup(acc, "members"), where("uid", "==", "acc"))));
  if (mine.size !== 1) throw new Error("expected one membership");
  await assertFails(getDocs(query(collectionGroup(acc, "members"), where("uid", "==", "owner"))));
});

test("only the owner changes roles; the owner's own record and role label Owner are untouchable", async () => {
  await seedMember("acc", "acc@x.ug", "Accountant");
  const owner = as("owner", "owner@x.ug"), acc = as("acc", "acc@x.ug");
  const target = (db, uid) => doc(db, "sharedFarms", F, "members", uid);
  await assertSucceeds(updateDoc(target(owner, "acc"), { roleLabel: "Viewer", ...NONE, updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(target(owner, "acc"), { roleLabel: "Owner", ...ALL, updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(target(acc, "acc"), { canViewFinance: true, canManageSettings: true, updatedAt: serverTimestamp() })); // self-escalation
  await assertFails(updateDoc(target(acc, "owner"), { roleLabel: "Viewer", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(target(owner, "owner"), { canViewFinance: false, updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(target(owner, "acc"), { uid: "someone", updatedAt: serverTimestamp() }));
});

test("the owner can remove a member; a member can leave; nobody can remove the owner", async () => {
  await seedMember("acc", "acc@x.ug", "Accountant");
  const owner = as("owner", "owner@x.ug"), acc = as("acc", "acc@x.ug");
  await assertFails(deleteDoc(doc(acc, "sharedFarms", F, "members", "owner")));
  await assertFails(deleteDoc(doc(owner, "sharedFarms", F, "members", "owner")));
  await assertSucceeds(deleteDoc(doc(acc, "sharedFarms", F, "members", "acc")));
  await assertFails(getDoc(doc(acc, "sharedFarms", F)));                    // access ends immediately
  await invite(owner, "w@x.ug", "Farm Worker");
  await accept(as("w", "w@x.ug"), "w", "w@x.ug", "Farm Worker");
  await assertSucceeds(deleteDoc(doc(owner, "sharedFarms", F, "members", "w")));
});

test("farm settings: only the owner renames; ownership cannot be transferred or the farm deleted", async () => {
  await seedMember("acc", "acc@x.ug", "Accountant");
  const owner = as("owner", "owner@x.ug"), acc = as("acc", "acc@x.ug");
  await assertSucceeds(updateDoc(doc(owner, "sharedFarms", F), { name: "Renamed", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(acc, "sharedFarms", F), { name: "Hijack", updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(owner, "sharedFarms", F), { ownerUid: "acc", updatedAt: serverTimestamp() }));
  await assertFails(deleteDoc(doc(owner, "sharedFarms", F)));
});

test("audit log: members append as themselves with server time; only owner/settings role reads; never edited or deleted", async () => {
  await seedMember("acc", "acc@x.ug", "Accountant");
  await invite(as("owner", "owner@x.ug"), "w@x.ug", "Farm Worker");
  await accept(as("w", "w@x.ug"), "w", "w@x.ug", "Farm Worker");
  const log = (db, uid, over = {}) => setDoc(doc(db, "sharedFarms", F, "auditLog", "e" + Math.random().toString(36).slice(2)), { actorUid: uid, actorName: "A", action: "TX_ADDED", details: "UGX 5,000", createdAt: serverTimestamp(), ...over });
  const acc = as("acc", "acc@x.ug"), owner = as("owner", "owner@x.ug"), w = as("w", "w@x.ug");
  await assertSucceeds(log(acc, "acc"));
  await assertFails(log(acc, "owner"));                                      // cannot impersonate
  await assertFails(log(acc, "acc", { createdAt: new Date("2020-01-01") }));  // cannot backdate
  await assertFails(log(as("eve", "eve@x.ug"), "eve"));                      // non-member
  await assertSucceeds(getDocs(collection(owner, "sharedFarms", F, "auditLog")));
  await assertFails(getDocs(collection(w, "sharedFarms", F, "auditLog")));   // plain worker cannot read
  const entry = (await getDocs(collection(owner, "sharedFarms", F, "auditLog"))).docs[0].ref;
  await assertFails(updateDoc(entry, { action: "CHANGED" }));
  await assertFails(deleteDoc(entry));
  await assertFails(deleteDoc(doc(owner, "sharedFarms", F, "auditLog", entry.id)));
});
