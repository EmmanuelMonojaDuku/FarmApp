/** Kept separate from firebase.ts so the Contact page can check configuration without loading the Firebase SDK. */
const e = import.meta.env;
export const firebaseConfigured = Boolean(e.VITE_FIREBASE_API_KEY && e.VITE_FIREBASE_PROJECT_ID && e.VITE_FIREBASE_APP_ID);
