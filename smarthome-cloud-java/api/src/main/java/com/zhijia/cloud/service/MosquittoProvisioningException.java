package com.zhijia.cloud.service;

/** Mosquitto 动态账号/ACL 写入失败（allocate 等接口应返回错误，勿把无效 MQTT 凭据下发给设备）。 */
public class MosquittoProvisioningException extends RuntimeException {
    public MosquittoProvisioningException(String message) {
        super(message);
    }

    public MosquittoProvisioningException(String message, Throwable cause) {
        super(message, cause);
    }
}