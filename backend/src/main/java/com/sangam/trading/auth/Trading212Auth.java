package com.sangam.trading.auth;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class Trading212Auth {

    private Trading212Auth() {}

    public static String getAuthHeader(String apiKey, String apiSecret) {
        String credentials = apiKey + ":" + apiSecret;
        String encoded = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
        return "Basic " + encoded;
    }

    public static boolean isPlaceholder(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        String v = value.trim();
        return v.equals("YOUR_API_KEY_HERE")
                || v.equals("YOUR_API_SECRET_HERE")
                || v.startsWith("YOUR_");
    }
}
