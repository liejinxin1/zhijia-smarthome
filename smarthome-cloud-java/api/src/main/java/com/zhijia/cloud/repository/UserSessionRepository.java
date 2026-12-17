package com.zhijia.cloud.repository;

import com.zhijia.cloud.entity.UserSessionEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserSessionRepository extends JpaRepository<UserSessionEntity, String> {
    Optional<UserSessionEntity> findByRefreshTokenHash(String refreshTokenHash);
    List<UserSessionEntity> findByUserIdOrderByCreatedAtDesc(String userId);
    void deleteByUserId(String userId);
}