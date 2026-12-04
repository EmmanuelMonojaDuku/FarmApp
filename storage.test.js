import { createRequire } from "node:module";
import { test, before, after } from "node:test";
import fs from "node:fs";

const require = createRequire(import.meta.url);
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_seller", BOB = "bob_buyer";
const [sHost, sPort] = (process.env.FIREBASE_STORAGE_EMULATOR_HOST || "127.0.0.1:9199").split(":");
const [fHost, fPort] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: fs.readFileSync("./firestore.rules", "utf8"), host: fHost, port: parseInt(fPort, 10) },
    storage: { rules: fs.readFileSync("./storage.rules", "utf8"), host: sHost, port: parseInt(sPort, 10) },
  });
});
after(async () => { if (testEnv) await testEnv.cleanup(); });

const jpeg = (bytes = 2000) => new Uint8Array(bytes);
const meta = { contentType: "image/jpeg" };
const st = (uid, token) => (uid ? testEnv.authenticatedContext(uid, token).storage() : testEnv.unauthenticatedContext().storage());

test("a signed-in seller can upload small images to their own listing folder only", async () => {
  const a = st(ALICE);
  await assertSucceeds(a.ref(`marketListings/${ALICE}/l1/a.jpg`).put(jpeg(), meta));
  await assertFails(a.ref(`marketListings/${BOB}/l1/a.jpg`).put(jpeg(), meta));
  await assertFails(a.ref(`other/${ALICE}/a.jpg`).put(jpeg(), meta));
});

test("size and type limits are enforced", async () => {
  const a = st(ALICE);
  await assertFails(a.ref(`marketListings/${ALICE}/l1/big.jpg`).put(jpeg(1024 * 1024 + 1), meta));
  await assertFails(a.ref(`marketListings/${ALICE}/l1/doc.pdf`).put(jpeg(), { contentType: "application/pdf" }));
  await assertFails(a.ref(`marketListings/${ALICE}/l1/page.html`).put(jpeg(), { contentType: "text/html" }));
  await assertSucceeds(a.ref(`marketListings/${ALICE}/l1/ok.webp`).put(jpeg(), { contentType: "image/webp" }));
});

test("anonymous guests and signed-out users cannot upload; guests can view", async () => {
  await assertSucceeds(st(ALICE).ref(`marketListings/${ALICE}/l2/v.jpg`).put(jpeg(), meta));
  const guest = st("guest_1", { firebase: { sign_in_provider: "anonymous" } });
  await assertFails(guest.ref("marketListings/guest_1/l1/g.jpg").put(jpeg(), meta));
  await assertSucceeds(guest.ref(`marketListings/${ALICE}/l2/v.jpg`).getDownloadURL());
  await assertFails(st(null).ref(`marketListings/${ALICE}/l2/v.jpg`).getDownloadURL());
});

test("only the owner can delete a photo", async () => {
  await assertSucceeds(st(ALICE).ref(`marketListings/${ALICE}/l3/d.jpg`).put(jpeg(), meta));
  await assertFails(st(BOB).ref(`marketListings/${ALICE}/l3/d.jpg`).delete());
  await assertSucceeds(st(ALICE).ref(`marketListings/${ALICE}/l3/d.jpg`).delete());
});
