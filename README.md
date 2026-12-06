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
- `.env` (copy `.env.example`) for API keys read by the secrets plugin. (Website settings live in `web.env.example`, not here.)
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

## Public website and in-app public pages

Visitors who are not signed in see a public site first, both on the web and inside the Android app: Home, About Us,
Features, How It Works, Contact Us, Privacy Policy, Terms of Service, Cookie Policy and Help Centre. **Sign In** and
**Get Started** open the existing authentication screen; signed-in users go straight to their dashboard.

All copy and settings are in **`content/site.json`** (routes in `content/routes.json`). The website imports it and
the Android app bundles it as assets, so the two cannot disagree. Edit it, then rebuild.

**Fill in your real details** in `content/site.json` → `config` (blank values are hidden or shown as "To be confirmed";
nothing is invented): `supportEmail`, `privacyEmail`, `phone`, `location`, `operatorName`, `appLinks.android`
(Play Store link), `social.*`, `siteUrl` (enables canonical URLs and `sitemap.xml`), and `legalUpdated`.

```bash
npm install
npm run dev        # http://localhost:3000
npm test           # content and contact helpers
npm run build      # production build + per-route prerender into dist/
```

Copy `web.env.example` to `.env.local` and fill the Firebase web-app values (Firebase console, Project settings,
Your apps, Web app). Without them the Contact form falls back to opening the visitor's email app.

**Deploy**: `npm run build && firebase deploy --only hosting,firestore:rules`.

**Contact form**: messages go to the write-only Firestore collection `contactMessages` (read them in the Firebase
console). Abuse protection is a hidden honeypot, a minimum fill time and a 60 s cooldown on the device, plus
Firestore rules that allow one message per visitor per 60 s, cap field sizes, and forbid client reads. App Check
is not enforced for the web form; add reCAPTCHA/App Check if spam appears (that adds a tracking cookie, so update
the Cookie Policy and add a consent banner at the same time). The website sets no cookies and uses no analytics.

**Be aware**: the website is informational. There is no web dashboard or web sign-in; `/login`, `/register`,
`/forgot-password` and `/verify-email` explain how to use the app. Email verification and password reset are not
email-based in the app today, and the legal pages describe current behaviour only. Have a qualified lawyer review
the Privacy Policy, Terms and Cookie Policy before launch.

## Security and data safety

- **Passwords** are hashed with PBKDF2-HMAC-SHA256 and a random salt per password (`security/PasswordHasher.kt`).
  Accounts made with the earlier unsalted-per-user SHA-256 scheme still sign in and are upgraded on that sign-in.
  The iteration count is stored with each hash; raise `PasswordHasher.ITERATIONS` to strengthen new hashes.
- **Database upgrades never wipe data.** Changing the Room schema without a migration now fails the build's tests.
  Bump `version`, add a `Migration` to `ShambaHubDatabase.ALL_MIGRATIONS`, build once to export
  `app/schemas/.../<version>.json`, commit it, and update the version in `SecurityHardeningTest`.
- **Farm roles**: Farm Manager, Supervisor, Farm Worker, Accountant, Veterinary Professional, Agronomist, Viewer
  (`security/FarmRole.kt`) are presets of the per-member switches; owners can fine-tune each switch.
- Details and open items: `docs/IMPLEMENTATION_ASSESSMENT.md`.

## Shared farms (preview)

`sharedFarms/{farmId}` lets several signed-in (Google) people belong to one farm, each with a role. The Firestore rules,
not the app, decide access: members read the farm and team; only the owner renames, invites, changes roles or removes
people; invitations are keyed by lower-case email and can only be accepted by that verified email, receiving exactly the
role granted; the owner can never be removed; the audit log (`auditLog`) is append-only with server timestamps.
In the app: Settings, Team & sharing.

**Shared records.** Once a farm is shared, its records (enterprises, livestock, poultry, crops, activities, health, tasks, supplies, finance, customers) sync to `sharedFarms/{farmId}/…` instead of the owner's private area, and members download them with **Sync Now**. The rules decide per role: finance needs `canViewFinance`, poultry/livestock `canManagePoultry`, crops and supplies `canRecordFeed`, health `canRecordHealth`; tasks are visible to every member. On a member's phone the farm is a local copy that the app treats as a worker view of that farm, limited to the modules the role allows; leaving or being removed deletes that copy. Existing private (unshared) farms are unchanged.

Deploy with `firebase deploy --only firestore:rules,firestore:indexes` (two collection-group index overrides were added; they can take a few minutes to build).
Test with `npm run test:rules`. `SharedFarmContractTest` fails if the app's documents drift from the rules.
