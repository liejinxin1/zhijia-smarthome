package com.zhijia.cloud.service;

import java.util.Set;

/** 设备程序（dp-*）allocate 支持的类型，与 App 多设备模拟一致。 */
public final class DeviceProgramTypes {
    private DeviceProgramTypes() {}

    public static final Set<String> ALLOCATABLE =
            Set.of("light", "lock", "ac", "fan_light");

    public static boolean isAllocatable(String deviceType) {
        return deviceType != null && ALLOCATABLE.contains(deviceType);
    }
}