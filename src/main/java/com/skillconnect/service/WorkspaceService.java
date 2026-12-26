package com.skillconnect.service;

import com.skillconnect.common.ApiException;
import com.skillconnect.common.BookingWorkflow;
import com.skillconnect.common.PageResponse;
import com.skillconnect.config.AuthenticatedUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class WorkspaceService {
    private final JdbcTemplate jdbc;

    public WorkspaceService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> dashboard(AuthenticatedUser user) {
        if ("admin".equals(user.role())) {
            return adminDashboard();
        }
        boolean isWorker = "worker".equals(user.role());
        String col = isWorker ? "worker_id" : "customer_id";
        Map<String, Object> data = new LinkedHashMap<>(jdbc.queryForMap("""
            SELECT count(*)::int AS total,
                count(*) FILTER (WHERE status = 'pending')::int AS pending,
                count(*) FILTER (WHERE status IN ('accepted', 'in_progress'))::int AS active,
                count(*) FILTER (WHERE status = 'accepted')::int AS accepted,
                count(*) FILTER (WHERE status = 'in_progress')::int AS "inProgress",
                count(*) FILTER (WHERE status IN ('completed', 'confirmed'))::int AS completed,
                count(*) FILTER (WHERE status = 'rejected')::int AS rejected,
                coalesce(sum(budget) FILTER (WHERE status IN ('completed', 'confirmed')), 0)::text AS "estimatedEarnings",
                count(*) FILTER (WHERE status = 'cancelled')::int AS cancellations
            FROM bookings WHERE\s""" + col + " = ?", user.id()));

        if (isWorker) {
            List<Map<String, Object>> extra = jdbc.queryForList("""
                SELECT p.availability, p.verification,
                    coalesce(avg(r.rating), 0)::float8 AS rating,
                    count(r.rating)::int AS "reviewCount",
                    (SELECT count(*)::int FROM media m WHERE m.owner_id = p.user_id AND m.purpose = 'portfolio') AS "portfolioCount"
                FROM worker_profiles p
                LEFT JOIN reviews r ON r.worker_id = p.user_id
                WHERE p.user_id = ?
                GROUP BY p.user_id
                """, user.id());
            if (!extra.isEmpty()) data.putAll(extra.getFirst());
        } else {
            Integer favs = jdbc.queryForObject("SELECT count(*)::int FROM favorites WHERE customer_id = ?", Integer.class, user.id());
            data.put("favorites", favs != null ? favs : 0);
        }
        return data;
    }

    public Map<String, Object> adminDashboard() {
        Map<String, Object> totals = jdbc.queryForMap("""
            SELECT count(*)::int AS users,
                count(*) FILTER (WHERE role = 'worker')::int AS workers,
                count(*) FILTER (WHERE role = 'customer')::int AS customers,
                (SELECT count(*)::int FROM verifications WHERE status IN ('pending', 'in_review')) AS "pendingVerifications"
            FROM accounts WHERE active = true
            """);
        List<Map<String, Object>> statusRows = jdbc.queryForList("SELECT status, count(*)::int AS count FROM bookings GROUP BY status");
        Map<String, Integer> statuses = new LinkedHashMap<>();
        for (String s : BookingWorkflow.ALL_STATUSES) statuses.put(s, 0);
        for (Map<String, Object> row : statusRows) {
            statuses.put((String) row.get("status"), ((Number) row.get("count")).intValue());
        }

        List<Map<String, Object>> months = jdbc.queryForList("""
            WITH periods AS (
                SELECT generate_series(
                    date_trunc('month', now() AT TIME ZONE 'Africa/Addis_Ababa') - interval '5 months',
                    date_trunc('month', now() AT TIME ZONE 'Africa/Addis_Ababa'),
                    interval '1 month'
                ) AS month_start
            )
            SELECT to_char(p.month_start, 'YYYY-MM') AS month,
                count(b.id)::int AS requests,
                count(b.id) FILTER (WHERE b.status IN ('completed', 'confirmed'))::int AS completed
            FROM periods p
            LEFT JOIN bookings b ON b.created_at >= (p.month_start AT TIME ZONE 'Africa/Addis_Ababa')
                AND b.created_at < ((p.month_start + interval '1 month') AT TIME ZONE 'Africa/Addis_Ababa')
            GROUP BY p.month_start
            ORDER BY p.month_start
            """);

        int totalBookings = statuses.values().stream().mapToInt(Integer::intValue).sum();
        int activeBookings = statuses.get("pending") + statuses.get("accepted") + statuses.get("in_progress");

        Map<String, Object> res = new LinkedHashMap<>(totals);
        res.put("statuses", statuses);
        res.put("months", months);
        res.put("total", totalBookings);
        res.put("active", activeBookings);
        return res;
    }

    public Map<String, Object> analytics(AuthenticatedUser user) {
        Map<String, Object> summary = dashboard(user);
        List<Map<String, Object>> months = jdbc.queryForList("""
            SELECT to_char(date_trunc('month', created_at AT TIME ZONE 'Africa/Addis_Ababa'), 'YYYY-MM') AS month,
                count(*)::int AS requests,
                count(*) FILTER (WHERE status IN ('completed', 'confirmed'))::int AS completed,
                coalesce(sum(budget) FILTER (WHERE status IN ('completed', 'confirmed')), 0)::text AS estimate
            FROM bookings
            WHERE worker_id = ? AND created_at >= now() - interval '12 months'
            GROUP BY 1
            ORDER BY 1
            """, user.id());
        return Map.of("summary", summary, "months", months);
    }

    public Map<String, Object> notifications(UUID userId, int page, int limit) {
        Map<String, Object> counts = jdbc.queryForMap("""
            SELECT count(*)::int AS total, count(*) FILTER (WHERE read_at IS NULL)::int AS unread
            FROM notifications WHERE user_id = ?
            """, userId);
        List<Map<String, Object>> items = jdbc.queryForList("""
            SELECT id, kind, booking_id AS "bookingId", read_at AS "readAt", created_at AS "createdAt"
            FROM notifications WHERE user_id = ?
            ORDER BY id DESC LIMIT ? OFFSET ?
            """, userId, limit, (page - 1) * limit);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", items);
        res.put("total", counts.get("total"));
        res.put("unread", counts.get("unread"));
        res.put("page", page);
        res.put("limit", limit);
        return res;
    }

    @Transactional
    public void markNotificationsRead(UUID userId) {
        jdbc.update("UPDATE notifications SET read_at = now() WHERE user_id = ? AND read_at IS NULL", userId);
    }

    public PageResponse<Map<String, Object>> adminAccounts(String role, String q, int page, int limit) {
        String cleanQ = (q != null && !q.isBlank()) ? q.trim() : null;
        String where = cleanQ == null
            ? "WHERE role = ?"
            : "WHERE role = ? AND position(lower(?) in lower(full_name || ' ' || email)) > 0";

        Integer total = cleanQ == null
            ? jdbc.queryForObject("SELECT count(*)::int FROM accounts " + where, Integer.class, role)
            : jdbc.queryForObject("SELECT count(*)::int FROM accounts " + where, Integer.class, role, cleanQ);

        int offset = (page - 1) * limit;
        List<Map<String, Object>> items = cleanQ == null
            ? jdbc.queryForList("""
                SELECT id, full_name AS "fullName", email, phone, city, role, active
                FROM accounts\s""" + where + " ORDER BY created_at DESC, id LIMIT ? OFFSET ?", role, limit, offset)
            : jdbc.queryForList("""
                SELECT id, full_name AS "fullName", email, phone, city, role, active
                FROM accounts\s""" + where + " ORDER BY created_at DESC, id LIMIT ? OFFSET ?", role, cleanQ, limit, offset);

        return new PageResponse<>(items, total != null ? total : 0, page, limit);
    }

    public Map<String, Object> adminAccountDetail(UUID id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            SELECT a.id, a.full_name AS "fullName", a.email, a.phone, a.city, a.address, a.role, a.active,
                a.created_at AS "createdAt", p.verification, c.name AS category
            FROM accounts a
            LEFT JOIN worker_profiles p ON a.id = p.user_id
            LEFT JOIN categories c ON c.id = p.category_id
            WHERE a.id = ? AND a.role IN ('customer', 'worker')
            """, id);
        if (rows.isEmpty()) throw ApiException.notFound();
        Integer jobs = jdbc.queryForObject(
            "SELECT count(*)::int FROM bookings WHERE worker_id = ? OR customer_id = ?", Integer.class, id, id);
        Map<String, Object> res = new LinkedHashMap<>(rows.getFirst());
        res.put("jobs", jobs != null ? jobs : 0);
        return res;
    }
}
