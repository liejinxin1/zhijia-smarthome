package com.zhijia.cloud.entity;

import java.io.Serializable;
import java.util.Objects;

public class HomeMemberId implements Serializable {
    private String homeId;
    private String userId;

    public HomeMemberId() {}

    public HomeMemberId(String homeId, String userId) {
        this.homeId = homeId;
        this.userId = userId;
    }

    public String getHomeId() { return homeId; }
    public void setHomeId(String homeId) { this.homeId = homeId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HomeMemberId that)) return false;
        return Objects.equals(homeId, that.homeId) && Objects.equals(userId, that.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(homeId, userId);
    }
}