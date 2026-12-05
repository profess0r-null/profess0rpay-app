package com.profess0rpay.companion.network;

import java.net.URI;

/** Shared normalization for pairing, manual input and stored settings. */
public final class PortalAddress {
    public final String baseUrl;
    public final String adminPath;

    private PortalAddress(String baseUrl, String adminPath) {
        this.baseUrl = baseUrl;
        this.adminPath = adminPath;
    }

    public static PortalAddress parse(String input, String admin) {
        if (input == null) throw new IllegalArgumentException("Enter your payment portal URL.");
        String value = input.trim().replaceAll("[\\u200B-\\u200D\\uFEFF]", "");
        if (!value.contains("://")) value = "https://" + value;
        try {
            URI uri = new URI(value);
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || uri.getHost() == null || uri.getUserInfo() != null || uri.getRawQuery() != null
                    || uri.getRawFragment() != null) throw new Exception();
            String path = uri.getRawPath() == null ? "" : uri.getRawPath().replaceAll("/+$", "");
            if (path.contains("..") || path.contains("%") || path.contains("//")) throw new Exception();
            String adminPath = admin == null ? "admin" : admin.trim().replaceAll("^/+|/+$", "");
            if (adminPath.isEmpty()) adminPath = "admin";
            if (!adminPath.matches("[A-Za-z0-9_-]+")) throw new Exception();
            // Also accept a copied dashboard/login URL, including custom admin paths.
            if (path.endsWith("/dashboard") || path.endsWith("/login")) {
                path = path.substring(0, path.lastIndexOf('/'));
                int split = path.lastIndexOf('/');
                adminPath = path.substring(split + 1);
                if (!adminPath.matches("[A-Za-z0-9_-]+")) throw new Exception();
                path = path.substring(0, split);
            } else if (path.endsWith("/" + adminPath)) {
                path = path.substring(0, path.length() - adminPath.length() - 1);
            }
            return new PortalAddress(uri.getScheme().toLowerCase(java.util.Locale.ROOT) + "://" + uri.getRawAuthority() + path, adminPath);
        } catch (Exception e) {
            throw new IllegalArgumentException("Use an HTTPS portal URL, for example https://pay.example.com or its dashboard URL.");
        }
    }

    public String endpoint() { return baseUrl + "/" + adminPath + "/dashboard"; }
}
