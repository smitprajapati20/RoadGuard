package com.app.roadguard;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.tasks.Task;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class RequestFuelHelp extends AppCompatActivity {

    // Values saved in Firebase / used by other screens
    public static final String SERVICE_FUEL = "fuel";
    public static final String FUEL_CNG = "CNG";

    // Maximum quantity allowed in one request
    private static final double MAX_LITERS = 20;
    private static final double MAX_KG = 10;

    // Things on the screen
    Spinner FuelType, Brand;
    EditText Quantity, Location, Plate;
    TextView QuantityLabel, EstimatePrice, EstimateRate, StockInfo;
    Button Submit;

    SharedPreferences sp;
    String editId;       // null = new request, otherwise the id of the request being edited
    String buttonText;   // text shown on the Submit button

    // Fuel reserved for THIS order (kept so it can be given back if saving fails)
    String reservedBrand, reservedDay, reservedFuel;
    double reservedQuantity;

    // When editing: what the request had before (so we know if the stock must change)
    String oldFuel = "", oldBrandChoice = "", oldAssignedBrand = "", oldDay = "";
    double oldQuantity = 0;
    ValueEventListener ratesListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_request_fuel_help);

        sp = getSharedPreferences(ConstantSP.DataB, MODE_PRIVATE);

        // Step 1: connect the Java variables to the views in the XML
        FuelType = findViewById(R.id.spnFuelType);
        Brand = findViewById(R.id.spnBrand);
        QuantityLabel = findViewById(R.id.txtQuantityLabel);
        Quantity = findViewById(R.id.edtQuantity);
        EstimatePrice = findViewById(R.id.txtEstimatePrice);
        EstimateRate = findViewById(R.id.txtEstimateRate);
        StockInfo = findViewById(R.id.txtStock);
        Location = findViewById(R.id.edtLocation);
        Plate = findViewById(R.id.edtNumberPlate);
        Submit = findViewById(R.id.btnSubmitRequest);

        // Step 2: fill the two dropdowns
        FuelType.setAdapter(makeAdapter(R.array.fuel_types));
        Brand.setAdapter(makeAdapter(R.array.fuel_brands));

        // Step 3: when the fuel type changes, update the label and the price
        FuelType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                showEstimate();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        // Step 3b: when the brand changes, update the "fuel left today" line
        Brand.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                showStock();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        // Step 4: when the user types a quantity, update the price
        Quantity.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                showEstimate();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // Step 5: listen to the fuel rates in Firebase ("fuelPrices").
        // The code inside runs again every time a rate is changed in Firebase.
        ratesListener = FuelPricing.listen(() -> showEstimate());

        // Step 5b: watch today's fuel stock of every brand (see FuelStock).
        // The code inside runs again whenever somebody orders fuel.
        FuelStock.start(() -> showEstimate());

        // Step 6: fill the form if an order was sent to this screen.
        //   "Edit"          -> the order has a requestId, so we update that request
        //   "Request again" -> the order has no requestId, so we create a new request
        editId = getIntent().getStringExtra("requestId");

        if (getIntent().hasExtra("location")) {
            selectItem(FuelType, getIntent().getStringExtra("fuelType"));
            selectItem(Brand, getIntent().getStringExtra("brand"));
            Quantity.setText(getIntent().getStringExtra("quantity"));
            Location.setText(getIntent().getStringExtra("location"));
            Plate.setText(NumberPlate.format(getIntent().getStringExtra("numberPlate")));
        }

        if (editId != null) {
            oldFuel = getIntent().getStringExtra("fuelType");
            oldBrandChoice = getIntent().getStringExtra("brand");
            oldAssignedBrand = getIntent().getStringExtra("assignedBrand");
            oldDay = getIntent().getStringExtra("fuelDay");
            try {
                oldQuantity = Double.parseDouble(getIntent().getStringExtra("quantity"));
            } catch (Exception e) {
                oldQuantity = 0;
            }
        }

        if (editId == null) {
            buttonText = "Request fuel";
        } else {
            buttonText = "Update request";
        }
        Submit.setText(buttonText);

        // Step 7: buttons
        findViewById(R.id.txtBack).setOnClickListener(v -> finish());
        Submit.setOnClickListener(v -> saveRequest());
    }

    // Checks the form and saves the request in Firebase
    private void saveRequest() {

        // ----- Check every field. If one is wrong, show a message and stop. -----
        if (FuelType.getSelectedItemPosition() == 0) {
            Toast.makeText(this, "Select fuel type", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Brand.getSelectedItemPosition() == 0) {
            Toast.makeText(this, "Select fuel brand", Toast.LENGTH_SHORT).show();
            return;
        }

        String fuel = FuelType.getSelectedItem().toString();
        String brand = Brand.getSelectedItem().toString();

        // CNG is sold in kg, petrol and diesel in liters
        String unit;
        double maxQuantity;
        if (fuel.equals(FUEL_CNG)) {
            unit = "kg";
            maxQuantity = MAX_KG;
        } else {
            unit = "liters";
            maxQuantity = MAX_LITERS;
        }

        if (Quantity.getText().toString().trim().isEmpty()) {
            Quantity.setError("Enter the quantity in " + unit);
            Quantity.requestFocus();
            return;
        }
        double quantity = getQuantity();
        if (quantity <= 0) {
            Quantity.setError("Quantity must be more than 0");
            Quantity.requestFocus();
            return;
        }
        if (quantity > maxQuantity) {
            Quantity.setError("Maximum is " + formatQuantity(maxQuantity) + " " + unit + " per request");
            Quantity.requestFocus();
            return;
        }

        String plate = NumberPlate.clean(Plate.getText().toString());
        if (!NumberPlate.isValid(plate)) {
            Plate.setError("Enter a valid number plate, e.g. GJ01AB1234");
            Plate.requestFocus();
            return;
        }

        String location = Location.getText().toString().trim();
        if (location.isEmpty()) {
            Location.setError("Enter your location");
            Location.requestFocus();
            return;
        }
        if (location.length() < 5) {
            Location.setError("Enter a more detailed location");
            Location.requestFocus();
            return;
        }

        String userId = sp.getString(ConstantSP.userid, "");
        if (userId.isEmpty()) {
            Toast.makeText(this, "Session expired. Please log in again.", Toast.LENGTH_LONG).show();
            return;
        }

        // ----- Everything is valid: prepare the data -----

        // The price is saved with the request, so History keeps the rate used at that time
        double rate = FuelPricing.rate(fuel);
        double estimate = FuelPricing.estimate(fuel, quantity);

        // New request -> make a new id. Editing -> keep the old id.
        String id;
        if (editId == null) {
            id = RequestRepository.newId();
        } else {
            id = editId;
        }

        Map<String, Object> request = new HashMap<>();
        request.put("fuelType", fuel);
        request.put("brand", brand);
        request.put("quantity", quantity);
        request.put("unit", unit);
        request.put("location", location);
        request.put("numberPlate", plate);
        request.put("ratePerUnit", rate);
        request.put("estimatedPrice", estimate);
        request.put("currency", FuelPricing.CURRENCY);

        // These are only set once, when the request is created
        if (editId == null) {
            request.put("userId", userId);
            request.put("userName", sp.getString(ConstantSP.name, ""));
            request.put("userContact", sp.getString(ConstantSP.contact, ""));
            request.put("serviceType", SERVICE_FUEL);
        }

        // Message shown when everything worked
        String message;
        if (editId == null) {
            message = "Request sent! Estimated price: " + FuelPricing.rupees(estimate);
        } else {
            message = "Request updated";
        }

        // ----- Keep the fuel for this order (stock check) -----

        // Editing only the location or number plate? Then the fuel stays reserved as it is.
        boolean sameFuel = editId != null && !oldAssignedBrand.isEmpty()
                && fuel.equals(oldFuel) && brand.equals(oldBrandChoice) && quantity == oldQuantity;
        if (sameFuel) {
            saveToFirebase(id, request, message);
            return;
        }

        setButtonLoading(true);
        String day = FuelStock.today();

        // Reserve the fuel. The answer comes back later with the brand that will supply it,
        // or null when the brand (or every brand, for "Any available brand") has not enough left.
        FuelStock.reserve(this, day, brand, fuel, quantity, assignedBrand -> {
            if (assignedBrand == null) {
                setButtonLoading(false);
                showNotEnoughStock(fuel, brand, quantity);
                return;
            }

            // Fuel is reserved. Remember it, in case saving fails and we must give it back.
            reservedBrand = assignedBrand;
            reservedDay = day;
            reservedFuel = fuel;
            reservedQuantity = quantity;

            request.put("assignedBrand", assignedBrand);   // the brand that will supply this fuel
            request.put("fuelDay", day);                   // the day the fuel was taken from
            saveToFirebase(id, request, message);
        });
    }

    // Saves the request in Firebase
    private void saveToFirebase(String id, Map<String, Object> request, String message) {
        setButtonLoading(true);

        Task<Void> task;
        if (editId == null) {
            task = RequestRepository.create(id, request);   // new request
        } else {
            task = RequestRepository.update(id, request);   // edit old request
        }

        task.addOnSuccessListener(unused -> {
            // Edited with new fuel details: the old reservation is not needed any more
            if (editId != null && reservedBrand != null) {
                FuelStock.release(oldDay, oldAssignedBrand, oldFuel, oldQuantity);
            }

            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            if (editId == null) {
                startActivity(new Intent(this, RequestHistory.class));
            }
            finish();
        });

        task.addOnFailureListener(e -> {
            // Saving failed: give back the fuel we reserved a moment ago
            if (reservedBrand != null) {
                FuelStock.release(reservedDay, reservedBrand, reservedFuel, reservedQuantity);
                reservedBrand = null;
            }
            setButtonLoading(false);
            Toast.makeText(this, "Could not save request: " + e.getMessage(), Toast.LENGTH_LONG).show();
        });
    }

    // Tells the user why the order was refused
    private void showNotEnoughStock(String fuel, String brand, double quantity) {
        String unit = fuel.equals(FUEL_CNG) ? "kg" : "L";
        String text;

        if (brand.equals(FuelStock.ANY_BRAND)) {
            text = "No brand has " + formatQuantity(quantity) + " " + unit + " of " + fuel
                    + " left today. Try a smaller quantity.";
        } else {
            text = brand + " has only " + formatQuantity(FuelStock.remaining(brand, fuel)) + " " + unit
                    + " of " + fuel + " left today.";
        }

        Quantity.setError(text);
        Quantity.requestFocus();
    }

    // Shows how much fuel the selected brand can still sell today
    private void showStock() {
        // Fuel type or brand not selected yet
        if (FuelType.getSelectedItemPosition() == 0 || Brand.getSelectedItemPosition() == 0) {
            StockInfo.setText("");
            return;
        }

        String fuel = FuelType.getSelectedItem().toString();
        String brand = Brand.getSelectedItem().toString();
        String unit = fuel.equals(FUEL_CNG) ? "kg" : "L";

        double available;   // the most one brand can supply today
        String text;

        if (brand.equals(FuelStock.ANY_BRAND)) {
            String best = FuelStock.bestBrand(this, fuel);
            if (best == null) {
                available = 0;
                text = "No brand has " + fuel + " left today";
            } else {
                available = FuelStock.remaining(best, fuel);
                text = "Most available today: " + best + " (" + formatQuantity(available) + " " + unit + " left)";
            }
        } else {
            available = FuelStock.remaining(brand, fuel);
            text = brand + ": " + formatQuantity(available) + " " + unit + " of " + fuel + " left today";
        }
        StockInfo.setText(text);

        // Red when the typed quantity is more than what is left
        if (getQuantity() > available) {
            StockInfo.setTextColor(Color.parseColor("#C62828"));
        } else {
            StockInfo.setTextColor(getColor(R.color.secondary_text));
        }
    }

    // Updates the quantity label, the rate and the estimated price on the screen
    private void showEstimate() {

        // No fuel selected yet
        if (FuelType.getSelectedItemPosition() == 0) {
            QuantityLabel.setText("Quantity");
            Quantity.setHint("Select fuel type first");
            EstimateRate.setText("Select a fuel type to see the rate");
            EstimatePrice.setText("—");
            showStock();
            return;
        }

        String fuel = FuelType.getSelectedItem().toString();

        // CNG is measured in kg, petrol and diesel in liters
        if (fuel.equals(FUEL_CNG)) {
            QuantityLabel.setText("Quantity (kg)");
            Quantity.setHint("e.g. 2");
        } else {
            QuantityLabel.setText("Quantity (liters)");
            Quantity.setHint("e.g. 5");
        }

        // Rate for one liter / kg
        double rate = FuelPricing.rate(fuel);
        EstimateRate.setText(FuelPricing.rupees(rate) + " per " + FuelPricing.unitShort(fuel) + " · estimate only");

        // Price = rate x quantity (only when a valid quantity is typed)
        double quantity = getQuantity();
        if (quantity > 0) {
            EstimatePrice.setText(FuelPricing.rupees(FuelPricing.estimate(fuel, quantity)));
        } else {
            EstimatePrice.setText("—");
        }

        showStock();
    }

    // Reads the quantity box as a number. Returns 0 if it is empty or not a number.
    private double getQuantity() {
        try {
            return Double.parseDouble(Quantity.getText().toString().trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // Selects the item with the given text in a dropdown
    private void selectItem(Spinner spinner, String text) {
        for (int i = 0; i < spinner.getCount(); i++) {
            if (spinner.getItemAtPosition(i).toString().equals(text)) {
                spinner.setSelection(i);
            }
        }
    }

    // Disables the button while saving so the user cannot tap it twice
    private void setButtonLoading(boolean loading) {
        if (loading) {
            Submit.setEnabled(false);
            Submit.setText("Sending...");
        } else {
            Submit.setEnabled(true);
            Submit.setText(buttonText);
        }
    }

    // 5.0 -> "5", 2.5 -> "2.5"  (also used by RequestHelper)
    static String formatQuantity(double q) {
        if (q == Math.floor(q)) {
            return String.valueOf((long) q);
        }
        return String.valueOf(q);
    }

    // Makes a dropdown list. The first item ("Select ...") is shown in a lighter color.
    private ArrayAdapter<String> makeAdapter(int arrayRes) {
        String[] items = getResources().getStringArray(arrayRes);

        return new ArrayAdapter<String>(this, R.layout.item_spinner, items) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView text = (TextView) super.getView(position, convertView, parent);
                setItemColor(text, position);
                return text;
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                TextView text = (TextView) super.getDropDownView(position, convertView, parent);
                setItemColor(text, position);
                return text;
            }

            private void setItemColor(TextView text, int position) {
                if (position == 0) {
                    text.setTextColor(ContextCompat.getColor(getContext(), R.color.hint_text));
                } else {
                    text.setTextColor(ContextCompat.getColor(getContext(), R.color.primary_text));
                }
            }
        };
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        FuelPricing.stop(ratesListener);   // stop listening to Firebase when the screen closes
        FuelStock.stop();
    }
}