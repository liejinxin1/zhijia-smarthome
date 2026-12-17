package com.zhijia.cloud.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MosquittoAclStripTest {

    @Test
    void stripUserAclBlock_removesDeviceSection() {
        String acl =
                """
                user other
                topic read home/+/device/other/cmd

                user dp-abc123
                topic read home/+/device/dp-abc123/cmd
                topic write home/+/device/dp-abc123/state
                """;
        String out = MosquittoAclService.stripUserAclBlock(acl, "dp-abc123");
        assertFalse(out.contains("dp-abc123"));
        assertTrue(out.contains("user other"));
    }
}