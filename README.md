# FoodConnect — Surplus Food Rescue & Donation Android App

FoodConnect is a production-style Android application built in **Java and XML (Material Design 3)** using **MVVM architecture**, **Firebase Authentication**, and **Cloud Firestore** (no Firebase Storage required) to connect surplus food **Donors** with verified **NGOs** and **Receivers**, overseen by an **Admin** dashboard.

---

## Table of Contents
1. [Project Overview](#1-project-overview)
2. [Firebase Architecture (Cloud Firestore Only)](#2-firebase-architecture-cloud-firestore-only)
3. [Main Features](#3-main-features)
4. [Technologies & Tools Used](#4-technologies--tools-used)
5. [Project Structure](#5-project-structure)
6. [Android Studio Setup & Running the App](#6-android-studio-setup--running-the-app)
7. [Firebase Project Configuration](#7-firebase-project-configuration)
8. [Firebase Authentication Setup](#8-firebase-authentication-setup)
9. [Cloud Firestore Database, Images & Security Rules](#9-cloud-firestore-database-images--security-rules)
10. [Database Collections & Document Schemas](#10-database-collections--document-schemas)
11. [User Roles Explained](#11-user-roles-explained)
12. [Registration & Login Flows](#12-registration--login-flows)
13. [How Food Donations & Optional Photos Work](#13-how-food-donations--optional-photos-work)
14. [How Food Acceptance & Pickups Work](#14-how-food-acceptance--pickups-work)
15. [Admin Username, Password & Account Management](#15-admin-username-password--account-management)
16. [Configuring for a New Firebase Project](#16-configuring-for-a-new-firebase-project)
17. [Common Errors & Solutions](#17-common-errors--solutions)

---

## 1. Project Overview
FoodConnect minimizes food waste by enabling real-time coordination between people with surplus prepared food and organizations or individuals who collect and distribute it before expiry.

- **Application ID / Package Name**: `com.foodconnect.app`
- **Minimum SDK**: API 24 (Android 7.0)
- **Target / Compile SDK**: API 34 (Android 14)
- **Language & UI**: Java 17 + XML Layouts (Material Design 3, ViewBinding)
- **Architecture**: MVVM (`Activity`/`Fragment` -> `ViewModel` + `LiveData` -> `Repository` -> Firebase)

---

## 2. Firebase Architecture (Cloud Firestore Only)
FoodConnect is intentionally designed to work completely on the **Firebase free Spark plan** without Firebase Storage or any external paid storage service:

- **Firebase Authentication**: Email/Password sign-up, sign-in, password reset, and mandatory email verification.
- **Cloud Firestore**: Primary database storing all user profiles, food donations, notifications, reports, broadcasts, **and compressed images** (food photos, NGO certificates, and profile photos).
- **Firebase Cloud Messaging (FCM)**: Receives push notifications via `FoodConnectMessagingService` (optional Cloud Functions in `firebase-functions/` trigger automated pushes if deployed on Blaze).
- **No Firebase Storage**: `firebase-storage` is completely removed from Gradle, repositories, and configuration. No Storage bucket setup is needed.

---

## 3. Main Features

### Common
- Splash screen with automatic session & role routing (`SplashActivity`) and deep-link support from push notifications.
- 3-slide onboarding walkthrough (`OnboardingActivity`).
- Email/Password authentication with mandatory email verification before first login (`LoginActivity`, `RegisterActivity`, `ForgotPasswordActivity`).
- Profile management: view/edit name, phone, address, profile photo, change password, and submit issue reports (`ProfileFragment`, `ProfileActivity`, `ChangePasswordActivity`).
- In-app notifications history screen with unread badges, mark-as-read, and deep linking (`NotificationsActivity`).

### Donor
- Dashboard with **Active**, **Completed**, and **Expired** tabs plus **History** (`DonorDashboardActivity`, `DonorDonationsFragment`, `DonorDonationListFragment`).
- Post/Edit food donations with title, description, Veg/Non-Veg type, servings quantity, packed & expiry date/time pickers, address, GPS / interactive map picker, and **optional** food photo (`AddEditDonationActivity`).
- Edit or delete donations while status is still `Available` (`DonorDonationDetailActivity`).
- View accepting NGO/Receiver contact details (phone dialer) and rate/review the collector after completion.

### NGO & Receiver
- **Nearby Donations** dashboard with **List View / Map View toggle** (`NgoDashboardActivity`, `NgoNearbyFragment`, `NearbyDonationsMapFragment`).
- Filter available donations by distance (`5 km`, `10 km`, `25 km`), food type (`Veg` / `Non-Veg`), and expiry window (`3h`, `6h`, `12h`).
- Custom Veg / Non-Veg map markers, preview card, distance calculation in km, and turn-by-turn Google Maps navigation (`MapUtil`).
- Donation details with **atomic Firestore transaction** so two collectors cannot accept the same donation (`NgoDonationDetailActivity`, `NgoRepository`).
- Status workflow: `Available` → `Accepted` → `Picked Up` → `Completed` (or `Cancelled` / `Expired`).

### Admin
- Navigation Drawer dashboard (`AdminDashboardActivity`):
  - **Overview**: live stats for total users, donors, approved NGOs, pending NGO banner, total/completed/active donations (`AdminOverviewFragment`).
  - **NGO Approvals**: inspect NGO registration numbers and uploaded certificates, then **Approve** or **Reject** with a reason (`AdminNgoApprovalsFragment`).
  - **Manage Users**: search and filter users (`All`, `Donors`, `NGOs`, `Receivers`, `Blocked`), **Block/Unblock**, or **Delete** users (`AdminUsersFragment`).
  - **All Donations**: filter by status, inspect details, cancel, or delete donations (`AdminDonationsFragment`).
  - **Send Broadcast**: send announcements to `All Users`, `Only Donors`, `Only NGOs`, or `Only Receivers` (`AdminBroadcastFragment`).
  - **User Reports**: review and resolve complaints submitted by users (`AdminReportsFragment`).

---

## 4. Technologies & Tools Used
- **AndroidX & UI**: `AppCompat`, `Material Components 1.11.0`, `ConstraintLayout`, `RecyclerView`, `SwipeRefreshLayout`, `ViewPager2`, `DrawerLayout`, `Navigation Component 2.7.7`, `Lifecycle ViewModel/LiveData 2.7.0`.
- **Firebase (BoM 32.8.0)**:
  - `firebase-auth` (Firebase Authentication)
  - `firebase-firestore` (Cloud Firestore)
  - `firebase-messaging` (Firebase Cloud Messaging)
- **Maps & Location**: Google Play Services Maps `18.2.0`, FusedLocationProviderClient `21.2.0`, Android `Geocoder`.
- **Media & Image Handling**: Glide `4.16.0`, AndroidX `FileProvider`, adaptive JPEG compression + Base64 Data URIs (`ImageFileUtil`).
- **Testing**: JUnit `4.13.2`.

---

## 5. Project Structure
```text
FoodConnect_New/
├── app/
│   ├── build.gradle                    # App dependencies (Auth, Firestore, Messaging, Maps, Glide)
│   ├── google-services.json            # Firebase config for your project
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/foodconnect/app/
│       │   │   ├── activities/         # Splash, Auth, Dashboards, Details, MapPicker, Notifications
│       │   │   ├── adapters/           # RecyclerView & Onboarding ViewPager adapters
│       │   │   ├── fragments/          # Donor, NGO/Receiver, Map, Profile, Admin fragments
│       │   │   ├── models/             # User, Donation, AppNotification, Report, AdminStats, OnboardingItem
│       │   │   ├── repositories/       # Auth, Donor, Ngo, Profile, Notification, Admin repositories
│       │   │   ├── services/           # FoodConnectMessagingService (FCM)
│       │   │   ├── utils/              # Validator, ImageFileUtil, MapUtil, DateUtil, RoleRouter, etc.
│       │   │   └── viewmodels/         # Auth, Donor, Ngo, Profile, Notification, Admin ViewModels
│       │   └── res/                    # XML layouts, drawables, menus, values (strings/colors/themes)
│       └── test/java/com/foodconnect/app/
│           ├── AdminStatsTest.java
│           ├── DateUtilTest.java
│           └── MapUtilTest.java
├── firebase-functions/                 # Optional Node.js 20 Cloud Functions for FCM push delivery
├── firestore.rules                     # Role-based Cloud Firestore security rules
├── firestore.indexes.json              # Composite indexes required by Firestore queries
├── local.properties.example            # Template for SDK path & MAPS_API_KEY
└── README.md
```

---

## 6. Android Studio Setup & Running the App
1. **Prerequisites**:
   - Android Studio Hedgehog / Iguana or newer with **JDK 17** and **Android SDK Platform 34**.
   - A Firebase project and a Google Maps Android API key.
2. **Open the Project**:
   - Open `FoodConnect_New` in Android Studio (`File -> Open`).
3. **Configure `local.properties`** (in the project root; copy `local.properties.example` if needed):
   ```properties
   sdk.dir=C\:\\Users\\<YourUsername>\\AppData\\Local\\Android\\Sdk
   MAPS_API_KEY=YOUR_GOOGLE_MAPS_API_KEY
   ```
   - How to get `MAPS_API_KEY`:
     1. Open [Google Cloud Console](https://console.cloud.google.com/).
     2. Create or select a project and enable **Maps SDK for Android**.
     3. Go to **APIs & Services -> Credentials -> Create Credentials -> API Key**.
     4. Restrict the key to **Android apps** (`com.foodconnect.app` + your SHA-1 fingerprint).
4. **Add `app/google-services.json`**:
   - Download `google-services.json` from Firebase Console and place it at `app/google-services.json`.
5. **Sync & Run**:
   - Click **Sync Project with Gradle Files**.
   - Select an Android emulator or physical device (API 24+) and click **Run (`app`)**.

---

## 7. Firebase Project Configuration
1. Go to [Firebase Console](https://console.firebase.google.com/) and create or open your project.
2. Click **Add app -> Android**:
   - Android package name: **`com.foodconnect.app`**
   - App nickname: `FoodConnect`
   - Debug SHA-1 certificate (via `keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android -keypass android` on Windows).
3. Download `google-services.json` and save it at `app/google-services.json`.
4. **No Firebase Storage setup is needed.** Only enable **Authentication** and **Cloud Firestore**.
5. *(Optional)* If you deploy Cloud Functions (`firebase-functions/index.js`) for automated FCM push triggers, install Firebase CLI (`npm install -g firebase-tools`) and run `firebase deploy --only functions`.

---

## 8. Firebase Authentication Setup
1. In Firebase Console, open **Build -> Authentication -> Get Started**.
2. Open the **Sign-in method** tab and enable **Email/Password** (leave Email link / passwordless disabled).
3. Email Verification is triggered automatically during registration (`firebaseUser.sendEmailVerification()`) and enforced in `AuthRepository.login()` and `AuthRepository.fetchCurrentUserProfile()` before routing to any dashboard.

---

## 9. Cloud Firestore Database, Images & Security Rules
1. In Firebase Console, open **Build -> Firestore Database -> Create database**.
2. Choose your region and start in **Production mode**.
3. Open **Firestore Database -> Rules**, paste the contents of [`firestore.rules`](firestore.rules), and click **Publish**.
4. Create the composite indexes defined in [`firestore.indexes.json`](firestore.indexes.json) (either via `firebase deploy --only firestore:indexes` or by clicking the index creation link printed in Android Studio **Logcat** on first run):
   - `donations`: `donorId (ASC)`, `createdAt (DESC)`
   - `donations`: `status (ASC)`, `expiryTime (ASC)`
   - `donations`: `acceptedBy (ASC)`, `createdAt (DESC)`
   - `notifications`: `userId (ASC)`, `createdAt (DESC)`
   - `users`: `role (ASC)`, `isApproved (ASC)`, `isBlocked (ASC)`

### How Images Are Stored Without Firebase Storage
- When a user selects or captures a food photo, NGO certificate, or profile photo, `ImageFileUtil.encodeUriToDataUriAsync(...)` runs on a background thread, downscales the image (max 720 px), adaptively compresses JPEG bytes to stay **under 220 KB**, and encodes it as a Data URI (`data:image/jpeg;base64,...`).
- This Data URI string is stored directly in the corresponding Cloud Firestore document (`donations.imageUrl`, `users.certificateUrl`, or `users.photoUrl`)—well within Firestore's 1 MiB document limit.
- **Glide** natively decodes and caches both `data:image/jpeg;base64,...` strings and standard URLs without needing any extra library or Firebase Storage dependency.

---

## 10. Database Collections & Document Schemas

### `users/{uid}`
| Field | Type | Description |
|---|---|---|
| `uid` | `string` | Firebase Auth UID |
| `name` | `string` | Full name |
| `email` | `string` | Email address |
| `phone` | `string` | 10-digit phone starting with 6–9 |
| `role` | `string` | `"DONOR"`, `"NGO"`, `"RECEIVER"`, or `"ADMIN"` |
| `address` | `string` | User address |
| `photoUrl` | `string` | Compressed Base64 Data URI (`""` if not set) |
| `fcmToken` | `string` | Current FCM registration token |
| `isApproved` | `boolean` | `true` for Donor/Receiver/Admin; `false` until Admin approves NGO |
| `isBlocked` | `boolean` | `true` if suspended by Admin |
| `ngoRejected` | `boolean` | `true` if NGO application was rejected |
| `rejectionReason` | `string` | Optional Admin rejection note |
| `regNo` | `string` | NGO registration number (`""` for Donor/Receiver/Admin) |
| `certificateUrl` | `string` | NGO certificate Base64 Data URI (`""` for non-NGOs) |
| `latitude` / `longitude` | `number` | Last known NGO/Receiver coordinates for nearby alerts |
| `createdAt` | `timestamp` | Account creation timestamp |

### `donations/{donationId}`
| Field | Type | Description |
|---|---|---|
| `id` | `string` | Document ID |
| `donorId` | `string` | UID of creating Donor |
| `title` | `string` | Food title |
| `description` | `string` | Items, packaging, notes |
| `foodType` | `string` | `"Veg"` or `"Non-Veg"` |
| `quantity` | `number` | Number of people served (`> 0`) |
| `packedTime` | `timestamp` | When food was packed |
| `expiryTime` | `timestamp` | Best-before / expiry timestamp |
| `imageUrl` | `string` | Optional food photo Base64 Data URI (`""` if omitted) |
| `latitude` / `longitude` | `number` | Pickup coordinates |
| `address` | `string` | Pickup address |
| `status` | `string` | `"Available"`, `"Accepted"`, `"Picked Up"`, `"Completed"`, `"Expired"`, `"Cancelled"` |
| `acceptedBy` | `string` | UID of accepting NGO/Receiver (`""` if unaccepted) |
| `ngoRating` | `number` | 1–5 rating given by Donor after completion |
| `ngoReview` | `string` | Optional review text |
| `createdAt` | `timestamp` | Creation timestamp |

### `notifications/{notificationId}`
`userId`, `title`, `message`, `type` (`NEW_DONATION`, `DONATION_ACCEPTED`, `DONATION_STATUS`, `NGO_APPROVAL`, `ADMIN_BROADCAST`), `donationId`, `isRead` (`boolean`), `createdAt`.

### `reports/{reportId}`
`id`, `userId`, `message`, `createdAt`.

### `broadcasts/{broadcastId}`
`id`, `title`, `message`, `targetGroup` (`"ALL"`, `"DONOR"`, `"NGO"`, `"RECEIVER"`), `createdBy` (Admin UID), `createdAt`.

---

## 11. User Roles Explained
| Role | Value in `users.role` | Certificate Required? | Admin Approval Required? | Dashboard |
|---|---|---|---|---|
| **Donor** | `DONOR` | No | No (`isApproved: true`) | `DonorDashboardActivity` |
| **NGO** | `NGO` | **Yes** (`regNo` + `certificateUrl`) | **Yes** (`isApproved: false` initially) | `NgoDashboardActivity` (after approval) |
| **Receiver** | `RECEIVER` | **No** | No (`isApproved: true`) | `NgoDashboardActivity` (Receiver Dashboard) |
| **Admin** | `ADMIN` | Created manually only | N/A (`isApproved: true`) | `AdminDashboardActivity` |

---

## 12. Registration & Login Flows
1. **Registration (`RegisterActivity`)**:
   - User picks one of three role cards: **Donor**, **NGO**, or **Receiver**.
   - **Donor** & **Receiver**: enter Name, Email, Phone, Password, Confirm Password. No NGO registration number or certificate is shown or validated.
   - **NGO**: additionally displays the NGO Verification section requiring **NGO Registration Number** and **Certificate Image** (camera or gallery).
   - Firebase Auth creates the user, `AuthRepository` saves `users/{uid}` in Cloud Firestore (including compressed Base64 `certificateUrl` for NGOs), sends the verification email, and signs out so the user verifies their email before logging in.
2. **Login (`LoginActivity`)**:
   - Signs in via Firebase Auth -> reloads user -> verifies `isEmailVerified()` -> fetches `users/{uid}` from Firestore -> routes via `RoleRouter.navigateForUser(...)`.
   - Blocked users (`isBlocked: true`) and unapproved/rejected NGOs (`role == "NGO" && !isApproved`) are shown `PendingApprovalActivity`.

---

## 13. How Food Donations & Optional Photos Work
1. A Donor taps **+** on `DonorDonationsFragment` to open `AddEditDonationActivity`.
2. **Food photo is optional**: the Donor may attach a photo from Camera/Gallery or leave it blank.
   - If a photo is attached, `DonorRepository` compresses and stores it as a Base64 Data URI in `donations/{id}.imageUrl`.
   - If no photo is attached, `imageUrl` is saved as `""` and all list/detail/map cards display the default placeholder (`bg_food_placeholder`).
3. The Donor fills in title, description, Veg/Non-Veg type, servings quantity, packed time, future expiry time, address, and pickup location (GPS or `MapPickerActivity`).
4. While status is `Available` and not expired, the Donor can edit or delete the donation.

---

## 14. How Food Acceptance & Pickups Work
1. Approved **NGOs** and **Receivers** browse `Available` unexpired donations in List or Map view (`NgoNearbyFragment`), filtered by distance, food type, and expiry window.
2. Opening a donation shows donor contact info, map preview, and Google Maps navigation.
3. Tapping **Accept Donation** executes a Cloud Firestore `runTransaction(...)` in `NgoRepository.acceptDonation(...)` verifying `status == "Available"` and not expired, then setting `status = "Accepted"` and `acceptedBy = uid` atomically.
4. The assigned NGO/Receiver updates status through `Accepted` -> `Picked Up` -> `Completed` (or `Cancelled`). Donors can rate/review after `Completed`.

---

## 15. Admin Username, Password & Account Management

### 1. What is the Admin login username?
There is **no hardcoded or default Admin username** in the codebase. The Admin login username is the **email address** you register when creating your Admin account in Firebase Authentication (for example, `admin@foodconnect.com` or your personal/project email).

### 2. What is the Admin login password?
There is **no default password** stored anywhere in the project. You choose the Admin password yourself when adding the Admin user in Firebase Authentication.

### 3. Where can I find the Admin login credentials?
Admin accounts and passwords are managed exclusively inside your own **Firebase Console → Build → Authentication → Users** (and their role metadata in **Firestore Database → `users/{uid}`**). No credentials are stored in source code, `strings.xml`, or config files.

### 4. How do I create the first Admin account?
Follow Steps 5 and 6 below: first create the user in **Firebase Authentication**, copy their **User UID**, and then create their corresponding document in **Cloud Firestore** under `users/{uid}` with `role: "ADMIN"`.

### 5. How do I add an Admin user to Firebase Authentication?
1. Open [Firebase Console](https://console.firebase.google.com/) and select your project.
2. Go to **Build -> Authentication -> Users**.
3. Click **Add user**.
4. Enter the **Email** (this will be your Admin login username) and **Password** (minimum 8 characters recommended).
5. Click **Add user** and **copy the generated User UID** from the `User UID` column.
6. *(Email Verification Note)*: Because `AuthRepository` checks `firebaseUser.isEmailVerified()` on login, users created via the Firebase Console start with `emailVerified = false`. On your first login attempt in the app, tap **Resend Email** on the verification prompt, open the verification link in that email inbox, and then sign in normally.

### 6. How do I assign the Admin role in Cloud Firestore?
1. Go to **Build -> Firestore Database -> Data**.
2. Click **Start collection** (if `users` does not exist yet) or open the **`users`** collection and click **Add document**.
3. Set **Document ID** to the exact **User UID** copied from Firebase Authentication.
4. Add the following fields:
   - `uid` (`string`): `<same UID>`
   - `name` (`string`): `"Admin"` (or your name)
   - `email` (`string`): `"<the exact Admin email>"`
   - `phone` (`string`): `"9876543210"`
   - `role` (`string`): **`"ADMIN"`**
   - `address` (`string`): `""`
   - `photoUrl` (`string`): `""`
   - `fcmToken` (`string`): `""`
   - `isApproved` (`boolean`): **`true`**
   - `isBlocked` (`boolean`): **`false`**
   - `ngoRejected` (`boolean`): `false`
   - `rejectionReason` (`string`): `""`
   - `regNo` (`string`): `""`
   - `certificateUrl` (`string`): `""`
   - `createdAt` (`timestamp`): current date/time
5. Click **Save**.

### 7. How do I log in to the Admin dashboard?
1. Launch FoodConnect and navigate to the **Sign In** screen (`LoginActivity`).
2. Enter the Admin **Email** and **Password** you created in Firebase Authentication.
3. Tap **Sign In**. `RoleRouter` reads `users/{uid}`, verifies `role == "ADMIN"` and `isBlocked == false`, and opens `AdminDashboardActivity`.

### 8. How can I create additional Admin accounts?
Repeat Steps 5 and 6 for each additional administrator: create their Email/Password account in **Firebase Authentication**, copy their UID, and create their `users/{uid}` document in **Cloud Firestore** with `role: "ADMIN"`, `isApproved: true`, and `isBlocked: false`.

### How Admin Security Is Enforced
- Normal users **cannot** select `ADMIN` on the registration screen (`RegisterActivity` only offers `Donor`, `NGO`, and `Receiver`).
- [`firestore.rules`](firestore.rules) explicitly restricts client-created `users/{uid}` documents to `role in ['DONOR', 'NGO', 'RECEIVER']` and blocks users from modifying `role`, `isApproved`, or `isBlocked` on their own document.
- Sensitive Admin operations (approving/rejecting NGOs, blocking/deleting users, managing all donations, broadcasts, and resolving reports) require `isAdmin()` in Firestore Security Rules.

---

## 16. Configuring for a New Firebase Project
1. Create a new Firebase project and register Android app `com.foodconnect.app` (with your debug/release SHA-1).
2. Replace `app/google-services.json` with the new project's `google-services.json`.
3. Set `sdk.dir` and `MAPS_API_KEY` in `local.properties`.
4. Enable **Email/Password Authentication** and **Cloud Firestore** in Firebase Console (no Storage needed).
5. Publish [`firestore.rules`](firestore.rules) and create the indexes in [`firestore.indexes.json`](firestore.indexes.json).
6. Create your Admin user in Authentication + Firestore (`users/{uid}`) as described in [Section 15](#15-admin-username-password--account-management).

---

## 17. Common Errors & Solutions

| Error / Symptom | Root Cause | Solution |
|---|---|---|
| **`PERMISSION_DENIED` on Firestore reads/writes** | Firestore rules not published, user not signed in, `users/{uid}` missing, or NGO not yet approved. | Publish [`firestore.rules`](firestore.rules) in **Firestore -> Rules** and confirm `users/{uid}` exists with valid `role`, `isApproved`, and `isBlocked: false`. |
| **`FAILED_PRECONDITION: The query requires an index`** | Missing Firestore composite index. | Create the indexes from [`firestore.indexes.json`](firestore.indexes.json) or click the auto-generated index link in Android Studio **Logcat**. |
| **`User profile not found in database` on Login** | Firebase Auth user exists without a matching `users/{uid}` document in Firestore. | Create `users/{uid}` in Firestore using the exact Auth UID (see [Section 15](#15-admin-username-password--account-management)). |
| **Please verify your email before signing in** | Firebase Auth `emailVerified` is `false`. | Open the verification email in your inbox/spam folder, or tap **Resend Email** on the Login Snackbar. |
| **Unable to read selected image** | Selected file URI could not be decoded or permission expired. | Re-select the image from Gallery or capture a fresh photo with Camera; donations can also be posted without a photo. |
| **Google Map is blank / grey** | `MAPS_API_KEY` missing in `local.properties` or **Maps SDK for Android** disabled. | Set `MAPS_API_KEY=...` in `local.properties`, enable **Maps SDK for Android** in Google Cloud Console, and rebuild. |
