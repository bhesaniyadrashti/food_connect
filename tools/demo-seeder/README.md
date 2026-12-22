# FoodConnect Admin SDK Demo Seeder CLI

This Node.js CLI uses `firebase-admin` outside the Android app to:
1. Create/update the **7 real Firebase Authentication test login accounts** (1 Individual Donor, 1 Business Donor, 1 Approved NGO, 1 Pending NGO, 1 Individual Receiver, and 2 Admins) with `emailVerified: true` so testers can sign into every role immediately.
2. Seed, append additional batches, inspect collection statistics, validate dataset integrity, and safely reset ONLY `isDemo: true` records across Cloud Firestore.

## Prerequisites
- Node.js 18+
- A Firebase **Service Account JSON** downloaded from **Firebase Console -> Project Settings -> Service accounts -> Generate new private key**.
- **NEVER commit `serviceAccountKey.json` to Git.** It is excluded in `.gitignore`.

## Setup & Usage
```bash
cd tools/demo-seeder
npm install
# Set your downloaded service account path:
# Windows PowerShell:
$env:GOOGLE_APPLICATION_CREDENTIALS="C:\path\to\serviceAccountKey.json"

# 1. Create/verify the 7 runnable Firebase Auth test logins (reads password from DEMO_PASSWORD env or default Dev password):
node seed.js --seed-auth

# 2. Seed full idempotent Firestore dataset (or use the in-app Admin -> Demo Data Manager):
node seed.js --seed-all

# 3. Generate another additive batch:
node seed.js --more

# 4. Print live collection statistics & integrity check:
node seed.js --stats
node seed.js --validate

# 5. Reset ONLY isDemo == true Firestore records (never deletes real users/data):
node seed.js --reset
```
