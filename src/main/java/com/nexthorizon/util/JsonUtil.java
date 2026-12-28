package com.nexthorizon.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.nexthorizon.exception.AppException;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class JsonUtil {
    private static final Gson GSON = new GsonBuilder()
        .serializeNulls()
        .disableHtmlEscaping()
        .create();

    private JsonUtil() {
    }

    public static Gson gson() {
        return GSON;
    }

    public static <T> T readBody(HttpServletRequest req, Class<T> clazz) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = req.getReader()) {
            char[] buffer = new char[2048];
            int len;
            int total = 0;
            while ((len = reader.read(buffer)) != -1) {
                total += len;
                if (total > 200_000) {
                    throw AppException.badRequest("Request payload exceeds maximum allowed size.");
                }
                sb.append(buffer, 0, len);
            }
        }
        String raw = sb.toString().trim();
        if (raw.isEmpty()) {
            throw AppException.badRequest("Request body is required.");
        }
        try {
            T parsed = GSON.fromJson(raw, clazz);
            if (parsed == null) {
                throw AppException.badRequest("Malformed JSON payload.");
            }
            return parsed;
        } catch (JsonParseException ex) {
            throw AppException.badRequest("Invalid JSON format.");
        }
    }

    public static <T> void writeSuccess(HttpServletResponse resp, int status, String message, T data) throws IOException {
        write(resp, status, ApiResponse.ok(message, data));
    }

    public static void writeError(HttpServletResponse resp, int status, String message, Object errors) throws IOException {
        write(resp, status, ApiResponse.error(message, errors));
    }

    public static void write(HttpServletResponse resp, int status, Object payload) throws IOException {
        resp.setStatus(status);
        resp.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resp.setContentType("application/json; charset=UTF-8");
        resp.getWriter().write(GSON.toJson(payload));
    }
}
