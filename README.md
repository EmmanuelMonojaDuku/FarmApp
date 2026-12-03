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
(incl. loans & assets), People & Workforce (incl. attendance), Marketplace (planned), Planning & Tasks,
Farm Intelligence, Reports & Analytics (CSV / Excel / PDF), Notifications (inbox, preferences, SMS / email /
WhatsApp hand-off), Settings (roles & permissions, audit history).
