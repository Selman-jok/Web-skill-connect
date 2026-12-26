package com.skillconnect.service;

import com.skillconnect.common.ApiException;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.dto.AccountDtos.UpdateProfileRequest;
import com.skillconnect.dto.BookingDtos.UploadPayload;
import com.skillconnect.entity.Account;
import com.skillconnect.repository.AccountRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.util.*;

@Service
public class AccountService {
    private final AccountRepository accountRepository;
    private final JdbcTemplate jdbc;
    private final MediaService mediaService;
    private final AuthService authService;
    private final PasswordEncoder passwordEncoder;

    public AccountService(
        AccountRepository accountRepository,
        JdbcTemplate jdbc,
        MediaService mediaService,
        AuthService authService,
        PasswordEncoder passwordEncoder
    ) {
        this.accountRepository = accountRepository;
        this.jdbc = jdbc;
        this.mediaService = mediaService;
        this.authService = authService;
        this.passwordEncoder = passwordEncoder;
    }

    public Map<String, Object> profile(AuthenticatedUser user) {
        Map<String, Object> worker = null;
        if ("worker".equals(user.role())) {
            List<Map<String, Object>> rows = jdbc.query("""
                SELECT category_id, experience, skills, bio, rate::text AS rate, availability,
                    verification, notify_requests, notify_messages
                FROM worker_profiles WHERE user_id = ?
                """,
                (rs, rn) -> {
                    Array arr = rs.getArray("skills");
                    List<String> skills = arr != null ? Arrays.asList((String[]) arr.getArray()) : List.of();
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("categoryId", UUID.fromString(rs.getString("category_id")));
                    m.put("experience", rs.getInt("experience"));
                    m.put("skills", skills);
                    m.put("bio", rs.getString("bio"));
                    m.put("rate", rs.getString("rate"));
                    m.put("availability", rs.getString("availability"));
                    m.put("verification", rs.getString("verification"));
                    m.put("notifyRequests", rs.getBoolean("notify_requests"));
                    m.put("notifyMessages", rs.getBoolean("notify_messages"));
                    return m;
                },
                user.id()
            );
            if (!rows.isEmpty()) worker = rows.getFirst();
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("user", user.toView());
        res.put("worker", worker);
        return res;
    }

    @Transactional
    public AuthenticatedUser.UserView updateProfile(AuthenticatedUser user, UpdateProfileRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        Account account = accountRepository.findById(user.id()).orElseThrow(ApiException::notFound);

        if (!"admin".equals(user.role())) {
            if (req.phone() == null || req.phone().isBlank()) {
                throw ApiException.validation("Enter a phone number.", Map.of("phone", "Enter a phone number."));
            }
            if (req.city() == null || req.city().isBlank()) {
                throw ApiException.validation("Enter a city.", Map.of("city", "Enter a city."));
            }
        }
        if ("customer".equals(user.role()) && (req.address() == null || req.address().isBlank())) {
            throw ApiException.validation("Enter an address.", Map.of("address", "Enter an address."));
        }

        account.setFullName(req.fullName().trim());
        account.setEmail(email);
        account.setPhone(req.phone() != null ? req.phone().trim() : account.getPhone());
        account.setCity(req.city() != null ? req.city().trim() : account.getCity());
        account.setAddress(req.address() != null ? req.address().trim() : account.getAddress());
        account.setUpdatedAt(Instant.now());
        account = accountRepository.save(account);

        if ("worker".equals(user.role())) {
            if (req.categoryId() == null) {
                throw ApiException.validation("Choose a service category.");
            }
            Integer catCount = jdbc.queryForObject("SELECT count(*) FROM categories WHERE id = ?", Integer.class, req.categoryId());
            if (catCount == null || catCount == 0) {
                throw ApiException.validation("Choose a service category.");
            }
            List<String> skills = req.skills() == null ? List.of() : req.skills().stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
            if (skills.isEmpty()) {
                throw ApiException.validation("Add at least one skill.");
            }
            int exp = req.experience() != null ? req.experience() : 0;
            String bio = req.bio() != null ? req.bio().trim() : "";
            BigDecimal rate = req.rate() != null ? req.rate() : BigDecimal.ZERO;
            String avail = req.availability() != null ? req.availability() : "available";
            boolean notifyReq = req.notifyRequests() == null || req.notifyRequests();
            boolean notifyMsg = req.notifyMessages() == null || req.notifyMessages();

            jdbc.execute((Connection con) -> {
                try (PreparedStatement ps = con.prepareStatement("""
                    UPDATE worker_profiles
                    SET category_id = ?, experience = ?, skills = ?, bio = ?, rate = ?,
                        availability = ?, notify_requests = ?, notify_messages = ?
                    WHERE user_id = ?
                    """)) {
                    ps.setObject(1, req.categoryId());
                    ps.setInt(2, exp);
                    ps.setArray(3, con.createArrayOf("text", skills.toArray()));
                    ps.setString(4, bio);
                    ps.setBigDecimal(5, rate);
                    ps.setString(6, avail);
                    ps.setBoolean(7, notifyReq);
                    ps.setBoolean(8, notifyMsg);
                    ps.setObject(9, user.id());
                    ps.executeUpdate();
                }
                return null;
            });
        }
        return authService.toView(account);
    }

    @Transactional
    public MediaService.MediaSummary setAvatar(AuthenticatedUser user, UploadPayload upload) {
        Account account = accountRepository.findById(user.id()).orElseThrow(ApiException::notFound);
        UUID oldAvatar = account.getAvatar();
        MediaService.MediaSummary image = mediaService.insertMedia(user.id(), "avatar", upload, null, null);
        account.setAvatar(image.id());
        account.setUpdatedAt(Instant.now());
        accountRepository.save(account);
        if (oldAvatar != null) {
            jdbc.update("DELETE FROM media WHERE id = ? AND owner_id = ?", oldAvatar, user.id());
        }
        return image;
    }

    public boolean hasServiceLocation(UUID workerId) {
        Boolean saved = jdbc.queryForObject(
            "SELECT service_latitude IS NOT NULL FROM worker_profiles WHERE user_id = ?",
            Boolean.class,
            workerId
        );
        return Boolean.TRUE.equals(saved);
    }

    @Transactional
    public void updateServiceLocation(UUID workerId, double latitude, double longitude) {
        jdbc.update("""
            UPDATE worker_profiles
            SET service_latitude = round(?::numeric, 2), service_longitude = round(?::numeric, 2)
            WHERE user_id = ?
            """, latitude, longitude, workerId);
    }

    @Transactional
    public void clearServiceLocation(UUID workerId) {
        jdbc.update("UPDATE worker_profiles SET service_latitude = NULL, service_longitude = NULL WHERE user_id = ?", workerId);
    }

    @Transactional
    public void updateAvailability(UUID workerId, String availability) {
        jdbc.update("UPDATE worker_profiles SET availability = ? WHERE user_id = ?", availability, workerId);
    }

    @Transactional
    public void secureAccount(AuthenticatedUser user, String currentPassword, String newPassword) {
        authService.authLimit("account-security:" + user.id(), 15);
        Account account = accountRepository.findById(user.id())
            .filter(Account::isActive)
            .orElseThrow(ApiException::notFound);
        if (!passwordEncoder.matches(currentPassword, account.getPasswordHash())) {
            throw new ApiException(org.springframework.http.HttpStatus.FORBIDDEN, "INVALID_PASSWORD", "Current password is incorrect.");
        }
        if (newPassword == null && "admin".equals(user.role())) {
            throw ApiException.forbidden("Administrator deactivation requires a separate provisioning action.");
        }
        if (newPassword != null) {
            account.setPasswordHash(passwordEncoder.encode(newPassword));
        } else {
            account.setActive(false);
        }
        account.setUpdatedAt(Instant.now());
        accountRepository.save(account);
        jdbc.update("DELETE FROM sessions WHERE user_id = ?", user.id());
        jdbc.update("DELETE FROM password_resets WHERE user_id = ?", user.id());
    }
}
