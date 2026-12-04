package com.app.roadguard;

import com.app.roadguard.UserRepository;
import com.google.android.gms.tasks.Task;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.Transaction;
import com.google.android.gms.tasks.TaskCompletionSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RequestRepository {

    public static final String PENDING = "pending";
    public static final String ASSIGNED = "assigned";
    public static final String COMPLETED = "completed";
    public static final String CANCELLED = "cancelled";

    public static DatabaseReference requests() {
        return UserRepository.users().getParent().child("requests");
    }

    public static Task<Void> createVehicleServiceWithTechnician(
            String id, Map<String, Object> fields, String technicianPhone) {

        TaskCompletionSource<Void> result = new TaskCompletionSource<>();

        requests().runTransaction(new Transaction.Handler() {
            @Override
            public Transaction.Result doTransaction(MutableData data) {

                for (MutableData existing : data.getChildren()) {

                    String status = existing.child("status").getValue(String.class);
                    String serviceType = existing.child("serviceType").getValue(String.class);
                    String assignedPhone = existing.child("technicianPhone").getValue(String.class);

                    boolean relevantService =
                            "battery".equals(serviceType)
                                    || "vehicle_service".equals(serviceType);

                    boolean activeAssignment = ASSIGNED.equals(status);
                    boolean sameTechnician = technicianPhone.equals(assignedPhone);

                    if (relevantService && activeAssignment && sameTechnician) {
                        return Transaction.abort();
                    }
                }

                Map<String, Object> request = new HashMap<>(fields);

                request.put("requestId", id);
                request.put("status", ASSIGNED);
                request.put("createdAt", System.currentTimeMillis());
                request.put("updatedAt", System.currentTimeMillis());
                request.put("statusUpdatedAt", System.currentTimeMillis());

                data.child(id).setValue(request);

                return Transaction.success(data);
            }

            @Override
            public void onComplete(DatabaseError error, boolean committed,
                                   DataSnapshot snapshot) {

                if (error != null) {
                    result.setException(error.toException());

                } else if (!committed) {
                    result.setException(new Exception(
                            "This technician is no longer available. Please select another technician."
                    ));

                } else {
                    result.setResult(null);
                }
            }
        });

        return result.getTask();
    }

    public static String newId() { return requests().push().getKey(); }

    // New request: status starts as pending
    public static Task<Void> create(String id, Map<String, Object> fields) {
        Map<String, Object> m = new HashMap<>(fields);
        m.put("requestId", id);
        m.put("status", PENDING);
        m.put("createdAt", ServerValue.TIMESTAMP);
        m.put("updatedAt", ServerValue.TIMESTAMP);
        m.put("statusUpdatedAt", ServerValue.TIMESTAMP);
        return requests().child(id).setValue(m);
    }

    // Edit form fields (status untouched)
    public static Task<Void> update(String id, Map<String, Object> fields) {
        Map<String, Object> m = new HashMap<>(fields);
        m.put("updatedAt", ServerValue.TIMESTAMP);
        return requests().child(id).updateChildren(m);
    }

    // Change status in one atomic write; extra may be null
    public static Task<Void> setStatus(String id, String status, Map<String, Object> extra) {
        Map<String, Object> m = extra == null ? new HashMap<>() : new HashMap<>(extra);
        m.put("status", status);
        m.put("statusUpdatedAt", ServerValue.TIMESTAMP);
        m.put("updatedAt", ServerValue.TIMESTAMP);
        return requests().child(id).updateChildren(m);
    }

    // Told back by changeStatus(). currentStatus = the status the request has in Firebase right now.
    public interface StatusCallback {
        void onResult(boolean changed, String currentStatus);
    }

    /**
     * Changes the status ONLY IF the request currently has one of the allowed statuses.
     * The check and the change happen together in Firebase (a transaction), so a screen that
     * shows an old status can never cancel or resolve a request that has already moved on.
     */
    public static void changeStatus(String id, String newStatus, List<String> allowedFrom,
                                    Map<String, Object> extra, StatusCallback callback) {
        requests().child(id).child("status").runTransaction(new Transaction.Handler() {
            @Override
            public Transaction.Result doTransaction(MutableData data) {
                String now = data.getValue(String.class);
                if (now == null) {
                    return Transaction.success(data);   // not loaded yet: Firebase calls us again with the real value
                }
                if (!allowedFrom.contains(now)) {
                    return Transaction.abort();
                }
                data.setValue(newStatus);
                return Transaction.success(data);
            }

            @Override
            public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {
                String now = snapshot == null ? null : snapshot.getValue(String.class);
                if (error != null || !committed || !newStatus.equals(now)) {
                    callback.onResult(false, now == null ? "" : now);
                    return;
                }
                setStatus(id, newStatus, extra);   // timestamps and extra fields
                callback.onResult(true, newStatus);
            }
        });
    }
}