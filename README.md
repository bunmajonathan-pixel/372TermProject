# LittleSteps Daycare Connect: working demo app

A working Android app built from the CS 372 LittleSteps design: the Figma Make screens, the
user stories, the ERD and the activity diagrams. It runs entirely on the phone (no server), so the
APK works on any online emulator such as (https://www.testmuai.com/android-emulator-online/)* Note only a 1 min demo can be used.

- **Download:** build `app/build/outputs/apk/debug/app-debug.apk` (see below), or take the APK from the
  latest GitHub Actions run (Actions → "Build and test" → Artifacts).
- **Demo accounts:** Maria Lopez (parent), Ms. Rivera (teacher), Dr. Kim (director), plus Carlos Lopez,
  Mr. Okafor and Mr. Hale. Switch roles with the bar at the top; `⋯` lists every account.
- **Demo day:** Mia Lopez is not checked in yet, nine classmates are, yesterday's Whoops Report is unsigned,
  a serious injury alert is open in the Butterflies Room, and this month's tuition is due. Every date is
  relative to today. The data re-seeds on a new day, or from **Director → Records → Demo → Reset demo data**.

![Walkthrough](docs/screenshots/02-parent-home.png)

## Architecture: three layers

```
┌────────────────────────────────────────────────────────────────┐
│ UI layer        web/ (index.html, app.js, styles.css)          │  the 28 Figma screens + sign-in
│                 hosted in a WebView by app/ (MainActivity)     │
│                 └─ api.js: Api.call(method, args)              │
├──────────────── JavaScript bridge: LittleStepsNative.call ─────┤
│ Service layer   core/.../service/*Service.java                 │  business rules, role access,
│                 core/.../api/ApiRouter.java (one entry point)  │  notifications, reminders
├────────────────────────────────────────────────────────────────┤
│ Data layer      core/.../data/repo/*Repository.java            │  SQL per ERD area
│                 core/.../data/Db.java  ← AndroidDb (SQLite on  │
│                 the phone) / JdbcDb (SQLite on a laptop)       │
│                 core/src/main/resources/db/schema.sql          │  the ERD's 23 tables
└────────────────────────────────────────────────────────────────┘
```

- Every action from a screen is one `ApiRouter.call` that runs in **one database transaction**; a refused
  rule rolls back everything except what must be recorded anyway (a failed PIN try, a blocked pick-up alert).
- The screens never change data themselves. They render a role-scoped read model (`StateService`):
  parents only get their own child, teachers only their room, the director everything.
- `schema.sql` keeps the ERD's 23 entities one-to-one. Extra columns the working app needs are marked
  `-- ext:`; demo-only tables (log-ins, staff shifts, safety alerts, pick-up requests, notification outbox)
  are listed under "Operational extensions".

| Module | What it is |
|---|---|
| `core/` | Plain Java: service layer + data layer. Shared by Android and the desktop harness. |
| `app/` | Android app: WebView host, `AndroidDb`, notifications, reminder alarms. |
| `web/` | The screens (adapted from the Figma Make mockup). Packaged as APK assets. |
| `desktop/` | Runs the same layers on a laptop (`localhost:8080`) and holds the business-rule tests. |
| `tools/e2e/` | Browser walkthrough of all three roles; screenshots in `docs/screenshots/`. |

## Business rules the service layer enforces

| Rule | Where | Stories |
|---|---|---|
| Morning log: today only, wake time can't be in the future, locked after check-out | `CheckInService` | P-E1.US1 |
| Check-in: blocked on a closure day, QR only at the center, family PIN with 3 tries | `CheckInService` | P-E2.US1, A-E1.US3 |
| Child is "arriving" until the teacher confirms; confirming updates the live ratio | `CheckInService`, `RatioService` | T-E1.US1, T-E1.US3 |
| Over ratio raises an urgent director alert; it closes when a float teacher brings it back under | `RatioService` | T-E1.US3, A-E5.US1 |
| Medicine needs a signed, unexpired medication consent | `MedicationService` | P-E1.US2 |
| Teacher accepts medicine only if container, child name and dose all match; otherwise it is returned | `MedicationService` | T-E1.US2 |
| Doses only for accepted medicine, at a scheduled time, for a child in care; double doses refused unless marked as a correction (audit kept) | `MedicationService` | T-E2.US2 |
| Care logging only for children who are checked in; undo only your own entries within 10 minutes | `CareService` | T-E2.US1 |
| Whoops Report: required fields, parents notified at once, "needs medical care" alerts the director | `IncidentService` | T-E5.US1 |
| Unsigned Whoops Reports block check-out | `PickupService` | P-E5.US1.AC3 |
| Only approved people can pick up; court-order or unlisted adults are blocked and the director is alerted | `PickupService` | P-E3.US2, A-E6.US1.AC4 |
| First-time pick-up people show photo ID; a mismatch refuses release and alerts the director | `PickupService` | T-E6.US1 |
| Hand-over records check-out, clears take-home items, updates the ratio, schedules a 7 PM "bring tomorrow" reminder | `PickupService` | T-E6.US2, T-E4 |
| Photos can't be shared while any tagged child lacks media consent | `MediaService` | T-E3.US1 |
| Snack duty: one family per date; snacks checked against the room allergy list; reminders 7 days and 1 day before | `CommsService` | P-E7.US1 |
| Only the director publishes; closures can't be in the past and block check-in that day | `CommsService` | A-E1.US1, A-E1.US3 |
| Invoices run on the 1st; grace period to the 10th; then a one-time $25 late fee and "Overdue" | `BillingService` | P-E8.US1, A-E4.US1 |
| Payments can't exceed the balance; each gets a receipt number | `BillingService` | A-E4.US1 |
| Injury alerts close only after parents (or an emergency contact) are reached and the state report date is logged | `AdminService` | A-E5.US2 |
| Deactivated accounts can't sign in; a director can't deactivate themself | `AdminService`, `AuthService` | A-E6.US2 |
| Safety notifications (incident, pick-up) can't be turned off; others follow the parent's settings | `NotificationService` | P-E6.US3 |

**Demo clock:** Director → Records → Demo → "Jump past grace period" moves the app's date forward so you
can watch the late fee appear, then "Back to today".

## Build and run

Requirements: JDK 17+, Android SDK (platform 35). `local.properties` with `sdk.dir=...` or `ANDROID_HOME`.

```bash
./gradlew :app:assembleDebug        # APK → app/build/outputs/apk/debug/app-debug.apk
./gradlew :desktop:test             # 22 business-rule tests on real SQLite
./gradlew :app:testDebugUnitTest    # Android layer on Android 8 and 14 (Robolectric)
./gradlew :desktop:run              # same app in a browser at http://localhost:8080
```

## Run it on testmuAI (or any online emulator)

1. Go to https://www.testmuai.com/android-emulator-online/  Sign up or sign in
2. Click Real Devices; ensure the platform is Android. 
3. Drop in `app-debug.apk` (platform: Android). No backend or account setup is needed: the database
   is created and seeded on first launch.
4. Open the app. Allow notifications when Android asks, so check-ins, Whoops Reports and doses show up as
   real notifications.
5. Share the emulator's app link with your class or instructor (testmuAI, Appetize and similar sites all give one).

The APK has no native code, so it runs on both x86 and ARM emulators, Android 8.0 (API 26) and newer.
It is signed with the standard debug key (APK Signature Scheme v2, all Android 7+ devices accept it), so emulator sites install it as is.
Pick an Android 10 or newer device if the site lets you choose: the screens run in the system WebView,
and very old, never-updated WebViews (some Android 8/9 images) lay out spacing less neatly, although every
flow still works.
Other options that accept an APK the same way: a local Android Studio emulator (`adb install app-debug.apk`),
or any physical Android phone (allow "install unknown apps").
