//
//package com.app.roadguard;
//
//import android.content.Intent;
//import android.content.SharedPreferences;
//import android.graphics.Typeface;
//import android.os.Bundle;
//import android.view.Gravity;
//import android.view.View;
//import android.widget.Button;
//import android.widget.LinearLayout;
//import android.widget.TextView;
//import android.widget.Toast;
//
//import androidx.activity.EdgeToEdge;
//import androidx.appcompat.app.AlertDialog;
//import androidx.appcompat.app.AppCompatActivity;
//
//import com.google.firebase.database.DataSnapshot;
//import com.google.firebase.database.DatabaseError;
//import com.google.firebase.database.DatabaseReference;
//import com.google.firebase.database.ValueEventListener;
//
//import java.text.SimpleDateFormat;
//import java.util.ArrayList;
//import java.util.Collections;
//import java.util.Date;
//import java.util.List;
//import java.util.Locale;
//
//public class RequestHistory extends AppCompatActivity {
//
//    DatabaseReference requests;
//    LinearLayout requestList;
//    TextView txtEmpty;
//    List<DataSnapshot> allRequests = new ArrayList<>();
//    ValueEventListener listener;
//
//    @Override
//    protected void onCreate(Bundle savedInstanceState) {
//        super.onCreate(savedInstanceState);
//        EdgeToEdge.enable(this);
//        setContentView(R.layout.activity_request_history);
//
//        SharedPreferences sp = getSharedPreferences(ConstantSP.DataB, MODE_PRIVATE);
//
//        requests = UserRepository.users().getParent().child("requests");
//        requestList = findViewById(R.id.requestList);
//        txtEmpty = findViewById(R.id.txtEmpty);
//
//        findViewById(R.id.txtBack).setOnClickListener(v -> finish());
//
//        String userId = sp.getString(ConstantSP.userid, "");
//
//        listener = new ValueEventListener() {
//            @Override
//            public void onDataChange(DataSnapshot snapshot) {
//                allRequests.clear();
//
//                for (DataSnapshot data : snapshot.getChildren()) {
//                    allRequests.add(data);
//                }
//
//                Collections.sort(allRequests, (a, b) ->
//                        Long.compare(getTime(b), getTime(a)));
//
//                showRequests();
//            }
//
//            @Override
//            public void onCancelled(DatabaseError error) {
//                Toast.makeText(RequestHistory.this,
//                        error.getMessage(), Toast.LENGTH_SHORT).show();
//            }
//        };
//
//        requests.orderByChild("userId").equalTo(userId)
//                .addValueEventListener(listener);
//    }
//
//    private long getTime(DataSnapshot data) {
//        Long time = data.child("createdAt").getValue(Long.class);
//        return time == null ? 0 : time;
//    }
//
//    private String get(DataSnapshot data, String key) {
//        return UserRepository.str(data, key);
//    }
//
//    private void showRequests() {
//        requestList.removeAllViews();
//
//        txtEmpty.setVisibility(allRequests.isEmpty() ? View.VISIBLE : View.GONE);
//
//        for (DataSnapshot data : allRequests) {
//            String status = get(data, "status");
//            String technician = get(data, "technicianName");
//            String phone = get(data, "technicianPhone");
//
//            LinearLayout card = new LinearLayout(this);
//            card.setOrientation(LinearLayout.VERTICAL);
//            card.setPadding(16, 16, 16, 16);
//            card.setBackgroundResource(R.drawable.bg_card);
//
//            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
//                    -1, -2);
//            cardParams.topMargin = 16;
//            requestList.addView(card, cardParams);
//
//            TextView txtStatus = new TextView(this);
//            txtStatus.setText("Status: " + status.toUpperCase());
//            txtStatus.setTextColor(getColor(R.color.selected_icon));
//            txtStatus.setTextSize(18);
////            txtStatus.setTypeface(null, 1);
//            txtStatus.setTypeface(null, Typeface.BOLD);
//
//            card.addView(txtStatus);
//
//            String details = RequestHelper.title(data)
//                    + "\nLocation: " + get(data, "location");
//
//            if (!get(data, "description").isEmpty()) {
//                details += "\nNote: " + get(data, "description");
//            }
//
//            if (!technician.isEmpty()) {
//                details += "\n\nTechnician: " + technician
//                        + "\nPhone: " + phone;
//            }
//
//            Long rating = data.child("rating").getValue(Long.class);
//
//            if (rating != null) {
//                details += "\n\nYour rating: " + rating + "/5";
//
//                if (!get(data, "comment").isEmpty()) {
//                    details += "\nComment: " + get(data, "comment");
//                }
//            }
//
//            Long created = getTime(data);
//            if (created > 0) {
//                details += "\n\nDate: " +
//                        new SimpleDateFormat("dd MMM yyyy, hh:mm a",
//                                Locale.getDefault()).format(new Date(created));
//            }
//
//            TextView txtDetails = new TextView(this);
//            txtDetails.setText(details);
//            txtDetails.setTextColor(getColor(R.color.primary_text));
//            txtDetails.setTextSize(15);
//            txtDetails.setLineSpacing(4, 1);
//            LinearLayout.LayoutParams detailParams =
//                    new LinearLayout.LayoutParams(-1, -2);
//            detailParams.topMargin = 12;
//            card.addView(txtDetails, detailParams);
//
//            String requestId = data.getKey();
//
//            if (status.equals("pending")) {
//                addButton(card, "Edit request", true, () -> {
//                    startActivity(RequestHelper.editIntent(this,data));
//                });
//
//                addButton(card, "Cancel request", false, () ->
//                        new AlertDialog.Builder(this)
//                                .setTitle("Cancel request")
//                                .setMessage("Do you want to cancel this request?")
//                                .setPositiveButton("Yes, cancel", (d, w) ->
//                                        requests.child(requestId).child("status")
//                                                .setValue("cancelled"))
//                                .setNegativeButton("No", null)
//                                .show());
//            }
//
//            if (status.equals("assigned")) {
//                addButton(card, "Service completed - give feedback", true, () ->
//                        startActivity(new Intent(this, Feedback.class)
//                                .putExtra("requestId", requestId)));
//            }
//        }
//    }
//
//    private void addButton(LinearLayout card, String text,
//                           boolean primary, Runnable action) {
//
//        Button button = new Button(this);
//
//        button.setText(text);
//        button.setAllCaps(false);
//        button.setTextSize(16);
//        button.setTypeface(null, Typeface.BOLD);
//        button.setTextColor(android.graphics.Color.WHITE);
//        button.setGravity(Gravity.CENTER);
//        button.setBackgroundResource(R.drawable.bg_primary_button);
//        button.setBackgroundTintList(null);
//        button.setPadding(8, 0, 8, 0);
//
//        int height = (int) (56 * getResources().getDisplayMetrics().density);
//
//        LinearLayout.LayoutParams params =
//                new LinearLayout.LayoutParams(-1, height);
//
//        params.topMargin = (int) (12 * getResources()
//                .getDisplayMetrics().density);
//
//        card.addView(button, params);
//        button.setOnClickListener(v -> action.run());
//    }
//
//    @Override
//    protected void onDestroy() {
//        super.onDestroy();
//        if (listener != null) {
//            requests.removeEventListener(listener);
//        }
//    }
//}


package com.app.roadguard;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class RequestHistory extends AppCompatActivity {

    private static final String[][] TECHNICIANS = {
            {"Rahul Sharma", "9876543210"},
            {"Amit Patel", "9876501234"},
            {"Suresh Kumar", "9898989898"},
            {"Imran Khan", "9123456780"}
    };
    private static final long ASSIGN_AFTER_MS = 60000;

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

//        requests = UserRepository.users().getParent().child("requests");
        requests = RequestRepository.requests();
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

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private void showRequests() {
        requestList.removeAllViews();
        txtEmpty.setVisibility(allRequests.isEmpty() ? View.VISIBLE : View.GONE);

        int fixedCardHeight = dp(64);

        for (DataSnapshot data : allRequests) {
            String status = get(data, "status");
            Long created = getTime(data);

            // Auto-assign demo technician if pending > 60s
            if (status.equals(RequestRepository.PENDING) && created > 0
                    && System.currentTimeMillis() - created > ASSIGN_AFTER_MS) {
                String[] t = TECHNICIANS[new Random().nextInt(TECHNICIANS.length)];
                Map<String, Object> m = new HashMap<>();
//                m.put("status", "assigned");
                m.put("technicianName", t[0]);
                m.put("technicianPhone", t[1]);
                RequestRepository.setStatus(data.getKey(), RequestRepository.ASSIGNED, m);
//                requests.child(data.getKey()).updateChildren(m);
            }

            // Uniform fixed-height horizontal card with title only
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(16), 0, dp(16), 0);
            card.setBackgroundResource(R.drawable.bg_card);
            card.setClickable(true);
            card.setFocusable(true);

            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, fixedCardHeight);
            cardParams.topMargin = dp(12);
            requestList.addView(card, cardParams);

            TextView txtTitle = new TextView(this);
            txtTitle.setText(RequestHelper.title(data));
            txtTitle.setTextColor(getColor(R.color.primary_text));
            txtTitle.setTextSize(16);
            txtTitle.setTypeface(null, Typeface.BOLD);
            txtTitle.setMaxLines(1);
            txtTitle.setEllipsize(TextUtils.TruncateAt.END);

            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            card.addView(txtTitle, titleParams);

            ImageView arrow = new ImageView(this);
            arrow.setImageResource(R.drawable.ic_chevron_right);
            arrow.setColorFilter(getColor(R.color.secondary_text));
            LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(dp(20), dp(20));
            arrowParams.setMarginStart(dp(12));
            card.addView(arrow, arrowParams);

            card.setOnClickListener(v -> showRequestDetailsDialog(data));
        }
    }

    private void showRequestDetailsDialog(DataSnapshot data) {
        String requestId = data.getKey();
        String status = get(data, "status");
        String technician = get(data, "technicianName");
        String phone = get(data, "technicianPhone");

        ScrollView scrollView = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(24), dp(20), dp(24), dp(12));
        scrollView.addView(container);

        TextView txtStatus = new TextView(this);
        txtStatus.setText("Status: " + status.toUpperCase());
        txtStatus.setTextColor(getColor(R.color.selected_icon));
        txtStatus.setTextSize(17);
        txtStatus.setTypeface(null, Typeface.BOLD);
        container.addView(txtStatus);

        StringBuilder details = new StringBuilder();
        details.append(RequestHelper.title(data))
                .append("\nLocation: ").append(get(data, "location"));

        if (!get(data, "description").isEmpty()) {
            details.append("\nNote: ").append(get(data, "description"));
        }

        if (!technician.isEmpty()) {
            details.append("\n\nTechnician: ").append(technician)
                    .append("\nPhone: ").append(phone);
        } else if (status.equals(RequestRepository.PENDING)) {
            details.append("\n\nA technician will be assigned soon.");
        }

        Long rating = data.child("rating").getValue(Long.class);
        if (rating != null) {
            details.append("\n\nYour rating: ").append(rating).append("/5");
            if (!get(data, "comment").isEmpty()) {
                details.append("\nComment: ").append(get(data, "comment"));
            }
        }

        long created = getTime(data);
        Long statusAtObj = data.child("statusUpdatedAt").getValue(Long.class);
        long statusAt = statusAtObj == null ? 0 : statusAtObj;

        if (created > 0) {
            details.append("\n\nRequested: ").append(formatTime(created));
        }
        // shown once the status has moved on from the moment of creation
        if (statusAt > created && !status.equals(RequestRepository.PENDING)) {
            details.append("\n").append(capitalize(status)).append(": ").append(formatTime(statusAt));
        }

        TextView txtDetails = new TextView(this);
        txtDetails.setText(details.toString());
        txtDetails.setTextColor(getColor(R.color.primary_text));
        txtDetails.setTextSize(15);
        txtDetails.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        detailParams.topMargin = dp(12);
        container.addView(txtDetails, detailParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Request Details")
                .setView(scrollView)
                .setNegativeButton("Close", null)
                .create();

        if (status.equals(RequestRepository.PENDING)) {
            addButton(container, "Edit request", () -> {
                dialog.dismiss();
                startActivity(RequestHelper.editIntent(this, data));
            });

            addButton(container, "Cancel request", () -> {
                dialog.dismiss();
                new AlertDialog.Builder(this)
                        .setTitle("Cancel request")
                        .setMessage("Do you want to cancel this request?")
                        .setPositiveButton("Yes, cancel", (d, w) ->
                                RequestRepository.setStatus(requestId, RequestRepository.CANCELLED, null))
//                                requests.child(requestId).child("status")
//                                        .setValue("cancelled"))
                        .setNegativeButton("No", null)
                        .show();
            });
        }

        if (status.equals(RequestRepository.ASSIGNED)) {
            addButton(container, "Service completed - give feedback", () -> {
                dialog.dismiss();
                startActivity(new Intent(this, Feedback.class)
                        .putExtra("requestId", requestId));
            });
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.drawable.bg_card);
        }
    }

    private void addButton(LinearLayout parent, String text, Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTypeface(null, Typeface.BOLD);
        button.setTextColor(android.graphics.Color.WHITE);
        button.setGravity(Gravity.CENTER);
        button.setBackgroundResource(R.drawable.bg_primary_button);
        button.setBackgroundTintList(null);
        button.setPadding(dp(8), 0, dp(8), 0);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        params.topMargin = dp(12);

        parent.addView(button, params);
        button.setOnClickListener(v -> action.run());
    }
    private String formatTime(long millis) {
        return new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                .format(new Date(millis));
    }

    private String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (listener != null) {
            requests.removeEventListener(listener);
        }
    }
}