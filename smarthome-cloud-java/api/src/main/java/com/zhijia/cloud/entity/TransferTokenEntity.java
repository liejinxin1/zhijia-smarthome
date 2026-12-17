package com.zhijia.cloud.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "transfer_tokens")
public class TransferTokenEntity {
    @Id @Column(length = 128)
    private String token;
    @Column(name = "device_id", length = 128, nullable = false)
    private String deviceId;
    @Column(name = "home_id", length = 36, nullable = false)
    private String homeId;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Column(name = "used_at")
    private Instant usedAt;

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }
    public String getHomeId() { return homeId; }
    public void setHomeId(String homeId) { this.homeId = homeId; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public Instant getUsedAt() { return usedAt; }
    public void setUsedAt(Instant usedAt) { this.usedAt = usedAt; }
}