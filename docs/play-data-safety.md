# Google Play Data safety answers (draft, 10 Dec 2026)

Draft answers for **Play Console → Policy and programs → App content → Data safety → Manage**,
for Awards With Friends (Android, `com.aamsco.awardswithfriends`). They fix CODE_REVIEW.md H11.
The form still says "App doesn't collect or share data" (last edited 8 Feb 2026), which isn't true.

Nothing here has been entered in Play Console. Once saved, the change appears in Publishing overview
and has to be sent for review like a release.

## How the answers were worked out

- **The app's own data** (read from the code at `d7fe528`):
  - On sign-up or sign-in, the app writes `users/{uid}`: the Firebase user ID, email, display name
    and, for Google sign-in, the Google profile photo link. Users can change their name in Profile.
  - Callables send:
    - competition names and invite codes;
    - picks (`castVote`, `castCeremonyVote`);
    - the push token (`updateFcmToken`, `removeFcmToken`).
  - Nothing about purchases leaves the device. Play Billing checks them on the phone.
  - There is no Analytics, Crashlytics, ads SDK or location access.
- **Firebase SDKs** (Firebase's guidance for the Data safety section):
  - Authentication collects the email, name and a user ID, plus IP addresses "to provide added
    security and prevent abuse".
  - Cloud Functions collects the caller's IP address and the push token.
  - Cloud Messaging and Installations collect a per-install ID.
  - Firestore collects only what the app stores.
  - All of it is "encrypted in transit using HTTPS".
- **Not "shared":**
  - Firebase processes the data for us as a service provider.
  - Other players see your name and picks only because you joined their competition. Play doesn't
    count a transfer the user starts and expects as sharing.

## Section 1: Data collection and security

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **Yes** |
| Is all of the user data collected by your app encrypted in transit? | **Yes** |
| Which methods of account creation does your app support? | **Username and password**, and **OAuth** (Google sign-in) |
| Delete account URL | `https://awardswithfriends-landing.web.app/delete-account.html` (the new page; deploy it first) |
| Do you provide a way for users to request that some or all of their data is deleted, without requiring them to delete their account? | **No** |

## Section 2: Data types

Tick only these. For each, the answers are: collected **yes**, shared **no**, processed ephemerally
**no**.

| Category → data type | What it is in the app | Required or optional | Purposes |
|---|---|---|---|
| Personal info → **Name** | Display name | Required | App functionality, Account management |
| Personal info → **Email address** | Sign-in email | Required | App functionality, Account management |
| Personal info → **User IDs** | Firebase user ID | Required | App functionality, Account management |
| Personal info → **Other info** | Google profile photo link (Google sign-in only) | Optional | App functionality |
| App activity → **Other user-generated content** | Competitions created, competition names, picks | Optional | App functionality |
| Device or other IDs → **Device or other IDs** | Push notification token, Firebase installation ID | Required | App functionality |

Notes:
- **Other info (photo link):** this is a judgment call. The app stores a link to the Google profile
  photo, not the photo itself. Including it is the safer choice, and it matches the privacy policy's
  "profile picture".
- **Optional for user content:** people can browse ceremonies without creating or joining a
  competition or making picks.
- **IP addresses:** Firebase sees them for security and to run functions. Play has no separate IP
  address type, and nothing uses the address to work out a location, so **Approximate location**
  stays unticked.

Leave everything else unticked:
- location;
- financial info, including purchase history, which Google Play handles;
- health and fitness;
- messages;
- photos and videos;
- audio;
- files and docs;
- calendar;
- contacts;
- web browsing;
- app info and performance (there is no crash reporting);
- the other App activity types (app interactions, in-app search, installed apps, other actions).

## Section 3: Security practices shown on the listing

- Data is encrypted in transit: **yes**.
- You can request that data be deleted: **yes** (in the app, and at the URL above).
- Committed to follow the Play Families Policy: **no** (the app isn't aimed at children).
- Independent security review: **no**.

## What the listing will then say (roughly)

- Data collected:
  - Personal info: name, email address, user IDs, other info;
  - App activity: other user-generated content;
  - Device or other IDs.
- No data shared with third parties.
- Data is encrypted in transit, and you can request that data be deleted.

## Before you enter these

1. **Deploy the deletion page.** It is drafted on `feature/account-deletion-page` in
   `~/src-react/awardswithfriends`. Play checks that the URL loads.
2. **Pick the support email.** `awardswithfriends.com` is no longer registered (the .com registry
   returns "No match"), so mail to `support@awardswithfriends.com` can't be delivered.
   - The draft page uses `techsupport@aamscoapps.com`, the contact already on the Play listing.
   - If you register the domain again and set up its mail, change the page back.
   - The privacy policy and homepage still give the old address.
3. **Handle emailed requests.** In-app deletion is automatic. A request by email needs someone to
   run the same cleanup as `deleteAccount` for that user. The backend has no admin tool for this
   yet. Deleting the user in the Firebase console removes only the sign-in, not their data.
