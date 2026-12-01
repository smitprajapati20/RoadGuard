package com.app.roadguard;

import com.app.roadguard.UserRepository;
import com.google.android.gms.tasks.Task;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ServerValue;

import java.util.HashMap;
import java.util.Map;

public class RequestRepository {

    public static final String PENDING = "pending";
    public static final String ASSIGNED = "assigned";
    public static final String COMPLETED = "completed";
    public static final String CANCELLED = "cancelled";

    public static DatabaseReference requests() {
        return UserRepository.users().getParent().child("requests");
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
}