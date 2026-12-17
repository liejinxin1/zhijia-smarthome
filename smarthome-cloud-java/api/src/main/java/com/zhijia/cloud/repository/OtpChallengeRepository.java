package com.zhijia.cloud.repository;

import com.zhijia.cloud.entity.OtpChallengeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OtpChallengeRepository extends JpaRepository<OtpChallengeEntity, String> {}