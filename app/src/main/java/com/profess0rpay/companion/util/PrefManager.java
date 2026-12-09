package com.profess0rpay.companion.util;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class PrefManager {

    private static final String PREF_NAME = "profess0rpay_prefs";
    private static final String KEY_IS_LOGGED_IN = "is_logged_in";
    private static final String KEY_BASE_URL = "base_url";
    private static final String KEY_ADMIN_PATH = "admin_path";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_SECURE_TOKEN = "encrypted_device_token_v1";
    private static final Object CONNECTION_LOCK = new Object();
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_EMAIL = "user_email";
    
    // Toggles
    private static final String KEY_SERVICE_ENABLED = "service_enabled";
    private static final String KEY_SMS_ENABLED = "sms_enabled";
    private static final String KEY_NOTIF_ENABLED = "notif_enabled";
    private static final String KEY_BATTERY_OPT_ENABLED = "battery_opt_enabled";
    private static final String KEY_ACTIVE_SENDERS = "active_senders";
    private static final String KEY_CUSTOM_SENDERS = "custom_senders";
    private static final String KEY_STRICT_SENDERS_MIGRATED = "strict_case_senders_v7";

    private static final List<String> DEFAULT_SENDERS = Arrays.asList(
            "16216", "AB BANK", "AB BANK PLC", "BANK ASIA",
            "bKash", "BRAC BANK", "Cellfin", "CITY BANK", "DHAKA BANK",
            "EBL", "IBBL", "IslamiBank", "NAGAD", "PathaoPay",
            "TallyPay", "Tap", "UCB", "Upay", "mCash", "OK Wallet", "iPay"
    );

    private static final Map<String, String> ALIAS_TO_DISPLAY = buildAliasMap();

    private static Map<String, String> buildAliasMap() {
        Map<String, String> map = new LinkedHashMap<>();
        registerAliases(map, "16216", "16216", "Rocket", "DBBL");
        registerAliases(map, "AB BANK", "AB BANK", "ABBANK", "AB Bank");
        registerAliases(map, "AB BANK PLC", "AB BANK PLC", "ABBANKPLC", "AB Bank PLC");
        registerAliases(map, "BANK ASIA", "BANK ASIA", "BANKASIA", "Bank Asia");
        registerAliases(map, "bKash", "bKash");
        registerAliases(map, "BRAC BANK", "BRAC BANK", "BRACBANK", "BRAC Bank");
        registerAliases(map, "Cellfin", "Cellfin");
        registerAliases(map, "CITY BANK", "CITY BANK", "CITYBANK", "City Bank");
        registerAliases(map, "DHAKA BANK", "DHAKA BANK", "DHAKABANK", "Dhaka Bank");
        registerAliases(map, "EBL", "EBL", "Eastern Bank");
        registerAliases(map, "IBBL", "IBBL", "IBBL .");
        registerAliases(map, "IslamiBank", "IslamiBank", "Islami Bank");
        registerAliases(map, "NAGAD", "NAGAD", "Nagad");
        registerAliases(map, "PathaoPay", "PathaoPay", "Pathao Pay", "Pathao.Pay", "Pathao Pay.");
        registerAliases(map, "TallyPay", "TallyPay", "Tally Pay", "TeleCash");
        registerAliases(map, "Tap", "Tap", "Tap.");
        registerAliases(map, "UCB", "UCB", "UCBL");
        registerAliases(map, "Upay", "Upay");
        registerAliases(map, "mCash", "mCash", "16259");
        registerAliases(map, "OK Wallet", "OK Wallet", "OKWallet", "01847-348685");
        registerAliases(map, "iPay", "iPay", "09638-900800");
        return Collections.unmodifiableMap(map);
    }

    private static void registerAliases(Map<String, String> map, String display, String... aliases) {
        map.put(canonicalSenderKey(display), display);
        for (String alias : aliases) {
            map.put(canonicalSenderKey(alias), display);
        }
    }

    public static String resolveDisplaySender(String sender) {
        if (sender == null) return "";
        String trimmed = sender.trim();
        if (trimmed.isEmpty()) return "";
        String mapped = ALIAS_TO_DISPLAY.get(canonicalSenderKey(trimmed));
        return mapped != null ? mapped : trimmed;
    }

    private final SharedPreferences prefs;

    public PrefManager(Context context) {
        this.prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isLoggedIn() {
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false) && getBaseUrl().toLowerCase(java.util.Locale.ROOT).startsWith("https://") && !getToken().isEmpty();
    }

    public void setLoggedIn(boolean isLoggedIn) {
        prefs.edit().putBoolean(KEY_IS_LOGGED_IN, isLoggedIn).apply();
    }

    public String getBaseUrl() {
        return prefs.getString(KEY_BASE_URL, "");
    }

    public void setBaseUrl(String url) {
        if (url != null) {
            url = url.trim();
            if (url.endsWith("/")) {
                url = url.substring(0, url.length() - 1);
            }
        }
        prefs.edit().putString(KEY_BASE_URL, url).apply();
    }

    public String getAdminPath() {
        return prefs.getString(KEY_ADMIN_PATH, "admin");
    }

    public void setAdminPath(String adminPath) {
        if (adminPath == null || adminPath.trim().isEmpty()) adminPath = "admin";
        prefs.edit().putString(KEY_ADMIN_PATH, adminPath.trim()).apply();
    }

    public String getToken() {
        synchronized(CONNECTION_LOCK){
            String encrypted=prefs.getString(KEY_SECURE_TOKEN,"");
            try{
                if(!encrypted.isEmpty())return TokenVault.decrypt(encrypted);
                String legacy=prefs.getString(KEY_TOKEN,"");
                if(legacy.isEmpty())return "";
                String migrated=TokenVault.encrypt(legacy);
                // Keep the old value if storage fails, so a recoverable migration never loses pairing.
                if(!prefs.edit().putString(KEY_SECURE_TOKEN,migrated).remove(KEY_TOKEN).commit())return legacy;
                return legacy;
            }catch(Exception unavailable){return "";}
        }
    }
    public String[] connectionSnapshot() {
        synchronized(CONNECTION_LOCK){
            return new String[]{getBaseUrl(),getAdminPath(),getToken()};
        }
    }
    public boolean saveConnection(String url,String admin,String token) {
        synchronized(CONNECTION_LOCK){
            try{
                if(token==null||token.isEmpty())return false;
                com.profess0rpay.companion.network.PortalAddress portal=com.profess0rpay.companion.network.PortalAddress.parse(url,admin);
                url=portal.baseUrl;admin=portal.adminPath;
                return prefs.edit().putString(KEY_BASE_URL,url).putString(KEY_ADMIN_PATH,admin)
                        .putString(KEY_SECURE_TOKEN,TokenVault.encrypt(token)).remove(KEY_TOKEN).putBoolean(KEY_IS_LOGGED_IN,true).commit();
            }catch(Exception unavailable){return false;}
        }
    }
    public void setToken(String token) {
        synchronized(CONNECTION_LOCK){
            try{prefs.edit().putString(KEY_SECURE_TOKEN,TokenVault.encrypt(token)).remove(KEY_TOKEN).commit();}
            catch(Exception unavailable){throw new IllegalStateException("Could not secure device token",unavailable);}
        }
    }

    public String getUserName() {
        return prefs.getString(KEY_USER_NAME, "Profess0r Shop");
    }

    public void setUserName(String name) {
        prefs.edit().putString(KEY_USER_NAME, name).apply();
    }

    public String getUserEmail() {
        return prefs.getString(KEY_USER_EMAIL, "admin@domain.com");
    }

    public void setUserEmail(String email) {
        prefs.edit().putString(KEY_USER_EMAIL, email).apply();
    }

    public String getBrandLogo() {
        return prefs.getString("brand_logo_url", "");
    }

    public void setBrandLogo(String url) {
        prefs.edit().putString("brand_logo_url", url == null ? "" : url.trim()).apply();
    }

    public boolean isServiceEnabled() {
        return prefs.getBoolean(KEY_SERVICE_ENABLED, true);
    }

    public void setServiceEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SERVICE_ENABLED, enabled).apply();
    }

    public boolean isSmsEnabled() {
        return prefs.getBoolean(KEY_SMS_ENABLED, true);
    }

    public void setSmsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SMS_ENABLED, enabled).apply();
    }

    public boolean isNotificationListenerEnabled() {
        return prefs.getBoolean(KEY_NOTIF_ENABLED, true);
    }

    public void setNotificationListenerEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_NOTIF_ENABLED, enabled).apply();
    }

    private void ensureStrictCaseMigration() {
        if (prefs.getBoolean(KEY_STRICT_SENDERS_MIGRATED, false)) return;

        Set<String> oldActive = prefs.getStringSet(KEY_ACTIVE_SENDERS, null);
        Set<String> newActive = new HashSet<>();
        if (oldActive == null) {
            newActive.addAll(DEFAULT_SENDERS);
        } else {
            for (String s : oldActive) {
                String resolved = resolveDisplaySender(s);
                if (!resolved.isEmpty() && !"16269".equals(resolved)) {
                    newActive.add(resolved);
                }
            }
            // Enable newly added default senders on upgrade
            newActive.addAll(DEFAULT_SENDERS);
        }

        prefs.edit()
                .putStringSet(KEY_ACTIVE_SENDERS, newActive)
                .putStringSet("available_senders", new HashSet<>(DEFAULT_SENDERS))
                .putBoolean(KEY_STRICT_SENDERS_MIGRATED, true)
                .apply();
    }

    public boolean isSenderActive(String sender) {
        if (sender == null) return false;
        ensureStrictCaseMigration();
        String targetDisplay = resolveDisplaySender(sender);
        String targetKey = canonicalSenderKey(targetDisplay);
        if (targetKey.isEmpty()) return false;
        for (String active : getActiveSenders()) {
            if (canonicalSenderKey(resolveDisplaySender(active)).equals(targetKey)) {
                return true;
            }
        }
        return false;
    }

    private static String canonicalSenderKey(String sender) {
        if (sender == null) return "";
        return sender.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    public void setSenderActive(String sender, boolean active) {
        if (sender == null) return;
        ensureStrictCaseMigration();
        Set<String> current = new HashSet<>();
        String targetDisplay = resolveDisplaySender(sender);
        String targetKey = canonicalSenderKey(targetDisplay);
        for (String existing : getActiveSenders()) {
            String resolved = resolveDisplaySender(existing);
            if (!resolved.isEmpty() && !canonicalSenderKey(resolved).equals(targetKey)) {
                current.add(resolved);
            }
        }
        if (active && !targetDisplay.isEmpty()) {
            current.add(targetDisplay);
        }
        prefs.edit().putStringSet(KEY_ACTIVE_SENDERS, current).apply();
    }

    public Set<String> getActiveSenders() {
        ensureStrictCaseMigration();
        return prefs.getStringSet(KEY_ACTIVE_SENDERS, new HashSet<>(DEFAULT_SENDERS));
    }

    public List<String> getAvailableSenders() {
        ensureStrictCaseMigration();
        Map<String, String> senders = new LinkedHashMap<>();
        List<String> customSenders = new ArrayList<>(prefs.getStringSet(KEY_CUSTOM_SENDERS, Collections.emptySet()));
        Collections.sort(customSenders, String.CASE_INSENSITIVE_ORDER);
        for (String sender : customSenders) {
            String display = resolveDisplaySender(sender);
            String key = canonicalSenderKey(display);
            if (!key.isEmpty() && !senders.containsKey(key)) {
                senders.put(key, display);
            }
        }
        for (String sender : DEFAULT_SENDERS) {
            String key = canonicalSenderKey(sender);
            if (!key.isEmpty() && !senders.containsKey(key)) {
                senders.put(key, sender);
            }
        }
        List<String> portalSenders = new ArrayList<>(prefs.getStringSet("available_senders", Collections.emptySet()));
        Collections.sort(portalSenders, String.CASE_INSENSITIVE_ORDER);
        for (String sender : portalSenders) {
            String display = resolveDisplaySender(sender);
            String key = canonicalSenderKey(display);
            if (!key.isEmpty() && !senders.containsKey(key)) {
                senders.put(key, display);
            }
        }
        return new ArrayList<>(senders.values());
    }

    public boolean addCustomSender(String sender) {
        ensureStrictCaseMigration();
        String display = resolveDisplaySender(sender);
        String key = canonicalSenderKey(display);
        if (key.isEmpty()) return false;
        for (String existing : getAvailableSenders()) {
            if (canonicalSenderKey(existing).equals(key)) return false;
        }

        Set<String> customSenders = new HashSet<>(prefs.getStringSet(KEY_CUSTOM_SENDERS, Collections.emptySet()));
        customSenders.add(display);
        Set<String> activeSenders = new HashSet<>(getActiveSenders());
        activeSenders.add(display);
        prefs.edit().putStringSet(KEY_CUSTOM_SENDERS, customSenders)
                .putStringSet(KEY_ACTIVE_SENDERS, activeSenders).apply();
        return true;
    }

    // Strict case-sensitive normalization for sender spoofing protection
    private static String normalizeSender(String sender) {
        return sender.trim();
    }

    public void setAvailableSenders(List<String> senders) {
        Set<String> cleaned = new HashSet<>();
        if (senders != null) {
            for (String s : senders) {
                String resolved = resolveDisplaySender(s);
                if (!resolved.isEmpty()) {
                    cleaned.add(resolved);
                }
            }
        }
        prefs.edit().putStringSet("available_senders", cleaned).apply();
    }

    public void clear() {
        synchronized (CONNECTION_LOCK) {
            TokenVault.clear();
            prefs.edit().clear().apply();
        }
    }
}
