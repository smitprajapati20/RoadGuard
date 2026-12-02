package com.app.roadguard;

import android.content.Intent;
import android.content.SharedPreferences;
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

import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class RequestFuelHelp extends AppCompatActivity {

    public static final String SERVICE_FUEL = "fuel";
    public static final String FUEL_CNG = "CNG";

    // Per-request limits for emergency delivery. Adjust to your business rules.
    private static final double MAX_LITERS = 20;
    private static final double MAX_KG = 10;

    SharedPreferences sp;
    Spinner FuelType, Brand;
    EditText Quantity, Location;
    Button Submit;
    TextView Back, QuantityLabel, EstimatePrice, EstimateRate;
    String editId;
    ValueEventListener ratesListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_request_fuel_help);

        sp = getSharedPreferences(ConstantSP.DataB, MODE_PRIVATE);

        Back = findViewById(R.id.txtBack);
        FuelType = findViewById(R.id.spnFuelType);
        Brand = findViewById(R.id.spnBrand);
        QuantityLabel = findViewById(R.id.txtQuantityLabel);
        Quantity = findViewById(R.id.edtQuantity);
        EstimatePrice = findViewById(R.id.txtEstimatePrice);
        EstimateRate = findViewById(R.id.txtEstimateRate);
        Location = findViewById(R.id.edtLocation);
        Submit = findViewById(R.id.btnSubmitRequest);

        FuelType.setAdapter(makeAdapter(R.array.fuel_types));
        Brand.setAdapter(makeAdapter(R.array.fuel_brands));

        // Switch the quantity label between liters and kg when fuel type changes
        FuelType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateQuantityLabel();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        // Recalculate the estimated price while the user types the quantity
        Quantity.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateEstimate();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // Live rates from Firebase (fuelPrices/...): the estimate refreshes when a rate changes
        ratesListener = FuelPricing.listen(this::updateEstimate);

        // Edit mode: pre-fill the form from the intent extras
        editId = getIntent().getStringExtra("requestId");
        if (getIntent().hasExtra("location")) {
            FuelType.setSelection(((ArrayAdapter<String>) FuelType.getAdapter()).getPosition(getIntent().getStringExtra("fuelType")));
            Brand.setSelection(((ArrayAdapter<String>) Brand.getAdapter()).getPosition(getIntent().getStringExtra("brand")));
            Quantity.setText(getIntent().getStringExtra("quantity"));
            Location.setText(getIntent().getStringExtra("location"));
//            Submit.setText("Update request");
        }
        if (editId != null) Submit.setText("Update request");

        Back.setOnClickListener(v -> finish());

        Submit.setOnClickListener(view -> {
            if (FuelType.getSelectedItemPosition() == 0) {
                Toast.makeText(this, "Select fuel type", Toast.LENGTH_SHORT).show();
                return;
            }
            if (Brand.getSelectedItemPosition() == 0) {
                Toast.makeText(this, "Select fuel brand", Toast.LENGTH_SHORT).show();
                return;
            }

            String fuel_text = FuelType.getSelectedItem().toString();
            String brand_text = Brand.getSelectedItem().toString();
            boolean cng = fuel_text.equals(FUEL_CNG);
            String unit = cng ? "kg" : "liters";
            double max = cng ? MAX_KG : MAX_LITERS;

            double quantity;
            try {
                quantity = Double.parseDouble(Quantity.getText().toString().trim());
            } catch (NumberFormatException e) {
                Quantity.setError("Enter the quantity in " + unit);
                Quantity.requestFocus();
                return;
            }
            if (quantity <= 0) {
                Quantity.setError("Quantity must be more than 0");
                Quantity.requestFocus();
                return;
            }
            if (quantity > max) {
                Quantity.setError("Maximum is " + formatQuantity(max) + " " + unit + " per request");
                Quantity.requestFocus();
                return;
            }

            String location_text = Location.getText().toString().trim();
            if (location_text.isEmpty()) {
                Location.setError("Enter your location");
                Location.requestFocus();
                return;
            }
            if (location_text.length() < 5) {
                Location.setError("Enter a more detailed location");
                Location.requestFocus();
                return;
            }

            String userId = sp.getString(ConstantSP.userid, "");
            if (userId.isEmpty()) {
                Toast.makeText(this, "Session expired. Please log in again.", Toast.LENGTH_LONG).show();
                return;
            }

            // Price is saved with the request, so history keeps the rate that applied at that time
            double rate = FuelPricing.rate(fuel_text);
            double estimate = FuelPricing.estimate(fuel_text, quantity);

            // Save to Firebase Realtime Database: requests/<id>
            String id = editId != null ? editId : RequestRepository.newId();

            Map<String, Object> request = new HashMap<>();
            request.put("fuelType", fuel_text);
            request.put("brand", brand_text);
            request.put("quantity", quantity);
            request.put("unit", unit);
            request.put("location", location_text);
            request.put("ratePerUnit", rate);
            request.put("estimatedPrice", estimate);
            request.put("currency", FuelPricing.CURRENCY);
            if (editId == null) {
                request.put("userId", userId);
                request.put("userName", sp.getString(ConstantSP.name, ""));
                request.put("userContact", sp.getString(ConstantSP.contact, ""));
                request.put("serviceType", SERVICE_FUEL);
            }

            setLoading(true);
            (editId == null ? RequestRepository.create(id, request) : RequestRepository.update(id, request))
                    .addOnSuccessListener(unused -> {
                        Toast.makeText(this, editId == null ? "Request sent! Estimated price: " + FuelPricing.rupees(estimate) : "Request updated", Toast.LENGTH_LONG).show();
                        if (editId == null) startActivity(new Intent(this, RequestHistory.class));
                        finish();
                    })
                    .addOnFailureListener(e -> {
                        setLoading(false);
                        Toast.makeText(this, "Could not save request: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
        });
    }

    /** CNG is sold by weight (kg); petrol and diesel by volume (liters). */
    private void updateQuantityLabel() {
        if (FuelType.getSelectedItemPosition() == 0) {
            QuantityLabel.setText("Quantity");
            Quantity.setHint("Select fuel type first");
        } else if (FuelType.getSelectedItem().toString().equals(FUEL_CNG)) {
            QuantityLabel.setText("Quantity (kg)");
            Quantity.setHint("e.g. 2");
        } else {
            QuantityLabel.setText("Quantity (liters)");
            Quantity.setHint("e.g. 5");
        }
        updateEstimate();
    }

    /** Shows rate x quantity for the selected fuel. Safe to call at any time. */
    private void updateEstimate() {
        if (FuelType.getSelectedItemPosition() == 0) {
            EstimateRate.setText("Select a fuel type to see the rate");
            EstimatePrice.setText("—");
            return;
        }
        String fuel = FuelType.getSelectedItem().toString();
        EstimateRate.setText(FuelPricing.rupees(FuelPricing.rate(fuel))
                + " per " + FuelPricing.unitShort(fuel) + " · estimate only");

        double qty;
        try {
            qty = Double.parseDouble(Quantity.getText().toString().trim());
        } catch (NumberFormatException e) {
            qty = 0;
        }
        EstimatePrice.setText(qty > 0 ? FuelPricing.rupees(FuelPricing.estimate(fuel, qty)) : "—");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        FuelPricing.stop(ratesListener);
    }

    // 5.0 -> "5", 2.5 -> "2.5"
    static String formatQuantity(double q) {
        return q == Math.floor(q) ? String.valueOf((long) q) : String.valueOf(q);
    }

    private void setLoading(boolean loading) {
        Submit.setEnabled(!loading);
        Submit.setText(loading ? "Sending..." : editId == null ? "Request fuel" : "Update request");
    }

    private ArrayAdapter<String> makeAdapter(int arrayRes) {
        String[] items = getResources().getStringArray(arrayRes);
        return new ArrayAdapter<String>(this, R.layout.item_spinner, items) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                return tint((TextView) super.getView(position, convertView, parent), position);
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                return tint((TextView) super.getDropDownView(position, convertView, parent), position);
            }

            private View tint(TextView tv, int position) {
                tv.setTextColor(ContextCompat.getColor(getContext(),
                        position == 0 ? R.color.hint_text : R.color.primary_text));
                return tv;
            }
        };
    }
}