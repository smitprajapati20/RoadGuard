package com.app.roadguard;

import android.content.Context;
import android.content.Intent;

import com.google.firebase.database.DataSnapshot;

/** Service-aware display and edit routing used by RequestHistory. */
public class RequestHelper {

    public static boolean isFuel(DataSnapshot d) {
        return RequestFuelHelp.SERVICE_FUEL.equals(UserRepository.str(d, "serviceType"));
    }

    public static boolean isTowing(DataSnapshot d) {
        return RequestTowingHelp.SERVICE_TOWING.equals(UserRepository.str(d, "serviceType"));
    }

    /** First line of a request card, e.g. "Fuel: Petrol (Indian Oil) - 5 liters". */
    public static String title(DataSnapshot d) {
        if (isFuel(d)) {
            Double qty = d.child("quantity").getValue(Double.class);
            String brand = UserRepository.str(d, "assignedBrand");
            if (brand.isEmpty()) {
                brand = UserRepository.str(d, "brand");
            }
            return "Fuel: " + UserRepository.str(d, "fuelType")
                    + " (" + brand + ")"
                    + (qty == null ? "" : " - " + RequestFuelHelp.formatQuantity(qty)
                    + " " + UserRepository.str(d, "unit"));
        }
        if (isTowing(d)) {
            return "Towing: " + UserRepository.str(d, "vehicleType") + " - " + UserRepository.str(d, "issue");
        }
        return UserRepository.str(d, "vehicleType") + " - " + UserRepository.str(d, "issue");
    }

    /** Estimated price saved with a fuel request, e.g. "\u20B9473.50". Empty if none was saved. */
    public static String price(DataSnapshot d) {
        Double p = d.child("estimatedPrice").getValue(Double.class);
        return p == null ? "" : FuelPricing.rupees(p);
    }

    /** Rate used for that estimate, e.g. "\u20B9102.15 per liter". Empty if none was saved. */
    public static String rate(DataSnapshot d) {
        Double r = d.child("ratePerUnit").getValue(Double.class);
        if (r == null) return "";
        return FuelPricing.rupees(r) + " per " + ("kg".equals(UserRepository.str(d, "unit")) ? "kg" : "liter");
    }

    /** Opens the right edit form, pre-filled, for a pending request. */
    public static Intent editIntent(Context ctx, DataSnapshot d) {
        if (isFuel(d)) {
            Double qty = d.child("quantity").getValue(Double.class);
            return new Intent(ctx, RequestFuelHelp.class)
                    .putExtra("requestId", d.getKey())
                    .putExtra("fuelType", UserRepository.str(d, "fuelType"))
                    .putExtra("brand", UserRepository.str(d, "brand"))
                    .putExtra("assignedBrand", UserRepository.str(d, "assignedBrand"))
                    .putExtra("fuelDay", UserRepository.str(d, "fuelDay"))
                    .putExtra("numberPlate", UserRepository.str(d, "numberPlate"))
                    .putExtra("quantity", qty == null ? "" : RequestFuelHelp.formatQuantity(qty))
                    .putExtra("location", UserRepository.str(d, "location"));
        }
        if (isTowing(d)) {
            return new Intent(ctx, RequestTowingHelp.class)
                    .putExtra("requestId", d.getKey())
                    .putExtra("vehicle", UserRepository.str(d, "vehicleType"))
                    .putExtra("model", UserRepository.str(d, "vehicleModel"))
                    .putExtra("numberPlate", UserRepository.str(d, "numberPlate"))
                    .putExtra("issue", UserRepository.str(d, "issue"))
                    .putExtra("location", UserRepository.str(d, "location"));
        }
        return new Intent(ctx, RequestBatteryHelp.class)
                .putExtra("requestId", d.getKey())
                .putExtra("numberPlate", UserRepository.str(d, "numberPlate"))
                .putExtra("vehicle", UserRepository.str(d, "vehicleType"))
                .putExtra("issue", UserRepository.str(d, "issue"))
                .putExtra("description", UserRepository.str(d, "description"))
                .putExtra("location", UserRepository.str(d, "location"));
    }

    public static Intent againIntent(Context ctx, DataSnapshot d) {
        Intent i = editIntent(ctx, d);
        i.removeExtra("requestId");      // no id = saving creates a NEW request
        return i;
    }
}