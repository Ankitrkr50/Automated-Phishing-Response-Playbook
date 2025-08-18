package com.example.childsafetyapp;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.provider.CallLog;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;

public class DataSyncWorker extends Worker {

    private DatabaseReference database;
    private FirebaseAuth auth;
    private FusedLocationProviderClient fusedLocationClient;

    public DataSyncWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
        // Initialize Firebase Auth and Database Reference
        auth = FirebaseAuth.getInstance();
        database = FirebaseDatabase.getInstance().getReference("users");
        // Initialize Location Services
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(context);
    }

    @NonNull
    @Override
    public Result doWork() {
        // Get authenticated user's UID
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            String uid = currentUser.getUid();
            try {
                syncLocation(uid);  // Sync location data
            } catch (SecurityException e) {
                Log.e("DataSyncWorker", "Location permission denied", e);
                return Result.failure();
            }
            syncCallLogs(uid);  // Sync call logs data
        }

        // Return success indicating the task was completed
        return Result.success();
    }

    private void syncLocation(String uid) throws SecurityException {
        // Check if location permissions are granted
        if (ContextCompat.checkSelfPermission(getApplicationContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(getApplicationContext(), Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.getLastLocation().addOnSuccessListener(new OnSuccessListener<Location>() {
                @Override
                public void onSuccess(Location location) {
                    if (location != null) {
                        Map<String, Object> locationData = new HashMap<>();
                        locationData.put("latitude", location.getLatitude());
                        locationData.put("longitude", location.getLongitude());

                        // Save location data to Firebase under the user's UID
                        database.child(uid).child("location").setValue(locationData)
                                .addOnSuccessListener(aVoid -> Log.d("DataSyncWorker", "Location data synced successfully"))
                                .addOnFailureListener(e -> Log.d("DataSyncWorker", "Failed to sync location data", e));
                    } else {
                        Log.d("DataSyncWorker", "No location available");
                    }
                }
            });
        } else {
            Log.e("DataSyncWorker", "Location permissions not granted.");
            throw new SecurityException("Location permissions not granted");
        }
    }

    private void syncCallLogs(String uid) {
        // Check if call log permissions are granted
        if (ContextCompat.checkSelfPermission(getApplicationContext(), Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            Log.e("DataSyncWorker", "Call log permission not granted.");
            return;
        }

        // Query the call logs
        Cursor cursor = getApplicationContext().getContentResolver().query(
                CallLog.Calls.CONTENT_URI,
                null, // retrieve all columns
                null, // no selection
                null, // no selection args
                CallLog.Calls.DATE + " DESC" // order by date, newest first
        );

        if (cursor != null && cursor.moveToFirst()) {
            // Create a map to store all call logs
            Map<String, Object> callLogs = new HashMap<>();

            int numberIndex = cursor.getColumnIndex(CallLog.Calls.NUMBER);
            int typeIndex = cursor.getColumnIndex(CallLog.Calls.TYPE);
            int dateIndex = cursor.getColumnIndex(CallLog.Calls.DATE);
            int durationIndex = cursor.getColumnIndex(CallLog.Calls.DURATION);

            int logCount = 1; // To distinguish each call log entry

            // Iterate through the call logs and store them in the map
            do {
                String callNumber = cursor.getString(numberIndex);
                String callType = cursor.getString(typeIndex);
                String callDate = cursor.getString(dateIndex);
                String callDuration = cursor.getString(durationIndex);

                Map<String, Object> callLog = new HashMap<>();
                callLog.put("number", callNumber);
                callLog.put("type", callType);
                callLog.put("date", callDate);
                callLog.put("duration", callDuration);

                // Add each call log to the callLogs map with a unique key
                callLogs.put("callLog" + logCount, callLog);
                logCount++;
            } while (cursor.moveToNext());

            cursor.close();

            // Save the retrieved call logs to Firebase under the user's UID
            database.child(uid).child("call_logs").setValue(callLogs)
                    .addOnSuccessListener(aVoid -> Log.d("DataSyncWorker", "Call logs synced successfully"))
                    .addOnFailureListener(e -> Log.d("DataSyncWorker", "Failed to sync call logs", e));

        } else {
            Log.d("DataSyncWorker", "No call logs found");
        }
    }
}
