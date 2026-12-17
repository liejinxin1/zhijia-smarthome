package com.zhijia.cloud.web;

import com.zhijia.cloud.entity.UserEntity;
import com.zhijia.cloud.entity.UserSessionEntity;
import com.zhijia.cloud.repository.UserRepository;
import com.zhijia.cloud.repository.UserSessionRepository;
import com.zhijia.cloud.service.SecurityService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 解析 Bearer 会话；被踢下线返回 401 unauthorized。 */
@Component
public class AuthSupport {
    public record UserSessionCtx(UserEntity user, UserSessionEntity session) {}

    private final SecurityService security;
    private final UserSessionRepository sessionRepository;
    private final UserRepository userRepository;

    public AuthSupport(
            SecurityService security,
            UserSessionRepository sessionRepository,
            UserRepository userRepository) {
        this.security = security;
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
    }

    public String getBearerToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.toLowerCase().startsWith("bearer ")) {
            throw new ApiException("unauthorized", "需要登录", HttpStatus.UNAUTHORIZED);
        }
        return authorization.substring(7).trim();
    }

    @Transactional
    public UserSessionCtx getCurrentUser(HttpServletRequest request) {
        String token = getBearerToken(request);
        Claims payload;
        try {
            payload = security.decodeToken(token);
        } catch (Exception e) {
            throw new ApiException("unauthorized", "令牌无效或已过期", HttpStatus.UNAUTHORIZED);
        }
        String sessionId = payload.get("sid", String.class);
        String userId = payload.getSubject();
        if (sessionId == null || userId == null) {
            throw new ApiException("unauthorized", "令牌无效", HttpStatus.UNAUTHORIZED);
        }
        UserSessionEntity session = sessionRepository.findById(sessionId).orElse(null);
        if (session == null || !userId.equals(session.getUserId())) {
            throw new ApiException("unauthorized", "会话不存在", HttpStatus.UNAUTHORIZED);
        }
        if (session.getRevokedAt() != null) {
            throw new ApiException("unauthorized", "会话已失效", HttpStatus.UNAUTHORIZED);
        }
        UserEntity user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            throw new ApiException("unauthorized", "用户不存在", HttpStatus.UNAUTHORIZED);
        }
        session.setLastSeenAt(Instant.now());
        sessionRepository.save(session);
        return new UserSessionCtx(user, session);
    }

    public UserEntity requireStepUp(HttpServletRequest request, String purpose) {
        UserSessionCtx ctx = getCurrentUser(request);
        String stepUpToken = request.getHeader("X-Step-Up-Token");
        if (stepUpToken == null || stepUpToken.isBlank()) {
            throw new ApiException("step_up_required", "需要二次验证", HttpStatus.FORBIDDEN);
        }
        Claims payload;
        try {
            payload = security.decodeToken(stepUpToken);
        } catch (ExpiredJwtException e) {
            throw new ApiException("step_up_invalid", "二次验证无效", HttpStatus.FORBIDDEN);
        } catch (Exception e) {
            throw new ApiException("step_up_invalid", "二次验证无效", HttpStatus.FORBIDDEN);
        }
        if (!"step_up".equals(payload.get("typ", String.class))
                || !purpose.equals(payload.get("purpose", String.class))) {
            throw new ApiException("step_up_invalid", "二次验证用途不匹配", HttpStatus.FORBIDDEN);
        }
        if (!ctx.user().getId().equals(payload.getSubject())) {
            throw new ApiException("step_up_invalid", "二次验证用户不匹配", HttpStatus.FORBIDDEN);
        }
        return ctx.user();
    }
}