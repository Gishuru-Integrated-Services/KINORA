# Security Summary

**Reviewed Files**: 26
**Issues Resolved**: 5

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Plaintext Email in Error Logs | `app/src/main/java/com/example/data/remote/FirestoreErrorHandler.kt` | 20–58 | Firestore diagnostic logs serialized the signed-in user's full email address and linked provider emails into Android `Log.e` output. | Medium | Fixed | Added `maskEmail` (`[redacted]` in release builds, first-character-only masking in debug) and replaced provider emails with a boolean `hasEmail` flag. |
| Unencrypted Local Data Auto-Backup | `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml` | 4–8, 5–12 | Android Auto Backup and device-to-device transfer rules did not exclude the local Room database, DataStore preferences, or App Check debug SharedPreferences. | Medium | Fixed | Explicitly excluded `kinora_database`, `-wal`/`-shm` journals, `datastore/kinora_prefs.preferences_pb`, and `sharedpref` so private contacts and tokens are not backed up outside Google Sign-In Cloud Backup. |
| Firestore Document IDs & Schema Hygiene | `app/src/main/java/com/example/data/remote/CloudBackupRepository.kt`, `firestore.rules` | 333–436, 601–604 | Client-generated or imported record IDs could pass unnormalized characters to Firestore document paths, and optional fields could become inconsistent across updates. | Medium | Fixed | Enforced `sanitizeFirestoreId` (`[^a-zA-Z0-9_-]` replaced with `_`, capped at 120 chars) on every Firestore write, aligned with server-side `isValidId`, `isOwner(userId)`, and strict field/type rules in `firestore.rules`. |
| AdMob Key Validation & Lifecycle Leak | `app/src/main/java/com/example/monetization/AdMobConfig.kt` | 53–87, 160–259 | Malformed `BuildConfig` AdMob keys were not validated before use, and full-screen ad callbacks retained a direct `Activity` reference instead of `applicationContext`. | Medium | Fixed | Added strict regex validation (`isValidAppId`, `isValidAdUnitId`) with automatic fallback to official Google Test IDs, plus `applicationContext` capture and `isFinishing`/`isDestroyed` guards on full-screen ads. |
| Calendar Date Validation & Intent URI Encoding | `app/src/main/java/com/example/ui/components/KinoraComponents.kt`, `app/src/main/java/com/example/data/repository/KinoraRepository.kt`, `app/src/main/java/com/example/utils/ContactActionsHelper.kt` | 1210–1239, 479–491, 33–54 | Impossible calendar dates (e.g., Feb 29 in non-leap years) and unencoded phone strings could enter local storage or produce malformed `tel:` / `smsto:` URIs. | Low | Fixed | Added `KinoraRepository.isValidCalendarDate` enforcement in both UI dialogs and repository writes, plus `Uri.fromParts("tel", ...)` and `Uri.encode(clean, "+")` with `FLAG_ACTIVITY_NEW_TASK` safety. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Cloud Access Control & Ownership | `firestore.rules` | Denies all access by default (`match /{document=**}`); restricts all `/users/{userId}` reads, writes, and subcollections to `request.auth.uid == userId`, disables `list` on `/users`, and validates required/immutable fields and sizes. |
| Authentication Flow | `app/src/main/java/com/example/data/remote/CloudBackupRepository.kt` | Uses Jetpack `CredentialManager` (`GetSignInWithGoogleOption` / `GetGoogleIdOption`) with Firebase Auth Google tokens; no anonymous auth or weak password flows exist. |
| App Attestation & Release Obfuscation | `app/src/main/java/com/example/data/remote/AppCheckHelper.kt`, `app/proguard-rules.pro` | Installs Play Integrity / reCAPTCHA App Check in release builds and Debug App Check in debug builds guarded by `AtomicBoolean`; R8 keep rules preserve `@Keep` Firestore DTOs without disabling shrinking. |
| Secrets & Key Management | `app/build.gradle.kts`, `.env.example` | Loads Google AdMob App ID and unit IDs from Secrets/environment via `BuildConfig` and manifest placeholders instead of hardcoding production credentials in Kotlin source. |
| Local Database Integrity | `app/src/main/java/com/example/data/local/KinoraDatabase.kt`, `app/src/main/java/com/example/data/repository/KinoraRepository.kt` | Uses parameterized Room DAO queries only (zero raw SQL concatenation), explicit `MIGRATION_1_2` indexing `contactId`, and atomic `withTransaction` blocks for multi-table writes/deletes. |
| AI Output Parsing | `app/src/main/java/com/example/data/remote/KinoraAiService.kt` | Strips markdown fences cleanly, extracts JSON payloads defensively via `optString`/`optJSONArray`, validates required keys, and caps prompt context fields before calling Firebase AI Logic. |
| Runtime Notification Permissions | `app/src/main/java/com/example/notifications/ReminderScheduler.kt` | Enforces explicit `POST_NOTIFICATIONS` permission checks (`Build.VERSION_CODES.TIRAMISU+`) and `SecurityException` guards directly before every `NotificationManagerCompat.notify` call. |

---

## PoC Verification

### Plaintext User Email Exposure in Logs

#### Summary
| Field | Value |
|---|---|
| Issue Type | Sensitive Information in Logs |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/data/remote/FirestoreErrorHandler.kt:20-58` |
| Test Scenario | Signed-in user (`alice@example.com`) triggers a Firestore permission or offline failure while backing up data. |

#### How It Was Fixed
Added `maskEmail()` to strip email details before JSON serialization (`[redacted]` in release builds; `a***@example.com` in debug builds) and replaced raw provider emails with a non-sensitive `hasEmail` boolean.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `CloudBackupRepository` catches a Firestore exception and invokes `handleFirestoreError(e, OperationType.WRITE, currentPath)` (`CloudBackupRepository.kt:445`). | Enters error logger |
| 2 | `providerInfoList` inspects `currentUser.providerData` and writes `put("hasEmail", !provider.email.isNullOrBlank())` (`FirestoreErrorHandler.kt:48`). | Provider email omitted |
| 3 | `authInfoJson` calls `maskEmail("alice@example.com")` (`FirestoreErrorHandler.kt:20-27, 54`). | Returns `"[redacted]"` (release) or `"a***@example.com"` (debug) |
| 4 | `Log.e("FirestoreError", ...)` writes only UID, masked indicator, and error type (`FirestoreErrorHandler.kt:67-68`). | **Handled Safely** |

#### Conclusion
**Fix Verified** - User email addresses can no longer appear in plaintext in Android system logs during Firestore errors.

---

### Unencrypted Local Data Auto-Backup

#### Summary
| Field | Value |
|---|---|
| Issue Type | Insecure Auto-Backup Configuration |
| Impact | Medium |
| Affected File | `app/src/main/res/xml/backup_rules.xml:4-8`, `app/src/main/res/xml/data_extraction_rules.xml:5-12` |
| Test Scenario | Android system triggers Google Drive Auto Backup or Device-to-Device transfer for `com.aistudio.kinora.*` containing saved contacts, communication notes, and App Check debug tokens. |

#### How It Was Fixed
Configured both legacy `full-backup-content` (Android 11 and below) and `data-extraction-rules` (Android 12+) to exclude the Room database files, DataStore file, and SharedPreferences directory.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Android Backup Manager reads `android:fullBackupContent="@xml/backup_rules"` and `android:dataExtractionRules="@xml/data_extraction_rules"` from `AndroidManifest.xml`. | Loads backup rules |
| 2 | Rules match `kinora_database`, `kinora_database-wal`, `kinora_database-shm`, `datastore/kinora_prefs.preferences_pb`, and `sharedpref` (`backup_rules.xml:4-8`, `data_extraction_rules.xml:5-12`). | Paths marked excluded |
| 3 | Cloud Backup remains opt-in and explicitly authenticated via Google Sign-In (`CloudBackupRepository.kt:158-161`). | **Handled Safely** |

#### Conclusion
**Fix Verified** - Sensitive local contacts, notes, and internal preferences are excluded from unauthenticated OS-level auto-backups.

---

### Firestore Document IDs & Schema Hygiene

#### Summary
| Field | Value |
|---|---|
| Issue Type | Unnormalized Document Identifiers / Rule Boundary Alignment |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/data/remote/CloudBackupRepository.kt:333, 601-604`, `firestore.rules:18-20, 126-227` |
| Test Scenario | A backup record carries a malformed identifier such as `"../contacts/bad id"` or attempts to write into `/users/other_uid/contacts/item1`. |

#### How It Was Fixed
All document IDs pass through `sanitizeFirestoreId` before building `DocumentReference` paths, and `firestore.rules` validates both path parameters (`isValidId`, `isOwner`) and payload schema/lengths server-side.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Malformed ID `"../contacts/bad id"` enters `sanitizeFirestoreId(raw)` (`CloudBackupRepository.kt:601-604`). | Replaced with `"___contacts_bad_id"` |
| 2 | Firestore request targets `/users/{uid}/contacts/___contacts_bad_id` using signed-in `auth.currentUser.uid` (`CloudBackupRepository.kt:292-293, 333-334`). | Path stays confined |
| 3 | Server-side `firestore.rules` checks `isValidId(userId) && isValidId(contactId) && isOwner(userId)` and enforces `isValidSyncedContact` field types and sizes (`firestore.rules:18-20, 40-64, 126-166`). | Rejects cross-user or malformed writes (`PERMISSION_DENIED`) |

#### Conclusion
**Fix Verified** - Document identifiers are constrained to safe alphanumeric tokens on both the client and Firestore security rules, and cross-user access is blocked.

---

### AdMob Key Validation & Lifecycle Leak

#### Summary
| Field | Value |
|---|---|
| Issue Type | Unvalidated Ad Configuration & Activity Reference Leak |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/monetization/AdMobConfig.kt:53-87, 160-259` |
| Test Scenario | An invalid key such as `"test-invalid-key"` is supplied via `BuildConfig`, or a user closes `MainActivity` while an interstitial or rewarded ad callback is pending. |

#### How It Was Fixed
Added strict regex validation (`^ca-app-pub-\d{16}~\d{10}$` for App IDs, `^ca-app-pub-\d{16}/\d{10}$` for Unit IDs) with safe Google Test ID fallback, and captured `activity.applicationContext` inside `FullScreenContentCallback` alongside `isFinishing`/`isDestroyed` checks.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `AdMobConfig.bannerAdUnitId` reads `BuildConfig.ADMOB_BANNER_UNIT_ID.trim()` and evaluates `isValidAdUnitId("test-invalid-key")` (`AdMobConfig.kt:64, 70`). | Validation returns `false` |
| 2 | Elvis operator falls back to `TEST_BANNER_UNIT_ID` (`AdMobConfig.kt:58, 70`), verified by `admobConfig_validatesFormatAndSafeTestDefaults` in `ExampleUnitTest.kt`. | Malformed ID never reaches `AdView` |
| 3 | During `showInterstitialIfEligible` / `showRewardedAd`, `activity.isFinishing` / `activity.isDestroyed` are checked (`AdMobConfig.kt:161, 223`) and callbacks reference `appContext` (`AdMobConfig.kt:165, 175, 231, 246`). | **Handled Safely** |

#### Conclusion
**Fix Verified** - Invalid AdMob strings cannot crash ad loading, and destroyed `Activity` instances are not retained by full-screen ad callbacks.

---

### Calendar Date Validation & Intent URI Encoding

#### Summary
| Field | Value |
|---|---|
| Issue Type | Input Validation & Unencoded External Intent URI |
| Impact | Low |
| Affected File | `app/src/main/java/com/example/ui/components/KinoraComponents.kt:1210-1239`, `app/src/main/java/com/example/data/repository/KinoraRepository.kt:479-491`, `app/src/main/java/com/example/utils/ContactActionsHelper.kt:33-54` |
| Test Scenario | User enters a non-leap date (`02/29/2023`), an invalid phone string (`555-CALL-ME`), or launches a call/SMS to an international number (`+234 800 123 4567`) from a non-Activity context. |

#### How It Was Fixed
Validated phone numbers (`isValidPhoneNumber`) and calendar dates (`isValidCalendarDate`) in both Compose dialogs and `KinoraRepository`, and built external telephony URIs with `Uri.fromParts("tel", ...)` / `Uri.encode(clean, "+")` plus `FLAG_ACTIVITY_NEW_TASK`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Input `02/29/2023` or `555-CALL-ME` reaches `AddEditContactDialog` save handler (`KinoraComponents.kt:1210-1235`). | Blocked with inline error message |
| 2 | Direct repository calls (`saveContact`, `saveOccasion`, `restoreSnapshot`) re-check `KinoraRepository.isValidCalendarDate` (`KinoraRepository.kt:78, 286, 346, 479-491`). | Invalid dates rejected/sanitized before Room insert |
| 3 | Valid number `+234 800 123 4567` passes through `openDialer` (`Uri.fromParts`) or `openSms` (`Uri.encode(clean, "+")`) and `launchSafely` (`ContactActionsHelper.kt:39, 46, 119-121`). | **Handled Safely** |

#### Conclusion
**Fix Verified** - Out-of-range calendar dates and invalid phone inputs are blocked before persistence, and outbound call/SMS intents are safely encoded.
