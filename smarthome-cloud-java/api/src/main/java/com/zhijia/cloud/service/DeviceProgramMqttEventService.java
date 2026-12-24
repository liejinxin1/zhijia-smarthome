package com.zhijia.cloud.service;

import com.zhijia.cloud.entity.DeviceEntity;
import com.zhijia.cloud.repository.DeviceRepository;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 处理设备经 MQTT event 主题上报的模拟设备专用事件（不经过控制端用户会话）。
 */
@Service
public class DeviceProgramMqttEventService {
    private static final Logger log = LoggerFactory.getLogger("zhijia.device_program");
    /** 与 App [DeviceProgramSelfReset.MQTT_EVENT_WIRE] 一致 */
    public static final String SELF_RESET_EVENT = "device_program_self_reset";

    private final DeviceRepository deviceRepository;
    private final DeviceUnbindService deviceUnbindService;

    public DeviceProgramMqttEventService(
            DeviceRepository deviceRepository, @Lazy DeviceUnbindService deviceUnbindService) {
        this.deviceRepository = deviceRepository;
        this.deviceUnbindService = deviceUnbindService;
    }

    @Transactional
    public void handleDeviceEvent(String homeId, String deviceId, Map<String, Object> payload) {
        if (deviceId == null || !deviceId.startsWith("dp-")) {
            return;
        }
        Object wire = payload.get("event");
        if (!SELF_RESET_EVENT.equals(String.valueOf(wire))) {
            return;
        }
        Object payloadDeviceId = payload.get("deviceId");
        if (payloadDeviceId != null && !deviceId.equals(String.valueOf(payloadDeviceId))) {
            log.warn("设备程序自助解绑 deviceId 与 topic 不一致 topic={} payload={}", deviceId, payloadDeviceId);
            return;
        }
        DeviceEntity device = deviceRepository.findById(deviceId).orElse(null);
        if (device == null || !homeId.equals(device.getHomeId())) {
            log.warn("设备程序自助解绑未找到绑定 home={} device={}", homeId, deviceId);
            return;
        }
        deviceUnbindService.unbindFromHome(homeId, device);
        log.info("设备程序自助解绑完成 home={} device={}", homeId, deviceId);
    }
}