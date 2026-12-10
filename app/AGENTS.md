# Testing

Whenever work is done (a feature, bug fix, or change), write relevant unit tests for it.

# Branching

Never commit directly to `main`. Before starting any work, create (or switch to) a feature branch, and do all commits there.

# Project

Android app for tracking shared group expenses (WeShare / MobilePay-groups style).
Requirements: F01–F13 and NF01–NF06 in the design document. **Reliability is the key quality attribute.**

## Stack (from the lectures)
- Kotlin, Jetpack Compose, Material 3, single `MainActivity` (Lecture 7)
- Theme in `ui/theme/Theme.kt`, `Color.kt`, `Type.kt`; `dynamicColor = false` (Lecture 8)
- All user-facing text in `res/values/strings.xml` – never hard-coded in composables
- MVVM (Lecture 8/9): `ViewModel` with `private val _x = MutableStateFlow(..)` + `val x = _x.asStateFlow()`
  (or `stateIn(...)`); screens read with `collectAsStateWithLifecycle()`
- Screens take the ViewModel as a default param: `vm: XViewModel = viewModel(factory = AppViewModelProvider.Factory)`
- `remember` for temporary UI state, `rememberSaveable` for form input (Lecture 8)
- Navigation Compose 2.9.5 (Lecture 9): string routes in `ui/navigation/Routes.kt`,
  nested graphs `AUTH_FLOW` / `APP_FLOW` / `ADD_EXPENSE_FLOW`, `popUpTo(..) { inclusive = true }` after login.
  Screens receive callbacks (`onBack`, `onGroupClick`, ...) – only `AppNavigation.kt` touches the NavController.
- Library versions from the slides: `lifecycle-viewmodel-compose:2.10.0`, `navigation-compose:2.9.5`

## Architecture
```
Compose screens  ->  ViewModels (StateFlow)  ->  Repositories  ->  Room (single source of truth)
                                                     |
                                                     +-> Outbox table -> SyncWorker (WorkManager) -> Firestore
                                                     <- FirestoreSync (snapshot listeners) <- Firestore
```
- `data/local` – Room entities + DAOs. Screens only read from Room, so data is available offline (NF03).
- `data/repository` – every write goes to Room first (UI never waits for network, NF02) and is queued in the
  `outbox` table via `SyncRepository.enqueue(...)`.
- `data/sync/SyncEngine` – sends the outbox; marks rows SYNCED / FAILED. Pure Kotlin → unit-testable.
- `data/sync/SyncWorker` – WorkManager job, exponential backoff (10 s), `ExistingWorkPolicy.REPLACE`, `Result.retry()` (NF01).
  **No network constraint, on purpose.** With `NetworkType.CONNECTED` the worker never ran offline, so nothing could
  mark a request FAILED: the UI only ever showed PENDING, `attempts` stayed 0 and NF05 could never fire for a real
  outage. Now the worker also runs offline, `FirestoreRemoteApi` fails fast, and the request becomes FAILED
  (`attempts` > 0). Cost: a few cheap wasted runs while offline (capped by the backoff). `AppContainer` calls
  `syncNow()` as soon as `NetworkMonitor.online` turns true, so we don't wait out the backoff when the network returns.
- `SyncEngine` treats any exception from `send()` as FAILED (and prints type, label and message to Logcat with
  `println`), but rethrows `CancellationException` so WorkManager can still stop the job.
- `data/sync/Notifier` – system notifications; NF05 "previously failed request succeeded" is always shown.
- `data/remote/FirestoreRemoteApi` – sends outbox requests to Cloud Firestore. Fails (IOException → retry) when
  offline or when Firestore doesn't answer within 15 s.
- `data/remote/FirestoreSync` + `RemoteMerger` – listen to Firestore while logged in and copy other members'
  changes into Room. A local change still in the outbox always wins over the server copy (`RemoteMergerTest`).
- Firestore layout: `users/{uid}`, `groups/{groupId}` (with `memberIds`), `groups/{groupId}/expenses/{id}`.
  Security rules: `firestore.rules` in the repo root. Receipt photos stay on the phone that added them.
- Login: Firebase Authentication (email + password). User id = Firebase uid. Log out clears Room.
- `domain/DebtCalculator` – F10 algorithm (net balances + greedy settlements). Money is `Long` øre, never `Double`.
- Only SYNCED expenses count in balances ("excluded from shared balances until synced").
- `AppContainer` – manual dependency injection, created in `SharedExpensesApplication`.

## Firebase setup
The app needs `app/google-services.json` from the group's Firebase project (package `com.example.sharedexpenses`),
with Email/Password sign-in and Cloud Firestore enabled and `firestore.rules` published.
There is no seeded demo data any more: create accounts in the app and make groups between them.

## Definition of done
- Builds: `./gradlew assembleDebug`
- Unit tests pass: `./gradlew testDebugUnitTest` (new logic needs tests; reliability changes need a
  `SyncEngineReliabilityTest`-style test)
- Strings in `strings.xml`, follows the lecture patterns above
- Merged to main only through a pull request reviewed by a teammate who did not generate the code, with CI green
- AI use logged in the AI dossier (Appendix A), including failures

## Features added after the MVP
- Edit / delete expense (F10): `ADD_EXPENSE_FLOW` takes an optional `expenseId`; edits go back to PENDING.
- Payments / settle up (F12, S-08): stored as an expense with `isPayment = true` (payer = who paid,
  one share = who received), so `DebtCalculator` needs no special case.
- Receipt photos (F08): Android photo picker, copied into app storage by `ReceiptStorage`.
- Inline validation (S-02, S-03, S-16): `domain/Validation.kt` + `FormField`.
- Confirmation dialogs (`ConfirmDialog`) for delete, remove member (S-07) and record payment.
- Firebase Authentication + Cloud Firestore replace the mock login and `FakeRemoteApi` (now a test double).
- DB version 3 with destructive migration – the shared data is downloaded again from Firestore.

## Known gaps / not done
- No push notifications to other phones (needs Cloud Functions / Blaze plan). Changes from others appear while
  the app is running, through the Firestore listeners.
- Receipt photos are not uploaded (would need Firebase Storage).
