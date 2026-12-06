# ShambaHub implementation assessment (Phase 1)

Date: 2026-12-04. Method: read of the repository (Kotlin sources, Room schema, Firestore/Storage rules, tests,
website). This is an inspection, not a runtime audit; statuses marked "unverified" were not exercised.

## 1. The real architecture (differs from the master prompt's assumptions)

The master prompt assumes a React/Express/PostgreSQL SaaS. ShambaHub is not that:

| Prompt assumption | Actual |
|---|---|
| Web SPA + Node API + PostgreSQL | **Native Android app** (Kotlin, Jetpack Compose, ~23k lines) |
| Server is the authoritative store | **Room (SQLite) on the device is the working store**; Firestore is an opt-in sync target and the shared store for Marketplace only |
| Backend authorization | **No backend of our own.** Authorization = Firestore/Storage security rules (tested) + client checks |
| Service workers / IndexedDB / PWA | Not applicable to the app; Room + a sync outbox already give offline-first |
| Stripe-style billing, server entitlements | No server exists to enforce entitlements |

Consequence: several prompt requirements ("backend enforces entitlements", "PostgreSQL tenant isolation",
"rate limiting", "decimal-safe server calculations", "audit trail the client cannot alter") cannot be met by the
current architecture. They need either (a) Firebase-native equivalents (security rules + Cloud Functions) or
(b) a new backend. **This is the one decision the owner must make before Phases 2, 11, 15 and 22** (section 5).

Stack: AGP 9, Kotlin 2.3, Compose Material 3, Room v7 (explicit migrations 2→7, plus
`fallbackToDestructiveMigration`, which can wipe local data on an unplanned schema change — needs fixing before
real users), Firebase Auth (anonymous, Google), Firestore (named DB), Storage, App Check, Firebase AI (Gemini),
Coil. Public website: Vite/React, static, Firebase Hosting (no authenticated web app exists).

## 2. Module-by-module status (the 12 primary modules)

Legend: **Full** / **Partial** / **None** / **Improve** (works, has a defect or gap) / **Disconnected**.

| # | Module | Status | Evidence and gaps |
|---|---|---|---|
| 1 | Overview | Partial | Dashboard with consolidated and per-enterprise views, role-aware. No inventory/workforce/AI-insight cards verified on dashboard; no notification feed widget. |
| 2 | Crops | **Partial (thin)** | One entity `CropCycleEntity` (crop, variety, field as free text, area, planting/harvest dates, fertilizer/irrigation/pest as free-text notes, harvested kg). **No** fields/plots entity, soil records, land prep, treatment records, per-input costs, yield analysis. `CropsScreen` is read-mostly, management is via Enterprises. |
| 3 | Livestock | Partial | Poultry is deep (batches, mortality, eggs, vaccination, feed, breeds). Generic `LivestockGroupEntity` for cattle/pigs/goats/sheep exists; breeding records exist. **No individual animal identification, pregnancy/birth records, per-animal weight/growth, livestock sales record**. Weight columns exist (batch-level). |
| 4 | Operations | Partial | Health records, tasks, supply items (low-stock), feed, equipment + maintenance. Inventory is a quantity field: **no inventory transaction ledger/history**; no water management. |
| 5 | Finance | Partial/Improve | Transactions, budgets, invoices (receivable settlement), loans, assets, enterprise profitability, CSV export, `MoneyMath` (BigDecimal, tested). Missing: payables, liabilities, cash-flow statement, production-batch costing. Settlement atomicity relies on Room transactions (OK on device). |
| 6 | People | Partial | Staff list, farm members with 3 roles, attendance, customer accounts. **No supplier entity**, no purchase history views, no supervisor/manager/accountant roles. |
| 7 | Marketplace | **Full (core)** | Listings w/ photos, guest browse, server-side search, enquiries, orders, payment tracking (no money handled), reports/moderation, currency conversion, Firestore + Storage rules with 32 emulator tests. Missing: location-aware discovery, seller profiles, logistics link. |
| 8 | Planning | Partial | Tasks with due dates, overdue grouping. **No calendar view, recurring/scheduled activities, assignment UI verified, schedules by activity type.** |
| 9 | Intelligence | Partial | Chat assistant with farm-context prompt and structured forecast (Firebase AI, with model fallback). Single assistant (good). **No AI audit log, no anomaly detection, no confirm-before-write actions, no health score, no weather input, no image input, no voice.** Context-building not yet checked for per-role data scoping (unverified). |
| 10 | Reports | Partial | Report builder + CSV/Excel/PDF export, date range. Reports list is narrower than the prompt (no customer/supplier/workforce/mortality-specific reports verified). |
| 11 | Notifications | Partial | In-app inbox, read state, alert engine (low stock, etc.), preferences; email/SMS/WhatsApp are **hand-off intents, not integrations**. No weather alerts. No push (no FCM). |
| 12 | Settings | Partial | Profile, password change, currency, farm archive, worker invite, roles & permissions, audit history, sync. **No** language, units, date prefs, data export, subscription, AI config, account deletion. |

## 3. Advanced modules (13–20) and Parts 6–9

All **not implemented** (grep finds no code): storage/post-harvest, cooperatives, credit & insurance
(a basic `LoanEntity` for the farm's own loans exists, nothing for applications/policies/claims), transport &
logistics, learning centre, traceability/QR/RFID (no QR library, camera dependency commented out), soil & resource,
equipment *booking* (equipment *records* exist), weather, voice entry, IoT, SMS/USSD, subscriptions.
Localisation: strings are hardcoded English; no resource-based i18n (Luganda/Swahili readiness = **None**).
Public website and legal pages: **Full** (delivered earlier; informational only).

## 4. Cross-cutting findings that matter more than any new module

1. **Local password hashing is weak** (fixed-salt SHA-256, `hashPassword`) and login is entirely local. A device
   export lets anyone brute-force the demo-style accounts. Real accounts should move to Firebase Auth
   (email/password) or the local scheme should be replaced by per-user-salted PBKDF2/Argon2. *Security, high.*
2. **Tenant isolation (corrected after re-check).** Synced farm data lives under `users/{uid}/…` and the rules
   allow only that uid, with typed validation per collection and a default-deny fallback; emulator tests cover
   cross-user denial. So isolation in the cloud is strong but is *per account*: there is no shared farm in the cloud,
   and workers/managers exist only on the owner's device. True multi-user farms (and cooperatives) need a shared
   `farms/{farmId}/members` model, which is the next architectural step, not a rules patch.
3. **`fallbackToDestructiveMigration(dropAllTables = true)`** — an unmigrated schema bump deletes all local data.
   Remove it and add `exportSchema = true` plus migration tests before any release.
4. **Roles** are `FARMER / FARM_WORKER / ADMIN` + per-worker flags. The prompt's 10 roles need a permission model
   (role → permission set → module/action checks) used by both UI and rules.
5. **Audit log exists** (`AuditLogEntity`) but is local and editable on-device; it is not tamper-resistant.
6. **No subscription/entitlement layer**, no server to enforce one.
7. Sync: outbox with conflict records exists and is tested; operations sync extension exists. Idempotency keys and
   retry/backoff behaviour were not audited in depth (unverified). No WorkManager: sync runs while the app is open.
8. Tests: 91 Robolectric/JUnit tests pass + 32 rules tests + 21 web tests. No Android instrumentation tests,
   no tests for AI context scoping.

## 5. Decision needed before deep expansion

Pick the backend direction (affects ~8 of the 23 phases):

- **A. Stay Firebase-native (recommended)**: keep Android + Room + Firestore; enforce tenancy/entitlements with
  security rules and Cloud Functions (needs Blaze plan for Functions); billing via a provider's webhook into a
  Function. Cheapest, preserves everything built.
- **B. Add a real backend (Node + PostgreSQL)** as the prompt describes: strongest isolation and billing, but it is
  a rewrite of the sync layer and a second system to run and secure.
- **C. Hybrid**: A now, move high-value domains (billing, cooperatives) to B later.

## 6. Recommended order (adjusted to this architecture)

Foundations first; user-visible modules only once their data model is safe.

| Step | Scope | Why now |
|---|---|---|
| **1 (recommended start)** | **Hardening**: remove destructive migration + enable schema export and migration tests; replace local password hashing; extend roles into a permission model; rules tests for role matrix | Everything later depends on these; no new tables yet |
| 2 | Crops depth: `FieldEntity`, `CropInputEntity` (costs), treatments, harvest records → profitability link | Thinnest of the core 12 |
| 3 | Inventory ledger (transactions) + supplier entity + payables | Unlocks smart purchasing, storage, finance |
| 4 | Planning calendar + recurring schedules | Drives reminders/notifications |
| 5 | Livestock individuals (animal ID, weights, births) | Prerequisite for traceability/QR |
| 6+ | Storage, logistics, cooperatives, learning, traceability, AI safeguards (audit + confirm), weather, voice, IoT, subscriptions — in the prompt's order, each after its prerequisites |

Items I will **not** build as functional without configuration or legal basis: lender/insurer features
(records only, no "ShambaHub provides credit"), SMS/USSD/WhatsApp (need provider contracts), weather (needs a chosen
provider and key), payments/billing (needs provider account), IoT (no fabricated readings), learning content
(needs reviewed material), benchmarking across farms (needs consent model).

## 7. Tracker

| Phase | State |
|---|---|
| 1 Audit | Done (this document) |
| 1b Hardening (step 1) | **Done**: PBKDF2 per-user-salt passwords with silent upgrade of old hashes; destructive migration removed (only v1 may be wiped) + schema export + migration-coverage tests; roles Accountant / Veterinary Professional / Agronomist / Viewer added to the existing permission switches. **Not done**: tamper-proof audit log, view/edit split per module, shared multi-user farm model, rules role matrix (blocked on that model). |
| 21 Public website and legal | Done (see README) |
| 2a Shared farm foundation | **Done**: `sharedFarms` (farm, members, invites, append-only audit log) with rules, 13 emulator tests, app repository + "Team & sharing" screen (Settings). **Not done**: offline queueing of membership changes; push notification of invites; subscription member limits. |
| 2b Shared farm records | **Done**: 12 record collections in `sharedFarms/{id}/...` with role-gated rules (10 emulator tests), sync routing for shared farms, member-side local copy with role-based UI (a member sees only the modules their role allows), leave/removal wipes the local copy, Room v8 + tested migration. **Limits**: members must tap Sync (no live listeners); last write wins on `clientUpdatedAt`; feed/vaccination/egg/mortality documents are flattened by the existing sync format so some free-text fields (e.g. mortality symptoms) arrive merged into notes; read and write share one switch per module (no read-only per module yet); enterprises of a shared farm can only be edited by the owner or a member with the settings switch; records created offline by a removed member are discarded with the local copy; no live conflict UI for shared records beyond the existing queue. |
| All others | Not started; see section 6 |
