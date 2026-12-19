# MessMate

MessMate is an Android app for running a shared mess (shared kitchen): it tracks member
deposits, bazaar/shopping costs, daily meals (regular, guest and half meals) and produces a
monthly settlement report with a live meal rate.

Managers create a mess and share an invite code. Members join with that code, see their own
meal sheet and balance, and can request to turn their meals ON or OFF. The manager records
daily meals, deposits and shopping, sends low-balance alerts, publishes the month-end report
and can hand the manager role to another member.

## Features

- **Google sign-in** (Credential Manager) with a Manager / Member role switch.
- **Mess workspace**: create a mess, join by invite code, transfer the manager role.
- **Daily meal sheet** (manager): per-member counters for regular, guest and half meals
  (each half meal counts as 0.5), a date strip plus calendar picker, and a summary card with
  the selected day's meal count, the month total and the live meal rate.
- **Deposits & shopping**: add and delete entries (with confirmation); balances and the meal
  rate update immediately.
- **Meal ON/OFF requests**: members apply for a date, the manager approves or rejects, and the
  member's status is derived per date from approved requests.
- **Low-balance alerts** and **published monthly reports** with local notifications.
- **History**: one card per month with the three-table report, PDF export and sharing; earlier
  months are fetched on demand and cached locally with Room.
- **Settings**: profile editing, in-app update check against the GitHub release manifest,
  sign-out.

## Tech stack

| Area | Choice |
| --- | --- |
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Backend | Firebase Auth + Cloud Firestore (named database) |
| Local storage | Room (month cache), DataStore (role + notification bookkeeping) |
| Images | Coil, base64 JPEG thumbnails stored on the user/member documents |
| Build | Gradle 9.3.1, Android Gradle Plugin 9.1.1, JDK 21, compileSdk 36, minSdk 24 |

## Project layout

```
app/src/main/java/com/example/
  MainActivity.kt
  data/        Models.kt, MessRepository.kt, LocalMonthCache.kt, FirestoreErrorHandler.kt
  ui/          MessViewModel.kt, MessMateApp.kt (root composable + navigation shell)
  ui/screens/  Dashboard, MealSheet, Deposits, Shopping, History, Settings, Auth/Onboarding
  ui/components/  shared cards, dialogs, report tables
  ui/theme/    Color.kt, Theme.kt, Type.kt
  util/        Formatters, ImageUtils, NotificationHelper, ReportExporter, AuthHelper, UpdateUrlValidator
firestore.rules          security rules (default deny)
firestore.test.js        rules unit tests (Firestore emulator)
firebase-blueprint.json  data model description
.github/workflows/       CI: rules tests, unit tests + lint, signed release APK build
```

## Local setup

1. **Prerequisites**: JDK 21, Gradle 9.3.1 (`./gradlew` is included), Android
   SDK with API 36, and Node 20+ for the rules tests.
2. **Firebase config**: put the project's `google-services.json` in `app/`. It is git-ignored
   and CI restores it from the `GOOGLE_SERVICES_JSON` secret.
3. **Firestore database id**: the app reads a named database from
   `app/src/main/res/values/firebase_applet_config.xml` (`firestore_database_id`). Change it if
   your project uses a different database.
4. **Google sign-in**: add the SHA-1 of the signing certificate (debug and, for release builds,
   the upload key) to the Firebase project's Android app.
5. **Security rules**: deploy `firestore.rules` with the Firebase CLI:
   `firebase deploy --only firestore:rules`.
6. **Build and run**: `gradle assembleDebug` and install
   `app/build/outputs/apk/debug/app-debug.apk`, or run from Android Studio.

`.env` is optional. The Secrets Gradle plugin falls back to `.env.example`, which currently
declares no keys.

## Tests

| Suite | Command |
| --- | --- |
| JVM unit tests | `gradle testDebugUnitTest` |
| Firestore rules | `npm ci` then `npm run test:rules` (needs the Firebase CLI and Java 21; it starts the emulator on port 8085) |
| Instrumented tests | `gradle connectedDebugAndroidTest` with a device or emulator |

The rules tests cover the default-deny posture, profile isolation, invite-code lookup, manager
vs. member write access, meal requests, reports and reviews, joining with a valid invite code,
and rejection of joins that do not carry the mess's invite code.

## CI

`.github/workflows/build-apk.yml` runs three jobs:

- **Firestore rules tests** – emulator + `firestore.test.js`.
- **Unit tests & lint** – `testDebugUnitTest` and `lintDebug`. Lint findings are summarised in the
  job summary and uploaded as an artifact.
- **Build & publish signed release APK** – runs after both check jobs pass on `main`, `v*` tags, or
  manual dispatch. Restores the upload keystore from `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`,
  and `KEY_PASSWORD`, verifies its SHA-1 against `app/google-services.json`, builds
  `messmate-release.apk`, and publishes it to the `latest-apk` GitHub release together with
  `version.json` (including `sha256` and `signingSha256`) for the in-app update check.

## Release builds

`assembleRelease` is minified with R8. Keep rules for the Firestore models, enums and Room
live in `app/proguard-rules.pro`; the model classes are also annotated with `@Keep`.

Signing uses the `release` signing config in `app/build.gradle.kts`:

```
KEYSTORE_PATH=/path/to/my-upload-key.jks   # defaults to <repo>/my-upload-key.jks
STORE_PASSWORD=...
KEY_PASSWORD=...                           # key alias: upload
```

`./gradlew assembleRelease` then produces `app/build/outputs/apk/release/app-release.apk`.

CI publishes the **signed release APK** (`messmate-release.apk`) and verifies that the signing
certificate's SHA-1 is registered in `app/google-services.json` so Google Sign-In works. Users
upgrading from older debug-signed builds must uninstall once before installing the release build
(Android refuses to overwrite an app with a different signature).

## Data model and security notes

- Collections: `users/{uid}`, `inviteCodes/{code}`, `messes/{messId}` with sub-collections
  `members`, `deposits`, `shopping`, `meals`, `mealRequests`, `alerts`, `monthReports/{monthKey}/reviews`.
- Sub-collection reads are authorized by parent mess membership (`isMessMember(messId)`).
  Denormalised `memberUids` lists are kept short, duplicate-free, scoped to real mess members,
  and must include the active manager.
- Joining requires the invite code: the member document written in the join batch records
  `inviteCodeUsed`, and the rules only accept it when it equals the mess's invite code. App
  versions that predate this field cannot join until they are updated.
- The breakfast toggle was removed. The rules still tolerate the legacy `breakfastEnabled` /
  `breakfastActive` fields on existing documents.
- Money is rounded to two decimals and dates are validated client-side and in the rules.

## Known limitations

- No push notifications (FCM); alerts and published reports use local notifications on the
  device that receives the Firestore update.
- There is no leave-mess, remove-member or delete-mess flow yet.
- UI strings live in `res/values/strings.xml` (extracted from the Compose screens), but no
  translations exist yet, so the app is English-only. The PDF/text report generator
  (`ReportExporter`) still uses hardcoded strings.
