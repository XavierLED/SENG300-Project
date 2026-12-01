import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.team9.app.CampusPlanApp;
import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventManager;
import com.team9.event.EventStatus;
import com.team9.event.Response;
import com.team9.room.Room;
import com.team9.room.RoomCatalogue;
import com.team9.room.RoomFeature;
import com.team9.scheduling.SchedulingService;
import com.team9.scheduling.Suggestion;
import com.team9.scheduling.SuggestionResult;
import com.team9.storage.InMemoryDataStore;
import com.team9.storage.JsonFileDataStore;
import com.team9.storage.StorageException;
import com.team9.student.StudentManager;
import com.team9.time.AvailabilityManager;
import com.team9.time.TimeInterval;

/**
 * Tests for SchedulingService (FR-04): ranking, the top five, explanations, the rules that reject candidates,
 * the no-result counts, and the sample data scenarios. Students 1 to 25 exist.
 * SchedulingServiceTest
 */
public class SchedulingServiceTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 9);
    private EventManager events;
    private AvailabilityManager availability;
    private RoomCatalogue catalogue;
    private SchedulingService service;

    @BeforeEach
    void setup() {
        IntPredicate exists = id -> id >= 1 && id <= 25;
        events = new EventManager(exists);
        availability = new AvailabilityManager(exists);
        catalogue = new RoomCatalogue();
        service = new SchedulingService(events::getAll, catalogue::getAll, availability::get);
        StudentManager.getManager().reset();
    }

    @AfterEach
    void cleanup() {
        StudentManager.getManager().reset();
    }

    private static TimeInterval slot(String start, String end) {
        return new TimeInterval(DAY, LocalTime.parse(start), LocalTime.parse(end));
    }

    private void free(int studentId, String start, String end) {
        availability.addInterval(studentId, slot(start, end));
    }

    /** Everyone in 1..n is free all day */
    private void everyoneFreeAllDay(int n) {
        for (int id = 1; id <= n; id++) free(id, "08:00", "22:00");
    }

    private static List<Integer> invitees(int n) {
        return java.util.stream.IntStream.rangeClosed(1, n).boxed().toList();
    }

    private Event draft(int inviteeCount, int minutes, Set<RoomFeature> features, int minAttendance) {
        return events.createDraft(new EventDraft("Meeting", invitees(inviteeCount), DAY, DAY, minutes, features, minAttendance));
    }

    private static String times(SuggestionResult result) {
        return result.suggestions().stream().map(s -> s.room().getID() + "@" + s.slot().start()).toList().toString();
    }

    // -------------------------------valid candidates and explanations----------------------------------

    @Test
    void sixInviteesFiveEligibleMinimumFourGivesACandidateAndTheReasonForTheSixth() {
        catalogue.addRoom(1, "Lab", 6, Set.of());
        for (int id = 1; id <= 5; id++) free(id, "10:00", "12:00");
        free(6, "10:00", "11:00"); // only part of the two hours
        Event event = draft(6, 120, Set.of(), 4);

        SuggestionResult result = service.suggest(event);

        assertEquals(1, result.suggestions().size());
        Suggestion s = result.suggestions().get(0);
        assertEquals(slot("10:00", "12:00"), s.slot());
        assertEquals(List.of(1, 2, 3, 4, 5), s.eligible());
        assertEquals(Set.of(6), s.ineligibleReasons().keySet());
        assertTrue(s.ineligibleReasons().get(6).toLowerCase().contains("not available"));
    }

    @Test
    void theExplanationNamesWhoCanAndCannotAttend() {
        catalogue.addRoom(1, "Lab", 6, Set.of());
        for (int id = 1; id <= 3; id++) free(id, "10:00", "11:00");
        Event event = draft(4, 60, Set.of(), 3);

        String text = service.suggest(event).suggestions().get(0).describe(id -> "S" + id);

        assertTrue(text.contains("Lab"));
        assertTrue(text.contains("3 can attend: S1, S2, S3"));
        assertTrue(text.contains("Cannot attend: S4"));
    }

    // -------------------------------candidates that are rejected----------------------------------

    @Test
    void tooFewEligibleInviteesRejectsEveryCandidate() {
        catalogue.addRoom(1, "Lab", 6, Set.of());
        for (int id = 1; id <= 5; id++) free(id, "10:00", "12:00");
        Event event = draft(6, 60, Set.of(), 6); // needs everyone

        SuggestionResult result = service.suggest(event);

        assertTrue(result.isEmpty());
        assertEquals(0, result.validCount());
        assertTrue(result.report().attendanceRejections() > 0);
        assertEquals(0, result.report().roomRejections());
    }

    @Test
    void aRoomSmallerThanTheInviteeCountIsRejectedEvenWhenFewerPeopleAreEligible() {
        catalogue.addRoom(1, "Small", 5, Set.of());
        for (int id = 1; id <= 5; id++) free(id, "10:00", "12:00");
        Event event = draft(6, 60, Set.of(), 4); // five eligible and minimum four, but six are invited

        SuggestionResult result = service.suggest(event);

        assertTrue(result.isEmpty());
        assertTrue(result.report().roomRejectionsByRule().get("Room too small") > 0);
    }

    @Test
    void aRoomMissingARequiredFeatureIsRejected() {
        catalogue.addRoom(1, "Plain", 10, Set.of());
        catalogue.addRoom(2, "Board", 10, Set.of(RoomFeature.WHITEBOARD));
        everyoneFreeAllDay(3);
        Event event = draft(3, 60, Set.of(RoomFeature.WHITEBOARD), 2);

        SuggestionResult result = service.suggest(event);

        assertFalse(result.isEmpty());
        assertTrue(result.suggestions().stream().allMatch(s -> s.room().getID() == 2));
        assertTrue(result.report().roomRejectionsByRule().get("Missing a required feature") > 0);
    }

    @Test
    void adjacentReservationsAreAllowedAndOverlapsAreRejected() {
        Room room = catalogue.addRoom(1, "Lab", 10, Set.of());
        for (int id = 1; id <= 3; id++) free(id, "13:00", "15:00");
        // Another event holds the room 13:00-14:00
        TimeInterval held = slot("13:00", "14:00");
        events.restoreEvent(20, new EventDraft("Other", List.of(10, 11), DAY, DAY, 60, Set.of(), 2), EventStatus.SCHEDULED,
                pending(10, 11), room, held);
        Event event = draft(3, 60, Set.of(), 2);

        SuggestionResult result = service.suggest(event);

        // 13:00 and 13:30 overlap the booking, only 14:00-15:00 touches it
        assertEquals(1, result.suggestions().size());
        assertEquals(slot("14:00", "15:00"), result.suggestions().get(0).slot());
        assertTrue(result.report().roomRejectionsByRule().get("Room already booked") >= 2);
    }

    @Test
    void aStudentAcceptedAtAnOverlappingScheduledEventIsIneligible() {
        Room other = catalogue.addRoom(2, "Other room", 10, Set.of());
        catalogue.addRoom(1, "Lab", 10, Set.of());
        // Everyone is free 12:00-15:00 only, so the only start times are 12:00, 12:30, 13:00, 13:30 and 14:00
        for (int id = 1; id <= 3; id++) free(id, "12:00", "15:00");
        TimeInterval busy = slot("13:00", "14:00");
        Map<Integer, Response> answers = pending(1, 4);
        answers.put(1, Response.ACCEPTED);
        events.restoreEvent(20, new EventDraft("Other", List.of(1, 4), DAY, DAY, 60, Set.of(), 2), EventStatus.SCHEDULED,
                answers, other, busy);
        Event event = draft(3, 60, Set.of(), 3); // needs all three

        SuggestionResult result = service.suggest(event);

        // Student 1 cannot do 12:30, 13:00 or 13:30 (they overlap 13:00-14:00), so only 12:00 and 14:00 work,
        // in both rooms (the other room is booked in that slot, but touching it is allowed)
        assertEquals(4, result.validCount());
        assertEquals(4, result.suggestions().size());
        assertFalse(result.suggestions().stream().anyMatch(s -> s.slot().overlaps(busy)));
        assertTrue(result.report().attendanceRejections() > 0);
    }

    @Test
    void aPendingOrDeclinedResponseElsewhereDoesNotMakeAStudentIneligible() {
        Room other = catalogue.addRoom(2, "Other room", 10, Set.of());
        catalogue.addRoom(1, "Lab", 10, Set.of());
        free(1, "13:00", "14:00");
        free(2, "13:00", "14:00");
        Map<Integer, Response> answers = pending(1, 2);
        answers.put(2, Response.DECLINED);
        events.restoreEvent(20, new EventDraft("Other", List.of(1, 2), DAY, DAY, 60, Set.of(), 2), EventStatus.SCHEDULED,
                answers, other, slot("13:00", "14:00"));
        Event event = draft(2, 60, Set.of(), 2);

        SuggestionResult result = service.suggest(event);

        assertTrue(result.suggestions().stream().anyMatch(s -> s.slot().equals(slot("13:00", "14:00")) && s.eligible().size() == 2));
    }

    @Test
    void theNoResultCountsAddUpToTheCandidatesChecked() {
        catalogue.addRoom(1, "Tiny", 2, Set.of());
        catalogue.addRoom(2, "Plain", 10, Set.of());
        for (int id = 1; id <= 3; id++) free(id, "10:00", "11:00");
        Event event = draft(4, 60, Set.of(RoomFeature.WHITEBOARD), 4);

        SuggestionResult result = service.suggest(event);

        assertTrue(result.isEmpty());
        // 2 rooms x 27 start times (08:00 to 21:00, a one hour event ends by 22:00)
        assertEquals(2 * 27, result.report().candidatesChecked());
        assertEquals(result.report().candidatesChecked(),
                result.report().roomRejections() + result.report().attendanceRejections());
        assertEquals(result.report().roomRejections(),
                result.report().roomRejectionsByRule().values().stream().mapToInt(Integer::intValue).sum());
        assertTrue(result.report().describe().contains("No valid room and time"));
    }

    // -------------------------------ranking----------------------------------

    @Test
    void moreEligibleInviteesRankFirstEvenWhenLater() {
        catalogue.addRoom(1, "Lab", 10, Set.of());
        for (int id = 1; id <= 3; id++) free(id, "09:00", "10:00");
        for (int id = 1; id <= 4; id++) free(id, "15:00", "16:00");
        Event event = draft(4, 60, Set.of(), 3);

        SuggestionResult result = service.suggest(event);

        assertEquals(slot("15:00", "16:00"), result.suggestions().get(0).slot());
        assertEquals(4, result.suggestions().get(0).eligible().size());
        assertEquals(slot("09:00", "10:00"), result.suggestions().get(1).slot());
    }

    @Test
    void tiesGoByEarliestTimeThenFewestUnusedSeatsThenLowestRoomId() {
        catalogue.addRoom(1, "Big", 10, Set.of());
        catalogue.addRoom(2, "Snug", 8, Set.of());
        catalogue.addRoom(3, "Snug twin", 8, Set.of());
        everyoneFreeAllDay(6);
        Event event = draft(6, 60, Set.of(), 4);

        SuggestionResult result = service.suggest(event);

        // Same time and same eligible count: fewest unused seats first (8 seats beat 10), then the lower room ID
        assertEquals(List.of("2@08:00", "3@08:00", "1@08:00", "2@08:30"),
                result.suggestions().stream().limit(4).map(x -> x.room().getID() + "@" + x.slot().start()).toList());
    }

    @Test
    void onlyTheBestFiveAreReturnedButAllValidOnesAreCounted() {
        catalogue.addRoom(1, "Lab", 10, Set.of());
        everyoneFreeAllDay(3);
        Event event = draft(3, 60, Set.of(), 2);

        SuggestionResult result = service.suggest(event);

        assertEquals(5, result.suggestions().size());
        assertEquals(27, result.validCount());
    }

    @Test
    void repeatedSearchesGiveTheSameOrder() {
        catalogue.addRoom(1, "A", 8, Set.of());
        catalogue.addRoom(2, "B", 8, Set.of());
        everyoneFreeAllDay(4);
        Event event = draft(4, 60, Set.of(), 3);

        String first = times(service.suggest(event));
        for (int i = 0; i < 5; i++) assertEquals(first, times(service.suggest(event)));
    }

    // -------------------------------what can be searched, and no side effects----------------------------------

    @Test
    void onlyADraftCanBePlanned() {
        Room room = catalogue.addRoom(1, "Lab", 10, Set.of());
        EventDraft plan = new EventDraft("Done", List.of(1, 2), DAY, DAY, 60, Set.of(), 2);
        Event scheduled = events.restoreEvent(5, plan, EventStatus.SCHEDULED, pending(1, 2), room, slot("10:00", "11:00"));
        Event cancelled = events.restoreEvent(6, plan, EventStatus.CANCELLED, pending(1, 2), room, slot("10:00", "11:00"));

        assertThrows(IllegalStateException.class, () -> service.suggest(scheduled));
        assertThrows(IllegalStateException.class, () -> service.suggest(cancelled));
        assertThrows(IllegalArgumentException.class, () -> service.suggest(null));
    }

    @Test
    void searchingChangesNothing() {
        catalogue.addRoom(1, "Lab", 10, Set.of());
        everyoneFreeAllDay(3);
        Event event = draft(3, 60, Set.of(), 2);
        String before = events.getAll().toString() + availability.getAll();

        service.suggest(event);

        assertEquals(before, events.getAll().toString() + availability.getAll());
        assertEquals(EventStatus.DRAFT, event.getStatus());
    }

    // -------------------------------the sample data scenarios----------------------------------

    @Test
    void theSuggestionSampleDataHasExactlyOneValidSuggestion() throws StorageException {
        CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore());
        app.loadSeed(new JsonFileDataStore(Path.of("sample-data", "seed-suggestion.json")));

        SuggestionResult result = app.suggest(1);

        assertEquals(1, result.validCount());
        Suggestion s = result.suggestions().get(0);
        assertEquals("Fir Room 1", s.room().getName());
        assertEquals(5, s.eligible().size());
        assertEquals(1, s.ineligibleReasons().size());
    }

    @Test
    void theNoSuggestionSampleDataExplainsWhy() throws StorageException {
        CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore());
        app.loadSeed(new JsonFileDataStore(Path.of("sample-data", "seed-no-suggestion.json")));

        SuggestionResult result = app.suggest(1);

        assertTrue(result.isEmpty());
        assertTrue(result.report().roomRejections() > 0);
        assertTrue(result.report().attendanceRejections() > 0);
    }

    // -------------------------------speed (NFR-03)----------------------------------

    @Test
    void twentyInviteesTwentyRoomsAndHundredEventsSearchesInUnderTwoSeconds() {
        for (int r = 1; r <= 20; r++) catalogue.addRoom(r, "Room " + r, 30, Set.of());
        everyoneFreeAllDay(20);
        // 100 scheduled events spread over the rooms and the week, each inviting two students
        LocalDate week = LocalDate.of(2026, 11, 9);
        int id = 100;
        for (int i = 0; i < 100; i++) {
            Room room = catalogue.getRoom(1 + i % 20).orElseThrow();
            LocalDate date = week.plusDays(i % 7);
            LocalTime start = LocalTime.of(8 + (i % 12), 0);
            TimeInterval s = new TimeInterval(date, start, start.plusHours(1));
            events.restoreEvent(id++, new EventDraft("Busy " + i, List.of(21, 22), date, date, 60, Set.of(), 2),
                    EventStatus.SCHEDULED, pending(21, 22), room, s);
        }
        Event event = events.createDraft(new EventDraft("Big", invitees(20), week, week.plusDays(6), 60, Set.of(), 10));

        long slowest = 0;
        for (int run = 0; run < 10; run++) {
            long begin = System.nanoTime();
            SuggestionResult result = service.suggest(event);
            slowest = Math.max(slowest, System.nanoTime() - begin);
            assertFalse(result.isEmpty());
        }
        assertTrue(slowest < 2_000_000_000L, "slowest search took " + slowest / 1_000_000 + " ms");
    }

    private static Map<Integer, Response> pending(int a, int b) {
        Map<Integer, Response> map = new LinkedHashMap<>();
        map.put(a, Response.PENDING);
        map.put(b, Response.PENDING);
        return map;
    }
}
