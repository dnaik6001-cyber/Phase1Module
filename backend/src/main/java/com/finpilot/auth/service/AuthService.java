package com.finpilot.auth.service;

import com.finpilot.auth.dto.AuthDtos;
import com.finpilot.auth.entity.UserSessionEntity;
import com.finpilot.auth.repository.UserSessionRepository;
import com.finpilot.auth.mapper.AuthMapper;
import com.finpilot.common.utils.TokenHasher;
import com.finpilot.config.EmailService;
import com.finpilot.security.JwtService;
import com.finpilot.user.entity.UserEntity;
import com.finpilot.user.entity.UserProfileEntity;
import com.finpilot.user.repository.UserProfileRepository;
import com.finpilot.user.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final UserSessionRepository sessions;
    private final PasswordEncoder passwordEncoder;
    private final TokenHasher hasher;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final RateLimiter rateLimiter;
    private final AuthMapper mapper;
    private final JdbcTemplate jdbc;
    private final long refreshExpirationMs;
    private final String frontendUrl;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository users, UserProfileRepository profiles, UserSessionRepository sessions,
                       PasswordEncoder passwordEncoder, TokenHasher hasher, JwtService jwtService,
                       EmailService emailService, RateLimiter rateLimiter, JdbcTemplate jdbc,
                       AuthMapper mapper,
                       @Value("${app.jwt.refresh-expiration-ms}") long refreshExpirationMs,
                       @Value("${app.frontend-url}") String frontendUrl) {
        this.users = users; this.profiles = profiles; this.sessions = sessions; this.passwordEncoder = passwordEncoder;
        this.hasher = hasher; this.jwtService = jwtService; this.emailService = emailService;
        this.rateLimiter = rateLimiter; this.jdbc = jdbc; this.mapper = mapper; this.refreshExpirationMs = refreshExpirationMs; this.frontendUrl = frontendUrl;
    }

    @Transactional
    public void register(AuthDtos.RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        UserEntity user = users.save(new UserEntity(email, passwordEncoder.encode(request.password()), request.firstName(), request.lastName()));
        users.flush();
        profiles.save(new UserProfileEntity(user.getId()));
        jdbc.update("INSERT INTO user_roles(user_id, role_id) VALUES (?, 1)", user.getId());
        String token = randomToken();
        user.setVerificationToken(hasher.hash(token), Instant.now().plus(Duration.ofHours(24)));
        sendToken(email, "Verify your FinPilot email", "/verify-email?token=" + token);
    }

    @Transactional
    public AuthDtos.TokenResponse login(AuthDtos.LoginRequest request, String userAgent, String source) {
        String email = request.email().trim().toLowerCase();
        rateLimiter.check("login:" + source, 15, Duration.ofMinutes(15));
        UserEntity user = users.findByEmailIgnoreCase(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        if (!user.isEmailVerified()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Please verify your email before signing in");
        return createSession(user, userAgent);
    }

    @Transactional
    public AuthDtos.TokenResponse refresh(String token, String userAgent) {
        String hash = hasher.hash(token);
        UserSessionEntity session = sessions.findByRefreshTokenHashAndRevokedAtIsNull(hash)
                .filter(candidate -> candidate.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired"));
        UserEntity user = users.findById(session.getUserId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session user no longer exists"));
        String nextRefresh = randomToken();
        session.rotate(hasher.hash(nextRefresh), Instant.now().plusMillis(refreshExpirationMs));
        return new AuthDtos.TokenResponse(jwtService.createAccessToken(user, session.getId()), nextRefresh, mapper.toUserResponse(user));
    }

    @Transactional
    public void logout(String token) {
        String hash = hasher.hash(token);
        sessions.findByRefreshTokenHashAndRevokedAtIsNull(hash).ifPresent(UserSessionEntity::revoke);
    }

    @Transactional
    public void verifyEmail(String token) {
        UserEntity user = users.findByVerificationTokenHash(hasher.hash(token))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification link is invalid or expired"));
        if (user.getVerificationTokenExpiresAt() == null || user.getVerificationTokenExpiresAt().isBefore(Instant.now()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification link is invalid or expired");
        user.setEmailVerified(true);
    }

    @Transactional
    public void resendVerification(String email, String source) {
        rateLimiter.check("verify:" + source, 5, Duration.ofHours(1));
        users.findByEmailIgnoreCase(email.trim()).filter(user -> !user.isEmailVerified()).ifPresent(user -> {
            String token = randomToken();
            user.setVerificationToken(hasher.hash(token), Instant.now().plus(Duration.ofHours(24)));
            sendToken(user.getEmail(), "Verify your FinPilot email", "/verify-email?token=" + token);
        });
    }

    @Transactional
    public void forgotPassword(String email, String source) {
        rateLimiter.check("forgot:" + source, 5, Duration.ofHours(1));
        users.findByEmailIgnoreCase(email.trim()).ifPresent(user -> {
            String token = randomToken();
            user.setPasswordResetToken(hasher.hash(token), Instant.now().plus(Duration.ofHours(1)));
            sendToken(user.getEmail(), "Reset your FinPilot password", "/reset-password?token=" + token);
        });
    }

    @Transactional
    public void resetPassword(String token, String password) {
        UserEntity user = users.findByPasswordResetTokenHash(hasher.hash(token))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reset link is invalid or expired"));
        if (user.getPasswordResetExpiresAt() == null || user.getPasswordResetExpiresAt().isBefore(Instant.now()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reset link is invalid or expired");
        user.setPasswordHash(passwordEncoder.encode(password));
        sessions.findByUserIdAndRevokedAtIsNull(user.getId()).forEach(UserSessionEntity::revoke);
    }

    @Transactional
    public AuthDtos.TokenResponse socialLogin(String provider, String subject, String email, String firstName, String lastName, String userAgent) {
        String normalizedProvider = provider.toLowerCase().trim();
        if (!normalizedProvider.equals("google") && !normalizedProvider.equals("facebook"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported identity provider");
        if (subject == null || subject.isBlank() || email == null || email.isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "The identity provider did not return a verified email");

        var linked = jdbc.query("SELECT user_id FROM oauth_identities WHERE provider = ? AND provider_user_id = ?",
                (rs, row) -> rs.getObject(1, UUID.class), normalizedProvider, subject);
        UserEntity user;
        if (!linked.isEmpty()) {
            user = users.findById(linked.get(0)).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Linked account no longer exists"));
        } else {
            String normalizedEmail = email.trim().toLowerCase();
            user = users.findByEmailIgnoreCase(normalizedEmail).orElseGet(() -> {
                String safeFirst = firstName == null || firstName.isBlank() ? "FinPilot" : firstName.trim();
                String safeLast = lastName == null || lastName.isBlank() ? "User" : lastName.trim();
                UserEntity created = users.saveAndFlush(new UserEntity(normalizedEmail,
                        passwordEncoder.encode(randomToken()), safeFirst, safeLast));
                profiles.save(new UserProfileEntity(created.getId()));
                jdbc.update("INSERT INTO user_roles(user_id, role_id) VALUES (?, 1)", created.getId());
                jdbc.update("UPDATE users SET email_verified = TRUE WHERE id = ?", created.getId());
                return users.findById(created.getId()).orElseThrow();
            });
            if (!user.isEmailVerified()) {
                jdbc.update("UPDATE users SET email_verified = TRUE, verification_token_hash = NULL, verification_token_expires_at = NULL WHERE id = ?", user.getId());
                user = users.findById(user.getId()).orElseThrow();
            }
            jdbc.update("INSERT INTO oauth_identities(id, user_id, provider, provider_user_id, email) VALUES (?, ?, ?, ?, ?)",
                    UUID.randomUUID(), user.getId(), normalizedProvider, subject, normalizedEmail);
        }
        return createSession(user, userAgent);
    }

    private AuthDtos.TokenResponse createSession(UserEntity user, String userAgent) {
        String refresh = randomToken();
        UserSessionEntity session = sessions.save(new UserSessionEntity(user.getId(), hasher.hash(refresh), Instant.now().plusMillis(refreshExpirationMs), userAgent));
        return new AuthDtos.TokenResponse(jwtService.createAccessToken(user, session.getId()), refresh, mapper.toUserResponse(user));
    }

    private String randomToken() {
        byte[] bytes = new byte[48]; secureRandom.nextBytes(bytes); return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private void sendToken(String email, String subject, String path) {
        emailService.send(email, subject, frontendUrl + path);
    }
}
