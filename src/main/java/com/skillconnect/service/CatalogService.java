package com.skillconnect.service;

import com.skillconnect.common.ApiException;
import com.skillconnect.common.PageResponse;
import com.skillconnect.repository.CategoryRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Array;
import java.util.*;

@Service
public class CatalogService {
    private final CategoryRepository categoryRepository;
    private final JdbcTemplate jdbc;

    public CatalogService(CategoryRepository categoryRepository, JdbcTemplate jdbc) {
        this.categoryRepository = categoryRepository;
        this.jdbc = jdbc;
    }

    public record CategoryView(UUID id, String name) {}

    public List<CategoryView> listCategories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
            .map(c -> new CategoryView(c.getId(), c.getName()))
            .toList();
    }

    public record WorkerCard(
        UUID id,
        String fullName,
        UUID avatar,
        String city,
        UUID categoryId,
        String category,
        List<String> skills,
        int experience,
        String bio,
        String rate,
        String availability,
        UUID portfolioImage,
        double rating,
        int reviewCount,
        int completed,
        Double distanceKm
    ) {}

    private static final String WORKER_COLUMNS = """
        a.id, a.full_name, a.avatar, a.city, p.category_id, c.name AS category,
        p.skills, p.experience, p.bio, p.rate::text AS rate, p.availability,
        (SELECT id FROM media WHERE owner_id = a.id AND purpose = 'portfolio' ORDER BY created_at DESC, id LIMIT 1) AS portfolio_image,
        coalesce(r.rating, 0)::float8 AS rating,
        coalesce(r.total, 0)::int AS review_count,
        coalesce(b.total, 0)::int AS completed
        """;

    private static final String WORKER_JOINS = """
        FROM worker_profiles p
        JOIN accounts a ON a.id = p.user_id
        JOIN categories c ON c.id = p.category_id
        LEFT JOIN LATERAL (SELECT avg(rating) AS rating, count(*) AS total FROM reviews WHERE worker_id = a.id) r ON true
        LEFT JOIN LATERAL (SELECT count(*) AS total FROM bookings WHERE worker_id = a.id AND status IN ('completed', 'confirmed')) b ON true
        """;

    private static final String VISIBLE_WORKER = "a.active = true AND p.verification = 'approved'";

    private static final Map<String, String> SORT_ORDERS = Map.of(
        "rating", "rating DESC",
        "price_asc", "p.rate ASC",
        "price_desc", "p.rate DESC",
        "jobs", "completed DESC"
    );

    private static final String DISTANCE_EXPR = """
        (6371.0088 * 2 * asin(sqrt(least(1.0,
          power(sin(radians((p.service_latitude - ?) / 2)), 2)
          + cos(radians(?)) * cos(radians(p.service_latitude)) * power(sin(radians((p.service_longitude - ?) / 2)), 2)
        ))))
        """;

    private RowMapper<WorkerCard> workerMapper(boolean includeDistance) {
        return (rs, rn) -> {
            Array skillsArr = rs.getArray("skills");
            List<String> skills = skillsArr != null
                ? Arrays.asList((String[]) skillsArr.getArray())
                : List.of();
            String avatarStr = rs.getString("avatar");
            String portfolioStr = rs.getString("portfolio_image");
            return new WorkerCard(
                UUID.fromString(rs.getString("id")),
                rs.getString("full_name"),
                avatarStr != null ? UUID.fromString(avatarStr) : null,
                rs.getString("city"),
                UUID.fromString(rs.getString("category_id")),
                rs.getString("category"),
                skills,
                rs.getInt("experience"),
                rs.getString("bio"),
                rs.getString("rate"),
                rs.getString("availability"),
                portfolioStr != null ? UUID.fromString(portfolioStr) : null,
                rs.getDouble("rating"),
                rs.getInt("review_count"),
                rs.getInt("completed"),
                includeDistance ? rs.getDouble("distance_km") : null
            );
        };
    }

    public PageResponse<WorkerCard> directory(
        String q, String city, UUID categoryId, String availability,
        String sort, UUID favoriteOf, int page, int limit,
        Double latitude, Double longitude, Integer radius
    ) {
        String cleanQ = (q != null && !q.isBlank()) ? q.trim() : null;
        String cleanCity = (city != null && !city.isBlank()) ? city.trim() : null;
        String cleanAvail = (availability != null && !availability.isBlank()) ? availability.trim() : null;

        StringBuilder where = new StringBuilder("WHERE " + VISIBLE_WORKER);
        List<Object> baseArgs = new ArrayList<>();

        if (cleanQ != null) {
            where.append(" AND position(lower(?) in lower(concat_ws(' ', a.full_name, c.name, array_to_string(p.skills, ' ')))) > 0");
            baseArgs.add(cleanQ);
        }
        if (cleanCity != null) {
            where.append(" AND position(lower(?) in lower(a.city)) > 0");
            baseArgs.add(cleanCity);
        }
        if (categoryId != null) {
            where.append(" AND p.category_id = ?");
            baseArgs.add(categoryId);
        }
        if (cleanAvail != null) {
            where.append(" AND p.availability = ?");
            baseArgs.add(cleanAvail);
        }
        if (favoriteOf != null) {
            where.append(" AND EXISTS (SELECT 1 FROM favorites WHERE customer_id = ? AND worker_id = a.id)");
            baseArgs.add(favoriteOf);
        }

        int offset = (page - 1) * limit;

        if (latitude != null && longitude != null && radius != null) {
            String nearbyWhere = where + " AND p.service_latitude IS NOT NULL"
                + " AND p.service_latitude BETWEEN ?::numeric - ?::numeric / 110 AND ?::numeric + ?::numeric / 110"
                + " AND " + DISTANCE_EXPR + " <= ?";

            List<Object> countArgs = new ArrayList<>(baseArgs);
            countArgs.add(latitude);
            countArgs.add(radius);
            countArgs.add(latitude);
            countArgs.add(radius);
            countArgs.add(latitude);
            countArgs.add(latitude);
            countArgs.add(longitude);
            countArgs.add(radius);

            Integer total = jdbc.queryForObject(
                "SELECT count(*)::int " + WORKER_JOINS + " " + nearbyWhere,
                Integer.class,
                countArgs.toArray()
            );

            List<Object> selectArgs = new ArrayList<>();
            selectArgs.add(latitude);
            selectArgs.add(latitude);
            selectArgs.add(longitude);
            selectArgs.addAll(countArgs);
            selectArgs.add(latitude);
            selectArgs.add(latitude);
            selectArgs.add(longitude);
            selectArgs.add(limit);
            selectArgs.add(offset);

            List<WorkerCard> items = jdbc.query(
                "SELECT " + WORKER_COLUMNS + ", round((" + DISTANCE_EXPR + ")::numeric, 1)::float8 AS distance_km "
                    + WORKER_JOINS + " " + nearbyWhere
                    + " ORDER BY " + DISTANCE_EXPR + ", rating DESC, a.id LIMIT ? OFFSET ?",
                workerMapper(true),
                selectArgs.toArray()
            );
            return new PageResponse<>(items, total != null ? total : 0, page, limit);
        }

        Integer total = jdbc.queryForObject(
            "SELECT count(*)::int " + WORKER_JOINS + " " + where,
            Integer.class,
            baseArgs.toArray()
        );
        String orderBy = SORT_ORDERS.getOrDefault(sort != null ? sort : "rating", "rating DESC");
        List<Object> selectArgs = new ArrayList<>(baseArgs);
        selectArgs.add(limit);
        selectArgs.add(offset);

        List<WorkerCard> items = jdbc.query(
            "SELECT " + WORKER_COLUMNS + " " + WORKER_JOINS + " " + where
                + " ORDER BY " + orderBy + ", a.id LIMIT ? OFFSET ?",
            workerMapper(false),
            selectArgs.toArray()
        );
        return new PageResponse<>(items, total != null ? total : 0, page, limit);
    }

    public Map<String, Object> workerDetails(UUID workerId) {
        List<WorkerCard> workers = jdbc.query(
            "SELECT " + WORKER_COLUMNS + " " + WORKER_JOINS + " WHERE " + VISIBLE_WORKER + " AND a.id = ?",
            workerMapper(false),
            workerId
        );
        if (workers.isEmpty()) throw ApiException.notFound();

        List<Map<String, Object>> reviews = jdbc.queryForList("""
            SELECT r.booking_id AS id, r.rating, r.comment,
                concat(split_part(trim(a.full_name), ' ', 1),
                    CASE WHEN split_part(trim(a.full_name), ' ', 2) <> ''
                        THEN ' ' || left(split_part(trim(a.full_name), ' ', 2), 1) || '.'
                        ELSE '' END) AS "customerName",
                r.created_at AS "createdAt"
            FROM reviews r
            JOIN accounts a ON a.id = r.customer_id
            WHERE r.worker_id = ?
            ORDER BY r.created_at DESC, r.booking_id
            LIMIT 20
            """, workerId);

        List<Map<String, Object>> portfolio = jdbc.queryForList("""
            SELECT id, title, created_at AS "createdAt"
            FROM media
            WHERE owner_id = ? AND purpose = 'portfolio'
            ORDER BY created_at DESC, id
            LIMIT 50
            """, workerId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("worker", workers.getFirst());
        result.put("reviews", reviews);
        result.put("portfolio", portfolio);
        return result;
    }

    public List<UUID> favoriteIds(UUID customerId) {
        return jdbc.query(
            "SELECT worker_id FROM favorites WHERE customer_id = ?",
            (rs, rn) -> UUID.fromString(rs.getString("worker_id")),
            customerId
        );
    }

    @Transactional
    public void addFavorite(UUID customerId, UUID workerId) {
        Integer found = jdbc.queryForObject(
            "SELECT count(*) " + WORKER_JOINS + " WHERE " + VISIBLE_WORKER + " AND a.id = ?",
            Integer.class,
            workerId
        );
        if (found == null || found == 0) throw ApiException.notFound();
        jdbc.update(
            "INSERT INTO favorites(customer_id, worker_id) VALUES(?, ?) ON CONFLICT DO NOTHING",
            customerId, workerId
        );
    }

    @Transactional
    public void removeFavorite(UUID customerId, UUID workerId) {
        jdbc.update("DELETE FROM favorites WHERE customer_id = ? AND worker_id = ?", customerId, workerId);
    }
}
