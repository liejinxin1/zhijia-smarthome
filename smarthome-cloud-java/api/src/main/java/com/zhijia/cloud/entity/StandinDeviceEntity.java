package com.zhijia.cloud.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 已注册、尚未绑定家庭的替身（lab 仓 inventory）。 */
@Entity
@Table(name = "standin_devices")
public class StandinDeviceEntity {
    @Id @Column(length = 128)
    private String id;
    @Column(name = "device_type", length = 32, nullable = false)
    private String deviceType;
    @Column(length = 128, nullable = false)
    private String name;
    @Column(length = 32)
    private String status = "registered";
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "capabilities_hint", columnDefinition = "jsonb")
    private Map<String, Object> capabilitiesHint = new HashMap<>();
    @Column(name = "mqtt_username", length = 128, nullable = false)
    private String mqttUsername;
    @Column(name = "mqtt_password", length = 128, nullable = false)
    private String mqttPassword;
    @Column(name = "bound_home_id", length = 36)
    private String boundHomeId;
    @Column(name = "docker_container_id", length = 128)
    private String dockerContainerId;
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getDeviceType() { return deviceType; }
    public void setDeviceType(String deviceType) { this.deviceType = deviceType; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Map<String, Object> getCapabilitiesHint() { return capabilitiesHint; }
    public void setCapabilitiesHint(Map<String, Object> capabilitiesHint) { this.capabilitiesHint = capabilitiesHint; }
    public String getMqttUsername() { return mqttUsername; }
    public void setMqttUsername(String mqttUsername) { this.mqttUsername = mqttUsername; }
    public String getMqttPassword() { return mqttPassword; }
    public void setMqttPassword(String mqttPassword) { this.mqttPassword = mqttPassword; }
    public String getBoundHomeId() { return boundHomeId; }
    public void setBoundHomeId(String boundHomeId) { this.boundHomeId = boundHomeId; }
    public String getDockerContainerId() { return dockerContainerId; }
    public void setDockerContainerId(String dockerContainerId) { this.dockerContainerId = dockerContainerId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}