package com.zhijia.cloud.service;

import com.zhijia.cloud.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.SecretKey;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/** 令牌与 OTP：只存哈希，JWT HS256，开发环境 OTP 写日志便于 smoke test。 */
@Service
public class SecurityService {
    private static final Logger log = LoggerFactory.getLogger("zhijia.security");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppProperties props;
    private final BCryptPasswordEncoder encoder;
    private final JavaMailSender mailSender;
    private final SecretKey jwtKey;

    public SecurityService(AppProperties props, BCryptPasswordEncoder encoder, JavaMailSender mailSender) {
        this.props = props;
        this.encoder = encoder;
        this.mailSender = mailSender;
        byte[] keyBytes = props.getJwtSecret().getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            keyBytes = java.util.Arrays.copyOf(keyBytes, 32);
        }
        this.jwtKey = Keys.hmacShaKeyFor(keyBytes);
    }

    /** 启动时提示当前 OTP 模式，避免联调开关误带到正式环境。 */
    @PostConstruct
    void logOtpModeAtStartup() {
        if (props.isOtpDevFixedEnabled()) {
            log.warn(
                    "[OTP] 固定验证码联调已开启，code={}。"
                            + " 仅适合本机临时点验；正式环境请设置 APP_OTP_DEV_FIXED_ENABLED=false 恢复随机验证码。",
                    props.getOtpDevFixedCode());
        }
    }

    public Instant utcNow() {
        return Instant.now();
    }

    public String hashOtp(String code) {
        return encoder.encode(code);
    }

    public boolean verifyOtp(String code, String codeHash) {
        return encoder.matches(code, codeHash);
    }

    public String generateOtpCode() {
        // 联调开关：开启时返回配置的固定码（默认 123456），关闭后走下方随机逻辑。
        if (props.isOtpDevFixedEnabled()) {
            String fixed = props.getOtpDevFixedCode();
            if (fixed != null && !fixed.isBlank()) {
                return fixed.trim();
            }
            log.warn("[OTP] 联调开关已开但 otp-dev-fixed-code 为空，回退为随机验证码");
        }
        StringBuilder sb = new StringBuilder(props.getOtpLength());
        for (int i = 0; i < props.getOtpLength(); i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }

    public String hashRefresh(String token) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public String maskDestination(String channel, String destination) {
        if ("email".equals(channel) && destination.contains("@")) {
            int at = destination.indexOf('@');
            String local = destination.substring(0, at);
            String domain = destination.substring(at + 1);
            String show = local.length() > 2 ? local.substring(0, 2) : local.substring(0, Math.min(1, local.length()));
            return show + "***@" + domain;
        }
        if (destination.length() >= 7) {
            return destination.substring(0, 3) + "****" + destination.substring(destination.length() - 4);
        }
        return "***";
    }

    public record AccessTokenResult(String token, String jti, int expiresIn) {}

    public AccessTokenResult createAccessToken(String userId, String sessionId) {
        String jti = randomHex(16);
        Instant exp = utcNow().plusSeconds(props.getAccessTokenTtlSeconds());
        String token = Jwts.builder()
                .subject(userId)
                .claim("sid", sessionId)
                .id(jti)
                .expiration(java.util.Date.from(exp))
                .signWith(jwtKey)
                .compact();
        return new AccessTokenResult(token, jti, props.getAccessTokenTtlSeconds());
    }

    public record StepUpTokenResult(String token, int expiresIn) {}

    public StepUpTokenResult createStepUpToken(String userId, String purpose) {
        Instant exp = utcNow().plusSeconds(props.getStepUpTtlSeconds());
        String token = Jwts.builder()
                .subject(userId)
                .claim("purpose", purpose)
                .claim("typ", "step_up")
                .expiration(java.util.Date.from(exp))
                .signWith(jwtKey)
                .compact();
        return new StepUpTokenResult(token, props.getStepUpTtlSeconds());
    }

    public Claims decodeToken(String token) {
        return Jwts.parser().verifyWith(jwtKey).build().parseSignedClaims(token).getPayload();
    }

    public String newRefreshToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public void deliverOtp(String channel, String destination, String code) {
        log.info("[OTP] channel={} destination={} code={} (仅开发可见，勿用于生产)", channel, destination, code);
        if (!"email".equals(channel)) {
            return;
        }
        try {
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(msg, false, "UTF-8");
            helper.setFrom("zhijia-cloud@localhost");
            helper.setTo(destination);
            helper.setSubject("智家云验证码");
            helper.setText("您的验证码是：" + code + "（" + (props.getOtpTtlSeconds() / 60) + " 分钟内有效）");
            mailSender.send(msg);
        } catch (Exception exc) {
            log.warn("SMTP 发送失败，请从上方日志读取 OTP: {}", exc.getMessage());
        }
    }

    private static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }
}