package com.skillconnect.service;

import com.skillconnect.common.ApiException;
import com.skillconnect.common.BookingWorkflow;
import com.skillconnect.common.PageResponse;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.dto.BookingDtos.CreateBookingRequest;
import com.skillconnect.dto.BookingDtos.UploadPayload;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class BookingService {
    private final JdbcTemplate jdbc;
    private final MediaService mediaService;
    private final NotificationService notificationService;

    public BookingService(JdbcTemplate jdbc, MediaService mediaService, NotificationService notificationService) {
        this.jdbc = jdbc;
        this.mediaService = mediaService;
        this.notificationService = notificationService;
    }

    public record BookingView(
        UUID id,
        String reference,
        String title,
        String description,
        String location,
        String preferredAt,
        String budget,
        String status,
        UUID customerId,
        UUID workerId,
        String customerName,
        String customerPhone,
        String workerName,
        String workerPhone,
        String category,
        String createdAt,
        String updatedAt
    ) {}

    private static final String BOOKING_COLUMNS = """
        b.id, 'SC-' || b.reference AS reference, b.title, b.description, b.location,
        to_char(b.preferred_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS preferred_at,
        b.budget::text AS budget, b.status, b.customer_id, b.worker_id,
        c.full_name AS customer_name, c.phone AS customer_phone,
        w.full_name AS worker_name, w.phone AS worker_phone,
        g.name AS category,
        to_char(b.created_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS created_at,
        to_char(b.updated_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') AS updated_at
        """;

    private static final String BOOKING_JOINS = """
        FROM bookings b
        JOIN accounts c ON c.id = b.customer_id
        JOIN accounts w ON w.id = b.worker_id
        JOIN categories g ON g.id = b.category_id
        """;

    private BookingView sanitize(BookingView b) {
        if (BookingWorkflow.CONTACT_STATUSES.contains(b.status())) return b;
        return new BookingView(
            b.id(), b.reference(), b.title(), b.description(), b.location(), b.preferredAt(),
            b.budget(), b.status(), b.customerId(), b.workerId(), b.customerName(), null,
            b.workerName(), null, b.category(), b.createdAt(), b.updatedAt()
        );
    }

    private RowMapper<BookingView> bookingMapper() {
        return (rs, rn) -> sanitize(new BookingView(
            UUID.fromString(rs.getString("id")),
            rs.getString("reference"),
            rs.getString("title"),
            rs.getString("description"),
            rs.getString("location"),
            rs.getString("preferred_at"),
            rs.getString("budget"),
            rs.getString("status"),
            UUID.fromString(rs.getString("customer_id")),
            UUID.fromString(rs.getString("worker_id")),
            rs.getString("customer_name"),
            rs.getString("customer_phone"),
            rs.getString("worker_name"),
            rs.getString("worker_phone"),
            rs.getString("category"),
            rs.getString("created_at"),
            rs.getString("updated_at")
        ));
    }

    public BookingView bookingById(UUID id, AuthenticatedUser user, boolean lock) {
        String ownerClause = switch (user.role()) {
            case "admin" -> "true";
            case "customer" -> "b.customer_id = ?";
            default -> "b.worker_id = ?";
        };
        List<Object> args = new ArrayList<>();
        args.add(id);
        if (!"admin".equals(user.role())) args.add(user.id());

        List<BookingView> rows = jdbc.query(
            "SELECT " + BOOKING_COLUMNS + " " + BOOKING_JOINS + " WHERE b.id = ? AND " + ownerClause + (lock ? " FOR UPDATE OF b" : ""),
            bookingMapper(),
            args.toArray()
        );
        if (rows.isEmpty()) throw ApiException.notFound();
        return rows.getFirst();
    }

    public PageResponse<BookingView> list(AuthenticatedUser user, String status, String q, int page, int limit) {
        String cleanStatus = (status != null && !status.isBlank()) ? status.trim() : null;
        String cleanQ = (q != null && !q.isBlank()) ? q.trim() : null;

        StringBuilder where = new StringBuilder("WHERE true");
        List<Object> args = new ArrayList<>();
        if (cleanStatus != null) {
            where.append(" AND b.status = ?");
            args.add(cleanStatus);
        }
        if ("customer".equals(user.role())) {
            where.append(" AND b.customer_id = ?");
            args.add(user.id());
        } else if ("worker".equals(user.role())) {
            where.append(" AND b.worker_id = ?");
            args.add(user.id());
        }
        if (cleanQ != null) {
            where.append(" AND position(lower(?) in lower(concat_ws(' ', b.title, c.full_name, w.full_name, 'SC-' || b.reference))) > 0");
            args.add(cleanQ);
        }

        Integer total = jdbc.queryForObject("SELECT count(*)::int " + BOOKING_JOINS + " " + where, Integer.class, args.toArray());
        List<Object> selectArgs = new ArrayList<>(args);
        selectArgs.add(limit);
        selectArgs.add((page - 1) * limit);

        List<BookingView> items = jdbc.query(
            "SELECT " + BOOKING_COLUMNS + " " + BOOKING_JOINS + " " + where + " ORDER BY b.created_at DESC, b.id LIMIT ? OFFSET ?",
            bookingMapper(),
            selectArgs.toArray()
        );
        return new PageResponse<>(items, total != null ? total : 0, page, limit);
    }

    @Transactional
    public BookingView create(AuthenticatedUser user, CreateBookingRequest req) {
        Instant preferredAt;
        try {
            preferredAt = Instant.parse(req.preferredAt());
        } catch (DateTimeParseException e) {
            throw ApiException.validation("Choose a valid ISO-8601 date and time.", Map.of("preferredAt", "Invalid date format."));
        }
        if (!preferredAt.isAfter(Instant.now())) {
            throw ApiException.validation("Choose a future date and time.", Map.of("preferredAt", "Choose a future date and time."));
        }
        if (user.id().equals(req.workerId())) {
            throw ApiException.validation("You cannot book yourself.");
        }

        List<Map<String, Object>> workers = jdbc.queryForList("""
            SELECT p.category_id, p.availability
            FROM worker_profiles p
            JOIN accounts a ON a.id = p.user_id
            WHERE a.active = true AND p.verification = 'approved' AND p.user_id = ?
            FOR SHARE OF p, a
            """, req.workerId());
        if (workers.isEmpty()) throw ApiException.notFound();
        Map<String, Object> worker = workers.getFirst();
        if (!"available".equals(worker.get("availability"))) {
            throw ApiException.conflict("This worker is currently busy.");
        }

        UUID categoryId = (UUID) worker.get("category_id");
        UUID bookingId = jdbc.queryForObject("""
            INSERT INTO bookings(customer_id, worker_id, category_id, title, description, location, preferred_at, budget)
            VALUES(?, ?, ?, ?, ?, ?, ?::timestamptz, ?)
            RETURNING id
            """,
            UUID.class,
            user.id(), req.workerId(), categoryId, req.title().trim(),
            req.description().trim(), req.location().trim(), preferredAt.toString(), req.budget()
        );

        jdbc.update("INSERT INTO booking_events(booking_id, actor_id, status) VALUES(?, ?, 'pending')", bookingId, user.id());
        if (req.photos() != null) {
            for (UploadPayload photo : req.photos()) {
                mediaService.insertMedia(user.id(), "booking", photo, bookingId, null);
            }
        }
        notificationService.notify(req.workerId(), "booking_created", bookingId);
        return bookingById(bookingId, user, false);
    }

    @Transactional
    public BookingView transition(AuthenticatedUser user, UUID id, String action) {
        BookingWorkflow.TransitionRule rule = BookingWorkflow.TRANSITIONS.get(action);
        if (rule == null) throw ApiException.validation("Unknown booking action.");
        if (!rule.role().equals(user.role())) {
            throw ApiException.forbidden("Your role cannot perform this action.");
        }
        BookingView booking = bookingById(id, user, true);
        if (rule.to().equals(booking.status())) return booking;
        if (!rule.from().contains(booking.status())) {
            throw ApiException.conflict("This action is no longer available.");
        }
        jdbc.update("UPDATE bookings SET status = ?, updated_at = now() WHERE id = ?", rule.to(), id);
        jdbc.update("INSERT INTO booking_events(booking_id, actor_id, status) VALUES(?, ?, ?)", id, user.id(), rule.to());
        UUID targetUser = "customer".equals(user.role()) ? booking.workerId() : booking.customerId();
        notificationService.notify(targetUser, "booking_updated", id);
        return bookingById(id, user, false);
    }

    @Transactional
    public Map<String, Object> review(AuthenticatedUser user, UUID id, int rating, String comment) {
        BookingView booking = bookingById(id, user, true);
        if (!BookingWorkflow.FINISHED_STATUSES.contains(booking.status())) {
            throw ApiException.conflict("Reviews are available after the job is completed.");
        }
        return jdbc.queryForMap("""
            INSERT INTO reviews(booking_id, worker_id, customer_id, rating, comment)
            VALUES(?, ?, ?, ?, ?)
            RETURNING rating, comment, created_at AS "createdAt"
            """, id, booking.workerId(), user.id(), rating, comment != null ? comment.trim() : "");
    }

    public Map<String, Object> details(AuthenticatedUser user, UUID id) {
        BookingView booking = bookingById(id, user, false);
        List<Map<String, Object>> events = jdbc.queryForList(
            "SELECT status, created_at AS \"createdAt\" FROM booking_events WHERE booking_id = ? ORDER BY id", id);
        List<Map<String, Object>> photos = jdbc.queryForList(
            "SELECT id, title FROM media WHERE booking_id = ? ORDER BY created_at, id", id);
        List<Map<String, Object>> reviews = jdbc.queryForList(
            "SELECT rating, comment, created_at AS \"createdAt\" FROM reviews WHERE booking_id = ?", id);
        List<Map<String, Object>> payments = "worker".equals(user.role()) ? List.of()
            : jdbc.queryForList("SELECT id, amount::text AS amount, currency, provider, status FROM payments WHERE booking_id = ?", id);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("booking", booking);
        res.put("events", events);
        res.put("photos", photos);
        res.put("review", reviews.isEmpty() ? null : reviews.getFirst());
        res.put("payment", payments.isEmpty() ? null : payments.getFirst());
        return res;
    }

    @Transactional
    public Map<String, Object> initiatePayment(AuthenticatedUser user, UUID bookingId, String provider) {
        BookingView booking = bookingById(bookingId, user, true);
        if (!BookingWorkflow.CONTACT_STATUSES.contains(booking.status())
            || booking.budget() == null
            || new BigDecimal(booking.budget()).compareTo(BigDecimal.ZERO) <= 0) {
            throw ApiException.conflict("A booked request with a positive budget is required.");
        }
        String providerRef = "SC-PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        jdbc.update("""
            INSERT INTO payments(booking_id, amount, provider, provider_reference)
            VALUES(?, ?::numeric, ?, ?)
            ON CONFLICT(booking_id) DO NOTHING
            """, bookingId, booking.budget(), provider.trim(), providerRef);
        return jdbc.queryForMap(
            "SELECT id, amount::text AS amount, currency, provider, provider_reference AS \"providerReference\", status FROM payments WHERE booking_id = ?",
            bookingId
        );
    }
}
