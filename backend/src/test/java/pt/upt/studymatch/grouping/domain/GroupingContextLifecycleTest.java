package pt.upt.studymatch.grouping.domain;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroupingContextLifecycleTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);

    @Test
    void followsDraftReadyPublishedClosedLifecycleAndEnforcesRulesPerState() {
        GroupingContext context = new GroupingContext("Final Project", "Desc", null, 10L, CLOCK);
        assertEquals(GroupingContextStatus.DRAFT, context.getStatus());
        assertTrue(context.isOwnedBy(10L));
        assertFalse(context.isOwnedBy(20L));

        assertDoesNotThrow(() -> context.replaceParticipants(List.of(1L, 2L, 3L, 4L)));
        assertDoesNotThrow(context::ensureCanGenerate);
        assertThrows(InvalidContextStateException.class, context::reopen);
        assertThrows(InvalidContextStateException.class, context::unpublish);
        assertThrows(InvalidContextStateException.class, context::close);

        context.markReady();
        assertEquals(GroupingContextStatus.READY, context.getStatus());
        assertThrows(InvalidContextStateException.class, () -> context.replaceParticipants(List.of(1L, 2L)));
        assertDoesNotThrow(context::ensureCanGenerate);
        assertThrows(InvalidContextStateException.class, context::markReady);
        assertThrows(InvalidContextStateException.class, context::close);

        context.reopen();
        assertEquals(GroupingContextStatus.DRAFT, context.getStatus());
        assertDoesNotThrow(() -> context.replaceParticipants(List.of(1L, 2L, 3L, 4L, 5L)));
        context.markReady();

        context.publish();
        assertEquals(GroupingContextStatus.PUBLISHED, context.getStatus());
        assertThrows(InvalidContextStateException.class, context::ensureEditable);
        assertThrows(InvalidContextStateException.class, context::ensureCanGenerate);
        assertThrows(InvalidContextStateException.class, context::reopen);

        context.unpublish();
        assertEquals(GroupingContextStatus.READY, context.getStatus());
        context.publish();

        context.close();
        assertEquals(GroupingContextStatus.CLOSED, context.getStatus());
        assertThrows(InvalidContextStateException.class, context::ensureEditable);
        assertThrows(InvalidContextStateException.class, context::ensureCanGenerate);
        assertThrows(InvalidContextStateException.class, context::markReady);
        assertThrows(InvalidContextStateException.class, context::reopen);
        assertThrows(InvalidContextStateException.class, context::unpublish);
        assertThrows(InvalidContextStateException.class, context::close);
    }
}
