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

**Push-fix merge and full review, 9 Dec 2026 (evening).** `fix/push-notifications` (`93b72e1`)
was merged as `c6fa749`, without its notification-switch logic. It adds `PushTokenManager`, the
`removeFcmToken` callable awaited on sign-out (5 s timeout, token retired if removal fails),
`ic_notification`, the `competition_updates` default channel and icon for background pushes, and
notification taps that open the competition or ceremony (`PushRoute`, `NavGraph`,
`MainActivity` launch intent and `onNewIntent`, `launchMode="singleTop"`).

The whole app was then reviewed again as merged: every source file, the manifests, Gradle
files, resources and the backend (`~/src-react/awardswithfriends`, branch `develop` at
`e32812f`). Four reviewers each read one area in full (shell, push and notifications;
competitions and data layer; ceremonies, home and billing; build, security, auth and tests).
Results:
- Fixed by this merge: M13 (completed), M19 (client side).
- Partly fixed: H3 (the client is done; `removeFcmToken` exists only on the backend branches
  `fix/push-notifications` and `fix/users-read-private`, not on `develop` or `main`), M5
  (competition taps open the competition; ceremony taps reach only the Ceremonies tab until
  the backend sends `ceremonyYear`), M7 (the token is no longer logged; the chatty logs remain),
  L10 (the icon is fixed; `serviceScope` is not).
- **Not** fixed: the "What remains" part of H2. The merge only moved the token call into
  `PushTokenManager`; registration and prompt scheduling still re-run on every recreation.
- New: H9, M20–M36 and L21–L54, added at the end of each severity section.

The build (`assembleDevDebug assembleProdRelease`), all 68 unit tests and lint (0 errors) passed
on `c6fa749`. The merged dev build was smoke-tested on an API 36 emulator, signed in: launch,
Profile row ("Turn on notifications" with the permission not granted), and a ceremony push
intent delivered through `onNewIntent` (it switched to the Ceremonies tab). No crash. The
first launch after install, run while Gradle and other emulators were loading the host, showed
"isn't responding" once (input dispatch timeout) and logged one failed token registration. In
the same window `system_server` logged its own 5 s binder stalls and CPU pressure was about 79%,
and the main thread was running, not blocked. The relaunch was clean and registered the token,
and a second install-then-launch on a quiet machine had no ANR.
Sign-out (the token removal, the 5 s timeout and the retire fallback) was not run on a device.

Line numbers in the findings updated on 9 Dec (evening) refer to `c6fa749`. Older `MainActivity.kt`
citations elsewhere in this file predate the push-fix merge and are about 25 lines low.

**Nominee poster grid, 11 Dec 2026, at `d9d1f9a`.** Branch `feature/nominee-poster-grid`, cut
from `develop` at `f77113c`. `develop`'s code is still the 1.5.0 code at `d7fe528`; the commits
since then change only this file and `docs/`.
- `a92e56b` replaces the swipe rows in the ceremony screen's category sheet with a poster grid
  (`LazyVerticalGrid`, adaptive 140 dp columns, 2:3 posters, stable keys, Coil with a placeholder
  icon behind each poster). The pick has a 4 dp green border and a 28 dp tick (`#30D158` dark,
  `#1F9D45` light), and no pick shows once a winner is announced. Tapping the pick again removes
  an unsubmitted pick, or goes back to the submitted pick when one exists; tapping the submitted
  pick did nothing, since votes went only through `castCeremonyVote`. *Since 12 Dec 2026 (branch
  `feature/remove-ceremony-vote`):* that tap shows "Remove your pick?" (`RemoveSubmittedPickDialog`),
  and "Remove" calls the new backend `removeCeremonyVote` (DEV only so far; it must reach PROD before
  this ships) through `CeremonyDetailViewModel.removeCeremonyVote`, then closes the sheet. The
  rules are in `NomineePick.kt` (23 tests) and the grid has 15 Robolectric tests. Robolectric
  4.18.1, androidx.test core and the Compose test library were added to unit tests.
- `e51cda9` fixes what review of `a92e56b` found (below), and `d9d1f9a` lets the grid tests run
  in release unit-test variants.
- The iOS branch this feature was to match (`feature/nominee-poster-grid`, `66d92d2`) is not on
  GitHub, so the column width, spacing and poster ratio follow Material defaults, not iOS's. The
  colours, sizes and tap rules come from the task description.

Four Opus reviewers each read one area in full at `a92e56b`: sheet state and the voting rules;
image loading and memory; accessibility; build, tests and the carried-forward findings that touch
these files. An adversarial verifier then checked each reviewer's findings. Cites below are re-cited
at `d9d1f9a`.

Checks: on `develop` (`f77113c`), `assembleDebug` passes, 229 unit tests pass, and `lintDevDebug`
gives 0 errors and 71 warnings. At `e51cda9`, `assembleDebug` passes and lint gives 0 errors with no
warning type increased. At `d9d1f9a`, 267 unit tests pass in each of the four unit-test variants
(dev and prod, debug and release). No emulator was available (the container has no KVM), so the
sheet was not run on a device. `docs/screenshots/nominee-poster-grid/` holds Robolectric renders of the sheet
content in light and dark theme, with generated posters and invented names.

Results:
- Found during this review and fixed before merge (not numbered):
  - The grid's 15 tests failed under `testProdReleaseUnitTest`, which the 1.5.0 review ran:
    `ComponentActivity` is declared only by the debug-only `ui-test-manifest`. Fixed in
    `d9d1f9a` by registering the activity with Robolectric in the test.
  - Taps stayed live while a vote was in flight, so a pick could look removed while it was being
    stored. Taps now do nothing while `isVoting` is true.
  - The section keys (`winner`, `locked`, `join`) shared the grid's key space with nominee ids, and
    a nominee slugged `winner` would crash the sheet. Keys now use `section:` and `nominee:`
    prefixes.
  - A draft hidden because voting closed while the sheet was open still raised "Unsaved Changes".
  - Every visible tile recomposed on each pick change. The tap lambda is now stable and the winner
    set is computed once per category.
  - The winner card's image had no placeholder. It now uses the tiles' `PosterImage`.
  - Tiles in locked or decided categories told TalkBack "Not selected", including the user's own
    vote once a winner was announced.
  - Titles were cut at two lines even at large font scales. They now wrap fully above 1.3x.
  - "Winner" was read twice on a winning tile, and the winner card was read twice.
  - Section titles were not headings.
  - All but the first were found by the reviewers and are fixed in `e51cda9`.
- Fixed or partly fixed by this branch: L75's crash (fixed); M15 and L39 in the live screen; M34's
  stale category; M36 (Robolectric and the Compose test library are now available); M16 (more
  tests).
- Still holds, with new cites: M9, M14 (with additions), L9 (with a correction: light theme
  is worse), L22, L29, L32, L60.
- New: L80-L82.

*12 Dec 2026 (device testing).* The grid ran on a real Samsung (SM-A217F) against DEV. The user
checked it in light and dark theme and found one gap: the centred Best Picture trailer button iOS
has (`b03c3b3`) was missing. Changes since:
- **`BestPictureCategory`**: ported from iOS. A larger trailer button (48 dp in a 56 dp touch target)
  is now centred on posters in the ceremony's top film award ("Best Picture", "Best Motion Picture –
  Drama" / "– Musical or Comedy", "Best Film"). It matches regardless of case, spacing or dash style.
  Other categories keep the corner button.
- **Tap rules on those posters**: a tap on the centre plays the trailer, and a tap anywhere else on
  the tile still picks, as on iOS. `NomineePosterGridTest` now taps tiles below the poster, because
  its category is "Best Picture".
- **Tests added**: `BestPictureCategoryTest` (8, ported from iOS) and
  `NomineePlayButtonPlacementTest` (7, geometry on the tile and in the sheet).
- **Light-theme contrast (L82)**: fixed, see L82.
- **Still differs from iOS**: once voting is closed, iOS plays the trailer when a card with one is
  tapped (`195207a`). Android only plays it from the button.

**Release review for 1.5.0, 10 Dec 2026 (evening), at `d7fe528`.** Branch
`feature/release-1.5.0`, cut from `develop` at `c64be86` (which added the year grouping of past
ceremonies to the work reviewed below):
- `c4958cb` sets versionCode 19 and versionName 1.5.0.
- `d7fe528` upgrades Play Billing from 7.1.1 to 8.3.0 (H7) and moves the entitlement rules into
  `BillingEntitlement.kt`, with 15 tests.

Four Opus reviewers re-read every file in their area at `c4958cb` (the areas of the refresh below).
`d7fe528` landed during the review; B, C and D read it, and a fifth Opus reviewer reviewed the
billing change on its own. PROD now runs backend `54ccd9b` (deployed 10 Dec), and the backend was
read there. This replaces the earlier assumption that PROD ran `main` `3b54d27`.

Checks by the orchestrator:
- **Unit tests:** all 229 pass at `d7fe528`, on both `testDevDebugUnitTest` and `testProdReleaseUnitTest`.
- **Build:** `bundleProdRelease` from `d7fe528` gives an 8.3 MB AAB.
  - It is signed with the upload key `awards-key`, the same certificate as the 1.4.0 AAB.
  - Application id `com.aamsco.awardswithfriends`, Firebase project `awardswithfriends-25718`.
  - Billing 8.3.0 in the manifest; the permissions are unchanged.
  - `lintProdRelease`: 0 errors, 70 warnings.
- **Samsung, against PROD, signed in with a Google account that owns the product:** the minified
  prodRelease APK, re-signed with the debug key so it installs over the debug build. The walk-through
  ran first on the 7.1.1 build from `c4958cb`, then again on the 8.3.0 build from `d7fe528`, which
  comes from the same R8 run as the uploaded AAB.
  - On the 8.3.0 build:
    - A cold launch takes 0.54 s; on 7.1.1 it took 1.2 s.
    - Ceremonies are grouped by year ("This season 2027", "Previous seasons 2026" expands).
    - A ceremony and a category sheet load, with nominees and posters.
    - Competitions load, and so do a leaderboard and the user's own picks.
    - Profile shows Version 1.5.0, Build 19 and Delete Account.
    - Sign-out and then Google sign-in through Credential Manager work, and the FCM token reaches
      PROD.
    - No crash was logged.
  - Billing, on both 8.3.0 and 7.1.1: set-up and restore work, but the product query returns
    nothing (M46).
  - Also seen: M25's "Unknown Event", L66's blank Profile name, and M42's `PERMISSION_DENIED` log
    after sign-out.
- **Play listing (public, read 10 Dec):** the Data safety section says "No data collected" and
  "No data shared with third parties" (H11).
- **PROD, read-only:**
  - The Firestore indexes the app and `deleteAccount` need are READY: categories
    (`ceremonyYear`, `displayOrder`), `ceremonyVotes` (`ceremonyKey`, `odUserId`), and the `odUserId`
    overrides on `participants` and `votes` (collection and collection group).
  - `config/appVersions` does not exist, so the update gate fails open.
  - `config/features` has `requiresPaymentForCompetitions: false` (last updated 9 Jan 2026), so the
    paywall is off.
- **Play Console (10 Dec, read as the owner of the `aamsco-apps` developer account):**
  - Version codes used: 5, 7, 8, 9, 15, 16, 17 and 18, so 19 was free and the AAB was not rebuilt.
  - Tracks before this release:
    - production was live on 15 (1.1.2), released 16 Feb 2026, not on 1.4.0;
    - production also held 17 (1.2.0), prepared 28 Feb and never sent for review;
    - internal testing has 18 (1.4.0), and closed testing (Alpha) has 7 (1.0.5).
  - Managed publishing is on: an approved release goes live only when someone publishes it.
  - Policy status lists one issue, "App must use Google Play Billing Library version 8.0.0 or
    later", enforced 31 Aug 2026, under "App updates with these issues will be rejected" (H7).
  - One-time products: the list is empty, so `com.awardswithfriends.competitions` is not in the
    Console (M46).
  - App content: nothing needs attention. Data safety still says "App doesn't collect or share data"
    and "Data isn't encrypted", last edited 8 Feb 2026 (H11). Not changed.
  - The developer account must declare its trader status by 1 Feb 2027.
- **The production release (10 Dec):** with the user's OK, 19 (1.5.0) replaces the unsent 17 (1.2.0).
  - Play accepted the AAB (sha256 `a45778b5…`), which confirms the upload key: 19 (1.5.0), API 30+,
    target SDK 36, release name "19 (1.5.0)".
  - Release notes, en-AU, the listing's only language (344 characters):
    ```
    • Past ceremonies are now grouped by year
    • Delete your account from the Profile screen
    • Turn on notifications from your Profile, and see them as pop-up banners
    • Tapping a notification opens its ceremony
    • Fixes for signing out, and for competitions that never finished loading
    • If an important update is available, the app will let you know
    ```
  - Preview and confirm: no errors and one warning, "This App Bundle contains native code, and
    you've not uploaded debug symbols. We recommend you upload a symbol file to make your crashes
    and ANRs easier to analyze and debug." Supported devices are unchanged (none lost). Rollout is
    100%, in all targeted countries.
  - Saved, then sent for review by the user on 10 Dec. Publishing overview lists "19 (1.5.0) Start
    full rollout" under "Changes in review"; Play's quick checks were still running ("Changes will
    be sent for review as soon as checks complete successfully").
  - Approved on 10 Dec: Publishing overview lists "19 (1.5.0) Start full rollout" under "Changes ready
    to publish" ("Publish 1 change").
  - Published on 10 Dec with the user's OK, after checking that PROD has all ten callables the app uses
    (all ACTIVE). The production track shows 19 (1.5.0) "Available on Google Play", released Dec 10 9:34 PM,
    in 178 countries / regions, full rollout.

Results:
- **Fixed:**
  - H7, in `d7fe528`.
  - On PROD by `54ccd9b`: H3, M5, M23, M24, M38, M44, L65 and the force-update note.
  - M19, through the manifest default.
- **Partly fixed:** H10 (the backend; the client timeout and message are still open), L69 and L71.
- **Changed:**
  - M10 goes from fixed back to partly fixed (M45).
  - M30 is now live on PROD.
  - M37, M39 and M40 have corrections.
  - L30 is worse (L78), and L26 matters more (L72).
- **New:** H11, M45, M46 and L72-L79.
- **New after 1.5.0 went live:** H12 (Google sign-in failed in Play builds), fixed in Firebase on 10 Dec.
- **Per-area counts:**

  | Area | Still holds | Partly fixed | Fixed | Changed | Worse |
  |---|---|---|---|---|---|
  | A | 37 | 6 | 16 | 4 | 0 |
  | B | 36 | 5 | 1 | 3 | 1 |
  | C | 39 | 1 | 1 (H7) | 0 | 0 |
  | D | 30 | 9 | 14 | 0 | 0 |

**Release blockers:** none in the code at `d7fe528`. H7 blocked `c4958cb` and is fixed. The crash
paths found (M28, M41, M3, L75, L78) all exist in the live production build or need malformed
data. Production runs 1.1.2 (15), built from `ec7e8f7`; 1.4.0 only reached internal testing. At
`ec7e8f7`:
- `currentUserId` throws the same way (M3);
- `leaveCompetition` calls `onSuccess` from `viewModelScope`, and NavGraph pops with bare
  `removeLastOrNull()` on navigation3 1.0.0 (M28, M41);
- the nominee list is keyed by `it.id` (L75);
- `CompetitionViewModel` falls back to `ceremonyId` when `ceremonyYear` is empty (L78).

**Before or with the rollout** (not code):
1. **H11:** correct the Data safety form and add a web account-deletion URL in Play Console. The form
   was still unchanged on 10 Dec.
2. **M46:**
   - create the one-time product, since none exists, before `requiresPaymentForCompetitions` is
     turned on (it is off on PROD, so nobody is blocked today);
   - then run one license-tester purchase and restore from the internal track;
   - after 19 is approved, check that the Billing 8 issue has left Policy status.
3. **H10:** done on 10 Dec. The user created a throwaway account in the live 1.5.0 app and deleted it from
   Profile; every record was gone from PROD (see H10's status).
4. **Trader status:** declare it for the developer account by 1 Feb 2027 (Play Console Home).

**Not blocking:** L77 (the keystore passwords are in the public repo's history; reset the upload
key).

**Update, 10 Dec 2026, at `f63f3e4`: interrupted deletion (M43) and the sign-out race (L55).**
A review of `b17ab01` found that a deletion the server finished could be undone at the next
launch. It reproduced on the Samsung against DEV and is fixed in the app (`cf251e2`, `f63f3e4`).
- **Repro at `b17ab01` (t7):** Delete Account, then the app force-stopped 4 s after the final
  confirm. 60 s later `users/{uid}` and the Auth user were gone. On relaunch the app showed the
  signed-in Home screen, logged "FCM token sent to the signed-in account" about 6 s later, and
  develop's `updateFcmToken` re-created `users/{uid}` with the email, name and one token while
  Auth still said user-not-found (M43 by M38's path). The orphan was deleted by hand.
- **Fix:**
  - Before the deletion request, a marker (uid, start time) is saved with `commit()` to
    `pending_account_deletion.xml`, excluded from backup and device transfer. If it can't be
    saved, the server is not asked.
  - While the marker names the signed-in account, no token is sent. Every send goes through
    `TokenRegistrationGuard`, which checks before each attempt, after each retry wait and again
    inside one lock.
  - A send already under way is not cancelled (cancelling a coroutine does not recall a request on
    the wire): a deletion waits up to 10 s for it, a sign-out up to 2 s.
  - At start-up, at sign-in and after a failed or cancelled deletion, `PendingDeletionPolicy`
    settles the marker with `reload()`:
    - "user not found": sign out on this device only and clear it;
    - the account still exists: stay blocked until 5 minutes after the deletion started, because
      the server may still be deleting (t9 still existed at relaunch and was gone about 20 s later); then clear
      it and register the token. This replaces the review's "clear the marker and allow";
    - any other answer, offline included: stay blocked. Checks repeat 5-60 s apart for about
      5.5 minutes, then again at the next start or sign-in.
  - `signOut()` blocks the account from its start, so a waking retry can't put the token back
    after `removeFcmToken` (L55, narrowed).
  - `AccountDeletion.run` owns the order: block, delete, sign out, end the block, and settle later
    on any error or cancellation. Every step is a required argument, and its tests fail if a step
    is dropped or moved.
- **Device results with the fix** (Samsung, DEV, develop `126e141`). t8-t10 ran on an incremental
  build of `cf251e2`'s logic from before the compiler workaround; t11 and the Alba checks marked
  "final" ran on the `f63f3e4` APK:
  - t8: killed 4 s after the final confirm, relaunched 60 s later. The app found the account gone
    and was on Login about 1 s after relaunch. No token was sent, `users/{uid}` stayed absent for
    the whole 120 s poll, and the marker was cleared.
  - t9: killed 4 s in, relaunched 5 s later while the server was still deleting. It logged
    "account EXISTS, sending stays blocked" at about +2, +7 and +18 s. The server removed
    `users/{uid}` and the Auth user between +15 and +18 s (reads 3 s apart can't order them), and
    the app's next check signed out at about +33 s. No token was sent; `users/{uid}` stayed
    absent to the end of the 120 s poll, about 85 s after Login.
  - t10: a normal deletion reached Login after 51 s; profile and Auth user absent at +0, +30 and
    +60 s; marker cleared.
  - t11 (final): killed 4 s after the final confirm, relaunched 65 s later. The app signed out
    to Login about 2 s after relaunch, sent no token, and `users/{uid}` was absent in all 40
    reads over 120 s; the marker was cleared.
  - t12 (final): a normal deletion reached Login after 51 s; profile and Auth user absent at +0,
    +30 and +60 s; marker cleared.
  - Sign-ups: t8-t11 each had one token from the first read that found the profile (+3 s) to
    +45 s. t7 (at `b17ab01`) and t12 (final) had none at +0 and +3 s (t12 an empty `fcmTokens` at
    +3 s) and one from +6 s to +45 s.
  - Alba: on the final build, 1 token after the reinstall, 0 after sign-out, 1 after signing in
    again and still 1 after 20 s, name kept (the same 1, 0, 1 on the earlier build).
  - Not run on a device: an offline relaunch (unit-tested only), the 5-minute "still exists"
    path, and Google sign-in.
- **Checks:** 185 unit tests pass (131 before; new: `TokenRegistrationGuardTest` 17,
  `RegisterTokenGuardedTest` 10, `PendingDeletionPolicyTest` 21, and 6 in `AccountDeletionTest`).
  The default-sleep test in `RetryWithDelaysTest` now measures the wait (low (b) of the
  `b17ab01` review). Removing the guard fails tests: 10 with `isBlocked` always false, 3 without the
  check at send time, 3 without the check after a retry wait, 6 without the block-first step, 4
  without settle-later, 2 with the block ended before the sign-out, and 5 without the 5-minute
  window. `assembleDevDebug` and `lintDevDebug` pass (lint 0 errors, 71 warnings, none new).
- **Compiler crash:** the first full build with the new files crashed Kotlin 2.0.21's IR
  lowering on `RetryWithDelays.kt`'s `sleep = { delay(it) }` default, unchanged since
  `960f648`; the three builds before it were incremental and hid it. The cause is unexplained;
  `sleep` is now nullable and the new code passes its sleeps explicitly.
- **Status changes:** M43 fixed in the app (residuals in its entry); L55 narrowed; M38's client
  part done (the backend check is still needed); H2's "loop that sign-out and deletion cannot
  cancel" no longer holds.

**Second review, 10 Dec 2026, of `b17ab01..e8ca60a`.** Three Opus reviewers, then a skeptic per
area, reviewed the M43 and L55 fix independently. They found no regression for users who never
delete their account. Four findings were confirmed. All are open and recorded below: M44 (another
device re-creates a deleted profile; existed before this branch) and L69, L70 and L71. They were
not fixed overnight: each is narrow, and the backend `updateFcmToken` existence check (M38) closes
all three re-creation variants (M44, L69, L71) at once. Checked and found fine:
- normal-user registration (`sendLock` is released before each retry wait);
- account A deleted, then B signing in (the block is keyed by uid);
- the wall-clock window and the backup exclusion;
- `onNewToken` caught up once a block clears;
- `RetryWithDelays` behaving as before;
- `commit()` making the marker durable before the request goes out;
- no start-up ANR (the commits on the main thread are tiny and the waits suspend);
- `CancellationException` rethrown everywhere.

Not covered by any test: `PushTokenManager`'s wiring, `checkAccountStillExists` and
`PendingDeletionPrefs` (M16).

**Full review refresh, 10 Dec 2026, at `39005f8`.** Branch `fix/signup-token-and-delete-account`.
Commits since `c6fa749`:
- `030ffa0` added the 9 Dec (evening) review; `1b49551` fixed sign-out for the next account (H9);
  `ec060d6` and `ef93e85` show "Competition not available", with offline and retry follow-ups
  (M10); `f03dd9f` shows heads-up banners on the high-importance `awards_alerts` channel (M37).
- This branch: `960f648` keeps a new account's push token, merges the profile write and adds
  in-app account deletion (M23, M12, H6); `b3f3171` fixes the profile write that develop's rules
  refused (M23, M12); `95e948a` stops token-registration retries holding a destroyed Activity (H2).
- `39005f8` fixes points from review D: only "user not found" counts as a deleted account (L63),
  the profile write uses server timestamps (L67), the registration log prints only when a token was
  sent, and `MainActivity`'s unused `Log` import and `TAG` are gone.

Four Opus reviewers each read every file in one area in full: A shell, push and notifications;
B competitions and the data layer; C ceremonies, home, create and join, paywall and billing; D
build, security, auth, profile, tests and the backend's `users` code. A-C reviewed `960f648` and D
`95e948a`; no reviewer read `39005f8`. The backend was read at develop `126e141` (deployed to DEV
only) and at `main` `3b54d27` (assumed to be what PROD runs); backend cites are develop unless
marked `main`. App cites are at `39005f8`: the reports' line numbers still match it except in
`MainActivity.kt`, `AuthRepository.kt` and `PushTokenManager.kt`, which were re-cited.

Checks: 131 unit tests pass at `39005f8` (126 at `960f648`, `b3f3171` and `95e948a`, plus 5 new).
`assembleDevDebug` and `lintDevDebug` passed at `b3f3171`, `95e948a` and `39005f8` (lint 0
errors, 71 warnings, none new). The orchestrator ran dev builds on a Samsung against DEV
(develop `126e141`), reading `users/{uid}` and Auth with the Admin SDK:
- Six email sign-ups (t1-t6), each read from +0 to +45 s: no account lost its push token. t1's
  was missing at +6 s and present from +10 s; t2-t6 had exactly one from the first read that
  found the document (+0 or +3 s). At `960f648` the client's profile write was refused twice
  (PERMISSION_DENIED); from `b3f3171` on it landed every time.
- Six in-app deletions: the dialog could not be dismissed, the app returned to Login, and the Auth
  user and `users/{uid}` were gone after 23-51 s, close to the function's 60 s default (H10).
- Sign-out removed the test account's token on DEV (1 to 0); signing back in registered one.
  Google sign-in was not run on a device.

Results:
- Fixed: H6 (in the app), H9, M10, M12 (in code), M37, L63 and L67; H3's deletion part and H4's
  Profile part. Still fixed: M4, M13, M17, M18, M19, L17.
- Partly fixed: C1 (competition detail only), C2, H2 (the Activity is no longer held), H3, M5, M7,
  M16, M23 (open on PROD), M24 (develop only), M27, L18, L20, L27.
- Worse or changed: C1 on the ceremony screen, H5 (`isRestoring` does not stick), M20, M28 (crash
  confirmed; now High), L15, L31, and corrections to M14, M26 and L36 (`L` is a valid code letter).
- New: H10, M38-M43, L55-L68.

**Release blockers:**
- **H7.** Billing 7.1.1 is past Play's update deadline (31 Aug 2026, extendable to 1 Nov 2026), so
  Play should refuse an update built with it (Area C).
- **H10.** The backend `deleteAccount` scans every competition in sequence against the 60 s default
  timeout. At PROD scale it will time out after deleting the user's own competitions and leave the
  account, so the deletion Play's policy requires cannot complete.
- **Backend to PROD.** M23, H3, M5 and M24 are fully fixed only once develop's backend ships to PROD
  (`scripts/deploy-backend.mjs`, which deploys the rules before the functions).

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
**Status (10 Dec 2026, `39005f8`):** still holds (A, B); worse on the ceremony screen than written
(C). `NavDisplay` still has no `entryDecorators`, and `lifecycle-viewmodel-navigation3` is not a
dependency. Competition detail is mitigated: a new id stops the old listeners and resets the state
(`CompetitionLoader.start`), so it no longer shows the previous competition's name, code or owner
actions, and `toggleInactive()` returns while `competition` is null. Still open: Leaderboard and
Category never reset (the second competition's leaderboard shows the first one's participants with
no spinner), and every listener runs on after its screen is left, also under a forced update. On the
ceremony screen the first ceremony's four listeners stay live for the Activity's life, not
"briefly": any category write that year re-emits its list into the second ceremony's screen, and
reopening the first adds a second set. Create still reopens on "Competition Created!"; Join still
relies on `resetState()`. See M40 and M42. Cites: `NavGraph.kt:90-98`,
`app/build.gradle.kts:90-92, 104-105`, `CompetitionLoader.kt:39-54`,
`CompetitionViewModel.kt:49-61, 161-174`, `LeaderboardViewModel.kt:49-54`,
`CategoryViewModel.kt:36-42`, `CeremonyDetailViewModel.kt:51-60, 102-144`,
`FirestoreDataSource.kt:117-132` (event filter `:127`), `CreateCompetitionViewModel.kt:21, 84`,
`CreateCompetitionScreen.kt:69-75`, `JoinCompetitionScreen.kt:33-35`, `MainActivity.kt:168-192`.

**Earlier status (9 Dec 2026):** still holds
- `app/build.gradle.kts:103-105` (Navigation 3 runtime/ui only), `app/src/main/java/com/aamsco/awardswithfriends/ui/navigation/NavGraph.kt:90-98`
  (cited as `:52-60` before the push-fix merge; those lines are now the push-route effect)
- *Added 9 Dec (evening).* More effects found in the full review: `initialize(newId)` never
  resets `_uiState`, and the previous id's collectors keep writing, so competition B's detail
  screen can show A's name, invite code and owner actions, `toggleInactive()` can pair B's id
  with A's status (`CompetitionViewModel.kt:143-156`), the leaderboard shows A's participants
  with no spinner, and ceremony B briefly shows ceremony A's categories and votes
  (`CeremonyDetailViewModel.kt:51-60, 75-144`). See also H9 and M27.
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
**Status (10 Dec 2026, `39005f8`):** partly fixed (B); changed, narrower in practice (C).
`CompetitionViewModel` now restarts the categories listener only when the ceremony key changes or
the old job has ended. Leaderboard still launches `loadCategories` on every competition emission
(each join adds a listener), and so does the unreachable `CategoryViewModel`. The Ceremonies fan-out
is still in the code, but at `126e141` every Cloud Function path that creates a ceremony sets
`categoryCount` and the `onCategoryWrite` trigger recounts it, so on DEV it fires only for legacy
docs and for ceremonies made with the web admin's manual form that have no categories yet (PROD not
checked). Cites: `CompetitionViewModel.kt:63-79`, `LeaderboardViewModel.kt:56-70` (`:65-67`),
`CategoryViewModel.kt:44-62` (`:53-58`), `CeremoniesViewModel.kt:79-85, 90-107`; backend
`admin.ts:1843-1849, 1964-1970, 2401-2407, 2638-2645, 3254-3256`, `import.ts:602-609`,
`triggers.ts:13, 61-92`, `web-admin/src/pages/Ceremonies.tsx:168-178`.

**Earlier status (9 Dec 2026):** still holds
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
**Status (10 Dec 2026, `39005f8`):** still holds. `backStack` and `requestedTab` are plain
`remember`; only `currentTab` is saveable, so a rotation keeps the tab but resets the stack to
`[Home]`. Route keys are not `NavKey`, the serialization plugin is not applied and the manifest has
no `configChanges`. Email, password and sign-up mode are still lost on rotation. Profile's two
delete confirmations are plain `remember`, which fails safe (H6). Cites: `NavGraph.kt:27, 30, 33`,
`Routes.kt:11-50`, `app/build.gradle.kts:10-17`, `AndroidManifest.xml:20-30`,
`EmailSignInScreen.kt:35-39`, `ProfileScreen.kt:34-36`.

**Earlier status (9 Dec 2026):** still holds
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
**Status (10 Dec 2026, `39005f8`):** partly fixed. The Activity leak is fixed. `960f648` had made it
worse (each recreation started a retry loop of up to four attempts in `activityScope`, which held
the destroyed Activity); `95e948a` removed `activityScope`, and registration now runs in
`PushTokenManager`'s process-wide scope. On the Samsung it ran on two launches and the test account
kept one token. Still open, as Area A wrote it: every recreation re-runs registration and
`scheduleNotificationPrompt()`, now as an unowned loop that sign-out and deletion cannot cancel
(L55; since `f63f3e4` they block it instead); sign-up and Google sign-in start two loops for one account (harmless, `arrayUnion`); each
call sets `isAutoInitEnabled = true`; "Shown once per launch/sign-in" still means once per Activity
instance. No longer applies: the unused `authStateFlow` point (`ProfileViewModel.kt:47` uses it).
Cites: `MainActivity.kt:101-114, 241-248, 296-305`, `PushTokenManager.kt:34, 45-70, 123`.

**Earlier status (9 Dec 2026, evening):** still partly fixed. The push-fix merge did **not** fix the
"What remains" part: `registerFcmToken()` (`MainActivity.kt:301-312`) now calls
`PushTokenManager.registerCurrentToken()`, but it still runs in the never-cancelled
`activityScope` (`:75`) and still re-runs, with `scheduleNotificationPrompt()`, on every
recreation (`:111-113`). Each recreation now also sets `isAutoInitEnabled = true`
(`PushTokenManager.kt:35`), and on the fix-branch backend each `updateFcmToken` also runs a
`users` array-contains query. Line numbers below predate the merge.

**Earlier status (9 Dec 2026):** partly fixed — the auth listener is now a field and is removed in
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
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed on PROD (`54ccd9b`, deployed 10 Dec).
`removeFcmToken` exists (`users.ts:216-248`) and the client awaits it with a 5 s timeout
(`PushTokenManager.kt:177-193`; caller `AuthRepository.kt:121-133`). Dead tokens are pruned on send
(`notifications.ts:93, 110, 198-235`). Residuals: M21 (offline sign-out) and L55. Areas A, B, D.

**Earlier status (10 Dec 2026, `39005f8`):** partly fixed. The client is complete. develop now has
`removeFcmToken` and prunes stale tokens on send, so the comments "the backend then drops it" are
true there; on DEV a sign-out took the test account from one token to none. PROD (`main`) has
neither, so every PROD sign-out falls back to `deleteToken()`. The deletion part is fixed: the
server deletes `users/{uid}` with its tokens, so the client rightly neither removes nor retires the
token first. Still open: shipping develop to PROD, the offline case (M21), registration racing
sign-out (L55, narrowed in `f63f3e4`) and re-creation after deletion (M38, client part done in
`f63f3e4`). Cites: `AuthRepository.kt:115-125`
(`:120-121`), `PushTokenManager.kt:90-116` (`:109-110`), `AccountDeletion.kt:9-13, 45`; develop
`users.ts:187-218, 347-353`, `notifications.ts:93, 110, 198-235`; main `notifications.ts:143`.

**Earlier status (9 Dec 2026, evening):** partly fixed. The client is done: `AuthRepository.signOut()`
removes the token while still signed in, then signs out, then retires the token with
`deleteToken()` if removal failed (`AuthRepository.kt:110-120`; `PushTokenManager.kt:53-79`;
`CloudFunctionsDataSource.kt:104-112`). The backend callable is not on `develop` or `main`;
it exists only on the local branches `fix/push-notifications` (`users.ts:197-228`, sound: it
requires auth, validates the token and removes it from the caller's own document) and
`fix/users-read-private`. Against `develop` every sign-out fails the callable after up to 5 s
and falls back to `deleteToken()`, which stops delivery when online. `develop` never prunes
dead tokens (`getInvalidTokens`, `notifications.ts:143`, is never called), so the comments
"the backend then drops it" (`AuthRepository.kt:115-116`, `PushTokenManager.kt:72-73`) are true
only with the fix-branch backend. Still open: the offline case (M21), deploying the backend
(M24), and `deleteAccount` (unreachable, H6).

**Earlier status (9 Dec 2026):** still holds (backend still has no `removeFcmToken` / `arrayRemove`)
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
**Status (10 Dec 2026, `39005f8`):** partly fixed. The Profile part is fixed: `ProfileViewModel`
follows `authStateFlow` (H9). The rest still holds: the Home, Ceremonies, Create, Join, Paywall and
CeremonyDetail ViewModels survive sign-out unchanged, and the billing flag stays device-level. M42
is a concrete cross-account symptom. Cites: `ProfileViewModel.kt:39-52`, `HomeViewModel.kt:48-53`,
`CeremoniesViewModel.kt:35-38`, `CeremonyDetailViewModel.kt:51-60`, `BillingRepository.kt:23-24`.

**Earlier status (9 Dec 2026):** still holds
- `BillingRepository.kt:23-24`, `AppUpdateRepository.kt`, `HomeViewModel`, `ProfileViewModel.kt:32-39`
- **What**: besides C1, `ProfileViewModel` snapshots `auth.currentUser` in `init` and never
  updates; `BillingRepository.hasCompetitionsAccess` is device-level (acceptable) but
  ViewModel-held competition lists, votes and leaderboard caches are user-level and are not
  cleared when `AppNavGraph` swaps to `LoginDestination` (`NavGraph.kt:39-42`).
- **Fix**: once C1 is done, screen ViewModels die with their entries. For anything that is
  genuinely app-scoped, observe `authStateFlow` and reset on `null`.

#### H5. Purchase flow can get stuck in a disabled "purchasing" state, and restore reports failure before it has run
**Status (10 Dec 2026, `39005f8`):** changed; the 9 Dec (evening) status is wrong about
`isRestoring`. `isPurchasing` sticks on every non-OK Play result and on PENDING, which disables both
buttons, Restore included, and the Activity-scoped ViewModel keeps the stuck spinner across visits.
`isRestoring` does **not** stick: `restorePurchases()` returns the flag from before its query, so
`restore()` clears it at once and shows "No previous purchases found"; if the query then finds the
purchase, the paywall closes. A disconnected client or a missing product still returns `false`
silently, and `clearError()` is never called. Cites:
`PaywallViewModel.kt:48-54, 57-72, 74-91, 93-95`, `PaywallScreen.kt:30-34, 137, 160`,
`BillingRepository.kt:37-49, 155-173, 177-187, 206-210`.

**Earlier status (9 Dec 2026, evening):** still holds, and is wider than written. `isPurchasing` and
`isRestoring` are never cleared once a flow launches; the button sticks on every non-OK result
and on PENDING (`BillingRepository.kt:44-48, 157`), and Restore is disabled while it sticks
(`PaywallScreen.kt:160`). A disconnected client or missing product returns `false` with no
message (`:177-187`), and nothing calls `clearError()`. Citations: `PaywallViewModel.kt:48-91`,
`BillingRepository.kt:37-49, 155-173, 175-210`. See also M35.

**Earlier status (9 Dec 2026):** still holds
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
**Status (10 Dec 2026, `39005f8`):** fixed in the app. Profile has "Delete Account" behind two
confirmations. The final dialog shows "Deleting your account…" with a spinner and cannot be
dismissed. The `deleteAccount` callable deletes the Auth user (the app no longer calls
`FirebaseUser.delete()`, so no recent sign-in is needed), then the app signs out to Login. A double
tap is ignored, and sign-out and deletion block each other. Since `39005f8` only "user not found"
counts as a finished deletion (L63). On the Samsung against DEV, six deletions removed both the Auth
user and `users/{uid}`, in about 45, 25, 28, 25, 23 and 45-51 s, and nothing re-created them. Open
on the backend and around it: the full scan against the 60 s timeout (H10), success when
`auth.deleteUser` fails (L65), re-creation by `updateFcmToken` (M38), an interrupted deletion (M43,
fixed in the app in `f63f3e4`),
and `notificationLogs` retention and the missing web deletion route (L64). Cites:
`ProfileScreen.kt:34-36, 209-233, 281-347`, `ProfileViewModel.kt:36-37, 58-62, 69-93`,
`AccountDeletion.kt:26-46, 48-57`, `AuthRepository.kt:133-161`, `SignOutState.kt:30-47`,
`NavGraph.kt:33`; develop `users.ts:230-369`.

**Earlier status (9 Dec 2026):** still holds
- `ProfileScreen.kt` (no entry point), `AuthRepository.kt:112-115`
- **What**: Play's User Data policy requires apps that offer account creation to offer in-app
  account deletion. `deleteAccount()` exists but is not reachable from the UI. When it is
  wired up, note that `auth.currentUser?.delete()` after the callable will throw
  `FirebaseAuthRecentLoginRequiredException` for older sessions, and will fail if the function
  already deleted the Auth user.
- **Fix**: add a "Delete account" action with confirmation on the Profile screen; let the Cloud
  Function delete the Auth user (admin SDK) and just `signOut()` locally; handle re-auth.

#### H7. Play Billing Library 7.1.1 is below the version Play will accept for updates
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed in `d7fe528`. It held at `c4958cb`, whose bundle declared
Billing 7.1.1, and blocked the release there. `d7fe528` uses Play Billing 8.3.0, the plain `billing`
artifact (`libs.versions.toml:20, 74-75`, `app/build.gradle.kts:129`), because billing-ktx 8.3
depends on kotlin-stdlib 2.2, which Kotlin 2.0.21 cannot read. The prodRelease bundle declares
`com.google.android.play.billingclient.version = 8.3.0`; version 8 is supported until 31 Aug 2027.
`queryProductDetailsAsync` now reads `QueryProductDetailsResult` and logs each unfetched product with
its status. The entitlement and acknowledgement rules moved, unchanged, into `BillingEntitlement.kt`
with 15 tests. An Opus review of the commit found the behaviour unchanged (bytecode compared), that
`setProductDetails` still fills the default offer token, and that no keep rule is needed (the AAR
ships its own). Areas C and D. The device results and the purchase check still to do are in M46.
Play Console confirms the need (10 Dec): Policy status lists "App must use Google Play Billing Library
version 8.0.0 or later", enforced 31 Aug 2026, under "App updates with these issues will be
rejected". The unsent 17 (1.2.0) would have been rejected; 19 (1.5.0) replaces it.

**Earlier status (10 Dec 2026, `39005f8`):** still holds, and now blocks releases. `billing = "7.1.1"`.
Google's deprecation FAQ (read 10 Dec 2026) gives version 7 an update deadline of 31 Aug 2026,
extendable to 1 Nov 2026. Both have passed, so Play should refuse updates built with 7.1.1. Version
8 is supported until 31 Aug 2027, and version 9 exists. Cites: `gradle/libs.versions.toml:20`.

**Earlier status (9 Dec 2026):** still holds
- `gradle/libs.versions.toml:20` (`billing = "7.1.1"`)
- **What**: Google requires new app updates to target Billing Library 7+ from Aug 2025 and
  8+ from Aug 2026 (with the usual extension window). Staying on 7.1.1 will block releases.
- **Fix**: bump to 8.x; `PendingPurchasesParams` usage already matches the 7+/8+ API so the
  migration is small. Re-test `queryProductDetailsAsync` (returns a `QueryProductDetailsResult`
  in 8.x).

#### H8. Purchase entitlement is decided entirely client-side
**Status (10 Dec 2026, `39005f8`):** still holds. At `126e141`, `createCompetition`,
`joinCompetition`, `castVote` and `castCeremonyVote` have no entitlement check (DEV). On the client
`canVote` is computed but never read (the sheet gates on `openCompetitionCount`); no purchase token
is sent anywhere, and there is no `setObfuscatedAccountId`. Cites:
`CeremonyDetailViewModel.kt:62-73`, `CeremonyDetailScreen.kt:75`, `BillingRepository.kt:196-198`;
backend `competitions.ts:24-151, 157-296`, `voting.ts:23-157, 162-253`.

**Earlier status (9 Dec 2026):** still holds (no payment check found in `functions/src/competitions.ts`
or `ceremonyVotes.ts`)
- `BillingRepository.kt:124-173`, `HomeViewModel.kt:138-141`, `CeremonyDetailViewModel.kt:62-73`
- **What**: `hasCompetitionsAccess` comes from the local Play query and is never verified by
  the backend; purchase tokens are not sent anywhere. A patched APK can set the flag and the
  Cloud Functions (`createCompetition`, `joinCompetition`, `castCeremonyVote`) have no way to
  know the user has not paid. Whether that matters depends on whether the functions enforce
  payment themselves (they do not appear to), so today the paywall is cosmetic.
- **Fix**: send `purchaseToken` to a callable that verifies it with the Play Developer API
  and writes an entitlement onto the user document; have the functions check that entitlement.


#### H9. After one sign-out, the next account in the same process cannot sign out
**Status (10 Dec 2026, `39005f8`):** fixed (unchanged). Account deletion reuses `SignOutState` as a
second instance, and each action is ignored while the other runs. Cites:
`ProfileViewModel.kt:34-37, 46-62, 69-70, 83-84`, `ProfileScreen.kt:193, 214`.

**Earlier status (9 Dec 2026, late evening):** fixed in feature/notification-prompt. The flag now lives in
`ui/profile/SignOutState.kt`, which clears it in a `finally` (success, exception, timeout or
cancellation), ignores a second tap while a sign-out runs, and clears it again whenever auth
reports signed out. `ProfileViewModel` follows `authRepository.authStateFlow`, so the
Activity-scoped ViewModel also shows the next account's user instead of the snapshot taken in
`init` (the Profile part of H4). The confirmation dialog stays open with "Signing out…" and a
spinner, and cannot be dismissed, until `signOut()` returns (`ProfileScreen.kt`). 9 JVM tests in
`SignOutStateTest` cover sign out → sign in as another account → sign out again, an exception, a
timeout, cancellation, a double tap and a sign-out that never finishes; removing the `finally`
reset makes 8 of them fail. Not yet run on a device (sign-out needs the user's password).
C1 remains the proper fix.

**Earlier status (9 Dec 2026, evening):** new. Predates the push-fix merge; the merge makes it worse.
- `ProfileViewModel.kt:38-47`, `ProfileScreen.kt:207-226`, `PushTokenManager.kt:53-69`
- **What**: `signOut()` sets `isSigningOut = true` and resets it only on an exception.
  `ProfileViewModel` is Activity-scoped (C1), so it survives sign-out and the next sign-in.
  For the next account the confirm button is `enabled = !uiState.isSigningOut` (`:218`), so it
  stays disabled with a spinner until the process dies. (Read from the code; not run.) Since the
  merge, `signOut()` also waits on the network for up to 5 s (`removeFcmToken`, and on `develop`
  always the full timeout because the callable does not exist, H3). The dialog closes before
  the call (`ProfileScreen.kt:215-216`), so no progress is shown and the app stays usable as
  the old user during the wait.
- **Fix**: reset `isSigningOut` in a `finally`; keep the dialog open, or show a blocking progress
  state, until `signOut()` returns. The proper fix is C1; until then reset Profile state from
  `authStateFlow` (H4).

#### H10. Account deletion runs one long scan on the backend and will time out at PROD scale
**PROD test (10 Dec 2026, live 1.5.0 from Play):** passed. The user created a throwaway email account on an
Android phone, created a competition that a second account joined, and made a ceremony pick. Before deletion,
PROD had the Auth account, `users/{uid}` with 1 push token, the competition with 2 participants and its
`inviteCodes` doc, and 1 `ceremonyVotes` doc. After Profile → Delete Account, all of it was gone: no Auth
account, no `users/{uid}`, the competition, both participants and the invite code deleted, no participant
records, votes or ceremony votes left. The function logged each step with no errors and took about 1.6 s
(3.8 s including a cold start). Not covered: removing the user from a competition someone else owns.

**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** partly fixed. The release-blocking part is fixed on PROD.
`deleteAccount` at `54ccd9b` (`users.ts:369-477`) no longer scans the collection: three indexed
lookups (`:401-404`, `:409-412`, `:429-432`), 10 at a time, idempotent and resumable, with an index
pre-check that refuses before deleting anything (`:386-398`) and `timeoutSeconds: 120` (`:372`). The
`odUserId` indexes it needs are READY on PROD (`gcloud firestore indexes`, read on 10 Dec). Still open
on the client:
- `CloudFunctionsDataSource.kt:114-119` sets no timeout, so the client gives up at 70 s, before the
  server's 120 s.
- `ProfileViewModel.kt:88-91, 133-134` shows "Check your connection" for every failure,
  `DEADLINE_EXCEEDED` included, and drops the server's own messages ("Nothing was deleted…").
- `PendingDeletionResolver.kt:40-46` still says 60 s (a stale comment; the 5-minute window covers
  120 s).

No deletion has been run against PROD yet. Areas B and D.

**Earlier status (10 Dec 2026, `39005f8`):** new. Area D, with the orchestrator's device timings. Severity:
High. D rated it Medium, or High if PROD has many competitions; on DEV, with only 55 competitions,
one deletion already took 45-51 s, and a deletion that cannot finish blocks the account deletion
Play's policy requires.
- develop `users.ts:230-232` (no `timeoutSeconds`, so the 60 s default; no `setGlobalOptions` in
  `functions/src`), `:241-287` (owned competitions deleted first, one awaited delete per document),
  `:290-335` (then one read per competition in the whole collection, plus a read of all votes for
  each joined one), `:337-363` (profile and Auth user last); main `users.ts:111-240` (same order).
- `CloudFunctionsDataSource.kt:114-119` (no client timeout; firebase-functions 21.1.1's default is
  70 s, confirmed), `ProfileViewModel.kt:90, 133-134`.
- **What**: the six deletions on DEV took 23-51 s. D extrapolated from 25-45 s that the 60 s limit
  is reached at roughly 75-130 competitions in the whole collection (inferred); the later 45-51 s
  run is slower than that range assumed. A timeout leaves the user's own competitions already
  deleted for everyone in them, while the profile, the Auth user and the session are untouched,
  and the client reports "Check your connection". A retry re-runs the whole scan, so once the
  collection is large enough deletion can never complete. A kill between a participant delete and
  its count decrement (`:311-318`) leaves `participantCount` one too high. If the server timeout is
  raised above 70 s without the client's, the client reports failure while the server finishes
  (M43).
- **Fix**: find the user's participations with a collection-group query on `participants`
  (`odUserId`) and delete with `BulkWriter`. Better, make the callable short: it marks the deletion
  and deletes the Auth user, and an `auth.user().onDelete` trigger (long timeout, retried) does the
  cleanup. Set `timeoutSeconds` explicitly, pass a matching `HttpsCallableOptions` timeout in
  `deleteAccount()`, and map `DEADLINE_EXCEEDED` to its own message.

#### H11. Play's Data safety answers may not match what the app collects, and there is no web deletion URL
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** new. Area D. Severity: High (Play policy). The fix is in Play Console and
on the website, not in the app. Confirmed: the public Play listing's Data safety section (read
10 Dec) says "No data collected" and "No data shared with third parties". In Play Console (App
content, Actioned, read 10 Dec) the declaration says "App doesn't collect or share data" and "Data
isn't encrypted", last edited 8 Feb 2026. Nothing is listed under Need attention. The release
session did not change it. 19 (1.5.0) went to review on 10 Dec with the form as it is.
Drafts (10 Dec): the form's answers are in `docs/play-data-safety.md`. They were entered in Play Console and saved
on 10 Dec, with the user's OK. Publishing overview lists "Data safety: Complete Data safety questionnaire" under
"Changes not yet submitted for review". The user OK'd sending it, and it was sent on 10 Dec: it is now under
"Changes in review" (Play's confirmation: reviews are typically completed within 7 days). The public listing says
"No data collected" until it is approved.
A deletion page, `landing-page/delete-account.html`, is on `feature/account-deletion-page` (`ab9413e`)
in the web repo, deployed on 10 Dec to `https://awardswithfriends-landing.web.app/delete-account.html` (Firebase
Hosting target `landing`). Merged into the web repo's `develop` on 10 Dec (fast-forward to `7213804`) and pushed.
`awardswithfriends.com` is no longer registered, so mail to `support@awardswithfriends.com` can't be
delivered. The user chose to stay on the Firebase address: the deletion page, homepage and privacy
policy all give the Play listing's contact address, `techsupport@aamscoapps.com` (`7213804`, deployed 10 Dec).
- `AuthRepository.kt:100-112, 218-235`, `UserProfileFields.kt:44-47`, `PushTokenManager.kt:68-69`,
  `CloudFunctionsDataSource.kt:12-102`; `landing-page/privacy.html:141`; L64.
- **What**: the app sends the following off the device, to Firebase acting for the developer:
  - email, name, Google photo URL and Firebase uid;
  - the password, to Firebase Auth only;
  - the FCM token (`users/{uid}.fcmTokens`);
  - competitions, joins and picks;
  - what Firebase's SDKs collect automatically (IP address, user agent, installation ID).

  The developer's own privacy policy lists name, email, profile picture and device identifiers.
  Play's User Data policy treats an inaccurate Data safety form as a violation. 1.5.0 adds in-app
  account deletion, so review will read the Data deletion answers. They need a web URL where users
  can ask for deletion without the app, and there is no such page: `privacy.html:141` still says
  "Delete your account by contacting support".
- **Fix**: before or with this submission, update the Data safety form:
  - personal info: email, name, user IDs;
  - device or other IDs: the FCM token;
  - app activity and user content: competitions and picks;
  - for each, its purposes, that it is encrypted in transit, and that deletion is available.

  Publish a deletion-request page and enter its URL. Update the privacy policy's "Your Rights" to
  describe in-app deletion and any data that is kept (L64).

#### H12. Google sign-in failed in every Play build: Play's signing key was not registered in Firebase
**Status (10 Dec 2026, after 1.5.0 went live):** fixed the same day, in Firebase only; no app change. Found by the
user on the live 1.5.0 from Play: "Continue with Google" showed "During begin sign in, failure response from one
tap: 10: [28444] Developer console is not set up correctly" (`DEVELOPER_ERROR`). Severity: High (one of the two
sign-in methods did not work for anyone installing from Play). Email sign-in was not affected.
- `AuthRepository.kt:67-69, 243-248` (`GetGoogleIdOption` with `default_web_client_id`); PROD Firebase Android app
  `1:248518151572:android:52cdd4c92546bb02c25381`.
- **What**: Google checks the app's package name and signing certificate against the Android OAuth clients in the
  Firebase project. The Play install is signed by Play's app-signing key (SHA-1 `BD:F8:3C:D8:…:76:A8`, read from
  the installed APK). PROD Firebase had only two SHA-1s: `08:2F:…:36:10` (the debug key on the build Mac) and
  `5D:ED:…:76:19` (not matched to any key found). The upload key (`CC:84:BE:94:…:46:5A`) was missing too. Google
  sign-in therefore worked in Android Studio builds but not from Play. 1.1.2 (`ec7e8f7`) uses the same sign-in
  code and Play's app-signing key does not change between releases, so it has most likely failed on Play since
  launch.
- **Fix (done 10 Dec, with the user's OK)**: added the app-signing and upload SHA-1s to the PROD Firebase Android
  app (`firebase apps:android:sha:create`). Firebase created an Android OAuth client for each; the config served
  by `firebase apps:android:sdkconfig` lists all four. The user then signed in with Google on the Play build. The
  repo's `app/src/prod/google-services.json` does not need these clients (the app only reads the web client ID),
  so it was not changed.
- **Prevent**: when the upload key is reset (L77), register the new upload key's SHA-1 in PROD Firebase too. Play's
  app-signing SHA-1 is in Play Console, Test and release → App integrity.

### Medium

#### M1. Hard-coded Play Store URL duplicated and share copy inconsistent
**Status (10 Dec 2026, `39005f8`):** still holds. Still four different share texts (Area C's two,
Create and the invite sheet, have no store link), and the store URL appears in five places. The URL
built from `packageName` is still wrong for `.dev`. Cites: `CompetitionDetailScreen.kt:88, 260`,
`CreateCompetitionScreen.kt:220`, `InviteBottomSheet.kt:33`, `AppUpdateBanner.kt:69`,
`AppUpdateRepository.kt:74`, `AppVersionGateRepository.kt:104-105`.

**Earlier status (9 Dec 2026, after the merge):** still holds. The duplicated URLs and share copy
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
**Status (10 Dec 2026, `39005f8`):** still holds; the scraper is unchanged. Also, the banner's
"Update" calls `context.startActivity` without catching `ActivityNotFoundException` (the gate's
`openStore` does). Cites: `AppUpdateRepository.kt:30-81`, `AppUpdateBanner.kt:31-33, 66-71`,
`HomeScreen.kt:130`, `CeremoniesScreen.kt:75`, `HomeViewModel.kt:38`, `CeremoniesViewModel.kt:29`,
`AppUpdateGate.kt:194-201`.

**Earlier status (9 Dec 2026, after the merge):** still holds. The scraper is unchanged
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
**Status (10 Dec 2026, `39005f8`):** still holds. `currentUserId` still throws and is still
evaluated outside `.catch`: `competitionsFlow()` and `myVotesFlow()` are called inside `launch`
before the operator chain, and `isOwner()` runs inside `remember`. The `IllegalStateException` is
not a `CancellationException`, so inside `viewModelScope.launch` it crashes the app. Cites:
`CompetitionRepository.kt:20-21, 25-27, 65-67, 83-85`, `HomeViewModel.kt:57`,
`CeremonyDetailViewModel.kt:77`, `CompetitionViewModel.kt:119, 134-138`, `CategoryViewModel.kt:91`,
`CompetitionDetailScreen.kt:45-47`.

**Earlier status (9 Dec 2026):** still holds
- `CompetitionRepository.kt:19-20, 24-26, 60-62, 78-80`; callers `HomeViewModel.kt:57`,
  `CeremonyDetailViewModel.kt:77`, `CompetitionDetailScreen.kt:44-46` (`isOwner()` inside `remember`)
- **What**: `competitionsFlow()` evaluates `currentUserId` eagerly when called, before the
  `.catch` operator is attached, so a token revocation or sign-out racing with ViewModel
  creation/recomposition throws `IllegalStateException` on the main thread and crashes.
  `CeremonyRepository` handles the same case by returning `""` — inconsistent.
- **Fix**: resolve the uid inside `flow { }`/`flatMapLatest` from `authStateFlow`, and return
  `emptyFlow()`/`false` when signed out.

#### M4. Notification permission overlay nags on every resume and lets touches through its scrim
**Status (10 Dec 2026, `39005f8`):** fixed (unchanged). The sheet is modal, every dismissal goes
through `onDismissRequest` or `finish`, and `onResume` only hides it. Cites:
`NotificationPermissionSheet.kt:81-117`, `MainActivity.kt:225-233`.

**Earlier status (9 Dec 2026):** fixed in feature/notification-prompt.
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
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed on PROD. The backend now sends the route data:
`new_ceremony` (`admin.ts:3359-3365`; `ceremonyYear` only when the ceremony doc's `year` is a string)
and `voting_locked` (`admin.ts:3503-3509`, always). `player_joined` sends `competitionId`
(`competitions.ts:489-492`). The client side is complete (`PushRoute.kt:23-31`,
`MainActivity.kt:127-129, 218-223`, `NavGraph.kt:50-81`). Residuals: M22, L23, L24, L25, L51.
Area A.

**Earlier status (10 Dec 2026, `39005f8`):** partly fixed; the client is complete. develop now sends
`ceremonyYear` and `event` for `new_ceremony` (only when the ceremony doc has a string `year`) and
for `voting_locked`, so ceremony taps should open the ceremony on DEV (read, not run). PROD sends
neither, so every PROD ceremony tap still pops to the Ceremonies tab. Remaining: deploying develop
to PROD, plus M22, L23, L24, L25 and L51. Cites: `AWFFirebaseMessagingService.kt:44-51`,
`PushRoute.kt:23-31`, `MainActivity.kt:125-129, 218-223`, `NavGraph.kt:50-81`; develop
`admin.ts:3360-3364, 3504-3508`; main `admin.ts:2909-2912, 3051-3054`.

**Earlier status (9 Dec 2026, evening):** partly fixed by the push-fix merge. The service copies the data
map into the extras (`AWFFirebaseMessagingService.kt:43-50`), `PushRoute.fromExtras` parses them
(`PushRoute.kt:23-31`), `MainActivity` reads the launch intent on a fresh start and handles
`onNewIntent` (`MainActivity.kt:85, 132-134, 223-228`), and the graph navigates
(`NavGraph.kt:50-81`). `player_joined` carries `competitionId`, so competition taps work. On
`develop`, `new_ceremony` and `voting_locked` send no `ceremonyYear` or `event` (they are added
only on the backend's `fix/push-notifications`), so every ceremony tap opens only the Ceremonies
tab and pops the back stack. Remaining issues: M22, L23, L24, L25, L51.

**Earlier status (9 Dec 2026):** still holds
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
**Status (10 Dec 2026, `39005f8`):** still holds. The id is only trimmed, is interpolated at `:70`,
and the page loads under the web app's origin; the WebView is never destroyed. Cites:
`TrailerPlayerActivity.kt:36, 57-77, 84-145, 132-138`.

**Earlier status (9 Dec 2026):** still holds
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
**Status (10 Dec 2026, `39005f8`):** partly fixed (unchanged). This branch adds only `Log.w` and
`Log.d` calls with no token values. The chatty logs remain (about 25 calls in `BillingRepository`,
per-ceremony logs in `CeremoniesViewModel`), and there is still no `-assumenosideeffects` rule.
Cites: `BillingRepository.kt:38-201`, `CeremoniesViewModel.kt:62, 70, 81, 83, 94, 99`,
`AuthRepository.kt:180, 221`, `ProfileViewModel.kt:89`, `PushTokenManager.kt:52, 67`,
`proguard-rules.pro:1-28`.

**Earlier status (9 Dec 2026, evening):** partly fixed. No token value is logged any more
(`MainActivity.kt:307`, `AWFFirebaseMessagingService.kt:28`, `PushTokenManager.kt:61, 66, 77`).
The chatty logs remain: about 25 calls in `BillingRepository.kt` (`:38-207`),
`CeremoniesViewModel.kt:68-71, 81, 83, 94, 99`, and no `-assumenosideeffects` rule.

**Earlier status (9 Dec 2026):** still holds (the FCM-token log moved to `MainActivity.kt:284`)
- `MainActivity.kt:284` (logs the FCM token), `BillingRepository.kt` (purchase/product details),
  `CeremoniesViewModel.kt:68-71, 81-83, 99` (per-ceremony dumps on every emission),
  `proguard-rules.pro` (no log stripping).
- **Fix**: guard with `BuildConfig.DEBUG` or add
  `-assumenosideeffects class android.util.Log { public static *** d(...); public static *** v(...); }`
  to `proguard-rules.pro`; never log tokens.

#### M8. Over-broad keep rules and backup of auth state
**Status (10 Dec 2026, `39005f8`):** still holds. Cites: `AndroidManifest.xml:10-12`,
`backup_rules.xml:9`, `data_extraction_rules.xml:9, 12`, `proguard-rules.pro:14-15`.

**Earlier status (9 Dec 2026):** still holds for the keep rules and for Firebase Auth's prefs. The new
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
**Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** still holds. The branch adds Robolectric 4.18.1 and androidx.test core
1.7.0 (`libs.versions.toml:9-10, 88-89`) and takes the Compose test library from the same old
BOM (`app/build.gradle.kts:142-145`), so the BOM point above now covers unit tests too. `kotlinOptions` is unchanged
(`app/build.gradle.kts:77-79`), and the Firebase `-ktx` block has moved to `:117-121`.

**Status (10 Dec 2026, `39005f8`):** still holds. Cites: `libs.versions.toml:3, 12, 15, 17, 19`,
`app/build.gradle.kts:77-79, 113-117`.

**Earlier status (9 Dec 2026):** still holds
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
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** partly fixed (was fixed). A server-confirmed missing
document shows "Competition not available" (`CompetitionLoader.kt:57-64`). A Firestore listener
error never reaches `onError` on a device, because Firestore delivers it as a
`CancellationException` and the loader rethrows it (M45). Not hit on PROD today: any signed-in user
can read a competition. Area B.

**Earlier status (10 Dec 2026, `39005f8`):** fixed. A server-confirmed missing document, or an error before
any data, sets `isUnavailable`; a cache-only miss keeps waiting; the screen shows "Competition not
available" with Back; a same-id `initialize()` after the listener ended listens again. 13 JVM tests
in `CompetitionLoaderTest`. The spinner's remaining wait on the categories query is M29. Cites:
`FirestoreDataSource.kt:91-96`, `CompetitionLoader.kt:35-36, 57-71`,
`CompetitionViewModel.kt:49-61`, `CompetitionDetailScreen.kt:109-117, 509-537`,
`CompetitionLoaderTest.kt:52-212`.

**Earlier status (9 Dec 2026, night):** fixed in feature/notification-prompt, with two follow-up fixes
from the independent review of ec060d6.
- **ec060d6** (found in the push-tap tests: a `player_joined` tap with an unknown competition id
  spun forever): the screen shows "Competition not available" with a Back button
  (`CompetitionDetailScreen.kt` `CompetitionUnavailable`), and `initialize()` with a new id
  resets the state.
- **Follow-up, offline:** ec060d6 treated any missing document as gone, but offline with nothing
  cached Firestore reports a missing document *from the cache*, which falsely said "not
  available". The detail screen now listens through `competitionSnapshotFlow`
  (`FirestoreDataSource.kt`, `MetadataChanges.INCLUDE`, carrying `metadata.isFromCache` in
  `CompetitionSnapshot`), and only a missing document *from the server* sets `isUnavailable`; a
  cache miss keeps the spinner until the server answers. `competitionFlow` and its other callers
  (Leaderboard, Category) are unchanged.
- **Follow-up, retry:** after a listener error, `initialize()` with the same id returned early and
  never listened again. It now returns early only while the listener is still running
  (`CompetitionLoader.isListeningTo`).
- The listening logic moved into `CompetitionLoader.kt`, with 13 unit tests
  (`CompetitionLoaderTest`): server miss, cache-only miss, cache miss then server answer, error
  before and after data, same id while listening and after an error, switching ids, and a late
  update from the old listener being ignored.
- Switching competitions now also cancels the previous categories and votes listeners, and the
  categories listener restarts only when the ceremony changes, not on every competition update
  (this screen's part of C1 and M29; the unused listeners themselves remain, M29).
- Screen: the copy is "It may have been deleted." (any signed-in user can read a competition, so
  "not a member" could not happen); Invite Friends is hidden; no error snackbar over it.
- Checked on an API 36 emulator from killed, background and foreground taps, and offline.

**Earlier status (9 Dec 2026):** still holds
- `CompetitionDetailScreen.kt:107-117`, `CompetitionViewModel.kt:43-61`
- **What**: `uiState.isLoading || competition == null` renders a spinner; if the document no
  longer exists (owner deleted it) or the read is denied, `competition` stays null and
  `isLoading` is never set to false because that only happens inside the categories collector.
- **Fix**: distinguish "loading" from "not found" (set `isLoading=false` on the first emission,
  show an empty/error state with a back action).

#### M11. Over-fetching patterns
**Status (10 Dec 2026, `39005f8`):** still holds. The four patterns are unchanged, and
`CeremonyDetailViewModel` still runs the full competitions flow to count. Cites:
`FirestoreDataSource.kt:49-77, 117-137, 163-171`, `CeremonyDetailViewModel.kt:75-100`.

**Earlier status (9 Dec 2026):** still holds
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
**Status (10 Dec 2026, `39005f8`):** fixed in code. The profile write reads from the server
(`Source.SERVER`), then makes one `set(..., SetOptions.merge())` with no precondition.
`UserProfileFields` fills only fields that are missing, blank or not a string, never writes null or
`fcmTokens`, and puts the photo in `photoUrl`; 14 unit tests cover the field choice. The Google
sign-in path (an edited name surviving a later Google sign-in) was not run on a device. Residual
(inferred): if the backend creates the document between the read and the write, the merge rewrites
`uid`, `email`, `displayName` and `createdAt` with the client's values. Since `39005f8` `createdAt`
is a server timestamp, so it moves by about a second rather than by the device clock (L67). A write
that misses the 10 s wait lands later with fields chosen from the old read, and a stored null photo
is refilled by Google sign-in. Cites: `AuthRepository.kt:185-223` (`:202, 214-217`),
`UserProfileFields.kt:29-49`; develop `firestore.rules:37-61`.

**Earlier status (9 Dec 2026):** still holds
- `AuthRepository.kt:119-143`
- **What**: every Google sign-in copies Google's `displayName`/`photoURL` over the Firestore
  user document, clobbering any name edited elsewhere (web/iOS). The get-then-set/update pair is
  racy and costs two round trips.
- **Fix**: `set(data, SetOptions.merge())` once, writing `displayName` only when the document is
  being created (or when it is blank).

#### M13. Notification toggle does not do what it says
**Status (10 Dec 2026, `39005f8`):** fixed (unchanged). There is no switch, and
`registerCurrentToken()` turns auto-init back on. Cites: `PushTokenManager.kt:45-47`.

**Earlier status (9 Dec 2026, second update):** fixed in feature/notification-prompt. The switch and
`ProfileViewModel.setNotificationsEnabled` are gone. Profile shows the notifications row from
M18 instead, whose state comes from `areNotificationsEnabled()` and the permission
(`NotificationSettingsRow.kt:201-219`). Because the old switch could persist
`isAutoInitEnabled = false`, `registerFcmToken()` now sets it back to `true` before fetching
the token (`MainActivity.kt:276-289`). Turning notifications off is now done in system
Settings, which stops delivery. Removing the token on sign-out is still open (H3).
*Evening:* complete after the push-fix merge, whose switch logic was dropped on purpose. The
auto-init reset moved to `PushTokenManager.registerCurrentToken()` (`PushTokenManager.kt:33-38`,
called from `MainActivity.kt:306`). Token removal on sign-out is now H3's partial status.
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
**Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** still holds. The live sheet no longer shares code with
`CategoryDetailScreen` (M15), so that file and `CategoryViewModel` are now plainly dead. Additions:
- `CeremonyDetailScreen`'s `onNavigateToCategory` parameter is never used (`:43`).
- `NomineePick.withSubmitted` is used only by tests (`NomineePick.kt:69`).
- `isPeopleCategory` (`NomineePosterTile.kt:307`) repeats the same heuristic as the dead
  `CategoryDetailScreen`.

**Status (10 Dec 2026, `39005f8`):** still holds, with corrections. No longer dead:
`AuthRepository.authStateFlow` (used by `ProfileViewModel`) and
`CloudFunctionsDataSource.deleteAccount` (H6). The category flow is still unreachable
(`onNavigateToCategory` is never called; the ceremony screen's version is still a TODO), so both
`castVote` paths are too. The rest of the list, with the 9 Dec (evening) corrections after L54, is
still dead. Also dead: `CeremoniesViewModel.clearError()`, the `User` model (reached only through
the dead `currentUserFlow`/`userFlow`) and `AuthRepository`'s `firestoreDataSource` dependency;
`updateUser` also never awaits. Cites: `CompetitionDetailScreen.kt:31`,
`NavGraph.kt:150-157, 164-172, 200-202`, `CloudFunctionsDataSource.kt:52-76`,
`FirestoreDataSource.kt:34-45, 151-159, 203-205`, `AuthRepository.kt:55-58`,
`CompetitionRepository.kt:49-51, 73-79`, `CeremonyRepository.kt:56-58`,
`CompetitionViewModel.kt:129-132, 140-143`, `CategoryViewModel.kt:135-145`,
`CeremonyDetailViewModel.kt:25, 29, 181-183`, `BillingRepository.kt:26-27, 212-217`,
`CreateCompetitionViewModel.kt:95-98`, `HomeViewModel.kt:123-136`, `CeremoniesViewModel.kt:113-115`,
`data/model/EventType.kt`.

**Earlier status (9 Dec 2026):** still holds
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
**Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** partly fixed. The ceremony sheet's swipe row is gone, replaced by the
poster grid, whose trailer button is its own control (`NomineePosterTile.kt:191-207`). Only the
dead `CategoryDetailScreen` (M14) still has the swipe row (`CategoryDetailScreen.kt:289-508`). Deleting
that screen closes this finding.

**Status (10 Dec 2026, `39005f8`):** still holds. Both swipe rows are unchanged and still launch a
coroutine per drag event. Cites: `CeremonyDetailScreen.kt:718-910` (`:788-794`),
`CategoryDetailScreen.kt:289-508` (`:375-380`).

**Earlier status (9 Dec 2026):** still holds
- `CategoryDetailScreen.kt:289-508` and `CeremonyDetailScreen.kt:718-910` are ~200 near-identical
  lines, and `onHorizontalDrag` launches a coroutine per pointer event
  (`scope.launch { offsetX.snapTo(...) }`, `CategoryDetailScreen.kt:375-379`,
  `CeremonyDetailScreen.kt:788-792`).
- **Fix**: extract one `SwipeableNomineeRow` in `ui/components`; drive the offset with
  `Modifier.anchoredDraggable` or a single `draggable` state instead of per-event coroutines.

#### M16. Test coverage
**Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** partly fixed. 267 unit tests at `d9d1f9a` (229 at `d7fe528`, plus
23 in `NomineePickTest` and 15 in `NomineePosterGridTest`). The pick rules and the sheet's content
are covered. Not covered: `CategoryBottomSheet`'s own wiring (the draft state, the discard dialog,
`requestDismiss`), because the grid test re-creates that wiring instead of calling it
(`NomineePosterGridTest.kt:123-155`, `CeremonyDetailScreen.kt:407-488`); and failed or slow
poster loads (L80). The rest of the list below still holds.

**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** partly fixed. 229 unit tests in 15 files at `d7fe528`
(214 at `c4958cb`, plus 15 in `BillingEntitlementTest`); all pass on `testDevDebugUnitTest` and
`testProdReleaseUnitTest`. Still untested:
- `AuthRepository`'s merge write and its order (a regression to a plain `set()` passes every test);
- `PushTokenManager`'s wiring, including `not-found` (L76); `PendingDeletionPrefs`;
  `checkAccountStillExists`; `ProfileViewModel` and `ProfileScreen`'s dialogs;
- `LeaderboardViewModel` and the Firestore model mapping;
- `BillingRepository`'s `toOwnedPurchase` and `QueryProductDetailsResult` handling;
- `CompetitionLoaderTest` ends its fake flow with `RuntimeException`, never with the
  `CancellationException` Firestore emits (M45).

Areas A-D.

**Update (10 Dec 2026, `f63f3e4`):** added `TokenRegistrationGuardTest` (17),
`RegisterTokenGuardedTest` (10), `PendingDeletionPolicyTest` (21) and 6 order tests in
`AccountDeletionTest`, for 185. The uid and pending-deletion checks on token sends are now
tested through `registerTokenGuarded`, and removing them fails tests. Still untested:
`PushTokenManager` and `AuthRepository` themselves (`PendingDeletionPrefs`, the `reload()` mapping
and which calls go through the guard), except where `AccountDeletion.run`'s required steps enforce
the order (the second review of `e8ca60a` found the same gap). `RetryWithDelaysTest`'s
default-sleep test now measures the wait.
**Earlier status (10 Dec 2026, `39005f8`):** partly fixed. Added since `c6fa749`: `SignOutStateTest` (9),
`CompetitionLoaderTest` (13), `NotificationChannelsTest` (8), `UserProfileFieldsTest` (14),
`RetryWithDelaysTest` (8) and `AccountDeletionTest` (11; the five added in `39005f8` test the pure
`isAccountGoneErrorCode` that D suggested), for 131 tests. Still untested, though these lines carry
this branch's fixes: `SetOptions.merge()` (a regression to plain `set()` re-opens M23 and passes
every test), `Source.SERVER` and the `createdAt` rule, the profile-then-token order, the uid guard
in `PushTokenManager`, and `ProfileViewModel`'s guards and dialog state. Nothing runs against the
rules or the Firestore emulator, which is where `960f648` broke. Also untested:
`PushRoute.fromExtras` and the push-route effect, `NotificationPromptStore`, the Activity's denial
snapshot and gate hold, the `AppVersionGateRepository` listener, `CompetitionViewModel`'s
categories-key guard, `LeaderboardViewModel`, the model field mapping (a backend-shaped participant
map would have caught `photoURL`) and every Area C class. Suggested: a `UserDocStore` seam with a
fake, and a rules test in the backend repo. See M36. Cites:
`app/src/test/.../data/repository/*Test.kt`, `util/RetryWithDelaysTest.kt`,
`util/NotificationChannelsTest.kt`, `ui/profile/SignOutStateTest.kt`,
`ui/competition/CompetitionLoaderTest.kt`.

**Earlier status (9 Dec 2026):** partly fixed. `app/src/test/.../util/NotificationPromptPolicyTest.kt`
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
- *Added 9 Dec (evening).* The push-fix merge adds untested code: `PushTokenManager` (timeout,
  retire on failure), `PushRoute.fromExtras`, the `AuthRepository.signOut` ordering and the
  `NavGraph` push-route effect. The listener and `PERMISSION_DENIED` re-attach path of
  `AppVersionGateRepository` is also untested (only `resolve()` is). See M36 for why most of
  this cannot be written with the current test dependencies.

#### M17. Dismissing the system permission dialog without choosing is recorded as a permanent denial
**Status (10 Dec 2026, `39005f8`):** fixed (unchanged). Cites: `MainActivity.kt:82-99, 280-289`,
`NotificationPromptPolicy.kt:94-119`, `NotificationPromptStore.kt:63-70`.

**Earlier status (9 Dec 2026):** fixed in feature/notification-prompt (found and fixed on this branch).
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
**Status (10 Dec 2026, `39005f8`):** fixed (unchanged). The row is in Profile. Cites:
`ProfileScreen.kt:172`, `NotificationSettingsRow.kt:72-132, 201-219`,
`NotificationPromptPolicy.kt:140-152`.

**Earlier status (9 Dec 2026, second update):** fixed in feature/notification-prompt. Profile's "App"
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
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed. The manifest default is `awards_alerts`
(`AndroidManifest.xml:49-51`). PROD now sends `channelId: "competition_updates"`
(`notifications.ts:12, 76-81`). 1.5.0 deletes that channel at start-up (`AwardsWithFriendsApp.kt:41`),
so FCM falls back to the manifest default (checked in FCM 24.1.0
`CommonNotificationBuilder.getOrCreateChannel`), and background pushes show as heads-up banners.
Area A.

**Earlier status (10 Dec 2026, `39005f8`):** fixed on the client; changed by M37. The manifest default is
now `awards_alerts`, not `competition_updates`. develop still names `competition_updates`, which new
builds delete, so FCM falls back to the manifest default as M37 describes. Cites:
`AndroidManifest.xml:46-54`; develop `notifications.ts:12, 76-81`.

**Earlier status (9 Dec 2026, evening):** fixed on the client by the push-fix merge.
`AndroidManifest.xml:46-52` sets `default_notification_channel_id` to `competition_updates`
(matching `AWFFirebaseMessagingService.CHANNEL_ID`, created in `AwardsWithFriendsApp.kt:25-34`)
and `default_notification_icon` to `@drawable/ic_notification`. Setting `channelId` on the
backend is now optional (it is on the backend's `fix/push-notifications`). Upgraded installs
keep the old fallback channel (L26), and the Profile row ignores a blocked channel (M20).

**Earlier status (9 Dec 2026):** new (predates this branch; first found in this review)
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


#### M20. The Profile row says "On" while the Competition Updates channel is blocked
**Status (10 Dec 2026, `39005f8`):** worse since `f03dd9f`. The row's "enabled" input is still
`areNotificationsEnabled()` alone. A user who had blocked `competition_updates` now gets
`awards_alerts` created at `IMPORTANCE_NONE`: every push is blocked, yet the row says "On" and the
prompt never shows, because the permission is granted. The fix must now check `awards_alerts`.
Cites: `NotificationSettingsRow.kt:201-219` (`:214`), `NotificationPromptPolicy.kt:140-152`,
`AwardsWithFriendsApp.kt:30-38`, `NotificationChannels.kt:29-34`.

**Earlier status (9 Dec 2026, evening):** new
- `NotificationSettingsRow.kt:201-219` (`:214`), `NotificationPromptPolicy.kt:140-153`
- **What**: the row's "enabled" input is `areNotificationsEnabled()` alone. A user who blocks the
  "Competition Updates" channel keeps that true, so the row shows "On". Since the push-fix merge
  every push, foreground and background, goes to that one channel (M19), so blocking it stops
  all of them while Profile reports On.
- **Fix**: treat the state as on only when `areNotificationsEnabled()` is true and
  `getNotificationChannelCompat("competition_updates")?.importance != IMPORTANCE_NONE`;
  otherwise OFF. Optionally open `ACTION_CHANNEL_NOTIFICATION_SETTINGS`. Add a policy input and
  tests.

#### M21. A sign-out that fails or happens offline leaves the device receiving the old account's pushes
**Status (10 Dec 2026, `39005f8`):** still holds. Offline, `removeFcmToken` and `deleteToken()` both
fail; that is only logged and never retried, and foreground pushes are still posted with no auth
check. develop narrows it: `updateFcmToken` strips the token from other users at the next sign-in on
the device, and pruning drops a token once `deleteToken` has run. PROD has neither, so the old
account's pushes keep arriving. Cites: `AuthRepository.kt:115-125`, `PushTokenManager.kt:90-116`,
`AWFFirebaseMessagingService.kt:40-74`; develop `users.ts:108-119, 170-177`,
`notifications.ts:198-235`.

**Earlier status (9 Dec 2026, evening):** new
- `AuthRepository.kt:110-120`, `PushTokenManager.kt:53-79`, `AWFFirebaseMessagingService.kt:39-73`
- **What**: offline, `removeFcmToken` fails and `deleteToken()` also fails (it needs the network).
  The failure is only logged (`:76-78`) and never retried, so the token stays valid and stays on
  the old account. After reconnecting, that account's pushes keep arriving; `onMessageReceived`
  shows foreground ones with no auth check. With `develop`'s backend this path runs on every
  sign-out, and `develop`'s `updateFcmToken` does not strip the token from other users, so the
  next person to sign in can get both accounts' pushes (the original H3 symptom). The fix-branch
  backend (`removeTokenFromOtherUsers`) covers this only once someone signs in.
- **Fix**: persist a "retire pending" flag and retry `deleteToken()` at the next start or with a
  network-constrained WorkManager job; drop messages in `onMessageReceived` when signed out;
  deploy the backend (M24).

#### M22. Tray notifications and a pending push route carry over to the next account
**Status (10 Dec 2026, `39005f8`):** still holds, and now on the delete path too. Neither sign-out
nor account deletion clears the tray or `pendingPushRoute`, and the graph still holds a route that
arrives while signed out. Since M10 a tap for a deleted competition shows "Competition not
available", but a tap for a competition the old account had only joined still opens it for the new
account, because develop lets any signed-in user read any competition (see M39). Cites:
`MainActivity.kt:80, 109-113, 127-129, 218-223`, `NavGraph.kt:47-51`, `AuthRepository.kt:115-139`,
`AccountDeletion.kt:45`; develop `firestore.rules:103-106`.

**Earlier status (9 Dec 2026, evening):** new
- `MainActivity.kt:114-118, 132-134, 223-228`, `NavGraph.kt:47-51`
- **What**: sign-out neither clears `pendingPushRoute` nor cancels notifications (no
  `cancelAll()` anywhere), and the graph deliberately holds a route that arrives while signed out
  until the next sign-in. If account B taps A's notification, or signs in after one was tapped,
  B is taken to A's competition. `develop`'s rules let any signed-in user read any competition
  (`firestore.rules:84`), so B sees a competition they are not in, or M10's endless spinner.
- **Fix**: `NotificationManagerCompat.cancelAll()` in `signOut()`; clear `pendingPushRoute` on
  sign-out; ignore routes that arrive while signed out; handle not-found / not-a-participant in
  the detail screen (M10).

#### M23. A new account can lose its push token on first sign-in
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed on PROD. `onUserCreated` is a transaction that fills
only missing fields and never resets `fcmTokens` (`users.ts:62-112`); `updateFcmToken` creates a
missing profile in a transaction (`:157-195`). Residual: the store build 1.4.0's non-merge `set` can
still clear tokens until its users update; the rules allow that on purpose. Areas A and D.

**Earlier status (10 Dec 2026, `39005f8`):** partly fixed: fixed in the app and on DEV, still open on PROD.
On DEV no device sign-up lost its token. t2-t6 had exactly one from the first read that found the
document (+0 s for t4-t6, +3 s for t2 and t3) to +45 s. t1's document had none at +6 s and one from
+10 s on (registration came 9-11 s after sign-up, cause unknown), so t1 did not have a token
straight away. Later runs: t8-t11 (`cf251e2` and `f63f3e4`) had one from +3 s, the first read that
found the document, to +45 s; t7 (`b17ab01`) and t12 (`f63f3e4`) had none at +0 and +3 s and one
from +6 s to +45 s. develop's `onUserCreated` and `updateFcmToken` are transactional and never clear tokens; the client's profile
write never touches `fcmTokens`, and registration follows it, retrying after 2, 5 and 15 s while the
same uid is signed in. `b3f3171` fixed the profile write itself. At `960f648` it was a transaction:
when the backend created the document between its read and its commit, develop's rules refused the
`exists: false` write with PERMISSION_DENIED, which the SDK does not retry (t2, t3). It is now a
server read plus a plain merge, which the rules accept as a create or as an update that leaves
`fcmTokens` alone. On PROD, `main`'s `onUserCreated` is still a blind `set()` with `fcmTokens: []`
and `updateFcmToken` only updates. Now that the client creates `users/{uid}` first, PROD's
`update()` succeeds early, the trigger's later `set()` wipes the token, and the retries have already
stopped (inferred). develop's `users.ts` (`126e141`) must reach PROD before or with this build.
Store builds older than this one keep losing the token until users update. Cites:
`AuthRepository.kt:174-223`, `PushTokenManager.kt:34, 45-70, 123`, `RetryWithDelays.kt:16-35`,
`MainActivity.kt:101-114, 303-305`; develop `users.ts:50-100, 125-181`; main `users.ts:43, 90`.

**Earlier status (9 Dec 2026, evening):** new (mostly predates the merge)
- `AuthRepository.kt:98-106, 129-143`, `MainActivity.kt:111-112, 301-312`; backend `develop`
  `users.ts:34-43, 89-92`
- **What**: on sign-up or a first Google sign-in three writes race: the auth listener's
  `updateFcmToken` (a plain `update()` on `develop`, which fails if the document does not exist
  yet), the client's `createOrUpdateUserDocument` (`get()` then `set()` without merge, no
  `fcmTokens`), and `develop`'s `onUserCreated` (`set()` with `fcmTokens: []`). A `set()` landing
  after the token write wipes it; the failure is only logged. The token returns at the next
  start or recreation, so the first session misses pushes. (Interleaving inferred.) The
  fix-branch backend fixes the server side; the client's non-merge `set()` still can wipe it.
- **Fix**: `set(..., SetOptions.merge())` in the client (as in M12), and register the token after
  the user document is written, or retry on failure.

#### M24. The two backend push branches must be deployed together
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed on PROD. `54ccd9b` has the token move
(`users.ts:120-131, 200`) and the owner-or-admin `users` read (`firestore.rules:37-42`). Nothing the
app reads is refused by it. Areas A, B, D.

**Earlier status (10 Dec 2026, `39005f8`):** partly fixed: done on develop, not on PROD. develop has both
the token move and the owner-or-admin read rule for `users`; the app reads only its own profile,
which that rule allows. `scripts/deploy-backend.mjs` deploys `firestore:rules` first and runs the
functions deploy only if that succeeded. PROD has neither change: deploy develop with that script,
not with `firebase deploy --only functions`. Cites: `AuthRepository.kt:202`; develop
`users.ts:108-119, 170-177`, `firestore.rules:37-42`, `scripts/deploy-backend.mjs:24-29, 112-113`.

**Earlier status (9 Dec 2026, evening):** new (backend; a deployment dependency of H3 and M5)
- Backend branches `fix/push-notifications` (`users.ts:135-191, 197-228`) and
  `fix/users-read-private` (`2509b7d`); `develop` `firestore.rules:31-33`
- **What**: the fix-branch `updateFcmToken` strips the caller's token from every other user.
  Under `develop`'s rules every signed-in user can read every profile, including `fcmTokens`. So
  with `fix/push-notifications` alone, any user could read a victim's token and register it to
  themselves, taking the victim's notifications. `fix/users-read-private` closes this by making
  profiles readable only by the owner or an admin. The Android app reads only its own profile
  (inferred from `AuthRepository.kt:130`, `FirestoreDataSource.kt:34, 41`), so it is unaffected.
- **Fix**: deploy `fix/users-read-private` with or before `fix/push-notifications`, never the
  latter alone.

#### M25. Competition detail and invite text say "Unknown Event"
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** still holds. Seen on the Samsung with the 1.5.0
prodRelease build against PROD: a competition reads "2026 Unknown Event". Areas B and C.

**Earlier status (10 Dec 2026, `39005f8`):** still holds. `eventDisplayName` still falls back to "Unknown
Event", and neither `createCompetition` nor the backend type has `ceremonyName`. Cites:
`Competition.kt:24, 30-31`, `CompetitionDetailScreen.kt:88, 184, 260`, `InviteBottomSheet.kt:33`;
backend `competitions.ts:91-106`, `types.ts:75-86`.

**Earlier status (9 Dec 2026, evening):** new
- `Competition.kt:24, 30-31`; used at `CompetitionDetailScreen.kt:86, 174, 250`, `InviteBottomSheet.kt:33`
- **What**: `eventDisplayName` falls back to "Unknown Event" when `ceremonyName` is empty, and
  nothing writes `ceremonyName` on competitions (`competitions.ts:92-105`, `types.ts:75-86`). The
  header reads "2026 Unknown Event" and invites say "Join my Unknown Event competition!". The Home
  card is right because it resolves through `eventTypes` (`HomeScreen.kt:197`); iOS resolves
  from `event`.
- **Fix**: resolve the name from `competition.event` through a shared event-type lookup (move
  `HomeViewModel.getEventDisplayName` into a repository); drop `ceremonyName` and `eventType`.

#### M26. Competition status values do not match the backend
**Status (10 Dec 2026, `39005f8`):** still holds, now confirmed end to end (the "inferred" no longer
applies). The admin close writes `"closed"` and the type declares `"complete"`; Android maps both to
`OPEN`. A closed competition shows "Open" and counts in `openCompetitionCount`, so the ceremony
sheet offers Submit; when that is the user's only competition the server rejects the vote with "You
are not in any open competitions for this ceremony", hidden behind the sheet (M34). Cites:
`Competition.kt:34-45`, `CompetitionCard.kt:121`, `CompetitionDetailScreen.kt:177`,
`CeremonyDetailViewModel.kt:88-90`, `CeremonyDetailScreen.kt:75`; backend `admin.ts:909-918`,
`types.ts:73`, `ceremonyVotes.ts:76`, `voting.ts:223-235`.

**Earlier status (9 Dec 2026, evening):** new
- `Competition.kt:34-45`
- **What**: Android expects `"completed"` and maps anything unknown to `OPEN`. The backend writes
  `"closed"` (`admin.ts:772`) and declares `"complete"` (`types.ts:73`). A closed competition
  shows an "Open" badge (`CompetitionCard.kt:121`, `CompetitionDetailScreen.kt:167`) and is
  counted as open in `CeremonyDetailViewModel.kt:89` (inferred).
- **Fix**: add `CLOSED`, accept "complete" and "completed", default unknown values to a
  non-open state.

#### M27. Leaving one competition blocks leaving the next (state bleed, C1)
**Status (10 Dec 2026, `39005f8`):** partly fixed. Opening a different competition now resets the
state, `isLeaving` included. Still open: `isLeaving` is never reset after a successful leave, and a
same-id `initialize()` returns early while the listener runs (any signed-in user may read the
competition, so it keeps running). Leaving A, rejoining A by code and opening A leaves the Leave
button disabled with a spinner (traced, not run). Cites: `CompetitionViewModel.kt:52, 145-155`,
`CompetitionLoader.kt:42`, `CompetitionDetailScreen.kt:416-419`; develop `firestore.rules:106`.

**Earlier status (9 Dec 2026, evening):** new
- `CompetitionViewModel.kt:127-136`, `CompetitionDetailScreen.kt:406-412`
- **What**: after a successful leave, `isLeaving` is never reset and the ViewModel is
  Activity-scoped, so for every later competition the Leave dialog's confirm button is disabled
  with a spinner until the Activity is recreated.
- **Fix**: reset `_uiState` in `initialize` when the id changes, or fix C1.

#### M28. The leave flow has no progress or re-entry guard, and navigates blindly
**Status (10 Dec 2026, `39005f8`):** still holds; the crash is confirmed in code (the sequence was
not run). Severity: now High (was Medium). `onSuccess` is an unguarded
`backStack.removeLastOrNull()` run from `viewModelScope` after the callable returns. If the user
presses Back while the leave is in flight the stack is `[Home]`, `onSuccess` removes Home, and
`NavDisplay` throws "NavDisplay backstack cannot be empty" (navigation3-ui 1.0.0). M41 is the same
cause on every screen. The dialog still closes before the call, the Leave card stays tappable, the
backend leave still has no transaction, and the copy still says votes are deleted (only the legacy
`competitions/{id}/votes` are). Cites: `CompetitionDetailScreen.kt:366-394, 403-431`
(`:408, 413-414`), `CompetitionViewModel.kt:145-155`, `NavGraph.kt:147-149`; backend
`competitions.ts:337-371` (`:359-369`).

**Earlier status (9 Dec 2026, evening):** new
- `CompetitionDetailScreen.kt:359-364, 398, 401-412`, `CompetitionViewModel.kt:127-136`,
  `NavGraph.kt:147-149`; backend `competitions.ts:337-370`
- **What**: the dialog closes before the call, so its spinner never shows; the Leave card stays
  tappable, so a second call can go out; the backend leave is read-then-batch with no
  transaction, so two calls can decrement `participantCount` twice (inferred). `onSuccess` runs
  from `viewModelScope` and pops whatever is on top, even if the user has already backed out
  (popping the root would leave an empty back stack, inferred crash). The copy "Your votes will
  be deleted" is wrong: picks in `ceremonyVotes` are kept (iOS has the same copy).
- **Fix**: guard on `isLeaving` and show progress outside the dialog; emit a one-shot navigation
  event; use a transaction on the backend; correct the copy.

#### M29. `CompetitionViewModel` keeps listeners for data the screen never shows
**Status (10 Dec 2026, `39005f8`):** still holds, narrowed. The categories and votes listeners are
cancelled when the competition changes, but the screen still renders neither. A competition snapshot
never clears `isLoading`, so the spinner still waits on the unrendered categories query, and
`votesFlow` adds a second competition listener. Cites: `CompetitionLoader.kt:60`,
`CompetitionViewModel.kt:55-57, 81-127` (`:93, 110`), `CompetitionDetailScreen.kt:118-127`,
`FirestoreDataSource.kt:175-187`.

**Earlier status (9 Dec 2026, evening):** new
- `CompetitionViewModel.kt:43-109`, `CompetitionDetailScreen.kt:118-388`
- **What**: the screen has no category or vote UI, but the ViewModel keeps a categories
  listener, a votes listener and a duplicate competition listener, and the spinner waits on the
  unrendered categories query (which also worsens M10).
- **Fix**: delete `loadCategories`, `loadCategoriesByCeremonyId`, `loadVotes` and helpers, and
  clear `isLoading` on the first competition emission; or build the specified "Make Your Picks"
  sections.

#### M30. Other players' picks are hidden only by the client
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** still holds, and is now live on PROD. `54ccd9b` lets any
signed-in user read every `ceremonyVotes` document (`firestore.rules:162-165`). `main` had no
`ceremonyVotes` rule, so all those reads were refused. Other players' picks can now be read before
results. Restricting reads to the owner would break the leaderboard's picks sheet, which would then
show "No Picks" (L28), so the fix needs a callable. Area B.

**Earlier status (10 Dec 2026, `39005f8`):** still holds. `ceremonyVotes` are readable by any signed-in
user, and `canViewPicks` is `status != "open"`, so it is true for null, inactive and closed. The
rules lines moved. Cites: develop `firestore.rules:162-165`;
`LeaderboardViewModel.kt:30-31, 99-101`, `FirestoreDataSource.kt:189-201`,
`CeremonyRepository.kt:62-68`.

**Earlier status (9 Dec 2026, evening):** new (backend rules)
- `firestore.rules:140-143`, `LeaderboardViewModel.kt:30-31`, `FirestoreDataSource.kt:176-188`,
  `CeremonyRepository.kt:62-68`
- **What**: `match /ceremonyVotes/{voteId} { allow read: if isAuthenticated(); }`, so any client
  can query anyone's picks before results. In the app, `canViewPicks = status != "open"`, which
  is also true for "inactive" and while the competition is null: an owner can set the
  competition Inactive, browse everyone's picks and reactivate it.
- **Fix**: allow reads only where `resource.data.odUserId == request.auth.uid`; serve other
  players' picks through a callable that checks the lock state. On the client allow
  `canViewPicks` only for locked, closed or complete.

#### M31. "Reactivate" always sets the status to "open"
**Status (10 Dec 2026, `39005f8`):** still holds. Reactivate writes `"open"` unconditionally, the
toggle is offered for every status, and `joinCompetition` admits anyone while the status is
`"open"`. Cites: backend `competitions.ts:422, 232`; `CompetitionDetailScreen.kt:323-363`.

**Earlier status (9 Dec 2026, evening):** new (backend, reachable from Android)
- backend `competitions.ts:422`; toggle offered for every status at `CompetitionDetailScreen.kt:313-353`
- **What**: Inactive → Reactivate on a locked competition reopens joining (`competitions.ts:232`)
  and hides picks again.
- **Fix**: the backend stores and restores the previous status; the client offers the toggle only
  for OPEN and INACTIVE.

#### M32. `flatMapLatest` without `distinctUntilChanged` re-creates listeners on unrelated changes
**Status (10 Dec 2026, `39005f8`):** still holds, and is now concrete. `syncCanonicalVote` writes
`lastVotedAt` to the voter's participant documents in every open competition for that ceremony on
each vote, so with no `distinctUntilChanged` each vote tears down and re-attaches all N competition
listeners behind Home's list. `votesFlow` still re-subscribes on every competition emission. Cites:
`FirestoreDataSource.kt:49-77` (`:54-60`), `:175-187`; backend `ceremonyVotes.ts:152-157, 180-189`.

**Earlier status (9 Dec 2026, evening):** new
- `FirestoreDataSource.kt:53-59` (`competitionsFlow`), `:163-164` (`votesFlow`)
- **What**: every participant-document change (score, `lastVotedAt`) re-emits the same id list,
  tearing down and re-attaching N competition listeners while `combine` waits for all N again
  (the list can flicker, inferred). Every competition-document emission re-subscribes the votes
  query.
- **Fix**: `.distinctUntilChanged()` after the id map; in `votesFlow`, map to
  `(ceremonyYear, event)` first.

#### M33. Create and Join can be submitted twice
**Status (10 Dec 2026, `39005f8`):** still holds. There is no busy guard, the buttons stay enabled
while busy, and the overlay is a `Box` with only `.background` (confirmed; that taps fall through it
is inferred). Join can also be sent from IME Done. New: `joinCompetition` checks membership, then
writes a separate batch, so two overlapping calls can both pass, increment `participantCount` twice
and send two "player joined" pushes (inferred). Cites:
`CreateCompetitionViewModel.kt:64-89, 100-103`, `CreateCompetitionScreen.kt:86-98, 199-206`,
`JoinCompetitionViewModel.kt:38-73`, `JoinCompetitionScreen.kt:80-83, 89-100, 141-143, 157-163`;
backend `competitions.ts:24-151, 200-276`.

**Earlier status (9 Dec 2026, evening):** new
- `CreateCompetitionViewModel.kt:64-89`, `CreateCompetitionScreen.kt:86-98, 199-205`,
  `JoinCompetitionViewModel.kt:38-73`, `JoinCompetitionScreen.kt:88-100, 141-143, 157-163`
- **What**: no `isCreating` guard, the button stays enabled while busy, and the loading overlay is
  a `Box` with only a background, so it does not consume taps (inferred). The backend
  `createCompetition` is not idempotent, so each tap makes another competition. A second Join
  shows "already a member" over the success screen.
- **Fix**: return early while busy, disable the button, make the overlay consume input;
  optionally send a client request id.

#### M34. Vote errors show behind the category sheet, and the sheet shows a stale category
**Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** partly fixed. The sheet now keeps only the category's id
(`rememberSaveable`) and looks the category up in `uiState.categories`, so a lock or winner that
arrives while the sheet is open is shown, Submit disappears, and the sheet closes if the category
goes away (`CeremonyDetailScreen.kt:52-53, 70-74`). Still open: a rejected vote's error still goes
to the snackbar under the sheet (`:55, 62-66, 101`).

**Status (10 Dec 2026, `39005f8`):** still holds. The sheet still holds the `Category` captured at
tap time, and a server rejection (`failed-precondition` for a locked or decided category) still goes
to the Scaffold snackbar under the sheet. M26 and L59 reach the same hidden error. Cites:
`CeremonyDetailScreen.kt:54, 63-68, 71-91, 95, 190, 449-460`; backend `voting.ts:201-215`.

**Earlier status (9 Dec 2026, evening):** new
- `CeremonyDetailScreen.kt:54, 63-68, 71-91, 95, 190, 462`
- **What**: `selectedCategory` holds the `Category` captured at tap time, so a lock or winner that
  arrives while the sheet is open is not shown and "Submit" stays enabled. The server then
  rejects the vote, and the error goes to the Scaffold snackbar under the modal sheet's window,
  so the user sees the spinner stop and nothing else (inferred from the layout).
- **Fix**: store `selectedCategoryId` and look the category up in `uiState.categories`; show vote
  errors inside the sheet.

#### M35. A paying user can be sent to the paywall; no cached entitlement or billing recovery
**Status (10 Dec 2026, `39005f8`):** still holds. `onBillingServiceDisconnected` only clears the
flag, and `ITEM_ALREADY_OWNED` falls into the generic error branch. Cites:
`BillingRepository.kt:23, 44-48, 65-85` (`:80-83`), `:124-153, 175-181`,
`HomeViewModel.kt:28-29, 138-141`.

**Earlier status (9 Dec 2026, evening):** new
- `BillingRepository.kt:23, 46-48, 60-85, 124-153, 175-181`, `HomeViewModel.kt:28-29, 138-141`
- **What**: access starts `false` and comes only from `queryPurchasesAsync` after setup;
  `onBillingServiceDisconnected` never reconnects, setup failures are not retried, and purchases
  are not re-queried on resume. A paying user is paywalled until the query lands, or
  indefinitely when Play is unavailable, and "Restore" then says "No previous purchases found".
  `ITEM_ALREADY_OWNED` is only logged.
- **Fix**: persist the last known entitlement, reconnect with backoff, call `queryPurchases()`
  on resume and on `ITEM_ALREADY_OWNED`, and show a PENDING state.

#### M36. Test dependencies are JUnit 4 only, so most of M16 cannot be written yet
**Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** partly fixed. Robolectric, androidx.test core and the Compose
test library are now unit-test dependencies (`app/build.gradle.kts:80-83, 142-145`), so
`PushRoute.fromExtras(Bundle)`, `NotificationPromptStore` and Compose screens can now run in unit
tests. There is still no `kotlinx-coroutines-test`, Turbine or mocking library.

**Status (10 Dec 2026, `39005f8`):** still holds. There is still no coroutines-test, Robolectric or
mocking library. The new tests avoid that by testing pure functions with `runBlocking` and an
injected `sleep`, so the code that carries the M23 and H6 fixes (`AuthRepository`,
`PushTokenManager`, `ProfileViewModel`) still cannot be unit-tested. Cites:
`app/build.gradle.kts:135-142`, `libs.versions.toml:7-8, 84-85`.

**Earlier status (9 Dec 2026, evening):** new
- `app/build.gradle.kts:135-142`, `gradle/libs.versions.toml:83-86`
- **What**: there is no `kotlinx-coroutines-test`, Turbine, Robolectric or mocking library, and no
  `unitTests.isReturnDefaultValues`. `PushRoute.fromExtras(Bundle)` and `NotificationPromptStore`
  (SharedPreferences) cannot run against the stub `android.jar`.
- **Fix**: add `kotlinx-coroutines-test` and Robolectric (or interface fakes); make `PushRoute`
  parse through a `(String) -> String?` lookup so it is a pure function; then test
  `PushTokenManager`'s timeout and retire logic and `NotificationPromptStore`.

#### M37. Pushes never show a heads-up banner
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed, with a correction and a gap. Correction: 1.4.0's
manifest (`ffda97f`) has no `default_notification_channel_id`, so 1.4.0's background pushes use FCM's
"Miscellaneous" fallback channel (importance 3), not `competition_updates`. The later backend switch
to `awards_alerts` is still safe for delivery. Gap: the carry-over of a user's block reads only
`competition_updates` (L72). The backend comment at `notifications.ts:11` is stale. Area A.

**Earlier status (10 Dec 2026, `39005f8`):** fixed. Follow-ups: develop's comment that the channel "must
match AWFFirebaseMessagingService.CHANNEL_ID" is no longer true (delivery works through the
fallback; switch the backend after rollout, as planned), and the new channel description repeats
L19's "Winners announced". Only an importance below DEFAULT carries over from the old channel;
sound, vibration and lock-screen choices do not, which is acceptable. Cites:
`AwardsWithFriendsApp.kt:25-42`, `NotificationChannels.kt:12-35`,
`AWFFirebaseMessagingService.kt:60, 78`, `AndroidManifest.xml:46-51`, `strings.xml:4`; develop
`notifications.ts:11`.

**Earlier status (9 Dec 2026, night):** fixed in feature/notification-prompt (found in the user's Samsung
tests: pushes reached the tray, foreground and background, with no banner).
- **Cause**: `AwardsWithFriendsApp` created `competition_updates` at `IMPORTANCE_DEFAULT`, which
  never peeks. Both the app-built foreground notification and FCM's background one used it
  (`dumpsys notification`: importance=3). Android never raises an existing channel's importance,
  so changing the constant would not help upgraded users.
- **Fix**: a new channel `awards_alerts` ("Competition alerts", strings in `strings.xml`) at
  `IMPORTANCE_HIGH` (`util/NotificationChannels.kt`). `AWFFirebaseMessagingService.CHANNEL_ID`
  and the manifest's `default_notification_channel_id` point at it, and startup deletes
  `competition_updates`. A user who blocked or quietened the old channel (below DEFAULT) keeps
  that importance on the new one. 8 unit tests (`NotificationChannelsTest`), including one that
  the manifest default matches the constant.
- **Backend**: `functions/src/notifications.ts:12` still sends
  `android.notification.channelId = "competition_updates"`. FCM 24.1.0
  (`CommonNotificationBuilder.getOrCreateChannel`, read from the SDK bytecode) uses the requested
  channel only if `NotificationManager.getNotificationChannel` returns it, which it does not for a
  deleted channel; it then logs "Notification Channel requested (competition_updates) has not
  been created by the app. Manifest configuration, or default, value will be used." and uses the
  manifest default. Checked on an API 36 emulator: a real push from dev naming
  `competition_updates` posted on `awards_alerts` at importance 4 with a banner. The backend
  should still switch to `awards_alerts` once this build is out, so new pushes skip the fallback;
  until every user has updated, old builds without `awards_alerts` fall back to their own
  manifest default (`competition_updates`), so the switch is safe either way.
- **Not covered**: Samsung's One UI can turn off pop-ups per app (Settings > Notifications >
  Notification pop-up style); that is outside the app's control.

#### M38. develop's `updateFcmToken` can re-create `users/{uid}` for a deleted account
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed on PROD. Inside the transaction `updateFcmToken`
calls `auth.getUser(uid)` before creating a missing profile and returns `not-found`
(`users.ts:167-183`). `deleteAccount` deletes `users/{uid}` again after `deleteUser`
(`:446, 450, 468`). The client's handling of `not-found` is L76. Areas A and D.

**Earlier status (10 Dec 2026, `f63f3e4`):** client part done: the app blocks token registration from
before the deletion request until the deletion is settled, across restarts (M43, L55); t8 and t9
showed no re-creation after a kill. The backend part is open and still needed: another device or
an app without this fix, still signed in to the deleted account, can re-create the profile.
**Earlier status (10 Dec 2026, `39005f8`):** new; the interleavings are inferred, not run. Area A; D
agrees and extends it in M43 (cross-area with H6).
- develop `users.ts:125-166` (create branch `:156-165`), `:347-363`, `admin.ts:3320, 3335`,
  `functions/node_modules/firebase-functions/lib/common/providers/https.js:328` (v6.6.0);
  `AccountDeletion.kt:26-46`, `AuthRepository.kt:133-161`, `PushTokenManager.kt:45-81`,
  `MainActivity.kt:101-108, 303-305`.
- **What**: for M23, develop's `updateFcmToken` writes a full profile (email, name and photo from
  the ID-token claims, plus the token) when `users/{uid}` is missing, and nothing checks that the
  Auth user still exists. The callable verifies the ID token with no revocation check (confirmed),
  so an unexpired token still passes after `deleteUser`. The client never stops registering around
  a deletion:
  - Short window: between the server deleting `users/{uid}` and the local `auth.signOut()`, a
    waking retry, an H2 recreation or an `onNewToken` re-creates the document.
  - Longer window: the callable fails on the client (for example the network drops during the slow
    scan, H10) while the server finishes. `reload()` then fails offline, so the app stays signed in
    as the deleted user for up to an hour, and any restart or rotation registers the token. M43
    follows this path further.

  The deleted user's email and name are then back in Firestore, which undoes the deletion H6 added
  for Play's policy, and `new_ceremony` pushes go to that document and write its name or email into
  `notificationLogs`.
- **Fix**: backend: in the create branch call `getAuth().getUser(uid)` first and refuse if it is
  not found, or never create there (return `failed-precondition` and leave creation to
  `onUserCreated`). Client: cancel and block token registration for the duration of a deletion
  (L55).

#### M39. Any signed-in user can list every competition, its invite code and its members
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** still holds, now confirmed on PROD
(`firestore.rules:103-106, 119-121, 150-153`). Correction: "Android copes: a denied detail read
already shows 'not available'" is wrong on a device. The screen spins or freezes instead (M45). Fix
M45 before tightening these rules. Area B.

**Earlier status (10 Dec 2026, `39005f8`):** new. Area B (backend rules).
- develop `firestore.rules:28-31, 103-106, 119-121, 150-153`, `competitions.ts:100, 170-237`
- **What**: the rules allow `read`, which includes `list`, on `competitions`,
  `competitions/{id}/participants` and `inviteCodes` to any signed-in user, and the `isParticipant`
  helper is never used. So any account can query the whole `competitions` collection and get every
  competition's name, `createdBy` uid and `inviteCode`; with a code, `joinCompetition` admits anyone
  while the status is `"open"`. The same account can read every participant list: display names,
  Google photo URLs, uids and scores. The invite code is the only access control for a private
  competition, and it is public. M10, M22 and M30 already note single reads; what is new here is
  `list`, the codes and the participant lists.
- **Fix**: `allow read: if isParticipant(competitionId) || isAdmin()` on competitions and
  participants, and `allow read: if false` on `inviteCodes` (`joinCompetition` uses the Admin SDK).
  Android copes: a denied detail read already shows "not available" (`CompetitionLoader.onError`),
  and Home listens only to competitions the user is in. Check iOS's direct reads
  (`FirestoreService.swift:47, 207, 215`) before tightening.

#### M40. The leaderboard never listens again after its listeners end, and keeps stale state
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** still holds. Correction: after sign-out the snackbar reads
"Error getting DocumentReference snapshot" or "Error getting Query snapshot", not
"PERMISSION_DENIED: …", because the error arrives as Firestore's `CancellationException` (L21).
Area B.

**Earlier status (10 Dec 2026, `39005f8`):** new; the sign-out path is inferred, not run. Area B.
- `LeaderboardViewModel.kt:49-54, 56-87`, `LeaderboardScreen.kt:46-51`; develop
  `firestore.rules:103-106, 119-121`
- **What**: `initialize()` returns early whenever the id matches, even after its collectors have
  ended (the `.catch` blocks end the flows). A sign-out very likely ends them with
  PERMISSION_DENIED, because the rules require auth. After sign-out and sign-in, the same
  competition's leaderboard then shows the participants and scores from before sign-out, frozen,
  with no live updates and no error; during a live ceremony those are wrong scores. Opening a
  different competition clears neither `participants` nor `error`, so the first leaderboard after
  re-sign-in can show a stale "PERMISSION_DENIED: Missing or insufficient permissions." snackbar
  over the previous competition's rows (inferred from the Compose effect). The detail screen was
  fixed for exactly this (M10's `isListeningTo`); the leaderboard was not.
- **Fix**: track the jobs and listen again when they are inactive, and reset `_uiState` on a new id,
  as `CompetitionLoader` does; or fix C1.

#### M41. Double-tapping a back or Done button can empty the back stack and crash
**Status (10 Dec 2026, `39005f8`):** new, inferred: whether an exiting screen still takes input
during the transition was not tested. Areas B and C (B rated it Low, C Medium). M28 is the
confirmed instance of the same cause.
- `NavGraph.kt:92-96` (the one guarded pop), `:128-142, 147-149, 168-170, 177-179, 183-189, 197-207`
  (unguarded `removeLastOrNull()`); `CompetitionDetailScreen.kt:76, 533`, `LeaderboardScreen.kt:79`,
  `CreateCompetitionScreen.kt:53, 336`, `JoinCompetitionScreen.kt:55, 216-217`,
  `PaywallScreen.kt:30-34, 41`, `CeremonyDetailScreen.kt:79-82, 114, 175-178, 212-215, 614-616`;
  navigation3-ui 1.0.0 `NavDisplayKt__NavDisplayKt` and `NavDisplayKt__NavDisplay_androidKt`.
- **What**: every screen callback pops with a bare `backStack.removeLastOrNull()`; only
  `NavDisplay`'s own `onBack` checks `size > 1`. From the library bytecode: `NavDisplay` requires a
  non-empty back stack ("NavDisplay backstack cannot be empty"), the default transition is a 700 ms
  crossfade, and on a pop the exiting scene is kept on top. If the fading screen still takes input
  (to be confirmed on a device), a second tap on its back arrow (Create, Join, Paywall, Ceremony
  detail, Competition detail, Leaderboard, or Back on "Competition not available"), on "Done" or
  "Start Voting", or on the ceremony's "Join a competition" card pops again. From `[Home, X]` that
  empties the stack and crashes; deeper stacks lose two levels. The paywall can do it without a
  second tap: a purchase result that lands while the user's own Back is animating fires
  `onNavigateBack()` again.
- **Fix**: pop only if the entry is still on top, for example
  `if (backStack.lastOrNull() == destination) backStack.removeLastOrNull()` in each entry, and route
  M28's `onSuccess` through the same guard. At minimum guard `size > 1` as `onBack` does.

#### M42. After an account switch the ceremony screen shows the previous account's picks, and sign-out leaves ceremony data frozen
**Status (10 Dec 2026, `39005f8`):** new. Area C; the account switch is confirmed by reading, the
frozen data is inferred. A consequence of C1 and H4.
- `CeremonyDetailViewModel.kt:51-60` (early return at `:52`), `:75-144`,
  `CeremonyRepository.kt:21-22, 62-68`, `CeremoniesViewModel.kt:35-38, 58-88`,
  `CreateCompetitionViewModel.kt:33-54`, `NavGraph.kt:36-45`; develop
  `firestore.rules:79-97, 162-165, 202-205`
- **What**:
  - **Account switch.** User A opens ceremony X and signs out; user B signs in and opens X.
    `initialize(X)` returns early, so no new listener starts. The votes query was built with A's
    uid: either it died at sign-out, leaving A's map, or it is still alive under B's credentials,
    which the rules allow, and streams A's picks live. Either way B sees A's picks as "Your pick:
    …". `hasAnyCompetition` and `openCompetitionCount` also stay A's, so Submit can be enabled for B
    and fail on the server. The latest ceremony is the one everybody opens, so on a shared device
    this is the likely path, and in-app deletion (H6) makes account switches more common.
  - **Frozen data (inferred).** The ceremonies, categories, ceremony-doc and Create-picker
    listeners need auth, so they very likely end with PERMISSION_DENIED at sign-out, silently
    (L21), and neither `init` nor a same-id `initialize()` runs again. After the next sign-in the
    Ceremonies tab, the Create picker and a re-opened ceremony get no new ceremonies, status, locks
    or winners until the Activity is recreated.
- **Fix**: the C1 fix (per-entry ViewModels) removes both. Until then reset
  `CeremonyDetailViewModel` (clear `ceremonyId` and `_uiState`, cancel jobs), restart the shared
  listeners from `authStateFlow`, and build the votes query from the current uid inside
  `flatMapLatest`.

#### M43. An interrupted deletion leaves the app signed in as a deleted account, and the client checks only once
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed in the app (unchanged). The backend half is closed
on PROD by M38. A `deleteUser` failure now throws `internal` (`users.ts:449-461`), so the client
reports a failure. The profile comes back after the 5-minute window only for an account that still
exists, which is correct. The UX residuals are unchanged. `PendingDeletionResolver.kt:41-46` still
assumes the 60 s default; the server now sets 120 s, which the window still covers. Areas A and D.

**Earlier status (10 Dec 2026, `f63f3e4`):** fixed in the app. Reproduced at `b17ab01` on the Samsung
against DEV (t7: the profile came back about 7 s after relaunch). `cf251e2` and `f63f3e4` add the
persisted pending-deletion block and its settling (see the update at the top). With it, a kill
followed by a relaunch after 60 s (t8, and t11 on the final build) or after 5 s (t9) left no
profile behind. Still open:
- An offline relaunch is unit-tested only.
- Only token registration is blocked. While a deletion is pending the app stays usable as that
  account (t9 showed Home for 33 s) and could create or join competitions.
- The call still runs in `viewModelScope`. A cancelled call is settled in the background, but the
  user is not told when an interrupted deletion did not finish.
- After about 5.5 minutes without an answer the checks stop until the next start or sign-in; the
  block stays.
- Another device, or an app without this fix, signed in to the deleted account can still
  re-create the profile: M38's backend check is still needed.
- If the server deletes `users/{uid}` and then fails before `deleteUser` (H10, L65), the account
  still exists, so after 5 minutes the app registers again and develop re-creates the profile.
- The second review of `e8ca60a` confirmed four open edges: M44, L69, L70 and L71.

**Earlier status (10 Dec 2026, `39005f8`):** new; the next-launch sequence is inferred. Area D.
- `ProfileViewModel.kt:83-93` (`viewModelScope`, Activity-scoped per C1), `AccountDeletion.kt:31-45`,
  `AuthRepository.kt:133-161`, `MainActivity.kt:101-114, 303-305`, `PushTokenManager.kt:45-70`;
  firebase-auth 23.2.0 (`FirebaseUser.reload()` and token refresh sign out on 17005, 17011 and
  17021, confirmed in bytecode); develop `users.ts:156-165`; M38.
- **What**: the deletion runs in `viewModelScope`, and the server keeps going whatever the client
  does (23-51 s in the DEV runs). The client looks at the outcome once, right after the call ends:
  - Swiping the app from recents or a process death during the wait cancels the coroutine, so no
    check runs and no sign-out happens. With a spinner and no time estimate, users are likely to
    leave.
  - A network drop mid-call: `reload()` either fails offline or succeeds while the server is still
    scanning. Both count as "not gone", and the user is told "Couldn't delete your account. Check
    your connection".

  At the next launch the persisted user is still signed in, and its cached ID token stays valid for
  up to an hour. The auth listener registers the token, and on develop that re-creates
  `users/{uid}` with the email, name and token (M38 by a new path); the user can then also create
  or join competitions under a deleted uid. The SDK signs out only at the next token refresh, and
  the re-created profile stays. M38's client fix blocks registration in memory only, which does
  not survive a restart. "Delete Account" again recovers (the server finds nothing, and its
  swallowed `deleteUser` error returns success, L65), but nothing tells the user to do it.
- **Fix**: before calling, persist `pendingDeletionUid` in SharedPreferences excluded from backup.
  While it equals the current uid, block token registration, and at each start or resume call
  `reload()`: "user not found" signs out and clears the marker; a user that still exists clears
  the marker and says the deletion didn't finish; offline keeps it. Run the call in an app-scoped
  job, not `viewModelScope`, and on a client error re-check a few times with delays before
  reporting failure. Backend: M38's `getUser(uid)` check.

#### M44. Another device signed in to the same account can re-create the deleted profile
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed on PROD. A second device's `updateFcmToken` gets
`not-found` and writes nothing (`users.ts:167-183`). Residual: that device stays signed in as the
deleted account until its ID token refresh fails (up to about an hour), and retries `not-found` four
times (L76). Areas A and D.

**Earlier status (10 Dec 2026, `e8ca60a`):** new from the second review; open. Existed before this branch
(M38). The fix is on the backend.
- `PushTokenManager.kt:83-89, 103-114`, `MainActivity.kt:101-107`,
  `AWFFirebaseMessagingService.kt:33`, `AndroidManifest.xml:20-36`; develop `users.ts:156-165`; M38,
  M43.
- **What**: the pending-deletion marker (M43) is local to the device that ran the deletion. A second
  Android device, or iOS or web, still signed in to the account has no marker, so it sends its
  token straight away. On Android that happens from the auth listener on a cold start
  (`MainActivity.kt:101-107`, then `PushTokenManager.kt:83-89`) or from `onNewToken`
  (`AWFFirebaseMessagingService.kt:33`). `onCall` does not check revocation, so the unexpired ID
  token passes, and `updateFcmToken` then `tx.set`s a full profile.

  Rotation: the review's triage set rotation aside because the manifest declares `configChanges`
  at line 35. That line is `TrailerPlayerActivity`'s; `MainActivity` (lines 20-31) declares none.
  A rotation therefore recreates it, and its auth listener sends again (H2). This adds an Android
  trigger without changing the fix.
- **Fix**: backend: in `updateFcmToken`, check that the Auth user exists (`getAuth().getUser(uid)`)
  before creating a missing `users/{uid}`, or never create there (M38). This also closes L69 and
  L71.

#### M45. Competition detail never handles a Firestore listener error: the loader rethrows it as a cancellation
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** new. Area B. Not hit on PROD today; it becomes live when M39's rule fix
ships.
- `CompetitionLoader.kt:43-53` (rethrow at `:46`), `:66-71`; `FirestoreDataSource.kt:91-96`;
  `CompetitionLoaderTest.kt:145, 158, 178`.
- **What**: Firestore 25.1.2's `snapshots()` ends a failed listener by cancelling its producer with a
  `CancellationException` whose cause is the Firestore error (`FirestoreKt$snapshots$1`, confirmed with
  `javap`).
  - kotlinx's `catch` passes that exception to its handler. `CompetitionLoader` then does
    `if (e is CancellationException) throw e`, so `onError` never runs on a device and the job ends
    silently.
  - That the receive side throws the cause to the collector is inferred; L21 records the same
    behaviour end to end.
- **Result**:
  - An error before any data leaves the spinner forever, with no "Competition not available".
  - An error after data leaves the competition frozen, with no message.
- **Why PROD doesn't hit it today**: `54ccd9b` lets any signed-in user read any competition
  (`firestore.rules:106`), so the listener errors only after sign-out, when the screen is already
  gone. Once M39 restricts reads to participants, a notification tapped for a competition the user
  has left would spin forever, which is M10's original bug.
- **Why the tests pass**: they end the fake flow with `RuntimeException`.
- **Fix**: in the `catch`, rethrow only when the collector itself is cancelled
  (`currentCoroutineContext().ensureActive()`), then treat `e.cause ?: e` as the error. Or build the
  flow with `callbackFlow` and `close(exception)`. Add a test that ends the fake flow with
  `CancellationException("…", FirebaseFirestoreException(...))`.

#### M46. The Billing 8.3.0 purchase path has not been run end to end
**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** new; open. This entry records the checks on the H7 upgrade: the billing
review and the orchestrator's device run.
- `BillingRepository.kt` (`queryProductDetailsAsync`, `launchPurchaseFlow`, `queryPurchases`),
  `BillingEntitlement.kt`; product `com.awardswithfriends.competitions`.
- **Device run.** The Samsung, against PROD, signed in with a Google account that owns the product,
  running the minified prodRelease APK re-signed with the debug key.
  - Set-up connects.
  - The purchases query finds the owned purchase in state PURCHASED, so `hasCompetitionsAccess` is
    true and restore works.
  - The product query returns no products, and lists the product as unfetched with status 3
    (`PRODUCT_NOT_FOUND`). The 7.1.1 build also returns none, so the upgrade did not cause this.
  - Likely causes (inferred): Play does not recognise a sideloaded build, or the product is not Active
    in Play Console.
  - **Play Console, read 10 Dec:** the One-time products list for the app is empty ("No results").
    The product is not in the Console, which explains `PRODUCT_NOT_FOUND` on any build. Inferred,
    not checked: the owned purchase the device found dates from when the product existed.
  - PROD's `config/features` has `requiresPaymentForCompetitions: false`, so no user is blocked
    today. Create the product before turning the paywall on.
  - The purchase sheet could not be opened. There are no product details, and an account that owns
    the product never sees the paywall.
- **What is untested on 8.3.0**: loading product details, opening the purchase sheet, a purchase and
  its acknowledgement.
  - If the product query also fails for builds installed from Play, the paywall has no price and its
    Buy button does nothing.
  - That would keep Create and Join locked for new users whenever `requiresPaymentForCompetitions`
    is true.
- **Check before or right after rollout**:
  - In Play Console, create the one-time product (none exists) and make it Active.
  - Add a test account under Settings, License testing, install from the internal testing track, and
    run one test purchase and one restore.
  - Confirm that Policy status shows no Billing Library warning for the new build.
- **Smaller points from the billing review:**
  - H5 and M35 still hold.
  - Billing 8's automatic reconnection (`enableAutoServiceReconnection`) is not adopted.
  - The tests cover neither `toOwnedPurchase` nor the `QueryProductDetailsResult` handling.
    `testImplementation("org.json:json")` would let them build `Purchase` objects.
  - The product-id test cannot catch a mismatch with the Console.

### Low

- **L1** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `AuthRepository.kt:225-235`.
  **Earlier status (9 Dec 2026):** still holds. `AuthRepository.kt:145-155`: `resources.getIdentifier("default_web_client_id", ...)` —
  use `R.string.default_web_client_id` directly; `getIdentifier` returns 0 and then throws if missing.
- **L2** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `AuthViewModel.kt:28-43`.
  **Earlier status (9 Dec 2026):** still holds. `AuthViewModel.kt:34-40`: cancelling the Google Credential Manager sheet surfaces as an
  error snackbar ("activity is cancelled by the user"); treat `GetCredentialCancellationException`
  as a silent no-op. Raw Firebase messages are shown to users elsewhere too.
- **L3** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `EmailSignInScreen.kt:41-47`.
  **Earlier status (9 Dec 2026):** still holds. `EmailSignInScreen.kt:41-47`: no email-format validation, no "forgot password"
  (`sendPasswordResetEmail`) path.
- **L4** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `LoginScreen.kt:95-125`.
  **Earlier status (9 Dec 2026):** still holds. `LoginScreen.kt:111-117`: Google button uses a text "G" rather than the required Google
  branding asset; `ButtonDefaults.buttonColors(containerColor = Color.White)` is invisible on the
  light background border-wise and ignores dark theme.
- **L5** — **Status (10 Dec 2026, `39005f8`):** still holds. Disabled cards keep click semantics (a
  no-op `onClick`); the Invite column and the "Code:" text are bare `clickable`s with small targets;
  the banner's dismiss button is still 32 dp. Cites: `CompetitionCard.kt:35-36, 73-79, 110-117`,
  `AppUpdateBanner.kt:87-90`.
  **Earlier status (9 Dec 2026):** still holds. `CompetitionCard.kt:35-36, 73-79, 110-117`: disabled cards still have click semantics
  (use `enabled = !isDisabled`); the "Invite" column and the "Code:" text are clickable with no
  `role`/ripple and sub-48 dp touch targets; `AppUpdateBanner.kt:87-90` has a 32 dp icon button.
- **L6** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `LeaderboardViewModel.kt:30-31, 103-105`, `LeaderboardScreen.kt:153-171`; backend
  `competitions.ts:134-136, 262-268`.
  **Earlier status (9 Dec 2026):** still holds (backend line reference updated). `LeaderboardViewModel.kt:103-105`: `isCurrentUser` compares `participant.id` with the
  uid; participant documents are keyed by uid (`functions/src/competitions.ts:135`,
  `admin.ts:1178`), but `odUserId` is the explicit field and is the safer comparison. Ties get
  distinct ranks (`LeaderboardScreen.kt:153-171`). `canViewPicks` is `true` while `competition`
  is still null (`LeaderboardViewModel.kt:30-31`).
- **L7** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `CeremoniesScreen.kt:225`,
  `ProfileScreen.kt:145`.
  **Earlier status (9 Dec 2026):** still holds. `CeremoniesScreen.kt:225`: `SimpleDateFormat` is constructed per row per recomposition;
  hoist it (or use `DateTimeFormatter`) and remember it. Same pattern in `ProfileScreen.kt:141`.
- **L8** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `CeremonyRepository.kt:21-22, 63, 67`.
  **Earlier status (9 Dec 2026):** still holds. `CeremonyRepository.kt:21-22`: returns `""` for a signed-out uid and silently queries
  `odUserId == ""`; return `emptyFlow()` instead.
- **L9** — **Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** still holds, with a correction. The worst contrast is in light
  theme, not dark (L82). The pick green is now in `Color.kt`, but the ceremony screen still
  hard-codes orange, green, gold and gray: `CeremonyDetailScreen.kt:211, 215, 337, 342, 358, 367,
  377, 384, 391, 589, 593, 708, 725`, `NomineePosterTile.kt:97`. The other cites below are
  unchanged.
  **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `CeremonyDetailScreen.kt:205, 209, 331, 336, 352, 371, 378, 385, 508, 512, 526, 743, 801, 884, 896, 902`,
  `CeremoniesScreen.kt:197-201`, `CompetitionDetailScreen.kt:470-493`,
  `LeaderboardScreen.kt:416, 426, 516-528`, `CategoryDetailScreen.kt:330, 483-500`,
  `CompetitionCard.kt:139`.
  **Earlier status (9 Dec 2026):** still holds. Hard-coded colours (`Color(0xFFFF9800)`, `Color(0xFF4CAF50)`, `Color.Gray`,
  `Color(0xFFFFF3CD)` in `CategoryDetailScreen.kt:483`) bypass the theme and have poor contrast in
  dark mode; move them to `Color.kt`/`ColorScheme` extensions. (The new sheet uses theme colours
  apart from `Color.White` on the trophy disc, `NotificationPermissionSheet.kt`, `PromptHero`.)
- **L10** — **Status (10 Dec 2026, `39005f8`):** still holds for `serviceScope` (the icon stays
  fixed). `serviceScope` is never cancelled and there is no `onDestroy`. `onNewToken` now starts a
  retry loop of about 22 s in it, and nothing keeps the process alive after the callback returns, so
  a backgrounded process can be killed mid-loop (inferred); the next sign-in transition
  re-registers. Cites: `AWFFirebaseMessagingService.kt:26-38`, `PushTokenManager.kt:76-81`.
  **Earlier status (9 Dec 2026, evening):** partly fixed. The small icon is now the white
  monochrome `R.drawable.ic_notification` (`AWFFirebaseMessagingService.kt:60`), also registered
  as the FCM default. Still open: `serviceScope` (`:25`) is never cancelled (no `onDestroy`).
  Original text: `AWFFirebaseMessagingService.kt:63`: `ic_launcher_foreground` as the notification small
  icon renders as a grey blob on most launchers; add a monochrome `ic_notification` (and register
  it as `default_notification_icon`, see M19). `serviceScope` is never cancelled in `onDestroy`.
- **L11** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `ProfileViewModel.kt:117-125`.
  **Earlier status (9 Dec 2026):** still holds. `ProfileViewModel.kt:74-82`: deprecated `versionCode`; use
  `PackageInfoCompat.getLongVersionCode` or simply `BuildConfig.VERSION_CODE`/`VERSION_NAME`.
- **L12** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `NavGraph.kt:30, 122-123, 203-207`, `MainScreen.kt:67-74`.
  **Earlier status (9 Dec 2026):** still holds (the `LaunchedEffect` is at `MainScreen.kt:67-74`). `MainScreen.kt:50-57`: `requestedTab` round-trips through two callbacks and a
  `LaunchedEffect` to switch tabs; a single `onTabChanged` from `NavGraph` would do.
- **L13** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `Theme.kt:70-74`
  (`statusBarColor` at `:72`).
  **Earlier status (9 Dec 2026):** still holds. `Theme.kt:68-75`: `window.statusBarColor` is deprecated under edge-to-edge
  (`enableEdgeToEdge()` already handles it) and will warn on SDK 35+.
- **L14** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `CompetitionDetailScreen.kt:84-103, 211-286`.
  **Earlier status (9 Dec 2026):** still holds. `CompetitionDetailScreen.kt:82-101`: non-owners get a top-bar "Invite" action while
  owners get an invite card — intentional? CLAUDE.md says share is owner-only.
- **L15** — **Status (10 Dec 2026, `39005f8`):** changed. CLAUDE.md's "Delete Account" now exists;
  "Edit name inline" and "Photo picker" still do not.
  **Earlier status (9 Dec 2026):** still holds. Repo hygiene: `app-icon-512.png` and `feature-graphic.png` (store assets) sit at the
  repo root; `CLAUDE.md` describes screens and models that no longer match the code (Delete
  Account, photo picker, `Vote.competitionId`, `Category.isLocked`, a "Winner Announced"
  notification type, etc.). The untracked `screenshots/notification-prompt/` folder from this
  branch's work should not be committed.
- **L16** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `app/src/dev/google-services.json`, `app/src/prod/google-services.json`.
  **Earlier status (9 Dec 2026):** still holds. `google-services.json` is committed for both flavours. That is normal for Firebase
  (keys are restricted by package/SHA), but make sure the API keys have application
  restrictions enabled in Google Cloud.
- **L17** — **Status (10 Dec 2026, `39005f8`):** fixed (unchanged). Cites:
  `NotificationPermissionSheet.kt:81-97`.
  **Earlier status (9 Dec 2026):** fixed in feature/notification-prompt (found and fixed on
  this branch). `finish()` now runs the action after `sheetState.hide()` in one launch
  (`NotificationPermissionSheet.kt:79-97`). If the hide is cancelled because the sheet left
  composition (the coroutine itself is cancelled), it rethrows and the action does not run; if
  only the hide animation was interrupted by the user grabbing the sheet, the action still runs,
  so the sheet cannot be left with dead buttons (checked on the emulator with
  `animator_duration_scale 10` and a drag mid-hide: "Not now" was still recorded). As found, `finish()` ran the action from
  `invokeOnCompletion`, which also fires on cancellation. A "Turn on" tap followed by a
  recreation or sign-out during the ~300 ms hide could then run the old Activity's
  `onTurnOnNotifications()` against a launcher that was being unregistered.
- **L18** — **Status (10 Dec 2026, `39005f8`):** partly fixed (unchanged). The backup exclusion is
  done; the prefs are still per device, still first read on the main thread, and the debug harness
  still writes them. Cites: `backup_rules.xml:9`, `data_extraction_rules.xml:9, 12`,
  `NotificationPromptStore.kt:21-39`, `MainActivity.kt:257-278`.
  **Earlier status (9 Dec 2026):** partly fixed (found on this branch). The backup part is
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
- **L19** — **Status (10 Dec 2026, `39005f8`):** still holds. `f03dd9f` moved the channel
  description into a string, which still opens with "Winners announced"; develop sends only
  `new_ceremony`, `voting_locked` and `player_joined`. Cites: `res/values/strings.xml:4`; develop
  `admin.ts:3360, 3504`, `competitions.ts:490`.
  **New (9 Dec 2026).** Notification copy outside the sheet still promises pushes the
  backend does not send. The channel description reads "Notifications about competition
  activity, winners, and voting" (`AwardsWithFriendsApp.kt:31`), and CLAUDE.md lists
  "Winner Announced". Only `new_ceremony`, `voting_locked` and `player_joined` exist
  (`functions/src/admin.ts:3204, 3346`, `competitions.ts:480`). Align the channel description
  with the sheet. The sheet's strings are hard-coded English like the rest of the app; moving
  them to `strings.xml` would be the place to start localisation.
- **L20** — **Status (10 Dec 2026, `39005f8`):** partly fixed (mostly fixed; the residual race still
  holds). The gate state starts as `UpToDate` with no "resolved" flag and the prompt uses a plain
  `delay(1_500)`, so a gate snapshot after 1.5 s can follow a briefly shown sheet. The sheet can
  still stack on `InviteBottomSheet` or the paywall. Cites: `AppVersionGateRepository.kt:42`,
  `MainActivity.kt:134-150, 241-255`, `MainScreen.kt:135-140`.
  **Earlier status (9 Dec 2026, after the merge):** mostly fixed. The merge kept the sheet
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

*Low findings added in the full review of 9 Dec 2026 (evening):*

- **L21** — **Status (10 Dec 2026, `39005f8`):** still holds; the inference is confirmed (C).
  Firestore 25.1.2's `snapshots()` ends on a listener error by cancelling with a
  `CancellationException`, so the `.catch`-less config collector stops silently and
  `requiresPayment` keeps its last value for the Activity's life. The paywall still ignores the flag
  (`PaywallViewModel` has no `ConfigRepository`). Cites: `ConfigRepository.kt:13-17`,
  `HomeViewModel.kt:28, 103-109`, `CeremonyDetailViewModel.kt:62-73`, `PaywallViewModel.kt:21-24`,
  `FirestoreDataSource.kt:238-243`.
  *As found (9 Dec, evening):* The paywall ignores the `config/features` flag, and the flag defaults to "paid".
  `ConfigRepository.kt:13-17`, `HomeViewModel.kt:28, 103-109`. `requiresPayment` starts and
  falls back to `true`, and the config collectors have no `.catch` (after a sign-out
  PERMISSION_DENIED the collector ends and the value sticks, inferred). The paywall sells the
  product whatever the flag says. Fix: have the paywall observe the flag; add `.catch` and retry.
- **L22** — **Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** still holds (inferred, not run). The discard check moved into
  `requestDismiss`, which is also the sheet's `onDismissRequest`; "Keep Editing" still only closes
  the dialog. Cites: `CeremonyDetailScreen.kt:437-468` (Keep Editing at `:459`).
  **Status (10 Dec 2026, `39005f8`):** still holds (inferred, not run). Cites:
  `CeremonyDetailScreen.kt:428-457`.
  *As found (9 Dec, evening):* "Keep Editing" in the discard dialog likely leaves an invisible sheet.
  `CeremonyDetailScreen.kt:428-457`. On swipe, scrim tap or Back the sheet is already hidden
  when `onDismissRequest` opens the dialog, and "Keep Editing" never calls `show()`, so an
  invisible sheet window eats touches (inferred). Fix: `confirmValueChange` that blocks Hidden
  while there are changes, or `sheetState.show()` on Keep Editing.
- **L23** — **Status (10 Dec 2026, `39005f8`):** still holds. `pendingPushRoute` is not saved in
  `onSaveInstanceState`, and the comment still points here. Cites:
  `MainActivity.kt:80, 127-129, 173-176, 211-216`.
  *As found (9 Dec, evening):* A push route held while the forced update screen is up is lost on rotation or
  process death. `MainActivity.kt:85, 132-134, 178-181, 216-221`. `pendingPushRoute` is a plain
  field, not saved in `onSaveInstanceState`, and the launch intent is read only when
  `savedInstanceState == null`. The same applies to a screen opened from a push (H1). The comment
  at `:178-181` points here. Fix: save the route (three strings) in the Bundle, or keep it in a
  root ViewModel's `SavedStateHandle`.
- **L24** — **Status (10 Dec 2026, `39005f8`):** still holds. Duplicates are checked against the top
  entry only, and `CeremoniesTab` pops the whole stack. On develop `CeremoniesTab` now comes only
  from a ceremony with no string `year`; on PROD it comes from every ceremony push. Cites:
  `NavGraph.kt:72-79`.
  *As found (9 Dec, evening):* Push routes and the back stack. `NavGraph.kt:53-80`. Duplicates are checked against
  the top entry only, so Comp(A) → Leaderboard(A) → a push for A gives
  `[Home, Comp(A), Leaderboard(A), Comp(A)]`. `CeremoniesTab` pops to `[Home]`, discarding an open
  Create or Join form (on `develop` that is every ceremony push, M5). Fix: move an existing equal
  key to the top; do not clear a form; add `PushRoute` tests.
- **L25** — **Status (10 Dec 2026, `39005f8`):** still holds; there is no
  `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` check. Cites: `MainActivity.kt:125-129`.
  *As found (9 Dec, evening):* A relaunch from recents can replay an old notification tap (inferred). *Seen once
  in the 9 Dec push-tap tests:* after a force-stop, a plain launcher-icon launch reopened the
  screen of an earlier notification-started cold launch. Not reproduced in three further tries
  (in one the relaunch restored saved state, so the launch intent was correctly ignored).
  `MainActivity.kt:132-134`. After a reboot the task's original intent is delivered again without
  saved state. Fix: ignore extras when `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` is set.
- **L26** — **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** still holds, and matters more than written: 1.4.0's
  background pushes used FCM's "Miscellaneous" fallback channel, which 1.5.0 neither reads nor deletes
  (L72). Area A.
  **Earlier status (10 Dec 2026, `39005f8`):** still holds. Startup deletes only
  `competition_updates`; FCM's fallback channel stays. Cites: `AwardsWithFriendsApp.kt:25-42`.
  *As found (9 Dec, evening):* Upgraded installs keep FCM's fallback "Miscellaneous" channel from earlier background
  pushes. `AwardsWithFriendsApp.kt:25-34`. Fix: delete it in `createNotificationChannels()`
  (channel id inferred: `fcm_fallback_notification_channel`).
- **L27** — **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** still holds (partly fixed). Two more mapping traps are in
  L79. Area B.
  **Earlier status (10 Dec 2026, `39005f8`):** partly fixed. Write side fixed in `960f648`: the
  profile write uses `photoUrl` (it wrote `photoURL` before). Read side still holds:
  `Participant.photoURL` and `User.photoURL` are always null, because the backend writes `photoUrl`
  and Firestore's mapper is case-sensitive. Nothing visible breaks today (no Android or iOS screen
  reads either field; Profile's photo comes from Auth), but avatars added later would be null for
  everyone, and existing participant docs are never backfilled. Other drift (`fcmToken`, unwritten
  fields, no `@IgnoreExtraProperties` on `Competition`, `Participant`, `User`, `Vote` or `Ceremony`)
  still holds. Cites: `UserProfileFields.kt:13-14, 47`, `Participant.kt:13`, `User.kt:12-13`,
  `Competition.kt:8-26`, `Vote.kt:6-14`, `LeaderboardScreen.kt:435-503`; backend
  `competitions.ts:115, 253`, `types.ts:14, 75-111`, `triggers.ts:18-20`.
  *As found (9 Dec, evening):* Model keys and fields drift from the backend. `Participant.photoURL` and
  `User.photoURL` vs the backend's `photoUrl`; `User.fcmToken` vs `fcmTokens[]`; `AuthRepository`
  writes `photoURL` (`:139, 150`), so participant photos are likely null for Android users
  (inferred). Unwritten fields: `Participant.odCompetitionId`, `totalVotes`,
  `Competition.participantIds`, `ceremonyName`, `eventType`. No `@IgnoreExtraProperties`, so
  every snapshot logs "No setter/field" warnings (inferred). Note for M11: nothing writes
  `participantIds`, so `whereArrayContains("participantIds", uid)` would return nothing; batch
  `whereIn(documentId, ≤30)` instead.
- **L28** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `LeaderboardScreen.kt:253-261, 302-323`, `LeaderboardViewModel.kt:92`,
  `FirestoreDataSource.kt:189-194`.
  *As found (9 Dec, evening):* The picks sheet hides errors. `LeaderboardScreen.kt:253-261, 324-352`,
  `LeaderboardViewModel.kt:92`. A failed load shows "No Picks", failed categories show an empty
  list, and the competition is re-fetched each time the sheet opens.
- **L29** — **Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** still holds. `CeremonyDetailScreen` also uses `collectAsState`
  (`CeremonyDetailScreen.kt:48`).
  **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `LeaderboardScreen.kt:41, 101-129, 442-448, 479-499, 530-535`,
  `CompetitionDetailScreen.kt:42, 383`, `CategoryDetailScreen.kt:51`.
  *As found (9 Dec, evening):* Leaderboard accessibility. The score is read twice (`LeaderboardScreen.kt:479-499`);
  ranks 4+ are bare numbers (`:530-535`); rows use `Modifier.clickable` on a `Card`
  (`:443-448`); "No one has joined yet" also shows on a load error (`:101-129`);
  `collectAsState` instead of `collectAsStateWithLifecycle` (`LeaderboardScreen.kt:41`,
  `CompetitionDetailScreen.kt:41`, `CategoryDetailScreen.kt:51`); deprecated `Icons.Default.Logout`
  (`CompetitionDetailScreen.kt:373`).
- **L30** — **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** worse. A competition with no `ceremonyYear` and a blank
  `ceremonyId` crashes the app when opened (L78). Area B.
  **Earlier status (10 Dec 2026, `39005f8`):** still holds. The legacy subcollection reads still
  have no matching rule (only `match /ceremonies/{year}`), and `createCompetition` now always writes
  `ceremonyYear` and `event`. `categoriesFlowByCeremonyId` is still called from
  `CompetitionViewModel`. Cites: `FirestoreDataSource.kt:140-160`, `CeremonyRepository.kt:49-58`,
  `CompetitionViewModel.kt:66-78, 100-115`; backend `firestore.rules:79-85`,
  `competitions.ts:37-44, 98-99`.
  *As found (9 Dec, evening):* The legacy `ceremonies/{id}/categories` and `nominees` reads are denied by the rules
  (`FirestoreDataSource.kt:127-146`; only `match /ceremonies/{year}` exists). Every
  backend-created competition has `ceremonyYear`, so the path is dead. Delete it.
- **L31** — **Status (10 Dec 2026, `39005f8`):** still holds (B); worse than written (C). Categories
  with a null `event` show in every ceremony of the year, and the server matches competitions to
  `category.event` strictly, so a vote on one fails with "not in any open competitions" unless the
  user is in a legacy competition with no `event` (whether such competitions exist was not checked).
  Cites: `FirestoreDataSource.kt:125-129`; backend `ceremonyVotes.ts:73-75`, `voting.ts:223-235`,
  `competitions.ts:42-53`.
  *As found (9 Dec, evening):* Categories with no `event` appear in every ceremony of that year and inflate the
  leaderboard's `totalCategories` (`FirestoreDataSource.kt:113-115`; depends on legacy data).
- **L32** — **Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** still holds for the category row and the sheet's winner card,
  which use `Category.winner` (`CeremonyDetailScreen.kt:327, 600`). The grid's tiles mark every
  tied winner (`:537, 641`).
  **Status (10 Dec 2026, `39005f8`):** still holds for the row text and the sheet's winner
  card. The nominee rows (`isCorrectNominee`) and the leaderboard picks sheet
  (`resolvedCorrectNomineeIds`) already handle ties. Cites: `Category.kt:38-40`,
  `CeremonyDetailScreen.kt:321, 519, 652`, `LeaderboardScreen.kt:338-341`.
  *As found (9 Dec, evening):* `Category.winner` ignores tied winners (`Category.kt:38-40` uses only `winnerId`, not
  `correctNomineeIds`), so a tie shows one winner (`CeremonyDetailScreen.kt:321, 519`, inferred).
- **L33** — **Status (10 Dec 2026, `39005f8`):** still holds. The inactive block is only on the Home
  card; detail and leaderboard have no gate, and a `player_joined` push route or an L51 route opens
  the detail with no status check. Cites: `CompetitionCard.kt:32-36`,
  `CompetitionDetailScreen.kt:109-128`, `LeaderboardScreen.kt:90-174`, `NavGraph.kt:54-57, 144-162`.
  *As found (9 Dec, evening):* The inactive-competition block lives only on the Home card (`CompetitionCard.kt:32-36`).
  A push route opens an inactive competition's detail and leaderboard for a non-owner.
- **L34** — **Status (10 Dec 2026, `39005f8`):** still holds; the inference is confirmed (see L21).
  Errors surface as "Error getting Query snapshot", for example "Failed to load votes: Error getting
  Query snapshot". Cites: `CeremoniesViewModel.kt:61-64`, `CeremoniesScreen.kt:33-172`,
  `CeremonyDetailViewModel.kt:106, 118, 130`.
  *As found (9 Dec, evening):* A Ceremonies load error shows as "No ceremonies available yet".
  `CeremoniesViewModel.kt:61-64` sets `error`, which `CeremoniesScreen.kt` never reads. Messages
  shown elsewhere from `e.message` are often the generic "Error getting … snapshot" (inferred).
- **L35** — **Status (10 Dec 2026, `39005f8`):** still holds. The server requires `event` ("Event
  type is required"), and the client omits it when the ceremony has none, so a null-event ceremony
  gets that raw message. There is no name-length cap on the server either, and the picker sorts
  ascending. Cites: `CreateCompetitionViewModel.kt:44-49, 83-84`,
  `CreateCompetitionScreen.kt:137-145, 167, 185`, `FirestoreDataSource.kt:102`,
  `CloudFunctionsDataSource.kt:17-19`; backend `competitions.ts:33-35, 41-44, 96`.
  *As found (9 Dec, evening):* The Create ceremony picker disagrees with the Ceremonies tab and the spec.
  `CreateCompetitionViewModel.kt:44-49, 83-84`, `CreateCompetitionScreen.kt:137-145, 167, 185`.
  Hidden ceremonies are not filtered, the default is the earliest non-completed ceremony (iOS
  sorts descending), items omit the event name, a null `event` is not guarded, the 50-character
  name cap is enforced nowhere, and a response without `inviteCode` gives no feedback.
- **L36** — **Status (10 Dec 2026, `39005f8`):** still holds, with a correction: `L` is valid. The
  server alphabet `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` contains L (its comment says otherwise), so the
  original text's "0/O/1/I/L" should read "0/O/1/I". The client still accepts those and any Unicode
  letter or digit. Cites: `JoinCompetitionViewModel.kt:28, 83-85`; backend `config.ts:14-15`,
  `utils.ts:22-30`.
  *As found (9 Dec, evening):* The invite-code filter accepts characters the server rejects
  (`JoinCompetitionViewModel.kt:28, 83-85`: any Unicode letter or digit, and 0/O/1/I/L). The
  server alphabet is `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` (`functions/src/config.ts:15`).
- **L37** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `HomeScreen.kt:168-183, 320-355`.
  *As found (9 Dec, evening):* Home's empty state shows "No Competitions Joined / Join Competition" on the All
  filter when every competition is hidden or inactive (`HomeScreen.kt:168-183, 321-355`).
- **L38** — **Status (10 Dec 2026, `39005f8`):** still holds. Rotation does not reload the trailer
  (the manifest has `configChanges`), but dark-mode and locale changes do. Cites:
  `TrailerPlayerActivity.kt:84-145` (`WebViewClient()` at `:100`, custom view at `:101-130`, no
  `onRelease`), `AndroidManifest.xml:35`.
  *As found (9 Dec, evening):* Trailer WebView hardening (adds to M6). `TrailerPlayerActivity.kt:92-130`. The
  default `WebViewClient()` keeps every navigation in-app with JavaScript on; there is no
  pause/destroy (audio may continue in the background, inferred); fullscreen never calls
  `onCustomViewHidden` or handles Back. Fix: allow only `youtube.com/embed` in
  `shouldOverrideUrlLoading`, pause and destroy in `onRelease`, handle Back in fullscreen.
- **L39** — **Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** partly fixed. Each nominee tile is now one click target with
  `Role.Button`, a click label that says what the tap does ("Pick this nominee", "Remove your pick"),
  a "Selected" state, and a separate trailer button (`NomineePosterTile.kt:136-152, 191-207`).
  Still open: `CompetitionPromptCard` and `CategoryRow` are a `Card` with `.clickable` and no role
  (`CeremonyDetailScreen.kt:221, 273`).
  **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `CeremonyDetailScreen.kt:212-215, 739-767, 815-846`.
  *As found (9 Dec, evening):* Nominee row accessibility. `CeremonyDetailScreen.kt:212-215, 739-767, 815-846`. One
  nominee is two click targets; selection is a contentDescription, not a state; the trailer
  needs a swipe with no custom action; `CompetitionPromptCard` uses `Card` + `.clickable`.
- **L40** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `BillingRepository.kt:130-141, 163-170`, `PaywallScreen.kt:30-34`, `NavGraph.kt:183-189`.
  *As found (9 Dec, evening):* Billing housekeeping. `BillingRepository.kt:130-141, 168-170`: an empty
  `queryPurchasesAsync` overwrites the flag (could race a just-granted purchase, unlikely); a
  failed acknowledgement is retried only at the next start (within Play's 3-day window); after a
  purchase the paywall returns to Home instead of the Create or Join the user tapped.
- **L41** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `ExampleInstrumentedTest.kt:22`.
  *As found (9 Dec, evening):* `ExampleInstrumentedTest` fails on every dev variant: it asserts the package is
  `com.aamsco.awardswithfriends`, but dev adds `.dev` (`app/build.gradle.kts:66`). Delete it,
  or assert `startsWith`. `ExampleUnitTest` is a `2 + 2` template.
- **L42** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `app/build.gradle.kts:120`,
  `libs.versions.toml:18, 64-67`.
  *As found (9 Dec, evening):* `play-services-auth` is unused (`app/build.gradle.kts:120`, `libs.versions.toml:18, 64`);
  sign-in is Credential Manager only. `credentials` 1.3.0 and `googleid` 1.1.1 are pinned
  inline outside `[versions]` (`:65-67`).
- **L43** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `Routes.kt:3, 11-50`,
  `app/build.gradle.kts:10-17`, `proguard-rules.pro:26-28`.
  *As found (9 Dec, evening):* `@Serializable` in `Routes.kt:3, 11-49` compiles only through a transitive
  `kotlinx-serialization-core`; the plugin is not applied, so the annotations are inert. Apply the
  plugin with H1, or drop them. The serialization rules in `proguard-rules.pro:26-28` serve
  nothing today.
- **L44** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `app/build.gradle.kts:34-55`.
  *As found (9 Dec, evening):* Release builds are silently unsigned without `keystore.properties`, and resources are
  not shrunk (`app/build.gradle.kts:34-55`). The `as String` casts throw an unclear error when a
  key is missing. Fail the release task when signing is not configured; add
  `isShrinkResources = true`.
- **L45** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites:
  `EmailSignInScreen.kt:90, 139, 173, 193-195`, `AuthViewModel.kt:45-77`.
  *As found (9 Dec, evening):* The email address is sent untrimmed (`EmailSignInScreen.kt:90, 139, 173, 193-195`,
  `AuthViewModel.kt:45-77`), so a keyboard-added trailing space returns Firebase's raw "badly
  formatted" error. Trim before validating and sending.
- **L46** — **Status (10 Dec 2026, `39005f8`):** still holds; L62 is the same pattern on the paywall
  and the Create and Join forms. Cites: `EmailSignInScreen.kt:79-84`, `LoginScreen.kt:46-52`.
  *As found (9 Dec, evening):* The auth forms are not scrollable and ignore the keyboard (`EmailSignInScreen.kt:79-84`,
  `LoginScreen.kt:46-52`; inferred, not run). In landscape or at large font scales the submit
  button and toggle can sit behind the keyboard. Add `verticalScroll` and `imePadding()`.
- **L47** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `EmailSignInScreen.kt:88-184`.
  *As found (9 Dec, evening):* No autofill hints on the credential fields (`EmailSignInScreen.kt:88-184`). Add
  `ContentType` semantics (needs the Compose BOM bump in M9).
- **L48** — The base XML theme is light-only (`res/values/themes.xml:4`; `values-night` has only
  colours), so dark mode likely flashes white before Compose's first frame (inferred). Add a
  night theme or a DayNight parent with matching `windowBackground`.
- **L49** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `Color.kt:7, 15`,
  `Theme.kt:16-17, 24-25, 39-40, 47-48`.
  *As found (9 Dec, evening):* Filled buttons fail WCAG AA contrast: white on `#3B82F6` is about 3.7:1 and white on
  `#D97706` about 3.2:1 (`Color.kt:7, 15`, `Theme.kt:16-17, 39-40`). Darken the primary (for
  example `#2563EB`, about 5.2:1) or use dark text.
- **L50** — **Status (10 Dec 2026, `39005f8`):** still holds. The debug harness is exported and
  merged into `prodDebug`, which uses production Firebase. Cites:
  `app/src/debug/AndroidManifest.xml:5-8`, `app/build.gradle.kts:44-71`.
  *As found (9 Dec, evening):* `prodDebug` uses production Firebase, is debuggable and contains the exported debug
  harness (`app/build.gradle.kts:57-63`, `app/src/debug/AndroidManifest.xml:5-8`). Acceptable
  locally; optionally disable the variant or give debug its own `applicationIdSuffix`.
- **L51** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `AndroidManifest.xml:20-25`,
  `MainActivity.kt:128, 222`.
  *As found (9 Dec, evening):* `MainActivity` is exported and acts on push-route extras from any caller
  (`AndroidManifest.xml:20-25`, `MainActivity.kt:133, 223-227`). Any app can deep-link the user
  to an arbitrary competition or ceremony; rules still gate the data. Fix: a non-exported
  trampoline activity, or accept extras only with an FCM marker such as `google.message_id`
  (inferred).
- **L52** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `AndroidManifest.xml:32-36`,
  `TrailerPlayerActivity.kt:147-158`.
  *As found (9 Dec, evening):* `TrailerPlayerActivity` uses `@android:style/Theme.Black.NoTitleBar.Fullscreen`
  (`AndroidManifest.xml:32-36`); at targetSdk 36 the close button (`TrailerPlayerActivity.kt:147-151`)
  can sit under the status bar or cutout (inferred). Use `enableEdgeToEdge()`, hide the bars with
  `WindowInsetsControllerCompat`, pad with `safeDrawingPadding()`.
- **L53** — **Status (10 Dec 2026, `39005f8`):** still holds; there is no Crashlytics. Cites:
  `app/build.gradle.kts:112-117`.
  *As found (9 Dec, evening):* No crash reporting in release (`app/build.gradle.kts:112-117`); with R8 on, crashes are
  visible only in Play vitals. Consider Crashlytics before the notification and update-gate
  changes ship (a product decision).
- **L54** — **Status (10 Dec 2026, `39005f8`):** still holds. Cites: `.gitignore:1-15`,
  `AndroidManifest.xml:18`.
  *As found (9 Dec, evening):* `.gitignore` gaps: it ignores `*.aab` but not `*.apk`, `app/*/release/`,
  `output-metadata.json` or `screenshots/` (`.gitignore:1-15`). `tools:targetApi="31"`
  (`AndroidManifest.xml:18`) is stale but harmless.

*Additions to existing findings from the same review (not new numbers):*
- **M2:** `lastCheckDate` is written only after a successful scrape (`AppUpdateRepository.kt:56`),
  so on dev, or whenever the regex misses, the whole Play page is re-downloaded on every banner
  composition. `updateAvailable` is memory-only (`:23`), so a cold start within 24 h of a
  successful check never shows the banner. `catch (e: Exception)` (`:57`) swallows cancellation.
  `AppUpdateRepository.kt:74` is one more store-URL copy built from `packageName` (M1).
- **M3:** `myVotesFlow()` is evaluated inside `launch` before `.catch` at
  `CompetitionViewModel.kt:101` and `CategoryViewModel.kt:91`, so a sign-out race throws uncaught.
- **M8:** the app keeps no user data worth backing up, so `allowBackup="false"` is the simplest fix.
- **M10:** worse than described. The `.catch` clears `isLoading`, but `competition == null` still
  shows the spinner; a push route now opens this screen directly with possibly deleted ids.
- **M14:** corrections. `categoriesFlowByCeremonyId` has a caller (`CompetitionViewModel.kt:84`);
  `CeremonyRepository.nomineesFlow` is dead. The category route is wired (`NavGraph.kt:150-172`)
  but nothing calls `onNavigateToCategory`, so it is still unreachable; the remaining TODO is
  `NavGraph.kt:200-202`. Also dead: `CompetitionRepository.deleteCompetition` (the backend is
  admin-only), `allVotesFlow`, `CompetitionViewModel.getVotedCount`/`getVotedNomineeName`,
  `CategoryViewModel.canVote`/`hasExistingVote`, `CreateCompetitionViewModel.getSelectedCeremony`,
  `CeremonyDetailUiState.canVote`/`voteSuccess`, `BillingRepository.getCompetitionsProductPrice`
  and the public `products`, `FirestoreDataSource.updateUser`, `HomeViewModel.getFilteredCompetitions`,
  and the empty `di/AppModule.kt`.
- **H8:** `castCeremonyVote` is in `functions/src/voting.ts:162-235`. `CeremonyDetailViewModel`'s
  `canVote` is computed but never read, so payment is gated only at Create and Join. Nothing ties
  a purchase to the Firebase account (no `setObfuscatedAccountId`).
- **H1:** `NavGraph.kt:27, 30` (not `:25, 28`). A screen opened from a push is lost on rotation.
- **L19:** the channel description at `AwardsWithFriendsApp.kt:31` still says "winners".

*Low findings added in the review refresh of 10 Dec 2026:*

- **L55** — Token registration is not ordered against sign-out; an in-flight or waking attempt can
  put the token back. **Status (10 Dec 2026, `f63f3e4`):** narrowed. `signOut()` blocks sends to the
  account from its start and waits up to 2 s for a send under way; waiting retries stop at their
  next check, and every send re-checks inside one lock. Still open: a send on the wire for more
  than 2 s can land after the removal, and `retireToken()` is still not awaited, so a quick
  re-sign-in can still race it. Unit-tested (`TokenRegistrationGuardTest`,
  `RegisterTokenGuardedTest`); on the Samsung Alba's token went 1 to 0 to 1.
  **Earlier status (10 Dec 2026, `39005f8`):** new; all interleavings inferred, not run. Area A.
  - `PushTokenManager.kt:45-81, 90-116`, `RetryWithDelays.kt:23-33`, `AuthRepository.kt:115-125`,
    `MainActivity.kt:101-108, 303-305`; develop `users.ts:145-166, 187-218`.
  - **What**: the retries do stop when another account signs in (the uid check runs after each
    failure and wait). But nothing cancels or serializes registration against removal. Sign-out
    keeps the user signed in for up to 5 s while `removeFcmToken` runs; a retry that wakes then, an
    attempt already in flight, or one started by a recreation (H2) still passes the uid check and
    sends `updateFcmToken` for the old account. On develop (and on PROD once develop ships), if that
    lands after the removal the token is back on the old account and `removed == true` skips
    `retireToken()`, so its pushes keep arriving on the signed-out device until someone else signs
    in there (the H3 symptom). On today's PROD removal always fails, so `retireToken()` always runs
    and a re-added token is dead. `retireToken()` is not awaited either: a quick re-sign-in can
    register the old token to the new account just before `deleteToken()` invalidates it, leaving
    that account without pushes until its next registration. The `shouldRetry` wiring has no test.
  - **Fix**: give `PushTokenManager` a `Mutex` and the current registration `Job`. `signOut()` and
    `deleteAccount()` cancel the job, then take the lock before removing, so an in-flight call
    finishes first; registration re-checks the uid inside the lock. Await `deleteToken()` before
    `signOut()` returns. Test it with a fake `CloudFunctionsDataSource` once M36's dependencies are
    in.
- **L56** — The force-update listener is re-attached only after PERMISSION_DENIED.
  **Status (10 Dec 2026, `39005f8`):** new. Area A.
  - `AppVersionGateRepository.kt:72-93`
  - **What**: Firestore ends a snapshot listener after any error, not only PERMISSION_DENIED
    (inferred from the listener contract). For any other code the error branch returns and leaves a
    dead, non-null `registration`, so `attachListener()` never re-attaches it for the rest of the
    process. A forced or optional update set afterwards is not seen until the next cold start, and
    the current state stays frozen (correct as a fallback, but silent). Rare, because transport
    errors are retried internally.
  - **Fix**: on any error remove the registration and set it to null; re-attach on the next auth
    change (already wired) and optionally on a later resume or with backoff.
- **L57** — Back does nothing at the root, including on the login screen.
  **Status (10 Dec 2026, `39005f8`):** new. Area A.
  - `NavGraph.kt:83-97`
  - **What**: `BackHandler(enabled = backStack.size == 1)` consumes Back whenever the stack has one
    entry. That covers Home and also `[Login]`, so neither a signed-in nor a signed-out user can
    leave the app with Back or the back gesture, though Android expects Back at the root to go to
    the launcher. At targetSdk 36 the predictive back-to-home animation likely never plays either
    (inferred).
  - **Fix**: remove the handler. Nav3 1.0.0's `NavDisplay` enables its own back handling only when
    the scene has previous entries (checked in the bytecode), so the Activity then finishes or
    moves to the back as usual. If staying in the app is wanted, call `moveTaskToBack(true)`.
- **L58** — Clients can create, rewrite and delete competition documents directly.
  **Status (10 Dec 2026, `39005f8`):** new. Area B (backend rules).
  - develop `firestore.rules:109-114`, `competitions.ts:232`, `voting.ts:57, 113-126`,
    `scoring.ts:145-160`; `FirestoreDataSource.kt:72-74`
  - **What**: no client writes competitions directly (Android, iOS and web use callables;
    web-admin writes only `ceremonies`, `eventTypes`, `categories` and `config`, iOS only `users`).
    Yet any signed-in user may `create` a competition whose `createdBy` is themselves, and the owner
    may `update` any field or `delete` it. Setting `"open"` on a locked competition reopens joining
    (not voting: category locks and results are still checked). Changing `ceremonyYear` or `event`
    re-scores every member against another ceremony at the next recalculation (the trigger was not
    traced). Changing `createdBy` moves ownership. A direct delete leaves the participants
    subcollection and `inviteCodes/{code}` behind, so joining fails with "Competition not found"
    and members' Home lists drop it silently. A direct create yields junk with no participant
    record or invite code, not a paywall bypass. Low because the actor can damage only competitions
    they own.
  - **Fix**: `allow create, update, delete: if false` on `competitions/{id}`, or `isAdmin()` if the
    admin site ever needs it.
- **L59** — The ceremony screen's "you can vote" count disagrees with the server's rule.
  **Status (10 Dec 2026, `39005f8`):** new, confirmed by reading. Area C.
  - `CeremonyDetailViewModel.kt:81-90`, `FirestoreDataSource.kt:49-77`,
    `CeremonyDetailScreen.kt:75, 233-237`; backend `ceremonyVotes.ts:53-78`, `voting.ts:223-235`,
    `admin.ts:3537-3570` (`blockParticipant`)
  - **What**: the client counts competitions that `castCeremonyVote` skips: ones where the user's
    participant doc is `blocked` (the Home list does not filter blocked docs either), and matches
    where either side's `event` is null (the client matches loosely, the server strictly). The
    "closed" case is M26. The card then says "You can vote in N active competitions" and the sheet
    offers Submit; if none is really eligible, the vote fails behind the sheet (M34).
  - **Fix**: count with the server's rule (status "open", not blocked, exact event), ideally from
    one shared helper, or have a callable or a participant field report eligibility.
- **L60** — A finishing vote closes whichever category sheet is open, and a listener error reports
  a recorded vote as failed. **Status (10 Dec 2026, `39005f8`):** new, confirmed by reading; minor
  impact. Area C.
  - **Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** still holds. The sheet now keeps an id, so the fix reads
    `if (selectedCategoryId == categoryId)`. Cites: `CeremonyDetailScreen.kt:82, 93, 670`,
    `CeremonyDetailViewModel.kt:150-178`.
  - `CeremonyDetailScreen.kt:83-89, 449-458, 695`, `CeremonyDetailViewModel.kt:150-178` (wait at
    `:157-160`, `catch (e: Exception)` at `:175`)
  - **What**: `onSuccess = { selectedCategory = null }` runs when the callable and the confirmation
    wait of up to 5 s finish. If the user has meanwhile discarded that sheet and opened another
    category, the new sheet vanishes without animation; `isVoting` is global, so the other sheet's
    Submit also shows the spinner. If the confirmation listener errors during the wait, `first {}`
    throws the `CancellationException` described in L21, and `catch (e: Exception)` shows "Error
    getting Query snapshot" although the server recorded the vote.
  - **Fix**: key the completion to the category (`if (selectedCategory?.id == categoryId)`), track
    `votingCategoryId` rather than a global flag, treat the vote as done once the callable returns
    and make the listener wait best-effort, rethrowing `CancellationException` only when the scope
    itself is cancelled.
- **L61** — Create keeps a selected ceremony that has left the list: the field reads "Select a
  ceremony", but Create is enabled and does nothing. **Status (10 Dec 2026, `39005f8`):** new,
  confirmed by reading. Area C.
  - `CreateCompetitionViewModel.kt:44-49` (keeps `selectedCeremonyId` at `:48`), `:64-67, 100-103`;
    `CreateCompetitionScreen.kt:113, 167, 204`
  - **What**: if the selected ceremony becomes "complete" or is deleted, it drops out of
    `ceremonies`, but `selectedCeremonyId` keeps its value. The field shows the placeholder while
    `isFormValid()` is still true, and tapping Create returns at `:66-67` with no message. The
    ViewModel lives for the session (C1), so the next Create after a ceremony ends reaches this.
  - **Fix**: in the collector, drop the selection when its id is no longer in `activeCeremonies`
    (fall back to the default), and have `isFormValid` check that the selected ceremony is found.
- **L62** — The paywall and the Create and Join forms neither scroll nor respond to the keyboard;
  the purchase buttons can be cut off. **Status (10 Dec 2026, `39005f8`):** new, inferred (not
  run). Area C.
  - `PaywallScreen.kt:51-57, 58, 116, 130-178`, `CreateCompetitionScreen.kt:123-127, 196-208`,
    `JoinCompetitionScreen.kt:112-117, 154-166` (no `verticalScroll` or `imePadding` anywhere in
    `ui/home` or `ui/ceremonies`)
  - **What**: the paywall is a fixed `fillMaxSize` column with weight spacers. In phone landscape
    (about 300 dp under the top bar) or at large font scales the content is taller than the screen,
    the spacers collapse, and the error text, "Unlock", "Restore Purchases" and the footnote are laid
    out past the bottom edge, out of reach. On Create and Join the submit button sits under the
    keyboard while typing. The same pattern as L46.
  - **Fix**: `verticalScroll(rememberScrollState())` plus `imePadding()`, or pin the actions in a
    bottom bar as `NotificationPermissionSheet` does.
- **L63** — A disabled or revoked session counted as "deleted", so a deletion that never ran could
  end like a success. **Status (10 Dec 2026, `39005f8`):** fixed in `39005f8`. Area D.
  `isCurrentAccountGone` now counts only `ERROR_USER_NOT_FOUND` as gone, through the pure
  `AccountDeletion.isAccountGoneErrorCode`, with 5 new JVM tests. Residual, by choice: a null
  `currentUser` after a failed call still counts as gone, because the SDK has already signed the
  user out and an error would sit on a Profile screen nobody sees.
  - `AuthRepository.kt:143-161` (`:154, 159`), `AccountDeletion.kt:36-43, 48-57`; firebase-auth
    23.2.0 `zzadr.zza(Status)`: 17005 USER_DISABLED, 17011 USER_NOT_FOUND, 17017 INVALID_USER_TOKEN
    and 17021 USER_TOKEN_EXPIRED all map to `FirebaseAuthInvalidUserException` (confirmed in
    bytecode).
  - **What (as found at `95e948a`)**: `isCurrentAccountGone` returned true for a null `currentUser`
    and for any `FirebaseAuthInvalidUserException`. If the session had been revoked (a password
    change on another device, `revokeRefreshTokens`) or the account disabled, and the cached ID
    token had expired, the callable failed, the SDK signed out, and `AccountDeletion` signed out
    with no error. The user landed on Login as after a real deletion while the account and its data
    remained. Rare, because the SDK usually signs a revoked session out at its proactive refresh;
    the scenario is inferred, the mapping confirmed.
  - **Fix**: done for the error code. D also suggested treating a null `currentUser` after a failed
    call as "unknown" and showing "Sign in again to delete your account"; that part was not taken
    (see the residual).
- **L64** — Deletion keeps the user's id and name or email in `notificationLogs`, and Play's web
  deletion route is missing. **Earlier status (10 Dec 2026, `39005f8`):** new. Area D.
  - **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** still holds; the Play part is now H11. There is still no web
    deletion page, and `landing-page/privacy.html:141` ("Delete your account by contacting support") is
    stale. Area D.
  - develop `users.ts:230-369` (never touches `notificationLogs`), `notifications.ts:113-140`,
    `admin.ts:3320-3336` (`recipientNames.push(displayName || email)`),
    `competitions.ts:281-285, 455-490`; `ProfileScreen.kt:228, 321-323` ("all your data", "all
    associated data")
  - **What**: after a deletion the uid stays in `recipientIds`, the name (or the email, for
    `new_ceremony` sends) in `recipientNames`, and the name in `player_joined` bodies, all in
    `notificationLogs` indefinitely. Play allows retention only for disclosed, legitimate reasons,
    and the in-app copy promises "all your data". Play's Data safety form also needs a web URL where
    users can request deletion without the app; `git grep` finds no deletion page in the web repo
    (the Play Console entry itself was not checked).
  - **Fix**: in `deleteAccount`, scrub or pseudonymise the user's `notificationLogs` entries, or
    disclose the retention and soften the copy. Publish a deletion-request page or form and enter
    its URL in Play Console.
- **L65** — `deleteAccount` reports success when `auth.deleteUser` fails.
  **Earlier status (10 Dec 2026, `39005f8`):** new; known from device testing, confirmed by D. Area D.
  - **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed on PROD. `users.ts:449-461` throws `internal`
    unless the error is `auth/user-not-found`. The client drops the server's message and shows "Check your
    connection" (`ProfileViewModel.kt:88-91`; H10). Area D.
  - develop `users.ts:357-367`, main `users.ts:228-238`; `AccountDeletion.kt:31-45`; develop
    `competitions.ts:63-66, 240-243`, main `competitions.ts:54, 226` ("User profile not found")
  - **What**: the client then signs out as if the deletion were done, and the Auth user survives. A
    later sign-in returns the same uid with no profile, and `onUserCreated` does not fire. On
    develop the first `updateFcmToken` re-creates the profile, but only if an FCM token can be
    fetched. On PROD `updateFcmToken` only updates and email sign-in never writes a profile
    (`AuthRepository.kt:99-102`), so Create and Join fail with "User profile not found" from then
    on. Swallowing the error is also what lets a retry after an interrupted deletion succeed (M43),
    so treat it as a failure only when the user still exists.
  - **Fix**: throw when `deleteUser` fails with anything other than `auth/user-not-found`.
    Optionally run the profile fill (`saveProfileThenRegisterToken`) on every sign-in, email
    included; it fills only missing fields, so it is safe there.
- **L66** — Profile shows "User" and no photo for email sign-ups.
  **Earlier status (10 Dec 2026, `39005f8`):** new; known from device testing, confirmed by D. Area D.
  - **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** still holds. Seen on the Samsung with the 1.5.0
    prodRelease build against PROD: the Profile name is blank for an account with no Auth display name.
    Area D.
  - `ProfileScreen.kt:82, 103` (reads `FirebaseUser.displayName`/`photoUrl`),
    `AuthRepository.kt:104-111, 200-223` (writes only Firestore, never `updateProfile`)
  - **What**: email accounts have no Auth display name, so the header shows "User", and the name the
    app wrote to `users/{uid}` (the email prefix) is never shown on Android.
  - **Fix**: at sign-up also call
    `user.updateProfile(userProfileChangeRequest { displayName = UserProfileFields.defaultDisplayName(...) })`,
    or have Profile read the owner-readable `users/{uid}`.
- **L67** — The client could overwrite the backend's `createdAt`, using the device clock.
  **Status (10 Dec 2026, `39005f8`):** fixed in `39005f8`. Area D. `createdAt` (written only when
  the server read found no document) and `updatedAt` are now `FieldValue.serverTimestamp()`; device
  run t6 stored both in server time. Residual: when the backend created the document between the
  read and the write, `createdAt` still moves by the gap between the two writes, about a second.
  - `AuthRepository.kt:212-215`; develop `users.ts:63-67, 82-84, 156-165`; main `users.ts:39, 43`
  - **What (as found at `95e948a`)**: `createdAt = Timestamp.now()` was added whenever the server read
    found no document. If the backend created the document before the merge landed, its server
    timestamp was replaced by the device's clock time: about 2 s earlier in run t4, and more on a
    wrong clock.
  - **Fix**: done with server timestamps. D's fuller fix, not writing `createdAt` from the client at
    all, would remove the residual: every backend path that creates the document already sets it,
    and develop's `onUserCreated` fills it when the client created the document first.
- **L68** — The DEV banner covers the top app bar's title on dev builds.
  **Status (10 Dec 2026, `39005f8`):** new. The orchestrator's device observation on the Samsung;
  dev builds only.
  - `MainActivity.kt:195-197, 314-326` (`DevEnvironmentBanner`: full width, `statusBarsPadding()`,
    drawn over the nav graph); `app/build.gradle.kts:60, 68` (`IS_DEV_ENV`)
  - **What**: on the dev build the orange "DEV FIREBASE" banner sits over the screen title in the
    top app bar, so the title is covered while testing. The prod flavour does not show it.
  - **Fix**: keep the banner inside the status-bar inset (for example a thin strip or a corner
    label), or pad the app content below it on dev builds.

*Low findings from the second review of `e8ca60a` (10 Dec 2026), all open:*

- **L69** — A kill straight after a successful deletion can bring back the deleted session with no
  block. **Earlier status (10 Dec 2026, `e8ca60a`):** new; open. The window is milliseconds.
  - **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** partly fixed. On PROD the profile can no longer come
    back (`users.ts:167-183`). Residual: the restored session gets `not-found` four times (L76) and stays
    signed in as the deleted account until its ID token refresh fails (up to about an hour). Areas A
    and D.
  - `AccountDeletion.kt:58-59`, `PendingDeletionResolver.kt:120-121`, `PendingDeletionPrefs.kt`;
    firebase-auth 23.2.0 `zzby.zza`.
  - **What**: on success the app calls `signOutLocally()` and then `endTokenBlock()`. The marker is
    cleared with `commit()`, at once. Firebase Auth writes its sign-out with `remove` then
    `apply()`, which is queued for about 100 ms. A hard kill in that gap leaves the deleted user's
    session on disk with no marker, so the next launch sends the token and develop re-creates the
    profile (M38). The resolver's "gone" branch (`PendingDeletionResolver.kt:120-121`) has the same
    order.
  - **Fix**: the backend check (M38, M44). On the client, leave the marker after a successful
    deletion and let the next start clear it: a restored session is then found gone and signed
    out.
- **L70** — A Delete retried during a re-check round can end that round still blocked. The
  account then sends no token until the next start or sign-in. **Status (10 Dec 2026,
  `e8ca60a`):** new; open.
  - `PushTokenManager.kt:103-114, 139-152`, `PendingDeletionResolver.kt:53, 145-151`.
  - **What**: a failed Delete starts a re-check round. A second Delete that also fails joins the
    active round: `PushTokenManager.kt:139-152` reuses the running `Deferred`. The round's delays
    (330 s in all, `PendingDeletionResolver.kt:53`) count from the round's own start (`:145-151`),
    not from the new marker. Its last check can therefore find the account still there with less
    than 300 s since the new start, and end STILL_PENDING. The same happens when the phone is
    offline for the whole round.
    - The account still exists, but sends stay blocked until the next Activity creation or
      sign-in.
    - `onNewToken` is dropped silently meanwhile (`registerToken`, `PushTokenManager.kt:103-114`).
    - Only a token that rotates in that gap is lost; the server keeps the old one.
  - **Fix**: start a new round when the marker changes, or schedule another round when one ends
    STILL_PENDING. Log a blocked `onNewToken`.
- **L71** — The resolver erases the block when nobody is signed in, so a quick sign-out and
  sign-in during a running deletion can re-create the profile. **Earlier status (10 Dec 2026,
  `e8ca60a`):** new; open.
  - **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** partly fixed. On PROD the re-creation is closed: the
    profile is refused (`users.ts:167-183`) or removed by the final delete (`:468`). The client still
    clears the marker when nobody is signed in (`PendingDeletionResolver.kt:69, 109-116`), which is now
    harmless. Areas A and D.
  - `PendingDeletionResolver.kt:69, 109-116`, `PushTokenManager.kt:83-89`.
  - **What**: `decide` returns CLEAR when nobody is signed in (`:69`), and `resolveOnce` then
    clears the marker (`:109-116`). The scenario:
    1. A Delete gets an early client error while the server is still running.
    2. The user signs out and straight back in to the same account by email. This works because
       the server deletes the Auth user last.
    3. A re-check that runs while nobody is signed in clears the block.
    4. The sign-in sends with `settleFirst=false`. If that lands after the server deletes
       `users/{uid}`, it re-creates the profile.

    It needs a sign-out and sign-in within the server's remaining run time.
  - **Fix**: the backend check (M38, M44). On the client, keep the marker while nobody is signed
    in. Clear it only on "gone", after the window, or when a different account signs in.

*Low findings from the release review of `d7fe528` (10 Dec 2026), all open:*

- **L72** — The block carried over from 1.4.0 ignores the channel that 1.4.0's background pushes
  used. **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** new. Area A.
  - 1.5.0: `AwardsWithFriendsApp.kt:30-34, 41`, `util/NotificationChannels.kt:29-34`.
  - 1.4.0 (`ffda97f`): the manifest has no `default_notification_channel_id`.
  - Old PROD backend `main`: `notifications.ts:55` names no channel.
  - FCM 24.1.0: `CommonNotificationBuilder.getOrCreateChannel`.
  - **What**: on 1.4.0 every push shown in the background (the usual case) went to FCM's
    "Miscellaneous" fallback channel. Only foreground pushes used "Competition Updates". 1.5.0 copies
    a block or a lower importance into `awards_alerts` only from `competition_updates`.
  - **Failure**: a user who turned off "Miscellaneous" on 1.4.0 updates. `awards_alerts` is created
    at HIGH, and the pushes they turned off come back as heads-up banners. Settings still shows the
    orphaned "Miscellaneous" as Off (L26).
  - The PROD-ran-`main` premise and the long-press path are inferred. The channel facts were checked
    in the manifest, the backend and the SDK bytecode.
  - **Fix**: also read `fcm_fallback_notification_channel` in `createNotificationChannels()`.
    - Carry over the lower importance of the two when either is below DEFAULT, then delete both
      (this fixes L26).
    - Make `importanceForAlerts` take both values, and add the cases to `NotificationChannelsTest`.
- **L73** — Ceremony dates show one day early west of UTC, and can disagree with their year group.
  **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** new. Area C.
  - `CeremoniesScreen.kt:412-419`; `CeremonyYearGrouping.kt:48`.
  - **How dates are stored**: at UTC midnight (the web admin's `type="date"` through
    `new Date("YYYY-MM-DD")`; `import.ts` and the `admin.ts` seeders do the same).
  - **What**: the row formats the date in the device's zone, while the grouping reads it in UTC.
    - The Golden Globes stored for "2026-01-11" reads "Jan 10, 2026" anywhere in the Americas.
    - A ceremony on "2027-01-01" reads "Dec 31, 2026" under the 2027 heading.
  - **Scope**: the row has been wrong since before this release (iOS has the same row bug). The
    grouping makes it visible.
  - **Severity**: Low, assuming few users are west of UTC. Re-rate it to Medium if the Americas
    matter.
  - **Fix**: format in UTC (`timeZone = TimeZone.getTimeZone("UTC")`, or a remembered
    `DateTimeFormatter` at `ZoneOffset.UTC`, which also closes L7). Do the same on iOS.
- **L74** — East of UTC, a past-season year closes on the day its last ceremony airs. **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** new.
  Area C.
  - `CeremonyYearGrouping.kt:48-51, 64`; `CeremoniesScreen.kt:66-70`; `CeremonyYearGroupingTest.kt:268-286`
    (only zones behind UTC are tested).
  - **What**: "upcoming" compares the ceremony's UTC day with the device's local date and ignores
    `status`.
    - In UTC+11, a US-evening show stored as day D has its year closed about 11 hours before it
      starts. An example is the Emmys at 8 pm ET, about D+1 00:00Z.
    - It applies only to a year below the season year that has no other upcoming ceremony. From
      1 July that is the current calendar year: for example the Emmys or European Film Awards
      2026, seen after 1 July 2026.
    - On the day Australian users follow it live, that ceremony is folded into a collapsed
      "Previous seasons" card.
  - **Parity**: iOS `83f0e38` has the same rule.
  - **Fix (both apps)**: keep a year open while any of its ceremonies is `upcoming` or `live`, or
    allow a day of grace. Add a UTC+11 test.
- **L75** — A category with duplicate or missing nominee ids crashes the ceremony sheet. **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** new;
  inferred, data-dependent, and it existed before this release. Area C.
  - **Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** fixed for the crash. The grid keys each nominee by its id, or by
    index and id when ids repeat or are blank (`CeremonyDetailScreen.kt:505-516, 632-635`), tested
    by `NomineePosterGridTest.kt:276-302`. Two nominees with the same id still share a pick (L81).
  - `CeremonyDetailScreen.kt:645-648` (`items(category.nominees, key = { it.id })`), `Nominee.kt:8`
    (`id` defaults to `""`).
  - **What**: `LazyColumn` throws "Key … was already used" when two nominees share an id, or when
    two have none.
    - `import.ts` rejects duplicates (`:251-258`), and the web admin uses `crypto.randomUUID()`.
    - The older seeding callables slug and truncate ids to 50 characters with no duplicate check
      (`admin.ts:1808-1824, 3237-3243`).
    - PROD data was not checked.
  - **Fix**: key on the index and the id (`itemsIndexed`), or remove duplicates before display.
    Optionally run a one-off PROD query for duplicate or empty nominee ids.
- **L76** — `updateFcmToken`'s new `not-found` is retried like a network error and never acted on.
  **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** new. Area D.
  - `PushTokenManager.kt:62-70, 103-114, 210`, `RetryWithDelays.kt:28-37`; backend
    `users.ts:177-179`.
  - **What**: a session whose Auth user is gone (M44's second device, L69, M43 edge cases) gets
    `not-found`. The client retries it 4 times over about 22 s, then logs and gives up.
    - It never checks the account or signs out.
    - The device stays on Home as the deleted account until its ID token refresh fails (up to about
      an hour).
    - Create and Join fail with server errors there.
    - Nothing is re-created, and at most 4 calls are made per trigger.
  - **Fix**: treat `FirebaseFunctionsException.Code.NOT_FOUND` as final in `registerTokenGuarded`.
    Then run `checkAccountStillExists`, and sign out locally on `GONE`.
- **L77** — The keystore passwords are in the public repo's history. **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** new. Area D. Severity: Low
  (security hygiene).
  - `.gitignore:13-15`. `app/keystore.properties` was committed in the initial commit `6a4071f`
    and removed in `6a7bbdc`.
  - **What**: the file holds the store and key passwords (values not printed in this review).
    - `6a4071f` is on `github/main`, and `gh` reports `ajonno/awards-with-friends-android` as
      public.
    - No keystore binary is anywhere in the history, so the passwords alone cannot sign a build.
    - Whether they are the current passwords was not checked.
    - The 1.5.0 AAB is signed with the upload key, the same certificate as 1.4.0, so under Play App
      Signing this is the resettable upload key (inferred).
  - **Fix**: request an upload-key reset in Play Console with a new keystore and new passwords, and
    treat the old passwords as public. A history rewrite does little now that the repo is public.
- **L78** — Opening a competition whose document has no `ceremonyYear` crashes the app. **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** new.
  Area B.
  - `CompetitionViewModel.kt:74-78, 100-102`, `FirestoreDataSource.kt:140-147`, `Competition.kt:12-13`.
  - **What**: the legacy path calls `collection("ceremonies").document("")`, because no backend
    writer sets `ceremonyId`.
    - That throws `IllegalArgumentException` (confirmed with `javap`) while the flow is being built
      inside `viewModelScope.launch`, before `.catch` is attached, so the app crashes.
    - No backend path writes such a document.
    - L58 does let an owner rewrite their own competition, and a manual edit would do the same.
  - **Fix**: delete the legacy path (L30). At minimum, skip it when `ceremonyId` is blank and show
    the error state.
- **L79** — Two model-mapping traps in unused code. **Status (10 Dec 2026, release 1.5.0, `d7fe528`):** new; latent. Area B.
  - `User.kt:8-9` with `UserProfileFields.kt:44`; `Vote.kt:13`.
  - **What**:
    - `User`'s `@DocumentId val uid` clashes with the `uid` field the app writes into `users/{uid}`.
      Firestore then throws "cannot apply @DocumentId" on every read, so wiring up
      `userFlow`/`currentUserFlow` (dead today, M14) would fail.
    - `Vote.isCorrect` maps to the property "correct", so the stored `isCorrect` is never filled in.
      Both were confirmed in the Firestore mapper's bytecode.
  - **Fix**:
    - Drop `@DocumentId` from `User.uid`, or stop writing `uid`.
    - Rename the Vote property with `@get:PropertyName("isCorrect")`/`@set:` on a `var`, or delete
      it.
- **L80** — The grid tests never load a poster that fails or arrives slowly. **Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):**
  new. Area C.
  - `NomineePosterGridTest.kt:107-116, 420-451`; untested code at `NomineePosterTile.kt:270-305`.
  - **What**: every test uses a fake Coil interceptor that always returns a bitmap as a
    memory-cache hit. Decode size is tested (`:305-316`), but these are not:
    - the placeholder icon after a failed load, or for a nominee with no image URL;
    - the crossfade, because a memory-cache hit skips it.
    The placeholder icon has no content description, so only a pixel check can see it.
  - **Fix**: add a test whose interceptor returns an `ErrorResult`, and check that the placeholder
    pixels show; do the same for the empty-URL nominee.
- **L81** — Two nominees with the same id both show as picked and answer the same tap. **Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):**
  new; data-dependent. Area C.
  - `CeremonyDetailScreen.kt:640-642`, `NomineePick.kt:53-82`, `Nominee.kt:8`.
  - **What**: since L75's fix the sheet no longer crashes on a repeated id, but the pick is stored
    by id, so both tiles draw the border and tick, and either tap changes both. A vote for that id
    is ambiguous on the server too. No current data has repeated ids (L75).
  - **Fix**: drop repeated and blank ids before display and log them, or reject them at import
    (L75's backend fix).
- **L82** — In light theme the gold "Winner" text and the orange locked banner are hard to read.
  **Status (11 Dec 2026, nominee poster grid, `d9d1f9a`):** new; worse than L9 says. Area C.
  - `NomineePosterTile.kt:97, 232-258`, `CeremonyDetailScreen.kt:589, 593, 708, 725`.
  - **What**: `#FFD700` text on its 20% gold badge in light theme is about 1.2:1, and `#FF9800` on the
    light surface is about 2:1 (computed, not measured on a device). WCAG AA asks for 4.5:1 for
    text of this size. In dark theme both pass. The gold treatment was kept on purpose, so the fix
    should keep the gold fill and icon.
  - **Fix**: use a darker gold and orange for text in light theme (for example `#8A6D00` and
    `#B35C00`), and put the theme colours in `Color.kt` (L9).
  - **Status (12 Dec 2026):** fixed.
    - `Color.kt` now holds `WinnerGold` (`#FFD700`), `WinnerGoldTextLight` (`#7A5F00`), `LockedOrange`
      (`#FF9800`) and `LockedOrangeLight` (`#A35200`). They are darker than the suggested shades:
      `#B35C00` is about 4.3:1 on the sheet's default `surfaceContainerLow`, so it fails.
    - `winnerGoldText()` and `lockedOrange()` (`NomineePosterTile.kt`) pick the colour by theme, the
      same way `pickGreen()` does. The tile's "Winner" text and the sheet's locked banner (icon and
      text) use them.
    - The gold fills and trophy icons keep `WinnerGold`.
    - Tests: `StatusTextContrastTest` (6) checks at least 4.5:1 against the sheet, surface and
      background in both themes, with the badge drawn over the winner tile's tint.
      `StatusTextColorsTest` (2) checks the theme switch.
    - Results: 275 unit tests pass in all four variants, and lint has 0 errors.
    - Still open under L9: the ceremony screen's orange "join" prompt text (`CeremonyDetailScreen.kt:211-216`)
      and the other literal gold and orange icon tints.

---

## 3. Recommended next steps (priority order)

*Added 11 Dec (nominee poster grid):*
- Run the poster grid on a device in light and dark theme before release; it was only rendered
  under Robolectric. When the iOS branch is pushed, compare the column width, spacing and poster
  ratio with it.
- ~~Fix the light-theme contrast of "Winner" and the locked banner (L82)~~ Done 12 Dec. The rest of L9 is still open.
- Add failed-load and empty-URL poster tests (L80).

*Added 10 Dec (release 1.5.0):*
- **Before or with the 1.5.0 rollout (Play Console and PROD, not code):**
  - Fix the Data safety form and add a web account-deletion URL (H11, L64).
  - Create the in-app product (the Console has none) before the paywall is turned on, run one
    license-tester purchase and restore from the internal track, and check that the Billing 8
    issue leaves Policy status once 19 is approved (M46, H7).
  - Delete one throwaway account on the 1.5.0 PROD build against PROD (H10). *Done on 10 Dec.*
  - 19 (1.5.0) was sent for review on 10 Dec. Managed publishing is on, so publish it from
    Publishing overview once approved.
  - Declare the developer account's trader status by 1 Feb 2027.
- **Reset the upload key** and treat the old keystore passwords as public (L77).
- **Next app release:**
  - Fix M45 before tightening the competition read rules (M39).
  - Give `deleteAccount()` a client timeout above 120 s, and show the server's messages (H10, L65).
  - Treat `not-found` from `updateFcmToken` as final (L76).
  - Carry over a block from the "Miscellaneous" channel (L72, L26).
  - Format ceremony dates in UTC (L73).
- **Backend:** move other players' picks behind a callable before results (M30).

*Added 10 Dec:*
- **Upgrade Play Billing to 8.x (H7).** Release blocker: Play should refuse updates built with
  7.1.1. Fix H5's stuck purchase state in the same change. *Done in `d7fe528` (8.3.0); H5 is still
  open.*
- **Ship develop's backend (`126e141`) to PROD with `scripts/deploy-backend.mjs`.** Release
  blocker. The script deploys the rules before the functions and stops if the rules fail; never
  use `firebase deploy --only functions` (M24). This completes M23, H3, M5 and M24 on PROD and
  opens the pre-login force-update gate there. *Done: PROD runs `54ccd9b` since 10 Dec.*
- **Fix the backend `deleteAccount` (H10, L65) and `updateFcmToken` (M38).** Release blocker for
  H10: move the cleanup to a retried `auth.user().onDelete` trigger or a collection-group query,
  set matching timeouts on server and client, throw when `deleteUser` fails, and refuse to
  re-create a profile whose Auth user is gone. M38 comes from develop's create branch, which PROD
  does not have yet, so ideally fix it in the same PROD deploy. The same check closes M44, L69 and
  L71. *Done on PROD in `54ccd9b`, except the client timeout and message (H10).*
- **Stop the back-stack crashes (M28, M41).** Pop only when the caller's entry is still on top,
  and route the leave's `onSuccess` through the same guard.
- **Tighten the security rules (M39, M30, L58).** Competitions and participants readable only by
  members or admins, `inviteCodes` unreadable, picks readable only by their owner, and no direct
  client writes to competitions. Check iOS's direct reads first.
- **Fix ViewModel scoping (C1, C2).** This also clears H4, M27, M40 and M42. Until then, reset the
  leaderboard and ceremony ViewModels on a new id or account.
- **Then the other High findings:** H1 (state lost on rotation), H2's remainder (register once
  per process, not per Activity) and H8 (server-side entitlement).
- **Make deletion robust (M43, L55, L64).** Persist a pending-deletion marker, cancel and
  serialize token registration around sign-out and deletion, scrub or disclose `notificationLogs`,
  and publish a web deletion route for Play. *(10 Dec, `f63f3e4`: the marker and the blocking of
  token sends around deletion and sign-out are done in the app. Open: await `deleteToken()`,
  tell the user when an interrupted deletion did not finish, M38's backend check, and L64. The
  second review of `e8ca60a` adds M44 and L69-L71; the backend check closes M44, L69 and L71.)*
- **Finish the push lifecycle (M20, M21, M22).** Check `awards_alerts` in the Profile row, retry
  the retire after an offline sign-out, and clear the tray and the pending route on sign-out and
  deletion.
- **Then the other Medium findings**, starting with M26 and M34 (votes offered that the server
  refuses), M33 and M35.
- **Then the Lows**, starting with L66 (Profile shows "User" for email sign-ups) and L57 (Back does
  nothing at the root).

*Added 9 Dec (evening), before the existing list:*
- **Deploy the backend push fixes together (M24, H3, M5).** Ship `fix/users-read-private`
  with or before `fix/push-notifications`, never the latter alone. Until then every Android
  sign-out against that backend waits up to 5 s and ceremony taps open only the Ceremonies tab.
- **Unblock sign-out (H9).** Reset `isSigningOut` in a `finally`, keep a progress state until
  `signOut()` returns. *(Done, 10 Dec: fixed in `1b49551`.)*
- **Finish the push lifecycle (M20, M21, M22, M23).** Count a blocked channel as Off, retry the
  token retire after an offline sign-out, clear the tray and the pending route on sign-out, and
  merge rather than overwrite the user document.
  *(10 Dec: the M23 part is done in the app and on DEV, `960f648` and `b3f3171`; PROD needs
  develop's backend. M20, M21 and M22 are still open.)*
- **Lock down picks (M30)** in `firestore.rules`.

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
   *10 Dec: in-app account deletion is done in the app (H6). The backend still needs H10, L65
   and M38, and M43 and L64 remain open.* *(Later on 10 Dec, `f63f3e4`: M43 is fixed in the app.)*
8. **Dependencies (M9)**: new Compose BOM, non-KTX Firebase artifacts, Coil 3, Kotlin/Hilt bumps,
   `compilerOptions`, Gradle caching.
9. **Consolidate update prompts (M2, M1)**: the gate is now merged, so retire the Play Store
   scraper in favour of the `config/appVersions` gate (optionally with a `latestVersion` field)
   and centralise store links and share copy. The `MainActivity` merge described in L20 is done.
10. **Delete dead code (M14, M15)** and add the first ViewModel/repository tests (M16).

### Note on the force-update gate (merged from develop)

**Status (10 Dec 2026, release 1.5.0, `d7fe528`):** fixed on PROD by reading. `54ccd9b` has
`match /config/appVersions { allow read: if true; }` (`firestore.rules:193-196`), so the pre-login
listener is no longer denied. On 10 Dec PROD had no `config/appVersions` document (an unauthenticated
REST read returned 404), so the gate fails open and 1.5.0 is not blocked. The live PROD check below
has not been repeated, the `PERMISSION_DENIED` re-attach is untested, and L56 is open. Force update
waits until both new builds (Android 1.5.0 and iOS) are live. Area A.

**Earlier status (10 Dec 2026, `39005f8`):** changed. develop has the public-read rule for
`config/appVersions`, and DEV was checked end to end on 9 Dec (below). PROD still allows only
authenticated reads of `config/*`, so the pre-login gate is still denied on PROD until develop's
rules are deployed. The `PERMISSION_DENIED` re-attach path is still untested, and other listener
errors are not re-attached at all (L56). Cites: `AppVersionGateRepository.kt:64-93`; develop
`firestore.rules:193-196`; main `firestore.rules:149-151`.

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
