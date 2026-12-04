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
`marketReports`; rules in `firestore.rules`) and Firebase Storage (listing photos; `storage.rules`).

**Who can do what**

| | Guest (anonymous) | Google-signed-in |
|---|---|---|
| Browse, search, view photos | yes | yes |
| List, enquire, order, report, track payment | no | yes |

Offline demo accounts get a **Browse as a guest** button in the Marketplace, which starts a Firebase *anonymous*
session (read-only; it is never treated as a cloud-sync account). They can also sign in with Google from the same
screen. Both the app and `firestore.rules` / `storage.rules` enforce this. **Enable the Anonymous provider** in
Firebase console, Authentication, Sign-in method, or guest browsing will show an error.

**Photos**: up to 5 per listing, picked with the system photo picker, shrunk on the phone (longest side 1280 px,
JPEG, under 800 KB) and stored at `marketListings/{sellerUid}/{listingId}/…`. Photos removed while editing, or left
by a deleted listing, are deleted from Storage. Storage rules cap files at 1 MB, image types only, owner-only writes.

**Payments**: ShambaHub does **not** process or hold money. At order time the buyer picks how they will pay (cash on
delivery, mobile money, bank transfer); the seller gives payment instructions when accepting. After that the buyer
marks "I've paid" (with an optional transaction reference) and the seller confirms or disputes it. This is a shared
record and notification trail, not a payment rail. Taking payments in-app would need a provider (for example a
mobile-money aggregator or Stripe) and a server to verify callbacks, which is not included.

**Search** runs on the server, in pages of 30. Each listing stores `searchTokens` (word prefixes of its title,
category, seller, district and place; at most 80), and Browse queries `moderationStatus == OK`, optional
`category`/`district` filters, one `array-contains` search token, newest first, with a cursor. Words beyond the
first are checked on the phone against the page returned. Description text is not indexed. The listing's own
district is floated to the top of what has been loaded. The query needs the composite indexes in
`firestore.indexes.json`. To move to Algolia or Typesense later, implement
`MarketplaceRepository.searchListings` against it (and write the index from the seller's save); the UI only
depends on that method.

**Currencies**: listings and orders keep their own currency. "Record sale/purchase in Finance" converts to the farm's
currency using a rate the user confirms (there is no live FX feed). The last rate for each pair is remembered on the
device and offered again, or inverted for the opposite direction. Notes on the transaction show the original amount
and rate.

**Deploy** after changes:

```bash
firebase deploy --only firestore:rules,firestore:indexes,storage
```

Indexes take a few minutes to build; Browse shows a retry message until they are ready.

- **Moderators**: add a document at `marketModerators/{firebaseUid}` (any content, e.g. `{ since: 1 }`) in the
  Firebase console. Clients cannot create or change these documents.
- **Orders → Finance**: after delivery the seller records income (category "Marketplace sale", reference
  `MKT-<orderId>`) and the buyer records an expense ("Marketplace purchase", `MKTB-<orderId>`), so both flow into
  Finance and Reports.
- **Test the rules** against the Firestore and Storage emulators (needs Java): `npm install && npm run test:rules`.
