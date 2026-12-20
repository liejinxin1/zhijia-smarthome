package com.zhijia.cloud.web;

import org.springframework.http.HttpStatus;

/**
 * 资源编号不再放在 URL 路径里。
 * GET / DELETE 从查询参数取，POST 从 JSON Body 取。
 * 取出后先判断是否合规，再去查库或继续处理。
 */
public final class ResourceIds {
    private ResourceIds() {}

    /**
     * 编号必须有内容，不能是空或全是空格。
     *
     * @param value 从查询参数或 Body 读到的原始字符串
     * @param fieldName 字段名，例如 home_id、session_id、device_id
     * @return 去掉首尾空格后的编号
     */
    public static String require(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ApiException("invalid_request", fieldName + " 不能为空", HttpStatus.BAD_REQUEST);
        }
        return value.trim();
    }
}
