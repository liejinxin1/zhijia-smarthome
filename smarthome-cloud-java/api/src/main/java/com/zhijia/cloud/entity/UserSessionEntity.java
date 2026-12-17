package com.zhijia.cloud.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sessions")
public class UserSessionEntity {
    @Id @Column(length = 36)
    private String id = UUID.randomUUID().toString();
    @Column(name = "user_id", nullable = false)
    private String userId;
    @Column(name = "refresh_token_hash", length = 128, nullable = false)
    private String refreshTokenHash;
    @Column(name = "access_jti", length = 64, nullable = false)
    private String accessJti;
    @Column(name = "device_id", length = 128)
    private String deviceId;
    @Column(name = "device_name", length = 128)
    private String deviceName;
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();
    @Column(name = "last_seen_at")
    private Instant lastSeenAt = Instant.now();
    @Column(name = "revoked_at")
    private Instant revokedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getRefreshTokenHash() { return refreshTokenHash; }
    public void setRefreshTokenHash(String h) { this.refreshTokenHash = h; }
    public String getAccessJti() { return accessJti; }
    public void setAccessJti(String accessJti) { this.accessJti = accessJti; }
    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }
    public String getDeviceName() { return deviceName; }
    public void setDeviceName(String deviceName) { this.deviceName = deviceName; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(Instant lastSeenAt) { this.lastSeenAt = lastSeenAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
}
