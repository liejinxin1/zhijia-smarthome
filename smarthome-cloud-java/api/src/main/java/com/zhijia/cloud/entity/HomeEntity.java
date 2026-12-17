package com.zhijia.cloud.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "homes")
public class HomeEntity {
    @Id @Column(length = 36)
    private String id = UUID.randomUUID().toString();
    @Column(length = 128, nullable = false)
    private String name;
    @Column(name = "owner_id", nullable = false, length = 36)
    private String ownerId;
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}