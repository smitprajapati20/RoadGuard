package com.app.roadguard;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.text.NumberFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Fuel rates and the estimated price of a fuel request.
 *
 * Rates are live: they are read from Firebase "fuelPrices/<fuelType>" (rupees per liter,
 * or per kg for CNG), so you can change them in the Firebase console without an app update:
 *
 *     fuelPrices
 *        Petrol: 102.15
 *        Diesel: 98.27
 *        CNG:    94.02
 *
 * If Firebase has no value (or cannot be read), the DEFAULTS below are used.
 * Estimated price = rate x quantity. Delivery charges are not included.
 */
public class FuelPricing {

    public static final String CURRENCY = "INR";

    // Fallback rates (Ahmedabad, approx. Sep-Oct 2026). Check them and update when they change.
    private static final Map<String, Double> DEFAULTS = new HashMap<>();

    static {
        DEFAULTS.put("Petrol", 102.15);
        DEFAULTS.put("Diesel", 98.27);
        DEFAULTS.put("CNG", 94.02);
    }

    private static final Map<String, Double> live = new HashMap<>();

    public static DatabaseReference ratesRef() {
        return UserRepository.users().getParent().child("fuelPrices");
    }

    /** Start listening for rate changes. onChange runs on the main thread. Pass result to stop(). */
    public static ValueEventListener listen(Runnable onChange) {
        ValueEventListener l = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                live.clear();
                for (DataSnapshot c : snapshot.getChildren()) {
                    try {
                        Double v = c.getValue(Double.class);
                        if (v != null && v > 0) live.put(c.getKey(), v);
                    } catch (Exception ignored) {
                        // a malformed value is skipped; the default rate stays in use
                    }
                }
                onChange.run();
            }

            @Override
            public void onCancelled(DatabaseError error) {
                // no read access or offline: keep using the default rates
            }
        };
        ratesRef().addValueEventListener(l);
        return l;
    }

    public static void stop(ValueEventListener l) {
        if (l != null) ratesRef().removeEventListener(l);
    }

    /** Rupees per liter (Petrol, Diesel) or per kg (CNG). 0 for an unknown fuel type. */
    public static double rate(String fuelType) {
        Double v = live.get(fuelType);
        if (v == null) v = DEFAULTS.get(fuelType);
        return v == null ? 0 : v;
    }

    /** rate x quantity, rounded to paise. */
    public static double estimate(String fuelType, double quantity) {
        return Math.round(rate(fuelType) * quantity * 100.0) / 100.0;
    }

    /** "L" for Petrol and Diesel, "kg" for CNG. */
    public static String unitShort(String fuelType) {
        return RequestFuelHelp.FUEL_CNG.equals(fuelType) ? "kg" : "L";
    }

    /** 473.5 -> "₹473.50", 12345.6 -> "₹12,345.60" */
    public static String rupees(double amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(new Locale("en", "IN"));
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return "\u20B9" + nf.format(amount);
    }
}