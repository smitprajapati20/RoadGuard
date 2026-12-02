package com.app.roadguard;

import android.content.Context;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Daily fuel stock of every brand.
 *
 * Each brand can sell a limited amount of each fuel per day (see capacity()).
 * What was sold today is kept in Firebase:
 *
 *     fuelUsage / 20261202 / Jio-bp / Petrol : 35     (liters; kg for CNG)
 *
 * When a customer orders fuel, the amount is "reserved" with a Firebase transaction.
 * A transaction is used so two customers ordering at the same moment can never
 * take more fuel than the brand has.
 */
public class FuelStock {

    public static final String ANY_BRAND = "Any available brand";   // same text as in arrays.xml

    // How much of each fuel one brand can sell per day (liters, CNG in kg)
    private static final Map<String, Double> CAPACITY = new HashMap<>();

    static {
        CAPACITY.put("Petrol", 100.0);
        CAPACITY.put("Diesel", 100.0);
        CAPACITY.put("CNG", 100.0);
    }

    // Told back when we try to reserve fuel. brand == null means "not enough fuel".
    public interface Callback {
        void onResult(String brand);
    }

    // What we know about today's sales ("Jio-bp/Petrol" -> 35.0)
    private static final Map<String, Double> used = new HashMap<>();

    private static long serverOffset = 0;      // server time - phone time, so a wrong phone clock does not matter
    private static Runnable onChange;
    private static ValueEventListener offsetListener;
    private static ValueEventListener usageListener;
    private static DatabaseReference usageRef;

    private static DatabaseReference root() {
        return UserRepository.users().getParent();
    }

    // ------------------------------------------------------------------ live data

    /** Start watching today's stock. onChange runs whenever the numbers change. */
    public static void start(Runnable change) {
        stop();
        onChange = change;

        offsetListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                Long offset = snapshot.getValue(Long.class);
                if (offset != null) {
                    serverOffset = offset;
                }
                listenToUsage();
            }

            @Override
            public void onCancelled(DatabaseError error) {
                listenToUsage();
            }
        };
        root().child(".info/serverTimeOffset").addValueEventListener(offsetListener);
    }

    public static void stop() {
        if (offsetListener != null) {
            root().child(".info/serverTimeOffset").removeEventListener(offsetListener);
            offsetListener = null;
        }
        if (usageRef != null && usageListener != null) {
            usageRef.removeEventListener(usageListener);
        }
        usageRef = null;
        usageListener = null;
        onChange = null;
    }

    // Listen to the sales of today (a new day = a new node, so the stock starts full again)
    private static void listenToUsage() {
        DatabaseReference ref = root().child("fuelUsage").child(today());

        if (usageRef != null && usageRef.getKey().equals(ref.getKey())) {
            return;   // already listening to today
        }
        if (usageRef != null && usageListener != null) {
            usageRef.removeEventListener(usageListener);
        }

        usageRef = ref;
        usageListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                used.clear();
                for (DataSnapshot brand : snapshot.getChildren()) {
                    for (DataSnapshot fuel : brand.getChildren()) {
                        Double amount = fuel.getValue(Double.class);
                        if (amount != null) {
                            used.put(brand.getKey() + "/" + fuel.getKey(), amount);
                        }
                    }
                }
                if (onChange != null) {
                    onChange.run();
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
            }
        };
        usageRef.addValueEventListener(usageListener);
    }

    // ------------------------------------------------------------------ numbers

    /** Today's date as 20261202, in Indian time, using the server's clock. */
    public static String today() {
        SimpleDateFormat format = new SimpleDateFormat("yyyyMMdd", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Kolkata"));
        return format.format(new Date(System.currentTimeMillis() + serverOffset));
    }

    /** How much of this fuel one brand can sell per day. */
    public static double capacity(String fuel) {
        Double c = CAPACITY.get(fuel);
        if (c == null) {
            return 0;
        }
        return c;
    }

    /** How much of this fuel the brand can still sell today. */
    public static double remaining(String brand, String fuel) {
        Double soldToday = used.get(brand + "/" + fuel);
        double sold = 0;
        if (soldToday != null) {
            sold = soldToday;
        }
        double left = capacity(fuel) - sold;
        if (left < 0) {
            return 0;
        }
        return left;
    }

    /** All real brands from arrays.xml (without "Select..." and "Any available brand"). */
    public static List<String> brands(Context context) {
        String[] all = context.getResources().getStringArray(R.array.fuel_brands);
        List<String> list = new ArrayList<>();
        for (int i = 1; i < all.length; i++) {          // item 0 is "Select fuel brand"
            if (!all[i].equals(ANY_BRAND)) {
                list.add(all[i]);
            }
        }
        return list;
    }

    /** The brand with the most of this fuel left today. null if every brand is sold out. */
    public static String bestBrand(Context context, String fuel) {
        String best = null;
        double bestLeft = 0;
        for (String brand : brands(context)) {
            double left = remaining(brand, fuel);
            if (left > bestLeft) {
                best = brand;
                bestLeft = left;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ reserve / give back

    /**
     * Reserve fuel for an order.
     *   - a real brand chosen   -> only that brand is tried
     *   - "Any available brand" -> the brand with the most fuel left is tried first, then the next ...
     * The callback gets the brand that was reserved, or null if nobody had enough.
     */
    public static void reserve(Context context, String day, String chosen, String fuel,
                               double quantity, Callback callback) {
        List<String> order = new ArrayList<>();

        if (chosen.equals(ANY_BRAND)) {
            order = brands(context);
            final String fuelName = fuel;
            Collections.sort(order, (a, b) ->
                    Double.compare(remaining(b, fuelName), remaining(a, fuelName)));
        } else {
            order.add(chosen);
        }

        tryBrand(order, 0, day, fuel, quantity, callback);
    }

    // Try the brand at position i. If it has not enough fuel, try the next one.
    private static void tryBrand(List<String> order, int i, String day, String fuel,
                                 double quantity, Callback callback) {
        if (i >= order.size()) {
            callback.onResult(null);     // nobody has enough
            return;
        }

        String brand = order.get(i);
        take(day, brand, fuel, quantity, success -> {
            if (success) {
                callback.onResult(brand);
            } else {
                tryBrand(order, i + 1, day, fuel, quantity, callback);
            }
        });
    }

    private interface Done {
        void onDone(boolean success);
    }

    // Add quantity to what the brand sold today, but only if it stays within the capacity.
    private static void take(String day, String brand, String fuel, double quantity, Done done) {
        double max = capacity(fuel);

        root().child("fuelUsage").child(day).child(brand).child(fuel)
                .runTransaction(new Transaction.Handler() {
                    @Override
                    public Transaction.Result doTransaction(MutableData data) {
                        Double soldToday = data.getValue(Double.class);
                        double sold = 0;
                        if (soldToday != null) {
                            sold = soldToday;
                        }
                        if (sold + quantity > max) {
                            return Transaction.abort();      // not enough fuel left
                        }
                        data.setValue(sold + quantity);
                        return Transaction.success(data);
                    }

                    @Override
                    public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {
                        done.onDone(committed);
                    }
                });
    }

    /** Give fuel back (order cancelled, edited or could not be saved). */
    public static void release(String day, String brand, String fuel, double quantity) {
        if (day == null || brand == null || day.isEmpty() || brand.isEmpty() || quantity <= 0) {
            return;     // old request without a reservation
        }

        root().child("fuelUsage").child(day).child(brand).child(fuel)
                .runTransaction(new Transaction.Handler() {
                    @Override
                    public Transaction.Result doTransaction(MutableData data) {
                        Double soldToday = data.getValue(Double.class);
                        if (soldToday == null) {
                            return Transaction.success(data);   // nothing to give back
                        }
                        double left = soldToday - quantity;
                        if (left < 0) {
                            left = 0;
                        }
                        data.setValue(left);
                        return Transaction.success(data);
                    }

                    @Override
                    public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {
                    }
                });
    }

    /** Give back the fuel of a saved request (used when it is cancelled). */
    public static void release(DataSnapshot request) {
        Double quantity = request.child("quantity").getValue(Double.class);
        if (quantity == null) {
            return;
        }
        release(UserRepository.str(request, "fuelDay"), UserRepository.str(request, "assignedBrand"),
                UserRepository.str(request, "fuelType"), quantity);
    }
}