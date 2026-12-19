package com.zhijia.cloud.web;

import com.zhijia.cloud.config.AppProperties;
import com.zhijia.cloud.entity.OtpChallengeEntity;
import com.zhijia.cloud.entity.OtpSendWindowEntity;
import com.zhijia.cloud.entity.UserEntity;
import com.zhijia.cloud.entity.UserSessionEntity;
import com.zhijia.cloud.repository.OtpChallengeRepository;
import com.zhijia.cloud.repository.OtpSendWindowRepository;
import com.zhijia.cloud.repository.UserRepository;
import com.zhijia.cloud.repository.UserSessionRepository;
import com.zhijia.cloud.service.SecurityService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** 认证路由：OTP 登录即注册、刷新、会话与登出。 */
@RestController
public class AuthController {
    private static final Set<String> STEP_UP_PURPOSES = Set.of(
            "step_up_delete_home", "step_up_unbind_device", "step_up_transfer_device");

    private final AppProperties props;
    private final SecurityService security;
    private final OtpChallengeRepository otpChallengeRepository;
    private final OtpSendWindowRepository otpSendWindowRepository;
    private final UserRepository userRepository;
    private final UserSessionRepository sessionRepository;
    private final AuthSupport authSupport;

    public AuthController(
            AppProperties props,
            SecurityService security,
            OtpChallengeRepository otpChallengeRepository,
            OtpSendWindowRepository otpSendWindowRepository,
            UserRepository userRepository,
            UserSessionRepository sessionRepository,
            AuthSupport authSupport) {
        this.props = props;
        this.security = security;
        this.otpChallengeRepository = otpChallengeRepository;
        this.otpSendWindowRepository = otpSendWindowRepository;
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.authSupport = authSupport;
    }

    public record SendOtpIn(String channel, String destination, String purpose, String device_id, String locale) {}

    public record VerifyOtpIn(
            String challenge_id,
            String code,
            String purpose,
            String device_id,
            String device_name) {}

    public record RefreshIn(String refresh_token, String device_id) {}

    public record LogoutIn(String refresh_token, Boolean all_devices) {}

    @PostMapping("/v1/auth/otp/send")
    @Transactional
    public Map<String, Object> sendOtp(@RequestBody SendOtpIn body) {
        if (!"sms".equals(body.channel()) && !"email".equals(body.channel())) {
            throw new ApiException("invalid_request", "channel 必须是 sms 或 email", HttpStatus.BAD_REQUEST);
        }
        if (!"login".equals(body.purpose()) && !STEP_UP_PURPOSES.contains(body.purpose())) {
            throw new ApiException("invalid_request", "未知的 purpose", HttpStatus.BAD_REQUEST);
        }
        String code = security.generateOtpCode();
        OtpChallengeEntity challenge = new OtpChallengeEntity();
        challenge.setChannel(body.channel());
        challenge.setDestination(body.destination().trim());
        challenge.setPurpose(body.purpose());
        challenge.setCodeHash(security.hashOtp(code));
        challenge.setExpiresAt(security.utcNow().plusSeconds(props.getOtpTtlSeconds()));
        otpChallengeRepository.save(challenge);

        int resendAfter = rateLimitSend(body.destination());
        security.deliverOtp(body.channel(), body.destination(), code);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("challenge_id", challenge.getId());
        out.put("expires_in", props.getOtpTtlSeconds());
        out.put("resend_after", resendAfter);
        out.put("destination_masked", security.maskDestination(body.channel(), body.destination()));
        return out;
    }

    private int rateLimitSend(String destination) {
        Instant now = security.utcNow();
        OtpSendWindowEntity row = otpSendWindowRepository.findById(destination).orElse(null);
        if (row == null || Duration.between(row.getWindowStart(), now).toHours() >= 1) {
            if (row == null) {
                row = new OtpSendWindowEntity();
                row.setDestination(destination);
            }
            row.setWindowStart(now);
            row.setSendCount(1);
            otpSendWindowRepository.save(row);
            return props.getOtpResendCooldownSeconds();
        }
        if (row.getSendCount() >= props.getOtpHourlySendLimit()) {
            throw new ApiException("rate_limited", "发送过于频繁", HttpStatus.TOO_MANY_REQUESTS);
        }
        row.setSendCount(row.getSendCount() + 1);
        otpSendWindowRepository.save(row);
        return props.getOtpResendCooldownSeconds();
    }

    @PostMapping("/v1/auth/otp/verify")
    @Transactional
    public Map<String, Object> verifyOtp(@RequestBody VerifyOtpIn body) {
        OtpChallengeEntity challenge = otpChallengeRepository.findById(body.challenge_id()).orElse(null);
        if (challenge == null || challenge.getConsumedAt() != null) {
            throw new ApiException("invalid_request", "挑战不存在或已使用", HttpStatus.BAD_REQUEST);
        }
        if (challenge.getExpiresAt().isBefore(security.utcNow())) {
            throw new ApiException("invalid_request", "验证码已过期", HttpStatus.BAD_REQUEST);
        }
        if (challenge.getAttempts() >= props.getOtpMaxAttempts()) {
            throw new ApiException("invalid_request", "尝试次数过多", HttpStatus.BAD_REQUEST);
        }
        if (!challenge.getPurpose().equals(body.purpose())) {
            throw new ApiException("invalid_request", "purpose 不匹配", HttpStatus.BAD_REQUEST);
        }
        challenge.setAttempts(challenge.getAttempts() + 1);
        if (!security.verifyOtp(body.code(), challenge.getCodeHash())) {
            otpChallengeRepository.save(challenge);
            throw new ApiException("invalid_request", "验证码错误", HttpStatus.BAD_REQUEST);
        }
        challenge.setConsumedAt(security.utcNow());
        otpChallengeRepository.save(challenge);

        if (STEP_UP_PURPOSES.contains(body.purpose())) {
            UserEntity user = findUserByDestination(challenge);
            if (user == null) {
                throw new ApiException("unauthorized", "请先登录", HttpStatus.UNAUTHORIZED);
            }
            SecurityService.StepUpTokenResult st = security.createStepUpToken(user.getId(), body.purpose());
            return Map.of(
                    "step_up_token", st.token(),
                    "expires_in", st.expiresIn(),
                    "purpose", body.purpose());
        }

        LoginResult lr = loginOrRegister(challenge);
        String refresh = security.newRefreshToken();
        SecurityService.AccessTokenResult accessPlaceholder = security.createAccessToken(lr.user().getId(), "");

        UserSessionEntity session = new UserSessionEntity();
        session.setUserId(lr.user().getId());
        session.setRefreshTokenHash(security.hashRefresh(refresh));
        session.setAccessJti(accessPlaceholder.jti());
        session.setDeviceId(body.device_id());
        session.setDeviceName(body.device_name());
        sessionRepository.save(session);

        SecurityService.AccessTokenResult access = security.createAccessToken(lr.user().getId(), session.getId());
        session.setAccessJti(access.jti());
        sessionRepository.save(session);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("user", userProfile(lr.user()));
        out.put("access_token", access.token());
        out.put("access_expires_in", access.expiresIn());
        out.put("refresh_token", refresh);
        out.put("refresh_expires_in", props.getRefreshTokenTtlSeconds());
        out.put("session_id", session.getId());
        out.put("is_new_user", lr.isNew());
        return out;
    }

    private UserEntity findUserByDestination(OtpChallengeEntity challenge) {
        if ("email".equals(challenge.getChannel())) {
            return userRepository.findByEmail(challenge.getDestination()).orElse(null);
        }
        return userRepository.findByPhone(challenge.getDestination()).orElse(null);
    }

    private record LoginResult(UserEntity user, boolean isNew) {}

    private LoginResult loginOrRegister(OtpChallengeEntity challenge) {
        UserEntity user = findUserByDestination(challenge);
        boolean isNew = false;
        if (user == null) {
            isNew = true;
            user = new UserEntity();
            if ("email".equals(challenge.getChannel())) {
                user.setEmail(challenge.getDestination());
            } else {
                user.setPhone(challenge.getDestination());
            }
            userRepository.save(user);
        }
        return new LoginResult(user, isNew);
    }

    private Map<String, Object> userProfile(UserEntity user) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("phone", user.getPhone());
        m.put("email", user.getEmail());
        m.put("destination", user.getPhone() != null ? user.getPhone() : user.getEmail());
        m.put("created_at", user.getCreatedAt() != null ? user.getCreatedAt().toString() : null);
        return m;
    }

    @PostMapping("/v1/auth/token/refresh")
    @Transactional
    public Map<String, Object> refresh(@RequestBody RefreshIn body) {
        String rh = security.hashRefresh(body.refresh_token());
        UserSessionEntity session = sessionRepository.findByRefreshTokenHash(rh).orElse(null);
        if (session == null || session.getRevokedAt() != null) {
            throw new ApiException("unauthorized", "刷新令牌无效", HttpStatus.UNAUTHORIZED);
        }
        UserEntity user = userRepository.findById(session.getUserId()).orElse(null);
        if (user == null) {
            throw new ApiException("unauthorized", "用户不存在", HttpStatus.UNAUTHORIZED);
        }
        SecurityService.AccessTokenResult access = security.createAccessToken(user.getId(), session.getId());
        session.setAccessJti(access.jti());
        sessionRepository.save(session);
        return Map.of(
                "access_token", access.token(),
                "access_expires_in", access.expiresIn(),
                "refresh_token", body.refresh_token(),
                "refresh_expires_in", props.getRefreshTokenTtlSeconds(),
                "session_id", session.getId());
    }

    @GetMapping("/v1/auth/sessions")
    @Transactional(readOnly = true)
    public Map<String, Object> listSessions(HttpServletRequest request) {
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        List<UserSessionEntity> rows = sessionRepository.findByUserIdOrderByCreatedAtDesc(ctx.user().getId());
        List<Map<String, Object>> sessions = new ArrayList<>();
        for (UserSessionEntity s : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", s.getId());
            item.put("device_name", s.getDeviceName());
            item.put("device_id", s.getDeviceId());
            item.put("created_at", s.getCreatedAt().toString());
            item.put("last_seen_at", s.getLastSeenAt().toString());
            item.put("is_current", s.getId().equals(ctx.session().getId()));
            sessions.add(item);
        }
        return Map.of("sessions", sessions);
    }

    // 踢掉某个登录会话：session_id 放在查询参数里，路径不再带编号
    @DeleteMapping("/v1/auth/sessions")
    @Transactional
    public Map<String, Object> deleteSession(
            @RequestParam(value = "session_id", required = false) String sessionIdRaw,
            HttpServletRequest request) {
        // 先检查编号是否合规，再查会话
        String sessionId = ResourceIds.require(sessionIdRaw, "session_id");
        AuthSupport.UserSessionCtx ctx = authSupport.getCurrentUser(request);
        UserSessionEntity target = sessionRepository.findById(sessionId).orElse(null);
        if (target == null || !target.getUserId().equals(ctx.user().getId())) {
            throw new ApiException("not_found", "会话不存在", HttpStatus.NOT_FOUND);
        }
        target.setRevokedAt(security.utcNow());
        sessionRepository.save(target);
        return Map.of("ok", true);
    }

    @PostMapping("/v1/auth/logout")
    @Transactional
    public Map<String, Object> logout(@RequestBody(required = false) LogoutIn body, HttpServletRequest request) {
        try {
            String token = authSupport.getBearerToken(request);
            Claims payload = security.decodeToken(token);
            String sid = payload.get("sid", String.class);
            if (sid != null) {
                sessionRepository.findById(sid).ifPresent(s -> {
                    s.setRevokedAt(security.utcNow());
                    sessionRepository.save(s);
                });
            }
            if (body != null && Boolean.TRUE.equals(body.all_devices()) && payload.getSubject() != null) {
                sessionRepository.deleteByUserId(payload.getSubject());
            }
        } catch (Exception ignored) {
        }
        return Map.of("ok", true);
    }
}