package com.zhijia.cloud.service;

import com.zhijia.cloud.config.AppProperties;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 用 Docker 拉起/停止替身——每台设备一个容器，走真实 MQTT。 */
@Service
public class StandinRunnerService {
    private static final Logger log = LoggerFactory.getLogger("zhijia.standin");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppProperties props;

    public StandinRunnerService(AppProperties props) {
        this.props = props;
    }

    public record StartResult(String containerId, String error) {}

    public StartResult startStandinContainer(
            String deviceId, String deviceType, String mqttUser, String mqttPassword, String name) {
        String containerName = "standin-" + deviceId;
        docker("rm", "-f", containerName);

        int mqttPort = props.getHostMqttPort();
        List<String> cmd = new ArrayList<>();
        cmd.add("docker");
        cmd.add("run");
        cmd.add("-d");
        cmd.add("--name");
        cmd.add(containerName);
        cmd.add("--network");
        cmd.add("host");
        cmd.add("--restart");
        cmd.add("unless-stopped");
        cmd.add("-e");
        cmd.add("DEVICE_ID=" + deviceId);
        cmd.add("-e");
        cmd.add("DEVICE_TYPE=" + deviceType);
        cmd.add("-e");
        cmd.add("DEVICE_NAME=" + name);
        cmd.add("-e");
        cmd.add("MQTT_HOST=127.0.0.1");
        cmd.add("-e");
        cmd.add("MQTT_PORT=" + mqttPort);
        cmd.add("-e");
        cmd.add("MQTT_USERNAME=" + mqttUser);
        cmd.add("-e");
        cmd.add("MQTT_PASSWORD=" + mqttPassword);
        cmd.add(props.getStandinImage());

        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(false);
            Process p = pb.start();
            String stdout = new String(p.getInputStream().readAllBytes());
            String stderr = new String(p.getErrorStream().readAllBytes());
            int code = p.waitFor();
            if (code != 0) {
                log.error("docker run 失败: {}", stderr);
                return new StartResult(null, stderr.isBlank() ? "docker run failed" : stderr.trim());
            }
            String cid = stdout.trim();
            if (cid.length() > 12) {
                cid = cid.substring(0, 12);
            }
            return new StartResult(cid, null);
        } catch (Exception e) {
            return new StartResult(null, e.getMessage());
        }
    }

    public void stopStandinContainer(String deviceId) {
        docker("rm", "-f", "standin-" + deviceId);
    }

    public String newMqttPassword() {
        byte[] bytes = new byte[18];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private void docker(String... args) {
        try {
            List<String> cmd = new ArrayList<>();
            cmd.add("docker");
            cmd.addAll(List.of(args));
            new ProcessBuilder(cmd).start().waitFor();
        } catch (Exception ignored) {
        }
    }
}