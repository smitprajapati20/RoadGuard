
package com.app.roadguard;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.tasks.Task;

import java.util.HashMap;
import java.util.Map;

public class RequestVehicleService extends AppCompatActivity {

    // Value saved in Firebase for vehicle service requests
    public static final String SERVICE_VEHICLE_SERVICE = "vehicle_service";

    // Screen views
    Spinner VehicleType, IssuedParts;
    EditText Plate, Location;
    Button Submit;

    SharedPreferences sp;

    String editId;
    String buttonText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_request_vehicle_service);

        // Handle status bar and navigation bar spacing
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());

            v.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    systemBars.bottom
            );

            return insets;
        });

        sp = getSharedPreferences(ConstantSP.DataB, MODE_PRIVATE);

        // Step 1: Connect Java variables with XML views
        VehicleType = findViewById(R.id.spnVehicleType);
        Plate = findViewById(R.id.edtNumberPlate);
        IssuedParts = findViewById(R.id.spnIssuedParts);
        Location = findViewById(R.id.edtLocation);
        Submit = findViewById(R.id.btnSubmitRequest);

        // Step 2: Set dropdown adapters
        VehicleType.setAdapter(
                new PlaceholderAdapter(this, R.array.vehicle_types)
        );

        IssuedParts.setAdapter(
                new PlaceholderAdapter(this, R.array.vehicle_service_parts)
        );

        // Step 3: Check whether this is a new or existing request
        editId = getIntent().getStringExtra("requestId");

        // Fill existing request details
        if (getIntent().hasExtra("location")) {

            selectItem(
                    VehicleType,
                    getIntent().getStringExtra("vehicle")
            );

            Plate.setText(
                    NumberPlate.format(
                            getIntent().getStringExtra("numberPlate")
                    )
            );

            selectItem(
                    IssuedParts,
                    getIntent().getStringExtra("issue")
            );

            Location.setText(
                    getIntent().getStringExtra("location")
            );
        }

        // Set button text according to request type
        if (editId == null) {
            buttonText = "Request Mechanic";
        } else {
            buttonText = "Update request";
        }

        Submit.setText(buttonText);

        // Step 4: Button click listeners
        findViewById(R.id.txtBack).setOnClickListener(v -> finish());

        Submit.setOnClickListener(v -> saveRequest());
    }

    // Step 5: Validate and save request in Firebase
    private void saveRequest() {

        // Validate vehicle type
        if (VehicleType.getSelectedItemPosition() == 0) {
            Toast.makeText(
                    this,
                    "Select vehicle type",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        // Validate number plate
        String plate = NumberPlate.clean(
                Plate.getText().toString()
        );

        if (!NumberPlate.isValid(plate)) {
            Plate.setError("Enter a valid number plate, e.g. GJ01AB1234");
            Plate.requestFocus();
            return;
        }

        // Validate vehicle part
        if (IssuedParts.getSelectedItemPosition() == 0) {
            Toast.makeText(
                    this,
                    "Select the vehicle part with an issue",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        // Validate location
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

        // Get logged-in user ID
        String userId = sp.getString(ConstantSP.userid, "");

        if (userId.isEmpty()) {
            Toast.makeText(
                    this,
                    "Session expired. Please log in again.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        // Generate a new ID or use the existing request ID
        String id;

        if (editId == null) {
            id = RequestRepository.newId();
        } else {
            id = editId;
        }

        // Prepare request data
        Map<String, Object> request = new HashMap<>();

        request.put(
                "vehicleType",
                VehicleType.getSelectedItem().toString()
        );

        request.put("numberPlate", plate);

        request.put(
                "issue",
                IssuedParts.getSelectedItem().toString()
        );

        request.put("location", location);

        // Add user details only when creating a new request
        if (editId == null) {

            request.put("userId", userId);

            request.put(
                    "userName",
                    sp.getString(ConstantSP.name, "")
            );

            request.put(
                    "userContact",
                    sp.getString(ConstantSP.contact, "")
            );

            request.put(
                    "serviceType",
                    SERVICE_VEHICLE_SERVICE
            );
        }

        // Save request in Firebase
        setButtonLoading(true);

        Task<Void> task;

        if (editId == null) {

            // Create new request
            task = RequestRepository.create(id, request);

        } else {

            // Update existing request
            task = RequestRepository.update(id, request);
        }

        task.addOnSuccessListener(unused -> {

            if (editId == null) {

                Toast.makeText(
                        this,
                        "Request sent! Status: Pending",
                        Toast.LENGTH_LONG
                ).show();

                startActivity(
                        new Intent(this, RequestHistory.class)
                );

            } else {

                Toast.makeText(
                        this,
                        "Request updated",
                        Toast.LENGTH_LONG
                ).show();
            }

            finish();
        });

        task.addOnFailureListener(e -> {

            setButtonLoading(false);

            Toast.makeText(
                    this,
                    "Could not save request: " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        });
    }

    // Select an item in the spinner using its text
    private void selectItem(Spinner spinner, String text) {

        if (text == null) {
            return;
        }

        for (int i = 0; i < spinner.getCount(); i++) {

            if (spinner.getItemAtPosition(i).toString().equals(text)) {

                spinner.setSelection(i);
                return;
            }
        }
    }

    // Disable submit button while Firebase is saving
    private void setButtonLoading(boolean loading) {

        if (loading) {

            Submit.setEnabled(false);
            Submit.setText("Sending...");

        } else {

            Submit.setEnabled(true);
            Submit.setText(buttonText);
        }
    }
}
