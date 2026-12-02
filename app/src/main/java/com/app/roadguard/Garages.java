package com.app.roadguard;

import java.util.Random;

/**
 * Garages and tow points shown in the app and used to assign towing requests.
 *
 * NOTE: these are SAMPLE garages (made-up names and phone numbers, approximate
 * Ahmedabad coordinates). Replace them with your real garages.
 */
public class Garages {

    public static class Garage {
        public final String name;
        public final String phone;
        public final String address;
        public final double lat;
        public final double lng;

        public Garage(String name, String phone, String address, double lat, double lng) {
            this.name = name;
            this.phone = phone;
            this.address = address;
            this.lat = lat;
            this.lng = lng;
        }
    }

    public static final Garage[] LIST = {
            new Garage("Navrangpura Tow Point", "9000000001", "Navrangpura, Ahmedabad", 23.0395, 72.5600),
            new Garage("Satellite Auto Garage", "9000000002", "Satellite, Ahmedabad", 23.0300, 72.5160),
            new Garage("SG Highway Tow Point", "9000000003", "SG Highway, Ahmedabad", 23.0510, 72.5070),
            new Garage("Maninagar Auto Garage", "9000000004", "Maninagar, Ahmedabad", 22.9970, 72.6010),
            new Garage("Naroda Tow Point", "9000000005", "Naroda, Ahmedabad", 23.0690, 72.6540),
            new Garage("Gota Auto Garage", "9000000006", "Gota, Ahmedabad", 23.1000, 72.5450)
    };

    /**
     * A garage for a towing request. For now it is random.
     * To pick the NEAREST garage, the towing form must save the customer's latitude and
     * longitude, then compare them with each garage's lat / lng.
     */
    public static Garage random() {
        return LIST[new Random().nextInt(LIST.length)];
    }
}