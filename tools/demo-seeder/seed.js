#!/usr/bin/env node
/**
 * FoodConnect Secure Firebase Admin SDK Demo Seeder
 *
 * Provisions:
 *  - 7 runnable Firebase Authentication test logins (1 Individual Donor, 1 Business Donor,
 *    1 Approved NGO, 1 Pending NGO, 1 Receiver, 2 Admins) — NOT 115 Auth users.
 *  - Full idempotent Firestore dataset (users, donations, foodRequests, notifications,
 *    reviews, verificationRequests, reports, broadcasts) using Ahmedabad, Gujarat coordinates.
 *  - Safe reset (--reset) deleting ONLY records with `isDemo === true`.
 */

const fs = require("fs");
const path = require("path");
const admin = require("firebase-admin");

const BASE_BATCH_ID = "demo_base_v1";
const AUTH_PASSWORD = process.env.DEMO_PASSWORD || "FoodConnect@Demo123";

function initFirebaseAdmin() {
  const keyPath = process.env.GOOGLE_APPLICATION_CREDENTIALS
    || path.join(__dirname, "serviceAccountKey.json");

  if (!fs.existsSync(keyPath)) {
    console.error(
      "ERROR: Firebase service account JSON not found.\n"
      + "Set GOOGLE_APPLICATION_CREDENTIALS or place serviceAccountKey.json in tools/demo-seeder/ (gitignored)."
    );
    process.exit(1);
  }
  const serviceAccount = JSON.parse(fs.readFileSync(keyPath, "utf8"));
  admin.initializeApp({
    credential: admin.credential.cert(serviceAccount),
  });
  return { db: admin.firestore(), auth: admin.auth() };
}

const AHMEDABAD_AREAS = [
  { name: "Navrangpura", city: "Ahmedabad", addr: "Near Gujarat University, Navrangpura, Ahmedabad 380009", lat: 23.0365, lng: 72.5611 },
  { name: "Satellite", city: "Ahmedabad", addr: "Shivranjani Cross Road, Satellite, Ahmedabad 380015", lat: 23.0260, lng: 72.5240 },
  { name: "Vastrapur", city: "Ahmedabad", addr: "Near Vastrapur Lake, Vastrapur, Ahmedabad 380015", lat: 23.0389, lng: 72.5290 },
  { name: "Maninagar", city: "Ahmedabad", addr: "Near Kankaria Lake, Maninagar, Ahmedabad 380008", lat: 22.9962, lng: 72.6033 },
  { name: "Bopal", city: "Ahmedabad", addr: "Bopal Cross Road, Bopal, Ahmedabad 380058", lat: 23.0338, lng: 72.4634 },
  { name: "Thaltej", city: "Ahmedabad", addr: "Thaltej Cross Road, Thaltej, Ahmedabad 380059", lat: 23.0497, lng: 72.5023 },
  { name: "Prahlad Nagar", city: "Ahmedabad", addr: "100 Feet Anand Nagar Road, Prahlad Nagar, Ahmedabad 380015", lat: 23.0124, lng: 72.5096 },
  { name: "SG Highway", city: "Ahmedabad", addr: "Sarkhej-Gandhinagar Highway, Bodakdev, Ahmedabad 380054", lat: 23.0432, lng: 72.5082 },
  { name: "Chandkheda", city: "Ahmedabad", addr: "Visat Circle, Chandkheda, Ahmedabad 382424", lat: 23.1095, lng: 72.5877 },
  { name: "Gota", city: "Ahmedabad", addr: "Gota Cross Road, SG Highway, Ahmedabad 382481", lat: 23.0977, lng: 72.5491 },
  { name: "Naranpura", city: "Ahmedabad", addr: "Ankur Cross Road, Naranpura, Ahmedabad 380013", lat: 23.0533, lng: 72.5535 },
  { name: "Paldi", city: "Ahmedabad", addr: "Mahalaxmi Five Roads, Paldi, Ahmedabad 380007", lat: 23.0125, lng: 72.5621 },
  { name: "Ellisbridge", city: "Ahmedabad", addr: "Ashram Road, Ellisbridge, Ahmedabad 380006", lat: 23.0258, lng: 72.5714 },
  { name: "Bodakdev", city: "Ahmedabad", addr: "Judges Bungalow Road, Bodakdev, Ahmedabad 380054", lat: 23.0402, lng: 72.5177 },
  { name: "Science City", city: "Ahmedabad", addr: "Science City Road, Sola, Ahmedabad 380060", lat: 23.0772, lng: 72.4945 },
];

const OUTER_INDIA_AREAS = [
  { name: "Gandhinagar Sector 11", city: "Gandhinagar", addr: "Pathikashram, Sector 11, Gandhinagar 382011", lat: 23.2230, lng: 72.6500 },
  { name: "Alkapuri", city: "Vadodara", addr: "RC Dutt Road, Alkapuri, Vadodara 390007", lat: 22.3106, lng: 73.1726 },
  { name: "Adajan", city: "Surat", addr: "LP Savani Road, Adajan, Surat 395009", lat: 21.1959, lng: 72.7933 },
  { name: "Kalawad Road", city: "Rajkot", addr: "KKV Hall Circle, Kalawad Road, Rajkot 360005", lat: 22.2856, lng: 70.7751 },
  { name: "Andheri West", city: "Mumbai", addr: "Link Road, Andheri West, Mumbai 400053", lat: 19.1364, lng: 72.8296 },
  { name: "Kothrud", city: "Pune", addr: "Paud Road, Kothrud, Pune 411038", lat: 18.5074, lng: 73.8077 },
];

const DEMO_AUTH_ACCOUNTS = [
  {
    uid: "demo_ind_001",
    email: "demo.donor@foodconnect.in",
    displayName: "Aarav Patel",
    role: "DONOR",
    donorType: "INDIVIDUAL",
    approved: true,
    blocked: false,
    badge: "Verified Individual Donor",
    areaIdx: 0,
  },
  {
    uid: "demo_biz_001",
    email: "demo.business@foodconnect.in",
    displayName: "Royal Gujarati Thali House",
    role: "DONOR",
    donorType: "BUSINESS",
    businessName: "Royal Gujarati Thali House",
    businessType: "Restaurant",
    approved: true,
    blocked: false,
    badge: "Verified Restaurant",
    areaIdx: 1,
  },
  {
    uid: "demo_ngo_001",
    email: "demo.ngo@foodconnect.in",
    displayName: "Seva Roti Bank Ahmedabad",
    role: "NGO",
    regNo: "DEMO-NGO-GJ-202400",
    approved: true,
    blocked: false,
    badge: "Verified NGO",
    areaIdx: 2,
  },
  {
    uid: "demo_ngo_020",
    email: "demo.ngo.pending@foodconnect.in",
    displayName: "Harit Anna Seva Kendra",
    role: "NGO",
    regNo: "DEMO-NGO-GJ-202419",
    approved: false,
    blocked: false,
    badge: "",
    areaIdx: 3,
  },
  {
    uid: "demo_rec_001",
    email: "demo.receiver@foodconnect.in",
    displayName: "Riya Shah",
    role: "RECEIVER",
    approved: true,
    blocked: false,
    badge: "",
    areaIdx: 4,
  },
  {
    uid: "demo_admin_001",
    email: "demo.admin1@foodconnect.in",
    displayName: "Demo Moderator 1",
    role: "ADMIN",
    approved: true,
    blocked: false,
    badge: "Trusted Food Partner",
    areaIdx: 0,
  },
  {
    uid: "demo_admin_002",
    email: "demo.admin2@foodconnect.in",
    displayName: "Demo Moderator 2",
    role: "ADMIN",
    approved: true,
    blocked: false,
    badge: "Trusted Food Partner",
    areaIdx: 1,
  },
];

async function seedAuthAccounts(auth, db) {
  console.log("Provisioning 7 Firebase Authentication test accounts (emailVerified = true)...");
  const now = admin.firestore.Timestamp.now();

  for (const acc of DEMO_AUTH_ACCOUNTS) {
    try {
      await auth.updateUser(acc.uid, {
        email: acc.email,
        password: AUTH_PASSWORD,
        displayName: acc.displayName,
        emailVerified: true,
        disabled: false,
      });
    } catch (err) {
      if (err.code === "auth/user-not-found") {
        await auth.createUser({
          uid: acc.uid,
          email: acc.email,
          password: AUTH_PASSWORD,
          displayName: acc.displayName,
          emailVerified: true,
          disabled: false,
        });
      } else {
        throw err;
      }
    }

    const area = AHMEDABAD_AREAS[acc.areaIdx];
    const profileDoc = {
      uid: acc.uid,
      name: acc.displayName,
      email: acc.email,
      phone: "989800" + String(acc.areaIdx + 10).padStart(4, "0"),
      role: acc.role,
      address: area.addr,
      city: area.city,
      latitude: area.lat,
      longitude: area.lng,
      photoUrl: "",
      fcmToken: "",
      isApproved: acc.approved,
      isBlocked: acc.blocked,
      ngoRejected: false,
      rejectionReason: "",
      regNo: acc.regNo || "",
      certificateUrl: acc.role === "NGO" ? "https://via.placeholder.com/400x250.png?text=DEMO+NGO+CERT" : "",
      donorType: acc.donorType || "",
      businessName: acc.businessName || "",
      businessType: acc.businessType || "",
      businessDescription: acc.donorType === "BUSINESS" ? "Demo Ahmedabad Restaurant saving surplus meals." : "",
      businessAddress: acc.donorType === "BUSINESS" ? area.addr : "",
      businessLogoUrl: "",
      verificationBadge: acc.badge || "",
      verificationStatus: acc.approved ? (acc.badge ? "APPROVED" : "NONE") : "PENDING",
      featured: acc.uid === "demo_biz_001",
      createdAt: now,
      isDemo: true,
      demoBatchId: BASE_BATCH_ID,
    };
    await db.collection("users").doc(acc.uid).set(profileDoc, { merge: true });
    console.log(`  OK: ${acc.role.padEnd(8)} | ${acc.email} | uid=${acc.uid}`);
  }
}

async function commitBatchedWrites(db, ops) {
  const CHUNK = 400;
  for (let i = 0; i < ops.length; i += CHUNK) {
    const batch = db.batch();
    const slice = ops.slice(i, i + CHUNK);
    for (const op of slice) {
      batch.set(op.ref, op.data);
    }
    await batch.commit();
  }
}

function buildDataset(batchId, seq) {
  const nowMs = Date.now();
  const isBase = seq === 0;
  const p = isBase ? "demo_" : `demo_b${seq}_`;
  const ts = (ms) => admin.firestore.Timestamp.fromMillis(ms);

  const indCount = isBase ? 30 : 8;
  const bizCount = isBase ? 30 : 8;
  const ngoCount = isBase ? 25 : 7;
  const recCount = isBase ? 30 : 8;
  const adminCount = isBase ? 2 : 0;

  const users = [];
  const donations = [];
  const requests = [];
  const notifications = [];
  const reviews = [];
  const verifs = [];
  const reports = [];
  const broadcasts = [];

  const firstNames = ["Aarav", "Priya", "Rohan", "Kavita", "Dev", "Meera", "Karan", "Ananya", "Harsh", "Riya"];
  const lastNames = ["Patel", "Shah", "Mehta", "Desai", "Joshi", "Parikh", "Pandya", "Trivedi", "Modi", "Bhatt"];
  const bizTypes = ["Restaurant", "Hotel", "Cafe", "Bakery", "Catering service", "Sweet shop", "Grocery store", "Food manufacturer", "Event organizer", "Other"];
  const categories = ["Rice and meals", "Roti and chapati", "Vegetables", "Fruits", "Bakery products", "Snacks", "Packed food", "Sweets", "Dairy products", "Other food"];
  const units = ["Plates", "Meals", "Packets", "Kilograms", "Grams", "Boxes", "Pieces"];
  const foods = ["Gujarati Thali", "Vegetable Pulao", "Dal Rice", "Roti Sabzi", "Idli", "Dosa", "Sandwiches", "Bread", "Biscuits", "Fresh fruits", "Vegetable curry", "Khichdi", "Thepla", "Sweets", "Packed lunch boxes"];

  const donors = [];
  const collectors = [];
  const indDonors = [];
  const bizDonors = [];
  const ngos = [];
  const recs = [];

  for (let i = 0; i < indCount; i++) {
    const area = AHMEDABAD_AREAS[i % AHMEDABAD_AREAS.length];
    const uid = `${p}ind_${String(i + 1).padStart(3, "0")}`;
    const name = `${firstNames[(i + seq) % firstNames.length]} ${lastNames[(i * 2) % lastNames.length]}`;
    const blocked = i === indCount - 1;
    const verified = i < Math.floor(indCount / 2) && !blocked;
    const u = {
      uid, name, email: `${uid}@demo.foodconnect.in`, phone: String(9800000000 + seq * 10000 + i),
      role: "DONOR", donorType: "INDIVIDUAL", address: area.addr, city: area.city,
      latitude: area.lat, longitude: area.lng, photoUrl: "", fcmToken: "",
      isApproved: true, isBlocked: blocked, ngoRejected: false, rejectionReason: "",
      regNo: "", certificateUrl: "",
      verificationBadge: verified ? "Verified Individual Donor" : "",
      verificationStatus: verified ? "APPROVED" : "NONE",
      averageRating: 0, totalReviews: 0, totalDonations: 0, completedDonations: 0, totalQuantityDonated: 0,
      featured: i < 2, createdAt: ts(nowMs - i * 86400000), isDemo: true, demoBatchId: batchId,
    };
    if (uid === "demo_ind_001") u.email = "demo.donor@foodconnect.in";
    users.push(u);
    indDonors.push(u);
    if (!blocked && i < indCount - 2) donors.push(u);
  }

  for (let i = 0; i < bizCount; i++) {
    const area = AHMEDABAD_AREAS[(i + 2) % AHMEDABAD_AREAS.length];
    const uid = `${p}biz_${String(i + 1).padStart(3, "0")}`;
    const owner = `${firstNames[(i + 3) % firstNames.length]} ${lastNames[(i + 1) % lastNames.length]}`;
    const bizType = bizTypes[i % bizTypes.length];
    const bizName = i === 0 ? "Royal Gujarati Thali House" : `Ahmedabad ${bizType} #${seq * 30 + i + 1}`;
    const blocked = i === bizCount - 1;
    const verified = i < 18 && !blocked;
    const u = {
      uid, name: owner, email: `${uid}@demo.foodconnect.in`, phone: String(9810000000 + seq * 10000 + i),
      role: "DONOR", donorType: "BUSINESS", businessName: bizName, businessType: bizType,
      businessAddress: area.addr, businessDescription: `Demo ${bizType} in ${area.name}, Ahmedabad.`,
      businessLogoUrl: "", openingHours: "08:00 AM - 11:00 PM",
      address: area.addr, city: area.city, latitude: area.lat, longitude: area.lng,
      photoUrl: "", fcmToken: "", isApproved: true, isBlocked: blocked, ngoRejected: false, rejectionReason: "",
      regNo: "", certificateUrl: "",
      verificationBadge: verified ? (bizType === "Hotel" ? "Verified Hotel" : "Verified Restaurant") : "",
      verificationStatus: verified ? "APPROVED" : "PENDING",
      averageRating: 0, totalReviews: 0, totalDonations: 0, completedDonations: 0, totalQuantityDonated: 0,
      featured: i < 5, createdAt: ts(nowMs - i * 86400000), isDemo: true, demoBatchId: batchId,
    };
    if (uid === "demo_biz_001") u.email = "demo.business@foodconnect.in";
    users.push(u);
    bizDonors.push(u);
    if (!blocked) donors.push(u);
  }

  for (let i = 0; i < ngoCount; i++) {
    const area = AHMEDABAD_AREAS[(i + 5) % AHMEDABAD_AREAS.length];
    const uid = `${p}ngo_${String(i + 1).padStart(3, "0")}`;
    const approved = i < (isBase ? 15 : 5);
    const rejected = !approved && i < (isBase ? 19 : 6);
    const blocked = i === ngoCount - 1;
    const u = {
      uid, name: `Seva Collective NGO #${seq * 25 + i + 1}`,
      email: uid === "demo_ngo_001" ? "demo.ngo@foodconnect.in" : (uid === "demo_ngo_020" ? "demo.ngo.pending@foodconnect.in" : `${uid}@demo.foodconnect.in`),
      phone: String(9820000000 + seq * 10000 + i),
      role: "NGO", regNo: `DEMO-NGO-GJ-${202400 + seq * 100 + i}`,
      certificateUrl: "https://via.placeholder.com/400x250.png?text=DEMO+NGO+CERT",
      serviceArea: `${area.name} & 10 km`, address: area.addr, city: area.city,
      latitude: area.lat, longitude: area.lng, photoUrl: "", fcmToken: "",
      isApproved: approved, isBlocked: blocked, ngoRejected: rejected,
      rejectionReason: rejected ? "DEMO: Reg verification mismatch." : "",
      verificationBadge: approved ? "Verified NGO" : "",
      verificationStatus: approved ? "APPROVED" : (rejected ? "REJECTED" : "PENDING"),
      averageRating: 0, totalReviews: 0, createdAt: ts(nowMs - i * 86400000), isDemo: true, demoBatchId: batchId,
    };
    users.push(u);
    ngos.push(u);
    if (approved && !blocked) collectors.push(u);
  }

  for (let i = 0; i < recCount; i++) {
    const area = AHMEDABAD_AREAS[(i + 7) % AHMEDABAD_AREAS.length];
    const uid = `${p}rec_${String(i + 1).padStart(3, "0")}`;
    const blocked = i === recCount - 1;
    const u = {
      uid, name: `${firstNames[(i + 4) % firstNames.length]} ${lastNames[(i + 5) % lastNames.length]}`,
      email: uid === "demo_rec_001" ? "demo.receiver@foodconnect.in" : `${uid}@demo.foodconnect.in`,
      phone: String(9830000000 + seq * 10000 + i),
      role: "RECEIVER", address: area.addr, city: area.city, latitude: area.lat, longitude: area.lng,
      photoUrl: "", fcmToken: "", isApproved: true, isBlocked: blocked,
      averageRating: 0, totalReviews: 0, createdAt: ts(nowMs - i * 86400000), isDemo: true, demoBatchId: batchId,
    };
    users.push(u);
    recs.push(u);
    if (!blocked && i < recCount - 2) collectors.push(u);
  }

  for (let i = 0; i < adminCount; i++) {
    const uid = `${p}admin_${String(i + 1).padStart(3, "0")}`;
    const area = AHMEDABAD_AREAS[i];
    users.push({
      uid, name: `Demo Moderator ${i + 1}`, email: `demo.admin${i + 1}@foodconnect.in`,
      phone: String(9890000000 + i), role: "ADMIN",
      address: area.addr, city: area.city, latitude: area.lat, longitude: area.lng,
      isApproved: true, isBlocked: false, verificationBadge: "Trusted Food Partner",
      verificationStatus: "APPROVED", createdAt: ts(nowMs - 90 * 86400000), isDemo: true, demoBatchId: batchId,
    });
  }

  const statuses = [
    "Available", "Request Received", "Partially Reserved", "Fully Reserved",
    "Accepted", "Pickup Scheduled", "Picked Up", "Completed", "Expired", "Cancelled"
  ];
  const donCount = isBase ? 220 : 60;
  for (let i = 0; i < donCount; i++) {
    let donor = donors[i % donors.length];
    if (isBase && (i === 0 || i === 5 || i === 8)) donor = indDonors[0];
    else if (isBase && i >= 1 && i <= 4) donor = bizDonors[0];
    else if (isBase && i === 6) donor = bizDonors[1];
    else if (isBase && i === 7) donor = bizDonors[2];

    const isOuter = isBase && i >= donCount - 6;
    const area = isOuter
      ? OUTER_INDIA_AREAS[i % OUTER_INDIA_AREAS.length]
      : AHMEDABAD_AREAS[i % AHMEDABAD_AREAS.length];
    let status = i === 0 ? "Partially Reserved" : statuses[i % statuses.length];
    if (isBase) {
      if (i === 2) status = "Partially Reserved";
      else if (i === 1 || i === 3 || i === 7 || i === 8) status = "Completed";
      else if (i === 4) status = "Handed Over";
      else if (i === 5) status = "Request Received";
      else if (i === 6) status = "Fully Reserved";
    }
    const unit = (isBase && i <= 8) ? (i === 2 ? "Meals" : (i === 8 ? "Boxes" : "Plates")) : (i === 0 ? "Plates" : units[i % units.length]);
    let totalQty = i === 0 ? 50 : 20 + (i % 6) * 5;
    if (isBase && i === 1) totalQty = 40;
    else if (isBase && i === 2) totalQty = 28;
    else if (isBase && i === 3) totalQty = 20;
    else if (isBase && i === 4) totalQty = 20;
    else if (isBase && i === 5) totalQty = 30;
    else if (isBase && i === 6) totalQty = 20;
    else if (isBase && i === 7) totalQty = 35;
    else if (isBase && i === 8) totalQty = 24;

    let reservedQty = 0;
    let completedDonQty = 0;
    const donId = `${p}don_${String(i + 1).padStart(4, "0")}`;
    const expHoursOptions = [1, 5, 18, 30, 72];
    const expMs = status === "Expired"
      ? (nowMs - 3600000 * ((i % 24) + 1))
      : (nowMs + 3600000 * expHoursOptions[i % expHoursOptions.length]);
    const isUrgentFlag = status !== "Expired" && (i % 10 === 1);
    const donorRoleLabel = donor.donorType === "BUSINESS" ? "Business Donor" : "Individual Donor";
    const donorDisplay = donor.businessName || donor.name;

    const reqCreated = (q, reqStatus, col, msg, compQtyOverride) => {
      const reqId = `${p}req_${String(requests.length + 1).padStart(4, "0")}`;
      const isAccLike = ["Accepted", "Pickup Scheduled", "Picked Up", "Handed Over", "Awaiting Receiver Confirmation", "Completed"].includes(reqStatus);
      const isComp = reqStatus === "Completed";
      const effComp = isComp ? (compQtyOverride || q) : 0;
      const rObj = {
        id: reqId, donationId: donId, donationTitle: i === 0 ? "Gujarati Thali" : foods[i % foods.length],
        donorId: donor.uid, donorName: donorDisplay, donorRole: donorRoleLabel,
        requesterId: col.uid, requesterName: col.name, requesterRole: col.role,
        requesterPhone: col.phone, requestedQuantity: q, unit, message: msg,
        pickupAddress: area.addr, status: reqStatus,
        acceptedByUid: isAccLike ? donor.uid : "",
        acceptedByName: isAccLike ? donorDisplay : "",
        acceptedByRole: isAccLike ? donorRoleLabel : "",
        acceptedAt: isAccLike ? ts(nowMs - 1200000) : null,
        acceptedQuantity: isAccLike ? q : 0,
        completedQuantity: effComp,
        donorHandedOver: ["Handed Over", "Awaiting Receiver Confirmation", "Completed"].includes(reqStatus),
        receiverConfirmed: isComp,
        createdAt: ts(nowMs - 1800000), updatedAt: ts(nowMs - 900000),
        isDemo: true, demoBatchId: batchId,
      };
      requests.push(rObj);
      if (isAccLike) {
        reservedQty += isComp ? effComp : q;
      }
      if (isComp) {
        completedDonQty += effComp;
        reviews.push({
          id: `${reqId}_${col.uid}`, donationId: donId, requestId: reqId,
          reviewerId: col.uid, reviewerName: col.name, reviewerRole: col.role,
          targetUserId: donor.uid, targetName: donorDisplay,
          rating: 4 + (requests.length % 2), comment: "Smooth India pickup!", category: "Food quality",
          createdAt: ts(nowMs - 300000), isDemo: true, demoBatchId: batchId,
        });
        if (requests.length % 2 === 0) {
          reviews.push({
            id: `${reqId}_${donor.uid}`, donationId: donId, requestId: reqId,
            reviewerId: donor.uid, reviewerName: donorDisplay, reviewerRole: "DONOR",
            targetUserId: col.uid, targetName: col.name,
            rating: 5, comment: "Punctual collector & clean coordination.", category: "Timely pickup",
            createdAt: ts(nowMs - 240000), isDemo: true, demoBatchId: batchId,
          });
        }
      }
    };

    if (isBase && i === 0) {
      reqCreated(15, "Accepted", ngos[0], "NGO A 15 plates");
      reqCreated(10, "Accepted", ngos[1], "NGO B 10 plates");
      reqCreated(5, "Accepted", recs[0], "Receiver A 5 plates");
      reqCreated(20, "Pending", ngos[2], "NGO C 20 plates pending");
    } else if (isBase && i === 1) {
      reqCreated(20, "Completed", ngos[0], "Collected 20 plates from Royal Gujarati Thali House.");
      reqCreated(10, "Completed", recs[0], "Collected 10 plates cleanly.");
      reqCreated(10, "Completed", recs[1], "Final 10 plates completed.");
    } else if (isBase && i === 2) {
      reqCreated(10, "Completed", ngos[0], "Accepted 10 meals, confirmed 8 meals received.", 8);
      reqCreated(18, "Completed", recs[0], "Confirmed all 18 meals received.", 18);
    } else if (isBase && i === 3) {
      reqCreated(20, "Completed", ngos[0], "All 20 plates delivered.");
    } else if (isBase && i === 4) {
      reqCreated(12, "Awaiting Receiver Confirmation", ngos[0], "Handed over 12 plates to NGO.");
      reqCreated(8, "Awaiting Receiver Confirmation", recs[0], "Handed over 8 plates to Receiver.");
    } else if (isBase && i === 5) {
      reqCreated(10, "Pending", ngos[0], "NGO requesting 10 plates.");
      reqCreated(2, "Pending", recs[0], "Receiver requesting 2 plates.");
    } else if (isBase && i === 6) {
      reqCreated(20, "Accepted", ngos[1], "Full 20 plates reserved.");
      reqCreated(5, "Unavailable", recs[0], "Competing request closed after full reservation.");
    } else if (isBase && i === 7) {
      reqCreated(20, "Completed", ngos[0], "Collected 20 plates.");
      reqCreated(15, "Completed", recs[0], "Collected 15 plates.");
    } else if (isBase && i === 8) {
      reqCreated(14, "Completed", ngos[0], "Collected 14 boxes.");
      reqCreated(10, "Completed", recs[0], "Collected 10 boxes.");
    } else if (status === "Partially Reserved") {
      reqCreated(Math.floor(totalQty / 2), "Accepted", collectors[i % collectors.length], "Approved partial batch.");
      reqCreated(totalQty - reservedQty, "Pending", collectors[(i + 1) % collectors.length], "Requesting remaining.");
    } else if (status === "Completed") {
      if (totalQty >= 12) {
        const p1 = Math.floor(totalQty / 3);
        const p2 = Math.floor(totalQty / 3);
        const p3 = totalQty - p1 - p2;
        reqCreated(p1, "Completed", collectors[i % collectors.length], "Partial pickup 1 completed.");
        reqCreated(p2, "Completed", collectors[(i + 1) % collectors.length], "Partial pickup 2 completed.");
        reqCreated(p3, "Completed", collectors[(i + 2) % collectors.length], "Partial pickup 3 completed.");
      } else {
        reqCreated(totalQty, "Completed", collectors[i % collectors.length], "Completed pickup.");
      }
    } else if (status === "Cancelled") {
      reqCreated(Math.max(1, Math.floor(totalQty / 2)), "Cancelled", collectors[i % collectors.length], "Withdrawn before pickup.");
    } else if (status === "Available" && i % 2 === 0) {
      reqCreated(Math.max(1, Math.min(totalQty, 3)), ((i / 2) % 2 === 0) ? "Rejected" : "Cancelled", collectors[i % collectors.length], "Closed without reserving stock.");
    } else if (status === "Fully Reserved" || status === "Accepted") {
      reqCreated(totalQty, "Accepted", collectors[i % collectors.length], "Full pickup.");
    } else if (status === "Pickup Scheduled" || status === "Picked Up") {
      reqCreated(totalQty, status, collectors[i % collectors.length], `Marked ${status}.`);
    } else if (status === "Request Received") {
      reqCreated(Math.max(1, Math.floor(totalQty / 2)), "Pending", collectors[i % collectors.length], "Pending approval.");
    }

    const availableQty = Math.max(0, totalQty - reservedQty);
    donations.push({
      id: donId, donorId: donor.uid, donorDisplayName: donorDisplay,
      donorType: donor.donorType, donorVerifiedBadge: donor.verificationBadge || "",
      donorAverageRating: 4.5, title: i === 0 ? "Gujarati Thali" : `${foods[i % foods.length]} (${area.name})`,
      description: `Fresh hygienic food ready for rescue in ${area.city}.`,
      foodType: i % 9 === 0 ? "Non-Veg" : "Veg",
      foodCategory: i === 0 ? "Rice and meals" : categories[i % categories.length],
      quantity: totalQty, totalQuantity: totalQty, reservedQuantity: reservedQty,
      availableQuantity: availableQty, completedQuantity: completedDonQty,
      unit, requestCount: 1, pendingRequestCount: status === "Request Received" || status === "Partially Reserved" ? 1 : 0,
      packedTime: ts(nowMs - 3600000), expiryTime: ts(expMs),
      imageUrl: "", latitude: area.lat, longitude: area.lng, city: area.city, address: area.addr,
      status, acceptedBy: reservedQty > 0 ? collectors[i % collectors.length].uid : "",
      createdAt: ts(nowMs - (i % 30) * 86400000), updatedAt: ts(nowMs - 600000),
      isUrgent: isUrgentFlag,
      criticalAlertSent: expMs > nowMs && (expMs - nowMs) < 3 * 3600000,
      urgentAlertSent: isUrgentFlag || (expMs > nowMs && (expMs - nowMs) <= 12 * 3600000),
      expiringSoonAlertSent: expMs > nowMs && (expMs - nowMs) <= 24 * 3600000,
      expiredAlertSent: status === "Expired",
      isDemo: true, demoBatchId: batchId,
    });
  }

  const notifTypes = [
    "URGENT_EXPIRY", "EXPIRY_SOON", "CRITICAL_EXPIRY", "FOOD_EXPIRED",
    "FOOD_REQUEST", "REQUEST_ACCEPTED", "DONATION_STATUS", "ADMIN_BROADCAST", "NEW_DONATION"
  ];
  const targetNotifs = isBase ? 540 : 160;
  for (let i = 0; i < targetNotifs; i++) {
    const u = users[i % (users.length - 1)];
    const d = donations[i % donations.length];
    const nid = `${p}notif_${String(i + 1).padStart(4, "0")}`;
    const nType = notifTypes[i % notifTypes.length];
    notifications.push({
      id: nid, userId: u.uid,
      title: nType === "CRITICAL_EXPIRY" ? "Critical Expiry Alert!" : (nType === "URGENT_EXPIRY" ? "New Urgent Food Available" : (nType === "EXPIRY_SOON" ? "Food Expiring Soon" : (nType === "FOOD_EXPIRED" ? "Food Already Expired" : "FoodConnect Activity Update"))),
      message: `Update on ${d.title} (${d.city})`, type: nType,
      donationId: d.id, requestId: "", eventKey: nid, deliveryChannel: "IN_APP", deliveryStatus: "SAVED",
      priority: ["CRITICAL_EXPIRY", "URGENT_EXPIRY"].includes(nType) || i % 4 === 0 ? "HIGH" : "NORMAL",
      isRead: i % 3 === 0,
      createdAt: ts(nowMs - i * 60000), isDemo: true, demoBatchId: batchId,
    });
  }

  const verCount = Math.min(isBase ? 45 : 15, users.length);
  for (let i = 0; i < verCount; i++) {
    const u = users[i];
    verifs.push({
      id: `${p}verif_${String(i + 1).padStart(3, "0")}`, userId: u.uid, userName: u.name,
      userRole: u.role, donorType: u.donorType || "", businessOrOrgName: u.businessName || u.name,
      requestedBadge: u.verificationBadge || "Trusted Food Partner", regNo: u.regNo || `DEMO-REG-${1000 + i}`,
      documentUrl: "", notes: "Demo verification record",
      status: ["APPROVED", "PENDING", "REJECTED", "MORE_INFO_REQUIRED"][i % 4],
      rejectionReason: "", reviewedBy: "demo_admin_001",
      createdAt: ts(nowMs - i * 86400000), isDemo: true, demoBatchId: batchId,
    });
  }

  for (let i = 0; i < (isBase ? 20 : 5); i++) {
    reports.push({
      id: `${p}rep_${String(i + 1).padStart(3, "0")}`,
      userId: collectors[i % collectors.length].uid,
      reportType: "DONATION", targetId: donations[i].id, status: i % 3 === 0 ? "RESOLVED" : "OPEN",
      message: "[DEMO REPORT] Sample pickup coordination feedback.",
      createdAt: ts(nowMs - i * 86400000), isDemo: true, demoBatchId: batchId,
    });
  }

  return { users, donations, requests, notifications, reviews, verifs, reports, broadcasts };
}

async function seedAll(db, batchId, seq) {
  const ds = buildDataset(batchId, seq);
  const ops = [
    ...ds.users.map((x) => ({ ref: db.collection("users").doc(x.uid), data: x })),
    ...ds.donations.map((x) => ({ ref: db.collection("donations").doc(x.id), data: x })),
    ...ds.requests.map((x) => ({ ref: db.collection("foodRequests").doc(x.id), data: x })),
    ...ds.notifications.map((x) => ({ ref: db.collection("notifications").doc(x.id), data: x })),
    ...ds.reviews.map((x) => ({ ref: db.collection("reviews").doc(x.id), data: x })),
    ...ds.verifs.map((x) => ({ ref: db.collection("verificationRequests").doc(x.id), data: x })),
    ...ds.reports.map((x) => ({ ref: db.collection("reports").doc(x.id), data: x })),
  ];
  await commitBatchedWrites(db, ops);
  console.log(`Seeded batch "${batchId}": users=${ds.users.length}, donations=${ds.donations.length}, requests=${ds.requests.length}, notifications=${ds.notifications.length}, reviews=${ds.reviews.length}, verifications=${ds.verifs.length}, reports=${ds.reports.length}`);
}

async function printStats(db) {
  const cols = ["users", "donations", "foodRequests", "notifications", "reviews", "verificationRequests", "reports", "broadcasts"];
  console.log("Firestore Collection Statistics (Demo vs Real):");
  for (const col of cols) {
    const snap = await db.collection(col).get();
    let demo = 0, real = 0;
    snap.forEach((doc) => (doc.get("isDemo") === true ? demo++ : real++));
    console.log(`  ${col.padEnd(22)} total=${String(snap.size).padStart(4)}  demo=${String(demo).padStart(4)}  real=${String(real).padStart(4)}`);
  }
}

async function resetDemo(db) {
  const cols = ["foodRequests", "reviews", "notifications", "verificationRequests", "reports", "broadcasts", "donations", "users"];
  let totalDeleted = 0;
  for (const col of cols) {
    const snap = await db.collection(col).where("isDemo", "==", true).get();
    const refs = snap.docs.filter((d) => d.get("isDemo") === true).map((d) => d.ref);
    for (let i = 0; i < refs.length; i += 400) {
      const batch = db.batch();
      refs.slice(i, i + 400).forEach((r) => batch.delete(r));
      await batch.commit();
    }
    totalDeleted += refs.length;
    console.log(`  Deleted ${refs.length} demo docs from ${col}`);
  }
  console.log(`Reset complete. Total demo records deleted: ${totalDeleted} (real records preserved).`);
}

async function validateDemo(db) {
  const [uSnap, dSnap, rSnap, revSnap] = await Promise.all([
    db.collection("users").get(),
    db.collection("donations").where("isDemo", "==", true).get(),
    db.collection("foodRequests").where("isDemo", "==", true).get(),
    db.collection("reviews").where("isDemo", "==", true).get(),
  ]);
  const userIds = new Set(uSnap.docs.map((d) => d.id));
  const donMap = new Map(dSnap.docs.map((d) => [d.id, d.data()]));
  const reqMap = new Map(rSnap.docs.map((d) => [d.id, d.data()]));
  const errors = [];

  for (const [id, d] of donMap.entries()) {
    if (!userIds.has(d.donorId)) errors.push(`Donation ${id} missing donorId ${d.donorId}`);
    if ((d.availableQuantity ?? 0) < 0 || (d.reservedQuantity ?? 0) < 0) errors.push(`Donation ${id} negative qty`);
    if ((d.reservedQuantity ?? 0) + (d.availableQuantity ?? 0) !== d.totalQuantity) errors.push(`Donation ${id} qty sum mismatch`);
  }
  for (const [id, r] of reqMap.entries()) {
    if (!donMap.has(r.donationId)) errors.push(`Request ${id} missing donation ${r.donationId}`);
    if (!userIds.has(r.requesterId)) errors.push(`Request ${id} missing requester ${r.requesterId}`);
  }
  for (const doc of revSnap.docs) {
    const rev = doc.data();
    const req = reqMap.get(rev.requestId);
    if (!req || req.status !== "Completed") errors.push(`Review ${doc.id} non-completed request`);
    if (rev.reviewerId === rev.targetUserId) errors.push(`Review ${doc.id} self-review`);
  }
  console.log(`Validation complete: donations=${donMap.size}, requests=${reqMap.size}, reviews=${revSnap.size}, errors=${errors.length}`);
  if (errors.length > 0) console.log(errors.slice(0, 10));
}

(async function main() {
  const args = process.argv.slice(2);
  const { db, auth } = initFirebaseAdmin();
  if (args.includes("--seed-auth")) {
    await seedAuthAccounts(auth, db);
  } else if (args.includes("--seed-all")) {
    await seedAll(db, BASE_BATCH_ID, 0);
    await seedAuthAccounts(auth, db);
  } else if (args.includes("--more")) {
    const snap = await db.collection("users").where("isDemo", "==", true).get();
    const batches = new Set();
    snap.forEach((d) => {
      const b = d.get("demoBatchId");
      if (b && b.startsWith("demo_extra_")) batches.add(b);
    });
    const seq = batches.size + 1;
    await seedAll(db, `demo_extra_${seq}`, seq);
  } else if (args.includes("--stats")) {
    await printStats(db);
  } else if (args.includes("--validate")) {
    await validateDemo(db);
  } else if (args.includes("--reset")) {
    await resetDemo(db);
  } else {
    console.log("Usage: node seed.js [--seed-auth | --seed-all | --more | --stats | --validate | --reset]");
  }
  process.exit(0);
})().catch((err) => {
  console.error(err);
  process.exit(1);
});
