package com.skillconnect.service;

import com.skillconnect.common.ApiException;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.dto.BookingDtos.UploadPayload;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class MediaService {
    private final JdbcTemplate jdbc;

    public MediaService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record MediaSummary(UUID id, String title) {}
    public record MediaContent(String mime, byte[] content, boolean isPublic) {}

    public byte[] decodeUpload(UploadPayload upload, boolean privateDocument) {
        int limitMb = privateDocument ? 10 : 5;
        int maxBytes = limitMb * 1024 * 1024;
        String base64 = upload.content().trim();
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            throw ApiException.validation("Copy a valid image or PDF file.");
        }
        if (bytes.length == 0 || bytes.length > maxBytes) {
            throw ApiException.validation("Use an allowed file type up to " + limitMb + " MB.");
        }
        String mime = upload.mime();
        boolean valid = switch (mime) {
            case "image/png" -> bytes.length >= 8
                && bytes[0] == (byte) 137 && bytes[1] == 80 && bytes[2] == 78 && bytes[3] == 71
                && bytes[4] == 13 && bytes[5] == 10 && bytes[6] == 26 && bytes[7] == 10;
            case "image/jpeg" -> bytes.length >= 3
                && bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8 && bytes[2] == (byte) 0xFF;
            case "image/webp" -> bytes.length >= 12
                && "RIFF".equals(new String(bytes, 0, 4, StandardCharsets.US_ASCII))
                && "WEBP".equals(new String(bytes, 8, 4, StandardCharsets.US_ASCII));
            case "application/pdf" -> privateDocument && bytes.length >= 5
                && "%PDF-".equals(new String(bytes, 0, 5, StandardCharsets.US_ASCII));
            default -> false;
        };
        if (!valid) {
            throw ApiException.validation("Use an allowed file type up to " + limitMb + " MB.");
        }
        return bytes;
    }

    public MediaSummary insertMedia(UUID userId, String purpose, UploadPayload upload, UUID bookingId, UUID verificationId) {
        byte[] content = decodeUpload(upload, verificationId != null);
        String title = upload.title() != null ? upload.title().trim() : "";
        return jdbc.queryForObject("""
            INSERT INTO media(owner_id, purpose, booking_id, verification_id, title, mime, content)
            VALUES(?, ?, ?, ?, ?, ?, ?)
            RETURNING id, title
            """,
            (rs, rn) -> new MediaSummary(UUID.fromString(rs.getString("id")), rs.getString("title")),
            userId, purpose, bookingId, verificationId, title, upload.mime(), content
        );
    }

    public MediaContent loadMedia(UUID id, AuthenticatedUser viewer) {
        List<MediaContent> files = jdbc.query("""
            SELECT m.mime, m.content,
                (((m.purpose = 'avatar' AND (a.role = 'customer' OR p.verification = 'approved'))
                  OR (m.purpose = 'portfolio' AND p.verification = 'approved')) AND a.active) AS is_public
            FROM media m
            JOIN accounts a ON a.id = m.owner_id
            LEFT JOIN worker_profiles p ON p.user_id = a.id
            WHERE m.id = ?
            """,
            (rs, rn) -> new MediaContent(rs.getString("mime"), rs.getBytes("content"), rs.getBoolean("is_public")),
            id
        );
        if (files.isEmpty()) throw ApiException.notFound();
        MediaContent file = files.getFirst();
        if (file.isPublic()) return file;
        if (viewer == null) throw ApiException.unauthorized("Sign in to continue.");

        Integer allowed = jdbc.queryForObject("""
            SELECT count(*)
            FROM media m
            LEFT JOIN bookings b ON b.id = m.booking_id
            WHERE m.id = ? AND (m.owner_id = ? OR b.customer_id = ? OR b.worker_id = ? OR ? = 'admin')
            """, Integer.class, id, viewer.id(), viewer.id(), viewer.id(), viewer.role());
        if (allowed == null || allowed == 0) throw ApiException.notFound();
        return file;
    }

    public List<Map<String, Object>> listPortfolio(UUID workerId) {
        return jdbc.queryForList("""
            SELECT id, title, created_at AS "createdAt"
            FROM media
            WHERE owner_id = ? AND purpose = 'portfolio'
            ORDER BY created_at DESC
            """, workerId);
    }

    @Transactional
    public MediaSummary addPortfolio(UUID workerId, UploadPayload file) {
        return insertMedia(workerId, "portfolio", file, null, null);
    }

    @Transactional
    public void deletePortfolio(UUID workerId, UUID mediaId) {
        int removed = jdbc.update("""
            DELETE FROM media
            WHERE id = ? AND owner_id = ? AND purpose = 'portfolio'
            """, mediaId, workerId);
        if (removed == 0) throw ApiException.notFound();
    }
}
