import { createRequire } from "node:module";
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";

const require = createRequire(import.meta.url);
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const firebase = require("firebase/compat/app");
require("firebase/compat/firestore");
const NOW = () => firebase.firestore.FieldValue.serverTimestamp();

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const [host, portStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const ANON = { firebase: { sign_in_provider: "anonymous" } };

before(async () => {
  testEnv = await initializeTestEnvironment({ projectId: PROJECT_ID, firestore: { rules: fs.readFileSync("./firestore.rules", "utf8"), host, port: parseInt(portStr, 10) } });
});
after(async () => { if (testEnv) await testEnv.cleanup(); });
beforeEach(async () => { await testEnv.clearFirestore(); });

const msg = (uid, over = {}) => ({ uid, name: "Ada", email: "ada@example.com", subject: "Help", message: "I need help with my farm records.", source: "website", createdAt: NOW(), ...over });
const send = (db, uid, over = {}, limit = { lastAt: NOW() }) => {
  const b = db.batch();
  if (limit) b.set(db.collection("contactLimits").doc(uid), limit);
  b.set(db.collection("contactMessages").doc(), msg(uid, over));
  return b.commit();
};
const anon = (uid = "visitor1") => testEnv.authenticatedContext(uid, ANON).firestore();

test("a visitor (anonymous) can send a valid message together with the rate-limit stamp", async () => {
  await assertSucceeds(send(anon(), "visitor1"));
  await assertSucceeds(send(testEnv.authenticatedContext("farmer1").firestore(), "farmer1", { source: "app" }));
});

test("unauthenticated users cannot send", async () => {
  await assertFails(send(testEnv.unauthenticatedContext().firestore(), "x"));
});

test("a second message inside a minute is rejected; after a minute it is allowed", async () => {
  await assertSucceeds(send(anon(), "visitor1"));
  await assertFails(send(anon(), "visitor1"));
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("contactLimits").doc("visitor1").set({ lastAt: new Date(Date.now() - 120_000) });
  });
  await assertSucceeds(send(anon(), "visitor1"));
});

test("the limit stamp cannot be skipped, forged or written for someone else", async () => {
  await assertFails(send(anon(), "visitor1", {}, null));                                    // message without a stamp
  await assertFails(send(anon(), "visitor1", {}, { lastAt: new Date(0) }));                 // client-chosen time
  await assertFails(send(anon(), "visitor1", {}, { lastAt: NOW(), extra: 1 }));
  await assertFails(anon("visitor1").collection("contactLimits").doc("someoneElse").set({ lastAt: NOW() }));
  await assertFails(send(anon("visitor1"), "someoneElse"));                                 // uid must be the caller
});

test("message content is validated", async () => {
  for (const [label, over] of [
    ["bad email", { email: "nope" }], ["email with spaces", { email: "a b@c.com" }], ["empty name", { name: "" }], ["long name", { name: "x".repeat(101) }],
    ["empty subject", { subject: "" }], ["long subject", { subject: "x".repeat(151) }], ["short message", { message: "too short" }],
    ["long message", { message: "x".repeat(2001) }], ["bad source", { source: "email" }], ["extra field", { admin: true }],
    ["client createdAt", { createdAt: new Date() }], ["number name", { name: 5 }],
  ]) {
    const uid = "val_" + label.replace(/\W/g, "");
    await assertFails(send(testEnv.authenticatedContext(uid, ANON).firestore(), uid, over));
  }
  const uid = "val_ok";
  await assertSucceeds(send(testEnv.authenticatedContext(uid, ANON).firestore(), uid, { message: "x".repeat(2000), name: "x".repeat(100) }));
});

test("messages cannot be read, changed or deleted from a client", async () => {
  await assertSucceeds(send(anon(), "visitor1"));
  let id;
  await testEnv.withSecurityRulesDisabled(async (ctx) => { id = (await ctx.firestore().collection("contactMessages").get()).docs[0].id; });
  for (const db of [anon(), anon("other"), testEnv.authenticatedContext("farmer1").firestore()]) {
    await assertFails(db.collection("contactMessages").doc(id).get());
    await assertFails(db.collection("contactMessages").get());
    await assertFails(db.collection("contactMessages").doc(id).update({ subject: "x" }));
    await assertFails(db.collection("contactMessages").doc(id).delete());
    await assertFails(db.collection("contactLimits").doc("visitor1").get());
    await assertFails(db.collection("contactLimits").doc("visitor1").delete());
  }
});
