package com.kazim.urlshortener.util;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;

public final class UrlValidator {

    private static final Pattern URL_PATTERN = Pattern.compile(
            "^(https?://)[\\w\\-]+(\\.[\\w\\-]+)+([\\w\\-.,@?^=%&:/~+#]*[\\w\\-@?^=%&/~+#])?$",
            Pattern.CASE_INSENSITIVE
    );

    private UrlValidator() {
    }

    public static boolean isValid(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        try {
            URI uri = new URI(url.trim());
            if (uri.getScheme() == null || uri.getHost() == null) {
                return false;
            }
            String scheme = uri.getScheme().toLowerCase();
            return ("http".equals(scheme) || "https".equals(scheme)) && URL_PATTERN.matcher(url.trim()).matches();
        } catch (URISyntaxException ex) {
            return false;
        }
    }

    public static String normalize(String url) {
        return url.trim();
    }
}
