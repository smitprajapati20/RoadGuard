package com.app.roadguard;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RequestVehicleService extends AppCompatActivity {

    public static final String SERVICE_VEHICLE_SERVICE = "vehicle_service";

    Spinner VehicleType, IssuedParts, TechnicianSpinner;
    EditText Plate, Location;
    Button Submit;
    SharedPreferences sp;

    String editId;
    String buttonText;

    ValueEventListener technicianListener;

    List<Technician> availableTechnicians = new ArrayList<>();
    boolean techniciansLoaded = false;

    private static class Technician {
        final String name;
        final String phone;

        Technician(String name, String phone) {
            this.name = name;
            this.phone = phone;
        }

        @Override
        public String toString() {
            return name + " - " + phone;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_request_vehicle_service);

        sp = getSharedPreferences(ConstantSP.DataB, MODE_PRIVATE);

        VehicleType = findViewById(R.id.spnVehicleType);
        Plate = findViewById(R.id.edtNumberPlate);
        IssuedParts = findViewById(R.id.spnIssuedParts);
        Location = findViewById(R.id.edtLocation);
        TechnicianSpinner = findViewById(R.id.spnTechnician);
        Submit = findViewById(R.id.btnSubmitRequest);

        VehicleType.setAdapter(
                new PlaceholderAdapter(this, R.array.vehicle_types)
        );

        IssuedParts.setAdapter(
                new PlaceholderAdapter(this, R.array.vehicle_service_parts)
        );

        editId = getIntent().getStringExtra("requestId");

        if (getIntent().hasExtra("location")) {

            selectItem(VehicleType, getIntent().getStringExtra("vehicle"));

            Plate.setText(
                    NumberPlate.format(
                            getIntent().getStringExtra("numberPlate")
                    )
            );

            selectItem(IssuedParts, getIntent().getStringExtra("issue"));

            Location.setText(
                    getIntent().getStringExtra("location")
            );
        }

        buttonText = editId == null
                ? "Request Mechanic"
                : "Update request";

        Submit.setText(buttonText);

        if (editId == null) {
            loadAvailableTechnicians();
        } else {
            TechnicianSpinner.setVisibility(View.GONE);
        }

        findViewById(R.id.txtBack).setOnClickListener(v -> finish());

        Submit.setOnClickListener(v -> saveRequest());
    }

    private void loadAvailableTechnicians() {

        Submit.setEnabled(false);
        TechnicianSpinner.setEnabled(false);

        technicianListener = new ValueEventListener() {

            @Override
            public void onDataChange(DataSnapshot snapshot) {

                availableTechnicians.clear();

                for (String[] item : RequestHistory.TECHNICIANS) {

                    boolean occupied = false;

                    for (DataSnapshot request : snapshot.getChildren()) {

                        String status = request.child("status")
                                .getValue(String.class);

                        String serviceType = request.child("serviceType")
                                .getValue(String.class);

                        String phone = request.child("technicianPhone")
                                .getValue(String.class);

                        boolean relevantService =
                                "battery".equals(serviceType)
                                        || SERVICE_VEHICLE_SERVICE.equals(serviceType);

                        if (RequestRepository.ASSIGNED.equals(status)
                                && relevantService
                                && item[1].equals(phone)) {

                            occupied = true;
                            break;
                        }
                    }

                    if (!occupied) {
                        availableTechnicians.add(
                                new Technician(item[0], item[1])
                        );
                    }
                }

                setTechnicianAdapter();

                techniciansLoaded = true;

                TechnicianSpinner.setEnabled(true);
                Submit.setEnabled(!availableTechnicians.isEmpty());

                if (availableTechnicians.isEmpty()) {

                    Toast.makeText(
                            RequestVehicleService.this,
                            "No technician is currently available.",
                            Toast.LENGTH_LONG
                    ).show();
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {

                techniciansLoaded = false;
                Submit.setEnabled(false);

                Toast.makeText(
                        RequestVehicleService.this,
                        "Could not load technicians: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        RequestRepository.requests()
                .addValueEventListener(technicianListener);
    }

    private void setTechnicianAdapter() {

        List<Technician> items = new ArrayList<>();

        items.add(null);
        items.addAll(availableTechnicians);

        ArrayAdapter<Technician> adapter =
                new ArrayAdapter<Technician>(
                        this,
                        R.layout.item_spinner,
                        items
                ) {

                    @Override
                    public View getView(
                            int position,
                            View convertView,
                            ViewGroup parent
                    ) {

                        return tint(
                                (TextView) super.getView(
                                        position,
                                        convertView,
                                        parent
                                ),
                                position
                        );
                    }

                    @Override
                    public View getDropDownView(
                            int position,
                            View convertView,
                            ViewGroup parent
                    ) {

                        return tint(
                                (TextView) super.getDropDownView(
                                        position,
                                        convertView,
                                        parent
                                ),
                                position
                        );
                    }

                    private View tint(TextView textView, int position) {

                        if (position == 0) {
                            textView.setText("Select technician");
                        }

                        textView.setTextColor(
                                ContextCompat.getColor(
                                        RequestVehicleService.this,
                                        position == 0
                                                ? R.color.hint_text
                                                : R.color.primary_text
                                )
                        );

                        return textView;
                    }
                };

        TechnicianSpinner.setAdapter(adapter);
        TechnicianSpinner.setSelection(0);
    }

    private void saveRequest() {

        if (VehicleType.getSelectedItemPosition() == 0) {

            Toast.makeText(
                    this,
                    "Select vehicle type",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        String plate = NumberPlate.clean(
                Plate.getText().toString()
        );

        if (!NumberPlate.isValid(plate)) {

            Plate.setError(
                    "Enter a valid number plate, e.g. GJ01AB1234"
            );

            Plate.requestFocus();
            return;
        }

        if (IssuedParts.getSelectedItemPosition() == 0) {

            Toast.makeText(
                    this,
                    "Select the vehicle part with an issue",
                    Toast.LENGTH_SHORT
            ).show();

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

        Technician selectedTechnician = null;

        if (editId == null) {

            if (!techniciansLoaded) {

                Toast.makeText(
                        this,
                        "Please wait while technicians are loading",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }

            if (TechnicianSpinner.getSelectedItemPosition() <= 0) {

                Toast.makeText(
                        this,
                        "Select an available technician",
                        Toast.LENGTH_SHORT
                ).show();

                return;
            }

            selectedTechnician =
                    (Technician) TechnicianSpinner.getSelectedItem();
        }

        String userId = sp.getString(ConstantSP.userid, "");

        if (userId.isEmpty()) {

            Toast.makeText(
                    this,
                    "Session expired. Please log in again.",
                    Toast.LENGTH_LONG
            ).show();

            return;
        }

        String id = editId == null
                ? RequestRepository.newId()
                : editId;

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

            request.put("serviceType", SERVICE_VEHICLE_SERVICE);

            request.put(
                    "technicianName",
                    selectedTechnician.name
            );

            request.put(
                    "technicianPhone",
                    selectedTechnician.phone
            );
        }

        setButtonLoading(true);

        final Technician technicianToAssign = selectedTechnician;

        if (editId == null) {

            RequestRepository.createVehicleServiceWithTechnician(
                            id,
                            request,
                            technicianToAssign.phone
                    )
                    .addOnSuccessListener(unused -> {

                        Toast.makeText(
                                this,
                                "Request sent! Technician assigned: "
                                        + technicianToAssign.name,
                                Toast.LENGTH_LONG
                        ).show();

                        startActivity(
                                new Intent(this, RequestHistory.class)
                        );

                        finish();
                    })
                    .addOnFailureListener(e -> {

                        setButtonLoading(false);

                        Toast.makeText(
                                this,
                                e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    });

        } else {

            RequestRepository.update(id, request)
                    .addOnSuccessListener(unused -> {

                        Toast.makeText(
                                this,
                                "Request updated",
                                Toast.LENGTH_LONG
                        ).show();

                        finish();
                    })
                    .addOnFailureListener(e -> {

                        setButtonLoading(false);

                        Toast.makeText(
                                this,
                                "Could not save request: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    });
        }
    }

    private void selectItem(Spinner spinner, String text) {

        if (text == null) return;

        for (int i = 0; i < spinner.getCount(); i++) {

            if (spinner.getItemAtPosition(i).toString().equals(text)) {

                spinner.setSelection(i);
                return;
            }
        }
    }

    private void setButtonLoading(boolean loading) {

        Submit.setEnabled(!loading);

        Submit.setText(
                loading ? "Sending..." : buttonText
        );
    }

    @Override
    protected void onDestroy() {

        super.onDestroy();

        if (technicianListener != null) {

            RequestRepository.requests()
                    .removeEventListener(technicianListener);
        }
    }
}