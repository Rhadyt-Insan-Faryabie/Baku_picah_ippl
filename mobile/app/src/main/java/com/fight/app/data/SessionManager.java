package com.fight.app.data;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persists the auth token and basic user info in SharedPreferences.
 */
public final class SessionManager {

    private static final String PREF_NAME = "bp_session";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_FULL_NAME = "full_name";
    private static final String KEY_PAYOUT_METHOD = "payout_method";
    private static final String KEY_PAYOUT_ACCOUNT = "payout_account";
    private static final String KEY_SUSPENDED = "is_suspended";
    private static final String KEY_SUSPENDED_UNTIL = "suspended_until";
    private static final String KEY_MUSIC_ENABLED = "lobby_music_enabled";
    private static final String KEY_MUSIC_TRACK = "lobby_music_track";

    private SessionManager() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static void save(Context context, String token, int userId, String username, String fullName) {
        prefs(context).edit()
                .putString(KEY_TOKEN, token)
                .putInt(KEY_USER_ID, userId)
                .putString(KEY_USERNAME, username)
                .putString(KEY_FULL_NAME, fullName)
                .apply();
    }

    public static String getToken(Context context) {
        return prefs(context).getString(KEY_TOKEN, null);
    }

    public static int getUserId(Context context) {
        return prefs(context).getInt(KEY_USER_ID, 0);
    }

    public static int getFighterId(Context context) {
        return getUserId(context);
    }

    public static String getUsername(Context context) {
        return prefs(context).getString(KEY_USERNAME, "");
    }

    public static String getFullName(Context context) {
        return prefs(context).getString(KEY_FULL_NAME, "");
    }

    public static boolean isLoggedIn(Context context) {
        String token = getToken(context);
        return token != null && !token.isEmpty();
    }

    public static void savePayout(Context context, String method, String account) {
        prefs(context).edit()
                .putString(KEY_PAYOUT_METHOD, method)
                .putString(KEY_PAYOUT_ACCOUNT, account)
                .apply();
    }

    public static String getPayoutMethod(Context context) {
        return prefs(context).getString(KEY_PAYOUT_METHOD, "");
    }

    public static String getPayoutAccount(Context context) {
        return prefs(context).getString(KEY_PAYOUT_ACCOUNT, "");
    }

    public static void setSuspended(Context context, boolean suspended) {
        prefs(context).edit().putBoolean(KEY_SUSPENDED, suspended).apply();
    }

    public static boolean isSuspended(Context context) {
        return prefs(context).getBoolean(KEY_SUSPENDED, false);
    }

    public static void setSuspendedUntil(Context context, String suspendedUntil) {
        prefs(context).edit().putString(KEY_SUSPENDED_UNTIL, suspendedUntil).apply();
    }

    public static String getSuspendedUntil(Context context) {
        return prefs(context).getString(KEY_SUSPENDED_UNTIL, null);
    }

    public static void setMusicEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_MUSIC_ENABLED, enabled).apply();
    }

    public static boolean isMusicEnabled(Context context) {
        return prefs(context).getBoolean(KEY_MUSIC_ENABLED, true);
    }

    public static void setMusicTrack(Context context, int index) {
        prefs(context).edit().putInt(KEY_MUSIC_TRACK, index).apply();
    }

    public static int getMusicTrack(Context context) {
        return prefs(context).getInt(KEY_MUSIC_TRACK, 0);
    }

    public static void clear(Context context) {
        prefs(context).edit().clear().apply();
    }
}
