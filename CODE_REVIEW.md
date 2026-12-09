# Awards With Friends (Android) — Code Review

Reviewed: re-reviewed on 9 Dec 2026 on branch `feature/notification-prompt` (`develop` at
`ffda97f` plus the then-uncommitted notification-prompt changes: `MainActivity.kt`,
`NotificationPermissionSheet.kt` replacing the deleted `NotificationPermissionOverlay.kt`,
`util/NotificationPromptPolicy.kt`, `data/repository/NotificationPromptStore.kt`,
`app/src/debug/**` and `NotificationPromptPolicyTest.kt`). This review is carried forward from
the 8 Dec 2026 review written on `feature/force-update`. Apart from `MainActivity.kt` and
`AwardsWithFriendsApp.kt`, every file that review cited is byte-identical on this branch, so
those findings were re-verified at each cited line. The new and changed notification files, the
manifests (main and debug), `app/build.gradle.kts`, `gradle/libs.versions.toml`, ProGuard rules
and the backup rule files were read in full. Backend claims were cross-checked against
`~/src-react/awardswithfriends` (`functions/src`, `firestore.rules`, branch `develop`).
At the time of that first pass the force-update gate (`AppVersionGateRepository`,
`AppUpdateGate`, `AppVersionComparator` and their tests) was not on this branch; it arrived with
the merge of `develop` described below. No Gradle build or test run was done by the reviewer.

**Update, 9 Dec 2026 (later the same day).** After the first pass, fixes were made for M17,
L17, part of M18 and part of L18, and the sheet's layout and benefit order were changed. The
changed files (`MainActivity.kt`, `NotificationPromptPolicy.kt`, `NotificationPromptStore.kt`,
`NotificationPermissionSheet.kt`, `NotificationPromptPolicyTest.kt`, `res/xml/backup_rules.xml`,
`res/xml/data_extraction_rules.xml`) were re-read and the statuses and line numbers below
updated. The test run and the emulator check quoted in M16 and M17 were reported by the
developer; the reviewer did not repeat them.

**Second update, 9 Dec 2026 (afternoon).** Profile now has a working notifications row (M18
and M13 fixed). A "Turn on" that the system denies without showing its dialog is now treated
as a permanent denial and opens the app's notification settings, which closes the upgrade gap
in M17 and L18. New and changed files, re-read for this update:
- new: `ui/components/NotificationSettingsRow.kt`, `util/NotificationSettings.kt`;
- changed: `NotificationPromptPolicy.kt`, `NotificationPromptStore.kt`, `MainActivity.kt`,
  `ProfileScreen.kt`, `ProfileViewModel.kt`, `NotificationPermissionSheet.kt` (footnote),
  `NotificationPromptPolicyTest.kt` and the debug harness.
The developer reported 45 policy tests passing and an emulator check of every row state; the
reviewer did not repeat them.

**Merge update, 9 Dec 2026 (afternoon).** `develop` (`e3bc050`, the force-update branch
fast-forwarded and pushed) was merged into this branch. The two reviews were combined into this
one file. Both started from the same 8 Dec review and use the same numbering (C1–L16), so the
findings were combined one for one. `develop`'s only later addition, the signed-in force-update
test record, is folded into the force-update note below.

Findings that this branch's earlier text marked "not on this branch" (M1, M2, M16 and the
force-update note) are updated. L20, which was written for this merge, is now mostly fixed:
- `MainActivity.kt` keeps both behaviours. The nav graph and the notification sheet stay out of
  the composition while the state is `Forced` (`MainActivity.kt:163-180`).
- The prompt no longer shares the screen with the update gate (`isUpdateGateShowing`,
  `MainActivity.kt:130-146, 230-239`). While the forced blocker or an undismissed optional
  dialog is up, a pending or showing prompt is dropped. When the gate clears, the prompt is
  scheduled again and goes through the normal rules (1.5 s delay, snooze, dismissal cap).

`develop`'s own review text describes code that this branch has since replaced. This file
keeps this branch's statuses for those findings:
- M4: the notification overlay is now a bottom sheet.
- M13: the Profile switch is now the notifications row.
- H2: the auth-listener leak is fixed; the recreation half stays open.
No finding about the force-update gate itself was made stale by the notification work.

Line numbers refer to the files as they are on this branch after the merge. `MainActivity.kt`
citations were refreshed; the merge did not change other notification files.

---

## 1. Overall assessment

The app is a compact, readable MVVM/Compose codebase (~9.5k lines) that follows a consistent
Screen → Hilt ViewModel → Repository → Firestore/Functions pattern, and most mutating
operations correctly go through Cloud Functions rather than direct client writes. The main
structural problem is that **Navigation 3 is used without a ViewModel-scoping decorator**, so
every "screen" ViewModel is actually Activity-scoped and lives for the whole session. Almost
every High/Critical finding below is a consequence of that: Firestore listeners that are
started in `init`/`initialize()` are never cancelled, listeners are re-launched on every
upstream emission, state from one competition/user bleeds into the next, and screens show
stale data after sign-out. Alongside that there is a configuration-change state loss (the
back stack is held in plain `remember`), an FCM token that is never removed on sign-out,
and several dependency/compliance items (Play Billing 7.x, deprecated `firebase-*-ktx`
artifacts, an old Compose BOM, no in-app account deletion). None of these are hard to fix,
but the ViewModel scoping one should be done first because it changes the behaviour of
every other screen.

This branch's notification-prompt redesign fixes M4 and the auth-listener leak in H2. The
prompt is now a modal sheet with honest copy, a persisted 7-day snooze, a 3-dismissal cap and
a pure, unit-tested policy. Two issues from the first pass are now fixed. Backing out of the
system permission dialog is no longer read as a permanent denial (M17), and the sheet's action
no longer runs after a cancelled hide (L17). The prompt state is also no longer backed up
(L18, in part). Profile now has a notifications row that requests the permission or opens the
app's notification settings, and the sheet's footnote points to it (M18 and M13 fixed). Still
open:
- The prompt is re-armed on every configuration change (H2).
- Pushes that arrive while the app is in the background never use the app's own notification
  channel (M19).

Both are notification-path issues. They are worth fixing before or soon after the prompt
ships, because the prompt makes them more visible.

---

## 2. Findings by severity

### Critical

#### C1. Screen ViewModels are Activity-scoped: listeners leak and state bleeds between screens and users
**Status (9 Dec 2026):** still holds
- `app/build.gradle.kts:103-105` (Navigation 3 runtime/ui only), `app/src/main/java/com/aamsco/awardswithfriends/ui/navigation/NavGraph.kt:52-60`
- **What**: `NavDisplay` is used with the default entry decorators only. `hiltViewModel()` inside
  each `entry {}` therefore resolves to the *Activity's* `ViewModelStore`, because
  `androidx.lifecycle:lifecycle-viewmodel-navigation3` / `rememberViewModelStoreNavEntryDecorator()`
  is not on the classpath. Evidence in the code that the author hit this already:
  `JoinCompetitionScreen.kt:33-35` calls `viewModel.resetState()` on entry, and every detail
  ViewModel has an `if (this.id == id) return // Already initialized` guard.
- **Why it matters**:
  - `CompetitionViewModel.initialize()` (`CompetitionViewModel.kt:36-41`), `CategoryViewModel`,
    `LeaderboardViewModel`, `CeremonyDetailViewModel` keep collecting the *previous* item's
    flows when you open a second competition/category/leaderboard, and those old collectors keep
    writing into the same `_uiState`. The leaderboard can show participants of competition A
    while titled as competition B until the new snapshot lands, and listeners accumulate for the
    life of the Activity.
  - After sign-out and sign-in as a different user, `HomeViewModel` (`HomeViewModel.kt:48-53`,
    flows started in `init`) is **reused**: its `competitionsFlow()` was built with the previous
    uid, Firestore then denies it, `.catch` records an error, and `uiState.competitions` still
    holds the previous user's competitions. The new user sees the old user's list — a data
    leak on shared devices.
  - `CreateCompetitionViewModel` keeps `createdInviteCode` set, so reopening "Create
    Competition" immediately shows the previous "Competition Created!" screen
    (`CreateCompetitionScreen.kt:69-75`).
- **Fix**: add `implementation("androidx.lifecycle:lifecycle-viewmodel-navigation3:<version>")`
  and pass
  `entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator())`
  to `NavDisplay`. Then remove the `initialize()`/`resetState()` workarounds and read ids from
  `SavedStateHandle` or constructor args (`hiltViewModel(key = ...)` / assisted injection).
  Additionally clear user-scoped singletons on sign-out (see H4).

#### C2. Listeners are re-launched on every upstream emission (unbounded listener growth)
**Status (9 Dec 2026):** still holds
- `CompetitionViewModel.kt:43-61` (`loadCategories` inside `competitionFlow` collect),
  `CategoryViewModel.kt:44-62`, `LeaderboardViewModel.kt:56-70`,
  `CeremoniesViewModel.kt:58-107` (`fetchCategoryCount` per ceremony per emission).
- **What**: each time the competition (or ceremonies) document emits, a *new*
  `viewModelScope.launch { categoriesFlow().collect {} }` is started and the previous one is
  never cancelled. Every edit to a competition document (participant count changes on every
  join) adds another live categories listener; every ceremonies snapshot adds N category
  listeners.
- **Why it matters**: steadily growing Firestore read volume and memory, out-of-order updates
  (an old listener can overwrite a newer one's state), and the Activity-scoping in C1 means
  they are never released.
- **Fix**: derive dependent flows with `flatMapLatest` (as `FirestoreDataSource.votesFlow`
  already does) and expose a single `stateIn(viewModelScope, WhileSubscribed(5_000), ...)`
  state, e.g.
  ```kotlin
  val uiState = competitionRepository.competitionFlow(id)
      .flatMapLatest { comp -> if (comp == null) flowOf(null) else ceremonyRepository.categoriesFlow(...).map { comp to it } }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
  ```
  For `CeremoniesViewModel`, compute the missing counts with a one-shot `get()` keyed by
  ceremony id, or better, backfill `categoryCount` server-side so the client never needs it.

### High

#### H1. Navigation back stack and most UI state are lost on configuration change
**Status (9 Dec 2026):** still holds
- `ui/navigation/NavGraph.kt:25,28`, `ui/navigation/Routes.kt` (keys are `@Serializable` but not `NavKey`),
  `AndroidManifest.xml:19-28` (no `configChanges`).
- **What**: `backStack = remember { mutableStateListOf(startDestination) }` and `requestedTab`
  are plain `remember`. Rotating the device, split-screen resize, or dark-mode toggle recreates
  `MainActivity`, and the user is thrown back to the Home tab from wherever they were. Field
  state in `EmailSignInScreen` (email/password/isSignUp), the selected nominee in
  `CategoryBottomSheet`, and all `showXDialog` flags are lost the same way.
- **Fix**: make the destinations implement `NavKey`, apply the `kotlin-serialization` plugin
  (it is declared in `build.gradle.kts` root but never applied to `:app`) and use
  `rememberNavBackStack(startDestination)`; promote screen-local inputs to `rememberSaveable`
  or to the ViewModel. This also gives you process-death restoration for free.

#### H2. `MainActivity` leaks: auth listener and coroutine scope are never released, FCM registration repeats on every recreation
**Status (9 Dec 2026):** partly fixed — the auth listener is now a field and is removed in
`onDestroy` (`MainActivity.kt:103-116, 128, 215-219`), and the delayed prompt now runs in
`lifecycleScope` and is cancelled on destroy (`MainActivity.kt:222-228`). Still open:
`activityScope` is never cancelled, and FCM registration plus prompt scheduling still run again
on every recreation (details below).
- `MainActivity.kt:73-76, 103-116, 222-228, 276-289`
- **What (original)**: `firebaseAuth.addAuthStateListener { ... }` was added in `onCreate` and never
  removed; `activityScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)` is never cancelled.
  Each recreation added another listener that captured the dead Activity, and because
  `isAuthenticated` is a fresh `MutableStateFlow(null)` per Activity, `wasAuthenticated != true`
  was true again, so `registerFcmToken()` and the 1.5 s notification overlay fired on every rotation.
- **What remains on this branch**:
  - `activityScope` (`MainActivity.kt:75`) is still never cancelled. `registerFcmToken()`
    (`:276-289`) captures the Activity through `cloudFunctionsDataSource` until the callable
    returns. The leak is short-lived, but it is unowned work.
  - `isAuthenticated` and `showNotificationPrompt` (`:73-74`) are still per-instance fields.
    Firebase calls a newly added listener once with the current user. So after a rotation,
    dark-mode toggle, locale change or window resize, the new instance sees
    `wasAuthenticated == null` and calls `registerFcmToken()` and `scheduleNotificationPrompt()`
    again (`:108-111`). In practice:
    - Every configuration change makes one `updateFcmToken` callable.
    - If the sheet is open when the device rotates, it disappears (no dismissal is recorded,
      which is correct) and comes back 1.5 s later. The KDoc "Shown once per launch/sign-in"
      (`:221`) is really "once per Activity instance".
    - (Inferred from reading the code, not reproduced on a device.) A recreation while the
      system permission dialog is up on a repeat request
      (rationale = true) re-shows the sheet behind the system dialog until the result
      callback hides it. (The request's `rationaleBeforeRequest` snapshot itself does survive
      recreation; it is saved in `onSaveInstanceState`, `:124-125, 198-203`.)
  - `AuthRepository.authStateFlow` (`AuthRepository.kt:38-44`) is still unused.
- **Fix**: move FCM registration and the "signed in this process" edge detection into a
  `@Singleton` that collects `authStateFlow` in an application scope, or into a root ViewModel.
  Keep `showNotificationPrompt` in that ViewModel or a `rememberSaveable`. Replace
  `activityScope` with `lifecycleScope`, or cancel it in `onDestroy`.

#### H3. FCM token is never removed on sign-out: notifications for a signed-out account keep arriving
**Status (9 Dec 2026):** still holds (backend still has no `removeFcmToken` / `arrayRemove`)
- `AuthRepository.kt:108-110`, `MainActivity.kt:276-289`, backend `functions/src/users.ts:72-91`
  (`fcmTokens: arrayUnion(token)`).
- **What**: on sign-in the device token is added to `users/{uid}.fcmTokens` and is never
  removed. `signOut()` only calls `auth.signOut()`. The device keeps receiving competition
  notifications addressed to the previous account; if a second person signs in on the same
  device, both accounts' notifications arrive there.
- **Fix**: add a `removeFcmToken` callable (array-remove) and call it before `auth.signOut()`;
  optionally `FirebaseMessaging.getInstance().deleteToken()` so a new token is minted for the
  next account. Also handle this in `deleteAccount`.

#### H4. Stale per-user state after sign-out across singletons
**Status (9 Dec 2026):** still holds
- `BillingRepository.kt:23-24`, `AppUpdateRepository.kt`, `HomeViewModel`, `ProfileViewModel.kt:32-39`
- **What**: besides C1, `ProfileViewModel` snapshots `auth.currentUser` in `init` and never
  updates; `BillingRepository.hasCompetitionsAccess` is device-level (acceptable) but
  ViewModel-held competition lists, votes and leaderboard caches are user-level and are not
  cleared when `AppNavGraph` swaps to `LoginDestination` (`NavGraph.kt:39-42`).
- **Fix**: once C1 is done, screen ViewModels die with their entries. For anything that is
  genuinely app-scoped, observe `authStateFlow` and reset on `null`.

#### H5. Purchase flow can get stuck in a disabled "purchasing" state, and restore reports failure before it has run
**Status (9 Dec 2026):** still holds
- `PaywallViewModel.kt:57-72, 74-91`, `BillingRepository.kt:37-49, 206-210`
- **What**: `purchase()` sets `isPurchasing = true` and relies on `hasCompetitionsAccess`
  flipping to clear it. If the user cancels the Play sheet, the repository only logs
  `USER_CANCELED` (`BillingRepository.kt:44-45`); the ViewModel is never told, so the button
  stays disabled until the user leaves the screen (and because of C1, until the Activity dies).
  `restorePurchases()` kicks off an async `queryPurchasesAsync` and immediately returns the
  *current* flag, so a successful restore first shows "No previous purchases found".
- **Fix**: expose purchase results as a `SharedFlow<BillingResult>`/sealed event from the
  repository and collect it in the ViewModel; make `restorePurchases()` a `suspend` that
  awaits the query callback (wrap in `suspendCancellableCoroutine`).

#### H6. No in-app account deletion (Google Play policy) and the existing delete path is unsafe
**Status (9 Dec 2026):** still holds
- `ProfileScreen.kt` (no entry point), `AuthRepository.kt:112-115`
- **What**: Play's User Data policy requires apps that offer account creation to offer in-app
  account deletion. `deleteAccount()` exists but is not reachable from the UI. When it is
  wired up, note that `auth.currentUser?.delete()` after the callable will throw
  `FirebaseAuthRecentLoginRequiredException` for older sessions, and will fail if the function
  already deleted the Auth user.
- **Fix**: add a "Delete account" action with confirmation on the Profile screen; let the Cloud
  Function delete the Auth user (admin SDK) and just `signOut()` locally; handle re-auth.

#### H7. Play Billing Library 7.1.1 is below the version Play will accept for updates
**Status (9 Dec 2026):** still holds
- `gradle/libs.versions.toml:20` (`billing = "7.1.1"`)
- **What**: Google requires new app updates to target Billing Library 7+ from Aug 2025 and
  8+ from Aug 2026 (with the usual extension window). Staying on 7.1.1 will block releases.
- **Fix**: bump to 8.x; `PendingPurchasesParams` usage already matches the 7+/8+ API so the
  migration is small. Re-test `queryProductDetailsAsync` (returns a `QueryProductDetailsResult`
  in 8.x).

#### H8. Purchase entitlement is decided entirely client-side
**Status (9 Dec 2026):** still holds (no payment check found in `functions/src/competitions.ts`
or `ceremonyVotes.ts`)
- `BillingRepository.kt:124-173`, `HomeViewModel.kt:138-141`, `CeremonyDetailViewModel.kt:62-73`
- **What**: `hasCompetitionsAccess` comes from the local Play query and is never verified by
  the backend; purchase tokens are not sent anywhere. A patched APK can set the flag and the
  Cloud Functions (`createCompetition`, `joinCompetition`, `castCeremonyVote`) have no way to
  know the user has not paid. Whether that matters depends on whether the functions enforce
  payment themselves (they do not appear to), so today the paywall is cosmetic.
- **Fix**: send `purchaseToken` to a callable that verifies it with the Play Developer API
  and writes an entitlement onto the user document; have the functions check that entitlement.

### Medium

#### M1. Hard-coded Play Store URL duplicated and share copy inconsistent
**Status (9 Dec 2026, after the merge):** still holds. The duplicated URLs and share copy
listed below are unchanged, and the merge adds one more copy of the store URL,
`AppVersionGateRepository.FALLBACK_STORE_URL` (`AppVersionGateRepository.kt:104`).
- `CompetitionDetailScreen.kt:86, 250`, `CreateCompetitionScreen.kt:220`, `InviteBottomSheet.kt:33`,
  `AppUpdateBanner.kt:69`, `AppVersionGateRepository.kt:104` (`FALLBACK_STORE_URL`).
- **What**: four different invite messages, two with a store link and two without; the URL
  string appears in several places. `AppUpdateBanner` builds the URL from `context.packageName`,
  which for the `dev` flavour is `com.aamsco.awardswithfriends.dev` and does not exist on Play.
- **Fix**: one `ShareMessages`/`StoreLinks` object (or string resources with placeholders)
  used everywhere; reuse `AppVersionGateRepository.FALLBACK_STORE_URL`.

#### M2. `AppUpdateRepository` scrapes the Play Store HTML and overlaps with the new Firestore-driven gate
**Status (9 Dec 2026, after the merge):** still holds. The scraper is unchanged
(`AppUpdateRepository.kt:72-81`), and with the gate now merged the overlap is real: a user can
see the scraper's banner and the `config/appVersions` optional dialog for different versions.
- `AppUpdateRepository.kt:72-81`, `AppUpdateBanner.kt:31-33`, `HomeScreen.kt:130`, `CeremoniesScreen.kt:75`
- **What**: the "New app update available" banner fetches the Play listing page with a regex
  (`\[\[\["(\d+\.\d+\.\d+)"\]\]`) over `URL.readText()` with no timeout. This breaks whenever
  Google changes the page, always fails on the dev flavour, and duplicates the admin-driven `config/appVersions` mechanism. The repository is also
  exposed directly to Compose through a public `val appUpdateRepository` on two ViewModels
  (`HomeViewModel.kt:38`, `CeremoniesViewModel.kt:29`).
- **Fix**: replace with either the Play In-App Updates API (`AppUpdateManager`, flexible
  update) or a `latestVersion` field in `config/appVersions` surfaced through
  `AppVersionGateRepository`; delete the scraper and the prefs.

#### M3. `CompetitionRepository.currentUserId` throws synchronously outside flow builders
**Status (9 Dec 2026):** still holds
- `CompetitionRepository.kt:19-20, 24-26, 60-62, 78-80`; callers `HomeViewModel.kt:57`,
  `CeremonyDetailViewModel.kt:77`, `CompetitionDetailScreen.kt:44-46` (`isOwner()` inside `remember`)
- **What**: `competitionsFlow()` evaluates `currentUserId` eagerly when called, before the
  `.catch` operator is attached, so a token revocation or sign-out racing with ViewModel
  creation/recomposition throws `IllegalStateException` on the main thread and crashes.
  `CeremonyRepository` handles the same case by returning `""` — inconsistent.
- **Fix**: resolve the uid inside `flow { }`/`flatMapLatest` from `authStateFlow`, and return
  `emptyFlow()`/`false` when signed out.

#### M4. Notification permission overlay nags on every resume and lets touches through its scrim
**Status (9 Dec 2026):** fixed in feature/notification-prompt.
`NotificationPermissionOverlay.kt` is deleted. It is replaced by a `ModalBottomSheet`
(`NotificationPermissionSheet.kt:73-118`), which is modal: it has its own window, and the scrim
dismisses the sheet rather than passing touches through. "Not now" and dismissals by swipe,
scrim or back are all recorded through `onDismissRequest` (`:100-105`) and persisted
(`NotificationPromptStore.kt:40-50`). They snooze the prompt for 7 days and stop it after 3
(`NotificationPromptPolicy.kt:174-180`). `onResume` now only hides the prompt and never shows
it (`MainActivity.kt:205-213`). Issues found in the replacement are tracked as M17 (fixed), M18 (fixed),
L17 (fixed), L18 and L20.
- `MainActivity.kt:123-129`, `NotificationPermissionOverlay.kt:25-30` (as of the 8 Dec review)
- **What**: `onResume` re-showed the overlay whenever permission was not granted, so "Not Now"
  lasted only until the next background/foreground cycle. The scrim `Box` had no pointer-input
  consumer, so taps outside the card reached the screen underneath.
- **Fix**: persist a "asked" flag (DataStore) with a cool-down; add
  `Modifier.pointerInput(Unit) { detectTapGestures { } }` (or make it a `Dialog`) so the scrim
  is modal. (Done as described in the status line, with SharedPreferences instead of DataStore.)

#### M5. Notification deep-link payload is never consumed
**Status (9 Dec 2026):** still holds
- `AWFFirebaseMessagingService.kt:49-53`, `MainActivity.kt` (no `onNewIntent`/extras handling)
- **What**: message data is copied into the launch intent but nothing reads it, so tapping a
  notification just opens the app at its start destination. The CLAUDE.md spec calls for
  navigation to the relevant screen. The real payloads (checked in `functions/src`) are:
  - `player_joined`: `{type, competitionId}` (`competitions.ts:480-493`)
  - `new_ceremony`: `{type, ceremonyId, ceremonyName}` (`admin.ts:3204-3218`)
  - `voting_locked`: `{type, ceremonyId, ceremonyName}` (`admin.ts:3346-3360`)

  There is no winner push and no `categoryId`. For background deliveries the system tray
  builds the intent from the same `data` map (see M19), so the extras are there in both cases.
- **Fix**: parse `type`/`competitionId`/`ceremonyId` from `intent.extras` in `onCreate` and
  `onNewIntent` (add `launchMode="singleTop"`), and seed the back stack
  (`CompetitionDetailDestination` / `CeremonyDetailDestination`).

#### M6. Trailer WebView interpolates an unescaped id into HTML served under the web app's origin
**Status (9 Dec 2026):** still holds
- `TrailerPlayerActivity.kt:57-77, 132-138`
- **What**: `trailerYouTubeId` from Firestore is dropped straight into
  `src="https://www.youtube.com/embed/${youTubeId}?..."` and the page is loaded with
  `loadDataWithBaseURL(appOrigin, ...)`, so any script in that HTML runs with the origin of
  `awardswithfriends-25718.web.app` and JavaScript enabled. The data is admin-controlled, so the
  risk is a compromised admin account or a bad import, but a value like `x" onload="..."` would
  execute. The WebView is also never `destroy()`ed.
- **Fix**: validate the id against `^[A-Za-z0-9_-]{11}$` before use (and in the admin UI),
  HTML-escape on insertion, and call `webView.destroy()` in `AndroidView(onRelease = ...)`.

#### M7. Sensitive values and chatty debug logs ship in release builds
**Status (9 Dec 2026):** still holds (the FCM-token log moved to `MainActivity.kt:284`)
- `MainActivity.kt:284` (logs the FCM token), `BillingRepository.kt` (purchase/product details),
  `CeremoniesViewModel.kt:68-71, 81-83, 99` (per-ceremony dumps on every emission),
  `proguard-rules.pro` (no log stripping).
- **Fix**: guard with `BuildConfig.DEBUG` or add
  `-assumenosideeffects class android.util.Log { public static *** d(...); public static *** v(...); }`
  to `proguard-rules.pro`; never log tokens.

#### M8. Over-broad keep rules and backup of auth state
**Status (9 Dec 2026):** still holds for the keep rules and for Firebase Auth's prefs. The new
`notification_prompt.xml` prefs file is now excluded from full backup
(`res/xml/backup_rules.xml:6-10`), and from cloud backup and device transfer
(`res/xml/data_extraction_rules.xml:7-13`). Nothing else is excluded, so everything else is
still backed up (see L18).
- `proguard-rules.pro:14-15` (`-keep class com.google.firebase.** { *; }`, `com.google.android.gms.** { *; }`),
  `AndroidManifest.xml:10-12` (`allowBackup="true"`; the two rule files exclude only
  `notification_prompt.xml`)
- **What**: the keep rules disable shrinking/obfuscation for the two largest dependencies for no
  stated reason; Firebase ships its own consumer rules. Auto Backup with the default rules
  copies all SharedPreferences, including Firebase Auth's persisted session, to the cloud and
  onto a new device.
- **Fix**: delete the two blanket keeps (keep the model-class rule); exclude Firebase prefs in
  `backup_rules.xml`/`data_extraction_rules.xml` next to the existing `notification_prompt.xml`
  exclusion, or set `allowBackup="false"`.

#### M9. Dependency hygiene
**Status (9 Dec 2026):** still holds
- `gradle/libs.versions.toml`
  - `composeBom = "2024.09.00"` (Compose 1.7) while `navigation3 = "1.0.0"` pulls Compose
    1.9/1.10 transitively (both are in the Gradle cache), so the BOM no longer pins anything
    and the resolved set is whatever wins — bump the BOM to a 2025 release.
  - `firebase-*-ktx` artifacts are deprecated and removed from BOM 34+; migrate to
    `firebase-auth`, `firebase-firestore`, etc. and `com.google.firebase.Firebase` /
    `Firebase.firestore` from the main artifacts. `firebaseBom = "33.10.0"` is a year old.
  - `coil = "2.7.0"` (Coil 3 is current), `hilt = "2.54"`, `kotlin = "2.0.21"`.
  - `kotlinOptions { jvmTarget }` (`app/build.gradle.kts:77-79`) is deprecated in Kotlin 2.x; use `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_11) } }`.
  - `androidx-navigation-compose` and `kotlinx-serialization-json` are declared but unused;
    the `kotlin-serialization` plugin is declared but never applied to `:app` even though
    `Routes.kt` uses `@Serializable` (currently inert).
  - `gradle.properties`: enable `org.gradle.caching=true` and `org.gradle.configuration-cache=true`.

#### M10. Deleted or inaccessible competition shows an infinite spinner
**Status (9 Dec 2026):** still holds
- `CompetitionDetailScreen.kt:107-117`, `CompetitionViewModel.kt:43-61`
- **What**: `uiState.isLoading || competition == null` renders a spinner; if the document no
  longer exists (owner deleted it) or the read is denied, `competition` stays null and
  `isLoading` is never set to false because that only happens inside the categories collector.
- **Fix**: distinguish "loading" from "not found" (set `isLoading=false` on the first emission,
  show an empty/error state with a back action).

#### M11. Over-fetching patterns
**Status (9 Dec 2026):** still holds
- `FirestoreDataSource.kt:48-76` (`competitionsFlow`: one document listener per competition),
  `FirestoreDataSource.kt:104-124` (`categoriesFlow` loads all events for a year and filters
  client-side; `categoryFlow` listens to the whole list to find one),
  `FirestoreDataSource.kt:150-158` (blocked participants downloaded then filtered),
  `CeremonyDetailViewModel.kt:75-100` (re-runs the heavy competitions flow just to count).
- **Fix**: query `competitions` with `whereArrayContains("participantIds", uid)` (the field is
  already denormalised on `Competition`) instead of N listeners; add the composite index and
  filter by `event` server-side; use `document(categoryId)` for a single category; filter
  `blocked == false` in the query.

#### M12. Google display name overwrites user-edited profile; non-atomic user upsert
**Status (9 Dec 2026):** still holds
- `AuthRepository.kt:119-143`
- **What**: every Google sign-in copies Google's `displayName`/`photoURL` over the Firestore
  user document, clobbering any name edited elsewhere (web/iOS). The get-then-set/update pair is
  racy and costs two round trips.
- **Fix**: `set(data, SetOptions.merge())` once, writing `displayName` only when the document is
  being created (or when it is blank).

#### M13. Notification toggle does not do what it says
**Status (9 Dec 2026, second update):** fixed in feature/notification-prompt. The switch and
`ProfileViewModel.setNotificationsEnabled` are gone. Profile shows the notifications row from
M18 instead, whose state comes from `areNotificationsEnabled()` and the permission
(`NotificationSettingsRow.kt:201-219`). Because the old switch could persist
`isAutoInitEnabled = false`, `registerFcmToken()` now sets it back to `true` before fetching
the token (`MainActivity.kt:276-289`). Turning notifications off is now done in system
Settings, which stops delivery. Removing the token on sign-out is still open (H3).
- `ProfileViewModel.kt:32-39, 84-87`, `ProfileScreen.kt:166-188`
- **What**: `FirebaseMessaging.isAutoInitEnabled` controls whether a token is auto-generated; it
  does not revoke the existing token or stop delivery, so switching the toggle off has no
  visible effect. The initial value also ignores the OS permission: auto-init defaults to
  `true`, so the switch shows "on" next to the red "Notifications are disabled in system
  settings" text when the permission is denied.
- **Fix**: on "off" call `deleteToken()` and remove the token from the user document (H3); on
  "on" fetch a token and register it; derive the displayed state from
  `areNotificationsEnabled()` plus the stored preference.

#### M14. Unreachable screens and dead code
**Status (9 Dec 2026):** still holds
- `CategoryDetailScreen.kt` (508 lines), `CategoryViewModel.kt` (150 lines),
  `CategoryDetailDestination` — `CompetitionDetailScreen` never calls `onNavigateToCategory`
  and `NavGraph.kt:162-164` is a `TODO`, so this whole flow (and `castVote`/`CompetitionRepository.castVote`)
  is unreachable; voting happens only via `CeremonyDetailScreen`.
- `FirestoreDataSource.allVotesFlow` (returns `flowOf(emptyList())`), `nomineesFlow`,
  `categoriesFlowByCeremonyId` legacy path, `updateUser`, `userFlow`/`currentUserFlow`,
  `AuthRepository.authStateFlow` (unused), `HomeViewModel.getFilteredCompetitions` (duplicated
  in `HomeScreen.kt:37-49`), `EventType` enum, `CeremonyDetailUiState.voteSuccess`/`clearVoteSuccess`,
  `BillingRepository.getCompetitionsProductPrice`, `AppModule` (empty).
- **Fix**: delete or wire up; if the category screen is meant to come back, track it in an
  issue rather than shipping it dead.

#### M15. Duplicated swipe-to-reveal nominee row
**Status (9 Dec 2026):** still holds
- `CategoryDetailScreen.kt:289-508` and `CeremonyDetailScreen.kt:718-910` are ~200 near-identical
  lines, and `onHorizontalDrag` launches a coroutine per pointer event
  (`scope.launch { offsetX.snapTo(...) }`, `CategoryDetailScreen.kt:375-379`,
  `CeremonyDetailScreen.kt:788-792`).
- **Fix**: extract one `SwipeableNomineeRow` in `ui/components`; drive the offset with
  `Modifier.anchoredDraggable` or a single `draggable` state instead of per-event coroutines.

#### M16. Test coverage
**Status (9 Dec 2026):** partly fixed. `app/src/test/.../util/NotificationPromptPolicyTest.kt`
adds 45 JVM tests over the pure `NotificationPromptPolicy`. They cover:
- the SDK gate, signed-out and granted cases;
- the permanent-denial truth table;
- snooze boundaries, a backwards clock and the dismissal cap;
- the `classifyDenial` cases (`:211-243`) and a regression test that backing out of the system
  dialog only snoozes (`:94`);
- silent denials and the Profile row mapping (second update).

The developer reported them passing; the reviewer did not run them. Still missing:
- ViewModel, repository and Compose tests.
- Tests of the remaining Activity wiring: the snapshot before launch and the callback's
  `when`, `MainActivity.kt:84-101, 260-269`. M17's classification logic itself is now in the
  tested policy.
- Tests of `NotificationPromptStore`.
- Tests of the H2 recreation behaviour.
- Tests of the update-gate hold on the prompt added in the merge (`isUpdateGateShowing` and
  the gate observer, `MainActivity.kt:130-146, 230-239`). They are Activity code, so they need
  a Robolectric or instrumented test, or extraction into a testable class.

Since the merge, `AppVersionComparatorTest` (11) and `AppVersionGateRepositoryTest` (11) are
also on this branch. The developer reported all 68 unit tests passing after the merge
(`testDevDebugUnitTest`, 9 Dec); the reviewer did not run them.
- `app/src/test` had only the template test before the force-update and notification-prompt
  branches; there are no ViewModel, repository or Compose tests. Given the listener/scoping bugs
  above, start with `HomeViewModel`/`CompetitionViewModel` tests using fake repositories and
  `runTest`, then a Compose test for the paywall and the update gate.

#### M17. Dismissing the system permission dialog without choosing is recorded as a permanent denial
**Status (9 Dec 2026):** fixed in feature/notification-prompt (found and fixed on this branch).
The fix records the outcome of the request instead of the attempt:
- **Store.** `NotificationPromptStore` now persists `permanentlyDenied` (`wasPermanentlyDenied`
  / `markPermanentlyDenied()`, `NotificationPromptStore.kt:37-38, 52-56`) instead of
  "has requested".
- **Snapshot.** `MainActivity` reads `shouldShowRequestPermissionRationale` just before
  launching (`rationaleBeforeRequest`, `MainActivity.kt:78-79, 260-269`). It keeps that value
  across recreation (`:124-125, 198-203`).
- **Classification.** In the result callback, `MainActivity.kt:84-101` classifies a denial with
  `NotificationPromptPolicy.classifyDenial(before, after)` (`NotificationPromptPolicy.kt:70-104`):
  - false → true is `FIRST_DENIAL`, which snoozes.
  - true → false is `PERMANENTLY_DENIED`, which sets the flag.
  - false → false and true → true are `DISMISSED`, which snoozes.
- **Rule 4.** It is now `wasPermanentlyDenied && !granted && !rationale`
  (`NotificationPromptPolicy.kt:59-68, 165-172`).
- **Tests and device check.** Covered by the `classifyDenial` tests and a back-out regression
  test (see M16). The developer also checked it on an API 36.1 emulator through the debug
  harness: the first denial gave rationale = true, the second gave rationale = false, and a
  third request showed no system dialog. The reviewer read the code but did not repeat that
  run.

**Known limit (handled since the second update).** Some users had already fixed the
permission to "denied" before the app tracked it: in system Settings before the app ever
asked, or by denying twice under the old overlay (L18). For them the rationale reads
false → false, so the result was classified `DISMISSED`. Each "Turn on" got no system dialog,
up to `MAX_DISMISSALS` (3) times.

Now a false → false denial that returns within `SILENT_DENIAL_MAX_MILLIS` (500 ms) of the
launch counts as a silent denial (`NotificationPromptPolicy.isSilentDenial`,
`NotificationPromptPolicy.kt:32-41, 94-120`). It is recorded as `PERMANENTLY_DENIED` and the
app's notification settings open. Both the sheet (`MainActivity.kt:84-101`) and the Profile
row (`NotificationSettingsRow.kt:93-108`) do this.

The developer simulated the case on an API 36 emulator (`pm set-permission-flags ... user-set
user-fixed`). The framework answered about 35 ms after the launch ("No requestable permission
in the request"), the flag was stored and the settings page opened. A real back-out needs the
dialog's enter animation plus a human reaction, so it cannot fall under 500 ms in practice.
- `MainActivity.kt:78-101, 260-269`, `NotificationPromptPolicy.kt:10-22, 59-68, 70-120, 165-172`,
  `NotificationPromptStore.kt:37-71`
- **What (as found)**: `onTurnOnNotifications()` persisted `hasRequestedPermission = true`
  before launching the request, and the policy treated "requested before + not granted +
  `shouldShowRequestPermissionRationale == false`" as permanently denied. On Android 11+ the
  platform does not count closing the permission dialog with Back or by tapping outside it as a
  denial, so rationale stays `false`. Scenario on API 33+: fresh install → sign in → sheet →
  "Turn on notifications" → press Back on the system dialog. The in-app prompt then never
  appeared again on that device, although the system dialog would still have shown.
- **Why it matters**: the prompt is the app's only route to the runtime permission, and a
  single back-press silently and permanently turned it off.
- **Fix**: record the outcome, not the attempt, by comparing rationale before and after the
  request. This is done as described in the status above.

#### M18. The prompt promises a Profile route that cannot turn notifications on; no path to system settings exists
**Status (9 Dec 2026, second update):** fixed in feature/notification-prompt. Profile's "App"
card now holds `NotificationSettingsRow` (`ProfileScreen.kt:167-169`,
`ui/components/NotificationSettingsRow.kt`) in place of the switch. Its state comes from the
pure `NotificationPromptPolicy.settingsRowState` (`NotificationPromptPolicy.kt:121-153`),
with 10 unit tests. The row matches the iOS row's copy:
- **"Turn on notifications"** (accent colour). Shown on API 33+ when the permission is not
  granted and the system will still ask. A tap runs the real request directly, ignoring the
  prompt's snooze and 3-dismissal cap. The result goes through the same denial tracking as
  the sheet (`NotificationPromptStore.recordDenial`, `NotificationPromptStore.kt:59-70`). A
  silent denial opens settings (see M17).
- **"Notifications · Off ›"** with the hint "Turned off in Settings. Tap to change.". Shown
  when the denial is permanent or notifications are off at app level on any API level. A tap
  opens `Settings.ACTION_APP_NOTIFICATION_SETTINGS` with `EXTRA_APP_PACKAGE`, falling back to
  the app details page (`util/NotificationSettings.kt`).
- **"Notifications · On ›"**. A tap opens the same settings page.

The row is re-read on every `ON_RESUME` (`LifecycleResumeEffect`) and after each request
result. The sheet's footnote is back to "You can change this anytime in Profile."
(`NotificationPermissionSheet.kt:243`), now true.

The developer checked every state on an API 36 emulator through the debug harness, which
hosts the real row:
- fresh → Turn on;
- the first deny stays Turn on;
- the second deny → Off;
- Off → settings page;
- enabling there → On on return;
- On → settings, disabling there → Turn on (the system asks again), then deny → Off;
- the silent-denial case above.

The real Profile screen while signed in was not seen.
- `ProfileScreen.kt:166-188`, `ProfileViewModel.kt:84-91`; as found, also the old footnote
  ("You can change this anytime in Profile.") and the old policy KDoc
- **What**: the Profile "Push Notifications" switch only flips FCM auto-init (M13). It never
  requests `POST_NOTIFICATIONS` and never opens system settings. The red "Notifications are
  disabled in system settings" text is not tappable. There is no
  `Settings.ACTION_APP_NOTIFICATION_SETTINGS` intent anywhere in the app. Once the prompt stops
  showing (3 dismissals or a permanent denial), the user has no in-app way to enable
  notifications. The only route is finding the app in system Settings on their own. The
  warning text is also
  evaluated during composition only (`ProfileScreen.kt:182`), so it does not update when the
  user comes back from Settings.
- **Fix**: make the Profile row reflect `areNotificationsEnabled()` (refreshed on `ON_RESUME`).
  When it is off and the user taps it, launch the runtime request on API 33+ if it is not
  permanently denied; otherwise open `Settings.ACTION_APP_NOTIFICATION_SETTINGS` with
  `EXTRA_APP_PACKAGE`. The same intent is the natural "Turn on" action when the system will not
  show its dialog (the bounded case in M17). The footer and KDoc are already corrected.

#### M19. Background pushes bypass the app's notification channel
**Status (9 Dec 2026):** new (predates this branch; first found in this review)
- `AwardsWithFriendsApp.kt:25-34`, `AWFFirebaseMessagingService.kt:45-76`, `AndroidManifest.xml`
  (no `<meta-data>`), backend `functions/src/notifications.ts:55-59`
- **What**: the backend sends `notification` + `data` messages through
  `sendEachForMulticast({tokens, notification, data})`, with no `android.notification.channelId`.
  When the app is in the background (the usual case for a push), the FCM SDK shows these
  messages itself and `onMessageReceived` is not called. With no
  `com.google.firebase.messaging.default_notification_channel_id` meta-data in the manifest,
  they go to FCM's fallback "Miscellaneous" channel, not "Competition Updates"
  (`competition_updates`). They also use the default icon, not the one set in
  `AWFFirebaseMessagingService`. So the channel the app creates is used only for foreground
  messages. A user who turns off "Competition Updates" in system settings still gets the pushes,
  and a user who turns off "Miscellaneous" loses them.
- **Fix**: add
  `<meta-data android:name="com.google.firebase.messaging.default_notification_channel_id" android:value="competition_updates" />`
  and `default_notification_icon` (a monochrome icon, see L10) to the manifest, and/or set
  `android: { notification: { channelId: "competition_updates" } }` in `sendAndLogNotification`.

### Low

- **L1** — **Status (9 Dec 2026):** still holds. `AuthRepository.kt:145-155`: `resources.getIdentifier("default_web_client_id", ...)` —
  use `R.string.default_web_client_id` directly; `getIdentifier` returns 0 and then throws if missing.
- **L2** — **Status (9 Dec 2026):** still holds. `AuthViewModel.kt:34-40`: cancelling the Google Credential Manager sheet surfaces as an
  error snackbar ("activity is cancelled by the user"); treat `GetCredentialCancellationException`
  as a silent no-op. Raw Firebase messages are shown to users elsewhere too.
- **L3** — **Status (9 Dec 2026):** still holds. `EmailSignInScreen.kt:41-47`: no email-format validation, no "forgot password"
  (`sendPasswordResetEmail`) path.
- **L4** — **Status (9 Dec 2026):** still holds. `LoginScreen.kt:111-117`: Google button uses a text "G" rather than the required Google
  branding asset; `ButtonDefaults.buttonColors(containerColor = Color.White)` is invisible on the
  light background border-wise and ignores dark theme.
- **L5** — **Status (9 Dec 2026):** still holds. `CompetitionCard.kt:35-36, 73-79, 110-117`: disabled cards still have click semantics
  (use `enabled = !isDisabled`); the "Invite" column and the "Code:" text are clickable with no
  `role`/ripple and sub-48 dp touch targets; `AppUpdateBanner.kt:87-90` has a 32 dp icon button.
- **L6** — **Status (9 Dec 2026):** still holds (backend line reference updated). `LeaderboardViewModel.kt:103-105`: `isCurrentUser` compares `participant.id` with the
  uid; participant documents are keyed by uid (`functions/src/competitions.ts:135`,
  `admin.ts:1178`), but `odUserId` is the explicit field and is the safer comparison. Ties get
  distinct ranks (`LeaderboardScreen.kt:153-171`). `canViewPicks` is `true` while `competition`
  is still null (`LeaderboardViewModel.kt:30-31`).
- **L7** — **Status (9 Dec 2026):** still holds. `CeremoniesScreen.kt:225`: `SimpleDateFormat` is constructed per row per recomposition;
  hoist it (or use `DateTimeFormatter`) and remember it. Same pattern in `ProfileScreen.kt:141`.
- **L8** — **Status (9 Dec 2026):** still holds. `CeremonyRepository.kt:21-22`: returns `""` for a signed-out uid and silently queries
  `odUserId == ""`; return `emptyFlow()` instead.
- **L9** — **Status (9 Dec 2026):** still holds. Hard-coded colours (`Color(0xFFFF9800)`, `Color(0xFF4CAF50)`, `Color.Gray`,
  `Color(0xFFFFF3CD)` in `CategoryDetailScreen.kt:483`) bypass the theme and have poor contrast in
  dark mode; move them to `Color.kt`/`ColorScheme` extensions. (The new sheet uses theme colours
  apart from `Color.White` on the trophy disc, `NotificationPermissionSheet.kt`, `PromptHero`.)
- **L10** — **Status (9 Dec 2026):** still holds. `AWFFirebaseMessagingService.kt:63`: `ic_launcher_foreground` as the notification small
  icon renders as a grey blob on most launchers; add a monochrome `ic_notification` (and register
  it as `default_notification_icon`, see M19). `serviceScope` is never cancelled in `onDestroy`.
- **L11** — **Status (9 Dec 2026):** still holds. `ProfileViewModel.kt:74-82`: deprecated `versionCode`; use
  `PackageInfoCompat.getLongVersionCode` or simply `BuildConfig.VERSION_CODE`/`VERSION_NAME`.
- **L12** — **Status (9 Dec 2026):** still holds (the `LaunchedEffect` is at `MainScreen.kt:67-74`). `MainScreen.kt:50-57`: `requestedTab` round-trips through two callbacks and a
  `LaunchedEffect` to switch tabs; a single `onTabChanged` from `NavGraph` would do.
- **L13** — **Status (9 Dec 2026):** still holds. `Theme.kt:68-75`: `window.statusBarColor` is deprecated under edge-to-edge
  (`enableEdgeToEdge()` already handles it) and will warn on SDK 35+.
- **L14** — **Status (9 Dec 2026):** still holds. `CompetitionDetailScreen.kt:82-101`: non-owners get a top-bar "Invite" action while
  owners get an invite card — intentional? CLAUDE.md says share is owner-only.
- **L15** — **Status (9 Dec 2026):** still holds. Repo hygiene: `app-icon-512.png` and `feature-graphic.png` (store assets) sit at the
  repo root; `CLAUDE.md` describes screens and models that no longer match the code (Delete
  Account, photo picker, `Vote.competitionId`, `Category.isLocked`, a "Winner Announced"
  notification type, etc.). The untracked `screenshots/notification-prompt/` folder from this
  branch's work should not be committed.
- **L16** — **Status (9 Dec 2026):** still holds. `google-services.json` is committed for both flavours. That is normal for Firebase
  (keys are restricted by package/SHA), but make sure the API keys have application
  restrictions enabled in Google Cloud.
- **L17** — **Status (9 Dec 2026):** fixed in feature/notification-prompt (found and fixed on
  this branch). `finish()` now runs the action after `sheetState.hide()` in one launch
  (`NotificationPermissionSheet.kt:79-97`). If the hide is cancelled because the sheet left
  composition (the coroutine itself is cancelled), it rethrows and the action does not run; if
  only the hide animation was interrupted by the user grabbing the sheet, the action still runs,
  so the sheet cannot be left with dead buttons (checked on the emulator with
  `animator_duration_scale 10` and a drag mid-hide: "Not now" was still recorded). As found, `finish()` ran the action from
  `invokeOnCompletion`, which also fires on cancellation. A "Turn on" tap followed by a
  recreation or sign-out during the ~300 ms hide could then run the old Activity's
  `onTurnOnNotifications()` against a launcher that was being unregistered.
- **L18** — **Status (9 Dec 2026):** partly fixed (found on this branch). The backup part is
  fixed: `notification_prompt.xml` is excluded from full backup
  (`res/xml/backup_rules.xml:6-10`), and from cloud backup and device transfer
  (`res/xml/data_extraction_rules.xml:7-13`). The other points stand.
  `NotificationPromptStore.kt:10-38`: prompt state is per device and is kept in a plain
  `notification_prompt` SharedPreferences file:
  - *Backup (fixed).* A restored `permanentlyDenied` flag or `dismissCount = 3` would have
    suppressed the prompt on a new device or reinstall that never asked.
  - *Upgrade (fixed in the second update).* Users who denied twice under the old overlay have
    no flag stored, so the sheet can still show for them once. "Turn on" now gets a silent
    denial, which is recorded as permanent and opens the app's notification settings (M17).
  - *Per device, not per user.* This is the right granularity for an OS permission. Note that
    user B on a shared device inherits user A's snooze and dismissals.
  - *Debug harness.* `NotificationPromptPreviewActivity`'s prompt screen deliberately skips the
    store but launches the real system request. Its `--es screen profile` screen hosts the real
    `NotificationSettingsRow`, which does write the store. Either way, testing with it changes
    the OS denial state that the main app later reads. For example, two denials in the harness
    put the main app into the bounded false → false case above.
  - *Main-thread reads.* The first access in `shouldShowNotificationPrompt()` loads the prefs
    file on the main thread, which is a StrictMode disk read. Minor.
- **L19** — **New (9 Dec 2026).** Notification copy outside the sheet still promises pushes the
  backend does not send. The channel description reads "Notifications about competition
  activity, winners, and voting" (`AwardsWithFriendsApp.kt:31`), and CLAUDE.md lists
  "Winner Announced". Only `new_ceremony`, `voting_locked` and `player_joined` exist
  (`functions/src/admin.ts:3204, 3346`, `competitions.ts:480`). Align the channel description
  with the sheet. The sheet's strings are hard-coded English like the rest of the app; moving
  them to `strings.xml` would be the place to start localisation.
- **L20** — **Status (9 Dec 2026, after the merge):** mostly fixed. The merge kept the sheet
  inside `authenticated?.takeUnless { isForced }?.let { ... }`. The prompt is now also held back
  while the update gate is up (forced, or optional and not yet dismissed) and re-scheduled through
  the normal rules once it clears (`MainActivity.kt:130-146, 230-239`). The developer checked it on
  an API 36 emulator (dev flavor, dev config writes to the `android` map only):
  - *Signed out.* The blocker appeared within 10 s and no sheet window existed. Reset brought
    back the login screen.
  - *Signed in, sheet open.* A forced write replaced the sheet with the blocker, leaving one app
    window. No dismissal was recorded. After the reset the sheet came back under the normal
    rules.
  - *Signed in, cold start with forced already set.* Only the blocker showed for 20 s, with no
    sheet window behind it. After the reset the prompt appeared.
  - *Signed in, optional update over an open sheet.* The sheet was dropped while the dialog
    showed, and it came back about 1.5 s after "Later". No dismissal was recorded.

  A residual race remains. The gate has no "resolved" flag, so on a cold start where the first
  Firestore snapshot takes longer than the prompt's 1.5 s delay, the sheet can appear briefly
  before the gate removes it (it is then re-shown once the gate clears). This was not seen on
  the emulator, where the cached snapshot arrives first. Still open: that race, and the first
  and last points below. As found:
  - `scheduleNotificationPrompt()` (`MainActivity.kt:222-228`) uses a plain
    `lifecycleScope.launch` + `delay(1_500)`. It still fires while the Activity is stopped, so
    the sheet is waiting when the user returns. That is acceptable, but
    `withResumed {}` / `repeatOnLifecycle` would make it deliberate.
  - *(Fixed in the merge.)* The two branches both rewrote the same `setContent` block in
    `MainActivity.kt`. The sheet is kept inside `authenticated?.takeUnless { isForced }?.let { ... }`.
  - *(Fixed in the merge.)* The optional-update `AlertDialog` (`AppUpdateGate.OptionalUpdateDialog`)
    and this `ModalBottomSheet` are separate windows and could stack. The prompt now waits until
    the optional dialog is dismissed.
  - The sheet can also land on top of `InviteBottomSheet` (`MainScreen.kt:135-140`) or the
    paywall. That is unlikely within 1.5 s of sign-in, but worth one check.

---

## 3. Recommended next steps (priority order)

1. **Fix ViewModel scoping (C1)**: add `lifecycle-viewmodel-navigation3`, pass
   `rememberViewModelStoreNavEntryDecorator()` to `NavDisplay`, remove `initialize()`/`resetState()`
   hacks. Re-test sign-out → sign-in as another user, and opening two competitions in a row.
2. **Stop listener fan-out (C2)**: convert the per-emission `launch { collect }` chains to
   `flatMapLatest` + `stateIn`; replace `CeremoniesViewModel.fetchCategoryCount` with a
   server-side `categoryCount` backfill.
3. **Finish the notification-prompt follow-ups.** M13, M17, M18 and L17 are done, as are the
   L18 backup and upgrade points. Remaining:
   - **H2:** stop re-arming the prompt on recreation (see step 5).
   - **M16:** add a small test around the Activity's snapshot-and-classify wiring.
4. **Persist navigation across configuration changes (H1)**: `NavKey` + `rememberNavBackStack`,
   apply the serialization plugin, move form state to `rememberSaveable`/ViewModels.
5. **Finish the `MainActivity` lifecycle clean-up (H2, remainder) and the FCM token lifecycle
   (H3, M13, M19)**: run sign-in edge detection and FCM registration once per process (singleton
   or root ViewModel), drop `activityScope`, remove the token on sign-out, route background
   pushes to `competition_updates`, and consume notification extras (M5).
6. **Billing (H5, H7, H8)**: bump to Billing 8.x, surface purchase/restore results properly,
   add server-side entitlement verification.
7. **Compliance and security (H6, M6, M7, M8)**: in-app account deletion, validate trailer ids,
   strip logs, trim keep rules, exclude auth prefs from backup.
8. **Dependencies (M9)**: new Compose BOM, non-KTX Firebase artifacts, Coil 3, Kotlin/Hilt bumps,
   `compilerOptions`, Gradle caching.
9. **Consolidate update prompts (M2, M1)**: the gate is now merged, so retire the Play Store
   scraper in favour of the `config/appVersions` gate (optionally with a `latestVersion` field)
   and centralise store links and share copy. The `MainActivity` merge described in L20 is done.
10. **Delete dead code (M14, M15)** and add the first ViewModel/repository tests (M16).

### Note on the force-update gate (merged from develop)

The gate (`AppVersionGateRepository`, `AppUpdateGate`) builds and its unit tests pass, but the
end-to-end check against production could not complete: production Firestore rules still
only allow *authenticated* reads of `config/*`, so the pre-login listener is denied
(`PERMISSION_DENIED`, verified in logcat on an emulator) and the app correctly stays
"up to date". The `allow read: if true` rule for `config/appVersions` lives on an undeployed
branch of `awardswithfriends-react`. Once those rules are deployed, repeat the manual check:
set `android.minimumVersion` above the installed version with `forceUpdate=false` (dialog
once), tick `forceUpdate` (blocking screen appears live), then lower the minimum (app
unblocks). The gate also re-attaches its listener on sign-in, so signed-in users are covered
under the current rules.

**Update, 9 Dec 2026 — dev end-to-end check done.** With the public-read rule deployed on the
dev project, all six cases from the spec were run live on an API 36 emulator (dev flavor,
`1.4.0-dev`): missing `android` map, optional dialog (once per launch, Later sticks across
listener re-fires, Update opens the custom `storeUrl` or the Play listing), forced blocker
before sign-in (back, taps, home/reopen and cold start all stay blocked), live unblock within
seconds by lowering the minimum or unticking force, equality (`1.4` == `1.4.0`) and bad data
(`abc`) treated as up to date. One hole was found and fixed: when the forced state arrived
while a text field had focus (email sign-in screen), the keyboard stayed up over the blocker,
typing still reached the hidden fields and the IME's Done action fired a real
`signInWithPassword` call; clearing focus once on entry was not enough either, because Tab /
D-pad traversal re-entered the hidden form. `MainActivity` now leaves the nav graph out of the
composition while the state is `Forced` (so nothing behind the blocker can take focus or
input; Activity-scoped ViewModels, see C1, keep running) and `ForceUpdateScreen` clears focus and hides the keyboard on entry. Trade-off: when the
block lifts the app resumes at its start destination, not the screen it was on. Verified on the
rebuilt APK: Tab/D-pad/text/Enter under the blocker produce no auth call (Enter presses
"Update now"). Signed-in run (same day): forced flips on Home, on a ceremony screen and with
the Sign Out `AlertDialog` open all block fully (the dialog's window goes with the nav graph),
and each unblock lands on Home still signed in; the admin-UI save and reset both took effect
within 7 s. Still untested: a `ModalBottomSheet` open when the forced state arrives (expected
to behave like the dialog, since the notification sheet and `InviteBottomSheet` are composed
inside the nav-graph block), and the `PERMISSION_DENIED` re-attach path, which cannot fire on
dev and has no unit test.

### Note on the notification prompt redesign (this branch)

The full-screen `NotificationPermissionOverlay` is replaced by a Material 3
`ModalBottomSheet` (`ui/components/NotificationPermissionSheet.kt`):

- **Copy.** It is honest about what the app sends. The backend sends only three pushes: a new
  award show is open for picks (`new_ceremony`), voting has closed (`voting_locked`), and a new
  player joined your competition (`player_joined`). There are no winner or leaderboard pushes;
  this was checked in `~/src-react/awardswithfriends/functions/src`, where the only
  `sendAndLogNotification` call sites are `admin.ts:3204`, `admin.ts:3346` and
  `competitions.ts:480`.
- **Dismissals.** Every dismissal path (the two buttons, swipe, scrim and Back) calls exactly
  one callback, once.
- **Order.** The benefit rows read Friends joining, New award shows, Voting closed
  (`NotificationPermissionSheet.kt:170-196`), at the user's request.
- **Footnote.** It reads "You can change this anytime in Profile." (`:243`), which is true now
  that the Profile row works (M18).
- **Layout.** The content reflows at large font scales. Only the hero, text and benefits
  scroll (`:140-197`), and the two actions stay pinned and visible (`:200-238`). The sheet has
  `Modifier.statusBarsPadding()` (`:109`), because with edge-to-edge at 2x font the drag handle
  otherwise sat under the status bar.

**When it shows.** The decision is a pure function, `util/NotificationPromptPolicy.kt`. Rules
are checked in order:

1. API 33+ only.
2. Signed in only.
3. Not already granted.
4. Not permanently denied. This means a persisted `permanentlyDenied` flag and
   `shouldShowRequestPermissionRationale` still `false`. The flag is set when the rationale
   went from true before the request to false after it, or on a silent denial (`classifyDenial`,
   see M17).
5. Fewer than 3 dismissals.
6. Not within 7 days of the last dismissal (a backwards clock keeps it snoozed).

Each "Not now" (button, swipe, scrim or Back) counts as a dismissal. So does a first denial or
a back-out of the system dialog. A classified permanent denial sets the flag instead.
The state lives in `data/repository/NotificationPromptStore.kt` (SharedPreferences, per
device).

**Scheduling.** The prompt is scheduled once per sign-in transition, 1.5 s after it, in
`lifecycleScope`. That transition fires on cold start, on sign-in, and on each Activity
recreation (see H2). `onResume` only ever hides the sheet, for example after the user grants
the permission in Settings. It never shows it, so returning from the system dialog cannot
re-open the sheet before the result arrives.

**Tests and debug tools.**
- `NotificationPromptPolicyTest` has 45 unit tests covering the policy, including
  `classifyDenial`, the back-out regression, silent denials and the Profile row mapping. The
  developer reported them passing on 9 Dec (second update); the reviewer did not run them.
- A debug-only `NotificationPromptPreviewActivity` (`app/src/debug/`, registered only in
  `app/src/debug/AndroidManifest.xml`, exported for `adb shell am start`) shows the sheet over
  a fake home screen for screenshots, without touching the persisted state. With
  `--es screen profile` it shows the real Profile notifications row in a Profile-style card;
  that screen does use the persisted state. Because it is
  confined to the `debug` source set, it is merged only into `devDebug`/`prodDebug`, and the
  release manifest does not contain it (`app/build.gradle.kts:45-56` defines only `release`
  plus the default `debug`).

Open items from this review: M19, L18 (remaining points), L19, L20, and the recreation half of
H2. M13, M17, M18 and L17 are fixed.
