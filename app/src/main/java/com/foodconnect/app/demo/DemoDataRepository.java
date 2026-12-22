package com.foodconnect.app.demo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.models.User;
import com.foodconnect.app.models.VerificationRequest;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.Resource;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Admin-gated repository for idempotent Firestore demo data seeding, collection statistics,
 * relationship integrity validation, additional batch generation, and safe demo-only resets.
 */
public class DemoDataRepository {

    private static final int BATCH_CHUNK_LIMIT = 400;

    public static class OperationReport {
        public final String title;
        public final String batchId;
        public final int usersCount;
        public final int businessProfilesCount;
        public final int donationsCount;
        public final int requestsCount;
        public final int notificationsCount;
        public final int reviewsCount;
        public final int verificationsCount;
        public final int reportsCount;
        public final int broadcastsCount;
        public final int realRecordsPreserved;
        public final int failedWrites;
        public final List<String> validationErrors;
        public final String extraNotes;

        public OperationReport(String title,
                               String batchId,
                               int usersCount,
                               int businessProfilesCount,
                               int donationsCount,
                               int requestsCount,
                               int notificationsCount,
                               int reviewsCount,
                               int verificationsCount,
                               int reportsCount,
                               int broadcastsCount,
                               int realRecordsPreserved,
                               int failedWrites,
                               List<String> validationErrors,
                               String extraNotes) {
            this.title = title;
            this.batchId = batchId;
            this.usersCount = usersCount;
            this.businessProfilesCount = businessProfilesCount;
            this.donationsCount = donationsCount;
            this.requestsCount = requestsCount;
            this.notificationsCount = notificationsCount;
            this.reviewsCount = reviewsCount;
            this.verificationsCount = verificationsCount;
            this.reportsCount = reportsCount;
            this.broadcastsCount = broadcastsCount;
            this.realRecordsPreserved = realRecordsPreserved;
            this.failedWrites = failedWrites;
            this.validationErrors = validationErrors;
            this.extraNotes = extraNotes;
        }
    }

    private interface AdminAction {
        void execute(@NonNull String adminUid);
    }

    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    public DemoDataRepository() {
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
    }

    private void verifyAdminAndRun(MutableLiveData<Resource<OperationReport>> liveData,
                                   AdminAction action) {
        liveData.setValue(Resource.loading());
        FirebaseUser current = firebaseAuth.getCurrentUser();
        if (current == null) {
            liveData.setValue(Resource.error("Authentication required."));
            return;
        }
        firestore.collection(Constants.COLLECTION_USERS)
                .document(current.getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    String role = doc.getString("role");
                    Boolean blocked = doc.getBoolean("isBlocked");
                    if (!Constants.ROLE_ADMIN.equals(role) || Boolean.TRUE.equals(blocked)) {
                        liveData.setValue(Resource.error("Unauthorized: Admin privileges required."));
                        return;
                    }
                    action.execute(current.getUid());
                })
                .addOnFailureListener(e -> liveData.setValue(Resource.error(getFriendlyError(e))));
    }

    public LiveData<Resource<OperationReport>> seedDemoUsersOnly() {
        MutableLiveData<Resource<OperationReport>> result = new MutableLiveData<>();
        verifyAdminAndRun(result, adminUid -> {
            DemoDataset ds = DemoDatasetBuilder.buildBaseDataset(System.currentTimeMillis());
            List<WriteOp> ops = new ArrayList<>();
            int bizCount = 0;
            for (User u : ds.users) {
                if (u.isBusinessDonor()) bizCount++;
                ops.add(new WriteOp(
                        firestore.collection(Constants.COLLECTION_USERS).document(u.getUid()), u));
            }
            final int finalBiz = bizCount;
            commitWriteOps(ops, (failed) -> result.setValue(Resource.success(new OperationReport(
                    "Demo Users Seeded (Idempotent)",
                    ds.demoBatchId,
                    ds.users.size(),
                    finalBiz,
                    0, 0, 0, 0, 0, 0, 0,
                    0,
                    failed,
                    new ArrayList<>(),
                    "Note: Firestore demo profiles cannot sign in with Firebase Auth unless Auth logins are created via the Admin SDK script (`tools/demo-seeder`)."
            ))));
        });
        return result;
    }

    public LiveData<Resource<OperationReport>> insertBaseDemoDataset() {
        MutableLiveData<Resource<OperationReport>> result = new MutableLiveData<>();
        verifyAdminAndRun(result, adminUid -> {
            DemoDataset ds = DemoDatasetBuilder.buildBaseDataset(System.currentTimeMillis());
            DemoIntegrityValidator.ValidationResult val = DemoIntegrityValidator.validate(
                    ds.users, ds.donations, ds.foodRequests, ds.reviews, ds.notifications, ds.verificationRequests);
            if (!val.valid) {
                result.setValue(Resource.error("Dataset validation failed: " + val.errors.get(0)));
                return;
            }
            writeDataset(ds, "Full Demo Dataset Inserted (Idempotent)", val.errors, result);
        });
        return result;
    }

    public LiveData<Resource<OperationReport>> generateAdditionalDemoBatch() {
        MutableLiveData<Resource<OperationReport>> result = new MutableLiveData<>();
        verifyAdminAndRun(result, adminUid ->
                firestore.collection(Constants.COLLECTION_USERS)
                        .whereEqualTo("isDemo", true)
                        .get()
                        .addOnSuccessListener(snaps -> {
                            Set<String> batches = new HashSet<>();
                            for (DocumentSnapshot doc : snaps.getDocuments()) {
                                String b = doc.getString("demoBatchId");
                                if (b != null && b.startsWith("demo_extra_")) {
                                    batches.add(b);
                                }
                            }
                            int nextSeq = batches.size() + 1;
                            while (batches.contains("demo_extra_" + nextSeq)) {
                                nextSeq++;
                            }
                            DemoDataset ds = DemoDatasetBuilder.buildExtraBatch(nextSeq, System.currentTimeMillis());
                            DemoIntegrityValidator.ValidationResult val = DemoIntegrityValidator.validate(
                                    ds.users, ds.donations, ds.foodRequests, ds.reviews, ds.notifications, ds.verificationRequests);
                            writeDataset(ds, "Generated Additional Demo Batch #" + nextSeq, val.errors, result);
                        })
                        .addOnFailureListener(e -> result.setValue(Resource.error(getFriendlyError(e)))));
        return result;
    }

    private void writeDataset(DemoDataset ds,
                              String title,
                              List<String> validationErrors,
                              MutableLiveData<Resource<OperationReport>> result) {
        List<WriteOp> ops = new ArrayList<>();
        int bizCount = 0;
        for (User u : ds.users) {
            if (u.isBusinessDonor()) bizCount++;
            ops.add(new WriteOp(firestore.collection(Constants.COLLECTION_USERS).document(u.getUid()), u));
        }
        for (Donation d : ds.donations) {
            ops.add(new WriteOp(firestore.collection(Constants.COLLECTION_DONATIONS).document(d.getId()), d));
        }
        for (FoodRequest fr : ds.foodRequests) {
            ops.add(new WriteOp(firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).document(fr.getId()), fr));
        }
        for (VerificationRequest vr : ds.verificationRequests) {
            ops.add(new WriteOp(firestore.collection(Constants.COLLECTION_VERIFICATION_REQUESTS).document(vr.getId()), vr));
        }
        for (Review r : ds.reviews) {
            ops.add(new WriteOp(firestore.collection(Constants.COLLECTION_REVIEWS).document(r.getId()), r));
        }
        for (AppNotification n : ds.notifications) {
            ops.add(new WriteOp(firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document(n.getId()), n));
        }
        for (com.foodconnect.app.models.Report rep : ds.reports) {
            ops.add(new WriteOp(firestore.collection(Constants.COLLECTION_REPORTS).document(rep.getId()), rep));
        }
        for (Map<String, Object> bc : ds.broadcasts) {
            String id = String.valueOf(bc.get("id"));
            ops.add(new WriteOp(firestore.collection(Constants.COLLECTION_BROADCASTS).document(id), bc));
        }

        final int finalBiz = bizCount;
        commitWriteOps(ops, failed -> {
            Map<String, Integer> statusMap = ds.getDonationStatusCounts();
            StringBuilder notes = new StringBuilder("Donation Status Coverage: ");
            for (Map.Entry<String, Integer> entry : statusMap.entrySet()) {
                notes.append(entry.getKey()).append("=").append(entry.getValue()).append("  ");
            }
            result.setValue(Resource.success(new OperationReport(
                    title,
                    ds.demoBatchId,
                    ds.users.size(),
                    finalBiz,
                    ds.donations.size(),
                    ds.foodRequests.size(),
                    ds.notifications.size(),
                    ds.reviews.size(),
                    ds.verificationRequests.size(),
                    ds.reports.size(),
                    ds.broadcasts.size(),
                    0,
                    failed,
                    validationErrors,
                    notes.toString().trim()
            )));
        });
    }

    public LiveData<Resource<OperationReport>> inspectDemoAndCollectionStats() {
        MutableLiveData<Resource<OperationReport>> result = new MutableLiveData<>();
        verifyAdminAndRun(result, adminUid -> {
            Task<com.google.firebase.firestore.QuerySnapshot> tUsers = firestore.collection(Constants.COLLECTION_USERS).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tDon = firestore.collection(Constants.COLLECTION_DONATIONS).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tReq = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tNotif = firestore.collection(Constants.COLLECTION_NOTIFICATIONS).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tRev = firestore.collection(Constants.COLLECTION_REVIEWS).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tVer = firestore.collection(Constants.COLLECTION_VERIFICATION_REQUESTS).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tRep = firestore.collection(Constants.COLLECTION_REPORTS).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tBc = firestore.collection(Constants.COLLECTION_BROADCASTS).get();

            Tasks.whenAllComplete(tUsers, tDon, tReq, tNotif, tRev, tVer, tRep, tBc)
                    .addOnCompleteListener(all -> {
                        int demoUsers = 0, demoBiz = 0, demoDon = 0, demoReq = 0, demoNotif = 0;
                        int demoRev = 0, demoVer = 0, demoRep = 0, demoBc = 0, realCount = 0;
                        Set<String> batchIds = new HashSet<>();

                        if (tUsers.isSuccessful()) {
                            for (DocumentSnapshot doc : tUsers.getResult().getDocuments()) {
                                if (Boolean.TRUE.equals(doc.getBoolean("isDemo"))) {
                                    demoUsers++;
                                    if (Constants.DONOR_TYPE_BUSINESS.equals(doc.getString("donorType"))) demoBiz++;
                                    String b = doc.getString("demoBatchId");
                                    if (b != null) batchIds.add(b);
                                } else {
                                    realCount++;
                                }
                            }
                        }
                        if (tDon.isSuccessful()) {
                            for (DocumentSnapshot d : tDon.getResult().getDocuments()) {
                                if (Boolean.TRUE.equals(d.getBoolean("isDemo"))) demoDon++;
                                else realCount++;
                            }
                        }
                        if (tReq.isSuccessful()) {
                            for (DocumentSnapshot d : tReq.getResult().getDocuments()) {
                                if (Boolean.TRUE.equals(d.getBoolean("isDemo"))) demoReq++;
                                else realCount++;
                            }
                        }
                        if (tNotif.isSuccessful()) {
                            for (DocumentSnapshot d : tNotif.getResult().getDocuments()) {
                                if (Boolean.TRUE.equals(d.getBoolean("isDemo"))) demoNotif++;
                                else realCount++;
                            }
                        }
                        if (tRev.isSuccessful()) {
                            for (DocumentSnapshot d : tRev.getResult().getDocuments()) {
                                if (Boolean.TRUE.equals(d.getBoolean("isDemo"))) demoRev++;
                                else realCount++;
                            }
                        }
                        if (tVer.isSuccessful()) {
                            for (DocumentSnapshot d : tVer.getResult().getDocuments()) {
                                if (Boolean.TRUE.equals(d.getBoolean("isDemo"))) demoVer++;
                                else realCount++;
                            }
                        }
                        if (tRep.isSuccessful()) {
                            for (DocumentSnapshot d : tRep.getResult().getDocuments()) {
                                if (Boolean.TRUE.equals(d.getBoolean("isDemo"))) demoRep++;
                                else realCount++;
                            }
                        }
                        if (tBc.isSuccessful()) {
                            for (DocumentSnapshot d : tBc.getResult().getDocuments()) {
                                if (Boolean.TRUE.equals(d.getBoolean("isDemo"))) demoBc++;
                                else realCount++;
                            }
                        }

                        String notes = batchIds.isEmpty()
                                ? "No demo batches present yet. Real Firestore documents untouched: " + realCount
                                : "Active Demo Batches: " + String.join(", ", batchIds)
                                + " | Real Non-Demo Docs: " + realCount;

                        result.setValue(Resource.success(new OperationReport(
                                "Live Firestore Collection Statistics",
                                batchIds.isEmpty() ? "none" : String.join(", ", batchIds),
                                demoUsers, demoBiz, demoDon, demoReq, demoNotif,
                                demoRev, demoVer, demoRep, demoBc, realCount,
                                0, new ArrayList<>(), notes
                        )));
                    });
        });
        return result;
    }

    public LiveData<Resource<OperationReport>> validateLiveDemoIntegrity() {
        MutableLiveData<Resource<OperationReport>> result = new MutableLiveData<>();
        verifyAdminAndRun(result, adminUid -> {
            Task<com.google.firebase.firestore.QuerySnapshot> tUsers = firestore.collection(Constants.COLLECTION_USERS).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tDon = firestore.collection(Constants.COLLECTION_DONATIONS).whereEqualTo("isDemo", true).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tReq = firestore.collection(Constants.COLLECTION_FOOD_REQUESTS).whereEqualTo("isDemo", true).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tRev = firestore.collection(Constants.COLLECTION_REVIEWS).whereEqualTo("isDemo", true).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tNotif = firestore.collection(Constants.COLLECTION_NOTIFICATIONS).whereEqualTo("isDemo", true).get();
            Task<com.google.firebase.firestore.QuerySnapshot> tVer = firestore.collection(Constants.COLLECTION_VERIFICATION_REQUESTS).whereEqualTo("isDemo", true).get();

            Tasks.whenAllComplete(tUsers, tDon, tReq, tRev, tNotif, tVer).addOnCompleteListener(all -> {
                List<User> users = new ArrayList<>();
                List<Donation> donations = new ArrayList<>();
                List<FoodRequest> requests = new ArrayList<>();
                List<Review> reviews = new ArrayList<>();
                List<AppNotification> notifications = new ArrayList<>();
                List<VerificationRequest> verifs = new ArrayList<>();

                int bizCount = 0;
                if (tUsers.isSuccessful()) {
                    for (DocumentSnapshot doc : tUsers.getResult().getDocuments()) {
                        User u = doc.toObject(User.class);
                        if (u != null) {
                            u.setUid(doc.getId());
                            users.add(u);
                            if (u.isDemo() && u.isBusinessDonor()) bizCount++;
                        }
                    }
                }
                if (tDon.isSuccessful()) {
                    for (DocumentSnapshot doc : tDon.getResult().getDocuments()) {
                        Donation d = doc.toObject(Donation.class);
                        if (d != null) {
                            d.setId(doc.getId());
                            donations.add(d);
                        }
                    }
                }
                if (tReq.isSuccessful()) {
                    for (DocumentSnapshot doc : tReq.getResult().getDocuments()) {
                        FoodRequest fr = doc.toObject(FoodRequest.class);
                        if (fr != null) {
                            fr.setId(doc.getId());
                            requests.add(fr);
                        }
                    }
                }
                if (tRev.isSuccessful()) {
                    for (DocumentSnapshot doc : tRev.getResult().getDocuments()) {
                        Review r = doc.toObject(Review.class);
                        if (r != null) {
                            r.setId(doc.getId());
                            reviews.add(r);
                        }
                    }
                }
                if (tNotif.isSuccessful()) {
                    for (DocumentSnapshot doc : tNotif.getResult().getDocuments()) {
                        AppNotification n = doc.toObject(AppNotification.class);
                        if (n != null) {
                            n.setId(doc.getId());
                            notifications.add(n);
                        }
                    }
                }
                if (tVer.isSuccessful()) {
                    for (DocumentSnapshot doc : tVer.getResult().getDocuments()) {
                        VerificationRequest vr = doc.toObject(VerificationRequest.class);
                        if (vr != null) {
                            vr.setId(doc.getId());
                            verifs.add(vr);
                        }
                    }
                }

                DemoIntegrityValidator.ValidationResult val = DemoIntegrityValidator.validate(
                        users, donations, requests, reviews, notifications, verifs);

                result.setValue(Resource.success(new OperationReport(
                        val.valid ? "Demo Integrity Check: PASSED" : "Demo Integrity Check: ISSUES FOUND",
                        "live",
                        users.size(), bizCount, donations.size(), requests.size(),
                        notifications.size(), reviews.size(), verifs.size(), 0, 0, 0,
                        val.errors.size(), val.errors,
                        val.valid
                                ? "All live demo references, quantities, units, coordinates, and reviews passed integrity checks."
                                : "See invalid relationships below."
                )));
            });
        });
        return result;
    }

    /**
     * Deletes ONLY records marked with `isDemo == true` across all collections.
     * Never deletes real users, real donations, or real application records.
     */
    public LiveData<Resource<OperationReport>> resetDemoDataOnly() {
        MutableLiveData<Resource<OperationReport>> result = new MutableLiveData<>();
        verifyAdminAndRun(result, adminUid -> {
            String[] collections = {
                    Constants.COLLECTION_FOOD_REQUESTS,
                    Constants.COLLECTION_REVIEWS,
                    Constants.COLLECTION_NOTIFICATIONS,
                    Constants.COLLECTION_VERIFICATION_REQUESTS,
                    Constants.COLLECTION_REPORTS,
                    Constants.COLLECTION_BROADCASTS,
                    Constants.COLLECTION_DONATIONS,
                    Constants.COLLECTION_USERS
            };
            List<Task<com.google.firebase.firestore.QuerySnapshot>> fetchTasks = new ArrayList<>();
            for (String col : collections) {
                fetchTasks.add(firestore.collection(col).whereEqualTo("isDemo", true).get());
            }
            Tasks.whenAllComplete(fetchTasks).addOnCompleteListener(all -> {
                List<DocumentReference> toDelete = new ArrayList<>();
                Map<String, Integer> deletedByCol = new HashMap<>();
                for (int i = 0; i < collections.length; i++) {
                    Task<com.google.firebase.firestore.QuerySnapshot> t = fetchTasks.get(i);
                    int count = 0;
                    if (t.isSuccessful() && t.getResult() != null) {
                        for (DocumentSnapshot doc : t.getResult().getDocuments()) {
                            // Double guard: only delete if boolean isDemo is explicitly true
                            if (Boolean.TRUE.equals(doc.getBoolean("isDemo"))) {
                                toDelete.add(doc.getReference());
                                count++;
                            }
                        }
                    }
                    deletedByCol.put(collections[i], count);
                }

                commitDeleteRefs(toDelete, failed -> result.setValue(Resource.success(new OperationReport(
                        "Demo Data Reset Complete (Real Data Preserved)",
                        "cleared",
                        deletedByCol.getOrDefault(Constants.COLLECTION_USERS, 0),
                        0,
                        deletedByCol.getOrDefault(Constants.COLLECTION_DONATIONS, 0),
                        deletedByCol.getOrDefault(Constants.COLLECTION_FOOD_REQUESTS, 0),
                        deletedByCol.getOrDefault(Constants.COLLECTION_NOTIFICATIONS, 0),
                        deletedByCol.getOrDefault(Constants.COLLECTION_REVIEWS, 0),
                        deletedByCol.getOrDefault(Constants.COLLECTION_VERIFICATION_REQUESTS, 0),
                        deletedByCol.getOrDefault(Constants.COLLECTION_REPORTS, 0),
                        deletedByCol.getOrDefault(Constants.COLLECTION_BROADCASTS, 0),
                        0,
                        failed,
                        new ArrayList<>(),
                        "Deleted only documents with isDemo=true. Total deleted: " + (toDelete.size() - failed)
                ))));
            });
        });
        return result;
    }

    private static class WriteOp {
        final DocumentReference ref;
        final Object data;

        WriteOp(DocumentReference ref, Object data) {
            this.ref = ref;
            this.data = data;
        }
    }

    private interface BatchCompleteCallback {
        void onComplete(int failedOps);
    }

    private void commitWriteOps(List<WriteOp> ops, BatchCompleteCallback callback) {
        if (ops.isEmpty()) {
            callback.onComplete(0);
            return;
        }
        List<Task<Void>> batchTasks = new ArrayList<>();
        List<Integer> chunkSizes = new ArrayList<>();
        for (int i = 0; i < ops.size(); i += BATCH_CHUNK_LIMIT) {
            int end = Math.min(i + BATCH_CHUNK_LIMIT, ops.size());
            WriteBatch batch = firestore.batch();
            for (int j = i; j < end; j++) {
                WriteOp op = ops.get(j);
                batch.set(op.ref, op.data);
            }
            batchTasks.add(batch.commit());
            chunkSizes.add(end - i);
        }
        Tasks.whenAllComplete(batchTasks).addOnCompleteListener(all -> {
            int failed = 0;
            for (int i = 0; i < batchTasks.size(); i++) {
                if (!batchTasks.get(i).isSuccessful()) {
                    failed += chunkSizes.get(i);
                }
            }
            callback.onComplete(failed);
        });
    }

    private void commitDeleteRefs(List<DocumentReference> refs, BatchCompleteCallback callback) {
        if (refs.isEmpty()) {
            callback.onComplete(0);
            return;
        }
        List<Task<Void>> batchTasks = new ArrayList<>();
        List<Integer> chunkSizes = new ArrayList<>();
        for (int i = 0; i < refs.size(); i += BATCH_CHUNK_LIMIT) {
            int end = Math.min(i + BATCH_CHUNK_LIMIT, refs.size());
            WriteBatch batch = firestore.batch();
            for (int j = i; j < end; j++) {
                batch.delete(refs.get(j));
            }
            batchTasks.add(batch.commit());
            chunkSizes.add(end - i);
        }
        Tasks.whenAllComplete(batchTasks).addOnCompleteListener(all -> {
            int failed = 0;
            for (int i = 0; i < batchTasks.size(); i++) {
                if (!batchTasks.get(i).isSuccessful()) {
                    failed += chunkSizes.get(i);
                }
            }
            callback.onComplete(failed);
        });
    }

    private String getFriendlyError(Exception e) {
        if (e != null && e.getMessage() != null && !e.getMessage().isEmpty()) {
            return e.getMessage();
        }
        return "Unexpected error during demo data operation.";
    }
}
