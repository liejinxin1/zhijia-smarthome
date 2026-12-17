package com.zhijia.cloud.web;

import com.zhijia.cloud.web.api.BizErrorCode;
import org.springframework.http.HttpStatus;

/** 业务异常：由全局处理器转为统一 {@code ApiResult} 错误响应。 */
public class ApiException extends RuntimeException {
    private final int code;
    private final HttpStatus status;

    public ApiException(int code, String message, HttpStatus status) {
        super(message);
        this.code = code;
        this.status = status;
    }

    /** 兼容旧字符串 error.code，映射为整数业务码。 */
    public ApiException(String legacyCode, String message, HttpStatus status) {
        this(BizErrorCode.fromLegacy(legacyCode), message, status);
    }

    public int getCode() {
        return code;
    }

    public HttpStatus getStatus() {
        return status;
    }
}