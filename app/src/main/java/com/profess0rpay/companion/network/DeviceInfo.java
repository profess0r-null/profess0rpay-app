package com.profess0rpay.companion.network;

import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import org.json.JSONObject;
import java.util.Map;

/** Public build fields are authoritative; OEM marketing names are best-effort only. */
public final class DeviceInfo {
    private DeviceInfo() {}
    private static String clean(String value) {
        if (value == null || "unknown".equalsIgnoreCase(value.trim())) return "";
        return value.trim();
    }
    public static void append(Context context, Map<String,String> params) {
        String name=resolveName(context);
        params.put("name",name);
        params.put("model",clean(Build.MODEL));
        params.put("android_level",String.valueOf(Build.VERSION.SDK_INT));
        String version="";
        try { version=context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionName; } catch(Exception ignored) {}
        params.put("app_version",clean(version));
        JSONObject info=new JSONObject();
        try {
            info.put("name",name);
            info.put("manufacturer",clean(Build.MANUFACTURER));
            info.put("brand",clean(Build.BRAND));
            info.put("model",clean(Build.MODEL));
            info.put("codename",clean(Build.DEVICE));
            info.put("product",clean(Build.PRODUCT));
            info.put("android_release",clean(Build.VERSION.RELEASE));
            info.put("sdk_int",Build.VERSION.SDK_INT);
            info.put("security_patch",clean(Build.VERSION.SECURITY_PATCH));
            info.put("app_version",clean(version));
            params.put("device_info",info.toString());
        } catch(org.json.JSONException ignored) {}
    }
    private static String readSystemProperty(String key) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Object val = sp.getMethod("get", String.class, String.class).invoke(null, key, "");
            return val != null ? val.toString().trim() : "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String capitalizeManufacturer(String manufacturer) {
        if (manufacturer == null) return "";
        String clean = manufacturer.trim();
        if (clean.isEmpty()) return "";
        String lower = clean.toLowerCase(java.util.Locale.ROOT);
        if ("oppo".equals(lower)) return "OPPO";
        if ("htc".equals(lower)) return "HTC";
        if ("lg".equals(lower) || "lge".equals(lower)) return "LG";
        if ("zte".equals(lower)) return "ZTE";
        if ("oneplus".equals(lower)) return "OnePlus";
        return Character.toUpperCase(clean.charAt(0)) + clean.substring(1);
    }

    private static String cachedName;
    private static long nameResolvedAt;
    public static synchronized String resolveName(Context appContext) {
        long now=android.os.SystemClock.elapsedRealtime();
        if (cachedName==null || now-nameResolvedAt>300000) {
            cachedName=resolveNameUncached(appContext);
            nameResolvedAt=now;
        }
        return cachedName;
    }
    private static String resolveNameUncached(Context appContext) {
        String rawModel = clean(Build.MODEL);
        String rawDevice = clean(Build.DEVICE);

        // 2. OEM marketing-name system properties (MIUI/HyperOS, ColorOS/Realme/OnePlus, Vivo, Honor, etc.)
        String[] marketKeys = {
                "ro.product.marketname",
                "ro.product.vendor.marketname",
                "ro.product.odm.marketname",
                "ro.vendor.oplus.market.name",
                "ro.oppo.market.name",
                "ro.vivo.market.name",
                "ro.config.marketing_name"
        };
        for (String key : marketKeys) {
            String marketName = readSystemProperty(key);
            if (!marketName.isEmpty() && !marketName.equalsIgnoreCase(rawModel) && !marketName.equalsIgnoreCase(rawDevice) && !"unknown".equalsIgnoreCase(marketName)) {
                return marketName.length() > 100 ? marketName.substring(0, 100) : marketName;
            }
        }

        // 1. User-configured or system-resolved friendly device name (Android 7.1+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1 && appContext != null) {
            try {
                String globalName = Settings.Global.getString(
                        appContext.getContentResolver(), Settings.Global.DEVICE_NAME);
                if (globalName != null) {
                    globalName = globalName.trim();
                    if (!globalName.isEmpty()
                            && !globalName.equalsIgnoreCase(rawModel)
                            && !globalName.equalsIgnoreCase(rawDevice)
                            && !"unknown".equalsIgnoreCase(globalName)
                            && !"android".equalsIgnoreCase(globalName)) {
                        return globalName.length() > 100 ? globalName.substring(0, 100) : globalName;
                    }
                }
            } catch (Throwable ignored) {}
        }

        // 3. Clean formatted Manufacturer + Model fallback without duplicate brand prefix
        String brand = capitalizeManufacturer(Build.MANUFACTURER);
        if (rawModel.isEmpty()) return brand.isEmpty() ? "Android Device" : brand;
        if (brand.isEmpty() || rawModel.toLowerCase(java.util.Locale.ROOT).startsWith(brand.toLowerCase(java.util.Locale.ROOT))) {
            return rawModel.length() > 100 ? rawModel.substring(0, 100) : rawModel;
        }
        String combined = brand + " " + rawModel;
        return combined.length() > 100 ? combined.substring(0, 100) : combined;
    }

}
