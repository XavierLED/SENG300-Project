import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.team9.event.*;
import com.team9.room.*;
import com.team9.time.*;

/**
 * Tests EventManager (FR-02: create, edit, and view draft events, reject invalid references;
 * FR-03: restore saved events with their IDs; NFR-02: invalid operations change nothing).
 * Students 1 to 25 exist, every other ID is unknown.
 * Scheduled and cancelled events are built with restoreEvent, the same public route storage uses.
 * EventManagerTest
 */
public class EventManagerTest {
    private static final LocalDate START = LocalDate.of(2026, 11, 2);
    private EventManager manager;
    private Room room;

    /** Creates a fresh manager and room before each test, so tests never share state */
    @BeforeEach
    void setup() {
        manager = new EventManager(id -> id >= 1 && id <= 25);
        room = new RoomCatalogue().addRoom(1, "Lab", 10, Set.of(RoomFeature.WHITEBOARD));
    }

    /** A valid plan: 90 minutes, window START to START+2, whiteboard, minimum attendance 2 */
    private static EventDraft draft(String title, List<Integer> invitees) {
        return new EventDraft(title, invitees, START, START.plusDays(2), 90,
                Set.of(RoomFeature.WHITEBOARD), 2);
    }

    /** A mutable map giving every listed student the same response */
    private static Map<Integer, Response> responsesFor(List<Integer> invitees, Response response) {
        Map<Integer, Response> map = new HashMap<>();
        for (int id : invitees) map.put(id, response);
        return map;
    }

    /** A 90 minute slot (matches draft()) on the given date */
    private static TimeInterval slotOn(LocalDate date) {
        return new TimeInterval(date, LocalTime.of(10, 0), LocalTime.of(11, 30));
    }

    // ------------------------------------------------------------------ createDraft

    @Test
    void createDraftStoresAPendingDraft() {
        EventDraft plan = draft("Study", List.of(1, 2, 3));
        Event event = manager.createDraft(plan);

        assertEquals(plan, event.getPlan());
        assertEquals(EventStatus.DRAFT, event.getStatus());
        assertEquals(3, event.getResponses().size());
        for (Response response : event.getResponses().values()) assertEquals(Response.PENDING, response);
        assertTrue(event.getRoom().isEmpty());
        assertTrue(event.getScheduled().isEmpty());
    }

    @Test
    void createDraftAssignsSequentialIds() {
        assertEquals(1, manager.createDraft(draft("A", List.of(1, 2))).getID());
        assertEquals(2, manager.createDraft(draft("B", List.of(1, 2))).getID());
        assertEquals(3, manager.createDraft(draft("C", List.of(1, 2))).getID());
    }

    @Test
    void createDraftWithUnknownInviteeIsRejectedAndStoresNothing() {
        assertThrows(IllegalArgumentException.class, () -> manager.createDraft(draft("A", List.of(1, 99))));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void createDraftInviteeIdBoundaries() {
        manager.createDraft(draft("A", List.of(1, 25)));
        assertThrows(IllegalArgumentException.class, () -> manager.createDraft(draft("B", List.of(0, 1))));
        assertThrows(IllegalArgumentException.class, () -> manager.createDraft(draft("C", List.of(1, 26))));
        assertEquals(1, manager.getAll().size());
    }

    @Test
    void failedCreateDoesNotConsumeAnId() {
        manager.createDraft(draft("A", List.of(1, 2)));
        assertThrows(IllegalArgumentException.class, () -> manager.createDraft(draft("Bad", List.of(1, 99))));
        assertEquals(2, manager.createDraft(draft("B", List.of(1, 2))).getID());
    }

    @Test
    void createDraftNullIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> manager.createDraft(null));
        assertTrue(manager.getAll().isEmpty());
    }

    // -------------------------------------------------------------------- editDraft

    @Test
    void editDraftReplacesThePlanAndKeepsTheId() {
        Event created = manager.createDraft(draft("Old", List.of(1, 2, 3)));
        EventDraft newPlan = draft("New", List.of(4, 5));

        Event edited = manager.editDraft(created.getID(), newPlan);

        assertSame(created, edited);
        assertEquals(1, edited.getID());
        assertEquals(newPlan, manager.getEvent(1).orElseThrow().getPlan());
        assertEquals(1, manager.getAll().size());
    }

    @Test
    void editDraftResetsAnsweredResponsesToPendingForTheNewInvitees() {
        // Real answers first, otherwise "everything is PENDING" would already be true before the edit
        Map<Integer, Response> answers = new HashMap<>();
        answers.put(1, Response.ACCEPTED);
        answers.put(2, Response.DECLINED);
        answers.put(3, Response.ACCEPTED);
        Event event = manager.restoreEvent(1, draft("Old", List.of(1, 2, 3)), EventStatus.DRAFT, answers, null, null);

        manager.editDraft(1, draft("New", List.of(3, 4)));

        assertEquals(List.of(3, 4), List.copyOf(event.getResponses().keySet()));
        // Student 3 was ACCEPTED before the edit, so this fails if the reset is missing
        assertEquals(Response.PENDING, event.getResponses().get(3));
        assertEquals(Response.PENDING, event.getResponses().get(4));
    }

    @Test
    void editDraftWithTheSameInviteesStillResetsResponses() {
        Event event = manager.restoreEvent(1, draft("Old", List.of(1, 2)), EventStatus.DRAFT,
                responsesFor(List.of(1, 2), Response.ACCEPTED), null, null);

        manager.editDraft(1, draft("Renamed", List.of(1, 2)));

        for (Response response : event.getResponses().values()) assertEquals(Response.PENDING, response);
    }

    @Test
    void editDraftUnknownEventIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> manager.editDraft(77, draft("A", List.of(1, 2))));
    }

    @Test
    void editDraftWithUnknownInviteeIsRejectedAndChangesNothing() {
        EventDraft original = draft("Old", List.of(1, 2, 3));
        Event event = manager.createDraft(original);

        assertThrows(IllegalArgumentException.class, () -> manager.editDraft(event.getID(), draft("New", List.of(1, 98))));

        assertEquals(original, event.getPlan());
        assertEquals(List.of(1, 2, 3), List.copyOf(event.getResponses().keySet()));
    }

    @Test
    void failedEditKeepsExistingResponses() {
        Event event = manager.restoreEvent(1, draft("Old", List.of(1, 2)), EventStatus.DRAFT,
                responsesFor(List.of(1, 2), Response.ACCEPTED), null, null);

        assertThrows(IllegalArgumentException.class, () -> manager.editDraft(1, draft("New", List.of(1, 98))));

        for (Response response : event.getResponses().values()) assertEquals(Response.ACCEPTED, response);
    }

    @Test
    void editDraftNullIsRejectedAndChangesNothing() {
        EventDraft original = draft("Old", List.of(1, 2));
        Event event = manager.createDraft(original);
        assertThrows(IllegalArgumentException.class, () -> manager.editDraft(event.getID(), null));
        assertEquals(original, event.getPlan());
    }

    @Test
    void editDraftOnNonDraftEventIsRejectedAndChangesNothing() {
        EventDraft original = draft("Old", List.of(1, 2));
        Map<Integer, Response> pending = responsesFor(List.of(1, 2), Response.PENDING);
        Event scheduled = manager.restoreEvent(1, original, EventStatus.SCHEDULED, pending, room, slotOn(START));
        Event cancelled = manager.restoreEvent(2, original, EventStatus.CANCELLED, pending, null, null);

        assertThrows(IllegalArgumentException.class, () -> manager.editDraft(scheduled.getID(), draft("New", List.of(3, 4))));
        assertThrows(IllegalArgumentException.class, () -> manager.editDraft(cancelled.getID(), draft("New", List.of(3, 4))));

        assertEquals(original, scheduled.getPlan());
        assertEquals(original, cancelled.getPlan());
        assertEquals(EventStatus.SCHEDULED, scheduled.getStatus());
        assertEquals(EventStatus.CANCELLED, cancelled.getStatus());
    }

    @Test
    void editDraftDoesNotAffectOtherEvents() {
        EventDraft other = draft("Other", List.of(5, 6));
        manager.createDraft(draft("First", List.of(1, 2)));
        Event second = manager.createDraft(other);

        manager.editDraft(1, draft("First edited", List.of(1, 2, 3)));

        assertEquals(other, second.getPlan());
    }

    // ---------------------------------------------------------------------- lookup

    @Test
    void getEventFindsExistingAndNotMissing() {
        Event created = manager.createDraft(draft("A", List.of(1, 2)));
        assertSame(created, manager.getEvent(created.getID()).orElseThrow());
        assertEquals(Optional.empty(), manager.getEvent(99));
        assertEquals(Optional.empty(), manager.getEvent(0));
    }

    @Test
    void newManagerHasNoEvents() {
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void getAllIsOrderedById() {
        manager.createDraft(draft("A", List.of(1, 2)));
        manager.createDraft(draft("B", List.of(1, 2)));
        manager.createDraft(draft("C", List.of(1, 2)));
        List<Integer> ids = manager.getAll().stream().map(Event::getID).toList();
        assertEquals(List.of(1, 2, 3), ids);
    }

    @Test
    void getAllCannotBeModified() {
        manager.createDraft(draft("A", List.of(1, 2)));
        List<Event> all = manager.getAll();
        assertThrows(UnsupportedOperationException.class, () -> all.clear());
        assertEquals(1, manager.getAll().size());
    }

    @Test
    void getResponsesCannotBeModified() {
        Event event = manager.createDraft(draft("A", List.of(1, 2)));
        assertThrows(UnsupportedOperationException.class, () -> event.getResponses().put(1, Response.ACCEPTED));
        assertEquals(Response.PENDING, event.getResponses().get(1));
    }

    // ----------------------------------------------------------------- restoreEvent

    @Test
    void restoreKeepsIdPlanStatusAndResponses() {
        EventDraft plan = draft("Study", List.of(1, 2));
        Map<Integer, Response> answers = new HashMap<>();
        answers.put(1, Response.ACCEPTED);
        answers.put(2, Response.DECLINED);

        Event event = manager.restoreEvent(7, plan, EventStatus.DRAFT, answers, null, null);

        assertEquals(7, event.getID());
        assertEquals(plan, event.getPlan());
        assertEquals(EventStatus.DRAFT, event.getStatus());
        assertEquals(Response.ACCEPTED, event.getResponses().get(1));
        assertEquals(Response.DECLINED, event.getResponses().get(2));
        assertTrue(event.getRoom().isEmpty());
        assertSame(event, manager.getEvent(7).orElseThrow());
    }

    @Test
    void restoreScheduledKeepsRoomAndTime() {
        TimeInterval slot = slotOn(START.plusDays(1));
        Event event = manager.restoreEvent(1, draft("Study", List.of(1, 2)), EventStatus.SCHEDULED,
                responsesFor(List.of(1, 2), Response.PENDING), room, slot);

        assertEquals(EventStatus.SCHEDULED, event.getStatus());
        assertEquals(room, event.getRoom().orElseThrow());
        assertEquals(slot, event.getScheduled().orElseThrow());
    }

    @Test
    void restoreCancelledAcceptsEitherWithOrWithoutTheOldRoom() {
        // Open question for the TA: does a cancelled event keep its old slot? We accept both
        EventDraft plan = draft("Study", List.of(1, 2));
        Map<Integer, Response> pending = responsesFor(List.of(1, 2), Response.PENDING);
        manager.restoreEvent(1, plan, EventStatus.CANCELLED, pending, null, null);
        manager.restoreEvent(2, plan, EventStatus.CANCELLED, pending, room, slotOn(START));
        assertEquals(2, manager.getAll().size());
    }

    @Test
    void restoreAcceptsScheduledTimeOnBothEdgesOfTheWindow() {
        EventDraft plan = draft("Study", List.of(1, 2));
        Map<Integer, Response> pending = responsesFor(List.of(1, 2), Response.PENDING);
        manager.restoreEvent(1, plan, EventStatus.SCHEDULED, pending, room, slotOn(START));
        manager.restoreEvent(2, plan, EventStatus.SCHEDULED, pending, room, slotOn(START.plusDays(2)));
        assertEquals(2, manager.getAll().size());
    }

    @Test
    void restoreKeepsInviteeOrderForResponses() {
        // The source map is a HashMap with no order, the event must follow the plan's invitee order
        Event event = manager.restoreEvent(1, draft("Study", List.of(3, 1, 2)), EventStatus.DRAFT,
                responsesFor(List.of(3, 1, 2), Response.PENDING), null, null);
        assertEquals(List.of(3, 1, 2), List.copyOf(event.getResponses().keySet()));
    }

    @Test
    void restoreCopiesTheResponsesMap() {
        Map<Integer, Response> answers = responsesFor(List.of(1, 2), Response.ACCEPTED);
        Event event = manager.restoreEvent(1, draft("Study", List.of(1, 2)), EventStatus.DRAFT, answers, null, null);

        answers.put(1, Response.DECLINED);

        assertEquals(Response.ACCEPTED, event.getResponses().get(1));
    }

    @Test
    void restoreMovesNextIdPastTheRestoredId() {
        EventDraft plan = draft("Study", List.of(1, 2));
        Map<Integer, Response> pending = responsesFor(List.of(1, 2), Response.PENDING);

        manager.restoreEvent(7, plan, EventStatus.DRAFT, pending, null, null);
        assertEquals(8, manager.createDraft(plan).getID());

        // Restoring a LOWER unused ID must not move the counter backwards
        manager.restoreEvent(3, plan, EventStatus.DRAFT, pending, null, null);
        assertEquals(9, manager.createDraft(plan).getID());
    }

    @Test
    void restoreIdBoundaries() {
        EventDraft plan = draft("Study", List.of(1, 2));
        Map<Integer, Response> pending = responsesFor(List.of(1, 2), Response.PENDING);

        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(0, plan, EventStatus.DRAFT, pending, null, null));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(-1, plan, EventStatus.DRAFT, pending, null, null));
        assertTrue(manager.getAll().isEmpty());

        assertEquals(1, manager.restoreEvent(1, plan, EventStatus.DRAFT, pending, null, null).getID());
    }

    @Test
    void restoreDuplicateIdIsRejectedAndKeepsTheOriginal() {
        EventDraft original = draft("Original", List.of(1, 2));
        Event existing = manager.createDraft(original);

        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(existing.getID(), draft("Other", List.of(3, 4)),
                EventStatus.DRAFT, responsesFor(List.of(3, 4), Response.PENDING), null, null));

        assertEquals(1, manager.getAll().size());
        assertEquals(original, manager.getEvent(1).orElseThrow().getPlan());
    }

    @Test
    void restoreNullArgumentsAreRejected() {
        EventDraft plan = draft("Study", List.of(1, 2));
        Map<Integer, Response> pending = responsesFor(List.of(1, 2), Response.PENDING);

        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, null, EventStatus.DRAFT, pending, null, null));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, null, pending, null, null));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.DRAFT, null, null, null));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void restoreUnknownInviteeIsRejected() {
        EventDraft plan = draft("Study", List.of(1, 99));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.DRAFT,
                responsesFor(List.of(1, 99), Response.PENDING), null, null));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void restoreResponsesMissingAnInviteeIsRejected() {
        EventDraft plan = draft("Study", List.of(1, 2));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.DRAFT,
                responsesFor(List.of(1), Response.PENDING), null, null));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void restoreResponsesForANonInviteeIsRejected() {
        EventDraft plan = draft("Study", List.of(1, 2));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.DRAFT,
                responsesFor(List.of(1, 2, 3), Response.PENDING), null, null));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void restoreNullResponseValueIsRejected() {
        EventDraft plan = draft("Study", List.of(1, 2));
        Map<Integer, Response> answers = new HashMap<>();
        answers.put(1, Response.PENDING);
        answers.put(2, null);
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.DRAFT, answers, null, null));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void restoreScheduledWithoutRoomAndTimeIsRejected() {
        EventDraft plan = draft("Study", List.of(1, 2));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.SCHEDULED,
                responsesFor(List.of(1, 2), Response.PENDING), null, null));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void restoreDraftWithARoomAndTimeIsRejected() {
        EventDraft plan = draft("Study", List.of(1, 2));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.DRAFT,
                responsesFor(List.of(1, 2), Response.PENDING), room, slotOn(START)));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void restoreRoomWithoutTimeOrTimeWithoutRoomIsRejected() {
        EventDraft plan = draft("Study", List.of(1, 2));
        Map<Integer, Response> pending = responsesFor(List.of(1, 2), Response.PENDING);
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.CANCELLED, pending, room, null));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.CANCELLED, pending, null, slotOn(START)));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void restoreScheduledTimeWithTheWrongDurationIsRejected() {
        EventDraft plan = draft("Study", List.of(1, 2));   // 90 minutes
        TimeInterval sixtyMinutes = new TimeInterval(START, LocalTime.of(10, 0), LocalTime.of(11, 0));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.SCHEDULED,
                responsesFor(List.of(1, 2), Response.PENDING), room, sixtyMinutes));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void restoreScheduledDateOutsideTheWindowIsRejected() {
        EventDraft plan = draft("Study", List.of(1, 2));   // window START to START+2
        Map<Integer, Response> pending = responsesFor(List.of(1, 2), Response.PENDING);
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.SCHEDULED,
                pending, room, slotOn(START.minusDays(1))));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(1, plan, EventStatus.SCHEDULED,
                pending, room, slotOn(START.plusDays(3))));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void failedRestoreDoesNotConsumeOrMoveTheIdCounter() {
        EventDraft badPlan = draft("Study", List.of(1, 99));
        assertThrows(IllegalArgumentException.class, () -> manager.restoreEvent(50, badPlan, EventStatus.DRAFT,
                responsesFor(List.of(1, 99), Response.PENDING), null, null));

        assertEquals(1, manager.createDraft(draft("Next", List.of(1, 2))).getID());
    }
}