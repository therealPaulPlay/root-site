package com.paulplay.rootconnect;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.PendingIntentCompat;
import androidx.core.content.ContextCompat;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Monitors a geofence around the home of each product, notifications of a product are skipped while inside */
@CapacitorPlugin(
    name = "AtHomeDetection",
    permissions = {
        @Permission(alias = "location", strings = { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION }),
        @Permission(alias = "backgroundLocation", strings = { Manifest.permission.ACCESS_BACKGROUND_LOCATION })
    }
)
public class AtHomeDetectionPlugin extends Plugin {
    private static final String HOMES_PREFS = "root_at_home_detection"; // productId -> whether this device is at home
    private static final String LOCATIONS_PREFS = "root_at_home_detection_locations"; // productId -> "latitude,longitude"

    // Notifies the web app on state changes
    private final SharedPreferences.OnSharedPreferenceChangeListener changeListener = (prefs, key) -> notifyListeners("change", new JSObject());

    @Override
    public void load() {
        prefs(getContext(), HOMES_PREFS).registerOnSharedPreferenceChangeListener(changeListener);
    }

    @Override
    protected void handleOnDestroy() {
        prefs(getContext(), HOMES_PREFS).unregisterOnSharedPreferenceChangeListener(changeListener);
    }

    @Override
    protected void handleOnResume() {
        registerGeofences(getContext());
    }

    @PluginMethod
    public void enable(PluginCall call) {
        requestPermissionForAlias("location", call, "locationCallback");
    }

    @PermissionCallback
    private void locationCallback(PluginCall call) {
        // Android only allows requesting background access on its own
        requestPermissionForAlias("backgroundLocation", call, "backgroundLocationCallback");
    }

    // The current location becomes the product's home
    @SuppressLint("MissingPermission")
    @PermissionCallback
    private void backgroundLocationCallback(PluginCall call) {
        Context context = getContext();
        String productId = call.getString("productId");
        if (!hasPermissions(context)) {
            call.reject("Location permission denied", "PERMISSION");
            return;
        }
        LocationServices.getFusedLocationProviderClient(context)
            .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .onSuccessTask(location -> {
                String coordinates = location.getLatitude() + "," + location.getLongitude();
                prefs(context, LOCATIONS_PREFS).edit().putString(productId, coordinates).apply();
                prefs(context, HOMES_PREFS).edit().putBoolean(productId, true).apply();
                return addGeofence(context, productId, coordinates);
            })
            .addOnSuccessListener(unused -> call.resolve())
            .addOnFailureListener(e -> {
                remove(context, productId);
                call.reject("Location unavailable", e);
            });
    }

    @PluginMethod
    public void disable(PluginCall call) {
        remove(getContext(), call.getString("productId"));
        call.resolve();
    }

    @PluginMethod
    public void getState(PluginCall call) {
        Context context = getContext();
        String productId = call.getString("productId");
        boolean enabled = prefs(context, HOMES_PREFS).contains(productId);
        call.resolve(new JSObject().put("enabled", enabled).put("home", isAtHome(context, productId)));
    }

    private static void remove(Context context, String productId) {
        LocationServices.getGeofencingClient(context).removeGeofences(Collections.singletonList(productId));
        prefs(context, LOCATIONS_PREFS).edit().remove(productId).apply();
        prefs(context, HOMES_PREFS).edit().remove(productId).apply();
    }

    static boolean isAtHome(Context context, String productId) {
        // Location access was revoked, so the state is outdated
        if (!hasPermissions(context)) setHome(context, productId, false);
        return prefs(context, HOMES_PREFS).getBoolean(productId, false);
    }

    static void setHome(Context context, String productId, boolean home) {
        SharedPreferences homes = prefs(context, HOMES_PREFS);
        if (homes.contains(productId)) homes.edit().putBoolean(productId, home).apply();
    }

    // Also reports the current state of each geofence
    static Task<?> registerGeofences(Context context) {
        List<Task<Void>> tasks = new ArrayList<>();
        for (Map.Entry<String, ?> home : prefs(context, LOCATIONS_PREFS).getAll().entrySet()) {
            // Location access was revoked, turn at-home detection off
            if (!hasPermissions(context)) {
                remove(context, home.getKey());
                continue;
            }
            tasks.add(addGeofence(context, home.getKey(), (String) home.getValue())
                .addOnFailureListener(e -> setHome(context, home.getKey(), false)));
        }
        return Tasks.whenAllComplete(tasks);
    }

    @SuppressLint("MissingPermission")
    private static Task<Void> addGeofence(Context context, String productId, String coordinates) {
        String[] latLng = coordinates.split(",");
        Geofence geofence = new Geofence.Builder()
            .setRequestId(productId)
            .setCircularRegion(Double.parseDouble(latLng[0]), Double.parseDouble(latLng[1]), 150)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER | Geofence.GEOFENCE_TRANSITION_EXIT)
            .build();
        GeofencingRequest request = new GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER | GeofencingRequest.INITIAL_TRIGGER_EXIT)
            .addGeofence(geofence)
            .build();
        // Mutable, since the system adds the transition to the intent
        Intent intent = new Intent(context, AtHomeDetectionReceiver.class);
        PendingIntent pendingIntent = PendingIntentCompat.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT, true);
        return LocationServices.getGeofencingClient(context).addGeofences(request, pendingIntent);
    }

    // Geofencing needs precise location, and background access to work while the app is closed
    private static boolean hasPermissions(Context context) {
        return isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION)
            && (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || isGranted(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION));
    }

    private static boolean isGranted(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    private static SharedPreferences prefs(Context context, String name) {
        return context.getSharedPreferences(name, Context.MODE_PRIVATE);
    }
}
