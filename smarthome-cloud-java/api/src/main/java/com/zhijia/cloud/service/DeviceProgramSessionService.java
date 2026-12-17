package com.zhijia.cloud.service;

import com.zhijia.cloud.entity.CommissioningSessionEntity;
import com.zhijia.cloud.repository.StandinDeviceRepository;
import org.springframework.stereotype.Service;

/** 释放未绑定的 dp-* 占位，避免出现在 devices:discoverable。 */
@Service
public class DeviceProgramSessionService {
    private final StandinDeviceRepository standinRepository;
    private final MosquittoAclService mosquittoAcl;

    public DeviceProgramSessionService(
            StandinDeviceRepository standinRepository, MosquittoAclService mosquittoAcl) {
        this.standinRepository = standinRepository;
        this.mosquittoAcl = mosquittoAcl;
    }

    public void releasePending(CommissioningSessionEntity session) {
        if (session == null) {
            return;
        }
        String deviceId = session.getPendingDeviceTempId();
        if (deviceId == null || !deviceId.startsWith("dp-")) {
            session.setPendingDeviceTempId(null);
            return;
        }
        standinRepository.findById(deviceId).ifPresent(row -> {
            if (row.getBoundHomeId() == null) {
                try {
                    mosquittoAcl.removeDeviceMqttUser(deviceId);
                } catch (Exception ignored) {
                    // 会话取消时尽力清理 Broker，不因失败阻断会话状态更新
                }
                standinRepository.delete(row);
            }
        });
        session.setPendingDeviceTempId(null);
    }
}