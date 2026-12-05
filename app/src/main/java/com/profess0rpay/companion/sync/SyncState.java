package com.profess0rpay.companion.sync;

import android.content.Context;
import android.content.SharedPreferences;
import com.profess0rpay.companion.util.PrefManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class SyncState {
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("sync_state", Context.MODE_PRIVATE); }
    public static String owner(PrefManager p) {
        return owner(p.connectionSnapshot());
    }
    public static String owner(String[] session) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest((session[0]+"|"+session[1]+"|"+session[2]).getBytes(StandardCharsets.UTF_8));
            StringBuilder key = new StringBuilder();
            for (byte b : bytes) key.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
            return key.toString();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    public static boolean reconnect(Context c) { return prefs(c).getBoolean("reconnect", false); }
    public static long lastVerified(Context c) { return prefs(c).getLong("verified", 0); }
    public static long lastSync(Context c) { return prefs(c).getLong("last_sync", 0); }
    public static String reason(Context c) { return prefs(c).getString("reason", ""); }
    public static void paired(Context c) { prefs(c).edit().clear().putLong("verified", System.currentTimeMillis()).apply(); }
    public static synchronized void verified(Context c, String owner, boolean synced) {
        if (!owner.equals(owner(new PrefManager(c)))) return;
        SharedPreferences.Editor edit = prefs(c).edit().putLong("verified",System.currentTimeMillis()).putString("reason","");
        if (synced) edit.putLong("last_sync",System.currentTimeMillis());
        edit.apply();
    }
    public static synchronized void error(Context c, String owner, String message, boolean invalidToken) {
        if (!owner.equals(owner(new PrefManager(c)))) return;
        SharedPreferences.Editor edit = prefs(c).edit().putString("reason",message);
        if (invalidToken) edit.putBoolean("reconnect",true);
        edit.apply();
    }
}
