# FoodConnect — Smart Surplus Food Donation & Distribution Platform

FoodConnect is a production-style Android application built in **Java 17 and XML (Material Design 3)** using **MVVM architecture**, **Firebase Authentication**, **Cloud Firestore** (without Firebase Storage), **Google Maps SDK**, and **Firebase Cloud Messaging**. It connects **Individual Donors**, **Hotels / Restaurants / Business Donors**, verified **NGOs**, and **Individual Receivers** on a single trusted platform overseen by an **Admin Dashboard**.

> **Project Scope Note:** Phases 1–5 (Core Bug Fixes, Request-Based Partial Quantity Workflow, Individual & Business Profiles, Bidirectional Ratings/Reviews, Verification Badges, Organic Featured Donors & Leaderboards, Expiry Alerts, Multi-Criteria Search & Filters, Admin Moderation & Security Rules) are implemented. **Part 6 (Business Model & Monetization — paid ads, subscriptions, payment gateways, paid featured listings)** is intentionally deferred for a future phase.

---

## Table of Contents
1. [Project Introduction & Solution Overview](#1-project-introduction--solution-overview)
2. [Technologies & Architecture](#2-technologies--architecture)
3. [Firebase Architecture (Cloud Firestore Only — No Storage)](#3-firebase-architecture-cloud-firestore-only--no-storage)
4. [Complete Application Workflows (A–E)](#4-complete-application-workflows-ae)
5. [Food Donation & Partial Quantity Request Logic](#5-food-donation--partial-quantity-request-logic)
6. [Complete Status Reference (Donation, Request & Pickup)](#6-complete-status-reference-donation-request--pickup)
   - [6B. Requester Role and Accepted-By Identity](#6b-requester-role-and-accepted-by-identity)
   - [6C. Admin Receivers Metrics & Role-Based Impact Dashboards](#6c-admin-receivers-metrics--role-based-impact-dashboards)
   - [6D. Urgent Food, Expiring Soon Notification System & Unified Map View](#6d-urgent-food-expiring-soon-notification-system--unified-map-view)
7. [Firestore Database Documentation & Security Rules](#7-firestore-database-documentation--security-rules)
8. [Google Maps (India-Default) & Notification Architecture](#8-google-maps-india-default--notification-architecture)
9. [Firebase Configuration Instructions](#9-firebase-configuration-instructions)
10. [Admin Account & Test Account Setup](#10-admin-account--test-account-setup)
11. [Running & Building the Application](#11-running--building-the-application)
12. [Troubleshooting Guide](#12-troubleshooting-guide)
13. [Feature Implementation Status & Known Limitations](#13-feature-implementation-status--known-limitations)
14. [Demo Data Seeding & Testing Environment](#14-demo-data-seeding--testing-environment)

---

## 1. Project Introduction & Solution Overview

### Main Objective
Eliminate avoidable surplus food waste from households, restaurants, hotels, and events by enabling real-time, location-aware, quantity-split distribution to verified NGOs and individual receivers before food expires.

### Problem Statement
- Surplus food often spoils before a single large collector can take all of it, or multiple parties attempt to claim the same food concurrently (overbooking).
- Traditional donation listings lack partial-quantity splitting, business identity distinction, verification trust, and real-time India-focused discovery.

### Proposed Solution
- **Multi-Role Platform**: Dedicated onboarding and dashboards for Individual Donors, Business Donors (Restaurants/Hotels/Cafes/Caterers), NGOs (certificate-verified), Individual Receivers, and Administrators.
- **Request & Approval Partial-Quantity Engine**: Donors publish total portions (e.g., `20 Dishes`); NGOs and Receivers request all or exact partial portions; Donors review and approve/reject individual requests via atomic Cloud Firestore transactions that lock against overbooking.
- **Trust & Community Recognition**: Bidirectional 1–5 star ratings/reviews, Admin-issued verification badges, urgent expiry alerts (`<= 2 hours`), and organic Featured Donor leaderboards based strictly on verified activity.

---

## 2. Technologies & Architecture

- **Package Name / Application ID**: `com.foodconnect.app`
- **Min SDK / Target SDK**: API 24 (Android 7.0) / API 34 (Android 14)
- **Language & UI**: Java 17, XML Layouts, Material Design 3 (`MaterialCardView`, `ChipGroup`, `TextInputLayout`, `BottomNavigationView`, `DrawerLayout`, `TabLayout`), ViewBinding.
- **Architecture**: MVVM (`Activity`/`Fragment` -> `ViewModel` + `LiveData`/`MediatorLiveData` -> `Repository` -> Firebase Firestore & Auth).
- **Libraries**:
  - **Firebase BoM `32.8.0`**: `firebase-auth`, `firebase-firestore`, `firebase-messaging` (no `firebase-storage`).
  - **Maps & Location**: Google Play Services Maps `18.2.0`, `FusedLocationProviderClient` (`play-services-location:21.2.0`), Android `Geocoder`.
  - **Images**: `Glide 4.16.0`, `FileProvider`, adaptive JPEG compression + Base64 Data URI encoding (`ImageFileUtil`).
  - **Testing**: JUnit `4.13.2`.

### Package Structure (`app/src/main/java/com/foodconnect/app/`)
- `activities/` — Splash, Onboarding, Login, Register, ForgotPassword, PendingApproval, DonorDashboard, NgoDashboard, AdminDashboard, AddEditDonation, MapPicker, DonorDonationDetail, NgoDonationDetail, Notifications, Profile, ChangePassword, UserProfile, FeaturedDonors, ImpactDashboard
- `fragments/` — DonorDonations (+ 7-tab `DonorDonationList`), NgoNearby, NearbyDonationsMap, NgoPickups, NgoPickupList, Profile, ImpactDashboard, AdminOverview, AdminNgoApprovals, AdminVerifications, AdminUsers, AdminDonations, AdminRequestsReviews, AdminBroadcast, AdminReports, AdminDemoData
- `adapters/` — `DonorDonationAdapter`, `NgoDonationAdapter`, `FoodRequestAdapter`, `ReviewAdapter`, `FeaturedDonorAdapter`, `NotificationAdapter`, `AdminNgoApprovalAdapter`, `AdminVerificationAdapter`, `AdminUserAdapter`, `AdminDonationAdapter`, `AdminReviewAdapter`, `AdminReportAdapter`, `OnboardingAdapter`
- `models/` — `User`, `Donation`, `FoodRequest`, `Review`, `VerificationRequest`, `AppNotification`, `BroadcastResult`, `AdminStats`, `Report`
- `repositories/` — `AuthRepository`, `DonorRepository`, `NgoRepository`, `FoodRequestRepository`, `ReviewRepository`, `VerificationRepository`, `NotificationRepository`, `UrgentExpiryCoordinator`, `AdminRepository`, `ProfileRepository`
- `viewmodels/` — `AuthViewModel`, `DonorViewModel`, `NgoViewModel`, `FoodRequestViewModel`, `NotificationViewModel`, `AdminViewModel`, `ProfileViewModel`
- `utils/` — `Constants`, `Validator`, `DateUtil`, `ExpiryClassifier`, `MapUtil`, `ImpactCalculator`, `SimpleBarChartView`, `ImageFileUtil`, `DonorLeaderboardUtil`, `DonationStatusUtil`, `NotificationHelper`, `RequestActionHelper`, `DonorActionHelper`, `PermissionUtil`, `NetworkUtil`, `PreferenceManager`, `DialogUtil`, `RoleRouter`, `Resource`
- `demo/` — `AhmedabadLocations`, `DemoDataset`, `DemoDatasetBuilder`, `DemoDataRepository`, `DemoIntegrityValidator`
- `services/` — `FoodConnectMessagingService`, `ExpiryMonitorJobService`

---

## 3. Firebase Architecture (Cloud Firestore Only — No Storage)

FoodConnect intentionally runs completely without **Firebase Storage** or paid image CDNs:
- All database records **and optional compressed images** (food photos, NGO registration certificates, verification supporting documents, and profile/business logos) are stored directly in **Cloud Firestore**.
- `ImageFileUtil.encodeUriToDataUriAsync(...)` resizes images up to 720 px max dimension and adaptively compresses JPEG quality down until encoded Base64 size is **<= 220 KB** (`data:image/jpeg;base64,...`), well inside Firestore's 1 MiB per-document limit.
- **Food photos are optional**: if skipped on `AddEditDonationActivity`, `imageUrl` is saved as `""` and Glide displays `bg_food_placeholder`.
- **Limitation of Base64-in-Firestore**: Large raw images are automatically downscaled to <= 220 KB; if migrating to multi-MB photo galleries later, swap `ImageFileUtil` to an object storage bucket without altering MVVM models.

---

## 4. Complete Application Workflows (A–E)

### Workflow A: Individual Donor
1. **Registration**: Open `RegisterActivity` -> choose **Donor** -> keep **Individual** chip selected -> enter Name, Email, Phone, Password -> confirm email verification link sent by Firebase Auth.
2. **Login**: Sign in on `LoginActivity` -> `RoleRouter` routes to `DonorDashboardActivity`.
3. **Profile Setup**: Open **Profile** tab -> edit address, phone, profile photo -> view personal ratings (`UserProfileActivity`), optionally click **Request Verification Badge** (`Verified Individual Donor`).
4. **Adding & Publishing Food**: Tap `+` on Donor Dashboard (`AddEditDonationActivity`) -> enter Title, Description, Food Category, Quantity Unit (`Plates`/`Dishes`/`Kilograms`/`Packets`/`Meals`), Total Quantity, Veg/Non-Veg, Packed & Expiry date/time, optional Photo, and Pickup Location (`MapPickerActivity` with India default + Indian city quick picker).
5. **Receiving & Reviewing Requests**: Nearby collectors submit requests -> Donor receives in-app notification + donation moves to **Pending Requests** section -> open `DonorDonationDetailActivity` to review each requester's name, role, requested quantity, and notes.
6. **Accepting / Rejecting & Partial Quantities**: Tap **Approve** or **Reject** per request. Accepting reserves requested portions atomically and decrements `availableQuantity` while keeping any remaining portions visible for others.
7. **Scheduling, Pickup & Completion**: Either Donor or Collector schedules pickup -> Collector arrives and donation/request advances through **Pickup Scheduled** -> **Picked Up** -> **Completed**.
8. **History, Notifications & Rating**: View all 7 Donor tabs (`Active`, `Pending Requests`, `Accepted`, `Partially Accepted`, `Completed`, `Expired`, `Cancelled`) plus full **History** tab; rate NGO/Receiver (1–5 stars + written feedback) once Completed.

### Workflow B: Hotel / Restaurant / Business Donor
1. **Business Registration**: On `RegisterActivity`, select **Donor** -> toggle **Hotel / Restaurant** chip -> enter Business/Hotel Name, Business Type (`Restaurant`, `Hotel`, `Cafe`, `Catering`, `Event Organizer`, `Other`), Business Address, and Description alongside owner contact info.
2. **Business Identity Distinction**: Throughout donation cards, request dialogs, map markers, leaderboards, and `UserProfileActivity`, FoodConnect calls `user.getDisplayIdentity()` so the **Business Name** (e.g., *"Donated by Royal Restaurant"*) is always shown as the primary donor identity, with the contact person shown only as secondary metadata where relevant.
3. **Verification Request**: From **Profile**, tap **Request Verification Badge** -> suggests `Verified Restaurant`, `Verified Hotel`, or `Trusted Food Partner` -> attach optional FSSAI/trade license image + notes -> Admin approves.
4. **Managing Multiple Requests & Statistics**: Publish bulk donations -> approve multiple partial NGO/Receiver requests -> track pickups -> business profile aggregates completed donations, total quantity shared, and average rating.

### Workflow C: NGO
1. **NGO Registration**: Select **NGO** on `RegisterActivity` -> Registration Number (`regNo`) and Registration Certificate image (`certificateUrl`) are required -> email verified -> waits at `PendingApprovalActivity` until Admin approves (`isApproved: true`).
2. **Browsing & Filtering Nearby Food**: On `NgoDashboardActivity`, toggle between **List View** and **Map View** (India-centered with Urgent orange, Veg green, Non-Veg red food pins + community markers) -> search by keyword/city/restaurant and apply filters (Sort: Nearest/Newest/Highest Rated/Earliest Expiry; Distance; Veg/Non-Veg; Food Category; Min Quantity; Expiry Window; Urgent Only; Newly Added; Verified Donors Only).
3. **Requesting All or Partial Quantities**: Open `NgoDonationDetailActivity` -> tap **Request Food** -> select **Option A: Request All Available** or **Option B: Specific Quantity** (validated <= `availableQuantity`) + pickup note -> submit (`foodRequests/{id}` created in `Pending`).
4. **Tracking, Scheduling, Collection & Rating**: Monitor requests on **My Pickups** (`Submitted`, `Active Pickups`, `Completed`, `Cancelled/Rejected`) -> once Donor approves, schedule pickup -> navigate via Google Maps intent -> mark `Picked Up` and `Completed` -> rate the Donor (1–5 stars).

### Workflow D: Individual Receiver
1. **Direct Registration**: Select **Receiver** on `RegisterActivity` -> no NGO registration number or certificate required (`isApproved: true` immediately after email verification).
2. **Discovering & Requesting Food**: Opens Receiver Dashboard (`NgoDashboardActivity`) -> searches/filters available food -> requests specific portions (e.g., 2 plates) or all available -> Donor approves/rejects -> collects food and rates Donor upon completion.

### Workflow E: Admin
1. **Secure Access**: No public Admin signup exists. Admin accounts are provisioned manually in Firebase Auth + Firestore (`role: "ADMIN"`).
2. **Overview & Extended Analytics (`AdminOverviewFragment`)**: Monitor Total Users, Total Donors (Individual vs Business breakdown), Approved & Pending NGOs, Total Receivers, Active/Completed/Expired Donations, and Pending Food Requests.
3. **NGO Approvals & Verification Badges**: Review NGO certificates in **NGO Approvals** (`AdminNgoApprovalsFragment`) and Business/Individual/NGO badge requests in **Verifications** (`AdminVerificationsFragment`).
4. **User & Featured Donor Management (`AdminUsersFragment`)**: Search/filter by role or blocked status; **Block/Unblock** violating accounts, delete user records, or toggle organic **Featured** donor status.
5. **Donation, Request & Review Moderation**: Monitor/cancel/delete donations (`AdminDonationsFragment`), inspect pending requests and delete abusive reviews with automatic user rating recalculation (`AdminRequestsReviewsFragment`).
6. **Targeted Notifications (`AdminBroadcastFragment`)**: Send announcements to **All Users**, **Only Donors**, **Only NGOs**, or **Only Receivers** with honest Firestore batch delivery reporting.

---

## 5. Food Donation & Partial Quantity Request Logic

### Concrete Example: 20 Dishes Shared Across Multiple Collectors
Suppose **Royal Restaurant** posts a donation of **20 Dishes** (`totalQuantity = 20`, `reservedQuantity = 0`, `availableQuantity = 20`, `status = "Available"`).

1. **Requests arrive** (status = `Pending`):
   - **NGO A** requests **10 Dishes** -> Donation becomes `Request Received` (`availableQuantity` remains `20` until Donor accepts).
   - **NGO B** requests **5 Dishes**.
   - **Receiver C** requests **5 Dishes**.
2. **Donor accepts NGO A (10 Dishes)** inside a Cloud Firestore `runTransaction(...)`:
   - Re-reads donation `availableQuantity` (20) >= 10.
   - `reservedQuantity` = `0 + 10 = 10`
   - `availableQuantity` = `20 - 10 = 10`
   - Request A status -> `Accepted`; Donation status -> `Partially Reserved`.
   - **The remaining 10 dishes stay visible** on NGO & Receiver dashboards!
3. **Donor accepts NGO B (5 Dishes)**:
   - `reservedQuantity = 15`, `availableQuantity = 5`, status remains `Partially Reserved`.
4. **Donor accepts Receiver C (5 Dishes)**:
   - `reservedQuantity = 20`, `availableQuantity = 0`, status -> `Fully Reserved` (hidden from new requests; prevents overbooking).
5. **Quantity & Edge-Case Rules**:
   - **Rejected request**: Request status -> `Rejected`; `availableQuantity` & `reservedQuantity` are **unchanged**; if no other accepted/pending requests remain, Donation reverts to `Available`.
   - **Cancelled accepted request**: Inside an atomic transaction, `reservedQuantity -= req.requestedQuantity`, `availableQuantity += req.requestedQuantity` (restored!), and Donation reverts to `Partially Reserved` or `Available` if unexpired.
   - **Expired donation**: Any unexpired check failing `now > expiryTime` automatically blocks new requests/accepts and marks status `Expired`.
   - **Completed request**: When all accepted requests finish and `completedQuantity >= totalQuantity` (or no remaining uncompleted available/active requests exist), Donation moves to `Completed`.
   - **Concurrency guarantee**: `FoodRequestRepository` executes every accept, reject, cancel, pickup, and completion inside `FirebaseFirestore.runTransaction(...)` so simultaneous accepts for more than `availableQuantity` fail safely with an explicit error instead of double-booking.

```mermaid
flowchart TD
    D["Donor Posts Donation<br/>Total = 20, Reserved = 0, Available = 20<br/>Status: Available"] --> R1["NGO A Requests 10<br/>NGO B Requests 5<br/>Receiver C Requests 5<br/>(Donation: Request Received)"]
    R1 -->|"Donor Approves NGO A<br/>(Firestore Transaction)"| P1["Reserved = 10, Available = 10<br/>Req A: Accepted<br/>Donation: Partially Reserved"]
    R1 -->|"Donor Rejects"| RJ["Req Status: Rejected<br/>Quantities Unchanged"]
    P1 -->|"Remaining 10 still visible.<br/>Donor Approves NGO B (5) & Receiver C (5)"| F1["Reserved = 20, Available = 0<br/>Donation: Fully Reserved"]
    P1 -->|"Requester Cancels Accepted Req"| C1["Transaction Restores Qty:<br/>Reserved -= qty, Available += qty"]
    F1 -->|"Schedule -> Picked Up -> Completed"| DONE["All Pickups Collected<br/>Status: Completed -> Bidirectional Reviews"]
```

---

## 6. Complete Status Reference (Donation, Request & Pickup)

Donation-level status and individual Request/Pickup statuses are stored separately because one donation can serve multiple independent collectors simultaneously.

### Donation-Level Statuses (`donations/{id}.status`)
| Status | Triggered By | Meaning |
|---|---|---|
| `Available` | Donor creates donation (or last pending/cancelled clears) | `reservedQuantity == 0`, `availableQuantity > 0`, unexpired |
| `Request Received` | Collector submits `Pending` request while `reservedQuantity == 0` | At least 1 pending request waiting on Donor review |
| `Partially Reserved` | Donor approves partial qty (`0 < reservedQuantity < totalQuantity`) | Some portions reserved; `availableQuantity > 0` still visible |
| `Fully Reserved` | Approved requests reach `reservedQuantity == totalQuantity` | `availableQuantity == 0`; closed to new requests |
| `Accepted` | Legacy/single full acceptance with `reservedQuantity > 0` | Full donation allocated |
| `Pickup Scheduled` | Scheduled pickup time confirmed on active pickup | Collector & Donor have agreed pickup slot |
| `Picked Up` | Food physically handed over (`REQ_STATUS_PICKED_UP`) | Food in transit to beneficiaries |
| `Completed` | All reserved portions delivered (`REQ_STATUS_COMPLETED`) | Final completed state; unlocks ratings/reviews |
| `Expired` | Expiry timestamp passed (`DateUtil.isExpired`) | Blocked from requests and acceptance |
| `Cancelled` | Donor cancels unreserved donation or Admin cancels | Donation withdrawn |

### Request & Pickup Statuses (`foodRequests/{id}.status`)
| Status | Triggered By | Pickup Meaning |
|---|---|---|
| `Pending` | NGO / Receiver submits request | Awaiting Donor approval; no stock locked yet |
| `Accepted` | Donor approves inside transaction | Requested quantity locked in `acceptedQuantity` / `reservedQuantity`; `acceptedBy*` = Donor/Business |
| `Rejected` | Donor rejects request | Request declined; zero effect on `availableQuantity` |
| `Unavailable` | System transaction when competing accept fills remaining qty to `0` | Competing `Pending` requests automatically closed and requester notified (*Food Request Unavailable*) |
| `Pickup Scheduled` | Donor or Collector picks date/time | Confirmed pickup window (`pickupDateTime` & `pickupSlotText` set) |
| `Picked Up` | Collector collects food (`REQ_STATUS_PICKED_UP`) | Food in transit to beneficiaries |
| `Handed Over` | Legacy / Donor-initiated physical handover | Food handed by Donor at pickup site |
| `Awaiting Receiver Confirmation` | Donor clicks **Mark Handed Over** | Waiting for NGO/Receiver to confirm receipt & exact quantity (`confirmReceipt`) |
| `Completed` | Collector confirms received quantity (`receiverConfirmed: true`) | Saves `completedQuantity`, releases any uncollected partial diff back to donor/stock, unlocks reviews & Impact Dashboard |
| `Cancelled` | Collector cancels Pending/Accepted request (or Donor cancels donation) | Releases reserved quantity back to `availableQuantity` if not yet Completed |

---

## 6B. Requester Role and Accepted-By Identity

### 1. Separating Requester Identity from Accepting User Identity
FoodConnect tracks four distinct parties and fields per food request so collectors and donors are never confused:
- **Requester (`requesterId`, `requesterName`, `requesterRole`)**: The collector who submitted the food request (`NGO` or `RECEIVER` -> displayed as `"NGO"` or `"Individual Receiver"`).
- **Donation Owner (`donorId`, `donorName`, `donorRole`)**: The Individual Donor or Business Donor (`"Individual Donor"` or `"Business Donor"`) who owns the donation. For `BUSINESS` accounts, `donorName` uses `businessName` (`getDisplayIdentity()`).
- **Accepting User (`acceptedByUid`, `acceptedByName`, `acceptedByRole`, `acceptedAt`)**: The Donor or Business Donor who reviewed and approved the request (never the NGO or Receiver who asked for the food).
- **Distributed Quantities (`requestedQuantity`, `acceptedQuantity`, `completedQuantity`)**: Stored independently so Donor partial approvals and two-party confirmed delivery (`1..acceptedQuantity`) compute exact Impact metrics.

### 2. Actual Technical Root Cause Found
Inspection of the previous codebase uncovered **four concrete bugs** causing `"Accepted By NGO"` to appear on Individual Receiver requests:
1. **Hardcoded UI Label**: [`activity_donor_donation_detail.xml`](app/src/main/res/layout/activity_donor_donation_detail.xml) hardcoded `android:text="@string/label_accepted_ngo"` (`"Accepted By NGO"`) on `cardNgoDetails` and `@string/btn_call_ngo` (`"Call NGO"`). Whenever a Receiver's request was accepted, the card header still rendered `"Accepted By NGO"`.
2. **Conflated `acceptedBy` Field**: `FoodRequestRepository.acceptFoodRequest(...)` wrote `donUpdates.put("acceptedBy", req.getRequesterId())` on `donations/{id}` — storing the *requester's UID* under a field literally named `acceptedBy`, and `DonorDonationDetailActivity.loadNgoContact(...)` loaded that requester under the `"Accepted By NGO"` header.
3. **Missing Explicit Donor/Accepting Role Fields**: `FoodRequest` lacked `donorRole`, `acceptedByUid`, `acceptedByRole`, `acceptedByName`, `acceptedAt`, `acceptedQuantity`, `completedQuantity`, `donorHandedOver`, and `receiverConfirmed`.
4. **Rating Toast Wording**: Both `DonorDonationDetailActivity` and `NgoDonationDetailActivity` displayed `@string/msg_ngo_rated` (`"Thank you for rating the NGO!"`) even when rating an Individual Receiver or a Donor.

### 3. Files & Fields Corrected
- `Constants.java` — Added `formatRoleDisplay(role, donorType)` mapping `"RECEIVER"` -> `"Individual Receiver"`, `"NGO"` -> `"NGO"`, `"DONOR"+"BUSINESS"` -> `"Business Donor"`, `"DONOR"+"INDIVIDUAL"` -> `"Individual Donor"`, plus `REQ_STATUS_AWAITING_CONFIRMATION`, `REQ_STATUS_HANDED_OVER`, and `REQ_STATUS_UNAVAILABLE`.
- `FoodRequest.java` — Added `donorRole`, `acceptedByUid`, `acceptedByRole`, `acceptedByName`, `acceptedAt`, `acceptedQuantity`, `completedQuantity`, `handedOverAt`, `donorHandedOver`, `receiverConfirmed`, plus `@Exclude` defensive getters (`getFormattedRequesterRole()`, `getEffectiveAcceptedByName()`, `getEffectiveAcceptedByRole()`).
- `FoodRequestRepository.java` — `submitFoodRequest` saves `donorRole`; `acceptFoodRequest` reads `users/{donorId}` inside the Firestore transaction, sets `acceptedByUid = donorId`, `acceptedByName`, `acceptedByRole`, `acceptedAt`, `acceptedQuantity = req.getRequestedQuantity()`, and automatically marks competing `Pending` requests `Unavailable` + notifies all affected requesters if `newAvailable == 0`. Added `markHandedOver(...)` and `confirmReceipt(...)`.
- `FoodRequestAdapter.java`, `item_food_request.xml`, `DonorDonationDetailActivity.java`, `activity_donor_donation_detail.xml` — Replaced `"Accepted By NGO"` with dynamic **Collector Details** (`tvCollectorCardTitle`), added 8 filter chips (`All`, `NGO`, `Individual Receiver`, `Pending`, `Accepted`, `Rejected`, `Cancelled`, `Completed`), clearly displayed separate `Requester: <Name> (<Role>)` and `Accepted By: <DonorName> (<DonorRole>)`, and fixed `msg_collector_rated` / `msg_donor_rated`.
- `firestore.rules` — Blocked collectors from setting or modifying `acceptedByUid`, `acceptedByRole`, `acceptedByName`, `acceptedAt`, or `acceptedQuantity`.

### 4. Handling Historical Records Safely
- `FoodRequest.getEffectiveAcceptedByRole()` inspects `acceptedByRole`; if an older or corrupted document carries `"NGO"` or `"RECEIVER"` in `acceptedByRole`, it rejects that collector label and falls back to formatted `donorRole` (`"Business Donor"` / `"Individual Donor"` / `"Donor"`). Unrelated production/real Firestore documents are not destructively overwritten; demo records are regenerated cleanly via `DemoDatasetBuilder` / `node seed.js --seed-all`.

### 5. Verified Role Examples & Test Coverage
- **Individual Receiver request accepted by Individual Donor**: Requester = *Riya Shah (`Individual Receiver`)*; Accepted By = *Aarav Patel (`Individual Donor`)*.
- **NGO request accepted by Individual Donor**: Requester = *Seva Roti Bank (`NGO`)*; Accepted By = *Aarav Patel (`Individual Donor`)*.
- **Individual Receiver request accepted by Business Donor**: Requester = *Riya Shah (`Individual Receiver`)*; Accepted By = *Royal Gujarati Thali House (`Business Donor`)*.
- **NGO request accepted by Business Donor**: Requester = *Seva Roti Bank (`NGO`)*; Accepted By = *Royal Gujarati Thali House (`Business Donor`)*.
- Verified via `ImpactDashboardAndWorkflowTest.acceptedByRoleNeverDisplaysNgoForDonorAcceptedRequests` and `DemoIntegrityValidator` (`acceptedByRole` never equals `"NGO"`).

---

## 6C. Admin Receivers Metrics & Role-Based Impact Dashboards

### Admin Dashboard: Registered Receivers vs Receivers Helped
- **Total Registered Receivers (`AdminStats.totalRegisteredReceivers`)**: Counts accounts in `users` where `role == "RECEIVER"` (clickable card opens `AdminUsersFragment` filtered to `FILTER_RECEIVERS`).
- **Receivers Helped (`AdminStats.receiversHelped`)**: Counts **unique `requesterId` UIDs** with `role == "RECEIVER"` who have at least one `Completed` food transaction (so completing 3 requests counts as `1` unique receiver helped; pending/rejected/cancelled requests count `0`). Clicking **Receivers Helped** opens `AdminUsersFragment` filtered to `FILTER_RECEIVERS_HELPED`.

### Food Donation Impact Dashboard (`ImpactDashboardActivity` / `ImpactDashboardFragment` / `ImpactCalculator`)
Available in Admin Drawer (`Impact Dashboard`), Donor Donations top button (`Impact Dashboard`), and NGO / Receiver Pickups top button (`Impact Dashboard`) with date-range filters (`All Time`, `This Week`, `This Month`, `3 Months`, `This Year`, `Custom Range`) and Canvas bar charts (`SimpleBarChartView`):
- **Admin Impact**: 25+ metrics covering registered/active/verified users per role, donations, meals distributed, unique Receivers & NGOs helped, estimated food waste prevented, and 4 charts (Monthly Donations, Monthly Meals, Food Categories, Registered Users by Role).
- **Donor Impact (Individual & Business)**: Published/Completed/Active/Expired/Cancelled counts, actual completed quantity distributed (by confirmed `completedQuantity`), NGOs helped, Receivers helped, business identity metrics, monthly chart, and recent completed transactions.
- **NGO Impact**: Request lifecycle breakdown, actual meals/units received, unique donors & business donors supporting the NGO, and **Donor-wise Contributions** list (`DonorContributionRow`: Donor name, Individual/Business badge, unit totals, transaction count, rating).
- **Individual Receiver Impact**: Total & completed collections, meals received, unique helping donors, monthly chart, and privacy-safe donor history.
- **Waste Prevention Estimation Rule**: Calculated strictly over `Completed` requests using transparent unit factors (`Plates` / `Meals` / `Dishes` = `0.40 kg`, `Packets` / `Boxes` = `0.35 kg`, `Pieces` = `0.15 kg`, `Kilograms` = `1.0 kg`, `Grams` = `0.001 kg`). Values are explicitly labelled *Estimated*.

---

## 6D. Urgent Food, Expiring Soon Notification System & Unified Map View

### 1. Urgent & Expiry Classification Rules (`ExpiryClassifier`)
`ExpiryClassifier.classify(donation, nowMs, thresholds)` computes exact tier status dynamically from `expiryTime`, `pickupDeadline`, and `isUrgent` (no duplicate `expiryAt` or `donationStatus` fields; reuses `expiryTime` and `status`):
- **`EXPIRED`** (`remaining <= 0` or `status == "Expired"`): Excluded from active List & Map food discovery, blocked inside `FoodRequestRepository` transactions (`submitFoodRequest` / `acceptFoodRequest`), and pending requests transition cleanly to `Expired` without deleting donation history.
- **`CRITICAL`** (`0 < remaining < 3 hours`): Highest active alert priority (`#B71C1C` Crimson marker).
- **`URGENT`** (`3–12 hours` remaining, OR donor toggled `isUrgent: true`, OR optional `pickupDeadline <= 12h`): High-priority pickup alert (`#EF6C00` Orange marker).
- **`EXPIRING_SOON`** (`12–24 hours` remaining and not `isUrgent`): Early warning tier (`#F9A825` Amber marker).
- **`NORMAL`** (`> 24 hours` remaining and not `isUrgent`): Standard available food (`#2E7D32` Green Veg / Red Non-Veg marker).
- Default thresholds (`3h`, `12h`, `24h`) live in `ExpiryClassifier.DEFAULT` and can be swapped via `ExpiryClassifier.Thresholds`.

### 2. Free-Tier Automated Notification Processing vs. Blaze Push Limitations
- **Distributed Free-Tier Architecture (`UrgentExpiryCoordinator` + `ExpiryMonitorJobService`)**:
  - Works on Firebase **Spark (Free)** plan without server credentials in Android code or paid billing.
  - Evaluates donations whenever Donor/Collector/Admin repositories observe active food AND runs periodically (~15 minutes) via Android's native `JobScheduler` (`ExpiryMonitorJobService`).
  - Uses deterministic `notifications/{eventKey}` IDs (`expsoon_<donId>_<uid>`, `urgent_<donId>_<uid>`, `crit_<donId>_<uid>`, `exp_donor_<donId>`, `exp_req_<reqId>`) so multiple devices scanning the same donation never generate duplicate notifications.
  - Targets eligible approved NGOs and Individual Receivers in the donation's city or `<= 25 km` radius (excluding blocked users and unapproved NGOs) AND sends milestone alerts to the Donor (`Approaching Expiry`, `Urgent Active`, `Urgent Request Received`, `Urgent Donation Completed`, `Donation Expired Uncollected`).
- **In-App Notifications vs. Unattended Push Notifications (Billing Notice)**:
  - **In-App Firestore Notifications (`deliveryChannel: "IN_APP"`)**: Fully active on Firebase Spark — saved atomically to `notifications/{id}`, badged on dashboard toolbars, filterable across **8 categories** (`All`, `Urgent Food`, `Expiring Soon`, `Requests`, `Accepted/Rejected`, `Pickup Updates`, `Completed Donations`, `System/Admin`), with mark-as-read & mark-all-as-read (permitted by updated `firestore.rules` allowing `isRead`, `deliveryStatus`, `readAt`).
  - **Serverless Scheduled / Background FCM Pushes**: True 24/7 server-side cron pushes when zero clients are online require Firebase **Blaze** (`firebase-functions` + Cloud Scheduler). No paid Cloud Scheduler trigger was silently enabled; [`firebase-functions/index.js`](firebase-functions/index.js) remains optional if you upgrade to Blaze.

### 3. Unified Receiver / NGO Filters & Fixed Map View (`NgoNearbyFragment`, `NgoViewModel`, `NearbyDonationsMapFragment`)
- **Map View Issues Resolved**:
  - Added `onMapViewShown()` and `focusOnFilteredData()` so toggling from List View to Map View or changing a City/Expiry filter animates directly to matching India markers instead of remaining stuck at overview zoom.
  - Fixed `NgoNearbyFragment.fetchNgoLocation()` with `fallbackToLastLocation()` and switched `MapUtil.calculateDistanceKm(...)` to pure Java Haversine so distance sorting/filtering never depends on stubbed `android.location.Location`.
- **Combined Filters Across Both List View & Map View (`NgoViewModel.filterAndSort`)**:
  - Quick filter chips: **All Available Food**, **Normal Food**, **Expiring Soon (12–24h)**, **Critical (< 3h)**, **Expired Food (History)**.
  - Combines freely with **City**, **Veg / Non-Veg**, **Food Category**, **Min Quantity**, **Verified Donors**, **Distance**, and keyword search (e.g., *Ahmedabad + Normal Food*, *Surat + Expiring Soon*, *Vadodara + Veg + Critical*).
  - **Map Markers & Legend**: Color-coded pins (`#B71C1C` Critical, `#EF6C00` Urgent, `#F9A825` Expiring Soon, `#2E7D32` Veg Normal, Non-Veg, `#757575` Expired History) + enriched marker tap card displaying food title, expiry tier badge, category, remaining qty & countdown, Donor/Business identity, pickup address & city, donation status, Google Maps navigation, and details button (`History Only` when expired).

### 4. Admin Urgent & Expiry Monitoring (`AdminOverviewFragment` + `AdminDonationsFragment`)
- `ImpactCalculator.computeAdminImpact` counts each Firestore donation into mutually-exclusive counters without double counting: `urgentDonations`, `expiringSoonDonations`, `criticalDonations`, `expiredDonations`, `urgentDistributedDonations`, and `expiredUncollectedDonations`.
- **Urgent & Expiry Monitoring** card on `AdminOverviewFragment` provides clickable **View Urgent / Critical** and **View Expired Uncollected** deep-filter buttons opening `AdminDonationsFragment`.

---

## 7. Firestore Database Documentation & Security Rules

### Collections
1. **`users/{uid}`**
   - Core fields: `uid`, `name`, `email`, `phone`, `role` (`DONOR`, `NGO`, `RECEIVER`, `ADMIN`), `address`, `city`, `latitude`, `longitude`, `photoUrl`, `fcmToken`, `isApproved`, `isBlocked`, `createdAt`.
   - Donor Identity: `donorType` (`INDIVIDUAL` / `BUSINESS`), `businessName`, `businessType`, `businessDescription`, `businessAddress`, `businessLogoUrl`.
   - NGO Fields: `regNo`, `certificateUrl` (Base64 Data URI), `ngoRejected`, `rejectionReason`.
   - Trust & Organic Leaderboard Metrics: `verificationBadge`, `verificationStatus` (`NONE`/`PENDING`/`APPROVED`/`REJECTED`), `averageRating`, `totalReviews`, `totalDonations`, `completedDonations`, `totalQuantityDonated`, `featured` (`boolean`).
2. **`donations/{donationId}`**
   - `id`, `donorId`, `donorDisplayName`, `donorType`, `donorVerifiedBadge`, `donorAverageRating`, `title`, `description`, `foodType` (`Veg`/`Non-Veg`), `foodCategory`, `totalQuantity`, `reservedQuantity`, `availableQuantity`, `completedQuantity`, `unit`, `requestCount`, `pendingRequestCount`, `packedTime`, `expiryTime`, `pickupDeadline`, `isUrgent`, `urgentAlertSent`, `expiringSoonAlertSent`, `criticalAlertSent`, `expiredAlertSent`, `imageUrl` (optional Base64 Data URI or `""`), `latitude`, `longitude`, `city`, `address`, `status`, `createdAt`, `updatedAt`.
3. **`foodRequests/{requestId}`**
   - `id`, `donationId`, `donationTitle`, `donorId`, `donorName`, `donorRole`, `requesterId`, `requesterName`, `requesterRole`, `requesterPhone`, `requestedQuantity`, `acceptedQuantity`, `completedQuantity`, `acceptedByUid`, `acceptedByName`, `acceptedByRole`, `acceptedAt`, `donorHandedOver`, `handedOverAt`, `receiverConfirmed`, `unit`, `message`, `status`, `donorResponse`, `pickupDateTime`, `pickupSlotText`, `donorRated`, `requesterRated`, `createdAt`, `updatedAt`, `completedAt`.
4. **`reviews/{requestId}_{reviewerId}`**
   - Deterministic composite document ID guarantees at most **1 review per reviewer per completed request**: `id`, `donationId`, `requestId`, `reviewerId`, `reviewerName`, `reviewerRole`, `targetUserId`, `targetName`, `rating` (1–5), `comment`, `createdAt`.
5. **`verificationRequests/{verifId}`**
   - `id`, `userId`, `userName`, `userRole`, `donorType`, `businessOrOrgName`, `requestedBadge`, `regNo`, `documentUrl`, `notes`, `status` (`PENDING`/`APPROVED`/`REJECTED`), `rejectionReason`, `reviewedBy`, `createdAt`, `reviewedAt`.
6. **`notifications/{notificationId}`**
   - `id`, `userId`, `title`, `message`, `type`, `donationId`, `requestId`, `broadcastId`, `eventKey`, `deliveryChannel` (`IN_APP`/`PUSH`), `deliveryStatus` (`SAVED`/`SENT`), `isRead`, `createdAt`.
7. **`broadcasts/{broadcastId}`** & **`reports/{reportId}`**
   - Audit logs for Admin broadcasts (`recipientCount`, `status: "SAVED_TO_FIRESTORE"`, `pushSent: false` unless Cloud Functions deployed) and user-submitted complaints.

### Security Enforcement ([`firestore.rules`](firestore.rules))
- Blocked users (`isBlocked: true`) and unapproved NGOs (`isApproved: false`) are blocked at both UI (`RoleRouter`) and Firestore rule level (`isNotBlocked()`, `isApprovedNgo()`, `isCollector()`).
- Self-signup restricts `users/{uid}` creation strictly to `DONOR`, `NGO`, or `RECEIVER` with `featured: false`, `verificationBadge: ''`.
- Users cannot escalate `role`, `isApproved`, `isBlocked`, `verificationBadge`, `featured`, or their own `averageRating`/`totalReviews`.
- `reviews/{requestId}_{reviewerId}` rejects self-reviews (`targetUserId != request.auth.uid`), requires the referenced `foodRequest` to have `status == 'Completed'`, forbids edits (`allow update: if false`), and allows deletion only by `isAdmin()`.
- `verificationRequests` can only be approved or rejected by `isAdmin()`.
- *Architecture Note*: Client-side atomic Firestore transactions handle quantity reservations and rating recomputations for zero-backend-cost Spark plan compatibility; [`firebase-functions/index.js`](firebase-functions/index.js) is included if you upgrade to Blaze for server-side FCM push dispatch.

---

## 8. Google Maps (India-Default) & Notification Architecture

- **India Default Region (`MapUtil`)**: Both `MapPickerActivity` and `NearbyDonationsMapFragment` initialize immediately on India (`22.5937, 78.9629`, zoom `4.8f`) — never defaulting to USA — and provide an **Indian City quick selector** covering Ahmedabad, Mumbai, Delhi, Bengaluru, Hyderabad, Chennai, Kolkata, Pune, Jaipur, Surat, and Vadodara.
- **Permission & GPS Handling**: When location permission is granted, GPS updates center the camera (`14f`/`12.5f`); when denied, a clear guidance message invites manual city/map selection without showing unrelated coordinates.
- **Notification Delivery Honesty (`AdminRepository` + `NotificationRepository`)**:
  - Creating a broadcast or donation event writes real `notifications/{id}` documents to Firestore in batches using deterministic dedupe `eventKey`s and awaits all batch commits before reporting success.
  - `BroadcastResult` distinguishes **saved in-app in Firestore** (`savedToFirestore = true`) from **device push delivery** (`pushSent = false` unless Cloud Functions in `firebase-functions/` are deployed on Firebase Blaze).

---

## 9. Firebase Configuration Instructions

1. Open [Firebase Console](https://console.firebase.google.com/) and create/select your project.
2. Register an Android app with exact package name **`com.foodconnect.app`** (add your debug SHA-1 fingerprint).
3. Download **`google-services.json`** and place it in **`app/google-services.json`**.
4. Enable **Build -> Authentication -> Sign-in method -> Email/Password**.
5. Create **Build -> Firestore Database** (no Firebase Storage bucket needed).
6. Paste the contents of [`firestore.rules`](firestore.rules) into **Firestore Database -> Rules** and click **Publish**.
7. Optional (recommended for sorted console queries): create the indexes listed in [`firestore.indexes.json`](firestore.indexes.json). (Client queries also sort in Java so missing composite indexes will not cause empty screens.)
8. Enable **Maps SDK for Android** in Google Cloud Console and add your key in `local.properties`:
   ```properties
   sdk.dir=C\:\\Users\\<YourUser>\\AppData\\Local\\Android\\Sdk
   MAPS_API_KEY=AIzaSyYourMapsApiKeyHere
   ```
   *(Do not commit `local.properties` or private API secrets to public repositories.)*
9. *(Optional)* To enable background device push notifications when the app is closed, upgrade to Firebase Blaze and deploy `firebase-functions/index.js`.

---

## 10. Admin Account & Test Account Setup

### Creating the First Admin Account (Secure Manual Process)
There are **no hardcoded Admin usernames or passwords** in the repository, and public registration cannot assign `ADMIN`.
1. Open **Firebase Console -> Build -> Authentication -> Users -> Add user**.
2. Enter your chosen Admin **Email** (username) and strong **Password**, then copy the generated **User UID**.
3. Open **Cloud Firestore -> `users`** -> **Add document** with **Document ID = `<copied UID>`** and set:
   - `uid` (`string`): `"<copied UID>"`
   - `name` (`string`): `"FoodConnect Admin"`
   - `email` (`string`): `"<Admin email>"`
   - `phone` (`string`): `"9876543210"`
   - `role` (`string`): **`"ADMIN"`**
   - `isApproved` (`boolean`): **`true`**
   - `isBlocked` (`boolean`): **`false`**
   - `createdAt` (`timestamp`): current timestamp
4. Open the app -> `LoginActivity` -> sign in with the Admin email & password -> complete email verification if prompted on first sign-in (`Resend Email`).

### Creating Test Role Accounts
No pre-seeded test accounts are shipped in source code. To test every workflow end-to-end on a device/emulator:
1. **Individual Donor**: Register on `RegisterActivity` choosing **Donor -> Individual**, verify email, sign in.
2. **Business Donor (Restaurant/Hotel)**: Register choosing **Donor -> Hotel / Restaurant**, fill business details, verify email, sign in.
3. **NGO**: Register choosing **NGO**, enter registration number + attach a certificate image, verify email, then sign in as **Admin** to approve the NGO in **NGO Approvals**.
4. **Individual Receiver**: Register choosing **Receiver** (no certificate needed), verify email, sign in.

---

## 11. Running & Building the Application

- **Required Software**: Android Studio (Hedgehog/Iguana+), JDK 17 (bundled Studio JBR), Android SDK Platform 34, Google Play Services emulator or physical Android device (API 24+).
- **Sync & Run in Android Studio**:
  1. Open the root folder `FoodConnect_New` in Android Studio.
  2. Verify `local.properties` contains `sdk.dir` and `MAPS_API_KEY`.
  3. Verify `app/google-services.json` is present.
  4. Click **Sync Project with Gradle Files**, then **Run `app`**.
- **Command-Line Build & Unit Tests**:
  ```powershell
  ./gradlew.bat testDebugUnitTest assembleDebug
  ```

---

## 12. Troubleshooting Guide

| Symptom / Error | Cause | Fix |
|---|---|---|
| **`PERMISSION_DENIED` on Firestore reads/writes** | Rules not published or user missing `users/{uid}` / blocked | Publish [`firestore.rules`](firestore.rules) and confirm `users/{uid}` exists with valid `role` & `isBlocked: false`. |
| **Empty food lists or missing notifications** | Unapproved NGO (`isApproved: false`), blocked account, or expired donations | Check user `isApproved` in Firestore; ensure test donations have a future `expiryTime`. |
| **Google Map shows blank/grey grid** | `MAPS_API_KEY` missing in `local.properties` or Maps SDK disabled | Set `MAPS_API_KEY` in `local.properties`, enable **Maps SDK for Android**, and clean/rebuild. |
| **Location shows error / denied dialog** | Runtime location permission denied on device/emulator | Grant permission in app settings or use the **Select Indian City** button / tap-to-pin on the map. |
| **`Please verify your email before signing in`** | Firebase Auth `emailVerified == false` | Click the link in inbox/spam, or tap **Resend Email** in the login banner. |
| **Push notification not popping when app killed** | Cloud Functions not deployed (Spark free tier) | In-app notifications in `NotificationsActivity` work on Spark; deploy `firebase-functions/` on Blaze for background FCM pushes. |
| **Image upload fails / rejected** | Unreadable gallery URI or camera permission denied | Allow camera permission or pick a valid JPEG/PNG image; food photo can also be omitted. |

---

## 13. Feature Implementation Status & Known Limitations

| Feature | Status | Notes |
|---|---|---|
| Donor dashboard (7 sections) | Implemented | `Active`, `Pending Requests`, `Accepted`, `Partially Accepted`, `Completed`, `Expired`, `Cancelled` tabs + 8 request filters + exact distributed totals |
| Donation history & 2-party pickup | Implemented | Retained across Completed/Expired/Cancelled; **Mark Handed Over** (`Awaiting Receiver Confirmation`) -> Collector **Confirm Received** (`1..acceptedQty`) |
| Role-based Impact Dashboards | Implemented | Admin (25+ metrics + 2 charts), Donor (Individual/Business), NGO (**Donor-wise Contributions**), Individual Receiver + Date filters |
| Partial food requests | Implemented | Option A (All Available) / Option B (Specific Qty), atomic `runTransaction`, auto-closes competing `Pending` as `Unavailable` on zero remaining |
| NGO dashboard | Implemented | List/Map toggle, request submission, pickup scheduling, receipt confirmation, Donor-wise impact, ratings |
| Receiver dashboard | Implemented | Dedicated `RECEIVER` signup (no NGO certificate), request/receipt confirmation/review flow & Receiver Impact |
| Admin dashboard | Implemented | Registered Receivers vs Receivers Helped (clickable cards), Impact Dashboard drawer item, NGO/verification approvals, moderation, broadcasts |
| Notifications | Implemented | Real Firestore batch in-app notifications, dedupe `eventKey`, unread toolbar badge (`NotificationHelper`); FCM push optional via Cloud Functions |
| Ratings and reviews | Implemented | Bidirectional 1–5 star ratings (`reviews/{requestId}_{reviewerId}`), duplicate/self-rating blocked |
| Google Maps (India) | Implemented | India center `(22.5937, 78.9629)`, GPS (`getLastLocation()` fallback) + manual Indian city/map selection in `MapPickerActivity`, `AddEditDonationActivity` & `ProfileFragment` |
| Food expiry & urgent alerts | Implemented | 5-tier `ExpiryClassifier` (`Normal`, `Expiring Soon`, `Urgent`, `Critical <3h`, `Expired`), `isUrgent` toggle, `UrgentExpiryCoordinator` + `ExpiryMonitorJobService`, stale pending request closure |
| Verification system | Implemented | `verificationRequests` submission + Admin approval/rejection + profile/card badges |
| Search and filters | Implemented | Combined **Expiry Tier + City + Category + Veg/Non-Veg + Distance + Urgent + Verified + 4 sort modes** synchronized between List & Map; 8 notification category chips |
| Featured donors & leaderboards | Implemented | Organic Featured, Top Donors, Active Restaurants, Highest-Rated, Monthly Champions (`DonorLeaderboardUtil`) |
| Part 6: Monetization & Ads | **Pending (Deferred)** | Paid ads, subscriptions, payment gateways, and paid promotions intentionally not implemented in this phase |

### Known Limitations
- **Image payload size**: Images use compressed Base64 Data URIs (`<= 220 KB`) in Firestore instead of Firebase Storage.
- **Automated background FCM push**: In-app notifications and foreground/data FCM handling (`FoodConnectMessagingService`) work without billing; sending unattended background pushes requires deploying `firebase-functions/` on Firebase Blaze.
- **On-device Firebase E2E runs**: Code compilation, XML resource linking, and JVM JUnit tests are verified offline; live Firebase Auth/Firestore/Maps network flows require a device/emulator connected to your Firebase project (`foodconnectnew`) with published rules.

---

## 14. Demo Data Seeding & Testing Environment

FoodConnect includes a large-scale, idempotent **Ahmedabad, Gujarat Demo Data Seeder & Testing Environment** designed to exercise every workflow, partial-quantity split, expiry window, notification event, review aggregation, verification queue, search/filter/sort mode, and Admin moderation view without touching real user data.

### 1. Demo Environment Overview & Scale (`demo_base_v1`)
All generated documents are stamped with **`isDemo: true`** and **`demoBatchId`** (e.g., `demo_base_v1`, `demo_extra_1`):
- **Users (`117`)**: `30` Individual Donors, `30` Business Donors (`Restaurant`, `Hotel`, `Cafe`, `Bakery`, `Catering service`, `Sweet shop`, `Grocery store`, `Food manufacturer`, `Event organizer`), `25` NGOs (`Verified`, `Pending`, `Rejected`, `Blocked`), `30` Individual Receivers, and `2` Demo Admin metadata accounts — across 15 Ahmedabad neighborhoods (`Navrangpura`, `Satellite`, `Vastrapur`, `Maninagar`, `Bopal`, `Thaltej`, `Prahlad Nagar`, `SG Highway`, `Chandkheda`, `Gota`, `Naranpura`, `Paldi`, `Ellisbridge`, `Bodakdev`, `Science City`) plus multi-city Indian pins (`Gandhinagar`, `Vadodara`, `Surat`, `Rajkot`, `Mumbai`, `Pune`).
- **Donations (`220`)**: Covers all **11 donation statuses** (incl. `Handed Over`), all **10 food categories**, all **7 quantity units** (never mixed per donation), **48+ partial-quantity splits** (including the 50-plate *Gujarati Thali* benchmark plus showcase donations owned by `demo_ind_001` & `demo_biz_001`), all expiry states (expired yesterday/today, `30m` & `1h` urgent, `3h`, tomorrow, `3d`), and empty-optional-field edge cases (`imageUrl: ""`, empty descriptions).
- **Food Requests (`250+`)**: Covers all **10 request statuses** (`Pending`, `Accepted`, `Rejected`, `Unavailable`, `Pickup Scheduled`, `Picked Up`, `Handed Over`, `Awaiting Receiver Confirmation`, `Completed`, `Cancelled`), multi-donor NGO contributions (`demo_ngo_001`), partial-receipt differences (`acceptedQuantity: 10`, `completedQuantity: 8`), explicit `acceptedByUid` / `acceptedByName` / `acceptedByRole` (never `"NGO"`), and exact `reserved + available == total` invariants.
- **Notifications (`560`)**: Covers Donor, NGO, Receiver, and Admin events (`NEW_DONATION`, `EXPIRY_SOON`, `URGENT_EXPIRY`, `CRITICAL_EXPIRY`, `FOOD_EXPIRED`, `FOOD_REQUEST`, `REQUEST_ACCEPTED`, `REQUEST_REJECTED`, `DONATION_STATUS`, `VERIFICATION_UPDATE`, `REVIEW_RECEIVED`, `ADMIN_BROADCAST`) across all 8 notification filter categories, read/unread states, and `HIGH`/`NORMAL` priorities.
- **Reviews (`150+`)**: Bidirectional 1–5 star ratings (`reviews/{requestId}_{reviewerId}`) linked strictly to `Completed` requests with recomputed `averageRating` & `totalReviews` on target user documents.
- **Verification Requests (`45`)**, **Reports (`20`)**, **Broadcasts (`6`)**: Multi-role queues for Admin review & moderation.

### 2. Demo Login Accounts & Secure Authentication Setup
Rather than polluting Firebase Auth with 115+ accounts, the Admin SDK CLI ([`tools/demo-seeder/seed.js`](tools/demo-seeder/seed.js)) provisions **7 verified runnable test logins** mapped to realistic demo profiles in Firestore:

| Role | Demo Email | Password Handling | Notes |
|---|---|---|---|
| **Individual Donor** | `demo.donor@foodconnect.in` | Uses `DEMO_PASSWORD` env var (default `FoodConnect@Demo123` if unset) | `Verified Individual Donor` in Navrangpura |
| **Business Donor** | `demo.business@foodconnect.in` | Same as above | *Royal Gujarati Thali House* (`BUSINESS` primary identity) |
| **Approved NGO** | `demo.ngo@foodconnect.in` | Same as above | `Verified NGO` in Vastrapur (`isApproved: true`) |
| **Pending NGO** | `demo.ngo.pending@foodconnect.in` | Same as above | Routes to `PendingApprovalActivity` (`isApproved: false`) |
| **Individual Receiver** | `demo.receiver@foodconnect.in` | Same as above | Receiver in Maninagar (`isApproved: true`) |
| **Demo Admin 1 & 2** | `demo.admin1@foodconnect.in` / `demo.admin2@foodconnect.in` | Same as above | Accesses `AdminDashboardActivity` (`role: "ADMIN"`) |

> **Security Note:** Firestore-only demo profiles (`demo_ind_002`..etc.) cannot log in directly or impersonate real users. Set a custom `DEMO_PASSWORD` before running `--seed-auth` on shared environments, and **never commit `serviceAccountKey.json`**.

### 3. Seeding, Appending, Inspecting, Validating & Resetting Demo Data

#### Option A: In-App Admin Console (`AdminDemoDataFragment`)
1. Sign in as an **Admin** (`AdminDashboardActivity`).
2. Open the drawer menu -> **Demo Data Manager**.
3. Available actions:
   - **Generate Demo Users (117)** / **Insert Full Demo Dataset (Idempotent)**: Writes `demo_base_v1` in chunked 400-op Firestore `WriteBatch` commits (re-running updates deterministic IDs without duplicating records).
   - **Generate Additional Demo Batch**: Creates `demo_extra_<N>` additive records cleanly.
   - **Check Existing Data & Collection Stats**: Displays per-collection demo counts vs. preserved real non-demo records.
   - **Validate Relationships & Integrity**: Runs `DemoIntegrityValidator` across live demo documents to check UIDs, units, `reserved + available == total`, non-negative stock, India bounds, and completed-request review integrity.
   - **Reset Demo Data (`isDemo` Only)**: Deletes ONLY documents where `isDemo == true`. Real users and real donations are never deleted.

#### Option B: Out-of-App Firebase Admin SDK CLI (`tools/demo-seeder/`)
```powershell
cd tools\demo-seeder
npm install
$env:GOOGLE_APPLICATION_CREDENTIALS="C:\path\to\serviceAccountKey.json"
$env:DEMO_PASSWORD="YourChosenDemoPassword123!"

node seed.js --seed-auth   # Create/verify the 7 runnable Firebase Auth test logins
node seed.js --seed-all    # Seed full idempotent Firestore dataset + Auth logins
node seed.js --more        # Append an additive demo_extra_N batch
node seed.js --stats       # View demo vs real record counts per collection
node seed.js --validate    # Run CLI relationship & quantity integrity checks
node seed.js --reset       # Delete ONLY records where isDemo === true
```

### 4. Demo Testing Results & Limitations
- **Verified JVM Test Suites (`40/40` tests passing, 0 failures, 0 skipped across 12 suites via `testDebugUnitTest`)**:
  - `UrgentExpirySystemTest` (5 tests): Verifies 5-tier `ExpiryClassifier` thresholds (`>24h`, `18h`, `5h`/`isUrgent`, `1h`, expired) using controlled timestamps, unified List/Map `City + Expiry Tier + Veg/Non-Veg` filtering (`Ahmedabad + Normal Food`, `Vadodara + Non-Veg + Critical`, `Surat + Expiring Soon`, Expired History isolation), collector/donor notification eligibility & deduplicated deterministic `eventKey`s, 8 notification filter categories, and mutually-exclusive Admin expiry monitoring stats.
  - `ImpactDashboardAndWorkflowTest` (5 tests): Verifies Admin `Total Registered Receivers` vs unique `Receivers Helped`, `acceptedByRole` / `getEffectiveAcceptedByRole()` never displaying `"NGO"` for Donor-accepted requests (incl. legacy corrupted fallback), partial receipt differences (`10` accepted -> `8` received) & NGO Donor-wise Contributions, India bounds rejecting US coordinates, and upgraded demo dataset integrity (`Unavailable`, `Awaiting Receiver Confirmation`, partial-receipt records).
  - `DemoDatasetIntegrityTest` (4 tests): Verifies 117 users, 220 donations, 250+ requests, 500+ notifications, 150+ reviews, 45 verifications, 20 reports, all statuses, all 7 units, all 15 Ahmedabad areas + outer Indian cities, deterministic idempotency, extra-batch isolation, and negative-quantity / self-review detection.
  - `PartialQuantitySimulationTest` (2 tests): Verifies the 50-plate *Gujarati Thali* scenarios (15 + 10 + 5 accepted = 30 reserved / 20 available; 25-plate over-request rejection; unit mismatch rejection; atomic fill to 0; cancellation restoration; 40+ partial donations with zero negative quantities).
  - `DemoEdgeCasesTest` (1 test): Verifies empty descriptions/images, min/max quantities (`1`/`500`), suspended users, `getDisplayIdentity()` showing business names, exact review averages, all 4 verification statuses, and all 5 organic leaderboard tabs.
  - Core unit suites (`AdminStatsTest`: 1, `DateUtilTest`: 6, `DonationFilterTest`: 3, `DonationQuantityTest`: 2, `DonorRankingTest`: 3, `MapUtilTest`: 4, `UserIdentityTest`: 4): `23/23` tests passing.
- **Node CLI Check**: `node --check tools/demo-seeder/seed.js` passed (`exit code 0`).
- **APK Build**: `assembleDebug` succeeded cleanly (`app/build/outputs/apk/debug/app-debug.apk`).
- **Known Limitations**:
  - **Firestore-only notifications**: Seeding `notifications` populates in-app history and toolbar unread badges directly; background OS push notifications require deploying `firebase-functions/` on Firebase Blaze.
  - **Live Firebase E2E execution**: Live network writes through `DemoDataRepository`, UI clicks, and Google Maps rendering require an Android emulator/device signed in to `foodconnectnew` with published [`firestore.rules`](firestore.rules).
