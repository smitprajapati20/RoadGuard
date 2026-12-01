package com.app.roadguard;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class Dashboard extends AppCompatActivity {

    SharedPreferences sp;
    TextView WelcomeName;
    View CardServices, CardMyRequests, CardProfile, CardChangePassword, CardLogout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        sp = getSharedPreferences(ConstantSP.DataB, MODE_PRIVATE);

        if (sp.getString(ConstantSP.userid, "").isEmpty()) {
            goToLogin();
            return;
        }

        setContentView(R.layout.activity_dashboard);

        WelcomeName = findViewById(R.id.txtWelcomeName);
        CardServices = findViewById(R.id.cardServices);
        CardMyRequests = findViewById(R.id.cardMyRequest);
        CardProfile = findViewById(R.id.cardProfile);
        CardChangePassword = findViewById(R.id.cardChangePassword);
        CardLogout = findViewById(R.id.cardLogout);

        CardServices.setOnClickListener(v ->
                startActivity(new Intent(Dashboard.this, Services.class)));

        CardMyRequests.setOnClickListener(v ->
                startActivity(new Intent(Dashboard.this, RequestHistory.class)));

        CardProfile.setOnClickListener(v ->
                startActivity(new Intent(Dashboard.this, Profile.class)));

        CardChangePassword.setOnClickListener(v ->
                startActivity(new Intent(Dashboard.this, ChangePassword.class)));

        CardLogout.setOnClickListener(v ->
                new AlertDialog.Builder(Dashboard.this)
                        .setTitle("Log out")
                        .setMessage("Are you sure you want to log out?")
                        .setPositiveButton("Log out", (dialog, which) -> {
                            sp.edit().clear().apply();
                            goToLogin();
                        })
                        .setNegativeButton("Cancel", null)
                        .show());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (WelcomeName != null) {
            String name = sp.getString(ConstantSP.name, "");
            WelcomeName.setText(name.isEmpty() ? "Driver" : name);
        }
    }

    private void goToLogin() {
        Intent intent = new Intent(this, Login.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
