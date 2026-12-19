package com.rama.quetzal_zero.helpers;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.managers.PrefsManager;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Export / import of the app data (all settings) as a JSON file. Uses the system file picker, so no
 * storage permission is involved.
 */
public final class DataTransfer {
    public static final int REQUEST_EXPORT = 44;
    public static final int REQUEST_IMPORT = 45;

    private DataTransfer() {
    }

    public static void startExport(Activity a) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, "quetzal-data.json");
        start(a, intent, REQUEST_EXPORT);
    }

    public static void startImport(Activity a) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*");
        start(a, intent, REQUEST_IMPORT);
    }

    private static void start(Activity a, Intent intent, int request) {
        try {
            a.startActivityForResult(intent, request);
        } catch (Exception e) {
            Toast.makeText(a, R.string.toast_unable_open_settings, Toast.LENGTH_SHORT).show();
        }
    }

    /** Handles the picker results. Returns true when settings were imported (the caller restarts the launcher). */
    public static boolean onActivityResult(Activity a, int requestCode, int resultCode, Intent data) {
        if (requestCode != REQUEST_EXPORT && requestCode != REQUEST_IMPORT) return false;
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return false;
        Uri uri = data.getData();
        PrefsManager prefs = PrefsManager.getInstance(a);
        try {
            if (requestCode == REQUEST_EXPORT) {
                try (OutputStream out = a.getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) throw new java.io.IOException("no stream");
                    out.write(prefs.exportJson().getBytes(StandardCharsets.UTF_8));
                }
                Toast.makeText(a, R.string.toast_export_done, Toast.LENGTH_SHORT).show();
                return false;
            }
            String json;
            try (InputStream in = a.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new java.io.IOException("no stream");
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[4096];
                int read;
                while ((read = in.read(chunk)) > 0) buffer.write(chunk, 0, read);
                json = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
            }
            if (prefs.importJson(json)) {
                Toast.makeText(a, R.string.toast_import_done, Toast.LENGTH_SHORT).show();
                return true;
            }
            Toast.makeText(a, R.string.toast_import_failed, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(a, requestCode == REQUEST_EXPORT ? R.string.toast_export_failed : R.string.toast_import_failed,
                    Toast.LENGTH_SHORT).show();
        }
        return false;
    }
}
