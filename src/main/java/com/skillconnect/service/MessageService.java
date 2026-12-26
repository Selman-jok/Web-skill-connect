package com.skillconnect.service;

import com.skillconnect.common.ApiException;
import com.skillconnect.common.BookingWorkflow;
import com.skillconnect.common.PageResponse;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.service.BookingService.BookingView;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class MessageService {
    private final JdbcTemplate jdbc;
    private final BookingService bookingService;
    private final NotificationService notificationService;

    public MessageService(JdbcTemplate jdbc, BookingService bookingService, NotificationService notificationService) {
        this.jdbc = jdbc;
        this.bookingService = bookingService;
        this.notificationService = notificationService;
    }

    public PageResponse<Map<String, Object>> conversations(AuthenticatedUser user, int page, int limit) {
        String[] statuses = BookingWorkflow.CONTACT_STATUSES.toArray(String[]::new);
        Integer total = jdbc.queryForObject("""
            SELECT count(*)::int FROM bookings b
            WHERE (b.customer_id = ? OR b.worker_id = ?) AND b.status = ANY(?)
            """, Integer.class, user.id(), user.id(), statuses);

        int offset = (page - 1) * limit;
        List<Map<String, Object>> items = jdbc.queryForList("""
            SELECT b.id, b.title, a.full_name AS "otherName",
                last_msg.body AS "lastMessage", last_msg.created_at AS "lastAt",
                (SELECT count(*)::int FROM messages m
                 WHERE m.booking_id = b.id AND m.sender_id <> ? AND m.id > coalesce(r.last_read, 0)) AS unread
            FROM bookings b
            JOIN accounts a ON a.id = CASE WHEN b.customer_id = ? THEN b.worker_id ELSE b.customer_id END
            LEFT JOIN message_reads r ON r.booking_id = b.id AND r.user_id = ?
            LEFT JOIN LATERAL (SELECT body, created_at FROM messages WHERE booking_id = b.id ORDER BY id DESC LIMIT 1) last_msg ON true
            WHERE (b.customer_id = ? OR b.worker_id = ?) AND b.status = ANY(?)
            ORDER BY coalesce(last_msg.created_at, b.updated_at) DESC, b.id
            LIMIT ? OFFSET ?
            """, user.id(), user.id(), user.id(), user.id(), user.id(), statuses, limit, offset);

        return new PageResponse<>(items, total != null ? total : 0, page, limit);
    }

    public List<Map<String, Object>> messages(AuthenticatedUser user, UUID bookingId, Long before) {
        BookingView booking = bookingService.bookingById(bookingId, user, false);
        if (!BookingWorkflow.CONTACT_STATUSES.contains(booking.status())) {
            throw ApiException.conflict("Messaging opens after the worker accepts the request.");
        }
        if (before == null) {
            return jdbc.queryForList("""
                SELECT m.id, m.sender_id AS "senderId", a.full_name AS "senderName", m.body, m.created_at AS "createdAt"
                FROM messages m JOIN accounts a ON a.id = m.sender_id
                WHERE m.booking_id = ?
                ORDER BY m.id DESC LIMIT 50
                """, bookingId);
        }
        return jdbc.queryForList("""
            SELECT m.id, m.sender_id AS "senderId", a.full_name AS "senderName", m.body, m.created_at AS "createdAt"
            FROM messages m JOIN accounts a ON a.id = m.sender_id
            WHERE m.booking_id = ? AND m.id < ?
            ORDER BY m.id DESC LIMIT 50
            """, bookingId, before);
    }

    @Transactional
    public void markRead(AuthenticatedUser user, UUID bookingId) {
        BookingView booking = bookingService.bookingById(bookingId, user, false);
        if (!BookingWorkflow.CONTACT_STATUSES.contains(booking.status())) {
            throw ApiException.conflict("Messaging is not available for this request.");
        }
        jdbc.update("""
            INSERT INTO message_reads(booking_id, user_id, last_read)
            SELECT ?, ?, coalesce(max(id), 0) FROM messages WHERE booking_id = ?
            ON CONFLICT(booking_id, user_id) DO UPDATE SET last_read = greatest(message_reads.last_read, EXCLUDED.last_read)
            """, bookingId, user.id(), bookingId);
    }

    @Transactional
    public Map<String, Object> send(AuthenticatedUser user, UUID bookingId, String body) {
        BookingView booking = bookingService.bookingById(bookingId, user, true);
        if (!BookingWorkflow.CONTACT_STATUSES.contains(booking.status())) {
            throw ApiException.conflict("Messaging is not available for this request.");
        }
        Map<String, Object> row = jdbc.queryForMap("""
            INSERT INTO messages(booking_id, sender_id, body)
            VALUES(?, ?, ?)
            RETURNING id, sender_id AS "senderId", body, created_at AS "createdAt"
            """, bookingId, user.id(), body.trim());
        UUID target = "customer".equals(user.role()) ? booking.workerId() : booking.customerId();
        notificationService.notify(target, "new_message", bookingId);
        Map<String, Object> result = new java.util.LinkedHashMap<>(row);
        result.put("senderName", user.fullName());
        return result;
    }
}
