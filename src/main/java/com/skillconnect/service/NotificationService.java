package com.skillconnect.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class NotificationService {
    private final JdbcTemplate jdbc;

    public NotificationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void notify(UUID userId, String kind, UUID bookingId) {
        jdbc.update("""
            INSERT INTO notifications(user_id, kind, booking_id)
            SELECT a.id, ?, ?
            FROM accounts a
            LEFT JOIN worker_profiles p ON p.user_id = a.id
            WHERE a.id = ? AND a.active = true AND CASE ?
                WHEN 'new_message' THEN coalesce(p.notify_messages, true)
                WHEN 'booking_created' THEN coalesce(p.notify_requests, true)
                WHEN 'booking_updated' THEN coalesce(p.notify_requests, true)
                ELSE true END
            """, kind, bookingId, userId, kind);
    }
}
