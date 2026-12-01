import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.team9.event.EligibilityRules;
import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventManager;
import com.team9.event.EventStatus;
import com.team9.event.Response;
import com.team9.room.Room;
import com.team9.room.RoomCatalogue;
import com.team9.time.StudentAvailability;
import com.team9.time.TimeInterval;

/**
 * Unit tests for EligibilityRules.
 * Students 1 and 2 exist. Event 999 is used as "no event to ignore".
 * EligibilityRulesTest
 */
public class EligibilityRulesTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 9);
    private static final int NONE = 999;
    private EventManager manager;
    private Room room;

    @BeforeEach
    void setup() {
        manager = new EventManager(id -> true);
        room = new RoomCatalogue().addRoom(1, "Lab", 10, Set.of());
    }

    private static TimeInterval slot(String start, String end) {
        return new TimeInterval(DAY, LocalTime.parse(start), LocalTime.parse(end));
    }

    private static Map<Integer, Response> answers(Response one, Response two) {
        Map<Integer, Response> map = new LinkedHashMap<>();
        map.put(1, one);
        map.put(2, two);
        return map;
    }

    private static EventDraft planFor(int id, TimeInterval s) {
        return new EventDraft("Event " + id, List.of(1, 2), DAY, DAY, s.durationMinutes(), Set.of(), 2);
    }

    /** A SCHEDULED event for students 1 and 2 */
    private Event scheduled(int id, String start, String end, Response one, Response two) {
        TimeInterval s = slot(start, end);
        return manager.restoreEvent(id, planFor(id, s), EventStatus.SCHEDULED, answers(one, two), room, s);
    }

    private static StudentAvailability free(String start, String end) {
        return StudentAvailability.empty().plus(slot(start, end));
    }

    // ----------------------------overlappingAcceptedEvent--------------------------------

    @Test
    void anAcceptedOverlapIsFound() {
        Event existing = scheduled(1, "13:00", "14:00", Response.ACCEPTED, Response.PENDING);
        Optional<Event> clash = EligibilityRules.overlappingAcceptedEvent(1, slot("13:30", "14:30"), NONE, manager.getAll());
        assertSame(existing, clash.orElseThrow());
    }

    @Test
    void anOverlapInsideAnotherEventIsFound() {
        scheduled(1, "13:00", "15:00", Response.ACCEPTED, Response.PENDING);
        assertTrue(EligibilityRules.overlappingAcceptedEvent(1, slot("13:30", "14:00"), NONE, manager.getAll()).isPresent());
    }

    @Test
    void adjacentEventsDoNotOverlap() {
        // Half-open intervals: ending at 14:00 does not clash with starting at 14:00
        scheduled(1, "13:00", "14:00", Response.ACCEPTED, Response.PENDING);
        assertTrue(EligibilityRules.overlappingAcceptedEvent(1, slot("14:00", "15:00"), NONE, manager.getAll()).isEmpty());
        assertTrue(EligibilityRules.overlappingAcceptedEvent(1, slot("12:00", "13:00"), NONE, manager.getAll()).isEmpty());
    }

    @Test
    void aDifferentDateDoesNotOverlap() {
        scheduled(1, "13:00", "14:00", Response.ACCEPTED, Response.PENDING);
        TimeInterval nextDay = new TimeInterval(DAY.plusDays(1), LocalTime.of(13, 0), LocalTime.of(14, 0));
        assertTrue(EligibilityRules.overlappingAcceptedEvent(1, nextDay, NONE, manager.getAll()).isEmpty());
    }

    @Test
    void onlyAcceptedResponsesReserveTime() {
        scheduled(1, "13:00", "14:00", Response.PENDING, Response.DECLINED);
        assertTrue(EligibilityRules.overlappingAcceptedEvent(1, slot("13:00", "14:00"), NONE, manager.getAll()).isEmpty());
        assertTrue(EligibilityRules.overlappingAcceptedEvent(2, slot("13:00", "14:00"), NONE, manager.getAll()).isEmpty());
    }

    @Test
    void anotherStudentsAcceptanceDoesNotCount() {
        scheduled(1, "13:00", "14:00", Response.PENDING, Response.ACCEPTED);
        assertTrue(EligibilityRules.overlappingAcceptedEvent(1, slot("13:00", "14:00"), NONE, manager.getAll()).isEmpty());
    }

    @Test
    void cancelledEventsNoLongerReserveTime() {
        TimeInterval s = slot("13:00", "14:00");
        manager.restoreEvent(1, planFor(1, s), EventStatus.CANCELLED, answers(Response.ACCEPTED, Response.PENDING), room, s);
        assertTrue(EligibilityRules.overlappingAcceptedEvent(1, s, NONE, manager.getAll()).isEmpty());
    }

    @Test
    void theIgnoredEventIsSkipped() {
        // Replanning or accepting an event must not clash with that event's own acceptance
        scheduled(1, "13:00", "14:00", Response.ACCEPTED, Response.PENDING);
        assertTrue(EligibilityRules.overlappingAcceptedEvent(1, slot("13:00", "14:00"), 1, manager.getAll()).isEmpty());
    }

    // -------------------------------ineligibleReason----------------------------------

    @Test
    void aStudentWhoIsAvailableAndFreeIsEligible() {
        assertTrue(EligibilityRules.ineligibleReason(1, slot("13:00", "14:00"), free("12:00", "15:00"), NONE, manager.getAll()).isEmpty());
    }

    @Test
    void availabilityExactlyEqualToTheSlotIsEligible() {
        assertTrue(EligibilityRules.ineligibleReason(1, slot("13:00", "14:00"), free("13:00", "14:00"), NONE, manager.getAll()).isEmpty());
    }

    @Test
    void partialAvailabilityIsNotEnough() {
        Optional<String> reason = EligibilityRules.ineligibleReason(1, slot("13:00", "14:00"), free("13:00", "13:30"), NONE, manager.getAll());
        assertTrue(reason.orElseThrow().contains("not available"));
    }

    @Test
    void missingAvailabilityMeansUnavailable() {
        Optional<String> reason = EligibilityRules.ineligibleReason(1, slot("13:00", "14:00"), StudentAvailability.empty(), NONE, manager.getAll());
        assertTrue(reason.orElseThrow().contains("not available"));
    }

    @Test
    void availabilityOnAnotherDayIsNotEnough() {
        StudentAvailability otherDay = StudentAvailability.empty()
                .plus(new TimeInterval(DAY.plusDays(1), LocalTime.of(12, 0), LocalTime.of(15, 0)));
        assertTrue(EligibilityRules.ineligibleReason(1, slot("13:00", "14:00"), otherDay, NONE, manager.getAll()).isPresent());
    }

    @Test
    void anAcceptedClashMakesAStudentIneligibleAndNamesTheEvent() {
        scheduled(1, "13:00", "14:00", Response.ACCEPTED, Response.PENDING);
        Optional<String> reason = EligibilityRules.ineligibleReason(1, slot("13:30", "14:30"), free("12:00", "16:00"), NONE, manager.getAll());
        assertTrue(reason.orElseThrow().contains("event 1"));
    }

    @Test
    void adjacentAcceptedEventsDoNotMakeAStudentIneligible() {
        scheduled(1, "13:00", "14:00", Response.ACCEPTED, Response.PENDING);
        assertTrue(EligibilityRules.ineligibleReason(1, slot("14:00", "15:00"), free("12:00", "16:00"), NONE, manager.getAll()).isEmpty());
    }

    // --------------------------acceptedEventsNotCoveredBy-----------------------------

    @Test
    void anEditThatUncoversAnAcceptedEventIsDetected() {
        Event accepted = scheduled(1, "13:00", "14:00", Response.ACCEPTED, Response.PENDING);
        List<Event> broken = EligibilityRules.acceptedEventsNotCoveredBy(1, free("13:00", "13:30"), manager.getAll());
        assertEquals(List.of(accepted), broken);
    }

    @Test
    void anEditThatStillCoversTheAcceptedEventIsSafe() {
        scheduled(1, "13:00", "14:00", Response.ACCEPTED, Response.PENDING);
        assertTrue(EligibilityRules.acceptedEventsNotCoveredBy(1, free("12:00", "15:00"), manager.getAll()).isEmpty());
    }

    @Test
    void everyBrokenEventIsReported() {
        scheduled(1, "13:00", "14:00", Response.ACCEPTED, Response.PENDING);
        scheduled(2, "15:00", "16:00", Response.ACCEPTED, Response.PENDING);
        assertEquals(2, EligibilityRules.acceptedEventsNotCoveredBy(1, StudentAvailability.empty(), manager.getAll()).size());
    }

    @Test
    void eventsThatAreNotAcceptedByThisStudentAreNotAffected() {
        scheduled(1, "13:00", "14:00", Response.PENDING, Response.ACCEPTED);   // student 1 only pending
        scheduled(2, "15:00", "16:00", Response.DECLINED, Response.ACCEPTED);  // student 1 declined
        TimeInterval s = slot("17:00", "18:00");
        manager.restoreEvent(3, planFor(3, s), EventStatus.CANCELLED, answers(Response.ACCEPTED, Response.PENDING), room, s);   // cancelled
        assertTrue(EligibilityRules.acceptedEventsNotCoveredBy(1, StudentAvailability.empty(), manager.getAll()).isEmpty());
    }
}