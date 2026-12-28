package com.nexthorizon.util;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.regex.Pattern;

public final class ValidationUtil {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,20}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+()\\-\\s]{7,25}$");

    private ValidationUtil() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public static String trim(String value) {
        return value == null ? null : value.trim();
    }

    public static boolean isValidEmail(String email) {
        return email != null && email.length() <= 180 && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isValidPhone(String phone) {
        return isBlank(phone) || PHONE_PATTERN.matcher(phone.trim()).matches();
    }

    public static boolean isValidHttpUrl(String rawUrl) {
        if (isBlank(rawUrl) || rawUrl.length() > 600) {
            return false;
        }
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme();
            return scheme != null
                && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                && uri.getHost() != null
                && !uri.getHost().isBlank();
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    public static boolean isValidGraduationYear(Integer year) {
        return year == null || (year >= 1950 && year <= 2040);
    }

    public static boolean isValidEnum(String value, Set<String> allowed) {
        return value != null && allowed.contains(value.trim().toUpperCase());
    }

    public static LocalDate parseIsoDate(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    public static int clampPage(String raw) {
        try {
            int p = Integer.parseInt(raw);
            return Math.max(1, Math.min(p, 10000));
        } catch (Exception ignored) {
            return 1;
        }
    }

    public static int clampPageSize(String raw, int defaultSize, int maxSize) {
        try {
            int s = Integer.parseInt(raw);
            return Math.max(1, Math.min(s, maxSize));
        } catch (Exception ignored) {
            return defaultSize;
        }
    }

    public static String allowlistSort(String requested, Set<String> allowed, String fallback) {
        if (requested == null) return fallback;
        String key = requested.trim().toLowerCase();
        return allowed.contains(key) ? key : fallback;
    }

    public static Long parseLongId(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            long id = Long.parseLong(raw.trim());
            return id > 0 ? id : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
