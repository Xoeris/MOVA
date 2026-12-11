package com.xoeris.android.app.mova.manager;

import android.content.Context;
import android.content.SharedPreferences;

/** Answers from the first-run setup. Everything stays in the app's private preferences. */
public final class SetupPrefs {
    private static final String PREFS = "mova_prefs";
    public static final String KEY_DONE = "setup_done";
    public static final String KEY_NAME = "setup_name";
    public static final String KEY_SOURCE = "setup_source";
    public static final String KEY_AREAS = "setup_areas";
    public static final String KEY_ROUTINES = "setup_routines";
    public static final String KEY_FOCUS_MINUTES = "setup_focus_minutes";

    private SetupPrefs() { }

    public static SharedPreferences get(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isDone(Context context) {
        return get(context).getBoolean(KEY_DONE, false);
    }

    public static int focusMinutes(Context context) {
        return get(context).getInt(KEY_FOCUS_MINUTES, 25);
    }

    /** A signed-in account keeps its own name; a guest gets the name typed during setup. */
    public static String displayName(Context context, String fallback) {
        SharedPreferences prefs = get(context);
        String setupName = prefs.getString(KEY_NAME, "");
        if (!prefs.getBoolean("is_logged_in", false) && !setupName.isEmpty()) return setupName;
        String accountName = prefs.getString("user_display_name", "");
        if (!accountName.isEmpty()) return accountName;
        return setupName.isEmpty() ? fallback : setupName;
    }
}
