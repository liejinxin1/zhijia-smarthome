package com.zhijia.cloud.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "home_members")
@IdClass(HomeMemberId.class)
public class HomeMemberEntity {
    @Id @Column(name = "home_id", length = 36)
    private String homeId;
    @Id @Column(name = "user_id", length = 36)
    private String userId;
    @Column(length = 32)
    private String role = "owner";

    public String getHomeId() { return homeId; }
    public void setHomeId(String homeId) { this.homeId = homeId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
}