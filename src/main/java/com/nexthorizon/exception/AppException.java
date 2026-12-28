package com.nexthorizon.exception;

import java.util.Collections;
import java.util.Map;

public class AppException extends RuntimeException {
    private final int statusCode;
    private final Map<String, String> fieldErrors;

    public AppException(int statusCode, String message) {
        this(statusCode, message, null, null);
    }

    public AppException(int statusCode, String message, Map<String, String> fieldErrors) {
        this(statusCode, message, fieldErrors, null);
    }

    public AppException(int statusCode, String message, Map<String, String> fieldErrors, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
        this.fieldErrors = fieldErrors == null ? Collections.emptyMap() : fieldErrors;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }

    public static AppException badRequest(String msg) {
        return new AppException(400, msg);
    }

    public static AppException unauthorized(String msg) {
        return new AppException(401, msg);
    }

    public static AppException forbidden(String msg) {
        return new AppException(403, msg);
    }

    public static AppException notFound(String msg) {
        return new AppException(404, msg);
    }

    public static AppException conflict(String msg) {
        return new AppException(409, msg);
    }

    public static AppException validation(String msg, Map<String, String> errors) {
        return new AppException(422, msg, errors);
    }

    public static AppException serviceUnavailable(String msg) {
        return new AppException(503, msg);
    }
}
