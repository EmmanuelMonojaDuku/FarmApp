# ShambaHub

Offline-first farm management for Uganda and East Africa (Android, Jetpack Compose, Room, Firebase).

## Build and test

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

If `repo.maven.apache.org` rate-limits you (HTTP 429), use Google's mirror of Maven Central (opt-in):

```bash
./gradlew testDebugUnitTest -PmavenCentralMirror=https://maven-central.storage-download.googleapis.com/maven2/
```

## Required local setup (not in git)

- `app/google-services.json` from your Firebase console (Project settings → Your apps → `com.example.shambahub`).
  Needed for Google sign-in (`default_web_client_id`), Firestore sync and Firebase AI. Add your debug and
  release SHA-1 fingerprints in the console first.
- `.env` (copy `.env.example`) for API keys read by the secrets plugin.
- `local.properties` with `sdk.dir=/path/to/Android/sdk`.

## Modules

Overview, Crop Management, Livestock (poultry, breeding & births), Farm Operations (incl. equipment), Finance
(incl. loans & assets), People & Workforce (incl. attendance), Marketplace (listings, enquiries, orders, moderation), Planning & Tasks,
Farm Intelligence, Reports & Analytics (CSV / Excel / PDF), Notifications (inbox, preferences, SMS / email /
WhatsApp hand-off), Settings (roles & permissions, audit history).

## Marketplace

Shared across farms through Cloud Firestore (top-level `marketListings`, `marketEnquiries`, `marketOrders`,
`marketReports`; rules in `firestore.rules`). It needs a Google-signed-in user and `google-services.json`;
offline demo accounts see an explanation instead.

- **Deploy rules** after changes: `firebase deploy --only firestore:rules`.
- **Moderators**: add a document at `marketModerators/{firebaseUid}` (any content, e.g. `{ since: 1 }`) in the
  Firebase console. Clients cannot create or change these documents.
- **Orders → Finance**: when a seller marks an order delivered they can record it as income (category
  "Marketplace sale", reference `MKT-<orderId>`), so it flows into Finance and Reports.
- **Test the rules** against the Firestore emulator (needs Java): `npm install && npm run test:rules`.
