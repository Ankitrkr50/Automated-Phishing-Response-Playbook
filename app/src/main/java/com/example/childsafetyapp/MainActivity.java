package com.example.childsafetyapp;

import android.Manifest;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CallLog;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.WorkRequest;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 123;
    private FusedLocationProviderClient fusedLocationProviderClient;
    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize Firebase Auth and Database
        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance().getReference();

        // Sign in with email and password
        signInWithEmailPassword();  // Replacing the anonymous sign-in method

        // Initialize FusedLocationProviderClient
        fusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(this);

        // Request necessary permissions
        requestPermissions();
    }

    private void signInWithEmailPassword() {
        // Use email/password for authentication
        mAuth.signInWithEmailAndPassword("test@example.com", "password123")
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        Log.d("AUTH", "Signed in with email as: " + user.getUid());
                        // After successful sign-in, initialize app features
                        initAppFeatures();
                    } else {
                        Log.e("AUTH", "Email sign-in failed: " + task.getException().getMessage());
                    }
                });
    }

    private void requestPermissions() {
        String[] permissions = {
                Manifest.permission.READ_SMS,
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        };

        if (!hasPermissions(permissions)) {
            ActivityCompat.requestPermissions(this, permissions, PERMISSION_REQUEST_CODE);
        } else {
            // Permissions already granted, proceed with functionality
            initAppFeatures();
        }
    }

    private boolean hasPermissions(String[] permissions) {
        for (String permission : permissions) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && allPermissionsGranted(grantResults)) {
                // All permissions granted
                initAppFeatures();
            } else {
                // Handle case where some permissions are denied
                Log.e("Permissions", "Some permissions are denied.");
            }
        }
    }

    private boolean allPermissionsGranted(int[] grantResults) {
        for (int result : grantResults) {
            if (result != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private void initAppFeatures() {
        // Initialize location services
        getLocation();

        // Call other features like reading SMS and call logs
        readSMSMessages();
        readCallLogs();

        // Schedule the DataSyncWorker to run periodically
        scheduleDataSyncWorker();
    }

    // Getting Location and sending to Firebase
    private void getLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationProviderClient.getLastLocation().addOnSuccessListener(location -> {
                if (location != null) {
                    double latitude = location.getLatitude();
                    double longitude = location.getLongitude();
                    Log.d("LOCATION", "Latitude: " + latitude + " Longitude: " + longitude);

                    // Send location data to Firebase
                    sendLocationToFirebase(latitude, longitude);
                }
            });
        } else {
            Log.d("LOCATION", "Location permission not granted");
        }
    }

    private void sendLocationToFirebase(double latitude, double longitude) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            DatabaseReference locationRef = mDatabase.child("users").child(user.getUid()).child("location");
            locationRef.setValue(new LocationData(latitude, longitude));
        }
    }

    // Reading SMS Messages and sending to Firebase
    private void readSMSMessages() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED) {
            Uri smsUri = Uri.parse("content://sms/inbox");
            Cursor cursor = getContentResolver().query(smsUri, null, null, null, null);

            if (cursor != null && cursor.moveToFirst()) {
                int bodyIndex = cursor.getColumnIndex("body");
                int addressIndex = cursor.getColumnIndex("address");

                if (bodyIndex != -1 && addressIndex != -1) {
                    do {
                        String messageBody = cursor.getString(bodyIndex);
                        String messageAddress = cursor.getString(addressIndex);
                        Log.d("SMS", "From: " + messageAddress + " Message: " + messageBody);

                        // Send SMS data to Firebase
                        sendSMSToFirebase(messageAddress, messageBody);
                    } while (cursor.moveToNext());
                }
            }
            if (cursor != null) {
                cursor.close();
            }
        } else {
            Log.d("SMS", "SMS permission not granted");
        }
    }

    private void sendSMSToFirebase(String address, String body) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            DatabaseReference smsRef = mDatabase.child("users").child(user.getUid()).child("sms");
            smsRef.push().setValue(new SMSData(address, body));
        }
    }

    // Reading Call Logs and sending to Firebase
    private void readCallLogs() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED) {
            Cursor cursor = getContentResolver().query(CallLog.Calls.CONTENT_URI, null, null, null, null);

            if (cursor != null && cursor.moveToFirst()) {
                int numberIndex = cursor.getColumnIndex(CallLog.Calls.NUMBER);
                int typeIndex = cursor.getColumnIndex(CallLog.Calls.TYPE);
                int dateIndex = cursor.getColumnIndex(CallLog.Calls.DATE);
                int durationIndex = cursor.getColumnIndex(CallLog.Calls.DURATION);

                if (numberIndex != -1 && typeIndex != -1 && dateIndex != -1 && durationIndex != -1) {
                    do {
                        String callNumber = cursor.getString(numberIndex);
                        String callType = cursor.getString(typeIndex);
                        String callDate = cursor.getString(dateIndex);
                        String callDuration = cursor.getString(durationIndex);

                        Log.d("CALL_LOG", "Number: " + callNumber + " Type: " + callType + " Date: " + callDate + " Duration: " + callDuration);

                        // Send call log data to Firebase
                        sendCallLogsToFirebase(callNumber, callType, callDate, callDuration);
                    } while (cursor.moveToNext());
                }
            }
            if (cursor != null) {
                cursor.close();
            }
        } else {
            Log.d("CALL_LOG", "Call log permission not granted");
        }
    }

    private void sendCallLogsToFirebase(String number, String type, String date, String duration) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            DatabaseReference callLogsRef = mDatabase.child("users").child(user.getUid()).child("call_logs");
            callLogsRef.push().setValue(new CallLogData(number, type, date, duration));
        }
    }

    // Schedule the DataSyncWorker to run periodically
    private void scheduleDataSyncWorker() {
        // Corrected work request for syncing data periodically (every 15 minutes)
        PeriodicWorkRequest syncRequest = new PeriodicWorkRequest.Builder(
                DataSyncWorker.class, 15, TimeUnit.MINUTES  // Set the sync interval as 15 minutes
        ).build();

        // Enqueue the periodic sync work
        WorkManager.getInstance(this).enqueue(syncRequest);
    }

    // Class to store location data
    public class LocationData {
        public double latitude;
        public double longitude;

        public LocationData(double latitude, double longitude) {
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    // Class to store SMS data
    public class SMSData {
        public String address;
        public String body;

        public SMSData(String address, String body) {
            this.address = address;
            this.body = body;
        }
    }

    // Class to store call log data
    public class CallLogData {
        public String number;
        public String type;
        public String date;
        public String duration;

        public CallLogData(String number, String type, String date, String duration) {
            this.number = number;
            this.type = type;
            this.date = date;
            this.duration = duration;
        }
    }
}
