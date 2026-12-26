package com.skillconnect;

import com.skillconnect.common.BookingWorkflow;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BookingWorkflowTest {

    @Test
    void transitionRulesMatchRoleAndStateMachine() {
        var accept = BookingWorkflow.TRANSITIONS.get("accept");
        assertEquals("worker", accept.role());
        assertEquals("accepted", accept.to());
        assertTrue(accept.from().contains("pending"));

        var complete = BookingWorkflow.TRANSITIONS.get("complete");
        assertEquals("worker", complete.role());
        assertTrue(complete.from().contains("accepted"));
        assertTrue(complete.from().contains("in_progress"));
        assertEquals("completed", complete.to());

        var confirm = BookingWorkflow.TRANSITIONS.get("confirm");
        assertEquals("customer", confirm.role());
        assertEquals("confirmed", confirm.to());
        assertTrue(confirm.from().contains("completed"));

        var cancel = BookingWorkflow.TRANSITIONS.get("cancel");
        assertEquals("customer", cancel.role());
        assertTrue(cancel.from().contains("pending"));
        assertTrue(cancel.from().contains("accepted"));
    }

    @Test
    void contactAndFinishedStatusesAreConsistent() {
        assertTrue(BookingWorkflow.CONTACT_STATUSES.contains("accepted"));
        assertTrue(BookingWorkflow.CONTACT_STATUSES.contains("in_progress"));
        assertTrue(BookingWorkflow.CONTACT_STATUSES.containsAll(BookingWorkflow.FINISHED_STATUSES));
        assertFalse(BookingWorkflow.CONTACT_STATUSES.contains("pending"));
        assertFalse(BookingWorkflow.CONTACT_STATUSES.contains("rejected"));
    }
}
