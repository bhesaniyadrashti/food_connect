package com.foodconnect.app.demo;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Realistic Ahmedabad, Gujarat neighborhood coordinates and outer-radius test locations
 * for seeding India-centered maps, distance filtering (<1km, <5km, <10km, <25km, >25km),
 * and realistic pickup addresses.
 */
public final class AhmedabadLocations {

    public static final class Area {
        public final String areaName;
        public final String city;
        public final String fullAddressPrefix;
        public final double lat;
        public final double lng;

        public Area(String areaName, String city, String fullAddressPrefix, double lat, double lng) {
            this.areaName = areaName;
            this.city = city;
            this.fullAddressPrefix = fullAddressPrefix;
            this.lat = lat;
            this.lng = lng;
        }
    }

    public static final List<Area> AHMEDABAD_AREAS = Collections.unmodifiableList(Arrays.asList(
            new Area("Navrangpura", "Ahmedabad", "Near Gujarat University, Navrangpura, Ahmedabad 380009", 23.0365, 72.5611),
            new Area("Satellite", "Ahmedabad", "Shivranjani Cross Road, Satellite, Ahmedabad 380015", 23.0260, 72.5240),
            new Area("Vastrapur", "Ahmedabad", "Near Vastrapur Lake, Vastrapur, Ahmedabad 380015", 23.0389, 72.5290),
            new Area("Maninagar", "Ahmedabad", "Near Kankaria Lake, Maninagar, Ahmedabad 380008", 22.9962, 72.6033),
            new Area("Bopal", "Ahmedabad", "Bopal Cross Road, Bopal, Ahmedabad 380058", 23.0338, 72.4634),
            new Area("Thaltej", "Ahmedabad", "Thaltej Cross Road, Thaltej, Ahmedabad 380059", 23.0497, 72.5023),
            new Area("Prahlad Nagar", "Ahmedabad", "100 Feet Anand Nagar Road, Prahlad Nagar, Ahmedabad 380015", 23.0124, 72.5096),
            new Area("SG Highway", "Ahmedabad", "Sarkhej-Gandhinagar Highway, Bodakdev, Ahmedabad 380054", 23.0432, 72.5082),
            new Area("Chandkheda", "Ahmedabad", "Visat Circle, Chandkheda, Ahmedabad 382424", 23.1095, 72.5877),
            new Area("Gota", "Ahmedabad", "Gota Cross Road, SG Highway, Ahmedabad 382481", 23.0977, 72.5491),
            new Area("Naranpura", "Ahmedabad", "Ankur Cross Road, Naranpura, Ahmedabad 380013", 23.0533, 72.5535),
            new Area("Paldi", "Ahmedabad", "Mahalaxmi Five Roads, Paldi, Ahmedabad 380007", 23.0125, 72.5621),
            new Area("Ellisbridge", "Ahmedabad", "Ashram Road, Ellisbridge, Ahmedabad 380006", 23.0258, 72.5714),
            new Area("Bodakdev", "Ahmedabad", "Judges Bungalow Road, Bodakdev, Ahmedabad 380054", 23.0402, 72.5177),
            new Area("Science City", "Ahmedabad", "Science City Road, Sola, Ahmedabad 380060", 23.0772, 72.4945)
    ));

    // Locations outside 25km radius across Gujarat & major Indian cities for multi-city & radius tests
    public static final List<Area> OUTER_GUJARAT_AREAS = Collections.unmodifiableList(Arrays.asList(
            new Area("Gandhinagar Sector 11", "Gandhinagar", "Pathikashram, Sector 11, Gandhinagar 382011", 23.2230, 72.6500),
            new Area("Alkapuri", "Vadodara", "RC Dutt Road, Alkapuri, Vadodara 390007", 22.3106, 73.1726),
            new Area("Adajan", "Surat", "LP Savani Road, Adajan, Surat 395009", 21.1959, 72.7933),
            new Area("Kalawad Road", "Rajkot", "KKV Hall Circle, Kalawad Road, Rajkot 360005", 22.2856, 70.7751),
            new Area("Andheri West", "Mumbai", "Link Road, Andheri West, Mumbai 400053", 19.1364, 72.8296),
            new Area("Kothrud", "Pune", "Paud Road, Kothrud, Pune 411038", 18.5074, 73.8077)
    ));

    private AhmedabadLocations() {
    }
}
