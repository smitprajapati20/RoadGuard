package com.app.roadguard;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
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
import com.google.firebase.database.Query;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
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
            {"Imran Khan", "9123456780"},
            {"Karan Mehta", "9876123450"},
            {"Vishal Shah", "9812345670"},
            {"Rohit Verma", "9901234567"},
            {"Deepak Joshi", "9823456710"},
            {"Arjun Desai", "9765432108"},
            {"Nikhil Patel", "9890123456"}
    };
    private static final long ASSIGN_AFTER_MS = 60000;

    DatabaseReference requests;
    Query query;
    LinearLayout requestList;
    TextView txtEmpty;
    List<DataSnapshot> allRequests = new ArrayList<>();
    ValueEventListener listener;

    // Status filter (buttons are built in showFilters())
    private static final String[] FILTER_KEYS = {"all", "pending", "assigned", "completed", "cancelled"};
    private static final String[] FILTER_NAMES = {"All", "Pending", "Assigned", "Completed", "Cancelled"};
    String filter = "all";
    LinearLayout filterRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_request_history);

        SharedPreferences sp = getSharedPreferences(ConstantSP.DataB, MODE_PRIVATE);

        requests = RequestRepository.requests();
        requestList = findViewById(R.id.requestList);
        txtEmpty = findViewById(R.id.txtEmpty);
        filterRow = findViewById(R.id.filterRow);

        findViewById(R.id.txtBack).setOnClickListener(v -> finish());

        String userId = sp.getString(ConstantSP.userid, "");

        listener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                allRequests.clear();

                for (DataSnapshot data : snapshot.getChildren()) {
                    allRequests.add(data);
                }

                // Newest first. Requests are then grouped under one date header per day.
                Collections.sort(allRequests, (a, b) ->
                        Long.compare(getTime(b), getTime(a)));

                showRequests();
                autoAssignDemo();
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(RequestHistory.this,
                        error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        query = requests.orderByChild("userId").equalTo(userId);
        query.addValueEventListener(listener);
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

    // ---------------------------------------------------------------- date helpers

    private String dayKey(long millis) {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(millis));
    }

    /** "Today, 01 Dec 2026" / "Yesterday, 30 Nov 2026" / "Sunday, 29 Nov 2026" */
    private String dayLabel(long millis) {
        if (millis <= 0) return "Date unavailable";

        String key = dayKey(millis);
        String full = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date(millis));

        Calendar cal = Calendar.getInstance();
        String today = dayKey(cal.getTimeInMillis());
        cal.add(Calendar.DAY_OF_YEAR, -1);
        String yesterday = dayKey(cal.getTimeInMillis());

        if (key.equals(today)) return "Today, " + full;
        if (key.equals(yesterday)) return "Yesterday, " + full;
        return new SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(new Date(millis));
    }

    private String formatTime(long millis) {
        return new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                .format(new Date(millis));
    }

    private String formatClock(long millis) {
        return new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date(millis));
    }

    private String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ---------------------------------------------------------------- list

    /**
     * Demo: assign a technician to requests that stayed pending for over 60 seconds.
     * Runs after the list is drawn. The write goes through RequestRepository, so the
     * status and its timestamps are set by the server.
     */
    private void autoAssignDemo() {
        for (DataSnapshot data : allRequests) {
            long created = getTime(data);
            if (get(data, "status").equals(RequestRepository.PENDING) && created > 0
                    && System.currentTimeMillis() - created > ASSIGN_AFTER_MS) {
                Map<String, Object> m = new HashMap<>();

                if (RequestHelper.isFuel(data)) {
                    // Fuel: the brand was already assigned when the request was made. Nothing to add.
                } else if (RequestHelper.isTowing(data)) {
                    // Towing: assign a garage (random for now, see Garages.random())
                    Garages.Garage garage = Garages.random();
                    m.put("garageName", garage.name);
                    m.put("garagePhone", garage.phone);
                    m.put("garageAddress", garage.address);
                    m.put("garageLat", garage.lat);
                    m.put("garageLng", garage.lng);
                } else {
                    // Battery: assign a technician
                    String[] t = TECHNICIANS[new Random().nextInt(TECHNICIANS.length)];
                    m.put("technicianName", t[0]);
                    m.put("technicianPhone", t[1]);
                }
                RequestRepository.setStatus(data.getKey(), RequestRepository.ASSIGNED, m);
            }
        }
    }

    // ---------------------------------------------------------------- status filter

    private int count(String key) {
        int n = 0;
        for (DataSnapshot d : allRequests) {
            if (key.equals("all") || get(d, "status").equals(key)) n++;
        }
        return n;
    }

    /** One button per status, with a count. The selected one is filled. */
    private void showFilters() {
        filterRow.removeAllViews();
        for (int i = 0; i < FILTER_KEYS.length; i++) {
            String key = FILTER_KEYS[i];
            boolean on = key.equals(filter);

            TextView chip = new TextView(this);
            chip.setText(FILTER_NAMES[i] + " (" + count(key) + ")");
            chip.setTextSize(14);
            chip.setTypeface(null, Typeface.BOLD);
            chip.setPadding(dp(16), dp(10), dp(16), dp(10));
            chip.setBackgroundResource(on ? R.drawable.bg_primary_button : R.drawable.bg_card);
            chip.setTextColor(getColor(on ? R.color.button_text : R.color.primary_text));

            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            p.setMarginEnd(dp(8));
            filterRow.addView(chip, p);

            chip.setOnClickListener(v -> {
                filter = key;
                showRequests();
            });
        }
    }

    private void showRequests() {
        requestList.removeAllViews();
        showFilters();

        // only the requests that match the selected status
        List<DataSnapshot> shown = new ArrayList<>();
        for (DataSnapshot d : allRequests) {
            if (filter.equals("all") || get(d, "status").equals(filter)) shown.add(d);
        }

        txtEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        txtEmpty.setText(allRequests.isEmpty()
                ? "No requests yet\nYour battery and fuel requests will appear here."
                : "No " + filter + " requests\nTry another filter.");

        String lastGroup = null;

        for (DataSnapshot data : shown) {
            long created = getTime(data);
            String group = created > 0 ? dayKey(created) : "none";

            // New day: add a visible date header
            if (!group.equals(lastGroup)) {
                TextView header = new TextView(this);
                header.setText(dayLabel(created));
                header.setTextColor(getColor(R.color.secondary_text));
                header.setTextSize(13);
                header.setTypeface(null, Typeface.BOLD);

                LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                headerParams.topMargin = lastGroup == null ? dp(4) : dp(24);
                requestList.addView(header, headerParams);
                lastGroup = group;
            }

            String status = get(data, "status");

            // Card: title on top, "time - status - estimated price" underneath
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setBackgroundResource(R.drawable.bg_card);
            card.setClickable(true);
            card.setFocusable(true);

            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            cardParams.topMargin = dp(10);
            requestList.addView(card, cardParams);

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            card.addView(texts, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView txtTitle = new TextView(this);
            txtTitle.setText(RequestHelper.title(data));
            txtTitle.setTextColor(getColor(R.color.primary_text));
            txtTitle.setTextSize(16);
            txtTitle.setTypeface(null, Typeface.BOLD);
            txtTitle.setMaxLines(1);
            txtTitle.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(txtTitle);

            StringBuilder sub = new StringBuilder();
            if (created > 0) sub.append(formatClock(created)).append("  \u00B7  ");
            sub.append(capitalize(status));
            if (RequestHelper.isFuel(data) && !RequestHelper.price(data).isEmpty()) {
                sub.append("  \u00B7  Est. ").append(RequestHelper.price(data));
            }

            TextView txtSub = new TextView(this);
            txtSub.setText(sub.toString());
            txtSub.setTextColor(getColor(R.color.secondary_text));
            txtSub.setTextSize(13);
            txtSub.setMaxLines(1);
            txtSub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            subParams.topMargin = dp(4);
            texts.addView(txtSub, subParams);

            // Towing: one-tap call to the assigned garage, straight from the list
            String garagePhone = get(data, "garagePhone");
            if (RequestHelper.isTowing(data) && status.equals(RequestRepository.ASSIGNED) && !garagePhone.isEmpty()) {
                ImageView call = new ImageView(this);
                call.setImageResource(R.drawable.ic_phone);
                call.setColorFilter(getColor(R.color.selected_icon));
                call.setBackgroundResource(R.drawable.bg_icon_tile);
                call.setPadding(dp(10), dp(10), dp(10), dp(10));
                call.setContentDescription("Call " + get(data, "garageName"));
                LinearLayout.LayoutParams callParams = new LinearLayout.LayoutParams(dp(40), dp(40));
                callParams.setMarginStart(dp(12));
                card.addView(call, callParams);
                call.setOnClickListener(v -> dial(garagePhone));
            }

            ImageView arrow = new ImageView(this);
            arrow.setImageResource(R.drawable.ic_chevron_right);
            arrow.setColorFilter(getColor(R.color.secondary_text));
            LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(dp(20), dp(20));
            arrowParams.setMarginStart(dp(12));
            card.addView(arrow, arrowParams);

            card.setOnClickListener(v -> showRequestDetailsDialog(data));
        }
    }

    // ---------------------------------------------------------------- details dialog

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

        if (!get(data, "vehicleModel").isEmpty()) {
            details.append("\nVehicle model: ").append(get(data, "vehicleModel"));
        }
        if (!get(data, "numberPlate").isEmpty()) {
            details.append("\nNumber plate: ").append(NumberPlate.format(get(data, "numberPlate")));
        }
        if (RequestHelper.isFuel(data) && !RequestHelper.price(data).isEmpty()) {
            details.append("\nEstimated price: ").append(RequestHelper.price(data))
                    .append(" (").append(RequestHelper.rate(data)).append(")");
        }

        if (RequestHelper.isFuel(data) && !get(data, "assignedBrand").isEmpty()) {
            details.append("\nAssigned brand: ").append(get(data, "assignedBrand"));
        }

        if (!technician.isEmpty()) {
            details.append("\n\nTechnician: ").append(technician)
                    .append("\nPhone: ").append(phone);
        } else if (!get(data, "garageName").isEmpty()) {
            details.append("\n\nGarage: ").append(get(data, "garageName"))
                    .append("\nPhone: ").append(get(data, "garagePhone"))
                    .append("\nAddress: ").append(get(data, "garageAddress"));
        } else if (status.equals(RequestRepository.PENDING)) {
            if (RequestHelper.isFuel(data)) {
                details.append("\n\nYour fuel is reserved. Delivery will be arranged soon.");
            } else if (RequestHelper.isTowing(data)) {
                details.append("\n\nA garage will be assigned soon.");
            } else {
                details.append("\n\nA technician will be assigned soon.");
            }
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

        // Contact the assigned towing garage (opens the dialer)
        String garagePhone = get(data, "garagePhone");
        if (RequestHelper.isTowing(data) && status.equals(RequestRepository.ASSIGNED) && !garagePhone.isEmpty()) {
            addButton(container, "Call " + get(data, "garageName"), () -> dial(garagePhone));
        }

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
        }

        // Assigned: the user can close it as resolved
        if (status.equals(RequestRepository.ASSIGNED)) {
            addButton(container, "Mark as resolved", () -> {
                dialog.dismiss();
                resolveRequest(requestId);
            });
        }

        // Cancel: while pending or assigned
        if (status.equals(RequestRepository.PENDING) || status.equals(RequestRepository.ASSIGNED)) {
            addButton(container, "Cancel request", () -> {
                dialog.dismiss();
                cancelRequest(requestId, data);
            });
        }

        // Resolved but not rated yet
        if (status.equals(RequestRepository.COMPLETED) && data.child("rating").getValue(Long.class) == null) {
            addButton(container, "Rate this service", () -> {
                dialog.dismiss();
                startActivity(new Intent(this, Feedback.class).putExtra("requestId", requestId));
            });
        }

        if (status.equals(RequestRepository.COMPLETED) || status.equals(RequestRepository.CANCELLED)) {
            addButton(container, "Request again", () -> {
                dialog.dismiss();
                startActivity(RequestHelper.againIntent(this, data));
            });
        }

        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.drawable.bg_card);
        }
    }

    // ---------------------------------------------------------------- cancel / resolve

    private void cancelRequest(String requestId, DataSnapshot data) {
        new AlertDialog.Builder(this)
                .setTitle("Cancel request")
                .setMessage("Do you want to cancel this request?")
                .setPositiveButton("Yes, cancel", (d, w) -> {
                    Map<String, Object> extra = new HashMap<>();
                    extra.put("cancelledAt", ServerValue.TIMESTAMP);
                    extra.put("cancelledBy", "user");

                    RequestRepository.changeStatus(requestId, RequestRepository.CANCELLED,
                            Arrays.asList(RequestRepository.PENDING, RequestRepository.ASSIGNED), extra,
                            (changed, now) -> {
                                if (changed) {
                                    if (RequestHelper.isFuel(data)) {
                                        FuelStock.release(data);   // give the reserved fuel back to the brand
                                    }
                                    Toast.makeText(this, "Request cancelled", Toast.LENGTH_SHORT).show();
                                } else {
                                    Toast.makeText(this, "This request is already " + now + " and cannot be cancelled.",
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton("No", null)
                .show();
    }

    private void resolveRequest(String requestId) {
        new AlertDialog.Builder(this)
                .setTitle("Mark as resolved")
                .setMessage("Has your problem been resolved?")
                .setPositiveButton("Yes, resolved", (d, w) -> {
                    Map<String, Object> extra = new HashMap<>();
                    extra.put("resolvedAt", ServerValue.TIMESTAMP);
                    extra.put("resolvedBy", "user");

                    RequestRepository.changeStatus(requestId, RequestRepository.COMPLETED,
                            Arrays.asList(RequestRepository.ASSIGNED), extra, (changed, now) -> {
                                if (!changed) {
                                    Toast.makeText(this, "This request is already " + now + ".", Toast.LENGTH_LONG).show();
                                    return;
                                }
                                // the rating is optional
                                new AlertDialog.Builder(this)
                                        .setTitle("Marked as resolved")
                                        .setMessage("Would you like to rate this service?")
                                        .setPositiveButton("Rate now", (d2, w2) -> startActivity(
                                                new Intent(this, Feedback.class).putExtra("requestId", requestId)))
                                        .setNegativeButton("Skip", null)
                                        .show();
                            });
                })
                .setNegativeButton("No", null)
                .show();
    }

    /** Opens the phone dialer with the number filled in (no permission needed). */
    private void dial(String phone) {
        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone)));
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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (query != null && listener != null) {
            query.removeEventListener(listener);
        }
    }
}