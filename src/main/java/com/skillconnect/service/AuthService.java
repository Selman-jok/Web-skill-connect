package com.skillconnect.service;

import com.skillconnect.common.ApiException;
import com.skillconnect.config.AppProperties;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.config.BearerAuthFilter;
import com.skillconnect.dto.AuthDtos.RegisterRequest;
import com.skillconnect.entity.Account;
import com.skillconnect.repository.AccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final long SESSION_SECONDS = 60L * 60 * 24 * 7;

    private final AccountRepository accountRepository;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties props;
    private final JavaMailSender mailSender;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String timingHash;

    public AuthService(
        AccountRepository accountRepository,
        JdbcTemplate jdbc,
        PasswordEncoder passwordEncoder,
        AppProperties props,
        ObjectProvider<JavaMailSender> mailSenderProvider
    ) {
        this.accountRepository = accountRepository;
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.props = props;
        this.mailSender = mailSenderProvider.getIfAvailable();
        this.timingHash = passwordEncoder.encode("skillconnect-password-timing-placeholder");
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    public AuthenticatedUser.UserView toView(Account a) {
        return new AuthenticatedUser.UserView(
            a.getId(), a.getFullName(), a.getEmail(), a.getPhone(),
            a.getCity(), a.getAddress(), a.getRole(), a.getAvatar(), a.isActive()
        );
    }

    public void authLimit(String key, int ceiling) {
        Integer hits = jdbc.queryForObject("""
            INSERT INTO auth_limits(key, hits, expires_at)
            VALUES(?, 1, now() + interval '15 minutes')
            ON CONFLICT(key) DO UPDATE SET
                hits = CASE WHEN auth_limits.expires_at <= now() THEN 1 ELSE least(auth_limits.hits + 1, 100000) END,
                expires_at = CASE WHEN auth_limits.expires_at <= now() THEN EXCLUDED.expires_at ELSE auth_limits.expires_at END
            RETURNING hits
            """, Integer.class, key);
        if (hits != null && hits > ceiling) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT", "Too many attempts. Try again later.");
        }
    }

    @Transactional
    public AuthenticatedUser.UserView register(RegisterRequest req) {
        if (!req.password().equals(req.confirmPassword())) {
            throw ApiException.validation("Passwords must match.", Map.of("confirmPassword", "Passwords must match."));
        }
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (accountRepository.findByEmail(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE", "This email is already registered.");
        }

        if ("worker".equals(req.role())) {
            Map<String, String> fields = new LinkedHashMap<>();
            if (req.categoryId() == null) fields.put("categoryId", "Choose a service category.");
            if (req.experience() == null) fields.put("experience", "Enter years of experience.");
            if (req.skills() == null || req.skills().isEmpty()) fields.put("skills", "Add at least one skill.");
            if (req.bio() == null || req.bio().trim().length() < 20) fields.put("bio", "Bio must be at least 20 characters.");
            if (!fields.isEmpty()) {
                throw ApiException.validation(fields.values().iterator().next(), fields);
            }
            Integer catCount = jdbc.queryForObject("SELECT count(*) FROM categories WHERE id = ?", Integer.class, req.categoryId());
            if (catCount == null || catCount == 0) {
                throw ApiException.validation("Choose a service category.", Map.of("categoryId", "Invalid category"));
            }
        }

        Account account = new Account();
        account.setRole(req.role());
        account.setFullName(req.fullName().trim());
        account.setEmail(email);
        account.setPhone(req.phone().trim());
        account.setCity(req.city().trim());
        account.setAddress("");
        account.setPasswordHash(passwordEncoder.encode(req.password()));
        account = accountRepository.save(account);

        if ("worker".equals(req.role())) {
            List<String> cleanSkills = req.skills().stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
            final UUID userId = account.getId();
            final UUID catId = req.categoryId();
            final int exp = req.experience();
            final String bio = req.bio().trim();
            jdbc.execute((Connection con) -> {
                try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO worker_profiles(user_id, category_id, skills, experience, bio) VALUES(?, ?, ?, ?, ?)"
                )) {
                    ps.setObject(1, userId);
                    ps.setObject(2, catId);
                    ps.setArray(3, con.createArrayOf("text", cleanSkills.toArray()));
                    ps.setInt(4, exp);
                    ps.setString(5, bio);
                    ps.executeUpdate();
                }
                return null;
            });
        }
        return toView(account);
    }

    public record LoginResponse(AuthenticatedUser.UserView user, String token, Instant expiresAt) {}

    @Transactional
    public LoginResponse login(String rawEmail, String password) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        Optional<Account> found = accountRepository.findByEmailAndActiveTrue(email);
        String candidateHash = found.map(Account::getPasswordHash).orElse(timingHash);
        boolean valid = passwordEncoder.matches(password, candidateHash);
        if (found.isEmpty() || !valid) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_LOGIN", "Email or password is incorrect.");
        }
        Account account = found.get();
        String token = newToken();
        Instant expiresAt = Instant.now().plus(SESSION_SECONDS, ChronoUnit.SECONDS);
        jdbc.update(
            "INSERT INTO sessions(token_hash, user_id, expires_at) VALUES(?, ?, ?::timestamptz)",
            BearerAuthFilter.sha256Hex(token), account.getId(), expiresAt.toString()
        );
        return new LoginResponse(toView(account), token, expiresAt);
    }

    public void logout(String tokenHash) {
        jdbc.update("DELETE FROM sessions WHERE token_hash = ?", tokenHash);
    }

    @Transactional
    public void initiateReset(String rawEmail) {
        if (mailSender == null || props.getMailFrom() == null || props.getMailFrom().isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_UNAVAILABLE",
                "Password reset email is currently unavailable.");
        }
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        Optional<Account> found = accountRepository.findByEmailAndActiveTrue(email);
        if (found.isEmpty()) return;
        Account account = found.get();
        String token = newToken();
        jdbc.update("""
            INSERT INTO password_resets(token_hash, user_id, expires_at)
            VALUES(?, ?, now() + interval '30 minutes')
            ON CONFLICT(user_id) DO UPDATE SET token_hash = EXCLUDED.token_hash, expires_at = EXCLUDED.expires_at
            """, BearerAuthFilter.sha256Hex(token), account.getId());
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(props.getMailFrom());
            msg.setTo(account.getEmail());
            msg.setSubject("Reset your SkillConnect password");
            msg.setText("Open this link within 30 minutes to choose a new password: "
                + props.getAppOrigin() + "/reset-password?token=" + token);
            mailSender.send(msg);
        } catch (Exception ex) {
            log.error("Password reset delivery failed: {}", ex.getMessage());
        }
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        String digest = BearerAuthFilter.sha256Hex(token);
        List<UUID> candidates = jdbc.query(
            "SELECT user_id FROM password_resets WHERE token_hash = ? AND expires_at > now()",
            (rs, rn) -> UUID.fromString(rs.getString("user_id")),
            digest
        );
        if (candidates.isEmpty()) throw ApiException.notFound();
        UUID userId = candidates.getFirst();
        Account account = accountRepository.findById(userId)
            .filter(Account::isActive)
            .orElseThrow(ApiException::notFound);
        account.setPasswordHash(passwordEncoder.encode(newPassword));
        account.setUpdatedAt(Instant.now());
        accountRepository.save(account);
        jdbc.update("DELETE FROM sessions WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM password_resets WHERE user_id = ?", userId);
    }

    @Scheduled(fixedDelay = 3_600_000)
    public void cleanupExpiredTokens() {
        try {
            jdbc.update("DELETE FROM sessions WHERE expires_at <= now()");
            jdbc.update("DELETE FROM password_resets WHERE expires_at <= now()");
            jdbc.update("DELETE FROM auth_limits WHERE expires_at <= now()");
        } catch (Exception e) {
            log.warn("Token cleanup skipped: {}", e.getMessage());
        }
    }
}
