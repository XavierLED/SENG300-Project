import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.team9.app.AttendanceService;
import com.team9.app.AttendanceSummary;
import com.team9.app.AttendanceSummary.Eligibility;
import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventManager;
import com.team9.event.EventStatus;
import com.team9.event.Response;
import com.team9.room.Room;
import com.team9.room.RoomCatalogue;
import com.team9.time.AvailabilityManager;
import com.team9.time.TimeInterval;

/**
 * Integration tests for AttendanceService: recording responses, the availability and clash rules,
 * guarding availability edits, and reporting responses separately from eligibility.
 * Students 1 to 25 exist. Events are scheduled through restoreEvent, so these tests do not depend on how
 * scheduling is implemented. Event students are 1, 2 and 3 unless stated.
 * AttendanceServiceTest
 */
public class AttendanceServiceTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 9);
    private EventManager events;
    private AvailabilityManager availability;
    private AttendanceService service;
    private Room room;

    @BeforeEach
    void setup() {
        IntPredicate exists = id -> id >= 1 && id <= 25;
        events = new EventManager(exists);
        availability = new AvailabilityManager(exists);
        service = new AttendanceService(events, availability);
        room = new RoomCatalogue().addRoom(1, "Lab", 10, Set.of());
    }

    private static TimeInterval slot(String start, String end) {
        return new TimeInterval(DAY, LocalTime.parse(start), LocalTime.parse(end));
    }

    private static EventDraft planFor(String title, TimeInterval s) {
        return new EventDraft(title, List.of(1, 2, 3), DAY, DAY, s.durationMinutes(), Set.of(), 2);
    }

    private static Map<Integer, Response> answers(Response one, Response two, Response three) {
        Map<Integer, Response> map = new LinkedHashMap<>();
        map.put(1, one);
        map.put(2, two);
        map.put(3, three);
        return map;
    }

    private static Map<Integer, Response> allPending() {
        return answers(Response.PENDING, Response.PENDING, Response.PENDING);
    }

    /** A SCHEDULED event for students 1, 2 and 3, everyone PENDING */
    private Event scheduled(int id, String start, String end) {
        TimeInterval s = slot(start, end);
        return events.restoreEvent(id, planFor("Event " + id, s), EventStatus.SCHEDULED, allPending(), room, s);
    }

    private void free(int studentId, String start, String end) {
        availability.addInterval(studentId, slot(start, end));
    }

    private static void assertRejected(Runnable action) {
        assertThrows(IllegalArgumentException.class, action::run);
    }

    // -------------------------------accepting----------------------------------

    @Test
    void acceptingWhenAvailableAndFreeSucceeds() {
        Event event = scheduled(1, "13:00", "14:00");
        free(1, "12:00", "15:00");

        assertTrue(service.recordResponse(1, 1, Response.ACCEPTED));

        assertEquals(Response.ACCEPTED, event.getResponses().get(1));
    }

    @Test
    void acceptingWithoutFullAvailabilityIsRejectedAndChangesNothing() {
        Event event = scheduled(1, "13:00", "14:00");
        free(1, "13:00", "13:30");   // only half of the event

        assertRejected(() -> service.recordResponse(1, 1, Response.ACCEPTED));

        assertEquals(Response.PENDING, event.getResponses().get(1));
    }

    @Test
    void acceptingWithNoAvailabilityRecordedIsRejected() {
        Event event = scheduled(1, "13:00", "14:00");

        assertRejected(() -> service.recordResponse(1, 1, Response.ACCEPTED));

        assertEquals(Response.PENDING, event.getResponses().get(1));
    }

    @Test
    void acceptingAnOverlappingEventIsRejectedAndNamesTheClash() {
        scheduled(1, "13:00", "14:00");
        Event second = scheduled(2, "13:30", "14:30");
        free(1, "12:00", "16:00");
        service.recordResponse(1, 1, Response.ACCEPTED);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.recordResponse(2, 1, Response.ACCEPTED));

        assertTrue(error.getMessage().contains("event 1"));
        assertEquals(Response.PENDING, second.getResponses().get(1));
    }

    @Test
    void acceptingAdjacentEventsIsAllowed() {
        scheduled(1, "13:00", "14:00");
        scheduled(2, "14:00", "15:00");
        free(1, "12:00", "16:00");

        assertTrue(service.recordResponse(1, 1, Response.ACCEPTED));
        assertTrue(service.recordResponse(2, 1, Response.ACCEPTED));
    }

    @Test
    void differentStudentsMayAcceptOverlappingEvents() {
        scheduled(1, "13:00", "14:00");
        scheduled(2, "13:00", "14:00");
        free(1, "12:00", "16:00");
        free(2, "12:00", "16:00");

        assertTrue(service.recordResponse(1, 1, Response.ACCEPTED));
        assertTrue(service.recordResponse(2, 2, Response.ACCEPTED));
    }

    // ------------------------releasing a commitment----------------------------

    @Test
    void decliningReleasesTheCommitment() {
        scheduled(1, "13:00", "14:00");
        scheduled(2, "13:30", "14:30");
        free(1, "12:00", "16:00");
        service.recordResponse(1, 1, Response.ACCEPTED);

        service.recordResponse(1, 1, Response.DECLINED);

        assertTrue(service.recordResponse(2, 1, Response.ACCEPTED));
    }

    @Test
    void settingPendingReleasesTheCommitment() {
        scheduled(1, "13:00", "14:00");
        scheduled(2, "13:30", "14:30");
        free(1, "12:00", "16:00");
        service.recordResponse(1, 1, Response.ACCEPTED);

        service.recordResponse(1, 1, Response.PENDING);

        assertTrue(service.recordResponse(2, 1, Response.ACCEPTED));
    }

    @Test
    void decliningNeedsNoAvailability() {
        Event event = scheduled(1, "13:00", "14:00");

        assertTrue(service.recordResponse(1, 1, Response.DECLINED));

        assertEquals(Response.DECLINED, event.getResponses().get(1));
    }

    @Test
    void settingTheSameResponseChangesNothingAndReturnsFalse() {
        scheduled(1, "13:00", "14:00");
        assertFalse(service.recordResponse(1, 1, Response.PENDING));
        free(1, "12:00", "15:00");
        service.recordResponse(1, 1, Response.ACCEPTED);
        assertFalse(service.recordResponse(1, 1, Response.ACCEPTED));
    }

    // -------------------------statuses and bad input----------------------------

    @Test
    void acceptingADraftIsRejectedButDecliningIsAllowed() {
        Event draft = events.createDraft(new EventDraft("Draft", List.of(1, 2), DAY, DAY.plusDays(1), 60, Set.of(), 2));

        assertRejected(() -> service.recordResponse(draft.getID(), 1, Response.ACCEPTED));
        assertEquals(Response.PENDING, draft.getResponses().get(1));

        assertTrue(service.recordResponse(draft.getID(), 1, Response.DECLINED));
        assertEquals(Response.DECLINED, draft.getResponses().get(1));
    }

    @Test
    void aCancelledEventRejectsEveryChange() {
        TimeInterval s = slot("13:00", "14:00");
        Event cancelled = events.restoreEvent(1, planFor("Cancelled", s), EventStatus.CANCELLED, allPending(), null, null);

        assertRejected(() -> service.recordResponse(1, 1, Response.DECLINED));
        assertRejected(() -> service.recordResponse(1, 1, Response.ACCEPTED));

        assertEquals(Response.PENDING, cancelled.getResponses().get(1));
    }

    @Test
    void unknownEventNonInviteeAndNullResponseAreRejected() {
        Event event = scheduled(1, "13:00", "14:00");
        free(4, "12:00", "15:00");

        assertRejected(() -> service.recordResponse(99, 1, Response.DECLINED));      // unknown event
        assertRejected(() -> service.recordResponse(1, 4, Response.ACCEPTED));       // student 4 exists but is not invited
        assertRejected(() -> service.recordResponse(1, 1, null));                    // no response

        assertEquals(allPending(), event.getResponses());
    }

    @Test
    void nobodyIsAcceptedAutomatically() {
        Event event = scheduled(1, "13:00", "14:00");
        for (int student = 1; student <= 3; student++) free(student, "12:00", "15:00");

        AttendanceSummary summary = service.summarize(1);

        assertEquals(3, summary.eligibleCount().getAsInt());   // everyone could attend
        assertEquals(0, summary.accepted());                   // but nobody has been accepted
        assertEquals(allPending(), event.getResponses());
    }

    // -----------------------guarding availability edits-------------------------

    @Test
    void removingAvailabilityThatBreaksAnAcceptedEventIsRejectedAndNamesTheEvent() {
        scheduled(1, "13:00", "14:00");
        free(1, "12:00", "15:00");
        service.recordResponse(1, 1, Response.ACCEPTED);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.removeAvailability(1, slot("13:30", "14:00")));

        assertTrue(error.getMessage().contains("event 1"));
        // Nothing changed
        assertTrue(availability.get(1).covers(slot("13:00", "14:00")));
        assertEquals(1, availability.get(1).intervals().size());
    }

    @Test
    void removingAvailabilityIsAllowedOnceTheResponseIsChanged() {
        scheduled(1, "13:00", "14:00");
        free(1, "12:00", "15:00");
        service.recordResponse(1, 1, Response.ACCEPTED);
        service.recordResponse(1, 1, Response.DECLINED);

        service.removeAvailability(1, slot("13:30", "14:00"));

        assertFalse(availability.get(1).covers(slot("13:00", "14:00")));
    }

    @Test
    void removingUnrelatedAvailabilityIsAllowed() {
        scheduled(1, "13:00", "14:00");
        free(1, "12:00", "16:00");
        service.recordResponse(1, 1, Response.ACCEPTED);

        service.removeAvailability(1, slot("15:00", "16:00"));

        assertTrue(availability.get(1).covers(slot("13:00", "14:00")));
        assertFalse(availability.get(1).covers(slot("15:00", "16:00")));
    }

    @Test
    void removingAvailabilityIsAllowedForACancelledEvent() {
        TimeInterval s = slot("13:00", "14:00");
        events.restoreEvent(1, planFor("Cancelled", s), EventStatus.CANCELLED,
                answers(Response.ACCEPTED, Response.PENDING, Response.PENDING), room, s);
        free(1, "12:00", "15:00");

        service.removeAvailability(1, slot("12:00", "15:00"));

        assertTrue(availability.get(1).isEmpty());
    }

    @Test
    void removingAvailabilityForAnUnknownStudentIsRejected() {
        assertRejected(() -> service.removeAvailability(99, slot("12:00", "13:00")));
    }

    @Test
    void addingAvailabilityNeverBreaksAnAcceptedEvent() {
        scheduled(1, "13:00", "14:00");
        free(1, "12:00", "15:00");
        service.recordResponse(1, 1, Response.ACCEPTED);

        service.addAvailability(1, slot("16:00", "17:00"));

        assertTrue(availability.get(1).covers(slot("13:00", "14:00")));
        assertTrue(availability.get(1).covers(slot("16:00", "17:00")));
    }

    // -------------------responses and eligibility, separately----------------------

    @Test
    void summaryReportsResponsesAndEligibilityAsSeparateFacts() {
        TimeInterval s = slot("13:00", "14:00");
        events.restoreEvent(1, planFor("Study", s), EventStatus.SCHEDULED,
                answers(Response.ACCEPTED, Response.PENDING, Response.DECLINED), room, s);
        free(1, "12:00", "15:00");   // accepted and available
        free(2, "12:00", "15:00");   // pending but available
                                     // student 3 declined and has no availability

        AttendanceSummary summary = service.summarize(1);

        assertEquals(1, summary.accepted());
        assertEquals(1, summary.pending());
        assertEquals(1, summary.declined());
        assertEquals(2, summary.eligibleCount().getAsInt());   // students 1 and 2, whatever they answered
        assertEquals(Eligibility.ELIGIBLE, summary.rows().get(0).eligibility());
        assertEquals(Eligibility.ELIGIBLE, summary.rows().get(1).eligibility());
        assertEquals(Eligibility.INELIGIBLE, summary.rows().get(2).eligibility());
        assertTrue(summary.rows().get(2).reason().contains("Not available"));
    }

    @Test
    void summaryMarksAClashWithAnotherAcceptedEventAsIneligible() {
        scheduled(1, "13:00", "14:00");
        scheduled(2, "13:30", "14:30");
        free(1, "12:00", "16:00");
        service.recordResponse(1, 1, Response.ACCEPTED);

        AttendanceSummary summary = service.summarize(2);

        assertEquals(Eligibility.INELIGIBLE, summary.rows().get(0).eligibility());
        assertTrue(summary.rows().get(0).reason().contains("event 1"));
    }

    @Test
    void summaryDoesNotCountAnAcceptedInviteeAsClashingWithTheirOwnEvent() {
        scheduled(1, "13:00", "14:00");
        free(1, "12:00", "15:00");
        service.recordResponse(1, 1, Response.ACCEPTED);

        assertEquals(Eligibility.ELIGIBLE, service.summarize(1).rows().get(0).eligibility());
    }

    @Test
    void summaryOfADraftHasNoEligibleCount() {
        Event draft = events.createDraft(new EventDraft("Draft", List.of(1, 2), DAY, DAY.plusDays(1), 60, Set.of(), 2));

        AttendanceSummary summary = service.summarize(draft.getID());

        assertTrue(summary.eligibleCount().isEmpty());
        assertEquals(2, summary.pending());
        assertEquals(Eligibility.NOT_EVALUATED, summary.rows().get(0).eligibility());
    }

    @Test
    void summaryOfAnUnknownEventIsRejected() {
        assertRejected(() -> service.summarize(99));
    }

    @Test
    void describeShowsResponsesAndEligibilityOnSeparateLines() {
        TimeInterval s = slot("13:00", "14:00");
        events.restoreEvent(1, planFor("Study", s), EventStatus.SCHEDULED,
                answers(Response.ACCEPTED, Response.PENDING, Response.DECLINED), room, s);
        free(1, "12:00", "15:00");
        free(2, "12:00", "15:00");

        String text = service.summarize(1).describe(id -> "Student" + id);

        assertTrue(text.contains("Responses: 1 accepted, 1 declined, 1 pending"));
        assertTrue(text.contains("Eligible to attend (available, no clashes): 2 of 3"));
        assertTrue(text.contains("Student3 - DECLINED | not eligible"));
    }
}