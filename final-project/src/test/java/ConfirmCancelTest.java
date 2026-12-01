import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.team9.event.*;
import com.team9.room.*;
import com.team9.time.*;
import com.team9.undo.*;

/**
 * Tests FR-05 (confirm with revalidation, cancel), the CommitmentChecker used by FR-06,
 * NFR-02 (a rejected confirm/cancel changes nothing) and the FR-08 undo/redo of confirm and cancel.
 * Students 1 to 25 exist. Availability is faked with a set of students who are free all day,
 * so these tests don't depend on AvailabilityManager.
 * ConfirmCancelTest
 */
public class ConfirmCancelTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);
    private EventManager manager;
    private RoomCatalogue rooms;
    private Room lab;      // 10 seats, whiteboard
    private Room small;    // 3 seats, whiteboard
    private Room plain;    // 10 seats, no features
    private Set<Integer> busy;                                   // students with no availability
    private BiPredicate<Integer, TimeInterval> available;

    @BeforeEach
    void setup() {
        manager = new EventManager(id -> id >= 1 && id <= 25);
        rooms = new RoomCatalogue();
        lab = rooms.addRoom(1, "Lab", 10, Set.of(RoomFeature.WHITEBOARD));
        small = rooms.addRoom(2, "Closet", 3, Set.of(RoomFeature.WHITEBOARD));
        plain = rooms.addRoom(3, "Plain", 10, Set.of());
        busy = new HashSet<>();
        available = (studentId, slot) -> !busy.contains(studentId);
    }

    // event on DAY only, whiteboard required 
    private Event draft(List<Integer> invitees, int minAttendance) {
        return manager.createDraft(new EventDraft("Meeting", invitees, DAY, DAY, 60,
                Set.of(RoomFeature.WHITEBOARD), minAttendance));
    }

    private static TimeInterval at(int startHour, int endHour) {
        return new TimeInterval(DAY, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }

    // Everything about an event that confirm/cancel could change, for "nothing changed" checks
    private static EventSnapshot state(EventManager m, int id) {
        return m.snapshot(id);
    }

    // ------------------------------------------------------------------ confirm: success

    @Test
    void confirmValidChoiceSchedulesAndReservesRoom() {
        Event e = draft(List.of(1, 2, 3), 2);
        manager.confirm(e.getID(), lab, at(13, 14), available);
        assertEquals(EventStatus.SCHEDULED, e.getStatus());
        assertEquals(lab, e.getRoom().orElseThrow());
        assertEquals(at(13, 14), e.getScheduled().orElseThrow());
    }

    @Test
    void confirmDoesNotAcceptAnyone() {
        Event e = draft(List.of(1, 2, 3), 2);
        manager.confirm(e.getID(), lab, at(13, 14), available);
        assertTrue(e.getResponses().values().stream().allMatch(r -> r == Response.PENDING));
    }

    @Test
    void sixInviteesFiveEligibleMinimumFourIsConfirmed() {
        busy.add(6);
        Event e = draft(List.of(1, 2, 3, 4, 5, 6), 4);
        manager.confirm(e.getID(), lab, at(13, 14), available);
        assertEquals(EventStatus.SCHEDULED, e.getStatus());
    }

    @Test
    void adjacentBookingInSameRoomIsAllowed() {
        Event first = draft(List.of(1, 2), 2);
        Event second = draft(List.of(3, 4), 2);
        manager.confirm(first.getID(), lab, at(13, 14), available);
        manager.confirm(second.getID(), lab, at(14, 15), available);
        assertEquals(EventStatus.SCHEDULED, second.getStatus());
    }

    // ------------------------------------------------------------------ confirm: stale / invalid choices change nothing

    @Test
    void overlappingBookingInSameRoomIsRejectedAndNothingChanges() {
        Event first = draft(List.of(1, 2), 2);
        Event second = draft(List.of(3, 4), 2);
        manager.confirm(first.getID(), lab, at(13, 14), available);
        EventSnapshot before = state(manager, second.getID());
        TimeInterval overlap = new TimeInterval(DAY, LocalTime.of(13, 30), LocalTime.of(14, 30));
        assertThrows(IllegalStateException.class, () -> manager.confirm(second.getID(), lab, overlap, available));
        assertEquals(before, state(manager, second.getID()));
    }

    @Test
    void sameTimeInDifferentRoomIsAllowed() {
        rooms.addRoom(4, "Lab 2", 10, Set.of(RoomFeature.WHITEBOARD));
        Event first = draft(List.of(1, 2), 2);
        Event second = draft(List.of(3, 4), 2);
        manager.confirm(first.getID(), lab, at(13, 14), available);
        manager.confirm(second.getID(), rooms.getRoom(4).orElseThrow(), at(13, 14), available);
        assertEquals(EventStatus.SCHEDULED, second.getStatus());
    }

    @Test
    void cancelledEventDoesNotBlockTheRoom() {
        Event first = draft(List.of(1, 2), 2);
        Event second = draft(List.of(3, 4), 2);
        manager.confirm(first.getID(), lab, at(13, 14), available);
        manager.cancel(first.getID());
        manager.confirm(second.getID(), lab, at(13, 14), available);
        assertEquals(EventStatus.SCHEDULED, second.getStatus());
    }

    @Test
    void staleAfterAvailabilityChangeIsRejectedAndNothingChanges() {
        Event e = draft(List.of(1, 2, 3), 3);
        busy.add(2);   // student 2 became unavailable after the suggestion was shown
        EventSnapshot before = state(manager, e.getID());
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> manager.confirm(e.getID(), lab, at(13, 14), available));
        assertTrue(ex.getMessage().contains("Only 2 of 3"));
        assertEquals(before, state(manager, e.getID()));
    }

    @Test
    void fiveEligibleMinimumSixIsRejected() {
        busy.add(6);
        Event e = draft(List.of(1, 2, 3, 4, 5, 6), 6);
        assertThrows(IllegalStateException.class, () -> manager.confirm(e.getID(), lab, at(13, 14), available));
        assertEquals(EventStatus.DRAFT, e.getStatus());
    }

    @Test
    void roomTooSmallIsRejectedEvenIfFewerAreEligible() {
        busy.add(4);   // only 3 eligible, room holds 3, but 4 are invited
        Event e = draft(List.of(1, 2, 3, 4), 2);
        assertThrows(IllegalStateException.class, () -> manager.confirm(e.getID(), small, at(13, 14), available));
        assertEquals(EventStatus.DRAFT, e.getStatus());
    }

    @Test
    void roomMissingFeatureIsRejected() {
        Event e = draft(List.of(1, 2), 2);
        assertThrows(IllegalStateException.class, () -> manager.confirm(e.getID(), plain, at(13, 14), available));
        assertEquals(EventStatus.DRAFT, e.getStatus());
    }

    @Test
    void wrongDurationIsRejected() {
        Event e = draft(List.of(1, 2), 2);
        assertThrows(IllegalStateException.class, () -> manager.confirm(e.getID(), lab, at(13, 15), available));
        assertEquals(EventStatus.DRAFT, e.getStatus());
    }

    @Test
    void dateOutsideWindowIsRejected() {
        Event e = draft(List.of(1, 2), 2);
        TimeInterval nextDay = new TimeInterval(DAY.plusDays(1), LocalTime.of(13, 0), LocalTime.of(14, 0));
        assertThrows(IllegalStateException.class, () -> manager.confirm(e.getID(), lab, nextDay, available));
        assertEquals(EventStatus.DRAFT, e.getStatus());
    }

    @Test
    void studentAcceptedElsewhereIsNotEligible() {
        // Student 1 ACCEPTED event 50 at 13:00-14:00 in another room
        manager.restoreEvent(50, new EventDraft("Other", List.of(1, 5), DAY, DAY, 60, Set.of(), 2),
                EventStatus.SCHEDULED, Map.of(1, Response.ACCEPTED, 5, Response.PENDING), plain, at(13, 14));
        Event e = draft(List.of(1, 2), 2);
        assertThrows(IllegalStateException.class, () -> manager.confirm(e.getID(), lab, at(13, 14), available));
        // Adjacent time is fine
        manager.confirm(e.getID(), lab, at(14, 15), available);
        assertEquals(EventStatus.SCHEDULED, e.getStatus());
    }

    @Test
    void confirmAlreadyScheduledIsRejected() {
        Event e = draft(List.of(1, 2), 2);
        manager.confirm(e.getID(), lab, at(13, 14), available);
        assertThrows(IllegalStateException.class, () -> manager.confirm(e.getID(), lab, at(15, 16), available));
        assertEquals(at(13, 14), e.getScheduled().orElseThrow());
    }

    @Test
    void cancelledEventCannotBeScheduledAgain() {
        Event e = draft(List.of(1, 2), 2);
        manager.cancel(e.getID());
        assertThrows(IllegalStateException.class, () -> manager.confirm(e.getID(), lab, at(13, 14), available));
        assertEquals(EventStatus.CANCELLED, e.getStatus());
    }

    @Test
    void confirmUnknownEventOrNullIsIllegalArgument() {
        Event e = draft(List.of(1, 2), 2);
        assertThrows(IllegalArgumentException.class, () -> manager.confirm(999, lab, at(13, 14), available));
        assertThrows(IllegalArgumentException.class, () -> manager.confirm(e.getID(), null, at(13, 14), available));
        assertThrows(IllegalArgumentException.class, () -> manager.confirm(e.getID(), lab, null, available));
    }

    // ------------------------------------------------------------------ cancel

    @Test
    void cancelKeepsRecordRoomTimeAndResponses() {
        manager.restoreEvent(7, new EventDraft("Club", List.of(1, 2), DAY, DAY, 60, Set.of(), 2),
                EventStatus.SCHEDULED, Map.of(1, Response.ACCEPTED, 2, Response.DECLINED), lab, at(13, 14));
        Event e = manager.cancel(7);
        assertEquals(EventStatus.CANCELLED, e.getStatus());
        assertEquals(Response.ACCEPTED, e.getResponses().get(1));
        assertEquals(Response.DECLINED, e.getResponses().get(2));
        assertEquals(lab, e.getRoom().orElseThrow());
        assertSame(e, manager.getEvent(7).orElseThrow());
    }

    @Test
    void cancelFreesAcceptedCommitments() {
        manager.restoreEvent(7, new EventDraft("Club", List.of(1, 2), DAY, DAY, 60, Set.of(), 2),
                EventStatus.SCHEDULED, Map.of(1, Response.ACCEPTED, 2, Response.PENDING), lab, at(13, 14));
        assertEquals(1, manager.acceptedEventsDuring(1, at(13, 14)).size());
        manager.cancel(7);
        assertTrue(manager.acceptedEventsDuring(1, at(13, 14)).isEmpty());
    }

    @Test
    void cancelTwiceIsRejected() {
        Event e = draft(List.of(1, 2), 2);
        manager.cancel(e.getID());
        assertThrows(IllegalStateException.class, () -> manager.cancel(e.getID()));
    }

    @Test
    void cancelUnknownEventIsIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> manager.cancel(999));
    }

    // ------------------------------------------------------------------ CommitmentChecker

    @Test
    void acceptedEventsDuringIgnoresPendingDeclinedAndTouching() {
        manager.restoreEvent(8, new EventDraft("A", List.of(1, 2, 3), DAY, DAY, 60, Set.of(), 2),
                EventStatus.SCHEDULED, Map.of(1, Response.ACCEPTED, 2, Response.PENDING, 3, Response.DECLINED),
                lab, at(13, 14));
        assertEquals(List.of(manager.getEvent(8).orElseThrow()), manager.acceptedEventsDuring(1, at(13, 14)));
        assertTrue(manager.acceptedEventsDuring(2, at(13, 14)).isEmpty());
        assertTrue(manager.acceptedEventsDuring(3, at(13, 14)).isEmpty());
        assertTrue(manager.acceptedEventsDuring(1, at(14, 15)).isEmpty());
    }

    // ------------------------------------------------------------------ undo/redo (FR-08)

    @Test
    void undoConfirmGoesBackToDraftAndFreesRoom() {
        Event e = draft(List.of(1, 2), 2);
        EventSnapshot before = state(manager, e.getID());
        Command confirm = new ConfirmEventCommand(() -> manager, e.getID(), lab, at(13, 14), available);
        confirm.execute();
        confirm.undo();
        assertEquals(before, state(manager, e.getID()));
        assertEquals(EventStatus.DRAFT, e.getStatus());
        assertTrue(e.getRoom().isEmpty());
        // The room is free again for another event
        Event other = draft(List.of(3, 4), 2);
        manager.confirm(other.getID(), lab, at(13, 14), available);
    }

    @Test
    void redoAfterUndoConfirmSchedulesAgain() {
        Event e = draft(List.of(1, 2), 2);
        Command confirm = new ConfirmEventCommand(() -> manager, e.getID(), lab, at(13, 14), available);
        confirm.execute();
        confirm.undo();
        confirm.execute();
        assertEquals(EventStatus.SCHEDULED, e.getStatus());
        assertEquals(lab, e.getRoom().orElseThrow());
    }

    @Test
    void failedConfirmCommandThrowsAndChangesNothing() {
        Event e = draft(List.of(1, 2), 2);
        EventSnapshot before = state(manager, e.getID());
        Command confirm = new ConfirmEventCommand(() -> manager, e.getID(), plain, at(13, 14), available);
        assertThrows(IllegalStateException.class, confirm::execute);
        assertEquals(before, state(manager, e.getID()));
        assertThrows(IllegalStateException.class, confirm::undo);
    }

    @Test
    void undoCancelRestoresScheduledEventWithResponses() {
        Map<Integer, Response> responses = new HashMap<>(Map.of(1, Response.ACCEPTED, 2, Response.DECLINED));
        manager.restoreEvent(9, new EventDraft("Club", List.of(1, 2), DAY, DAY, 60, Set.of(), 2),
                EventStatus.SCHEDULED, responses, lab, at(13, 14));
        EventSnapshot before = state(manager, 9);
        Command cancel = new CancelEventCommand(() -> manager, 9);
        cancel.execute();
        assertEquals(EventStatus.CANCELLED, manager.getEvent(9).orElseThrow().getStatus());
        cancel.undo();
        assertEquals(before, state(manager, 9));
        assertEquals(1, manager.acceptedEventsDuring(1, at(13, 14)).size());
    }
}
