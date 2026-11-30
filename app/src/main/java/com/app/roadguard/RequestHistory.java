
package com.app.roadguard;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RequestHistory extends AppCompatActivity {

    DatabaseReference requests;
    LinearLayout requestList;
    TextView txtEmpty;
    List<DataSnapshot> allRequests = new ArrayList<>();
    ValueEventListener listener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_request_history);

        SharedPreferences sp = getSharedPreferences(ConstantSP.DataB, MODE_PRIVATE);

        requests = UserRepository.users().getParent().child("requests");
        requestList = findViewById(R.id.requestList);
        txtEmpty = findViewById(R.id.txtEmpty);

        findViewById(R.id.txtBack).setOnClickListener(v -> finish());

        String userId = sp.getString(ConstantSP.userid, "");

        listener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                allRequests.clear();

                for (DataSnapshot data : snapshot.getChildren()) {
                    allRequests.add(data);
                }

                Collections.sort(allRequests, (a, b) ->
                        Long.compare(getTime(b), getTime(a)));

                showRequests();
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(RequestHistory.this,
                        error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        requests.orderByChild("userId").equalTo(userId)
                .addValueEventListener(listener);
    }

    private long getTime(DataSnapshot data) {
        Long time = data.child("createdAt").getValue(Long.class);
        return time == null ? 0 : time;
    }

    private String get(DataSnapshot data, String key) {
        return UserRepository.str(data, key);
    }

    private void showRequests() {
        requestList.removeAllViews();

        txtEmpty.setVisibility(allRequests.isEmpty() ? View.VISIBLE : View.GONE);

        for (DataSnapshot data : allRequests) {
            String status = get(data, "status");
            String technician = get(data, "technicianName");
            String phone = get(data, "technicianPhone");

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(16, 16, 16, 16);
            card.setBackgroundResource(R.drawable.bg_card);

            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    -1, -2);
            cardParams.topMargin = 16;
            requestList.addView(card, cardParams);

            TextView txtStatus = new TextView(this);
            txtStatus.setText("Status: " + status.toUpperCase());
            txtStatus.setTextColor(getColor(R.color.selected_icon));
            txtStatus.setTextSize(18);
//            txtStatus.setTypeface(null, 1);
            txtStatus.setTypeface(null, Typeface.BOLD);

            card.addView(txtStatus);

            String details = get(data, "vehicleType") + " - " + get(data, "issue")
                    + "\nLocation: " + get(data, "location");

            if (!get(data, "description").isEmpty()) {
                details += "\nNote: " + get(data, "description");
            }

            if (!technician.isEmpty()) {
                details += "\n\nTechnician: " + technician
                        + "\nPhone: " + phone;
            }

            Long rating = data.child("rating").getValue(Long.class);

            if (rating != null) {
                details += "\n\nYour rating: " + rating + "/5";

                if (!get(data, "comment").isEmpty()) {
                    details += "\nComment: " + get(data, "comment");
                }
            }

            Long created = getTime(data);
            if (created > 0) {
                details += "\n\nDate: " +
                        new SimpleDateFormat("dd MMM yyyy, hh:mm a",
                                Locale.getDefault()).format(new Date(created));
            }

            TextView txtDetails = new TextView(this);
            txtDetails.setText(details);
            txtDetails.setTextColor(getColor(R.color.primary_text));
            txtDetails.setTextSize(15);
            txtDetails.setLineSpacing(4, 1);
            LinearLayout.LayoutParams detailParams =
                    new LinearLayout.LayoutParams(-1, -2);
            detailParams.topMargin = 12;
            card.addView(txtDetails, detailParams);

            String requestId = data.getKey();

            if (status.equals("pending")) {
                addButton(card, "Edit request", true, () -> {
                    startActivity(new Intent(this, RequestBatteryHelp.class)
                            .putExtra("requestId", requestId)
                            .putExtra("vehicle", get(data, "vehicleType"))
                            .putExtra("issue", get(data, "issue"))
                            .putExtra("description", get(data, "description"))
                            .putExtra("location", get(data, "location")));
                });

                addButton(card, "Cancel request", false, () ->
                        new AlertDialog.Builder(this)
                                .setTitle("Cancel request")
                                .setMessage("Do you want to cancel this request?")
                                .setPositiveButton("Yes, cancel", (d, w) ->
                                        requests.child(requestId).child("status")
                                                .setValue("cancelled"))
                                .setNegativeButton("No", null)
                                .show());
            }

            if (status.equals("assigned")) {
                addButton(card, "Service completed - give feedback", true, () ->
                        startActivity(new Intent(this, Feedback.class)
                                .putExtra("requestId", requestId)));
            }
        }
    }

    private void addButton(LinearLayout card, String text,
                           boolean primary, Runnable action) {

        Button button = new Button(this);

        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(16);
        button.setTypeface(null, Typeface.BOLD);
        button.setTextColor(android.graphics.Color.WHITE);
        button.setGravity(Gravity.CENTER);
        button.setBackgroundResource(R.drawable.bg_primary_button);
        button.setBackgroundTintList(null);
        button.setPadding(8, 0, 8, 0);

        int height = (int) (56 * getResources().getDisplayMetrics().density);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, height);

        params.topMargin = (int) (12 * getResources()
                .getDisplayMetrics().density);

        card.addView(button, params);
        button.setOnClickListener(v -> action.run());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (listener != null) {
            requests.removeEventListener(listener);
        }
    }
}
