package com.zhijia.cloud.web;

import com.zhijia.cloud.config.AppProperties;
import com.zhijia.cloud.entity.StandinDeviceEntity;
import com.zhijia.cloud.repository.StandinDeviceRepository;
import com.zhijia.cloud.service.MosquittoAclService;
import com.zhijia.cloud.service.StandinRunnerService;
import com.zhijia.cloud.service.ThingTemplates;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * 管理接口（非 App 产品 API）：注册/启停替身。
 * 使用 Header {@code X-Admin-Token}，避免未授权批量创建设备。
 */
@RestController
@RequestMapping("/_admin")
public class AdminController {
    private final AppProperties props;
    private final StandinDeviceRepository standinRepository;
    private final MosquittoAclService mosquittoAcl;
    private final StandinRunnerService standinRunner;

    public AdminController(
            AppProperties props,
            StandinDeviceRepository standinRepository,
            MosquittoAclService mosquittoAcl,
            StandinRunnerService standinRunner) {
        this.props = props;
        this.standinRepository = standinRepository;
        this.mosquittoAcl = mosquittoAcl;
        this.standinRunner = standinRunner;
    }

    private void requireAdmin(HttpServletRequest request) {
        String token = request.getHeader("X-Admin-Token");
        if (token == null || !token.equals(props.getAdminToken())) {
            throw new ApiException("forbidden", "管理口令错误", HttpStatus.FORBIDDEN);
        }
    }

    public record RegisterIn(String template, String name, String device_id) {}

    @PostMapping("/standins/register")
    @Transactional
    public Map<String, Object> register(@RequestBody RegisterIn body, HttpServletRequest request) {
        requireAdmin(request);
        String deviceType = ThingTemplates.normalizeType(body.template());
        ThingTemplates.TemplateInfo tpl = ThingTemplates.get(deviceType);
        if (tpl == null) {
            throw new ApiException("invalid_request", "未知模板: " + body.template(), HttpStatus.BAD_REQUEST);
        }
        Set<String> existing = new HashSet<>();
        standinRepository.findAll().forEach(s -> existing.add(s.getId()));
        String deviceId =
                body.device_id() != null && !body.device_id().isBlank()
                        ? body.device_id().strip()
                        : ThingTemplates.nextDeviceId(existing, deviceType);
        if (existing.contains(deviceId)) {
            throw new ApiException("conflict", "device_id 已存在", HttpStatus.CONFLICT);
        }
        String pwd = standinRunner.newMqttPassword();
        StandinDeviceEntity row = new StandinDeviceEntity();
        row.setId(deviceId);
        row.setDeviceType(deviceType);
        row.setName(body.name() != null ? body.name() : tpl.defaultName());
        row.setStatus("registered");
        row.setCapabilitiesHint(new LinkedHashMap<>(tpl.capabilitiesHint()));
        row.setMqttUsername(deviceId);
        row.setMqttPassword(pwd);
        mosquittoAcl.ensureDeviceMqttUser(deviceId, pwd);
        standinRepository.save(row);
        Map<String, Object> standin = new LinkedHashMap<>();
        standin.put("id", row.getId());
        standin.put("device_type", row.getDeviceType());
        standin.put("name", row.getName());
        standin.put("status", row.getStatus());
        standin.put("capabilities_hint", row.getCapabilitiesHint());
        return Map.of("standin", standin);
    }

    @PostMapping("/standins/{deviceId}/start")
    @Transactional
    public Map<String, Object> start(@PathVariable String deviceId, HttpServletRequest request) {
        requireAdmin(request);
        StandinDeviceEntity row = standinRepository.findById(deviceId).orElse(null);
        if (row == null) {
            throw new ApiException("not_found", "替身不存在", HttpStatus.NOT_FOUND);
        }
        if (row.getBoundHomeId() != null) {
            throw new ApiException("device_bound", "已绑定家庭，请先解绑", HttpStatus.CONFLICT);
        }
        var started = standinRunner.startStandinContainer(
                row.getId(), row.getDeviceType(), row.getMqttUsername(), row.getMqttPassword(), row.getName());
        if (started.error() != null) {
            row.setStatus("error");
            standinRepository.save(row);
            throw new ApiException("internal", started.error(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
        row.setStatus("running");
        row.setDockerContainerId(started.containerId());
        standinRepository.save(row);
        return Map.of(
                "standin",
                Map.of("id", row.getId(), "status", row.getStatus(), "container_id", started.containerId()));
    }

    @PostMapping("/standins/{deviceId}/stop")
    @Transactional
    public Map<String, Object> stop(@PathVariable String deviceId, HttpServletRequest request) {
        requireAdmin(request);
        StandinDeviceEntity row = standinRepository.findById(deviceId).orElse(null);
        if (row == null) {
            throw new ApiException("not_found", "替身不存在", HttpStatus.NOT_FOUND);
        }
        standinRunner.stopStandinContainer(deviceId);
        row.setStatus("stopped");
        row.setDockerContainerId(null);
        standinRepository.save(row);
        return Map.of("standin", Map.of("id", row.getId(), "status", row.getStatus()));
    }

    @GetMapping("/standins")
    @Transactional(readOnly = true)
    public Map<String, Object> list(HttpServletRequest request) {
        requireAdmin(request);
        List<Map<String, Object>> standins = new ArrayList<>();
        for (StandinDeviceEntity s : standinRepository.findAllByOrderByIdAsc()) {
            standins.add(
                    Map.of(
                            "id",
                            s.getId(),
                            "device_type",
                            s.getDeviceType(),
                            "name",
                            s.getName(),
                            "status",
                            s.getStatus(),
                            "bound_home_id",
                            s.getBoundHomeId() != null ? s.getBoundHomeId() : "",
                            "discoverable",
                            s.getBoundHomeId() == null && "running".equals(s.getStatus())));
        }
        return Map.of("standins", standins);
    }
}