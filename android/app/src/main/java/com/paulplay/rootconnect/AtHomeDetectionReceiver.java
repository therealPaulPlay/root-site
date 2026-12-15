package com.paulplay.rootconnect;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingEvent;

/** Receives the geofence transitions of AtHomeDetectionPlugin, also while the app is closed */
public class AtHomeDetectionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        GeofencingEvent event = GeofencingEvent.fromIntent(intent);
        // The system drops geofences on reboot (no event), and on errors like location being turned off
        if (event == null || event.hasError()) {
            PendingResult result = goAsync(); // Keeps the process alive until the geofences are registered
            AtHomeDetectionPlugin.registerGeofences(context).addOnCompleteListener(task -> result.finish());
            return;
        }

        boolean home = event.getGeofenceTransition() == Geofence.GEOFENCE_TRANSITION_ENTER;
        for (Geofence geofence : event.getTriggeringGeofences()) {
            AtHomeDetectionPlugin.setHome(context, geofence.getRequestId(), home);
        }
    }
}
