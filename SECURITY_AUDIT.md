# MessMate Security Audit Report

**Date:** 2026-12-23
**Scope:** Static security audit of Android client code, build configuration, and Firestore security rules (`firestore.rules`).

## Summary

MessMate has a strong security baseline: global default-deny Firestore rules, strict field allowlists, parent-mess membership authorization on subcollections, `FileProvider` scoped to `cache/reports/`, `android:allowBackup="false"`, and no committed secrets in `.env.example` or `firebase_applet_config.xml`.

| Severity | Finding | Status |
| --- | --- | --- |
| **High** | Removed members can self-rejoin indefinitely via stale `members/{uid}` document | Documented |
| **High** | Overly permissive APK & manifest URL allowlist in `UpdateUrlValidator.kt` | Manifest allowlist tightened; APK hash verification recommended |
| **Medium** | Debug builds shipped by CI log PII via `FirestoreErrorHandler` & disable R8 | Documented |
| **Medium** | Low-entropy, immutable invite codes without App Check | Increased from 6 to 8 chars (~40 bits); App Check & rotation recommended |
| **Medium** | Unverified email on `/users` create & missing `inviteCodes` sync constraint | Documented |
| **Low / Info** | Non-leap-year `02-29` date regex & prefix-only base64 image validation | Documented |

## Findings & Remediations

### 1. Removed Members Can Self-Rejoin Indefinitely (High)
- **Files:** `firestore.rules` (lines 307–320, 359)
- **Issue:** Removing a user from `messes.memberUids` leaves their `members/{uid}` document intact (`allow delete: if false`) and `inviteCode` is immutable. Action 2 on `messes/{messId}` checks `existsAfter(.../members/$(uid))` and `inviteCodeUsed == existing().inviteCode`, allowing a removed member to re-add themselves.
- **Fix:** Support revoking/deleting member records or storing a `status == 'REMOVED'` field checked by Action 2, and add manager-only invite code rotation.

### 2. Overly Permissive APK & Manifest URL Allowlist (High)
- **Files:** `app/src/main/java/com/example/util/UpdateUrlValidator.kt`, `app/src/main/java/com/example/data/MessRepository.kt`, `app/src/main/java/com/example/ui/screens/SettingsScreen.kt`
- **Issue:** `isAllowedManifestUrl` did not enforce `allowedRepoPrefixes` for `github.com`. `isAllowedApkUrl` allows any `.apk` hosted on `objects.githubusercontent.com` or `release-assets.githubusercontent.com` from any repository.
- **Fix:** Tightened `isAllowedManifestUrl` to enforce `allowedRepoPrefixes` on `github.com`. For APK updates, verify downloaded artifacts against a pinned signing certificate or SHA-256 hash.

### 3. Debug Builds Shipped by CI Expose PII in Logs & Disable R8 (Medium)
- **Files:** `app/build.gradle.kts` (lines 37–60), `app/src/main/java/com/example/data/FirestoreErrorHandler.kt` (lines 34–58), `app/src/main/java/com/example/util/AuthHelper.kt`
- **Issue:** CI ships debug builds (`BuildConfig.DEBUG == true`), which enables PII logging (`userId`, `email`, `providerInfo`) in `FirestoreErrorHandler` and SHA-1 leakage in `AuthHelper` error strings, while disabling R8 minification.
- **Fix:** Ship signed `release` builds with `isMinifyEnabled = true` and minimize PII in log output.

### 4. Low-Entropy, Immutable Invite Codes Without App Check (Medium)
- **Files:** `app/src/main/java/com/example/data/MessRepository.kt` (lines 1098–1102), `firestore.rules` (lines 255–258), `app/build.gradle.kts` (lines 124–125)
- **Issue:** 6-character invite codes (~30 bits entropy) with `allow get: if isSignedIn()` and Firebase App Check commented out allow enumeration against `/inviteCodes/{code}`.
- **Fix:** Increased generated invite codes from 6 to 8 characters (~40 bits). Enable Firebase App Check (Play Integrity) and add invite code expiration/rotation.

### 5. Minor Authorization & Integrity Gaps in `firestore.rules` (Medium)
- **Files:** `firestore.rules` (lines 235–241, 304–312)
- **Issue:**
  - `/users/{userId}` create does not verify `incoming().email == request.auth.token.email`.
  - Manager transfer on `messes/{messId}` does not enforce updating `/inviteCodes/{code}.activeManagerUid` in the same batch.
- **Fix:** Add both invariants in `firestore.rules`.

### 6. Minor Validation Weaknesses (Low / Info)
- **Files:** `firestore.rules` (lines 26–29, 42–49)
- **Issue:** `isValidDateStr` permits `02-29` on non-leap years; `isValidPhotoData` checks only the data-URI prefix and length.
- **Fix:** Tighten date validation if strict calendar validity is required on the backend and retain client-side decoding checks.
