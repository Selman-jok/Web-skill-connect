package com.skillconnect.service;

import com.skillconnect.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.*;

@Component
public class DemoSeedService implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoSeedService.class);

    public static final String DEMO_CUSTOMER_EMAIL = "demo-customer@example.test";
    public static final String DEMO_WORKER_EMAIL = "demo-worker@example.test";
    public static final String DEMO_PENDING_WORKER_EMAIL = "demo-pending-worker@example.test";
    public static final String DEMO_ADMIN_EMAIL = "demo-admin@example.test";

    private static final byte[] SAMPLE_PNG = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aZuoAAAAASUVORK5CYII=");

    private final JdbcTemplate jdbc;
    private final TransactionTemplate txTemplate;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties props;

    public DemoSeedService(JdbcTemplate jdbc, TransactionTemplate txTemplate, PasswordEncoder passwordEncoder, AppProperties props) {
        this.jdbc = jdbc;
        this.txTemplate = txTemplate;
        this.passwordEncoder = passwordEncoder;
        this.props = props;
    }

    private record TradeWorker(
        String email, String name, String trade, String neighborhood,
        double lat, double lon, int rate, int experience,
        String portrait, String projectImage, String projectTitle,
        List<String> skills, String bio, List<String> reviews
    ) {}

    private record ProjectStory(String image, String title, List<String> related, List<String> reviews) {}

    @Override
    public void run(ApplicationArguments args) {
        if (!props.isAutoSeedDemo()) return;
        try {
            Integer existingCount = jdbc.queryForObject(
                "SELECT count(*) FROM accounts WHERE email IN (?, ?, ?, ?)",
                Integer.class,
                DEMO_CUSTOMER_EMAIL, DEMO_WORKER_EMAIL, DEMO_PENDING_WORKER_EMAIL, DEMO_ADMIN_EMAIL
            );
            if (existingCount != null && existingCount == 4) return;
        } catch (Exception e) {
            log.debug("Skipping demo seed check: {}", e.getMessage());
            return;
        }

        txTemplate.executeWithoutResult(status -> seedAll());
        log.info("SkillConnect demo accounts and marketplace data are ready.");
    }

    private String seedId(int number) {
        return "95e8c94d-7725-461d-bbe9-527f044a" + String.format("%04d", number);
    }

    private byte[] loadMedia(String name) {
        ClassPathResource res = new ClassPathResource("demo-media/" + name + ".jpg");
        if (!res.exists()) return SAMPLE_PNG;
        try (InputStream is = res.getInputStream()) {
            return is.readAllBytes();
        } catch (IOException e) {
            return SAMPLE_PNG;
        }
    }

    private void insertPhoto(UUID id, UUID userId, String purpose, String title, String filename) {
        byte[] bytes = loadMedia(filename);
        String mime = bytes == SAMPLE_PNG ? "image/png" : "image/jpeg";
        jdbc.update("""
            INSERT INTO media(id, owner_id, purpose, title, mime, content)
            VALUES(?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO NOTHING
            """, id, userId, purpose, title, mime, bytes);
    }

    private UUID upsertAccount(String email, String fullName, String role, String passwordHash) {
        List<UUID> inserted = jdbc.query("""
            INSERT INTO accounts(full_name, email, phone, city, address, password_hash, role)
            VALUES(?, ?, '0900000000', 'Addis Ababa', 'Bole Sub-City', ?, ?)
            ON CONFLICT(email) DO NOTHING
            RETURNING id
            """, (rs, rn) -> UUID.fromString(rs.getString("id")), fullName, email, passwordHash, role);
        if (!inserted.isEmpty()) return inserted.getFirst();
        return jdbc.queryForObject("SELECT id FROM accounts WHERE email = ?", UUID.class, email);
    }

    private void upsertWorkerProfile(UUID userId, UUID catId, int experience, List<String> skills, String bio,
                                     int rate, String verification, Double lat, Double lon) {
        jdbc.execute((Connection con) -> {
            try (PreparedStatement ps = con.prepareStatement("""
                INSERT INTO worker_profiles(user_id, category_id, experience, skills, bio, rate, verification, service_latitude, service_longitude)
                VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(user_id) DO NOTHING
                """)) {
                ps.setObject(1, userId);
                ps.setObject(2, catId);
                ps.setInt(3, experience);
                ps.setArray(4, con.createArrayOf("text", skills.toArray()));
                ps.setString(5, bio);
                ps.setBigDecimal(6, BigDecimal.valueOf(rate));
                ps.setString(7, verification);
                if (lat != null && lon != null) {
                    ps.setBigDecimal(8, BigDecimal.valueOf(lat));
                    ps.setBigDecimal(9, BigDecimal.valueOf(lon));
                } else {
                    ps.setObject(8, null);
                    ps.setObject(9, null);
                }
                ps.executeUpdate();
            }
            return null;
        });
    }

    private void seedAll() {
        String passwordHash = passwordEncoder.encode(props.getDemoPassword());

        UUID adminId = upsertAccount(DEMO_ADMIN_EMAIL, "SkillConnect Administrator", "admin", passwordHash);
        UUID demoCustomerId = upsertAccount(DEMO_CUSTOMER_EMAIL, "Demo Customer", "customer", passwordHash);
        UUID demoWorkerId = upsertAccount(DEMO_WORKER_EMAIL, "Demo Electrician", "worker", passwordHash);
        UUID pendingWorkerId = upsertAccount(DEMO_PENDING_WORKER_EMAIL, "Demo Applicant", "worker", passwordHash);

        UUID electricianCatId = jdbc.queryForObject("SELECT id FROM categories WHERE name = 'Electrician'", UUID.class);

        upsertWorkerProfile(
            demoWorkerId, electricianCatId, 5,
            List.of("Lighting", "Wiring repairs", "Fixture installation"),
            "I help households troubleshoot electrical faults, upgrade lighting, and install fixtures. I explain the options and test every circuit before leaving.",
            750, "approved", 9.01, 38.77
        );
        upsertWorkerProfile(
            pendingWorkerId, electricianCatId, 4,
            List.of("Electrical installation", "Fixture repair"),
            "Qualified electrician providing lighting and fixture installation.",
            700, "pending", null, null
        );

        UUID pendingVerifId = UUID.fromString("95e8c94d-7725-461d-bbe9-527f044a0201");
        UUID approvedVerifId = UUID.fromString("95e8c94d-7725-461d-bbe9-527f044a0202");
        seedVerification(pendingVerifId, pendingWorkerId, "pending", null);
        seedVerification(approvedVerifId, demoWorkerId, "approved", adminId);

        // 3 Core Fixtures for Demo Customer & Demo Worker
        seedCoreFixture(1, demoCustomerId, demoWorkerId, electricianCatId, "Inspect the porch light", "pending", 3, List.of("pending"));
        seedCoreFixture(2, demoCustomerId, demoWorkerId, electricianCatId, "Replace the hallway fixture", "accepted", 2, List.of("pending", "accepted"));
        seedCoreFixture(3, demoCustomerId, demoWorkerId, electricianCatId, "Repair the kitchen lighting", "confirmed", -7,
            List.of("pending", "accepted", "in_progress", "completed", "confirmed"));

        // 12 Customers
        List<String> customerNames = List.of(
            "Miriam Alemu", "Dawit Girma", "Selam Kebede", "Samuel Tadesse", "Ruth Mengistu", "Natnael Berhane",
            "Martha Gizaw", "Henok Getachew", "Eden Solomon", "Amanuel Daniel", "Bethlehem Abebe", "Nahom Teshome"
        );
        List<UUID> customerIds = new ArrayList<>();
        for (int i = 0; i < customerNames.size(); i++) {
            customerIds.add(upsertAccount("demo-client-" + (i + 1) + "@example.test", customerNames.get(i), "customer", passwordHash));
        }

        List<TradeWorker> workers = buildTradeWorkers();
        List<ProjectStory> stories = buildStories();
        List<UUID> workerUserIds = new ArrayList<>();
        List<UUID> workerCatIds = new ArrayList<>();

        for (int i = 0; i < workers.size(); i++) {
            TradeWorker tw = workers.get(i);
            UUID uid = tw.email().equals(DEMO_WORKER_EMAIL)
                ? demoWorkerId
                : upsertAccount(tw.email(), tw.name(), "worker", passwordHash);
            UUID catId = jdbc.queryForObject("SELECT id FROM categories WHERE name = ?", UUID.class, tw.trade());
            upsertWorkerProfile(uid, catId, tw.experience(), tw.skills(), tw.bio(), tw.rate(), "approved", tw.lat(), tw.lon());
            seedVerification(UUID.fromString(seedId(500 + i)), uid, "approved", adminId);

            if (tw.portrait() != null) {
                UUID portraitId = UUID.fromString(seedId(600 + 2 * i));
                insertPhoto(portraitId, uid, "avatar", tw.name(), tw.portrait());
                jdbc.update("UPDATE accounts SET avatar = ? WHERE id = ? AND avatar IS NULL", portraitId, uid);
            }
            if (i < stories.size()) {
                ProjectStory st = stories.get(i);
                insertPhoto(UUID.fromString(seedId(850 + i)), uid, "portfolio", st.title(), st.image());
            }
            insertPhoto(UUID.fromString(seedId(601 + 2 * i)), uid, "portfolio", tw.projectTitle(), tw.projectImage());

            workerUserIds.add(uid);
            workerCatIds.add(catId);
        }

        // Historical bookings over 6 months
        List<Map.Entry<Integer, List<String>>> history = List.of(
            Map.entry(5, List.of("confirmed", "confirmed", "cancelled")),
            Map.entry(4, List.of("confirmed", "confirmed", "confirmed", "completed")),
            Map.entry(3, List.of("confirmed", "confirmed", "confirmed", "rejected", "cancelled")),
            Map.entry(2, List.of("confirmed", "completed", "confirmed", "rejected")),
            Map.entry(1, List.of("confirmed", "confirmed", "completed", "confirmed", "cancelled", "confirmed")),
            Map.entry(0, List.of("pending", "accepted", "in_progress", "in_progress", "completed", "confirmed", "pending", "accepted"))
        );

        int seq = 0;
        for (var entry : history) {
            int age = entry.getKey();
            for (String status : entry.getValue()) {
                int wIdx = seq % 3;
                TradeWorker tw = workers.get(wIdx);
                UUID custId = (seq % 4 == 0) ? demoCustomerId : customerIds.get(seq % 6);
                seedBooking(
                    UUID.fromString(seedId(700 + seq)),
                    custId, workerUserIds.get(wIdx), workerCatIds.get(wIdx),
                    tw.neighborhood(), tw.projectTitle(), age, seq % 19,
                    status, tw.rate() * ((seq + 1) % 4 + 1),
                    (seq + 1) % 4 == 0 ? 4 : 5, tw.reviews().getFirst()
                );
                seq++;
            }
        }

        // Core 6 stories bookings
        List<String> openStatuses = List.of("pending", "accepted", "in_progress", "in_progress", "completed", "accepted");
        for (int i = 0; i < 6; i++) {
            TradeWorker tw = workers.get(i);
            ProjectStory st = stories.get(i);
            List<String> titles = List.of(st.title(), st.related().get(0), tw.projectTitle(), st.related().get(1));
            for (int off = 0; off < titles.size(); off++) {
                seedBooking(
                    UUID.fromString(seedId(900 + i * 6 + off)),
                    customerIds.get((i + off * 3) % customerIds.size()),
                    workerUserIds.get(i), workerCatIds.get(i),
                    tw.neighborhood(), titles.get(off), 4 - off, 6 + i,
                    "confirmed", tw.rate() * (off + 2),
                    off == (i + 1) % 4 ? 4 : 5, st.reviews().get(off)
                );
            }
            for (int off = 0; off < 2; off++) {
                String stName = off == 0 ? openStatuses.get(i) : "pending";
                UUID custId = off == 0 ? demoCustomerId : customerIds.get(i + 6);
                seedBooking(
                    UUID.fromString(seedId(904 + i * 6 + off)),
                    custId, workerUserIds.get(i), workerCatIds.get(i),
                    tw.neighborhood(), off == 0 ? st.title() : st.related().get(0), 0, 4 + i,
                    stName, tw.rate() * 2, null, null
                );
            }
        }

        // Catalog trades bookings
        List<String> catalogStatuses = List.of("confirmed", "confirmed", "confirmed", "completed", "in_progress", "pending");
        for (int i = 6; i < workers.size(); i++) {
            TradeWorker tw = workers.get(i);
            int idx = i - 6;
            List<String> titles = List.of(
                tw.projectTitle(),
                tw.skills().get(0) + " appointment",
                tw.skills().get(1) + " service",
                tw.skills().get(2) + " and follow-up",
                tw.skills().get(0) + " inspection",
                tw.skills().get(1) + " estimate"
            );
            for (int off = 0; off < catalogStatuses.size(); off++) {
                String stName = catalogStatuses.get(off);
                UUID custId = (off == 5 && idx % 4 == 0) ? demoCustomerId : customerIds.get((idx + off * 2) % customerIds.size());
                Integer rating = off < 3 ? ((idx + off) % 3 == 0 ? 4 : 5) : null;
                String comment = off < 3 ? tw.reviews().get(off) : null;
                seedBooking(
                    UUID.fromString(seedId(1000 + idx * 6 + off)),
                    custId, workerUserIds.get(i), workerCatIds.get(i),
                    tw.neighborhood(), titles.get(off),
                    off < 3 ? 5 - (idx + off) % 5 : 0, 3 + (idx + off) % 8,
                    stName, tw.rate() * (2 + off % 3), rating, comment
                );
            }
        }
    }

    private void seedVerification(UUID id, UUID workerId, String status, UUID reviewerId) {
        List<UUID> inserted = jdbc.query("""
            INSERT INTO verifications(id, worker_id, status, reviewer_id, reviewed_at)
            SELECT ?, user_id, ?, ?, CASE WHEN ?::uuid IS NOT NULL THEN now() END
            FROM worker_profiles
            WHERE user_id = ? AND verification = ?
              AND NOT EXISTS (SELECT 1 FROM verifications WHERE worker_id = ?)
            ON CONFLICT DO NOTHING
            RETURNING id
            """, (rs, rn) -> UUID.fromString(rs.getString("id")),
            id, status, reviewerId, reviewerId, workerId, status, workerId);
        if (inserted.isEmpty()) return;
        for (var doc : List.of(Map.entry("government_id", "National ID"), Map.entry("certificate", "Trade Certificate"))) {
            jdbc.update("""
                INSERT INTO media(owner_id, purpose, verification_id, title, mime, content)
                VALUES(?, ?, ?, ?, 'image/png', ?)
                """, workerId, doc.getKey(), id, doc.getValue(), SAMPLE_PNG);
        }
    }

    private void seedCoreFixture(int index, UUID customerId, UUID workerId, UUID catId, String title,
                                 String status, int daysOffset, List<String> events) {
        UUID id = UUID.fromString("95e8c94d-7725-461d-bbe9-527f044a010" + index);
        List<UUID> inserted = jdbc.query("""
            INSERT INTO bookings(id, customer_id, worker_id, category_id, title, description, location, preferred_at, budget, status)
            VALUES(?, ?, ?, ?, ?, 'Synthetic local booking for checking the customer and worker workflows.',
                   'Addis Ababa', now() + ?::int * interval '1 day', 750, ?)
            ON CONFLICT(id) DO NOTHING
            RETURNING id
            """, (rs, rn) -> UUID.fromString(rs.getString("id")), id, customerId, workerId, catId, title, daysOffset, status);
        if (inserted.isEmpty()) return;

        if ("pending".equals(status)) {
            jdbc.update("INSERT INTO favorites(customer_id, worker_id) VALUES(?, ?) ON CONFLICT DO NOTHING", customerId, workerId);
        }
        for (String ev : events) {
            UUID actor = ("pending".equals(ev) || "confirmed".equals(ev)) ? customerId : workerId;
            jdbc.update("INSERT INTO booking_events(booking_id, actor_id, status) VALUES(?, ?, ?)", id, actor, ev);
        }
        if ("accepted".equals(status)) {
            jdbc.update("INSERT INTO messages(booking_id, sender_id, body) VALUES(?, ?, ?), (?, ?, ?)",
                id, customerId, "Could you confirm the appointment time?",
                id, workerId, "Yes, the appointment is confirmed.");
        }
        if ("confirmed".equals(status)) {
            jdbc.update("INSERT INTO reviews(booking_id, worker_id, customer_id, rating, comment) VALUES(?, ?, ?, 5, ?)",
                id, workerId, customerId, "Excellent work on the kitchen lights.");
        }
    }

    private void seedBooking(UUID id, UUID customerId, UUID workerId, UUID catId, String neighborhood,
                             String title, int ageMonths, int dayOffset, String status, int budget,
                             Integer rating, String comment) {
        List<Map<String, Object>> inserted = jdbc.queryForList("""
            INSERT INTO bookings(id, customer_id, worker_id, category_id, title, description, location, preferred_at, budget, status, created_at, updated_at)
            SELECT ?, ?, ?, ?, ?, ?, ?, stamp + interval '1 day', ?, ?, stamp, least(now(), stamp + interval '2 days')
            FROM (
                SELECT least(now() - interval '1 minute',
                    date_trunc('month', now()) - (?::int * interval '1 month') + ?::int * interval '1 day') AS stamp
            ) date
            ON CONFLICT(id) DO NOTHING
            RETURNING created_at, updated_at
            """,
            id, customerId, workerId, catId, title,
            "Service appointment for " + title.toLowerCase(Locale.ROOT) + ". Confirm access and scope with the customer.",
            neighborhood + ", Addis Ababa", BigDecimal.valueOf(budget), status, ageMonths, dayOffset);
        if (inserted.isEmpty()) return;

        Object createdAt = inserted.getFirst().get("created_at");
        Object updatedAt = inserted.getFirst().get("updated_at");
        List<String> stages = switch (status) {
            case "pending" -> List.of("pending");
            case "accepted" -> List.of("pending", "accepted");
            case "in_progress" -> List.of("pending", "accepted", "in_progress");
            case "completed" -> List.of("pending", "accepted", "in_progress", "completed");
            case "confirmed" -> List.of("pending", "accepted", "in_progress", "completed", "confirmed");
            case "rejected" -> List.of("pending", "rejected");
            case "cancelled" -> List.of("pending", "cancelled");
            default -> List.of(status);
        };
        for (String tr : stages) {
            UUID actor = ("pending".equals(tr) || "confirmed".equals(tr) || "cancelled".equals(tr)) ? customerId : workerId;
            Object stamp = "pending".equals(tr) ? createdAt : updatedAt;
            jdbc.update("INSERT INTO booking_events(booking_id, actor_id, status, created_at) VALUES(?, ?, ?, ?)",
                id, actor, tr, stamp);
        }
        if ("confirmed".equals(status) && rating != null && comment != null) {
            jdbc.update("INSERT INTO reviews(booking_id, worker_id, customer_id, rating, comment, created_at) VALUES(?, ?, ?, ?, ?, ?)",
                id, workerId, customerId, rating, comment, updatedAt);
        }
    }

    private List<TradeWorker> buildTradeWorkers() {
        return List.of(
            new TradeWorker(DEMO_WORKER_EMAIL, "Demo Electrician", "Electrician", "Bole", 9.01, 38.77, 750, 5,
                "portrait", "electrical", "Pendant lighting installation",
                List.of("Lighting", "Wiring repairs", "Fixture installation"),
                "I help households troubleshoot electrical faults, upgrade lighting, and install fixtures. I explain the options and test every circuit before leaving.",
                List.of("The fixtures line up perfectly and the room is much brighter. Everything was explained before the work started.")),
            new TradeWorker("demo-plumber@example.test", "Hana Tesfaye", "Plumber", "Kazanchis", 9.02, 38.76, 680, 8,
                "plumber", "plumbing", "Kitchen sink and mixer replacement",
                List.of("Leak repair", "Fixture replacement", "Drain maintenance"),
                "I repair leaks, fit sinks and taps, and maintain water systems for homes and small businesses. I offer clear quotes and tidy up after the job.",
                List.of("Hana found the leak quickly, explained the repair, and left the kitchen spotless.")),
            new TradeWorker("demo-carpenter@example.test", "Yonas Bekele", "Carpenter", "Saris", 8.97, 38.75, 920, 11,
                "carpenter", "woodwork", "Custom oak hallway storage",
                List.of("Built-in cabinetry", "Furniture repair", "Door fitting"),
                "I build fitted storage and repair furniture. I take measurements on site and help customers choose finishes that suit the room and budget.",
                List.of("The new storage fits our hallway exactly. The finish and attention to detail were excellent.")),
            new TradeWorker("demo-painter@example.test", "Mekdes Abate", "Painter", "Piassa", 9.04, 38.75, 640, 9,
                "painter", "painting-living", "Living room repaint and accent wall",
                List.of("Interior painting", "Surface preparation", "Trim finishing"),
                "I prepare walls, repair surface imperfections, and paint interiors and exteriors. I protect furniture and help customers compare paint finishes.",
                List.of("Mekdes protected our furniture and kept the trim edges clean. The new colour warms up the room.")),
            new TradeWorker("demo-cleaner@example.test", "Liya Assefa", "Cleaner", "Kirkos", 9.01, 38.75, 490, 6,
                "cleaner", "cleaning-kitchen", "Move-out kitchen deep clean",
                List.of("Deep cleaning", "Move-out cleaning", "Glass and surface care"),
                "I clean occupied homes and rental properties focusing on kitchens, bathrooms, and hard-to-reach surfaces with a final checklist.",
                List.of("The oven, sinks and cabinet fronts looked great at handover. Liya checked the list with us before leaving.")),
            new TradeWorker("demo-solar@example.test", "Bereket Desta", "Solar Technician", "Yeka", 9.06, 38.78, 1250, 10,
                "solar-worker", "solar-roof", "Residential rooftop solar installation",
                List.of("Solar installation", "Battery backup", "System maintenance"),
                "I install and maintain residential solar and battery systems, assess power needs, and document the handover.",
                List.of("Bereket explained how to check the inverter after installation and left us a clear handover.")),
            new TradeWorker("demo-trade-masonry@example.test", "Abel Mengistu", "Mason", "Arat Kilo", 9.04, 38.76, 840, 4,
                "masonry", "masonry", "Stone retaining wall and steps",
                List.of("Masonry", "Stonework", "Mortar repairs"),
                "I repair masonry and build stone walls, paths, and steps. I check drainage and explain which materials suit the site.",
                List.of("The steps feel solid and the finished wall follows the garden slope beautifully.", "Abel kept the work area tidy.", "The repaired mortar blends naturally.")),
            new TradeWorker("demo-trade-welding@example.test", "Tigist Kebede", "Welder", "Megenagna", 9.03, 38.80, 970, 5,
                "welding", "welding", "Custom steel courtyard gate",
                List.of("Metal fabrication", "Gate repair", "Steel welding"),
                "I make and repair metal gates, rails, and brackets. I measure on site and check that moving parts work smoothly after fitting.",
                List.of("The new gate closes smoothly and each hinge lines up perfectly.", "Tigist explained the finish options.", "The repaired railing is sturdy again.")),
            new TradeWorker("demo-trade-mechanic@example.test", "Robel Girma", "Mechanic", "Gerji", 9.01, 38.81, 950, 6,
                "mechanic", "mechanic", "Routine vehicle service",
                List.of("Vehicle servicing", "Diagnostics", "Brake checks"),
                "I handle routine servicing and diagnose common mechanical problems. I walk customers through inspection results before recommending repairs.",
                List.of("Robel explained the service findings and showed us the worn parts.", "The car now runs quietly.", "Clear estimate before work.")),
            new TradeWorker("demo-trade-garden@example.test", "Saron Hailu", "Gardener", "Gotera", 8.99, 38.76, 550, 7,
                "garden", "garden", "Courtyard planting and borders",
                List.of("Planting", "Garden maintenance", "Pruning"),
                "I plant and maintain compact gardens and courtyards. I choose plants for local light and leave a simple watering plan.",
                List.of("The courtyard feels much greener.", "Saron left a practical watering plan.", "The shrubs were trimmed neatly.")),
            new TradeWorker("demo-trade-handyman@example.test", "Nati Abebe", "Handyman", "Mexico Square", 9.01, 38.74, 620, 8,
                "handyman", "handyman", "Entryway shelves and wall hooks",
                List.of("Shelf mounting", "Minor repairs", "Hardware fitting"),
                "I take care of small household repairs, shelving, and hardware. I bring the right fixings and confirm layout with customers.",
                List.of("The shelves are level and useful.", "Nati handled several small repairs in one visit.", "Hooks spaced cleanly.")),
            new TradeWorker("demo-trade-tiler@example.test", "Lulit Alemu", "Tiler", "Lideta", 9.02, 38.72, 890, 9,
                "tiling", "tiling", "Walk-in shower tiling",
                List.of("Bathroom tiling", "Grouting", "Tile repairs"),
                "I tile bathrooms, kitchens, and floors. I discuss layout and grout colours before cutting so the edges sit neatly.",
                List.of("The shower tiles line up neatly.", "Lulit worked cleanly around corners.", "Helpful maintenance advice.")),
            new TradeWorker("demo-trade-roofing@example.test", "Kaleb Tadesse", "Roofer", "Shola", 9.05, 38.79, 1120, 10,
                "roofing", "roofing", "Metal roof and gutter replacement",
                List.of("Roof repair", "Gutter replacement", "Leak inspection"),
                "I inspect leaks and replace residential roof panels and gutters. I document what needs attention and explain repair options.",
                List.of("The gutters drain properly now.", "Kaleb showed photos before giving the estimate.", "Thorough cleanup.")),
            new TradeWorker("demo-trade-locksmith@example.test", "Feven Desta", "Locksmith", "Gulele", 9.08, 38.73, 790, 6,
                "locksmith", "locksmith", "Front door lock and handle fitting",
                List.of("Lock replacement", "Handle fitting", "Door adjustments"),
                "I replace and fit household locks and handles with property owner approval. I test each fitting and explain care.",
                List.of("The handle turns easily.", "Feven fitted the lock within agreed time.", "Every key tested together.")),
            new TradeWorker("demo-trade-hvac@example.test", "Leul Assefa", "HVAC Technician", "Arat Kilo", 9.04, 38.76, 1180, 7,
                "hvac", "hvac", "Wall-mounted AC installation",
                List.of("AC installation", "Filter servicing", "Cooling diagnostics"),
                "I install and maintain residential air conditioners. I check room requirements before fitting and explain controls at handover.",
                List.of("The room cools evenly now.", "Leul explained filter maintenance.", "Tidy installation.")),
            new TradeWorker("demo-trade-cctv@example.test", "Rahel Bekele", "CCTV Installer", "Megenagna", 9.03, 38.80, 1050, 8,
                "cctv", "cctv", "Entry camera installation",
                List.of("Camera installation", "Cable management", "System setup"),
                "I install residential security cameras and explain viewing and privacy settings before installation.",
                List.of("Entryway clearly visible.", "Cables neatly hidden.", "Checked view together.")),
            new TradeWorker("demo-trade-network@example.test", "Elias Tesfaye", "Network Technician", "Gerji", 9.01, 38.81, 880, 5,
                "network", "network", "Home network equipment setup",
                List.of("Wi-Fi troubleshooting", "Network cabling", "Router setup"),
                "I set up home internet equipment and resolve uneven Wi-Fi coverage. I test key rooms and label connections.",
                List.of("Connection reaches the study.", "Kept usable equipment.", "Stable video calls upstairs.")),
            new TradeWorker("demo-trade-appliance@example.test", "Meron Seifu", "Appliance Repair", "Gotera", 8.99, 38.76, 750, 6,
                "appliance", "appliance", "Washing machine service",
                List.of("Washer diagnostics", "Appliance servicing", "Parts replacement"),
                "I diagnose household appliance faults and explain repair costs before replacing parts.",
                List.of("Washer drains correctly.", "Transparent part cost.", "Spin cycle fixed.")),
            new TradeWorker("demo-trade-assembly@example.test", "Fikru Getachew", "Furniture Assembly", "Mexico Square", 9.01, 38.74, 590, 4,
                "assembly", "assembly", "Home office desk assembly",
                List.of("Flat-pack assembly", "Drawer adjustment", "Furniture anchoring"),
                "I assemble flat-pack furniture and adjust drawers and doors safely.",
                List.of("Desk is level.", "Checked room dimensions first.", "All parts accounted for.")),
            new TradeWorker("demo-trade-pest@example.test", "Hewan Yilma", "Pest Control", "Lideta", 9.02, 38.72, 810, 7,
                "pest", "pest", "Kitchen pest entry prevention",
                List.of("Property inspection", "Entry-point sealing", "Prevention planning"),
                "I inspect homes for pest entry points and plan practical prevention measures.",
                List.of("Found overlooked entry points.", "Clear prevention checklist.", "Clean kitchen repair.")),
            new TradeWorker("demo-trade-glass@example.test", "Mikias Solomon", "Glass Installer", "Shola", 9.05, 38.79, 1080, 9,
                "glass", "glass", "Framed shower glass installation",
                List.of("Shower screens", "Glazing", "Glass panel replacement"),
                "I measure and fit shower screens and residential glass panels and check door clearance and seals.",
                List.of("Shower door moves smoothly.", "Double-checked measurements.", "Clean frame finish."))
        );
    }

    private List<ProjectStory> buildStories() {
        return List.of(
            new ProjectStory("electrical-panel", "Breaker panel replacement",
                List.of("Outdoor security light setup", "Lighting circuit inspection"),
                List.of("The new panel is neatly labelled.", "Porch lights cover the walkway.", "Reading corner is brighter.", "Intermittent fault fixed.")),
            new ProjectStory("plumbing-vanity", "Bathroom vanity plumbing",
                List.of("Water pressure troubleshooting", "Shower fitting replacement"),
                List.of("Fitted vanity without disturbing tiles.", "Steady water pressure.", "Kitchen mixer stopped dripping.", "Tested shower twice.")),
            new ProjectStory("woodwork-shelves", "Custom living room bookshelves",
                List.of("Dining chair frame repair", "Interior door fitting"),
                List.of("Shelves fit awkward corner.", "Dining chairs sturdy again.", "Hallway storage practical.", "Bedroom door closes smoothly.")),
            new ProjectStory("painting-exterior", "Exterior porch repaint",
                List.of("Bedroom wall preparation", "Door and trim refinishing"),
                List.of("Porch looks brighter.", "Old wall marks gone.", "Checked colour in daylight.", "Doors dry evenly.")),
            new ProjectStory("cleaning-bath", "Bathroom and glass deep clean",
                List.of("Post-renovation dust removal", "Apartment handover clean"),
                List.of("Shower glass and grout look fresh.", "Fine dust removed.", "Kitchen ready for inspection.", "Apartment smelled fresh.")),
            new ProjectStory("solar-storage", "Home inverter and battery setup",
                List.of("Backup power assessment", "Solar array maintenance"),
                List.of("Battery fitted neatly.", "Clear outage capacity estimate.", "Smooth rooftop installation.", "Fixed loose panel connection."))
        );
    }
}
