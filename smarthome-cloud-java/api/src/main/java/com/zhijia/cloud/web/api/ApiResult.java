package com.zhijia.cloud.web.api;

import com.fasterxml.jackson.annotation.JsonInclude;

/** 统一 HTTP JSON 响应体（与 Python 真云仓、Android App 约定一致）。 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResult<T>(int code, String message, T data) {

    public static final int CODE_SUCCESS = 0;
    public static final String MSG_SUCCESS = "success";

    public static <T> ApiResult<T> success(T data) {
        return new ApiResult<>(CODE_SUCCESS, MSG_SUCCESS, data);
    }

    public static ApiResult<Void> success() {
        return new ApiResult<>(CODE_SUCCESS, MSG_SUCCESS, null);
    }

    public static <T> ApiResult<T> failure(int code, String message) {
        return new ApiResult<>(code, message, null);
    }
}