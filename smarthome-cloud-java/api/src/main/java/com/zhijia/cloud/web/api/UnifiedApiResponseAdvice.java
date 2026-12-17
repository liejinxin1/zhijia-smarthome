package com.zhijia.cloud.web.api;

import com.zhijia.cloud.web.AdminController;
import com.zhijia.cloud.web.HealthController;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/** 将 {@code /v1} App 业务接口的返回值包成 {@code {code,message,data}}。 */
@RestControllerAdvice(basePackages = "com.zhijia.cloud.web")
public class UnifiedApiResponseAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(
            MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        Class<?> controller = returnType.getDeclaringClass();
        if (controller == AdminController.class || controller == HealthController.class) {
            return false;
        }
        if (returnType.hasMethodAnnotation(SkipUnifiedResponse.class)
                || controller.isAnnotationPresent(SkipUnifiedResponse.class)) {
            return false;
        }
        return !ApiResult.class.isAssignableFrom(returnType.getParameterType());
    }

    @Override
    public Object beforeBodyWrite(
            Object body,
            MethodParameter returnType,
            MediaType selectedContentType,
            Class<? extends HttpMessageConverter<?>> selectedConverterType,
            ServerHttpRequest request,
            ServerHttpResponse response) {
        if (body instanceof ApiResult<?>) {
            return body;
        }
        return ApiResult.success(body);
    }
}