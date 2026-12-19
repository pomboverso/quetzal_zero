package com.rama.quetzal_zero.helpers;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.Toast;

import com.rama.quetzal_zero.R;

/** The permissions tui needs, and the screens where they are granted. */
public final class MusicPermissions {
    public static final int REQUEST_MEDIA = 42;
    public static final int REQUEST_ALL_FILES = 43;

    private MusicPermissions() {
    }

    public static boolean mediaGranted(Context c) {
        if (Build.VERSION.SDK_INT < 23) return true;
        String permission = Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE;
        return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static void requestMedia(Activity a) {
        if (Build.VERSION.SDK_INT < 23) return;
        String permission = Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE;
        a.requestPermissions(new String[]{permission}, REQUEST_MEDIA);
    }

    /** Needed from Android 11 to list music in every folder (and on the SD card). */
    public static boolean allFilesGranted() {
        return Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
    }

    public static void requestAllFiles(Activity a) {
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            a.startActivityForResult(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + a.getPackageName())), REQUEST_ALL_FILES);
        } catch (Exception e) {
            try {
                a.startActivityForResult(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION), REQUEST_ALL_FILES);
            } catch (Exception ignored) {
                Toast.makeText(a, R.string.toast_unable_open_settings, Toast.LENGTH_SHORT).show();
            }
        }
    }

    public static boolean notificationsGranted(Context c) {
        return Build.VERSION.SDK_INT < 33
                || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    public static void requestNotifications(Activity a) {
        if (Build.VERSION.SDK_INT >= 33) {
            a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_MEDIA);
        }
    }

    public static boolean backgroundAllowed(Context c) {
        if (Build.VERSION.SDK_INT < 23) return true;
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    public static void requestBackground(Activity a) {
        try {
            a.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        } catch (Exception e) {
            Toast.makeText(a, R.string.toast_unable_open_settings, Toast.LENGTH_SHORT).show();
        }
    }
}
