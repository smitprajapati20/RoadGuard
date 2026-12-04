package com.app.roadguard;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

public class Services extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_services);

        findViewById(R.id.txtBack).setOnClickListener(v -> finish());

        findViewById(R.id.cardBattery).setOnClickListener(v ->
                startActivity(new Intent(this, RequestBatteryHelp.class)));

        findViewById(R.id.cardFuel).setOnClickListener(v ->
                startActivity(new Intent(this, RequestFuelHelp.class)));

        findViewById(R.id.cardTowing).setOnClickListener(v ->
                startActivity(new Intent(this, RequestTowingHelp.class)));

        findViewById(R.id.cardVehicleSevice).setOnClickListener(v ->
                startActivity(new Intent(this, RequestVehicleService.class)));
    }
}