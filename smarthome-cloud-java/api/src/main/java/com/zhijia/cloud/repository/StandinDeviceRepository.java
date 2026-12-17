package com.zhijia.cloud.repository;

import com.zhijia.cloud.entity.StandinDeviceEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StandinDeviceRepository extends JpaRepository<StandinDeviceEntity, String> {
    List<StandinDeviceEntity> findByBoundHomeIdIsNullAndStatus(String status);

    List<StandinDeviceEntity> findAllByOrderByIdAsc();
}