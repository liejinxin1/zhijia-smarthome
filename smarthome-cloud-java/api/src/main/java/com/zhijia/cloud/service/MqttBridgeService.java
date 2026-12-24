package com.zhijia.cloud.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhijia.cloud.config.AppProperties;
import com.zhijia.cloud.entity.DeviceStateEntity;
import com.zhijia.cloud.repository.DeviceStateRepository;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.eclipse.paho.client.mqttv3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** API 内 MQTT 客户端：订阅 state 写 DB，发布 lifecycle/cmd。 */
@Service
public class MqttBridgeService implements MqttCallback {
    private static final Logger log = LoggerFactory.getLogger("zhijia.mqtt");

    private final AppProperties props;
    private final DeviceStateRepository deviceStateRepository;
    private final DeviceProgramMqttEventService deviceProgramMqttEventService;
    private final ObjectMapper objectMapper;
    private MqttClient client;

    public MqttBridgeService(
            AppProperties props,
            DeviceStateRepository deviceStateRepository,
            DeviceProgramMqttEventService deviceProgramMqttEventService,
            ObjectMapper objectMapper) {
        this.props = props;
        this.deviceStateRepository = deviceStateRepository;
        this.deviceProgramMqttEventService = deviceProgramMqttEventService;
        this.objectMapper = objectMapper;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void startBridge() {
        Thread t = new Thread(this::connectAndLoop, "mqtt-bridge");
        t.setDaemon(true);
        t.start();
    }

    private void connectAndLoop() {
        try {
            String broker = "tcp://" + props.getMqttHost() + ":" + props.getMqttPort();
            client = new MqttClient(broker, MqttClient.generateClientId());
            client.setCallback(this);
            MqttConnectOptions opts = new MqttConnectOptions();
            opts.setAutomaticReconnect(true);
            opts.setCleanSession(true);
            client.connect(opts);
            client.subscribe("home/+/device/+/state", 1);
            client.subscribe("home/+/device/+/event", 1);
            log.info("MQTT 桥接已订阅 home/+/device/+/state 与 .../event");
        } catch (Exception e) {
            log.warn("MQTT 桥接启动失败（开发环境可无 broker）: {}", e.getMessage());
        }
    }

    @Override
    public void connectionLost(Throwable cause) {
        log.warn("MQTT 连接断开: {}", cause != null ? cause.getMessage() : "");
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        try {
            String text = new String(message.getPayload(), StandardCharsets.UTF_8);
            Map<String, Object> payload = objectMapper.readValue(text, new TypeReference<>() {});
            String[] parts = topic.split("/");
            if (parts.length < 5 || !"home".equals(parts[0]) || !"device".equals(parts[2])) {
                return;
            }
            String suffix = parts[4];
            if ("event".equals(suffix)) {
                String homeId = parts[1];
                String deviceId = parts[3];
                deviceProgramMqttEventService.handleDeviceEvent(homeId, deviceId, payload);
                return;
            }
            if (!"state".equals(suffix)) {
                return;
            }
            String homeId = parts[1];
            String deviceId = parts[3];
            saveState(deviceId, homeId, payload);
        } catch (Exception ignored) {
        }
    }

    @Transactional
    protected void saveState(String deviceId, String homeId, Map<String, Object> payload) {
        DeviceStateEntity row = deviceStateRepository.findById(deviceId).orElse(null);
        if (row == null) {
            row = new DeviceStateEntity();
            row.setDeviceId(deviceId);
            row.setHomeId(homeId);
            row.setPayload(new HashMap<>(payload));
            Object onlineVal = payload.get("online");
            row.setOnline(onlineVal != null ? Boolean.valueOf(String.valueOf(onlineVal)) : Boolean.TRUE);
            row.setUpdatedAt(Instant.now());
        } else {
            row.setHomeId(homeId);
            row.setPayload(new HashMap<>(payload));
            Object onlineVal = payload.get("online");
            row.setOnline(onlineVal != null ? Boolean.valueOf(String.valueOf(onlineVal)) : Boolean.TRUE);
            row.setUpdatedAt(Instant.now());
        }
        if (row.getOnline() == null) {
            Object onlineVal = payload.get("online");
            row.setOnline(onlineVal != null ? Boolean.valueOf(String.valueOf(onlineVal)) : Boolean.TRUE);
        }
        deviceStateRepository.save(row);
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {}

    public void publishLifecycle(Map<String, Object> event) {
        if (client == null || !client.isConnected()) {
            return;
        }
        try {
            String topic = "home/" + event.get("homeId") + "/lifecycle";
            byte[] body = objectMapper.writeValueAsBytes(event);
            client.publish(topic, body, 1, false);
        } catch (Exception e) {
            log.warn("publish lifecycle failed: {}", e.getMessage());
        }
    }

    public void publishCmd(String homeId, String deviceId, Map<String, Object> body) {
        if (client == null || !client.isConnected()) {
            return;
        }
        try {
            String topic = "home/" + homeId + "/device/" + deviceId + "/cmd";
            client.publish(topic, objectMapper.writeValueAsBytes(body), 1, false);
        } catch (Exception e) {
            log.warn("publish cmd failed: {}", e.getMessage());
        }
    }

    @PreDestroy
    public void shutdown() {
        if (client != null) {
            try {
                client.disconnect();
            } catch (Exception ignored) {
            }
        }
    }
}