package com.zhijia.cloud.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 从环境变量读取的运行时配置（与 docker-compose 注入字段对齐 Python 版）。 */
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private String mqttHost = "127.0.0.1";
    private int mqttPort = 1884;
    private int hostMqttPort = 1884;
    private String jwtSecret = "dev-jwt-secret-change-in-production";
    private String adminToken = "dev-admin-change-me";
    private String internalApiSecret = "dev-internal-secret";
    private boolean mqttAppAnonymous = true;
    private String standinImage = "smarthome-standin:local";
    private String dockerNetwork = "smarthome-cloud-java_default";
    private String mosquittoDynamicDir = "/mosquitto/dynamic";
    /**
     * Mosquitto 容器名，用于 {@code docker exec} / {@code docker kill -s HUP}。
     * 默认与 {@code docker-compose.yml} 中 {@code COMPOSE_PROJECT_NAME:-smarthome-cloud-java}-mosquitto-1 一致。
     * 环境变量：{@code MOSQUITTO_CONTAINER} 或 Spring {@code APP_MOSQUITTO_CONTAINER}。
     */
    private String mosquittoContainer = "smarthome-cloud-java-mosquitto-1";
    /**
     * 是否强制用 docker exec 写 Mosquitto 动态目录。
     * <ul>
     *   <li>{@code null}（默认）：自动——宿主机跑 API 走 docker exec，compose 容器内走共享卷 +本机 mosquitto_passwd</li>
     *   <li>{@code true}/{@code false}：强制开关</li>
     * </ul>
     * 仅通过环境变量 {@code APP_MOSQUITTO_MANAGE_VIA_DOCKER} 设置，不要写在 {@code application.yml}（避免占位符绑定失败）。
     */
    private Boolean mosquittoManageViaDocker;
    private int otpLength = 6;
    private int otpTtlSeconds = 600;
    private int otpResendCooldownSeconds = 60;
    private int otpMaxAttempts = 5;
    private int otpHourlySendLimit = 10;
    /**
     * 是否使用固定验证码（仅本机联调临时开关）。
     * 正式环境务必设为 false，否则会一直下发同一个码，存在安全风险。
     * 对应配置项：app.otp-dev-fixed-enabled / 环境变量 APP_OTP_DEV_FIXED_ENABLED
     */
    private boolean otpDevFixedEnabled = true;
    /**
     * 联调开启时的固定验证码内容，默认 123456，与旧假云习惯一致，方便 App 直接填写。
     * 对应配置项：app.otp-dev-fixed-code / 环境变量 APP_OTP_DEV_FIXED_CODE
     */
    private String otpDevFixedCode = "123456";
    private int accessTokenTtlSeconds = 3600;
    private int refreshTokenTtlSeconds = 2592000;
    private int stepUpTtlSeconds = 300;

    public String getMqttHost() { return mqttHost; }
    public void setMqttHost(String mqttHost) { this.mqttHost = mqttHost; }
    public int getMqttPort() { return mqttPort; }
    public void setMqttPort(int mqttPort) { this.mqttPort = mqttPort; }
    public int getHostMqttPort() { return hostMqttPort; }
    public void setHostMqttPort(int hostMqttPort) { this.hostMqttPort = hostMqttPort; }
    public String getJwtSecret() { return jwtSecret; }
    public void setJwtSecret(String jwtSecret) { this.jwtSecret = jwtSecret; }
    public String getAdminToken() { return adminToken; }
    public void setAdminToken(String adminToken) { this.adminToken = adminToken; }
    public String getInternalApiSecret() { return internalApiSecret; }
    public void setInternalApiSecret(String internalApiSecret) { this.internalApiSecret = internalApiSecret; }
    public boolean isMqttAppAnonymous() { return mqttAppAnonymous; }
    public void setMqttAppAnonymous(boolean mqttAppAnonymous) { this.mqttAppAnonymous = mqttAppAnonymous; }
    public String getStandinImage() { return standinImage; }
    public void setStandinImage(String standinImage) { this.standinImage = standinImage; }
    public String getDockerNetwork() { return dockerNetwork; }
    public void setDockerNetwork(String dockerNetwork) { this.dockerNetwork = dockerNetwork; }
    public String getMosquittoDynamicDir() { return mosquittoDynamicDir; }
    public void setMosquittoDynamicDir(String mosquittoDynamicDir) { this.mosquittoDynamicDir = mosquittoDynamicDir; }
    public String getMosquittoContainer() { return mosquittoContainer; }
    public void setMosquittoContainer(String mosquittoContainer) { this.mosquittoContainer = mosquittoContainer; }
    public Boolean getMosquittoManageViaDocker() { return mosquittoManageViaDocker; }
    public void setMosquittoManageViaDocker(Boolean mosquittoManageViaDocker) {
        this.mosquittoManageViaDocker = mosquittoManageViaDocker;
    }
    public int getOtpLength() { return otpLength; }
    public void setOtpLength(int otpLength) { this.otpLength = otpLength; }
    public int getOtpTtlSeconds() { return otpTtlSeconds; }
    public void setOtpTtlSeconds(int otpTtlSeconds) { this.otpTtlSeconds = otpTtlSeconds; }
    public int getOtpResendCooldownSeconds() { return otpResendCooldownSeconds; }
    public void setOtpResendCooldownSeconds(int v) { this.otpResendCooldownSeconds = v; }
    public int getOtpMaxAttempts() { return otpMaxAttempts; }
    public void setOtpMaxAttempts(int otpMaxAttempts) { this.otpMaxAttempts = otpMaxAttempts; }
    public int getOtpHourlySendLimit() { return otpHourlySendLimit; }
    public void setOtpHourlySendLimit(int v) { this.otpHourlySendLimit = v; }
    public boolean isOtpDevFixedEnabled() { return otpDevFixedEnabled; }
    public void setOtpDevFixedEnabled(boolean otpDevFixedEnabled) { this.otpDevFixedEnabled = otpDevFixedEnabled; }
    public String getOtpDevFixedCode() { return otpDevFixedCode; }
    public void setOtpDevFixedCode(String otpDevFixedCode) { this.otpDevFixedCode = otpDevFixedCode; }
    public int getAccessTokenTtlSeconds() { return accessTokenTtlSeconds; }
    public void setAccessTokenTtlSeconds(int v) { this.accessTokenTtlSeconds = v; }
    public int getRefreshTokenTtlSeconds() { return refreshTokenTtlSeconds; }
    public void setRefreshTokenTtlSeconds(int v) { this.refreshTokenTtlSeconds = v; }
    public int getStepUpTtlSeconds() { return stepUpTtlSeconds; }
    public void setStepUpTtlSeconds(int v) { this.stepUpTtlSeconds = v; }
}