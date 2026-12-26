package com.skillconnect.service;

import com.skillconnect.common.ApiException;
import com.skillconnect.common.PageResponse;
import com.skillconnect.dto.BookingDtos.UploadPayload;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class VerificationService {
    private final JdbcTemplate jdbc;
    private final MediaService mediaService;
    private final NotificationService notificationService;

    public VerificationService(JdbcTemplate jdbc, MediaService mediaService, NotificationService notificationService) {
        this.jdbc = jdbc;
        this.mediaService = mediaService;
        this.notificationService = notificationService;
    }

    public List<Map<String, Object>> myVerifications(UUID workerId) {
        return jdbc.queryForList("""
            SELECT id, status, reason, created_at AS "createdAt", reviewed_at AS "reviewedAt"
            FROM verifications
            WHERE worker_id = ?
            ORDER BY created_at DESC
            """, workerId);
    }

    @Transactional
    public Map<String, Object> submit(UUID workerId, UploadPayload governmentId, UploadPayload certificate) {
        List<String> current = jdbc.query(
            "SELECT verification FROM worker_profiles WHERE user_id = ? FOR UPDATE",
            (rs, rn) -> rs.getString("verification"),
            workerId
        );
        if (current.isEmpty()) throw ApiException.notFound();
        String status = current.getFirst();
        if (!"not_submitted".equals(status) && !"rejected".equals(status)) {
            throw ApiException.conflict("You already have a submission or approval.");
        }

        UUID id = jdbc.queryForObject(
            "INSERT INTO verifications(worker_id, status) VALUES(?, 'pending') RETURNING id",
            UUID.class, workerId
        );
        mediaService.insertMedia(workerId, "government_id", governmentId, null, id);
        mediaService.insertMedia(workerId, "certificate", certificate, null, id);
        jdbc.update("UPDATE worker_profiles SET verification = 'pending' WHERE user_id = ?", workerId);

        List<UUID> admins = jdbc.query(
            "SELECT id FROM accounts WHERE active = true AND role = 'admin'",
            (rs, rn) -> UUID.fromString(rs.getString("id"))
        );
        for (UUID adminId : admins) {
            notificationService.notify(adminId, "verification_submitted", null);
        }
        return Map.of("id", id, "status", "pending");
    }

    public PageResponse<Map<String, Object>> listForAdmin(String status, int page, int limit) {
        String cleanStatus = (status != null && !status.isBlank()) ? status.trim() : null;
        Integer total = cleanStatus == null
            ? jdbc.queryForObject("SELECT count(*)::int FROM verifications", Integer.class)
            : jdbc.queryForObject("SELECT count(*)::int FROM verifications WHERE status = ?", Integer.class, cleanStatus);

        int offset = (page - 1) * limit;
        List<Map<String, Object>> items = cleanStatus == null
            ? jdbc.queryForList("""
                SELECT v.id, v.worker_id AS "workerId", v.status, a.full_name AS "workerName", v.created_at AS "createdAt"
                FROM verifications v JOIN accounts a ON a.id = v.worker_id
                ORDER BY v.created_at DESC, v.id LIMIT ? OFFSET ?
                """, limit, offset)
            : jdbc.queryForList("""
                SELECT v.id, v.worker_id AS "workerId", v.status, a.full_name AS "workerName", v.created_at AS "createdAt"
                FROM verifications v JOIN accounts a ON a.id = v.worker_id
                WHERE v.status = ?
                ORDER BY v.created_at DESC, v.id LIMIT ? OFFSET ?
                """, cleanStatus, limit, offset);

        return new PageResponse<>(items, total != null ? total : 0, page, limit);
    }

    public Map<String, Object> detailForAdmin(UUID id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            SELECT v.id, v.worker_id AS "workerId", v.status, v.reason, a.full_name AS "workerName", v.created_at AS "createdAt"
            FROM verifications v JOIN accounts a ON a.id = v.worker_id
            WHERE v.id = ?
            """, id);
        if (rows.isEmpty()) throw ApiException.notFound();
        Map<String, Object> detail = new LinkedHashMap<>(rows.getFirst());
        detail.put("files", jdbc.queryForList(
            "SELECT id, title, purpose, mime FROM media WHERE verification_id = ? ORDER BY created_at, id", id));
        return detail;
    }

    @Transactional
    public Map<String, Object> decide(UUID id, UUID reviewerId, String targetStatus, String reason) {
        if ("rejected".equals(targetStatus) && (reason == null || reason.isBlank())) {
            throw ApiException.validation("Enter a rejection reason.", Map.of("reason", "Reason is required when rejecting."));
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT worker_id, status FROM verifications WHERE id = ? FOR UPDATE", id);
        if (rows.isEmpty()) throw ApiException.notFound();
        Map<String, Object> row = rows.getFirst();
        String currentStatus = (String) row.get("status");
        if (currentStatus.equals(targetStatus)) {
            return Map.of("id", id, "status", targetStatus);
        }
        if (!"pending".equals(currentStatus) && !"in_review".equals(currentStatus)) {
            throw ApiException.conflict("This submission already has a final decision.");
        }
        UUID workerId = (UUID) row.get("worker_id");
        String cleanReason = "rejected".equals(targetStatus) ? reason.trim() : null;
        jdbc.update(
            "UPDATE verifications SET status = ?, reason = ?, reviewer_id = ?, reviewed_at = now() WHERE id = ?",
            targetStatus, cleanReason, reviewerId, id
        );
        jdbc.update("UPDATE worker_profiles SET verification = ? WHERE user_id = ?", targetStatus, workerId);
        notificationService.notify(workerId, "verification_reviewed", null);
        return Map.of("id", id, "status", targetStatus);
    }
}
