const { onDocumentCreated, onDocumentUpdated, onDocumentDeleted } = require("firebase-functions/v2/firestore");
const admin = require("firebase-admin");

admin.initializeApp();
const db = admin.firestore();

const MAX_NEARBY_KM = 25;

/**
 * Computes Haversine distance in km between two lat/lng coordinates.
 */
function haversineKm(lat1, lng1, lat2, lng2) {
  const toRad = (deg) => (deg * Math.PI) / 180;
  const R = 6371;
  const dLat = toRad(lat2 - lat1);
  const dLng = toRad(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) *
    Math.sin(dLng / 2) * Math.sin(dLng / 2);
  return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

/**
 * Persists notifications/{id} docs and sends FCM multicast in chunks of 500.
 */
async function dispatchNotifications(recipients, title, body, type, donationId = "") {
  if (!recipients || recipients.length === 0) {
    return;
  }

  const now = admin.firestore.FieldValue.serverTimestamp();
  const tokens = [];

  // Firestore batch limit is 500 writes
  for (let i = 0; i < recipients.length; i += 450) {
    const chunk = recipients.slice(i, i + 450);
    const batch = db.batch();
    for (const user of chunk) {
      const notifRef = db.collection("notifications").doc();
      batch.set(notifRef, {
        userId: user.uid,
        title,
        message: body,
        type,
        donationId: donationId || "",
        isRead: false,
        createdAt: now,
      });
      if (user.fcmToken && typeof user.fcmToken === "string" && user.fcmToken.trim() !== "") {
        tokens.push(user.fcmToken.trim());
      }
    }
    await batch.commit();
  }

  for (let i = 0; i < tokens.length; i += 500) {
    const tokenChunk = tokens.slice(i, i + 500);
    await admin.messaging().sendEachForMulticast({
      tokens: tokenChunk,
      notification: { title, body },
      data: {
        title,
        body,
        type,
        donationId: donationId || "",
      },
      android: {
        priority: "high",
        notification: {
          channelId: "foodconnect_general_channel",
        },
      },
    });
  }
}

/**
 * 1. New donation posted -> notify nearby approved NGOs.
 */
exports.onDonationCreated = onDocumentCreated("donations/{donationId}", async (event) => {
  const donation = event.data?.data();
  if (!donation || donation.status !== "Available") return;

  const donationId = event.params.donationId;
  const ngoSnap = await db
    .collection("users")
    .where("role", "in", ["NGO", "RECEIVER"])
    .where("isApproved", "==", true)
    .where("isBlocked", "==", false)
    .get();

  const recipients = [];
  ngoSnap.forEach((doc) => {
    const ngo = doc.data();
    const hasNgoCoords = typeof ngo.latitude === "number" && typeof ngo.longitude === "number"
      && (ngo.latitude !== 0 || ngo.longitude !== 0);
    const hasDonationCoords = typeof donation.latitude === "number" && typeof donation.longitude === "number";

    if (hasNgoCoords && hasDonationCoords) {
      const dist = haversineKm(ngo.latitude, ngo.longitude, donation.latitude, donation.longitude);
      if (dist <= MAX_NEARBY_KM) {
        recipients.push({ uid: doc.id, fcmToken: ngo.fcmToken });
      }
    } else {
      recipients.push({ uid: doc.id, fcmToken: ngo.fcmToken });
    }
  });

  const title = "New Food Donation Available";
  const body = `${donation.title} (${donation.foodType}, serves ${donation.quantity}) near ${donation.address}`;
  await dispatchNotifications(recipients, title, body, "NEW_DONATION", donationId);
});

/**
 * 2 & 3. Donation status transitions:
 * - Available -> Accepted: notify donor
 * - Accepted -> Picked Up / Completed / Cancelled: notify both donor and NGO
 */
exports.onDonationUpdated = onDocumentUpdated("donations/{donationId}", async (event) => {
  const before = event.data?.before?.data();
  const after = event.data?.after?.data();
  if (!before || !after) return;

  if (before.status === after.status) return;

  const donationId = event.params.donationId;
  const donorSnap = after.donorId ? await db.collection("users").doc(after.donorId).get() : null;
  const ngoSnap = after.acceptedBy ? await db.collection("users").doc(after.acceptedBy).get() : null;

  if (after.status === "Accepted" && donorSnap && donorSnap.exists) {
    const ngoName = ngoSnap && ngoSnap.exists ? ngoSnap.data().name : "An NGO";
    await dispatchNotifications(
      [{ uid: donorSnap.id, fcmToken: donorSnap.data().fcmToken }],
      "Donation Accepted!",
      `${ngoName} accepted your "${after.title}" donation and will pick it up soon.`,
      "DONATION_ACCEPTED",
      donationId
    );
    return;
  }

  if (["Picked Up", "Completed", "Cancelled"].includes(after.status)) {
    const recipients = [];
    if (donorSnap && donorSnap.exists) {
      recipients.push({ uid: donorSnap.id, fcmToken: donorSnap.data().fcmToken });
    }
    if (ngoSnap && ngoSnap.exists) {
      recipients.push({ uid: ngoSnap.id, fcmToken: ngoSnap.data().fcmToken });
    }
    const title = `Donation ${after.status}`;
    const body = `"${after.title}" status changed to ${after.status}.`;
    await dispatchNotifications(recipients, title, body, "DONATION_STATUS", donationId);
  }
});

/**
 * 4. NGO approved or rejected by Admin -> notify NGO.
 */
exports.onUserUpdated = onDocumentUpdated("users/{uid}", async (event) => {
  const before = event.data?.before?.data();
  const after = event.data?.after?.data();
  if (!before || !after || after.role !== "NGO") return;

  const uid = event.params.uid;
  if (!before.isApproved && after.isApproved) {
    await dispatchNotifications(
      [{ uid, fcmToken: after.fcmToken }],
      "NGO Account Approved",
      "Your NGO verification was approved! You can now sign in and accept food donations.",
      "NGO_APPROVAL",
      ""
    );
  } else if (!before.ngoRejected && after.ngoRejected) {
    await dispatchNotifications(
      [{ uid, fcmToken: after.fcmToken }],
      "NGO Verification Update",
      after.rejectionReason || "Your NGO registration was rejected by the administrator.",
      "NGO_APPROVAL",
      ""
    );
  }
});

/**
 * 5. Admin broadcast written to `broadcasts/{id}` -> notify selected group (ALL / DONOR / NGO).
 */
exports.onBroadcastCreated = onDocumentCreated("broadcasts/{broadcastId}", async (event) => {
  const data = event.data?.data();
  if (!data) return;

  const targetGroup = data.targetGroup || "ALL";
  let query = db.collection("users").where("isBlocked", "==", false);
  if (targetGroup === "DONOR" || targetGroup === "NGO" || targetGroup === "RECEIVER") {
    query = query.where("role", "==", targetGroup);
  }

  const snap = await query.get();
  const recipients = [];
  snap.forEach((doc) => {
    const user = doc.data();
    if (user.role !== "ADMIN") {
      recipients.push({ uid: doc.id, fcmToken: user.fcmToken });
    }
  });

  await dispatchNotifications(
    recipients,
    data.title || "FoodConnect Announcement",
    data.message || "",
    "ADMIN_BROADCAST",
    ""
  );
});

/**
 * 6. Admin deletes a user document -> remove corresponding Firebase Auth account cleanly.
 */
exports.onUserDeleted = onDocumentDeleted("users/{uid}", async (event) => {
  const uid = event.params.uid;
  if (!uid) return;
  try {
    await admin.auth().deleteUser(uid);
  } catch (err) {
    if (err.code !== "auth/user-not-found") {
      console.error("Failed to delete auth user:", uid, err);
    }
  }
});
