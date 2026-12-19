package com.zhijia.cloud.web;

import com.zhijia.cloud.entity.*;
import com.zhijia.cloud.repository.*;
import com.zhijia.cloud.config.AppProperties;
import com.zhijia.cloud.service.DeviceProgramSessionService;
import com.zhijia.cloud.service.DeviceProgramTypes;
import com.zhijia.cloud.service.DeviceUnbindService;
import com.zhijia.cloud.service.HomeAccessService;
import com.zhijia.cloud.service.MosquittoAclService;
import com.zhijia.cloud.service.MqttBridgeService;
import com.zhijia.cloud.service.SecurityService;
import com.zhijia.cloud.service.StandinRunnerService;
import com.zhijia.cloud.service.ThingTemplates;
import jakarta.servlet.http.HttpServletRequest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** 设备配网、列表、探活、解绑与转让。 */
@RestController
public class DeviceController {
    private static final Set<String> SKIP_CAP_KEYS = Set.of("deviceId", "homeId", "ts", "name", "deviceType");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthSupport authSupport;
    private final HomeAccessService homeAccess;
    private final CommissioningSessionRepository commissioningSessionRepository;
    private final StandinDeviceRepository standinDeviceRepository;
    private final DeviceRepository deviceRepository;
    private final DeviceStateRepository deviceStateRepository;
    private final TransferTokenRepository transferTokenRepository;
    private final MqttBridgeService mqttBridge;
    private final SecurityService security;
    private final StandinRunnerService standinRunner;
    private final MosquittoAclService mosquittoAcl;
    private final AppProperties appProperties;
    private final DeviceProgramSessionService deviceProgramSession;
    private final DeviceUnbindService deviceUnbindService;

    public DeviceController(
            AuthSupport authSupport,
            HomeAccessService homeAccess,
            CommissioningSessionRepository commissioningSessionRepository,
            StandinDeviceRepository standinDeviceRepository,
            DeviceRepository deviceRepository,
            DeviceStateRepository deviceStateRepository,
            TransferTokenRepository transferTokenRepository,
            MqttBridgeService mqttBridge,
            SecurityService security,
            StandinRunnerService standinRunner,
            MosquittoAclService mosquittoAcl,
            AppProperties appProperties,
            DeviceProgramSessionService deviceProgramSession,
            DeviceUnbindService deviceUnbindService) {
        this.authSupport = authSupport;
        this.homeAccess = homeAccess;
        this.commissioningSessionRepository = commissioningSessionRepository;
        this.standinDeviceRepository = standinDeviceRepository;
        this.deviceRepository = deviceRepository;
        this.deviceStateRepository = deviceStateRepository;
        this.transferTokenRepository = transferTokenRepository;
        this.mqttBridge = mqttBridge;
        this.security = security;
        this.standinRunner = standinRunner;
        this.mosquittoAcl = mosquittoAcl;
        this.appProperties = appProperties;
        this.deviceProgramSession = deviceProgramSession;
        this.deviceUnbindService = deviceUnbindService;
    }

    // POST 的家庭/会话/设备编号都放在 JSON Body 里，字段名继续用 snake_case
    public record OpenSessionIn(String home_id, String channel, String hint, String client_session_id) {}

    public record CancelSessionIn(String home_id, String session_id) {}

    public record CommissionedIn(
            String home_id,
            String session_id,
            String commissioning_token,
            String channel,
            String adapter,
            String public_key,
            List<String> node_ids,
            String model,
            String manufacturer,
            String serial_hint,
            Map<String, Object> capabilities_hint,
            String client_device_temp_id) {}

    public record ProbeIn(String home_id, String device_id) {}

    public record TransferIn(String home_id, String device_id, Integer expires_in) {}

    public record ClaimIn(String home_id, String transfer_token) {}

    public record DeviceProgramAllocateIn(String home_id, String session_id, String device_type, String name) {}

    @PostMapping("/v1/commissioning/sessions/device-program:allocate")
    @Transactional
    public Map<String, Object> allocateDeviceProgram(
            @RequestBody DeviceProgramAllocateIn body,
            HttpServletRequest request) {
        // 先从 Body 取出编号并检查是否合规，再查家庭和会话
        String homeId = ResourceIds.require(body.home_id(), "home_id");
        String sessionId = ResourceIds.require(body.session_id(), "session_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        if (homeAccess.ensureMember(ctx.user().getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        CommissioningSessionEntity s = commissioningSessionRepository.findById(sessionId).orElse(null);
        if (s == null || !homeId.equals(s.getHomeId())) {
            throw new ApiException("invalid_request", "配网会话无效", HttpStatus.BAD_REQUEST);
        }
        if (!"open".equals(s.getStatus()) && !"completing".equals(s.getStatus())) {
            throw new ApiException("invalid_request", "会话已结束", HttpStatus.BAD_REQUEST);
        }
        if (!"ble".equals(s.getChannel())) {
            throw new ApiException("invalid_request", "仅 channel=ble 的会话可分配设备程序位", HttpStatus.BAD_REQUEST);
        }
        String deviceType = ThingTemplates.normalizeType(body.device_type());
        if (!DeviceProgramTypes.isAllocatable(deviceType)) {
            throw new ApiException(
                    "invalid_request",
                    "设备程序当前支持: " + String.join(", ", DeviceProgramTypes.ALLOCATABLE),
                    HttpStatus.BAD_REQUEST);
        }
        ThingTemplates.TemplateInfo tpl = ThingTemplates.get(deviceType);
        if (tpl == null) {
            throw new ApiException("invalid_request", "未知设备类型", HttpStatus.BAD_REQUEST);
        }
        deviceProgramSession.releasePending(s);
        String deviceId = "dp-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String pwd = standinRunner.newMqttPassword();
        StandinDeviceEntity row = new StandinDeviceEntity();
        row.setId(deviceId);
        row.setDeviceType(deviceType);
        row.setName(body.name() != null && !body.name().isBlank() ? body.name() : tpl.defaultName());
        row.setStatus("running");
        row.setCapabilitiesHint(tpl.capabilitiesHint());
        row.setMqttUsername(deviceId);
        row.setMqttPassword(pwd);
        mosquittoAcl.ensureDeviceMqttUser(deviceId, pwd);
        standinDeviceRepository.save(row);
        s.setPendingDeviceTempId(deviceId);
        commissioningSessionRepository.save(s);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("client_device_temp_id", deviceId);
        out.put("device_type", deviceType);
        out.put("mqtt_port", appProperties.getHostMqttPort());
        out.put("mqtt_username", deviceId);
        out.put("mqtt_password", pwd);
        return out;
    }

    @PostMapping("/v1/commissioning/sessions")
    @Transactional
    public Map<String, Object> openSession(@RequestBody OpenSessionIn body, HttpServletRequest request) {
        // 先从 Body 取出 home_id 并检查是否合规，再查家庭
        String homeId = ResourceIds.require(body.home_id(), "home_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        if (homeAccess.ensureMember(ctx.user().getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        String token = urlSafeToken(24);
        CommissioningSessionEntity session = new CommissioningSessionEntity();
        session.setHomeId(homeId);
        session.setChannel(body.channel());
        session.setCommissioningToken(token);
        session.setClientSessionId(body.client_session_id());
        session.setExpiresAt(security.utcNow().plusSeconds(900));
        commissioningSessionRepository.save(session);
        return Map.of(
                "session_id", session.getId(),
                "expires_in", 900,
                "commissioning_token", token,
                "home_id", homeId,
                "channel", body.channel());
    }

    // GET：home_id、session_id 放在查询参数里
    @GetMapping("/v1/commissioning/sessions/detail")
    @Transactional(readOnly = true)
    public Map<String, Object> getSession(
            @RequestParam(value = "home_id", required = false) String homeIdRaw,
            @RequestParam(value = "session_id", required = false) String sessionIdRaw,
            HttpServletRequest request) {
        String homeId = ResourceIds.require(homeIdRaw, "home_id");
        String sessionId = ResourceIds.require(sessionIdRaw, "session_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        if (homeAccess.ensureMember(ctx.user().getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        CommissioningSessionEntity s = commissioningSessionRepository.findById(sessionId).orElse(null);
        if (s == null || !homeId.equals(s.getHomeId())) {
            throw new ApiException("not_found", "会话不存在", HttpStatus.NOT_FOUND);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", s.getStatus());
        out.put("channel", s.getChannel());
        out.put("error_code", null);
        out.put("device_id", null);
        out.put("updated_at", s.getCreatedAt().toString());
        return out;
    }

    @PostMapping("/v1/commissioning/sessions/cancel")
    @Transactional
    public Map<String, Object> cancelSession(@RequestBody CancelSessionIn body, HttpServletRequest request) {
        // 取消会话原来没有 Body，现在 home_id、session_id 都放进 Body
        String homeId = ResourceIds.require(body.home_id(), "home_id");
        String sessionId = ResourceIds.require(body.session_id(), "session_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        if (homeAccess.ensureMember(ctx.user().getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        CommissioningSessionEntity s = commissioningSessionRepository.findById(sessionId).orElse(null);
        if (s == null || !homeId.equals(s.getHomeId())) {
            throw new ApiException("not_found", "会话不存在", HttpStatus.NOT_FOUND);
        }
        deviceProgramSession.releasePending(s);
        s.setStatus("cancelled");
        commissioningSessionRepository.save(s);
        return Map.of(
                "status", s.getStatus(),
                "channel", s.getChannel(),
                "updated_at", security.utcNow().toString());
    }

    @GetMapping("/v1/devices:discoverable")
    @Transactional(readOnly = true)
    public Map<String, Object> discoverable(
            @RequestParam(value = "home_id", required = false) String homeIdRaw,
            HttpServletRequest request) {
        String homeId = ResourceIds.require(homeIdRaw, "home_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        if (homeAccess.ensureMember(ctx.user().getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        List<StandinDeviceEntity> standins = standinDeviceRepository.findByBoundHomeIdIsNullAndStatus("running");
        List<Map<String, Object>> devices = new ArrayList<>();
        for (StandinDeviceEntity s : standins) {
            if (s.getId() != null && s.getId().startsWith("dp-")) {
                continue;
            }
            ThingTemplates.TemplateInfo tpl = ThingTemplates.get(s.getDeviceType());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", s.getId());
            item.put("name", s.getName());
            item.put("device_type", s.getDeviceType());
            item.put("model", tpl != null ? tpl.model() : null);
            item.put("manufacturer", tpl != null ? tpl.manufacturer() : null);
            item.put("capabilities_hint", s.getCapabilitiesHint());
            item.put("adapter_hint", "lab");
            devices.add(item);
        }
        return Map.of("devices", devices);
    }

    @PostMapping("/v1/devices:commissioned")
    @Transactional
    public Map<String, Object> commissioned(@RequestBody CommissionedIn body, HttpServletRequest request) {
        // home_id 从路径改到 Body；原来 Body 里的 session_id 等业务字段保留
        String homeId = ResourceIds.require(body.home_id(), "home_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        if (homeAccess.ensureMember(ctx.user().getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        String sessionId = ResourceIds.require(body.session_id(), "session_id");
        CommissioningSessionEntity s = commissioningSessionRepository.findById(sessionId).orElse(null);
        if (s == null || !homeId.equals(s.getHomeId())) {
            throw new ApiException("invalid_request", "配网会话无效", HttpStatus.BAD_REQUEST);
        }
        if (!s.getCommissioningToken().equals(body.commissioning_token())) {
            throw new ApiException("invalid_request", "commissioning_token 错误", HttpStatus.BAD_REQUEST);
        }
        if (!"open".equals(s.getStatus()) && !"completing".equals(s.getStatus())) {
            throw new ApiException("invalid_request", "会话已结束", HttpStatus.BAD_REQUEST);
        }
        String tempId = body.client_device_temp_id();
        if (tempId == null || tempId.isBlank()) {
            throw new ApiException("invalid_request", "client_device_temp_id 必填", HttpStatus.BAD_REQUEST);
        }
        StandinDeviceEntity standin = standinDeviceRepository.findById(tempId).orElse(null);
        if (standin == null || standin.getBoundHomeId() != null) {
            throw new ApiException("device_not_discoverable", "替身不可发现", HttpStatus.NOT_FOUND);
        }
        if (!"running".equals(standin.getStatus())) {
            throw new ApiException("device_offline", "替身未运行", HttpStatus.CONFLICT);
        }
        ThingTemplates.TemplateInfo tpl = ThingTemplates.get(standin.getDeviceType());
        DeviceEntity device = new DeviceEntity();
        device.setId(tempId);
        device.setHomeId(homeId);
        device.setName(standin.getName());
        device.setAdapter(body.adapter() != null ? body.adapter() : "lab");
        device.setModel(body.model() != null ? body.model() : (tpl != null ? tpl.model() : null));
        device.setManufacturer(
                body.manufacturer() != null ? body.manufacturer() : (tpl != null ? tpl.manufacturer() : null));
        deviceRepository.save(device);
        standin.setBoundHomeId(homeId);
        standinDeviceRepository.save(standin);
        s.setStatus("succeeded");
        s.setPendingDeviceTempId(null);
        commissioningSessionRepository.save(s);

        String eventId = UUID.randomUUID().toString();
        Map<String, Object> lifecycle = new LinkedHashMap<>();
        lifecycle.put("eventId", eventId);
        lifecycle.put("homeId", homeId);
        lifecycle.put("domain", "device");
        lifecycle.put("type", "commissioned");
        lifecycle.put("ts", security.utcNow().toString());
        lifecycle.put("sourceDeviceId", device.getId());
        lifecycle.put("severity", "info");
        lifecycle.put("payload", Map.of());
        mqttBridge.publishLifecycle(lifecycle);

        Map<String, Object> deviceJson = new LinkedHashMap<>();
        deviceJson.put("id", device.getId());
        deviceJson.put("home_id", device.getHomeId());
        deviceJson.put("name", device.getName());
        deviceJson.put("adapter", device.getAdapter());
        deviceJson.put("status", device.getStatus());
        deviceJson.put("online", false);
        deviceJson.put("capabilities_status", device.getCapabilitiesStatus());
        deviceJson.put("cloud_dependent", false);
        deviceJson.put("model", device.getModel());
        deviceJson.put("manufacturer", device.getManufacturer());
        deviceJson.put("created_at", device.getCreatedAt().toString());

        return Map.of(
                "device", deviceJson,
                "lifecycle_event_id", eventId,
                "capabilities_status", "ready");
    }

    @GetMapping("/v1/devices")
    @Transactional(readOnly = true)
    public Map<String, Object> listDevices(
            @RequestParam(value = "home_id", required = false) String homeIdRaw,
            HttpServletRequest request) {
        String homeId = ResourceIds.require(homeIdRaw, "home_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        if (homeAccess.ensureMember(ctx.user().getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (DeviceEntity d : deviceRepository.findByHomeId(homeId)) {
            DeviceStateEntity st = deviceStateRepository.findById(d.getId()).orElse(null);
            out.add(deviceJson(d, st));
        }
        return Map.of("devices", out);
    }

    @GetMapping("/v1/devices/detail")
    @Transactional(readOnly = true)
    public Map<String, Object> getDevice(
            @RequestParam(value = "home_id", required = false) String homeIdRaw,
            @RequestParam(value = "device_id", required = false) String deviceIdRaw,
            HttpServletRequest request) {
        String homeId = ResourceIds.require(homeIdRaw, "home_id");
        String deviceId = ResourceIds.require(deviceIdRaw, "device_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        if (homeAccess.ensureMember(ctx.user().getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        DeviceEntity d = deviceRepository.findById(deviceId).orElse(null);
        if (d == null || !homeId.equals(d.getHomeId())) {
            throw new ApiException("not_found", "设备不存在", HttpStatus.NOT_FOUND);
        }
        DeviceStateEntity st = deviceStateRepository.findById(deviceId).orElse(null);
        return deviceJson(d, st);
    }

    @PostMapping("/v1/devices/capabilities:probe")
    @Transactional(readOnly = true)
    public Map<String, Object> probeCapabilities(@RequestBody ProbeIn body, HttpServletRequest request) {
        // 探测原来没有 Body，现在 home_id、device_id 放进 Body
        String homeId = ResourceIds.require(body.home_id(), "home_id");
        String deviceId = ResourceIds.require(body.device_id(), "device_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        if (homeAccess.ensureMember(ctx.user().getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        DeviceEntity d = deviceRepository.findById(deviceId).orElse(null);
        if (d == null || !homeId.equals(d.getHomeId())) {
            throw new ApiException("not_found", "设备不存在", HttpStatus.NOT_FOUND);
        }
        DeviceStateEntity st = deviceStateRepository.findById(deviceId).orElse(null);
        Map<String, Object> caps = st != null ? st.getPayload() : Map.of();
        Map<String, Object> filtered = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : caps.entrySet()) {
            if (!SKIP_CAP_KEYS.contains(e.getKey())) {
                filtered.put(e.getKey(), e.getValue());
            }
        }
        return Map.of(
                "job_id", UUID.randomUUID().toString(),
                "status", "done",
                "capabilities", filtered,
                "probed_at", security.utcNow().toString());
    }

    // DELETE：编号放查询参数，不要放到 Body
    @DeleteMapping("/v1/devices")
    @Transactional
    public Map<String, Object> unbindDevice(
            @RequestParam(value = "home_id", required = false) String homeIdRaw,
            @RequestParam(value = "device_id", required = false) String deviceIdRaw,
            HttpServletRequest request) {
        String homeId = ResourceIds.require(homeIdRaw, "home_id");
        String deviceId = ResourceIds.require(deviceIdRaw, "device_id");
        var user = authSupport.requireStepUp(request, "step_up_unbind_device");
        if (homeAccess.ensureMember(user.getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        DeviceEntity d = deviceRepository.findById(deviceId).orElse(null);
        if (d == null || !homeId.equals(d.getHomeId())) {
            throw new ApiException("not_found", "设备不存在", HttpStatus.NOT_FOUND);
        }
        deviceUnbindService.unbindFromHome(homeId, d);
        return Map.of("ok", true, "removed", true, "device_id", deviceId);
    }

    @PostMapping("/v1/devices/transfer")
    @Transactional
    public Map<String, Object> transferDevice(
            @RequestBody TransferIn body,
            HttpServletRequest request) {
        // home_id、device_id 从路径改到 Body；expires_in 仍是原来的业务字段
        String homeId = ResourceIds.require(body.home_id(), "home_id");
        String deviceId = ResourceIds.require(body.device_id(), "device_id");
        var user = authSupport.requireStepUp(request, "step_up_transfer_device");
        if (homeAccess.ensureMember(user.getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        DeviceEntity d = deviceRepository.findById(deviceId).orElse(null);
        if (d == null || !homeId.equals(d.getHomeId())) {
            throw new ApiException("not_found", "设备不存在", HttpStatus.NOT_FOUND);
        }
        int expiresIn = body.expires_in() != null ? body.expires_in() : 86400;
        String token = urlSafeToken(32);
        Instant exp = security.utcNow().plusSeconds(expiresIn);
        TransferTokenEntity tt = new TransferTokenEntity();
        tt.setToken(token);
        tt.setDeviceId(deviceId);
        tt.setHomeId(homeId);
        tt.setExpiresAt(exp);
        transferTokenRepository.save(tt);
        return Map.of(
                "transfer_token", token,
                "expires_at", exp.toString(),
                "redeem_url_hint", "/v1/devices:claim");
    }

    @PostMapping("/v1/devices:claim")
    @Transactional
    public Map<String, Object> claimDevice(@RequestBody ClaimIn body, HttpServletRequest request) {
        // home_id 从路径改到 Body；transfer_token 仍是原来的业务字段
        String homeId = ResourceIds.require(body.home_id(), "home_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        if (homeAccess.ensureMember(ctx.user().getId(), homeId) == null) {
            throw new ApiException("not_found", "家庭不存在", HttpStatus.NOT_FOUND);
        }
        TransferTokenEntity tt = transferTokenRepository.findById(body.transfer_token()).orElse(null);
        if (tt == null || tt.getUsedAt() != null || tt.getExpiresAt().isBefore(security.utcNow())) {
            throw new ApiException("invalid_request", "转让令牌无效", HttpStatus.BAD_REQUEST);
        }
        DeviceEntity d = deviceRepository.findById(tt.getDeviceId()).orElse(null);
        if (d == null) {
            throw new ApiException("not_found", "设备不存在", HttpStatus.NOT_FOUND);
        }
        if (!d.getHomeId().equals(tt.getHomeId())) {
            throw new ApiException("device_owned", "设备归属冲突", HttpStatus.CONFLICT);
        }
        d.setHomeId(homeId);
        deviceRepository.save(d);
        tt.setUsedAt(security.utcNow());
        transferTokenRepository.save(tt);
        DeviceStateEntity st = deviceStateRepository.findById(d.getId()).orElse(null);
        return deviceJson(d, st);
    }

    private Map<String, Object> deviceJson(DeviceEntity d, DeviceStateEntity state) {
        Map<String, Object> caps = new LinkedHashMap<>();
        if (state != null && state.getPayload() != null) {
            for (Map.Entry<String, Object> e : state.getPayload().entrySet()) {
                if (!SKIP_CAP_KEYS.contains(e.getKey())) {
                    caps.put(e.getKey(), e.getValue());
                }
            }
        }
        Boolean online = null;
        if (state != null) {
            online = state.getOnline();
            if (online == null && state.getPayload() != null && state.getPayload().containsKey("online")) {
                online = Boolean.valueOf(String.valueOf(state.getPayload().get("online")));
            }
        }
        if (online == null) {
            online = state != null && state.getPayload() != null && !state.getPayload().isEmpty();
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", d.getId());
        out.put("home_id", d.getHomeId());
        out.put("name", d.getName() != null ? d.getName() : d.getId());
        out.put("adapter", d.getAdapter());
        out.put("status", d.getStatus());
        out.put("online", online);
        out.put("capabilities_status", d.getCapabilitiesStatus());
        out.put("cloud_dependent", d.isCloudDependent());
        out.put("model", d.getModel());
        out.put("manufacturer", d.getManufacturer());
        out.put("capabilities", caps.isEmpty() ? null : caps);
        out.put("created_at", d.getCreatedAt().toString());
        return out;
    }

    private static String urlSafeToken(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
}