package com.skillconnect.common;

import java.util.List;
import java.util.Map;

public final class BookingWorkflow {
    private BookingWorkflow() {
    }

    public record TransitionRule(String role, List<String> from, String to) {
    }

    public static final Map<String, TransitionRule> TRANSITIONS = Map.of(
        "accept", new TransitionRule("worker", List.of("pending"), "accepted"),
        "reject", new TransitionRule("worker", List.of("pending"), "rejected"),
        "start", new TransitionRule("worker", List.of("accepted"), "in_progress"),
        "complete", new TransitionRule("worker", List.of("accepted", "in_progress"), "completed"),
        "confirm", new TransitionRule("customer", List.of("completed"), "confirmed"),
        "cancel", new TransitionRule("customer", List.of("pending", "accepted"), "cancelled")
    );

    public static final List<String> FINISHED_STATUSES = List.of("completed", "confirmed");
    public static final List<String> CONTACT_STATUSES = List.of("accepted", "in_progress", "completed", "confirmed");
    public static final List<String> ALL_STATUSES = List.of(
        "pending", "accepted", "in_progress", "rejected", "completed", "confirmed", "cancelled"
    );
}
