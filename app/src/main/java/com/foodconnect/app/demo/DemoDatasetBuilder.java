package com.foodconnect.app.demo;

import com.foodconnect.app.models.AppNotification;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.models.FoodRequest;
import com.foodconnect.app.models.Report;
import com.foodconnect.app.models.Review;
import com.foodconnect.app.models.User;
import com.foodconnect.app.models.VerificationRequest;
import com.foodconnect.app.repositories.VerificationRepository;
import com.foodconnect.app.utils.Constants;
import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Deterministic, idempotent builder producing a complete Ahmedabad-centered multi-role dataset
 * covering every FoodConnect workflow, donation/request status, partial-quantity split, notification
 * event, bidirectional review, verification request, edge case, and leaderboard metric.
 */
public final class DemoDatasetBuilder {

    public static final String BASE_BATCH_ID = "demo_base_v1";

    private static final String[] FIRST_NAMES = {
            "Aarav", "Priya", "Rohan", "Kavita", "Dev", "Meera", "Karan", "Ananya",
            "Siddharth", "Neha", "Jay", "Pooja", "Harsh", "Riya", "Nikhil", "Sneha",
            "Yash", "Dhvani", "Manav", "Tanya", "Vivek", "Isha", "Parth", "Komal",
            "Pranav", "Sonal", "Chirag", "Nidhi", "Kunal", "Bhavna"
    };

    private static final String[] LAST_NAMES = {
            "Patel", "Shah", "Mehta", "Desai", "Joshi", "Parikh", "Pandya", "Trivedi",
            "Modi", "Bhatt", "Vyas", "Kulkarni", "Dave", "Raval", "Soni"
    };

    private static final String[] BUSINESS_NAMES = {
            "Royal Gujarati Thali House", "Annapurna Heritage Hotel", "Sabarmati Courtyard Cafe",
            "Swad Bakery & Oven", "Kankaria Grand Catering", "Rasoi Royal Kitchen",
            "Shree Laxmi Sweet Mart", "Gujarat Green Grocery Hub", "Navrangpura Feast Bakers",
            "Saffron Event Organizers", "Manek Chowk Tiffin Express", "Vastrapur Veg Pavilion",
            "Satellite Artisan Patisserie", "Thaltej Spice Kitchen", "Prahlad Nagar Bistro",
            "Bopal Farm Fresh Mart", "Bodakdev Banquet Catering", "Gota Daily Breads",
            "Paldi Heritage Dining", "Ellisbridge Mithai Palace", "CG Road Roastery & Cafe",
            "Science City Culinary Works", "Naranpura Community Kitchen", "Chandkheda Hotel Horizon",
            "Ambawadi Organic Foods", "Ashram Road Delights", "Sindhu Bhavan Grand Hotel",
            "Khaman & Farsan Factory", "Nehrunagar Bakehouse", "Mirzapur Royal Caterers"
    };

    private static final String[] NGO_NAMES = {
            "Seva Roti Bank Ahmedabad", "Annakshetra Hunger Relief Trust", "Aashray Charitable Foundation",
            "Jeevandhara Food Rescue NGO", "Sabarmati Care Collective", "Umeed Community Kitchen",
            "Manav Seva Samiti Gujarat", "Karuna Sahyog Kendra", "Prerna Food Share Trust",
            "Navjivan Relief Mission", "Sankalp Zero Hunger NGO", "Navrangpura Welfare Society",
            "Nirman Sahayata Trust", "Aarogyam Nutrition Foundation", "Gyanodaya Child Feed NGO",
            "Pahal Urban Relief NGO", "Satkarma Anna Daan Sanstha", "Kalyani Mahila Mandal",
            "Daya Care Trust Ahmedabad", "Harit Anna Seva Kendra", "Samvedna Aid Network",
            "Vishwas Slum Support Trust", "Mitra Food Distribution NGO", "Abhay Shelter Collective",
            "Sahara Meal Rescue Foundation"
    };

    private static final class FoodTemplate {
        final String title;
        final String description;
        final String category;
        final String foodType;
        final String unit;
        final int defaultQty;

        FoodTemplate(String title, String description, String category,
                     String foodType, String unit, int defaultQty) {
            this.title = title;
            this.description = description;
            this.category = category;
            this.foodType = foodType;
            this.unit = unit;
            this.defaultQty = defaultQty;
        }
    }

    private static final FoodTemplate[] FOOD_TEMPLATES = {
            new FoodTemplate("Gujarati Thali", "Fresh dal, kadhi, shaak, rotli, rice, and papad packed hygienically.", "Rice and meals", Constants.FOOD_TYPE_VEG, "Plates", 50),
            new FoodTemplate("Vegetable Pulao", "Aromatic spiced basmati pulao with seasonal vegetables and raita.", "Rice and meals", Constants.FOOD_TYPE_VEG, "Meals", 35),
            new FoodTemplate("Dal Rice", "Yellow toor dal tadka paired with steamed jeera rice.", "Rice and meals", Constants.FOOD_TYPE_VEG, "Plates", 40),
            new FoodTemplate("Roti Sabzi", "Soft whole-wheat rotis with fresh aloo gobi sabzi.", "Roti and chapati", Constants.FOOD_TYPE_VEG, "Packets", 30),
            new FoodTemplate("Idli", "Steamed fluffy rice idlis packed with sambar and coconut chutney.", "Snacks", Constants.FOOD_TYPE_VEG, "Pieces", 60),
            new FoodTemplate("Dosa", "Masala dosa batters & roasted crisp dosa boxes with chutney.", "Snacks", Constants.FOOD_TYPE_VEG, "Plates", 25),
            new FoodTemplate("Sandwiches", "Grilled vegetable cheese sandwiches individually wrapped.", "Bakery products", Constants.FOOD_TYPE_VEG, "Packets", 32),
            new FoodTemplate("Bread", "Same-day fresh whole-wheat sandwich loaves from morning bake.", "Bakery products", Constants.FOOD_TYPE_VEG, "Pieces", 24),
            new FoodTemplate("Biscuits", "Sealed assorted butter & digestive biscuit boxes.", "Bakery products", Constants.FOOD_TYPE_VEG, "Boxes", 18),
            new FoodTemplate("Fresh fruits", "Sorted ripe bananas, apples, and guavas in crates.", "Fruits", Constants.FOOD_TYPE_VEG, "Kilograms", 20),
            new FoodTemplate("Vegetable curry", "Mixed paneer and green peas masala curry in steel containers.", "Vegetables", Constants.FOOD_TYPE_VEG, "Kilograms", 15),
            new FoodTemplate("Khichdi", "Warm moong dal masala khichdi with ghee.", "Rice and meals", Constants.FOOD_TYPE_VEG, "Meals", 45),
            new FoodTemplate("Thepla", "Travel-friendly methi thepla packs prepared cleanly today.", "Roti and chapati", Constants.FOOD_TYPE_VEG, "Packets", 50),
            new FoodTemplate("Sweets", "Boxed dry-fruit barfi, mohanthal, and gulab jamun.", "Sweets", Constants.FOOD_TYPE_VEG, "Boxes", 16),
            new FoodTemplate("Packed lunch boxes", "Balanced sealed meal boxes from corporate event.", "Packed food", Constants.FOOD_TYPE_VEG, "Boxes", 40),
            new FoodTemplate("Fresh Paneer & Buttermilk Packs", "Chilled sealed dairy pouches and paneer cubes.", "Dairy products", Constants.FOOD_TYPE_VEG, "Grams", 2500),
            new FoodTemplate("Chicken Biryani Bowls", "Hygienically sealed aromatic biryani bowls from banquet kitchen.", "Rice and meals", Constants.FOOD_TYPE_NON_VEG, "Meals", 30),
            new FoodTemplate("Assorted Event Monsoon Snacks", "Surplus samosas, khaman, and dry fruit mixes.", "Other food", Constants.FOOD_TYPE_VEG, "Plates", 28)
    };

    private static final String[] REVIEW_CATEGORIES = {
            "Food quality", "Food quantity accuracy", "Timely pickup",
            "Communication", "Reliability", "Overall experience"
    };

    private DemoDatasetBuilder() {
    }

    public static DemoDataset buildBaseDataset(long nowMs) {
        return buildDataset(BASE_BATCH_ID, 0, nowMs);
    }

    public static DemoDataset buildExtraBatch(int batchSequence, long nowMs) {
        return buildDataset("demo_extra_" + batchSequence, batchSequence, nowMs);
    }

    private static DemoDataset buildDataset(String batchId, int seq, long nowMs) {
        DemoDataset ds = new DemoDataset(batchId);
        String p = seq == 0 ? "demo_" : ("demo_b" + seq + "_");

        boolean isBase = (seq == 0);
        int indCount = isBase ? 30 : 8;
        int bizCount = isBase ? 30 : 8;
        int ngoCount = isBase ? 25 : 7;
        int recCount = isBase ? 30 : 8;
        int adminCount = isBase ? 2 : 0;

        List<User> allDonors = new ArrayList<>();
        List<User> individualDonors = new ArrayList<>();
        List<User> businessDonors = new ArrayList<>();
        List<User> eligibleCollectors = new ArrayList<>();
        List<User> allNgos = new ArrayList<>();
        List<User> allReceivers = new ArrayList<>();
        List<User> admins = new ArrayList<>();

        // 1. Individual Donors (30 in base)
        for (int i = 0; i < indCount; i++) {
            AhmedabadLocations.Area area = pickArea(i);
            String uid = p + "ind_" + fmt3(i + 1);
            String email = (isBase && i == 0) ? "demo.donor@foodconnect.in" : (uid + "@demo.foodconnect.in");
            String name = FIRST_NAMES[(i + seq * 3) % FIRST_NAMES.length]
                    + " " + LAST_NAMES[(i * 2) % LAST_NAMES.length];
            boolean suspended = (i == indCount - 1);
            boolean verified = (i < indCount / 2) && !suspended;
            boolean isEmptyUserEdge = (i == indCount - 2);
            Timestamp created = tsDaysAgo(nowMs, (i * 3) % 60);

            User u = createBaseUser(uid, name, email,
                    indianPhone(9800000000L + seq * 10000L + i), Constants.ROLE_DONOR,
                    true, suspended, created, area, batchId);
            u.setDonorType(Constants.DONOR_TYPE_INDIVIDUAL);
            if (isEmptyUserEdge) {
                u.setDescription("");
                u.setPhotoUrl("");
                u.setAddress("");
            } else {
                u.setDescription(verified
                        ? "Active Ahmedabad community donor sharing surplus family & event meals."
                        : "Home cook sharing occasional surplus meals.");
                u.setPhotoUrl(i % 4 == 0 ? "" : "https://ui-avatars.com/api/?name=" + name.replace(" ", "+") + "&background=2E7D32&color=fff");
            }
            if (verified) {
                u.setVerificationStatus(Constants.VERIFICATION_APPROVED);
                u.setVerificationBadge(Constants.BADGE_VERIFIED_INDIVIDUAL);
            } else if (i % 5 == 0) {
                u.setVerificationStatus(Constants.VERIFICATION_PENDING);
            } else if (i % 7 == 0) {
                u.setVerificationStatus(Constants.VERIFICATION_REJECTED);
            }
            u.setFeatured(i == 0 || i == 1);
            ds.users.add(u);
            individualDonors.add(u);
            allDonors.add(u);
        }

        // 2. Business Donors (30 in base across all 10 business types)
        for (int i = 0; i < bizCount; i++) {
            AhmedabadLocations.Area area = pickArea(i + 2);
            String uid = p + "biz_" + fmt3(i + 1);
            String owner = FIRST_NAMES[(i + 7) % FIRST_NAMES.length]
                    + " " + LAST_NAMES[(i + 4) % LAST_NAMES.length];
            String bizType = Constants.BUSINESS_TYPES[i % Constants.BUSINESS_TYPES.length];
            String bizName = (isBase && i < BUSINESS_NAMES.length)
                    ? BUSINESS_NAMES[i]
                    : (BUSINESS_NAMES[i % BUSINESS_NAMES.length] + " Branch " + seq);
            if (i == 27) {
                bizName = "Ahmedabad Heritage Grand Hospitality & Culinary Surplus Kitchen Collective";
            }
            boolean suspended = (i == bizCount - 1);
            boolean verified = (i < 18) && !suspended;
            Timestamp created = tsDaysAgo(nowMs, (i * 4) % 90);
            String bizEmail = (isBase && i == 0) ? "demo.business@foodconnect.in" : (uid + "@demo.foodconnect.in");

            User u = createBaseUser(uid, owner, bizEmail,
                    indianPhone(9810000000L + seq * 10000L + i), Constants.ROLE_DONOR,
                    true, suspended, created, area, batchId);
            u.setDonorType(Constants.DONOR_TYPE_BUSINESS);
            u.setBusinessName(bizName);
            u.setBusinessType(bizType);
            u.setBusinessAddress(area.fullAddressPrefix);
            u.setBusinessDescription("Established " + bizType + " in " + area.areaName
                    + ", Ahmedabad dedicated to rescuing end-of-day hygienic surplus food.");
            u.setOpeningHours("08:00 AM - 11:00 PM");
            u.setBusinessLogoUrl(i % 5 == 0 ? "" : "https://ui-avatars.com/api/?name=" + bizName.replace(" ", "+") + "&background=1B5E20&color=fff");
            u.setPhotoUrl(u.getBusinessLogoUrl());
            if (verified) {
                u.setVerificationStatus(Constants.VERIFICATION_APPROVED);
                u.setVerificationBadge(VerificationRepository.resolveSuggestedBadge(u));
            } else if (i < 24) {
                u.setVerificationStatus(Constants.VERIFICATION_PENDING);
            } else {
                u.setVerificationStatus(Constants.VERIFICATION_REJECTED);
            }
            u.setFeatured(i < 5);
            ds.users.add(u);
            businessDonors.add(u);
            allDonors.add(u);
        }

        // 3. NGOs (25 in base: Verified/Approved, Pending, Rejected, Unverified)
        for (int i = 0; i < ngoCount; i++) {
            AhmedabadLocations.Area area = pickArea(i + 5);
            String uid = p + "ngo_" + fmt3(i + 1);
            String contact = FIRST_NAMES[(i + 11) % FIRST_NAMES.length]
                    + " " + LAST_NAMES[(i + 2) % LAST_NAMES.length];
            String ngoOrg = (isBase && i < NGO_NAMES.length)
                    ? NGO_NAMES[i]
                    : (NGO_NAMES[i % NGO_NAMES.length] + " Unit " + seq);
            boolean approved = (i < (isBase ? 15 : 5));
            boolean rejected = !approved && (i < (isBase ? 19 : 6));
            boolean suspended = (i == ngoCount - 1);
            Timestamp created = tsDaysAgo(nowMs, (i * 5) % 100);
            String ngoEmail = (isBase && i == 0)
                    ? "demo.ngo@foodconnect.in"
                    : ((isBase && i == 19) ? "demo.ngo.pending@foodconnect.in" : (uid + "@demo.foodconnect.in"));

            User u = createBaseUser(uid, ngoOrg, ngoEmail,
                    indianPhone(9820000000L + seq * 10000L + i), Constants.ROLE_NGO,
                    approved, suspended, created, area, batchId);
            u.setNgoRejected(rejected);
            u.setRegNo("DEMO-NGO-GJ-" + (202400 + seq * 100 + i));
            u.setCertificateUrl("https://via.placeholder.com/400x250.png?text=DEMO+NGO+CERT");
            u.setServiceArea(area.areaName + " & Nearby 10 km");
            u.setDescription("Contact Person: " + contact + ". Serving community shelters and daily-wage families across " + area.areaName + ".");
            if (approved) {
                u.setVerificationStatus(Constants.VERIFICATION_APPROVED);
                u.setVerificationBadge(Constants.BADGE_VERIFIED_NGO);
                if (!suspended) {
                    eligibleCollectors.add(u);
                }
            } else if (rejected) {
                u.setRejectionReason("DEMO: Certificate registration number mismatch.");
                u.setVerificationStatus(Constants.VERIFICATION_REJECTED);
            } else {
                u.setVerificationStatus(Constants.VERIFICATION_PENDING);
            }
            ds.users.add(u);
            allNgos.add(u);
        }

        // 4. Individual Receivers (30 in base)
        for (int i = 0; i < recCount; i++) {
            AhmedabadLocations.Area area = pickArea(i + 7);
            String uid = p + "rec_" + fmt3(i + 1);
            String name = FIRST_NAMES[(i + 15) % FIRST_NAMES.length]
                    + " " + LAST_NAMES[(i + 6) % LAST_NAMES.length];
            boolean suspended = (i == recCount - 1);
            boolean emptyEdge = (i == recCount - 2);
            Timestamp created = tsDaysAgo(nowMs, (i * 2) % 45);
            String recEmail = (isBase && i == 0) ? "demo.receiver@foodconnect.in" : (uid + "@demo.foodconnect.in");

            User u = createBaseUser(uid, name, recEmail,
                    indianPhone(9830000000L + seq * 10000L + i), Constants.ROLE_RECEIVER,
                    true, suspended, created, area, batchId);
            u.setDescription(emptyEdge ? "" : "Community receiver coordinating meals in " + area.areaName + ".");
            ds.users.add(u);
            allReceivers.add(u);
            if (!suspended && !emptyEdge) {
                eligibleCollectors.add(u);
            }
        }

        // 5. Demo Admin Metadata Records (2 in base)
        for (int i = 0; i < adminCount; i++) {
            AhmedabadLocations.Area area = pickArea(i);
            String uid = p + "admin_" + fmt3(i + 1);
            String adminEmail = isBase ? ("demo.admin" + (i + 1) + "@foodconnect.in") : (uid + "@demo.foodconnect.in");
            User admin = createBaseUser(uid, "Demo Moderator " + (i + 1),
                    adminEmail,
                    indianPhone(9890000000L + i), Constants.ROLE_ADMIN,
                    true, false, tsDaysAgo(nowMs, 90), area, batchId);
            admin.setVerificationBadge(Constants.BADGE_TRUSTED_PARTNER);
            admin.setVerificationStatus(Constants.VERIFICATION_APPROVED);
            ds.users.add(admin);
            admins.add(admin);
        }

        String primaryAdminId = admins.isEmpty() ? "admin_demo" : admins.get(0).getUid();

        // Filter active non-suspended donors (leave the last donor as zero-donation edge case)
        List<User> activeDonors = new ArrayList<>();
        for (int i = 0; i < allDonors.size() - 2; i++) {
            User d = allDonors.get(i);
            if (!d.isBlocked()) {
                activeDonors.add(d);
            }
        }

        // 6. Donations (220 in base, 60 in extra batches)
        int donationCount = isBase ? 220 : 60;
        int partialCount = isBase ? 48 : 14;
        List<FoodRequest> completedRequestsForReviews = new ArrayList<>();

        for (int i = 0; i < donationCount; i++) {
            User donor;
            if (isBase && i == 0) {
                donor = individualDonors.get(0);
            } else if (isBase && (i >= 1 && i <= 4)) {
                donor = businessDonors.get(0);
            } else if (isBase && i == 5) {
                donor = individualDonors.get(0);
            } else if (isBase && i == 6) {
                donor = businessDonors.get(1);
            } else if (isBase && i == 7) {
                donor = businessDonors.get(2);
            } else if (isBase && i == 8) {
                donor = individualDonors.get(0);
            } else {
                donor = activeDonors.get(i % activeDonors.size());
            }
            boolean isOuterRadius = isBase && (i >= donationCount - 6);
            AhmedabadLocations.Area area = isOuterRadius
                    ? AhmedabadLocations.OUTER_GUJARAT_AREAS.get(i % AhmedabadLocations.OUTER_GUJARAT_AREAS.size())
                    : pickArea(i);

            FoodTemplate tpl = FOOD_TEMPLATES[i % FOOD_TEMPLATES.length];
            String donationId = p + "don_" + fmt4(i + 1);

            Donation d = new Donation();
            d.setId(donationId);
            d.setDemo(true);
            d.setDemoBatchId(batchId);
            d.setDonorId(donor.getUid());
            d.setDonorDisplayName(donor.getDisplayIdentity());
            d.setDonorType(donor.getDonorType());
            d.setDonorVerifiedBadge(donor.getVerificationBadge() != null ? donor.getVerificationBadge() : "");
            d.setDonorAverageRating(donor.getAverageRating());
            d.setCity(area.city);
            d.setAddress(area.fullAddressPrefix);
            d.setLatitude(area.lat + ((i % 5) - 2) * 0.0012);
            d.setLongitude(area.lng + ((i % 7) - 3) * 0.0012);
            d.setContactPhone(donor.getPhone());

            // Edge cases & normal titles/descriptions
            if (i == 1) {
                d.setTitle("Assorted Authentic Kathiyawadi & Gujarati Festive Thali Surplus Buffet Packs for Shelter Homes");
            } else {
                d.setTitle(tpl.title + " (" + area.areaName + ")");
            }
            d.setDescription(i % 13 == 0 ? "" : tpl.description);
            d.setPickupInstructions(i % 11 == 0 ? "" : "Call on arrival at main gate near " + area.areaName + ".");
            d.setFoodType(tpl.foodType);
            d.setFoodCategory(tpl.category);
            d.setUnit(tpl.unit);
            d.setImageUrl(""); // Keeps Firestore docs lightweight & tests default placeholder cleanly

            int totalQty = tpl.defaultQty + (i % 4) * 5;
            if (i == 0) {
                // Exact Gujarati Thali 50-plate showcase from specification Part 4
                d.setTitle("Gujarati Thali");
                d.setFoodCategory("Rice and meals");
                d.setUnit("Plates");
                totalQty = 50;
            } else if (isBase && i >= 1 && i <= 8) {
                d.setFoodCategory("Rice and meals");
                if (i == 1) {
                    d.setTitle("Royal Dal Makhani & Jeera Rice");
                    d.setUnit("Plates");
                    totalQty = 40;
                } else if (i == 2) {
                    d.setTitle("Steamed Vegetable Biryani Packs");
                    d.setUnit("Meals");
                    totalQty = 28;
                } else if (i == 3) {
                    d.setTitle("Fresh Paneer Khichdi Combo");
                    d.setUnit("Plates");
                    totalQty = 20;
                } else if (i == 4) {
                    d.setTitle("Evening Kathiyawadi Thali Handover");
                    d.setUnit("Plates");
                    totalQty = 20;
                } else if (i == 5) {
                    d.setTitle("Fresh Homemade Rotis & Dal Meal");
                    d.setUnit("Plates");
                    totalQty = 30;
                } else if (i == 6) {
                    d.setTitle("Banquet Veg Pulao & Raita");
                    d.setUnit("Plates");
                    totalQty = 20;
                } else if (i == 7) {
                    d.setTitle("Heritage Thali Banquet Surplus");
                    d.setUnit("Plates");
                    totalQty = 35;
                } else {
                    d.setTitle("Sabarmati Lunch Box Packs");
                    d.setUnit("Boxes");
                    totalQty = 24;
                }
            } else if (i == 10) {
                totalQty = 1; // min valid quantity edge case
            } else if (i == 11) {
                totalQty = 500; // high quantity banquet edge case
            }

            d.setQuantity(totalQty);
            d.setTotalQuantity(totalQty);
            d.setReservedQuantity(0);
            d.setAvailableQuantity(totalQty);
            d.setCompletedQuantity(0);
            d.setAcceptedBy("");

            // Control expiry timestamps (past, urgent 30m/1h, 3h, tomorrow, multi-day)
            long createdAgoDays = (i % 35);
            long createdMs = nowMs - TimeUnit.DAYS.toMillis(createdAgoDays) - TimeUnit.HOURS.toMillis(i % 6);
            long packedMs = createdMs;
            long expiryMs;
            String targetScenarioStatus = resolveScenarioStatus(i, partialCount, isBase);

            if (Constants.STATUS_EXPIRED.equals(targetScenarioStatus)) {
                // Half expired yesterday, half expired earlier today
                expiryMs = nowMs - (i % 2 == 0 ? TimeUnit.HOURS.toMillis(26) : TimeUnit.HOURS.toMillis(2));
                createdMs = expiryMs - TimeUnit.HOURS.toMillis(8);
                packedMs = createdMs;
            } else if (Constants.STATUS_COMPLETED.equals(targetScenarioStatus)
                    || Constants.STATUS_CANCELLED.equals(targetScenarioStatus)) {
                // Historical dates spread across this month (0..25 days) + earlier month (32..55 days)
                int daysAgo = (i % 2 == 0) ? (i % 24) : (32 + (i % 20));
                createdMs = nowMs - TimeUnit.DAYS.toMillis(daysAgo) - TimeUnit.HOURS.toMillis(5);
                packedMs = createdMs;
                expiryMs = createdMs + TimeUnit.HOURS.toMillis(10);
            } else {
                // Active future windows covering all 4 active tiers: 1h Critical, 5h Urgent, 18h Expiring Soon, 30h & 3d Normal
                int mod = i % 5;
                if (mod == 0) {
                    expiryMs = nowMs + TimeUnit.HOURS.toMillis(1);
                } else if (mod == 1) {
                    expiryMs = nowMs + TimeUnit.HOURS.toMillis(5);
                } else if (mod == 2) {
                    expiryMs = nowMs + TimeUnit.HOURS.toMillis(18);
                } else if (mod == 3) {
                    expiryMs = nowMs + TimeUnit.HOURS.toMillis(30);
                } else {
                    expiryMs = nowMs + TimeUnit.DAYS.toMillis(3);
                }
                createdMs = nowMs - TimeUnit.HOURS.toMillis((i % 10) + 1);
                packedMs = createdMs;
            }

            d.setCreatedAt(tsFromMs(createdMs));
            d.setPackedTime(tsFromMs(packedMs));
            d.setExpiryTime(tsFromMs(expiryMs));
            d.setUpdatedAt(tsFromMs(Math.max(createdMs, nowMs - TimeUnit.MINUTES.toMillis(15))));
            long remMs = expiryMs - nowMs;
            boolean explicitUrgent = (!Constants.STATUS_EXPIRED.equals(targetScenarioStatus) && (i % 10 == 1));
            d.setUrgent(explicitUrgent);
            d.setCriticalAlertSent(remMs > 0 && remMs < TimeUnit.HOURS.toMillis(3));
            d.setUrgentAlertSent(explicitUrgent || (remMs > 0 && remMs <= TimeUnit.HOURS.toMillis(12)));
            d.setExpiringSoonAlertSent(remMs > 0 && remMs <= TimeUnit.HOURS.toMillis(24));
            d.setExpiredAlertSent(Constants.STATUS_EXPIRED.equals(targetScenarioStatus));
            d.setStatus(targetScenarioStatus);

            // Attach requests cleanly preserving exact reserved + available invariants
            attachRequestsForDonation(ds, d, eligibleCollectors, allNgos, allReceivers,
                    targetScenarioStatus, i, isBase, p, batchId, createdMs, nowMs, completedRequestsForReviews);

            ds.donations.add(d);
        }

        // 7. Create Reviews strictly for Completed FoodRequests (bidirectional)
        int reviewSeq = 0;
        for (int i = 0; i < completedRequestsForReviews.size(); i++) {
            FoodRequest req = completedRequestsForReviews.get(i);
            // Requester reviews Donor
            if (reviewSeq < (isBase ? 185 : 50)) {
                float rating = pickDemoRating(i);
                String cat = REVIEW_CATEGORIES[i % REVIEW_CATEGORIES.length];
                String comment = (i % 7 == 0) ? "" : buildReviewComment(cat, rating, true, i);
                Review r1 = createReview(req, req.getRequesterId(), req.getRequesterName(),
                        req.getRequesterRole(), req.getDonorId(), req.getDonorName(),
                        rating, cat, comment, batchId);
                ds.reviews.add(r1);
                req.setRequesterRated(true);
                reviewSeq++;
            }
            // Donor reviews Collector on 90% of completed requests
            if (i % 10 != 0 && reviewSeq < (isBase ? 200 : 60)) {
                float rating = pickDemoRating(i + 2);
                String cat = REVIEW_CATEGORIES[(i + 2) % REVIEW_CATEGORIES.length];
                String comment = (i % 9 == 0) ? "" : buildReviewComment(cat, rating, false, i);
                Review r2 = createReview(req, req.getDonorId(), req.getDonorName(),
                        Constants.ROLE_DONOR, req.getRequesterId(), req.getRequesterName(),
                        rating, cat, comment, batchId);
                ds.reviews.add(r2);
                req.setDonorRated(true);
                reviewSeq++;
            }
        }

        // 8. Recompute exact user metrics from donations & reviews so stats match live data 100%
        recomputeUserMetricsFromGeneratedData(ds.users, ds.donations, ds.reviews);

        // Refresh denormalized donor rating on donations after ratings were aggregated
        Map<String, User> userById = new HashMap<>();
        for (User u : ds.users) {
            userById.put(u.getUid(), u);
        }
        for (Donation d : ds.donations) {
            User donor = userById.get(d.getDonorId());
            if (donor != null) {
                d.setDonorAverageRating(donor.getAverageRating());
            }
        }

        // 9. Verification Requests (45 in base, 15 in extra)
        buildVerificationRequests(ds, individualDonors, businessDonors, allNgos, primaryAdminId, p, batchId, nowMs, isBase);

        // 10. Notifications (560+ in base, 180+ in extra across all 4 roles & event types)
        buildNotifications(ds, allDonors, allNgos, allReceivers, admins, p, batchId, nowMs, isBase);

        // 11. Reports & Broadcasts
        buildReportsAndBroadcasts(ds, allDonors, eligibleCollectors, admins, p, batchId, nowMs, isBase);

        return ds;
    }

    private static String resolveScenarioStatus(int index, int partialCount, boolean isBase) {
        if (isBase) {
            switch (index) {
                case 0:
                case 2:
                    return Constants.STATUS_PARTIALLY_RESERVED;
                case 1:
                case 3:
                case 7:
                case 8:
                    return Constants.STATUS_COMPLETED;
                case 4:
                    return Constants.STATUS_HANDED_OVER;
                case 5:
                    return Constants.STATUS_REQUEST_RECEIVED;
                case 6:
                    return Constants.STATUS_FULLY_RESERVED;
                default:
                    break;
            }
        }
        if (index < partialCount) {
            // Dedicated partial-quantity records covering partially reserved, fully reserved, pickup scheduled
            int sub = index % 4;
            if (sub == 0 || sub == 1) return Constants.STATUS_PARTIALLY_RESERVED;
            if (sub == 2) return Constants.STATUS_FULLY_RESERVED;
            return Constants.STATUS_PICKUP_SCHEDULED;
        }
        // Distribute remaining records across all statuses evenly
        int rem = (index - partialCount) % 10;
        switch (rem) {
            case 0: return Constants.STATUS_AVAILABLE;
            case 1: return Constants.STATUS_REQUEST_RECEIVED;
            case 2: return Constants.STATUS_PARTIALLY_RESERVED;
            case 3: return Constants.STATUS_FULLY_RESERVED;
            case 4: return Constants.STATUS_ACCEPTED;
            case 5: return Constants.STATUS_PICKUP_SCHEDULED;
            case 6: return Constants.STATUS_PICKED_UP;
            case 7:
            case 8: return Constants.STATUS_COMPLETED;
            case 9: return (index % 3 == 0) ? Constants.STATUS_CANCELLED : Constants.STATUS_EXPIRED;
            default: return Constants.STATUS_AVAILABLE;
        }
    }

    private static void attachRequestsForDonation(DemoDataset ds,
                                                  Donation d,
                                                  List<User> collectors,
                                                  List<User> ngos,
                                                  List<User> receivers,
                                                  String scenarioStatus,
                                                  int index,
                                                  boolean isBase,
                                                  String prefix,
                                                  String batchId,
                                                  long createdMs,
                                                  long nowMs,
                                                  List<FoodRequest> completedOut) {
        if (collectors.isEmpty()) return;

        int total = d.getTotalQuantity();
        if (isBase && index >= 0 && index <= 8) {
            User ngoA = ngos.get(0); // demo_ngo_001
            User ngoB = ngos.get(Math.min(1, ngos.size() - 1));
            User recA = receivers.get(0); // demo_rec_001
            User recB = receivers.get(Math.min(1, receivers.size() - 1));
            User ngoC = ngos.get(Math.min(2, ngos.size() - 1));

            if (index == 0) {
                addRequest(ds, d, ngoA, 15, Constants.REQ_STATUS_ACCEPTED,
                        "Accepted for evening shelter meal distribution.", prefix, batchId, createdMs + 100000L, completedOut);
                addRequest(ds, d, ngoB, 10, Constants.REQ_STATUS_ACCEPTED,
                        "Confirmed pickup of 10 Gujarati thalis.", prefix, batchId, createdMs + 200000L, completedOut);
                addRequest(ds, d, recA, 5, Constants.REQ_STATUS_ACCEPTED,
                        "Confirmed for family support center.", prefix, batchId, createdMs + 300000L, completedOut);
                addRequest(ds, d, ngoC, 20, Constants.REQ_STATUS_PENDING,
                        "Can collect all remaining 20 plates before expiry.", prefix, batchId, createdMs + 400000L, completedOut);
                d.setAcceptedBy(ngoA.getUid());
            } else if (index == 1) {
                addRequest(ds, d, ngoA, 20, Constants.REQ_STATUS_COMPLETED,
                        "Collected 20 plates from Royal Gujarati Thali House.", prefix, batchId, createdMs + 120000L, completedOut);
                addRequest(ds, d, recA, 10, Constants.REQ_STATUS_COMPLETED,
                        "Collected 10 plates for neighborhood seniors.", prefix, batchId, createdMs + 180000L, completedOut);
                addRequest(ds, d, recB, 10, Constants.REQ_STATUS_COMPLETED,
                        "Final 10 plates distributed smoothly.", prefix, batchId, createdMs + 240000L, completedOut);
                d.setAcceptedBy(ngoA.getUid());
            } else if (index == 2) {
                // Partial receipt variance: accepted 10 -> received 8 (leaves 2 unused)
                addRequest(ds, d, ngoA, 10, 8, Constants.REQ_STATUS_COMPLETED,
                        "Accepted 10 meals, confirmed 8 meals received on site.", prefix, batchId, createdMs + 120000L, completedOut);
                addRequest(ds, d, recA, 18, 18, Constants.REQ_STATUS_COMPLETED,
                        "Confirmed all 18 meals received.", prefix, batchId, createdMs + 180000L, completedOut);
                d.setAcceptedBy(ngoA.getUid());
            } else if (index == 3) {
                addRequest(ds, d, ngoA, 20, Constants.REQ_STATUS_COMPLETED,
                        "All 20 plates delivered to night shelter.", prefix, batchId, createdMs + 120000L, completedOut);
                d.setAcceptedBy(ngoA.getUid());
            } else if (index == 4) {
                addRequest(ds, d, ngoA, 12, Constants.REQ_STATUS_AWAITING_CONFIRMATION,
                        "Donor handed over 12 plates — ready for NGO receipt confirmation.", prefix, batchId, createdMs + 120000L, completedOut);
                addRequest(ds, d, recA, 8, Constants.REQ_STATUS_AWAITING_CONFIRMATION,
                        "Donor handed over 8 plates — ready for receiver confirmation.", prefix, batchId, createdMs + 180000L, completedOut);
                d.setAcceptedBy(ngoA.getUid());
            } else if (index == 5) {
                addRequest(ds, d, ngoA, 10, Constants.REQ_STATUS_PENDING,
                        "Requesting 10 plates for hostel kitchen.", prefix, batchId, createdMs + 60000L, completedOut);
                addRequest(ds, d, recA, 2, Constants.REQ_STATUS_PENDING,
                        "Requesting 2 plates for family dinner.", prefix, batchId, createdMs + 120000L, completedOut);
            } else if (index == 6) {
                addRequest(ds, d, ngoB, 20, Constants.REQ_STATUS_ACCEPTED,
                        "Full 20 plates allocated to NGO.", prefix, batchId, createdMs + 90000L, completedOut);
                addRequest(ds, d, recA, 5, Constants.REQ_STATUS_UNAVAILABLE,
                        "Competing request after full reservation.", prefix, batchId, createdMs + 120000L, completedOut);
                d.setAcceptedBy(ngoB.getUid());
            } else if (index == 7) {
                addRequest(ds, d, ngoA, 20, Constants.REQ_STATUS_COMPLETED,
                        "Collected 20 plates from Annapurna Heritage Hotel.", prefix, batchId, createdMs + 120000L, completedOut);
                addRequest(ds, d, recA, 15, Constants.REQ_STATUS_COMPLETED,
                        "Collected 15 plates cleanly.", prefix, batchId, createdMs + 180000L, completedOut);
                d.setAcceptedBy(ngoA.getUid());
            } else {
                addRequest(ds, d, ngoA, 14, Constants.REQ_STATUS_COMPLETED,
                        "Collected 14 boxes from Sabarmati Courtyard Cafe.", prefix, batchId, createdMs + 120000L, completedOut);
                addRequest(ds, d, recA, 10, Constants.REQ_STATUS_COMPLETED,
                        "Collected 10 boxes cleanly.", prefix, batchId, createdMs + 180000L, completedOut);
                d.setAcceptedBy(ngoA.getUid());
            }
            finalizeDonationQuantities(d);
            d.setStatus(scenarioStatus);
            return;
        }

        if (Constants.STATUS_AVAILABLE.equals(scenarioStatus)) {
            // Mix of zero requests, rejected-only, and cancelled-only available donations
            if (index % 2 == 0) {
                User rec = receivers.get(index % receivers.size());
                int q = Math.max(1, Math.min(total, 3));
                String st = ((index / 2) % 2 == 0) ? Constants.REQ_STATUS_REJECTED : Constants.REQ_STATUS_CANCELLED;
                addRequest(ds, d, rec, q, st, "Test request closed without reserving stock.", prefix, batchId, createdMs + 60000L, completedOut);
            }
        } else if (Constants.STATUS_REQUEST_RECEIVED.equals(scenarioStatus)) {
            User c1 = collectors.get(index % collectors.size());
            User c2 = collectors.get((index + 3) % collectors.size());
            int q1 = Math.max(1, Math.min(total, Math.max(1, total / 3)));
            addRequest(ds, d, c1, q1, Constants.REQ_STATUS_PENDING,
                    "Requesting partial portion for evening distribution.", prefix, batchId, createdMs + 60000L, completedOut);
            if (!c1.getUid().equals(c2.getUid()) && total >= 4) {
                addRequest(ds, d, c2, Math.max(1, total / 4), Constants.REQ_STATUS_PENDING,
                        "Available to collect within 45 minutes.", prefix, batchId, createdMs + 120000L, completedOut);
            }
        } else if (Constants.STATUS_PARTIALLY_RESERVED.equals(scenarioStatus)) {
            int portion1 = Math.max(1, total / 3);
            int portion2 = Math.max(1, total / 4);
            if (portion1 + portion2 >= total) {
                portion1 = Math.max(1, total - 1);
                portion2 = 0;
            }
            User c1 = ngos.get(index % Math.min(14, ngos.size()));
            User c2 = receivers.get(index % receivers.size());
            User c3 = collectors.get((index + 5) % collectors.size());

            addRequest(ds, d, c1, portion1, Constants.REQ_STATUS_ACCEPTED,
                    "Approved partial allocation for NGO van.", prefix, batchId, createdMs + 90000L, completedOut);
            d.setAcceptedBy(c1.getUid());

            if (portion2 > 0 && (portion1 + portion2) < total) {
                String st2 = (index % 2 == 0) ? Constants.REQ_STATUS_PICKUP_SCHEDULED : Constants.REQ_STATUS_ACCEPTED;
                addRequest(ds, d, c2, portion2, st2,
                        "Receiver partial slot confirmed.", prefix, batchId, createdMs + 150000L, completedOut);
            }
            int remaining = total - d.getReservedQuantity();
            if (remaining > 0) {
                addRequest(ds, d, c3, Math.max(1, remaining), Constants.REQ_STATUS_PENDING,
                        "Requesting remaining available quantity.", prefix, batchId, createdMs + 210000L, completedOut);
            }
            if (index % 4 == 0) {
                User c4 = collectors.get((index + 7) % collectors.size());
                addRequest(ds, d, c4, Math.max(1, total / 5), Constants.REQ_STATUS_REJECTED,
                        "Rejected overlapping slot.", prefix, batchId, createdMs + 250000L, completedOut);
            }
        } else if (Constants.STATUS_FULLY_RESERVED.equals(scenarioStatus)
                || Constants.STATUS_ACCEPTED.equals(scenarioStatus)) {
            User c1 = collectors.get(index % collectors.size());
            if (total >= 10 && Constants.STATUS_FULLY_RESERVED.equals(scenarioStatus)) {
                int half = total / 2;
                int otherHalf = total - half;
                User c2 = collectors.get((index + 2) % collectors.size());
                addRequest(ds, d, c1, half, Constants.REQ_STATUS_ACCEPTED,
                        "First half allocated.", prefix, batchId, createdMs + 90000L, completedOut);
                addRequest(ds, d, c2, otherHalf, Constants.REQ_STATUS_ACCEPTED,
                        "Remaining half allocated.", prefix, batchId, createdMs + 150000L, completedOut);
                d.setAcceptedBy(c1.getUid());
            } else {
                addRequest(ds, d, c1, total, Constants.REQ_STATUS_ACCEPTED,
                        "Full quantity approved for single pickup.", prefix, batchId, createdMs + 90000L, completedOut);
                d.setAcceptedBy(c1.getUid());
            }
        } else if (Constants.STATUS_PICKUP_SCHEDULED.equals(scenarioStatus)) {
            User c1 = collectors.get(index % collectors.size());
            int q1 = (total >= 10 && index % 2 == 0) ? (total / 2) : total;
            FoodRequest req = addRequest(ds, d, c1, q1, Constants.REQ_STATUS_PICKUP_SCHEDULED,
                    "Scheduled volunteer pickup.", prefix, batchId, createdMs + 90000L, completedOut);
            req.setPickupDateTime(tsFromMs(nowMs + TimeUnit.MINUTES.toMillis(45)));
            req.setPickupSlotText("Today, pickup within 45 mins");
            d.setAcceptedBy(c1.getUid());
        } else if (Constants.STATUS_PICKED_UP.equals(scenarioStatus)) {
            User c1 = collectors.get(index % collectors.size());
            addRequest(ds, d, c1, total, Constants.REQ_STATUS_PICKED_UP,
                    "Collected and en route to beneficiaries.", prefix, batchId, createdMs + 90000L, completedOut);
            d.setAcceptedBy(c1.getUid());
        } else if (Constants.STATUS_COMPLETED.equals(scenarioStatus)) {
            if (total >= 12) {
                int part1 = total / 3;
                int part2 = total / 3;
                int part3 = total - part1 - part2;
                User c1 = ngos.get(index % Math.min(14, ngos.size()));
                User c2 = receivers.get(index % receivers.size());
                User c3 = collectors.get((index + 4) % collectors.size());
                addRequest(ds, d, c1, part1, Constants.REQ_STATUS_COMPLETED,
                        "Delivered cleanly to Ahmedabad shelter.", prefix, batchId, createdMs + 120000L, completedOut);
                addRequest(ds, d, c2, part2, Constants.REQ_STATUS_COMPLETED,
                        "Collected on time and distributed.", prefix, batchId, createdMs + 180000L, completedOut);
                if (!c3.getUid().equals(c1.getUid()) && !c3.getUid().equals(c2.getUid())) {
                    addRequest(ds, d, c3, part3, Constants.REQ_STATUS_COMPLETED,
                            "Third partial pickup completed smoothly.", prefix, batchId, createdMs + 240000L, completedOut);
                } else {
                    User cFallback = receivers.get((index + 1) % receivers.size());
                    addRequest(ds, d, cFallback, part3, Constants.REQ_STATUS_COMPLETED,
                            "Remaining portion collected smoothly.", prefix, batchId, createdMs + 240000L, completedOut);
                }
                d.setAcceptedBy(c1.getUid());
            } else if (total >= 4) {
                int part1 = total / 2;
                int part2 = total - part1;
                User c1 = ngos.get(index % Math.min(14, ngos.size()));
                User c2 = receivers.get(index % receivers.size());
                addRequest(ds, d, c1, part1, Constants.REQ_STATUS_COMPLETED,
                        "Delivered cleanly to Ahmedabad shelter.", prefix, batchId, createdMs + 120000L, completedOut);
                addRequest(ds, d, c2, part2, Constants.REQ_STATUS_COMPLETED,
                        "Collected on time and distributed.", prefix, batchId, createdMs + 180000L, completedOut);
                d.setAcceptedBy(c1.getUid());
            } else {
                User c1 = collectors.get(index % collectors.size());
                addRequest(ds, d, c1, total, Constants.REQ_STATUS_COMPLETED,
                        "Completed full distribution cleanly.", prefix, batchId, createdMs + 120000L, completedOut);
                d.setAcceptedBy(c1.getUid());
            }
        } else if (Constants.STATUS_CANCELLED.equals(scenarioStatus)) {
            User c1 = collectors.get(index % collectors.size());
            addRequest(ds, d, c1, Math.max(1, total / 2), Constants.REQ_STATUS_CANCELLED,
                    "Donation withdrawn by donor before pickup.", prefix, batchId, createdMs + 60000L, completedOut);
        } else if (Constants.STATUS_EXPIRED.equals(scenarioStatus)) {
            if (index % 2 == 0) {
                User c1 = collectors.get(index % collectors.size());
                addRequest(ds, d, c1, Math.max(1, total / 3), Constants.REQ_STATUS_PENDING,
                        "Request remained unfulfilled before food expired.", prefix, batchId, createdMs + 60000L, completedOut);
            }
        }

        finalizeDonationQuantities(d);
        // Preserve explicit lifecycle statuses when active partial or completed splits differ slightly
        if (!Constants.STATUS_EXPIRED.equals(scenarioStatus)
                && !Constants.STATUS_CANCELLED.equals(scenarioStatus)
                && !Constants.STATUS_PICKUP_SCHEDULED.equals(scenarioStatus)
                && !Constants.STATUS_PICKED_UP.equals(scenarioStatus)
                && !Constants.STATUS_ACCEPTED.equals(scenarioStatus)) {
            d.setStatus(scenarioStatus);
        }
    }

    private static FoodRequest addRequest(DemoDataset ds,
                                          Donation d,
                                          User requester,
                                          int qty,
                                          String reqStatus,
                                          String message,
                                          String prefix,
                                          String batchId,
                                          long createdMs,
                                          List<FoodRequest> completedOut) {
        return addRequest(ds, d, requester, qty, qty, reqStatus, message, prefix, batchId, createdMs, completedOut);
    }

    private static FoodRequest addRequest(DemoDataset ds,
                                          Donation d,
                                          User requester,
                                          int qty,
                                          int completedQty,
                                          String reqStatus,
                                          String message,
                                          String prefix,
                                          String batchId,
                                          long createdMs,
                                          List<FoodRequest> completedOut) {
        int nextNum = ds.foodRequests.size() + 1;
        String donorRoleLabel = Constants.formatRoleDisplay(Constants.ROLE_DONOR, d.getDonorType());
        FoodRequest req = new FoodRequest();
        req.setId(prefix + "req_" + fmt4(nextNum));
        req.setDemo(true);
        req.setDemoBatchId(batchId);
        req.setDonationId(d.getId());
        req.setDonationTitle(d.getTitle());
        req.setDonorId(d.getDonorId());
        req.setDonorName(d.getDonorDisplayName());
        req.setDonorRole(donorRoleLabel);
        req.setRequesterId(requester.getUid());
        req.setRequesterName(requester.getName());
        req.setRequesterRole(requester.getRole());
        req.setRequesterPhone(requester.getPhone());
        req.setRequestedQuantity(qty);
        req.setUnit(d.getUnit());
        req.setMessage(message);
        req.setPickupAddress(d.getAddress());
        req.setStatus(reqStatus);
        req.setCreatedAt(tsFromMs(createdMs));
        req.setUpdatedAt(tsFromMs(createdMs + 300000L));

        d.setRequestCount(d.getRequestCount() + 1);
        if (Constants.REQ_STATUS_PENDING.equals(reqStatus)) {
            d.setPendingRequestCount(d.getPendingRequestCount() + 1);
        } else if (Constants.REQ_STATUS_ACCEPTED.equals(reqStatus)
                || Constants.REQ_STATUS_PICKUP_SCHEDULED.equals(reqStatus)
                || Constants.REQ_STATUS_PICKED_UP.equals(reqStatus)
                || Constants.REQ_STATUS_HANDED_OVER.equals(reqStatus)
                || Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(reqStatus)
                || Constants.REQ_STATUS_COMPLETED.equals(reqStatus)) {
            Timestamp acceptedTs = tsFromMs(createdMs + 120000L);
            req.setDonorResponse("Approved for collection");
            req.setRespondedAt(acceptedTs);
            req.setAcceptedByUid(d.getDonorId());
            req.setAcceptedByName(d.getDonorDisplayName());
            req.setAcceptedByRole(donorRoleLabel);
            req.setAcceptedAt(acceptedTs);
            req.setAcceptedQuantity(qty);

            if (Constants.REQ_STATUS_HANDED_OVER.equals(reqStatus)
                    || Constants.REQ_STATUS_AWAITING_CONFIRMATION.equals(reqStatus)) {
                req.setDonorHandedOver(true);
                req.setHandedOverAt(tsFromMs(createdMs + 420000L));
            }
            int reserveAmount = Constants.REQ_STATUS_COMPLETED.equals(reqStatus) ? completedQty : qty;
            int newReserved = Math.min(d.getTotalQuantity(), d.getReservedQuantity() + reserveAmount);
            d.setReservedQuantity(newReserved);
            if (Constants.REQ_STATUS_COMPLETED.equals(reqStatus)) {
                req.setDonorHandedOver(true);
                req.setReceiverConfirmed(true);
                req.setHandedOverAt(tsFromMs(createdMs + 420000L));
                req.setCompletedQuantity(completedQty);
                req.setCompletedAt(tsFromMs(createdMs + 600000L));
                d.setCompletedQuantity(d.getCompletedQuantity() + completedQty);
                completedOut.add(req);
            }
        } else if (Constants.REQ_STATUS_UNAVAILABLE.equals(reqStatus)) {
            req.setDonorResponse("Requested food quantity was reserved by another requester.");
            req.setRespondedAt(tsFromMs(createdMs + 120000L));
        } else if (Constants.REQ_STATUS_REJECTED.equals(reqStatus)) {
            req.setDonorResponse("Requested slot could not be accommodated.");
            req.setRespondedAt(tsFromMs(createdMs + 120000L));
        }

        ds.foodRequests.add(req);
        return req;
    }

    private static void finalizeDonationQuantities(Donation d) {
        int available = Math.max(0, d.getTotalQuantity() - d.getReservedQuantity());
        d.setAvailableQuantity(available);
    }

    private static Review createReview(FoodRequest req,
                                       String reviewerId,
                                       String reviewerName,
                                       String reviewerRole,
                                       String targetUserId,
                                       String targetName,
                                       float rating,
                                       String category,
                                       String comment,
                                       String batchId) {
        Review r = new Review();
        r.setId(req.getId() + "_" + reviewerId);
        r.setDemo(true);
        r.setDemoBatchId(batchId);
        r.setDonationId(req.getDonationId());
        r.setRequestId(req.getId());
        r.setReviewerId(reviewerId);
        r.setReviewerName(reviewerName);
        r.setReviewerRole(reviewerRole);
        r.setTargetUserId(targetUserId);
        r.setTargetName(targetName);
        r.setRating(rating);
        r.setCategory(category);
        r.setComment(comment);
        r.setCreatedAt(req.getCompletedAt() != null ? req.getCompletedAt() : req.getUpdatedAt());
        return r;
    }

    private static void recomputeUserMetricsFromGeneratedData(List<User> users,
                                                              List<Donation> donations,
                                                              List<Review> reviews) {
        Map<String, Integer> totalDon = new HashMap<>();
        Map<String, Integer> compDon = new HashMap<>();
        Map<String, Integer> totalQty = new HashMap<>();
        for (Donation d : donations) {
            String uid = d.getDonorId();
            totalDon.put(uid, totalDon.getOrDefault(uid, 0) + 1);
            totalQty.put(uid, totalQty.getOrDefault(uid, 0) + d.getTotalQuantity());
            if (Constants.STATUS_COMPLETED.equals(d.getStatus())) {
                compDon.put(uid, compDon.getOrDefault(uid, 0) + 1);
            }
        }

        Map<String, Double> ratingSum = new HashMap<>();
        Map<String, Integer> ratingCount = new HashMap<>();
        for (Review r : reviews) {
            String uid = r.getTargetUserId();
            ratingSum.put(uid, ratingSum.getOrDefault(uid, 0.0) + r.getRating());
            ratingCount.put(uid, ratingCount.getOrDefault(uid, 0) + 1);
        }

        for (User u : users) {
            String uid = u.getUid();
            u.setTotalDonations(totalDon.getOrDefault(uid, 0));
            u.setCompletedDonations(compDon.getOrDefault(uid, 0));
            u.setTotalQuantityDonated(totalQty.getOrDefault(uid, 0));

            int cnt = ratingCount.getOrDefault(uid, 0);
            u.setTotalReviews(cnt);
            if (cnt > 0) {
                double avg = Math.round((ratingSum.get(uid) / cnt) * 10.0) / 10.0;
                u.setAverageRating(avg);
            } else {
                u.setAverageRating(0.0);
            }
        }
    }

    private static void buildVerificationRequests(DemoDataset ds,
                                                  List<User> individualDonors,
                                                  List<User> businessDonors,
                                                  List<User> ngos,
                                                  String adminId,
                                                  String prefix,
                                                  String batchId,
                                                  long nowMs,
                                                  boolean isBase) {
        List<User> pool = new ArrayList<>();
        pool.addAll(businessDonors);
        pool.addAll(individualDonors);
        pool.addAll(ngos);

        int count = Math.min(isBase ? 45 : 15, pool.size());
        for (int i = 0; i < count; i++) {
            User u = pool.get(i);
            VerificationRequest vr = new VerificationRequest();
            vr.setId(prefix + "verif_" + fmt3(i + 1));
            vr.setDemo(true);
            vr.setDemoBatchId(batchId);
            vr.setUserId(u.getUid());
            vr.setUserName(u.getName());
            vr.setUserRole(u.getRole());
            vr.setDonorType(u.getDonorType() != null ? u.getDonorType() : "");
            vr.setBusinessOrOrgName(u.getDisplayIdentity());
            vr.setRequestedBadge(VerificationRepository.resolveSuggestedBadge(u));
            vr.setRegNo(u.getRegNo() != null ? u.getRegNo() : ("DEMO-FSSAI-AHM-" + (1000 + i)));
            vr.setDocumentUrl("");
            vr.setNotes("DEMO Verification Submission for " + u.getDisplayIdentity());
            vr.setCreatedAt(tsDaysAgo(nowMs, (i % 20) + 1));

            int mod = i % 4;
            if (mod == 0) {
                vr.setStatus(Constants.VERIFICATION_APPROVED);
                vr.setReviewedBy(adminId);
                vr.setReviewedAt(tsDaysAgo(nowMs, i % 10));
                vr.setAdminComments("Demo records validated.");
            } else if (mod == 1) {
                vr.setStatus(Constants.VERIFICATION_PENDING);
                vr.setReviewedBy("");
            } else if (mod == 2) {
                vr.setStatus(Constants.VERIFICATION_REJECTED);
                vr.setReviewedBy(adminId);
                vr.setReviewedAt(tsDaysAgo(nowMs, i % 10));
                vr.setRejectionReason("DEMO: Supporting license clarity insufficient.");
                vr.setAdminComments("Please upload a clearer municipal registration copy.");
            } else {
                vr.setStatus(Constants.VERIFICATION_MORE_INFO);
                vr.setReviewedBy(adminId);
                vr.setReviewedAt(tsDaysAgo(nowMs, i % 8));
                vr.setAdminComments("Confirm Ahmedabad pickup address proof.");
            }
            ds.verificationRequests.add(vr);
        }
    }

    private static void buildNotifications(DemoDataset ds,
                                           List<User> donors,
                                           List<User> ngos,
                                           List<User> receivers,
                                           List<User> admins,
                                           String prefix,
                                           String batchId,
                                           long nowMs,
                                           boolean isBase) {
        String[] donorEvents = {
                "New Food Request Received", "Multiple Requests Received", "Request Accepted Confirmed",
                "Request Rejected Logged", "Request Cancelled by Collector", "Donation Partially Reserved",
                "Donation Fully Reserved", "Pickup Scheduled", "Food Picked Up",
                "Donation Completed", "Donation Expiring Soon", "Donation Expired",
                "New Review Received", "New Star Rating Received", "Verification Badge Approved",
                "Verification Update", "Admin Platform Announcement", "Food Safety Guideline Reminder"
        };
        String[] donorTypes = {
                Constants.NOTIF_TYPE_FOOD_REQUEST, Constants.NOTIF_TYPE_FOOD_REQUEST, Constants.NOTIF_TYPE_REQUEST_ACCEPTED,
                Constants.NOTIF_TYPE_REQUEST_REJECTED, Constants.NOTIF_TYPE_DONATION_STATUS, Constants.NOTIF_TYPE_DONATION_STATUS,
                Constants.NOTIF_TYPE_DONATION_STATUS, Constants.NOTIF_TYPE_DONATION_STATUS, Constants.NOTIF_TYPE_DONATION_STATUS,
                Constants.NOTIF_TYPE_DONATION_STATUS, Constants.NOTIF_TYPE_CRITICAL_EXPIRY, Constants.NOTIF_TYPE_FOOD_EXPIRED,
                Constants.NOTIF_TYPE_REVIEW_RECEIVED, Constants.NOTIF_TYPE_REVIEW_RECEIVED, Constants.NOTIF_TYPE_VERIFICATION_UPDATE,
                Constants.NOTIF_TYPE_VERIFICATION_UPDATE, Constants.NOTIF_TYPE_ADMIN_BROADCAST, Constants.NOTIF_TYPE_EXPIRY_SOON
        };

        String[] collectorEvents = {
                "New Food Available Nearby", "Request Submitted", "Request Accepted by Donor",
                "Request Rejected by Donor", "Critical Expiry Alert!", "Pickup Scheduled",
                "Food Picked Up Successfully", "Donation Completed", "Request Cancelled",
                "Food Already Expired", "Food Expiring Soon", "Admin Broadcast Alert",
                "Verification Approved", "New Urgent Food Available"
        };
        String[] collectorTypes = {
                Constants.NOTIF_TYPE_NEW_DONATION, Constants.NOTIF_TYPE_FOOD_REQUEST, Constants.NOTIF_TYPE_REQUEST_ACCEPTED,
                Constants.NOTIF_TYPE_REQUEST_REJECTED, Constants.NOTIF_TYPE_CRITICAL_EXPIRY, Constants.NOTIF_TYPE_DONATION_STATUS,
                Constants.NOTIF_TYPE_DONATION_STATUS, Constants.NOTIF_TYPE_DONATION_STATUS, Constants.NOTIF_TYPE_DONATION_STATUS,
                Constants.NOTIF_TYPE_FOOD_EXPIRED, Constants.NOTIF_TYPE_EXPIRY_SOON, Constants.NOTIF_TYPE_ADMIN_BROADCAST,
                Constants.NOTIF_TYPE_VERIFICATION_UPDATE, Constants.NOTIF_TYPE_URGENT_EXPIRY
        };

        String[] adminEvents = {
                "New User Registration", "New NGO Registration", "New Business Donor Joined",
                "Verification Request Received", "New Surplus Donation Posted", "Donation Flagged / Reported",
                "User Complaint Reported", "Suspicious Activity Alert", "New Review Submitted",
                "Donation Expired Unclaimed", "Account Suspended Audit", "System Announcement Dispatched"
        };

        String senderAdmin = admins.isEmpty() ? "system_demo" : admins.get(0).getUid();
        int totalTarget = isBase ? 560 : 180;
        int nCount = 0;

        // Leave last donor, last NGO, and last receiver with zero notifications to test empty state cleanly
        List<User> notifyDonors = donors.size() > 2 ? donors.subList(0, donors.size() - 1) : donors;
        List<User> notifyNgos = ngos.size() > 2 ? ngos.subList(0, ngos.size() - 1) : ngos;
        List<User> notifyRecs = receivers.size() > 2 ? receivers.subList(0, receivers.size() - 1) : receivers;

        while (nCount < totalTarget) {
            int i = nCount;
            Donation refDon = ds.donations.get(i % ds.donations.size());
            FoodRequest refReq = ds.foodRequests.isEmpty() ? null : ds.foodRequests.get(i % ds.foodRequests.size());
            boolean hasOptionalLinks = (i % 6 != 0);
            String donId = hasOptionalLinks ? refDon.getId() : "";
            String reqId = (hasOptionalLinks && refReq != null) ? refReq.getId() : "";

            User recipient;
            String title;
            String message;
            String type;
            String priority = (i % 4 == 0) ? Constants.NOTIF_PRIORITY_HIGH : Constants.NOTIF_PRIORITY_NORMAL;

            int bucket = i % 4;
            if (bucket == 0 && !notifyDonors.isEmpty()) {
                recipient = notifyDonors.get((i / 4) % notifyDonors.size());
                int ev = (i / 4) % donorEvents.length;
                title = donorEvents[ev];
                type = donorTypes[ev];
                message = "Donor update for \"" + refDon.getTitle() + "\" (" + refDon.getCity() + ").";
            } else if (bucket == 1 && !notifyNgos.isEmpty()) {
                recipient = notifyNgos.get((i / 4) % notifyNgos.size());
                int ev = (i / 4) % collectorEvents.length;
                title = collectorEvents[ev];
                type = collectorTypes[ev];
                message = "NGO alert regarding \"" + refDon.getTitle() + "\" from " + refDon.getDonorDisplayName() + ".";
            } else if (bucket == 2 && !notifyRecs.isEmpty()) {
                recipient = notifyRecs.get((i / 4) % notifyRecs.size());
                int ev = (i / 4) % collectorEvents.length;
                title = collectorEvents[ev];
                type = collectorTypes[ev];
                message = "Receiver update for \"" + refDon.getTitle() + "\" near " + refDon.getAddress() + ".";
            } else {
                recipient = !admins.isEmpty() ? admins.get(i % admins.size()) : donors.get(0);
                int ev = (i / 4) % adminEvents.length;
                title = adminEvents[ev];
                type = Constants.NOTIF_TYPE_ADMIN_BROADCAST;
                message = "Admin audit event: " + title + " • Reference: " + refDon.getId();
                priority = Constants.NOTIF_PRIORITY_HIGH;
            }

            // Ensure some users are all-read (e.g., index % 5 == 0 of donor) while others have unread counts
            boolean isRead = (i % 3 == 0);
            long createdMs = nowMs - TimeUnit.MINUTES.toMillis((i % 240) * 15L);

            AppNotification notif = new AppNotification();
            notif.setId(prefix + "notif_" + fmt4(nCount + 1));
            notif.setDemo(true);
            notif.setDemoBatchId(batchId);
            notif.setUserId(recipient.getUid());
            notif.setTitle(title);
            notif.setMessage(message);
            notif.setType(type);
            notif.setDonationId(donId);
            notif.setRequestId(reqId);
            notif.setSenderId(senderAdmin);
            notif.setPriority(priority);
            notif.setEventKey(notif.getId());
            notif.setDeliveryChannel("IN_APP");
            notif.setDeliveryStatus("SAVED");
            notif.setRead(isRead);
            notif.setCreatedAt(tsFromMs(createdMs));
            if (isRead) {
                notif.setReadAt(tsFromMs(createdMs + TimeUnit.MINUTES.toMillis(10)));
            }
            ds.notifications.add(notif);
            nCount++;
        }
    }

    private static void buildReportsAndBroadcasts(DemoDataset ds,
                                                  List<User> donors,
                                                  List<User> collectors,
                                                  List<User> admins,
                                                  String prefix,
                                                  String batchId,
                                                  long nowMs,
                                                  boolean isBase) {
        String[] reportTemplates = {
                "Pickup time changed unexpectedly on donation listing.",
                "Donor phone number was unreachable for 15 minutes during collection.",
                "Requesting Admin check on unverified account listing.",
                "Review moderation requested due to off-topic feedback comment.",
                "Incorrect landmark pin reported near SG Highway cross road."
        };
        int repCount = isBase ? 20 : 5;
        for (int i = 0; i < repCount; i++) {
            User reporter = (i % 2 == 0)
                    ? collectors.get(i % collectors.size())
                    : donors.get(i % donors.size());
            Report r = new Report();
            r.setId(prefix + "rep_" + fmt3(i + 1));
            r.setDemo(true);
            r.setDemoBatchId(batchId);
            r.setUserId(reporter.getUid());
            r.setReportType(i % 3 == 0 ? "DONATION" : (i % 3 == 1 ? "USER" : "REVIEW"));
            r.setTargetId(ds.donations.get(i % ds.donations.size()).getId());
            r.setStatus(i % 4 == 0 ? "RESOLVED" : "OPEN");
            r.setMessage("[DEMO REPORT] " + reportTemplates[i % reportTemplates.length]);
            r.setCreatedAt(tsDaysAgo(nowMs, i % 15));
            ds.reports.add(r);
        }

        String adminUid = admins.isEmpty() ? "admin_demo" : admins.get(0).getUid();
        String[] targets = {
                Constants.BROADCAST_TARGET_ALL,
                Constants.BROADCAST_TARGET_DONOR,
                Constants.BROADCAST_TARGET_NGO,
                Constants.BROADCAST_TARGET_RECEIVER
        };
        int bCount = isBase ? 6 : 1;
        for (int i = 0; i < bCount; i++) {
            Map<String, Object> bc = new HashMap<>();
            bc.put("id", prefix + "bc_" + fmt3(i + 1));
            bc.put("title", "Ahmedabad Food Rescue Drive #" + (i + 1));
            bc.put("message", "Community surplus food coordination announcement for " + targets[i % targets.length] + ".");
            bc.put("targetGroup", targets[i % targets.length]);
            bc.put("createdBy", adminUid);
            bc.put("recipientCount", 30);
            bc.put("status", "SAVED_TO_FIRESTORE");
            bc.put("pushSent", false);
            bc.put("createdAt", tsDaysAgo(nowMs, i * 2));
            bc.put("isDemo", true);
            bc.put("demoBatchId", batchId);
            ds.broadcasts.add(bc);
        }
    }

    private static User createBaseUser(String uid, String name, String email, String phone,
                                       String role, boolean approved, boolean blocked,
                                       Timestamp createdAt, AhmedabadLocations.Area area,
                                       String batchId) {
        User u = new User(uid, name, email, phone, role, approved, blocked, createdAt);
        u.setAddress(area.fullAddressPrefix);
        u.setCity(area.city);
        u.setLatitude(area.lat);
        u.setLongitude(area.lng);
        u.setDemo(true);
        u.setDemoBatchId(batchId);
        return u;
    }

    private static AhmedabadLocations.Area pickArea(int index) {
        return AhmedabadLocations.AHMEDABAD_AREAS.get(index % AhmedabadLocations.AHMEDABAD_AREAS.size());
    }

    private static float pickDemoRating(int index) {
        float[] pattern = {5.0f, 4.0f, 5.0f, 3.0f, 4.0f, 5.0f, 2.0f, 4.0f, 5.0f, 1.0f};
        return pattern[index % pattern.length];
    }

    private static String buildReviewComment(String category, float rating, boolean forDonor, int index) {
        String longSuffix = (index % 15 == 0)
                ? " Both the packaging quality and timing coordination near Vastrapur Cross Road helped deliver warm meals efficiently to 40 beneficiaries."
                : "";
        if (rating >= 4.0f) {
            return (forDonor ? "Fresh hygienic food & smooth handover (" : "Punctual volunteer pickup & clear communication (")
                    + category + ")." + longSuffix;
        } else if (rating >= 3.0f) {
            return "Decent coordination (" + category + "); minor wait at gate.";
        }
        return "Delayed timing / mismatch observed during handover (" + category + ").";
    }

    private static String indianPhone(long number) {
        return String.valueOf(number);
    }

    private static String fmt3(int n) {
        return String.format(java.util.Locale.US, "%03d", n);
    }

    private static String fmt4(int n) {
        return String.format(java.util.Locale.US, "%04d", n);
    }

    private static Timestamp tsDaysAgo(long nowMs, int days) {
        return tsFromMs(nowMs - TimeUnit.DAYS.toMillis(days));
    }

    private static Timestamp tsFromMs(long ms) {
        return new Timestamp(new Date(ms));
    }
}
