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

import com.google.android.gms.tasks.Task;

import java.util.HashMap;
import java.util.Map;

public class RequestTowingHelp extends AppCompatActivity {

    // Value saved in Firebase (serviceType) for towing requests
    public static final String SERVICE_TOWING = "towing";

    // Things on the screen
    Spinner VehicleType, Issue;
    EditText VehicleModel, Plate, Location;
    Button Submit;

    SharedPreferences sp;
    String editId;       // null = new request, otherwise the id of the request being edited
    String buttonText;   // text shown on the Submit button

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_request_towing_help);

        sp = getSharedPreferences(ConstantSP.DataB, MODE_PRIVATE);

        // Step 1: connect the Java variables to the views in the XML
        VehicleType = findViewById(R.id.spnVehicleType);
        VehicleModel = findViewById(R.id.edtVehicleModel);
        Plate = findViewById(R.id.edtNumberPlate);
        Issue = findViewById(R.id.spnIssue);
        Location = findViewById(R.id.edtLocation);
        Submit = findViewById(R.id.btnSubmitRequest);

        findViewById(R.id.txtViewGarages).setOnClickListener(v ->
                startActivity(new Intent(this, GarageList.class)));

        // Step 2: fill the two dropdowns
        VehicleType.setAdapter(new PlaceholderAdapter(this, R.array.vehicle_types));
        Issue.setAdapter(new PlaceholderAdapter(this, R.array.towing_issues));

        // Step 3: fill the form if an order was sent to this screen.
        //   "Edit"          -> the order has a requestId, so we update that request
        //   "Request again" -> the order has no requestId, so we create a new request
        editId = getIntent().getStringExtra("requestId");

        if (getIntent().hasExtra("location")) {
            selectItem(VehicleType, getIntent().getStringExtra("vehicle"));
            VehicleModel.setText(getIntent().getStringExtra("model"));
            Plate.setText(NumberPlate.format(getIntent().getStringExtra("numberPlate")));
            selectItem(Issue, getIntent().getStringExtra("issue"));
            Location.setText(getIntent().getStringExtra("location"));
        }

        if (editId == null) {
            buttonText = "Request towing";
        } else {
            buttonText = "Update request";
        }
        Submit.setText(buttonText);

        // Step 4: buttons
        findViewById(R.id.txtBack).setOnClickListener(v -> finish());
        Submit.setOnClickListener(v -> saveRequest());
    }

    // Checks the form and saves the request in Firebase
    private void saveRequest() {

        // ----- Check every field, from top to bottom. If one is wrong, show a message and stop. -----
        if (VehicleType.getSelectedItemPosition() == 0) {
            Toast.makeText(this, "Select vehicle type", Toast.LENGTH_SHORT).show();
            return;
        }

        String model = VehicleModel.getText().toString().trim();
        if (model.length() < 2) {
            VehicleModel.setError("Enter the vehicle model");
            VehicleModel.requestFocus();
            return;
        }

        String plate = NumberPlate.clean(Plate.getText().toString());
        if (!NumberPlate.isValid(plate)) {
            Plate.setError("Enter a valid number plate, e.g. GJ01AB1234");
            Plate.requestFocus();
            return;
        }

        if (Issue.getSelectedItemPosition() == 0) {
            Toast.makeText(this, "Select the issue", Toast.LENGTH_SHORT).show();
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

        // New request -> make a new id. Editing -> keep the old id.
        String id;
        if (editId == null) {
            id = RequestRepository.newId();
        } else {
            id = editId;
        }

        Map<String, Object> request = new HashMap<>();
        request.put("vehicleType", VehicleType.getSelectedItem().toString());
        request.put("vehicleModel", model);
        request.put("numberPlate", plate);
        request.put("issue", Issue.getSelectedItem().toString());
        request.put("location", location);

        // These are only set once, when the request is created
        if (editId == null) {
            request.put("userId", userId);
            request.put("userName", sp.getString(ConstantSP.name, ""));
            request.put("userContact", sp.getString(ConstantSP.contact, ""));
            request.put("serviceType", SERVICE_TOWING);
        }

        // ----- Save in Firebase -----
        setButtonLoading(true);

        Task<Void> task;
        if (editId == null) {
            task = RequestRepository.create(id, request);   // new request
        } else {
            task = RequestRepository.update(id, request);   // edit old request
        }

        task.addOnSuccessListener(unused -> {
            if (editId == null) {
                Toast.makeText(this, "Request sent! Status: Pending", Toast.LENGTH_LONG).show();
                startActivity(new Intent(this, RequestHistory.class));
            } else {
                Toast.makeText(this, "Request updated", Toast.LENGTH_LONG).show();
            }
            finish();
        });

        task.addOnFailureListener(e -> {
            setButtonLoading(false);
            Toast.makeText(this, "Could not save request: " + e.getMessage(), Toast.LENGTH_LONG).show();
        });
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
}