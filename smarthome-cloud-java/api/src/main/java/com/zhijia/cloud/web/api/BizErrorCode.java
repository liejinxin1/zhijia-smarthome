package com.zhijia.cloud.web.api;

import org.springframework.http.HttpStatus;

/** 业务错误码：非 0 整数，与 HTTP 状态码语义配合。 */
public final class BizErrorCode {
    private BizErrorCode() {}

    public static final int INVALID_REQUEST = 40001;
    public static final int UNAUTHORIZED = 40101;
    public static final int FORBIDDEN = 40301;
    public static final int STEP_UP_REQUIRED = 40302;
    public static final int STEP_UP_INVALID = 40303;
    public static final int NOT_FOUND = 40401;
    public static final int DEVICE_NOT_DISCOVERABLE = 40402;
    public static final int CONFLICT = 40901;
    public static final int DEVICE_OFFLINE = 40902;
    public static final int DEVICE_BOUND = 40903;
    public static final int DEVICE_OWNED = 40904;
    public static final int RATE_LIMITED = 42901;
    public static final int INTERNAL = 50001;
    public static final int MQTT_PROVISION_FAILED = 50301;

    /** 将历史字符串 error.code 映射为整数（兼容旧抛出点）。 */
    public static int fromLegacy(String legacy) {
        if (legacy == null || legacy.isBlank()) {
            return INTERNAL;
        }
        return switch (legacy) {
            case "invalid_request" -> INVALID_REQUEST;
            case "unauthorized" -> UNAUTHORIZED;
            case "forbidden" -> FORBIDDEN;
            case "step_up_required" -> STEP_UP_REQUIRED;
            case "step_up_invalid" -> STEP_UP_INVALID;
            case "not_found" -> NOT_FOUND;
            case "device_not_discoverable" -> DEVICE_NOT_DISCOVERABLE;
            case "conflict" -> CONFLICT;
            case "device_offline" -> DEVICE_OFFLINE;
            case "device_bound" -> DEVICE_BOUND;
            case "device_owned" -> DEVICE_OWNED;
            case "rate_limited" -> RATE_LIMITED;
            case "internal" -> INTERNAL;
            case "mqtt_provision_failed" -> MQTT_PROVISION_FAILED;
            default -> INTERNAL;
        };
    }

    public static HttpStatus defaultHttpStatus(int code) {
        if (code >= 40001 && code < 40100) {
            return HttpStatus.BAD_REQUEST;
        }
        if (code >= 40101 && code < 40200) {
            return HttpStatus.UNAUTHORIZED;
        }
        if (code >= 40301 && code < 40400) {
            return HttpStatus.FORBIDDEN;
        }
        if (code >= 40401 && code < 40500) {
            return HttpStatus.NOT_FOUND;
        }
        if (code >= 40901 && code < 41000) {
            return HttpStatus.CONFLICT;
        }
        if (code == RATE_LIMITED) {
            return HttpStatus.TOO_MANY_REQUESTS;
        }
        if (code == MQTT_PROVISION_FAILED) {
            return HttpStatus.SERVICE_UNAVAILABLE;
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }
}