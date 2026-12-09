# Awards With Friends (Android) — Code Review

Reviewed: every Kotlin source file, the manifest, Gradle configuration, ProGuard rules and
resources on branch `feature/force-update` (commit after "Add force-update gate driven by
config/appVersions"). Firestore rules and Cloud Functions were cross-checked against the
`awardswithfriends-react` repository where a finding depends on backend behaviour.

Line numbers refer to the files as they are on this branch.

---

## 1. Overall assessment

The app is a compact, readable MVVM/Compose codebase (~9k lines) that follows a consistent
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

---

## 2. Findings by severity

### Critical

#### C1. Screen ViewModels are Activity-scoped: listeners leak and state bleeds between screens and users
- `app/build.gradle.kts:118-120`, `app/src/main/java/com/aamsco/awardswithfriends/ui/navigation/NavGraph.kt:52-60`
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
- `MainActivity.kt:57-61, 73-88`
- **What**: `firebaseAuth.addAuthStateListener { ... }` is added in `onCreate` and never removed;
  `activityScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)` is never cancelled. Each
  recreation adds another listener that captures the dead Activity (memory leak) and, because
  `isAuthenticated` is a fresh `MutableStateFlow(null)` per Activity, `wasAuthenticated != true`
  is true again → `registerFcmToken()` and the 1.5 s notification overlay fire on every rotation.
- **Fix**: use `AuthRepository.authStateFlow` (already written, currently unused,
  `AuthRepository.kt:38-44`) collected with `lifecycleScope`/`repeatOnLifecycle`, or remove
  the listener in `onDestroy`. Move FCM registration and the "first sign-in this session"
  logic into a `@Singleton` or a root ViewModel so it survives recreation.

#### H3. FCM token is never removed on sign-out: notifications for a signed-out account keep arriving
- `AuthRepository.kt:108-110`, `MainActivity.kt:145-155`, backend `functions/src/users.ts:72-91`
  (`fcmTokens: arrayUnion(token)`).
- **What**: on sign-in the device token is added to `users/{uid}.fcmTokens` and is never
  removed. `signOut()` only calls `auth.signOut()`. The device keeps receiving competition
  notifications addressed to the previous account; if a second person signs in on the same
  device, both accounts' notifications arrive there.
- **Fix**: add a `removeFcmToken` callable (array-remove) and call it before `auth.signOut()`;
  optionally `FirebaseMessaging.getInstance().deleteToken()` so a new token is minted for the
  next account. Also handle this in `deleteAccount`.

#### H4. Stale per-user state after sign-out across singletons
- `BillingRepository.kt:23-24`, `AppUpdateRepository.kt`, `HomeViewModel`, `ProfileViewModel.kt:32-39`
- **What**: besides C1, `ProfileViewModel` snapshots `auth.currentUser` in `init` and never
  updates; `BillingRepository.hasCompetitionsAccess` is device-level (acceptable) but
  ViewModel-held competition lists, votes and leaderboard caches are user-level and are not
  cleared when `AppNavGraph` swaps to `LoginDestination` (`NavGraph.kt:39-42`).
- **Fix**: once C1 is done, screen ViewModels die with their entries. For anything that is
  genuinely app-scoped, observe `authStateFlow` and reset on `null`.

#### H5. Purchase flow can get stuck in a disabled "purchasing" state, and restore reports failure before it has run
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
- `ProfileScreen.kt` (no entry point), `AuthRepository.kt:112-115`
- **What**: Play's User Data policy requires apps that offer account creation to offer in-app
  account deletion. `deleteAccount()` exists but is not reachable from the UI. When it is
  wired up, note that `auth.currentUser?.delete()` after the callable will throw
  `FirebaseAuthRecentLoginRequiredException` for older sessions, and will fail if the function
  already deleted the Auth user.
- **Fix**: add a "Delete account" action with confirmation on the Profile screen; let the Cloud
  Function delete the Auth user (admin SDK) and just `signOut()` locally; handle re-auth.

#### H7. Play Billing Library 7.1.1 is below the version Play will accept for updates
- `gradle/libs.versions.toml:20` (`billing = "7.1.1"`)
- **What**: Google requires new app updates to target Billing Library 7+ from Aug 2025 and
  8+ from Aug 2026 (with the usual extension window). Staying on 7.1.1 will block releases.
- **Fix**: bump to 8.x; `PendingPurchasesParams` usage already matches the 7+/8+ API so the
  migration is small. Re-test `queryProductDetailsAsync` (returns a `QueryProductDetailsResult`
  in 8.x).

#### H8. Purchase entitlement is decided entirely client-side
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
- `CompetitionDetailScreen.kt:86, 250`, `CreateCompetitionScreen.kt:220`, `InviteBottomSheet.kt:33`,
  `AppUpdateBanner.kt:69`, now also `AppVersionGateRepository.FALLBACK_STORE_URL`.
- **What**: four different invite messages, two with a store link and two without; the URL
  string appears in several places. `AppUpdateBanner` builds the URL from `context.packageName`,
  which for the `dev` flavour is `com.aamsco.awardswithfriends.dev` and does not exist on Play.
- **Fix**: one `ShareMessages`/`StoreLinks` object (or string resources with placeholders)
  used everywhere; reuse `AppVersionGateRepository.FALLBACK_STORE_URL`.

#### M2. `AppUpdateRepository` scrapes the Play Store HTML and overlaps with the new Firestore-driven gate
- `AppUpdateRepository.kt:72-81`, `AppUpdateBanner.kt:31-33`, `HomeScreen.kt:130`, `CeremoniesScreen.kt:75`
- **What**: the "New app update available" banner fetches the Play listing page with a regex
  (`\[\[\["(\d+\.\d+\.\d+)"\]\]`) over `URL.readText()` with no timeout. This breaks whenever
  Google changes the page, always fails on the dev flavour, and now duplicates the admin-driven
  `config/appVersions` mechanism. The repository is also exposed directly to Compose through a
  public `val appUpdateRepository` on two ViewModels.
- **Fix**: replace with either the Play In-App Updates API (`AppUpdateManager`, flexible
  update) or a `latestVersion` field in `config/appVersions` surfaced through
  `AppVersionGateRepository`; delete the scraper and the prefs.

#### M3. `CompetitionRepository.currentUserId` throws synchronously outside flow builders
- `CompetitionRepository.kt:19-20, 24-26, 60-62, 78-80`; callers `HomeViewModel.kt:57`,
  `CeremonyDetailViewModel.kt:77`, `CompetitionDetailScreen.kt:44-46` (`isOwner()` inside `remember`)
- **What**: `competitionsFlow()` evaluates `currentUserId` eagerly when called, before the
  `.catch` operator is attached, so a token revocation or sign-out racing with ViewModel
  creation/recomposition throws `IllegalStateException` on the main thread and crashes.
  `CeremonyRepository` handles the same case by returning `""` — inconsistent.
- **Fix**: resolve the uid inside `flow { }`/`flatMapLatest` from `authStateFlow`, and return
  `emptyFlow()`/`false` when signed out.

#### M4. Notification permission overlay nags on every resume and lets touches through its scrim
- `MainActivity.kt:123-129`, `NotificationPermissionOverlay.kt:25-30`
- **What**: `onResume` re-shows the overlay whenever permission is not granted, so "Not Now"
  lasts only until the next background/foreground cycle. The scrim `Box` has no pointer-input
  consumer, so taps outside the card reach the screen underneath.
- **Fix**: persist a "asked" flag (DataStore) with a cool-down; add
  `Modifier.pointerInput(Unit) { detectTapGestures { } }` (or make it a `Dialog`) so the scrim
  is modal.

#### M5. Notification deep-link payload is never consumed
- `AWFFirebaseMessagingService.kt:49-53`, `MainActivity.kt` (no `onNewIntent`/extras handling)
- **What**: message data is copied into the launch intent but nothing reads it; tapping a
  "winner announced" notification just opens the Home tab. The CLAUDE.md spec calls for
  navigation to the competition/category.
- **Fix**: parse `competitionId`/`categoryId` from `intent.extras` in `onCreate` and
  `onNewIntent` (add `launchMode="singleTop"`), and seed the back stack.

#### M6. Trailer WebView interpolates an unescaped id into HTML served under the web app's origin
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
- `MainActivity.kt:150` (logs the FCM token), `BillingRepository.kt` (purchase/product details),
  `CeremoniesViewModel.kt:68-71, 81-83, 99` (per-ceremony dumps on every emission),
  `proguard-rules.pro` (no log stripping).
- **Fix**: guard with `BuildConfig.DEBUG` or add
  `-assumenosideeffects class android.util.Log { public static *** d(...); public static *** v(...); }`
  to `proguard-rules.pro`; never log tokens.

#### M8. Over-broad keep rules and backup of auth state
- `proguard-rules.pro:14-15` (`-keep class com.google.firebase.** { *; }`, `com.google.android.gms.** { *; }`),
  `AndroidManifest.xml:10-12` (`allowBackup="true"` with template rules)
- **What**: the keep rules disable shrinking/obfuscation for the two largest dependencies for no
  stated reason; Firebase ships its own consumer rules. Auto Backup with the default rules
  copies all SharedPreferences, including Firebase Auth's persisted session, to the cloud and
  onto a new device.
- **Fix**: delete the two blanket keeps (keep the model-class rule); exclude Firebase prefs in
  `backup_rules.xml`/`data_extraction_rules.xml` or set `allowBackup="false"`.

#### M9. Dependency hygiene
- `gradle/libs.versions.toml`
  - `composeBom = "2024.09.00"` (Compose 1.7) while `navigation3 = "1.0.0"` pulls Compose
    1.9/1.10 transitively (both are in the Gradle cache), so the BOM no longer pins anything
    and the resolved set is whatever wins — bump the BOM to a 2025 release.
  - `firebase-*-ktx` artifacts are deprecated and removed from BOM 34+; migrate to
    `firebase-auth`, `firebase-firestore`, etc. and `com.google.firebase.Firebase` /
    `Firebase.firestore` from the main artifacts. `firebaseBom = "33.10.0"` is a year old.
  - `coil = "2.7.0"` (Coil 3 is current), `hilt = "2.54"`, `kotlin = "2.0.21"`.
  - `kotlinOptions { jvmTarget }` is deprecated in Kotlin 2.x; use `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_11) } }`.
  - `androidx-navigation-compose` and `kotlinx-serialization-json` are declared but unused;
    the `kotlin-serialization` plugin is declared but never applied to `:app` even though
    `Routes.kt` uses `@Serializable` (currently inert).
  - `gradle.properties`: enable `org.gradle.caching=true` and `org.gradle.configuration-cache=true`.

#### M10. Deleted or inaccessible competition shows an infinite spinner
- `CompetitionDetailScreen.kt:107-117`, `CompetitionViewModel.kt:43-61`
- **What**: `uiState.isLoading || competition == null` renders a spinner; if the document no
  longer exists (owner deleted it) or the read is denied, `competition` stays null and
  `isLoading` is never set to false because that only happens inside the categories collector.
- **Fix**: distinguish "loading" from "not found" (set `isLoading=false` on the first emission,
  show an empty/error state with a back action).

#### M11. Over-fetching patterns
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
- `AuthRepository.kt:119-143`
- **What**: every Google sign-in copies Google's `displayName`/`photoURL` over the Firestore
  user document, clobbering any name edited elsewhere (web/iOS). The get-then-set/update pair is
  racy and costs two round trips.
- **Fix**: `set(data, SetOptions.merge())` once, writing `displayName` only when the document is
  being created (or when it is blank).

#### M13. Notification toggle does not do what it says
- `ProfileViewModel.kt:32-39, 84-87`
- **What**: `FirebaseMessaging.isAutoInitEnabled` controls whether a token is auto-generated; it
  does not revoke the existing token or stop delivery, so switching the toggle off has no
  visible effect. The initial value also ignores the OS permission.
- **Fix**: on "off" call `deleteToken()` and remove the token from the user document (H3); on
  "on" fetch a token and register it; derive the displayed state from
  `areNotificationsEnabled()` plus the stored preference.

#### M14. Unreachable screens and dead code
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
- `CategoryDetailScreen.kt:289-508` and `CeremonyDetailScreen.kt:718-910` are ~200 near-identical
  lines, and `onHorizontalDrag` launches a coroutine per pointer event
  (`scope.launch { offsetX.snapTo(...) }`).
- **Fix**: extract one `SwipeableNomineeRow` in `ui/components`; drive the offset with
  `Modifier.anchoredDraggable` or a single `draggable` state instead of per-event coroutines.

#### M16. Test coverage
- `app/src/test` had only the template test before this branch; there are no ViewModel,
  repository or Compose tests. Given the listener/scoping bugs above, start with
  `HomeViewModel`/`CompetitionViewModel` tests using fake repositories and `runTest`, then a
  Compose test for the paywall and the new update gate.

### Low

- **L1** `AuthRepository.kt:145-155`: `resources.getIdentifier("default_web_client_id", ...)` —
  use `R.string.default_web_client_id` directly; `getIdentifier` returns 0 and then throws if missing.
- **L2** `AuthViewModel.kt:34-40`: cancelling the Google Credential Manager sheet surfaces as an
  error snackbar ("activity is cancelled by the user"); treat `GetCredentialCancellationException`
  as a silent no-op. Raw Firebase messages are shown to users elsewhere too.
- **L3** `EmailSignInScreen.kt:41-47`: no email-format validation, no "forgot password"
  (`sendPasswordResetEmail`) path.
- **L4** `LoginScreen.kt:111-117`: Google button uses a text "G" rather than the required Google
  branding asset; `ButtonDefaults.buttonColors(containerColor = Color.White)` is invisible on the
  light background border-wise and ignores dark theme.
- **L5** `CompetitionCard.kt:35-36, 73-79, 110-117`: disabled cards still have click semantics
  (use `enabled = !isDisabled`); the "Invite" column and the "Code:" text are clickable with no
  `role`/ripple and sub-48 dp touch targets; `AppUpdateBanner.kt:87-90` has a 32 dp icon button.
- **L6** `LeaderboardViewModel.kt:103-105`: `isCurrentUser` compares `participant.id` with the
  uid; participant documents are keyed by uid in `functions/src/admin.ts:1075`, but
  `odUserId` is the explicit field and is the safer comparison. Ties get distinct ranks
  (`LeaderboardScreen.kt:153-171`). `canViewPicks` is `true` while `competition` is still null.
- **L7** `CeremoniesScreen.kt:225`: `SimpleDateFormat` is constructed per row per recomposition;
  hoist it (or use `DateTimeFormatter`) and remember it.
- **L8** `CeremonyRepository.kt:21-22`: returns `""` for a signed-out uid and silently queries
  `odUserId == ""`; return `emptyFlow()` instead.
- **L9** Hard-coded colours (`Color(0xFFFF9800)`, `Color(0xFF4CAF50)`, `Color.Gray`,
  `Color(0xFFFFF3CD)` in `CategoryDetailScreen.kt:483`) bypass the theme and have poor contrast in
  dark mode; move them to `Color.kt`/`ColorScheme` extensions.
- **L10** `AWFFirebaseMessagingService.kt:63`: `ic_launcher_foreground` as the notification small
  icon renders as a grey blob on most launchers; add a monochrome `ic_notification`. `serviceScope`
  is never cancelled in `onDestroy`.
- **L11** `ProfileViewModel.kt:74-82`: deprecated `versionCode`; use
  `PackageInfoCompat.getLongVersionCode` or simply `BuildConfig.VERSION_CODE`/`VERSION_NAME`.
- **L12** `MainScreen.kt:50-57`: `requestedTab` round-trips through two callbacks and a
  `LaunchedEffect` to switch tabs; a single `onTabChanged` from `NavGraph` would do.
- **L13** `Theme.kt:68-75`: `window.statusBarColor` is deprecated under edge-to-edge
  (`enableEdgeToEdge()` already handles it) and will warn on SDK 35+.
- **L14** `CompetitionDetailScreen.kt:82-101`: non-owners get a top-bar "Invite" action while
  owners get an invite card — intentional? CLAUDE.md says share is owner-only.
- **L15** Repo hygiene: `app-icon-512.png` and `feature-graphic.png` (store assets) sit at the
  repo root; `CLAUDE.md` describes screens and models that no longer match the code (Delete
  Account, photo picker, `Vote.competitionId`, `Category.isLocked`, etc.).
- **L16** `google-services.json` is committed for both flavours. That is normal for Firebase
  (keys are restricted by package/SHA), but make sure the API keys have application
  restrictions enabled in Google Cloud.

---

## 3. Recommended next steps (priority order)

1. **Fix ViewModel scoping (C1)**: add `lifecycle-viewmodel-navigation3`, pass
   `rememberViewModelStoreNavEntryDecorator()` to `NavDisplay`, remove `initialize()`/`resetState()`
   hacks. Re-test sign-out → sign-in as another user, and opening two competitions in a row.
2. **Stop listener fan-out (C2)**: convert the per-emission `launch { collect }` chains to
   `flatMapLatest` + `stateIn`; replace `CeremoniesViewModel.fetchCategoryCount` with a
   server-side `categoryCount` backfill.
3. **Persist navigation across configuration changes (H1)**: `NavKey` + `rememberNavBackStack`,
   apply the serialization plugin, move form state to `rememberSaveable`/ViewModels.
4. **Clean up `MainActivity` lifecycle (H2) and FCM token lifecycle (H3, M13)**: lifecycle-aware
   auth collection, remove token on sign-out, consume notification extras (M5).
5. **Billing (H5, H7, H8)**: bump to Billing 8.x, surface purchase/restore results properly,
   add server-side entitlement verification.
6. **Compliance and security (H6, M6, M7, M8)**: in-app account deletion, validate trailer ids,
   strip logs, trim keep rules, exclude auth prefs from backup.
7. **Dependencies (M9)**: new Compose BOM, non-KTX Firebase artifacts, Coil 3, Kotlin/Hilt bumps,
   `compilerOptions`, Gradle caching.
8. **Consolidate update prompts (M2, M1)**: retire the Play Store scraper in favour of the new
   `config/appVersions` gate (optionally with a `latestVersion` field), and centralise store
   links and share copy.
9. **Delete dead code (M14, M15)** and add the first ViewModel/repository tests (M16).

### Note on the force-update gate shipped on this branch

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
"Update now"). Signed-in run (same day): forced flips on Home, on a ceremony screen and with the Sign Out
`AlertDialog` open all block fully (the dialog's window goes with the nav graph), and each
unblock lands on Home still signed in; the admin-UI save and reset both took effect within
7 s. Still untested: a `ModalBottomSheet` open when the forced state arrives (expected to
behave like the dialog), and the `PERMISSION_DENIED` re-attach path, which cannot fire on
dev and has no unit test.
