package com.zhijia.cloud.web;

import com.zhijia.cloud.service.MosquittoProvisioningException;
import com.zhijia.cloud.web.api.ApiResult;
import com.zhijia.cloud.web.api.BizErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResult<Void>> handleApi(ApiException ex) {
        return ResponseEntity.status(ex.getStatus())
                .body(ApiResult.failure(ex.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(MosquittoProvisioningException.class)
    public ResponseEntity<ApiResult<Void>> handleMosquitto(MosquittoProvisioningException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiResult.failure(BizErrorCode.MQTT_PROVISION_FAILED, ex.getMessage()));
    }
}