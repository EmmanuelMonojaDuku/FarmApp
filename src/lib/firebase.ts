import { initializeApp, type FirebaseApp } from 'firebase/app';
import { getAuth, signInAnonymously } from 'firebase/auth';
import { getFirestore, doc, collection, serverTimestamp, writeBatch } from 'firebase/firestore';
import type { ContactInput } from './contact';

import { firebaseConfigured as configured } from './env';
const env = import.meta.env;
const cfg = {
  apiKey: env.VITE_FIREBASE_API_KEY,
  authDomain: env.VITE_FIREBASE_AUTH_DOMAIN,
  projectId: env.VITE_FIREBASE_PROJECT_ID,
  appId: env.VITE_FIREBASE_APP_ID,
};
export const firebaseConfigured = configured;

let app: FirebaseApp | null = null;
const getApp = () => (app ??= initializeApp(cfg));

/**
 * Stores a contact message. The visitor gets an anonymous Firebase session (no account, no cookies) so that
 * firestore.rules can tie the message to one uid and limit how often that uid can write.
 */
export async function sendContactMessage(i: ContactInput): Promise<void> {
  const a = getApp();
  const auth = getAuth(a);
  const user = auth.currentUser ?? (await signInAnonymously(auth)).user;
  const db = getFirestore(a, env.VITE_FIRESTORE_DATABASE_ID || undefined);
  const batch = writeBatch(db);
  batch.set(doc(db, 'contactLimits', user.uid), { lastAt: serverTimestamp() });
  batch.set(doc(collection(db, 'contactMessages')), {
    uid: user.uid, name: i.name.trim(), email: i.email.trim(), subject: i.subject.trim(), message: i.message.trim(),
    source: 'website', createdAt: serverTimestamp(),
  });
  await batch.commit();
}
