package com.zhijia.cloud.repository;

import com.zhijia.cloud.entity.DeviceEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceRepository extends JpaRepository<DeviceEntity, String> {
    List<DeviceEntity> findByHomeId(String homeId);
    void deleteByHomeId(String homeId);
}