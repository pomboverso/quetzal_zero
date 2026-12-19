package com.rama.quetzal_zero.helpers;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.telecom.TelecomManager;

/** Placing and ending phone calls. */
public final class Calls {
    public static final int REQUEST_CODE = 41;

    private Calls() {
    }

    /** Permissions asked together the first time the user places a call. */
    public static String[] permissions() {
        if (Build.VERSION.SDK_INT >= 26) {
            return new String[]{Manifest.permission.CALL_PHONE, Manifest.permission.ANSWER_PHONE_CALLS,
                    Manifest.permission.READ_PHONE_STATE};
        }
        return new String[]{Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE};
    }

    public static boolean canCall(Context context) {
        return Build.VERSION.SDK_INT < 23
                || context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
    }

    /** Dials right away. Falls back to the system dialer when the call permission is missing. */
    public static void place(Activity activity, String number) {
        Uri uri = Uri.parse("tel:" + Uri.encode(number));
        activity.startActivity(new Intent(canCall(activity) ? Intent.ACTION_CALL : Intent.ACTION_DIAL, uri));
    }

    /** Hangs up the ongoing call. Returns false when there was nothing to end (or no permission). */
    public static boolean endCall(Context context) {
        if (Build.VERSION.SDK_INT < 28) return false;
        if (context.checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        try {
            TelecomManager telecom = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
            return telecom != null && telecom.endCall();
        } catch (RuntimeException e) {
            return false;
        }
    }
}
