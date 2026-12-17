package com.zhijia.cloud.service;

import com.zhijia.cloud.entity.DeviceEntity;
import com.zhijia.cloud.repository.DeviceRepository;
import com.zhijia.cloud.repository.DeviceStateRepository;
import com.zhijia.cloud.repository.StandinDeviceRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 正式解绑：通知设备端、撤销 MQTT 凭据、清理库内状态与设备程序占位。
 */
@Service
public class DeviceUnbindService {
    private static final Logger log = LoggerFactory.getLogger("zhijia.device");

    private final DeviceRepository deviceRepository;
    private final DeviceStateRepository deviceStateRepository;
    private final StandinDeviceRepository standinDeviceRepository;
    private final MosquittoAclService mosquittoAcl;
    private final MqttBridgeService mqttBridge;
    private final SecurityService security;

    public DeviceUnbindService(
            DeviceRepository deviceRepository,
            DeviceStateRepository deviceStateRepository,
            StandinDeviceRepository standinDeviceRepository,
            MosquittoAclService mosquittoAcl,
            MqttBridgeService mqttBridge,
            SecurityService security) {
        this.deviceRepository = deviceRepository;
        this.deviceStateRepository = deviceStateRepository;
        this.standinDeviceRepository = standinDeviceRepository;
        this.mosquittoAcl = mosquittoAcl;
        this.mqttBridge = mqttBridge;
        this.security = security;
    }

    /**
     * 从家庭移除设备：先发 lifecycle removed（设备仍连着 MQTT 时可收到），再删 Broker 账号与库记录。
     */
    @Transactional
    public void unbindFromHome(String homeId, DeviceEntity device) {
        String deviceId = device.getId();
        publishRemovedLifecycle(homeId, deviceId);
        mosquittoAcl.removeDeviceMqttUser(deviceId);
        deviceStateRepository.findById(deviceId).ifPresent(deviceStateRepository::delete);
        standinDeviceRepository
                .findById(deviceId)
                .ifPresent(
                        standin -> {
                            if (deviceId.startsWith("dp-")) {
                                standinDeviceRepository.delete(standin);
                                log.info("已删除设备程序替身行: {}", deviceId);
                            } else {
                                standin.setBoundHomeId(null);
                                standin.setStatus("registered");
                                standinDeviceRepository.save(standin);
                            }
                        });
        deviceRepository.delete(device);
        log.info("设备已从家庭解绑 homeId={} deviceId={}", homeId, deviceId);
    }

    private void publishRemovedLifecycle(String homeId, String deviceId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("deviceId", deviceId);
        payload.put("homeId", homeId);
        payload.put("reason", "unbound");
        Map<String, Object> lifecycle = new LinkedHashMap<>();
        lifecycle.put("eventId", UUID.randomUUID().toString());
        lifecycle.put("homeId", homeId);
        lifecycle.put("domain", "device");
        lifecycle.put("type", "removed");
        lifecycle.put("ts", security.utcNow().toString());
        lifecycle.put("sourceDeviceId", deviceId);
        lifecycle.put("targetDeviceId", deviceId);
        lifecycle.put("severity", "info");
        lifecycle.put("payload", payload);
        mqttBridge.publishLifecycle(lifecycle);
    }
}