package com.zhijia.cloud.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** 资源编号校验：空值不合规，去掉空格后才能继续查库。 */
class ResourceIdsTest {
    @Test
    void require_trimsValidId() {
        assertEquals("home-1", ResourceIds.require("  home-1  ", "home_id"));
    }

    @Test
    void require_rejectsBlank() {
        ApiException ex = assertThrows(ApiException.class, () -> ResourceIds.require("  ", "session_id"));
        assertEquals(40001, ex.getCode());
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
}
