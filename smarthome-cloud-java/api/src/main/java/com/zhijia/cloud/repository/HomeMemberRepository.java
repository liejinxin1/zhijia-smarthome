package com.zhijia.cloud.repository;

import com.zhijia.cloud.entity.HomeMemberEntity;
import com.zhijia.cloud.entity.HomeMemberId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HomeMemberRepository extends JpaRepository<HomeMemberEntity, HomeMemberId> {
    Optional<HomeMemberEntity> findByHomeIdAndUserId(String homeId, String userId);
    List<HomeMemberEntity> findByUserId(String userId);
    List<HomeMemberEntity> findByHomeId(String homeId);
    void deleteByHomeId(String homeId);
}