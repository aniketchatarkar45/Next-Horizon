package com.nexthorizon.util;

/**
 * Standard Next Horizon REST JSON response envelope:
 * { "success": true, "message": "...", "data": {}, "errors": null }
 */
public final class ApiResponse<T> {
    private final boolean success;
    private final String message;
    private final T data;
    private final Object errors;

    private ApiResponse(boolean success, String message, T data, Object errors) {
        this.success = success;
        this.message = message;
        this.data = data;
        this.errors = errors;
    }

    public static <T> ApiResponse<T> ok(String message, T data) {
        return new ApiResponse<>(true, message, data, null);
    }

    public static <T> ApiResponse<T> error(String message, Object errors) {
        return new ApiResponse<>(false, message, null, errors);
    }

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public T getData() { return data; }
    public Object getErrors() { return errors; }
}
