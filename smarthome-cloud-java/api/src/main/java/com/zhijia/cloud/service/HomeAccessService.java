package com.zhijia.cloud.service;

import com.zhijia.cloud.entity.HomeEntity;
import com.zhijia.cloud.repository.HomeMemberRepository;
import com.zhijia.cloud.repository.HomeRepository;
import org.springframework.stereotype.Service;

@Service
public class HomeAccessService {
    private final HomeRepository homeRepository;
    private final HomeMemberRepository homeMemberRepository;

    public HomeAccessService(HomeRepository homeRepository, HomeMemberRepository homeMemberRepository) {
        this.homeRepository = homeRepository;
        this.homeMemberRepository = homeMemberRepository;
    }

    public HomeEntity ensureMember(String userId, String homeId) {
        HomeEntity home = homeRepository.findById(homeId).orElse(null);
        if (home == null) {
            return null;
        }
        if (homeMemberRepository.findByHomeIdAndUserId(homeId, userId).isEmpty()) {
            return null;
        }
        return home;
    }
}