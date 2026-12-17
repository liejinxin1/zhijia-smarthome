package com.zhijia.cloud.service;

import com.zhijia.cloud.config.AppProperties;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 把替身 / 设备程序（dp-*）的 MQTT 账号写入 Mosquitto 动态 passwd/ACL。
 *
 * <p>API 跑在 Docker 内且挂载 {@code /mosquitto/dynamic} 时，直接调用容器内的
 * {@code mosquitto_passwd} 写共享卷（与原先行为一致）。
 *
 * <p>API 在 Windows/macOS 本机 IDEA 运行时通常没有 {@code mosquitto_passwd}，此时通过
 * {@code docker exec} 在 Mosquitto 容器内写 {@code /mosquitto/dynamic}，勿写在宿主机的
 * {@code E:\mosquitto\dynamic} 等路径（与 compose 卷不是同一份数据）。
 */
@Service
public class MosquittoAclService {
    private static final Logger log = LoggerFactory.getLogger("zhijia.mosquitto");

    /** 容器内动态配置目录（与 {@code docker-compose.yml} 卷挂载点一致）。 */
    static final String CONTAINER_DYNAMIC_DIR = "/mosquitto/dynamic";
    static final String CONTAINER_PASSWD = CONTAINER_DYNAMIC_DIR + "/passwd";
    static final String CONTAINER_ACL = CONTAINER_DYNAMIC_DIR + "/acl";

    private final AppProperties props;
    private volatile Boolean localPasswdAvailable;

    public MosquittoAclService(AppProperties props) {
        this.props = props;
    }

    private Path dynamicDir() throws IOException {
        Path p = Path.of(props.getMosquittoDynamicDir());
        Files.createDirectories(p);
        return p;
    }

    /** 是否通过 docker exec 管理 Mosquitto（见 {@code app.mosquitto-manage-via-docker}）。 */
    boolean manageViaDockerExec() {
        Boolean forced = props.getMosquittoManageViaDocker();
        if (forced != null) {
            return forced;
        }
        // 与 Python 版 auto 一致：宿主机跑 API 时即使用户装了 Mosquitto，也不写本机盘符下的 dynamic 目录
        if (!Files.exists(Path.of("/.dockerenv"))) {
            return true;
        }
        return !isLocalMosquittoPasswdAvailable();
    }

    private boolean isLocalMosquittoPasswdAvailable() {
        Boolean cached = localPasswdAvailable;
        if (cached != null) {
            return cached;
        }
        synchronized (this) {
            if (localPasswdAvailable != null) {
                return localPasswdAvailable;
            }
            boolean ok;
            try {
                Process proc =
                        new ProcessBuilder("mosquitto_passwd", "-h")
                                .redirectErrorStream(true)
                                .start();
                proc.getInputStream().readAllBytes();
                proc.waitFor();
                ok = true;
            } catch (IOException e) {
                ok = false;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                ok = false;
            }
            localPasswdAvailable = ok;
            if (!ok) {
                log.info(
                        "本机未找到可用的 mosquitto_passwd，将使用 docker exec 写入容器 {} 的 {}",
                        props.getMosquittoContainer(),
                        CONTAINER_DYNAMIC_DIR);
            }
            return ok;
        }
    }

    /** 解绑或释放占位时撤销设备 MQTT 账号与 ACL 片段。 */
    public void removeDeviceMqttUser(String deviceId) {
        try {
            if (manageViaDockerExec()) {
                removeViaDockerExec(deviceId);
            } else {
                removeViaLocalVolume(deviceId);
            }
            reloadMosquitto();
        } catch (MosquittoProvisioningException e) {
            throw e;
        } catch (Exception e) {
            throw new MosquittoProvisioningException("无法在 Mosquitto 中删除设备 MQTT 账号: " + deviceId, e);
        }
    }

    public void ensureDeviceMqttUser(String deviceId, String password) {
        try {
            if (manageViaDockerExec()) {
                ensureViaDockerExec(deviceId, password);
            } else {
                ensureViaLocalVolume(deviceId, password);
            }
            reloadMosquitto();
        } catch (MosquittoProvisioningException e) {
            throw e;
        } catch (Exception e) {
            throw new MosquittoProvisioningException(
                    "无法在 Mosquitto 中注册设备 MQTT 账号，请确认 mosquitto 容器已启动且 MOSQUITTO_CONTAINER 配置正确",
                    e);
        }
    }

    private void ensureViaLocalVolume(String deviceId, String password) throws IOException, InterruptedException {
        Path dir = dynamicDir();
        Path passwd = dir.resolve("passwd");
        if (!Files.exists(passwd)) {
            Files.createFile(passwd);
        }
        int code = runProcess(
                List.of("mosquitto_passwd", "-b", passwd.toString(), deviceId, password),
                null);
        if (code != 0) {
            throw new MosquittoProvisioningException("mosquitto_passwd 执行失败（退出码 " + code + "）");
        }
        appendDeviceAclLocal(deviceId);
    }

    private void ensureViaDockerExec(String deviceId, String password)
            throws IOException, InterruptedException {
        String container = props.getMosquittoContainer();
        int code = runProcess(
                List.of(
                        "docker",
                        "exec",
                        container,
                        "mosquitto_passwd",
                        "-b",
                        CONTAINER_PASSWD,
                        deviceId,
                        password),
                null);
        if (code != 0) {
            throw new MosquittoProvisioningException(
                    "docker exec mosquitto_passwd 失败（退出码 "
                            + code
                            + "）。请检查容器名 "
                            + container
                            + " 与 docker CLI 是否可用");
        }
        appendDeviceAclDocker(deviceId, container);
    }

    public void reloadMosquitto() {
        String name = props.getMosquittoContainer();
        try {
            int code = runProcess(List.of("docker", "kill", "-s", "HUP", name), null);
            if (code != 0) {
                throw new MosquittoProvisioningException(
                        "向 Mosquitto 发送 SIGHUP 失败（退出码 " + code + "），容器名: " + name);
            }
        } catch (MosquittoProvisioningException e) {
            throw e;
        } catch (Exception e) {
            throw new MosquittoProvisioningException("重新加载 Mosquitto 配置失败: " + e.getMessage(), e);
        }
    }

    public void appendDeviceAcl(String deviceId) throws IOException {
        if (manageViaDockerExec()) {
            try {
                appendDeviceAclDocker(deviceId, props.getMosquittoContainer());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("写入 ACL 被中断", e);
            }
        } else {
            appendDeviceAclLocal(deviceId);
        }
    }

    private void appendDeviceAclLocal(String deviceId) throws IOException {
        Path acl = dynamicDir().resolve("acl");
        String block = aclBlock(deviceId);
        String current = Files.exists(acl) ? Files.readString(acl, StandardCharsets.UTF_8) : "";
        String marker = "user " + deviceId;
        if (!current.contains(marker)) {
            Files.writeString(
                    acl,
                    block,
                    StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
            log.info("已写入 MQTT ACL: {}", deviceId);
        }
    }

    private void appendDeviceAclDocker(String deviceId, String container)
            throws IOException, InterruptedException {
        String marker = "user " + deviceId;
        String current = readContainerFile(container, CONTAINER_ACL);
        if (current.contains(marker)) {
            return;
        }
        String block = aclBlock(deviceId);
        int appendCode =
                runProcess(
                        List.of(
                                "docker",
                                "exec",
                                "-i",
                                container,
                                "sh",
                                "-c",
                                "cat >> " + CONTAINER_ACL),
                        block.getBytes(StandardCharsets.UTF_8));
        if (appendCode != 0) {
            throw new MosquittoProvisioningException("docker exec 写入 ACL 失败（退出码 " + appendCode + "）");
        }
        log.info("已写入 MQTT ACL（容器）: {}", deviceId);
    }

    private String readContainerFile(String container, String pathInContainer)
            throws IOException, InterruptedException {
        Process proc =
                new ProcessBuilder("docker", "exec", container, "cat", pathInContainer)
                        .redirectErrorStream(true)
                        .start();
        String out = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        proc.waitFor();
        return out;
    }

    private void removeViaLocalVolume(String deviceId) throws IOException, InterruptedException {
        Path passwd = dynamicDir().resolve("passwd");
        if (Files.exists(passwd)) {
            int code =
                    runProcess(List.of("mosquitto_passwd", "-D", passwd.toString(), deviceId), null);
            if (code != 0) {
                log.warn("mosquitto_passwd -D 退出码 {}（用户可能已不存在）deviceId={}", code, deviceId);
            }
        }
        stripDeviceAclLocal(deviceId);
    }

    private void removeViaDockerExec(String deviceId) throws IOException, InterruptedException {
        String container = props.getMosquittoContainer();
        int code =
                runProcess(
                        List.of(
                                "docker",
                                "exec",
                                container,
                                "mosquitto_passwd",
                                "-D",
                                CONTAINER_PASSWD,
                                deviceId),
                        null);
        if (code != 0) {
            log.warn("docker exec 删除 MQTT 用户退出码 {} deviceId={}", code, deviceId);
        }
        stripDeviceAclDocker(deviceId, container);
    }

    private void stripDeviceAclLocal(String deviceId) throws IOException {
        Path acl = dynamicDir().resolve("acl");
        if (!Files.exists(acl)) {
            return;
        }
        String updated = stripUserAclBlock(Files.readString(acl, StandardCharsets.UTF_8), deviceId);
        Files.writeString(acl, updated, StandardCharsets.UTF_8);
        log.info("已从 ACL 移除设备: {}", deviceId);
    }

    private void stripDeviceAclDocker(String deviceId, String container)
            throws IOException, InterruptedException {
        String current = readContainerFile(container, CONTAINER_ACL);
        String updated = stripUserAclBlock(current, deviceId);
        if (updated.equals(current)) {
            return;
        }
        int writeCode =
                runProcess(
                        List.of(
                                "docker",
                                "exec",
                                "-i",
                                container,
                                "sh",
                                "-c",
                                "cat > " + CONTAINER_ACL),
                        updated.getBytes(StandardCharsets.UTF_8));
        if (writeCode != 0) {
            throw new MosquittoProvisioningException("docker exec 重写 ACL 失败（退出码 " + writeCode + "）");
        }
        log.info("已从容器 ACL 移除设备: {}", deviceId);
    }

    /** 去掉 {@code user <deviceId>} 起头的 ACL 块。 */
    static String stripUserAclBlock(String aclContent, String deviceId) {
        if (aclContent == null || aclContent.isBlank()) {
            return "";
        }
        String marker = "user " + deviceId;
        int idx = aclContent.indexOf(marker);
        if (idx < 0) {
            return aclContent;
        }
        int blockStart = idx;
        while (blockStart > 0 && aclContent.charAt(blockStart - 1) != '\n') {
            blockStart--;
        }
        int searchFrom = idx + marker.length();
        int nextUser = aclContent.indexOf("\nuser ", searchFrom);
        int blockEnd = nextUser >= 0 ? nextUser : aclContent.length();
        String before = aclContent.substring(0, blockStart).stripTrailing();
        String after = aclContent.substring(blockEnd).stripLeading();
        if (before.isEmpty()) {
            return after.isEmpty() ? "" : after + (after.endsWith("\n") ? "" : "\n");
        }
        if (after.isEmpty()) {
            return before + "\n";
        }
        return before + "\n\n" + after;
    }

    private static String aclBlock(String deviceId) {
        return """

                user %s
                topic read home/+/device/%s/cmd
                topic read home/+/lifecycle
                topic write home/+/device/%s/state
                topic write home/+/device/%s/event
                """
                .formatted(deviceId, deviceId, deviceId, deviceId);
    }

    private int runProcess(List<String> command, byte[] stdin)
            throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        if (stdin != null) {
            pb.redirectInput(ProcessBuilder.Redirect.PIPE);
        }
        Process proc = pb.start();
        if (stdin != null) {
            proc.getOutputStream().write(stdin);
            proc.getOutputStream().close();
        }
        String output = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int code = proc.waitFor();
        if (code != 0) {
            log.error(
                    "外部命令失败 exit={} cmd={} output={}",
                    code,
                    redactCommandForLog(command),
                    sanitizeOutput(output));
        }
        return code;
    }

    /** 日志中隐藏 mosquitto_passwd 明文密码参数。 */
    static List<String> redactCommandForLog(List<String> command) {
        List<String> copy = new ArrayList<>(command);
        int passwdIdx = indexOfIgnoreCase(copy, "mosquitto_passwd");
        if (passwdIdx >= 0 && copy.size() >= passwdIdx + 4) {
            // ... mosquitto_passwd -b <file> <user> <password>
            int bIdx = indexOfIgnoreCase(copy.subList(passwdIdx, copy.size()), "-b");
            if (bIdx >= 0) {
                int absUser = passwdIdx + bIdx + 2;
                if (copy.size() > absUser + 1) {
                    copy.set(absUser + 1, "****");
                }
            }
        }
        return copy;
    }

    private static int indexOfIgnoreCase(List<String> list, String needle) {
        for (int i = 0; i < list.size(); i++) {
            if (needle.equalsIgnoreCase(list.get(i))) {
                return i;
            }
        }
        return -1;
    }

    private static String sanitizeOutput(String output) {
        if (output.length() > 500) {
            return output.substring(0, 500) + "…";
        }
        return output;
    }
}