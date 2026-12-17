package com.zhijia.cloud.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** OTP 挑战：验证码只存 bcrypt 哈希，防止库泄露即泄密。 */
@Entity
@Table(name = "otp_challenges", indexes = @Index(name = "ix_otp_dest_created", columnList = "destination,created_at"))
public class OtpChallengeEntity {
    @Id @Column(length = 36)
    private String id = UUID.randomUUID().toString();
    @Column(length = 16, nullable = false)
    private String channel;
    @Column(length = 255, nullable = false)
    private String destination;
    @Column(length = 64, nullable = false)
    private String purpose;
    @Column(name = "code_hash", length = 128, nullable = false)
    private String codeHash;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    private int attempts;
    @Column(name = "consumed_at")
    private Instant consumedAt;
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public String getCodeHash() { return codeHash; }
    public void setCodeHash(String codeHash) { this.codeHash = codeHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public Instant getConsumedAt() { return consumedAt; }
    public void setConsumedAt(Instant consumedAt) { this.consumedAt = consumedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}