package com.zhijia.cloud.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "devices")
public class DeviceEntity {
    @Id @Column(length = 128)
    private String id;
    @Column(name = "home_id", length = 36, nullable = false)
    private String homeId;
    @Column(length = 128)
    private String name;
    @Column(length = 32)
    private String adapter = "lab";
    @Column(length = 32)
    private String status = "ready";
    @Column(name = "capabilities_status", length = 32)
    private String capabilitiesStatus = "ready";
    @Column(length = 64)
    private String model;
    @Column(length = 64)
    private String manufacturer;
    @Column(name = "cloud_dependent")
    private boolean cloudDependent;
    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getHomeId() { return homeId; }
    public void setHomeId(String homeId) { this.homeId = homeId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAdapter() { return adapter; }
    public void setAdapter(String adapter) { this.adapter = adapter; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCapabilitiesStatus() { return capabilitiesStatus; }
    public void setCapabilitiesStatus(String capabilitiesStatus) { this.capabilitiesStatus = capabilitiesStatus; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }
    public boolean isCloudDependent() { return cloudDependent; }
    public void setCloudDependent(boolean cloudDependent) { this.cloudDependent = cloudDependent; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}