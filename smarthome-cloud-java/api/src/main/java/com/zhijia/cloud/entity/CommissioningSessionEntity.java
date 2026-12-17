package com.zhijia.cloud.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "commissioning_sessions")
public class CommissioningSessionEntity {
    @Id @Column(length = 36)
    private String id = UUID.randomUUID().toString();
    @Column(name = "home_id", length = 36, nullable = false)
    private String homeId;
    @Column(length = 32, nullable = false)
    private String channel;
    @Column(name = "commissioning_token", length = 128, nullable = false)
    private String commissioningToken;
    @Column(length = 32)
    private String status = "open";
    @Column(name = "client_session_id", length = 128)
    private String clientSessionId;
    @Column(name = "pending_device_temp_id", length = 128)
    private String pendingDeviceTempId;
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getHomeId() { return homeId; }
    public void setHomeId(String homeId) { this.homeId = homeId; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getCommissioningToken() { return commissioningToken; }
    public void setCommissioningToken(String commissioningToken) { this.commissioningToken = commissioningToken; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getClientSessionId() { return clientSessionId; }
    public void setClientSessionId(String clientSessionId) { this.clientSessionId = clientSessionId; }
    public String getPendingDeviceTempId() { return pendingDeviceTempId; }
    public void setPendingDeviceTempId(String pendingDeviceTempId) { this.pendingDeviceTempId = pendingDeviceTempId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}