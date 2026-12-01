import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.team9.event.*;
import com.team9.room.*;
import com.team9.time.*;

/**
 * Tests listing events by date and status (FR-07).
 * Students 1 to 25 exist. Scheduled and cancelled events are built with restoreEvent,
 * the same public route storage uses, so these tests don't depend on the scheduling code.
 * EventListingTest
 */
public class EventListingTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);
    private static final List<Integer> INVITEES = List.of(1, 2);
    private EventManager manager;
    private Room room;

    /** Creates a fresh manager and room before each test, so tests never share state */
    @BeforeEach
    void setup() {
        manager = new EventManager(id -> id >= 1 && id <= 25);
        room = new RoomCatalogue().addRoom(1, "Lab", 10, Set.of());
    }

    /** A valid 60 minute plan whose window starts on the given day and lasts 3 days */
    private static EventDraft plan(String title, LocalDate windowStart) {
        return new EventDraft(title, INVITEES, windowStart, windowStart.plusDays(2), 60, Set.of(), 2);
    }

    /** A 60 minute slot on the given date starting at the given hour */
    private static TimeInterval slot(LocalDate date, int hour) {
        return new TimeInterval(date, LocalTime.of(hour, 0), LocalTime.of(hour + 1, 0));
    }

    /** Every invitee PENDING */
    private static Map<Integer, Response> pending() {
        Map<Integer, Response> map = new HashMap<>();
        for (int id : INVITEES) map.put(id, Response.PENDING);
        return map;
    }

    /** Restores an event with a room and time, with the plan's window starting on the slot's date */
    private Event restoreWithSlot(int id, String title, EventStatus status, TimeInterval slot) {
        return manager.restoreEvent(id, plan(title, slot.date()), status, pending(), room, slot);
    }

    /** The IDs of the listed events, in order */
    private static List<Integer> ids(List<Event> events) {
        return events.stream().map(Event::getID).toList();
    }

    // ------------------------------------------------------------------ ordering

    @Test
    void noEventsGivesAnEmptyList() {
        assertTrue(manager.listByDate(null, null).isEmpty());
        assertTrue(manager.listByDate(EventStatus.SCHEDULED, null).isEmpty());
    }

    @Test
    void draftsAreOrderedByTheStartOfTheirWindowNotByID() {
        // Created in the order: day 3, day 1, day 2
        Event third = manager.createDraft(plan("C", DAY.plusDays(2)));
        Event first = manager.createDraft(plan("A", DAY));
        Event second = manager.createDraft(plan("B", DAY.plusDays(1)));

        assertEquals(List.of(first.getID(), second.getID(), third.getID()), ids(manager.listByDate(null, null)));
    }

    @Test
    void scheduledEventsOnTheSameDayAreOrderedByStartTime() {
        restoreWithSlot(1, "Afternoon", EventStatus.SCHEDULED, slot(DAY, 14));
        restoreWithSlot(2, "Morning", EventStatus.SCHEDULED, slot(DAY, 9));
        restoreWithSlot(3, "Noon", EventStatus.SCHEDULED, slot(DAY, 12));

        assertEquals(List.of(2, 3, 1), ids(manager.listByDate(null, null)));
    }

    @Test
    void scheduledEventsUseTheirScheduledDateNotTheirWindowStart() {
        // Event 1's window starts first, but it is scheduled on the last day of the window
        manager.restoreEvent(1, plan("Late", DAY), EventStatus.SCHEDULED, pending(), room, slot(DAY.plusDays(2), 9));
        restoreWithSlot(2, "Early", EventStatus.SCHEDULED, slot(DAY.plusDays(1), 9));

        assertEquals(List.of(2, 1), ids(manager.listByDate(null, null)));
    }

    @Test
    void aDraftIsListedBeforeEventsScheduledOnTheFirstDayOfItsWindow() {
        // Earliest possible time slot of the day (08:00)
        restoreWithSlot(1, "Scheduled", EventStatus.SCHEDULED, slot(DAY, 8));
        Event draft = manager.createDraft(plan("Draft", DAY));

        assertEquals(List.of(draft.getID(), 1), ids(manager.listByDate(null, null)));
    }

    @Test
    void eventsAtTheSameTimeAreOrderedByID() {
        restoreWithSlot(7, "Seven", EventStatus.SCHEDULED, slot(DAY, 10));
        restoreWithSlot(3, "Three", EventStatus.CANCELLED, slot(DAY, 10));
        manager.restoreEvent(5, plan("Five", DAY.plusDays(1)), EventStatus.DRAFT, pending(), null, null);
        manager.restoreEvent(4, plan("Four", DAY.plusDays(1)), EventStatus.DRAFT, pending(), null, null);

        assertEquals(List.of(3, 7, 4, 5), ids(manager.listByDate(null, null)));
    }

    @Test
    void repeatedCallsReturnTheSameOrder() {
        restoreWithSlot(1, "A", EventStatus.SCHEDULED, slot(DAY, 10));
        manager.createDraft(plan("B", DAY));
        restoreWithSlot(3, "C", EventStatus.CANCELLED, slot(DAY, 10));

        List<Integer> firstCall = ids(manager.listByDate(null, null));
        assertEquals(firstCall, ids(manager.listByDate(null, null)));
        assertEquals(firstCall, ids(manager.listByDate(null, null)));
    }

    // ------------------------------------------------------------------ status filter

    @Test
    void filteringByStatusKeepsOnlyThatStatusInDateOrder() {
        restoreWithSlot(1, "Scheduled later", EventStatus.SCHEDULED, slot(DAY.plusDays(3), 9));
        Event draft = manager.createDraft(plan("Draft", DAY));
        restoreWithSlot(3, "Cancelled", EventStatus.CANCELLED, slot(DAY.plusDays(1), 9));
        restoreWithSlot(4, "Scheduled sooner", EventStatus.SCHEDULED, slot(DAY.plusDays(2), 9));

        assertEquals(List.of(4, 1), ids(manager.listByDate(EventStatus.SCHEDULED, null)));
        assertEquals(List.of(draft.getID()), ids(manager.listByDate(EventStatus.DRAFT, null)));
        assertEquals(List.of(3), ids(manager.listByDate(EventStatus.CANCELLED, null)));
    }

    @Test
    void nullStatusListsEveryEvent() {
        manager.createDraft(plan("Draft", DAY));
        restoreWithSlot(2, "Scheduled", EventStatus.SCHEDULED, slot(DAY.plusDays(1), 9));
        restoreWithSlot(3, "Cancelled", EventStatus.CANCELLED, slot(DAY.plusDays(2), 9));

        assertEquals(3, manager.listByDate(null, null).size());
    }

    @Test
    void aStatusWithNoEventsGivesAnEmptyList() {
        manager.createDraft(plan("Draft", DAY));

        assertTrue(manager.listByDate(EventStatus.CANCELLED, null).isEmpty());
    }

    @Test
    void theListCannotBeChangedByTheCaller() {
        manager.createDraft(plan("Draft", DAY));
        List<Event> listed = manager.listByDate(null, null);

        assertThrows(UnsupportedOperationException.class, () -> listed.clear());
        assertEquals(1, manager.listByDate(null, null).size());
    }

    // ------------------------------------------------------------------ date filter

    @Test
    void aScheduledEventIsOnlyOnItsScheduledDate() {
        // Window is DAY to DAY+2, but it is scheduled on DAY+1
        manager.restoreEvent(1, plan("Mid", DAY), EventStatus.SCHEDULED, pending(), room, slot(DAY.plusDays(1), 9));

        assertTrue(manager.listByDate(null, DAY).isEmpty());
        assertEquals(List.of(1), ids(manager.listByDate(null, DAY.plusDays(1))));
        assertTrue(manager.listByDate(null, DAY.plusDays(2)).isEmpty());
    }

    @Test
    void aDraftIsOnEveryDayOfItsWindowIncludingBothEnds() {
        // Window is DAY to DAY+2
        Event draft = manager.createDraft(plan("Draft", DAY));

        assertTrue(manager.listByDate(null, DAY.minusDays(1)).isEmpty());
        assertEquals(List.of(draft.getID()), ids(manager.listByDate(null, DAY)));
        assertEquals(List.of(draft.getID()), ids(manager.listByDate(null, DAY.plusDays(1))));
        assertEquals(List.of(draft.getID()), ids(manager.listByDate(null, DAY.plusDays(2))));
        assertTrue(manager.listByDate(null, DAY.plusDays(3)).isEmpty());
    }

    @Test
    void theDateFilterKeepsDateOrder() {
        restoreWithSlot(1, "Afternoon", EventStatus.SCHEDULED, slot(DAY, 15));
        restoreWithSlot(2, "Other day", EventStatus.SCHEDULED, slot(DAY.plusDays(1), 9));
        restoreWithSlot(3, "Morning", EventStatus.SCHEDULED, slot(DAY, 9));

        assertEquals(List.of(3, 1), ids(manager.listByDate(null, DAY)));
    }

    @Test
    void statusAndDateFiltersWorkTogether() {
        restoreWithSlot(1, "Scheduled", EventStatus.SCHEDULED, slot(DAY, 9));
        restoreWithSlot(2, "Cancelled", EventStatus.CANCELLED, slot(DAY, 11));
        restoreWithSlot(3, "Scheduled other day", EventStatus.SCHEDULED, slot(DAY.plusDays(1), 9));
        Event draft = manager.createDraft(plan("Draft", DAY));

        assertEquals(List.of(1), ids(manager.listByDate(EventStatus.SCHEDULED, DAY)));
        assertEquals(List.of(2), ids(manager.listByDate(EventStatus.CANCELLED, DAY)));
        assertEquals(List.of(draft.getID()), ids(manager.listByDate(EventStatus.DRAFT, DAY)));
        assertTrue(manager.listByDate(EventStatus.CANCELLED, DAY.plusDays(1)).isEmpty());
    }
}
