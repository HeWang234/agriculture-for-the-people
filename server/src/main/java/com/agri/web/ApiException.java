package com.agri.web;

import java.util.List;

/**
 * API 异常：携带 HTTP 状态码与错误文案。
 *
 * <p>错误响应体格式统一为 {@code {"error": "..."}}，与原 Node 版一致；
 * 校验失败时附带 {@code details} 数组。
 */
public class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;
    private final List<String> details;

    public ApiException(int status, String message) {
        this(status, message, null);
    }

    public ApiException(int status, String message, List<String> details) {
        super(message);
        this.status = status;
        this.details = details;
    }

    public int getStatus() {
        return status;
    }

    public List<String> getDetails() {
        return details;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(400, message);
    }

    public static ApiException unauthorized(String message) {
        return new ApiException(401, message);
    }

    public static ApiException forbidden(String message) {
        return new ApiException(403, message);
    }

    public static ApiException notFound(String message) {
        return new ApiException(404, message);
    }

    public static ApiException conflict(String message) {
        return new ApiException(409, message);
    }

    public static ApiException tooManyRequests(String message) {
        return new ApiException(429, message);
    }

    public static ApiException validationFailed(List<String> details) {
        return new ApiException(400, "数据校验失败", details);
    }

    /** 数据校验失败但沿用原 Node 版的拼接文案（用于写操作的事前校验）。 */
    public static ApiException validationFailedJoined(List<String> details) {
        return new ApiException(400, "数据校验失败：" + String.join("；", details));
    }
}
