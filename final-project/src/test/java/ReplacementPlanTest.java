import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.team9.app.CampusPlanApp;
import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventManager;
import com.team9.event.EventSnapshot;
import com.team9.event.EventStatus;
import com.team9.event.ReplanRecord;
import com.team9.event.Response;
import com.team9.room.Room;
import com.team9.room.RoomFeature;
import com.team9.scheduling.ReplacementPreview;
import com.team9.scheduling.Suggestion;
import com.team9.scheduling.SuggestionResult;
import com.team9.storage.InMemoryDataStore;
import com.team9.student.StudentManager;
import com.team9.time.TimeInterval;

/**
 * Tests FR-10 / CR-02 replacement plans through CampusPlanApp: replacement options, the preview,
 * confirming (atomic, revalidated, responses reset only on a time change, old plan kept in history),
 * and undo/redo of the whole change.
 * Students Ava, Ben and Cam are invited to a 60 minute whiteboard event, minimum 2,
 * scheduled in the Lab on DAY 10:00-11:00. Everyone is free all of DAY and DAY+1 unless a test says otherwise.
 * ReplacementPlanTest
 */
public class ReplacementPlanTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 14);
    private CampusPlanApp app;
    private Room lab;      // 10 seats, whiteboard
    private Room hall;     // 10 seats, whiteboard
    private Room plain;    // 10 seats, no features
    private int ava, ben, cam;
    private Event event;

    @BeforeEach
    void setup() {
        StudentManager.getManager().reset();
        app = new CampusPlanApp(new InMemoryDataStore());
        ava = app.students().createStudent("Ava", "ava@x.com").getID();
        ben = app.students().createStudent("Ben", "ben@x.com").getID();
        cam = app.students().createStudent("Cam", "cam@x.com").getID();
        lab = app.rooms().addRoom(1, "Lab", 10, Set.of(RoomFeature.WHITEBOARD));
        hall = app.rooms().addRoom(2, "Hall", 10, Set.of(RoomFeature.WHITEBOARD));
        plain = app.rooms().addRoom(3, "Plain", 10, Set.of());
        event = app.createDraft(plan("Study", 2));
        app.confirmEvent(event.getID(), lab.getID(), at(DAY, 10));
    }

    @AfterEach
    void cleanup() {
        StudentManager.getManager().reset();
    }

    // 60 minutes on DAY or DAY+1, whiteboard required. Also makes every invitee free all day on both days.
    private EventDraft plan(String title, int minAttendance) {
        for (int id : List.of(ava, ben, cam)) {
            app.addAvailability(id, new TimeInterval(DAY, LocalTime.of(8, 0), LocalTime.of(22, 0)));
            app.addAvailability(id, new TimeInterval(DAY.plusDays(1), LocalTime.of(8, 0), LocalTime.of(22, 0)));
        }
        return new EventDraft(title, List.of(ava, ben, cam), DAY, DAY.plusDays(1), 60,
                Set.of(RoomFeature.WHITEBOARD), minAttendance);
    }

    private static TimeInterval at(LocalDate date, int startHour) {
        return new TimeInterval(date, LocalTime.of(startHour, 0), LocalTime.of(startHour + 1, 0));
    }

    private static TimeInterval atHalfPast(LocalDate date, int startHour) {
        return new TimeInterval(date, LocalTime.of(startHour, 30), LocalTime.of(startHour + 1, 30));
    }

    // Everything about the event that a replacement could change, for "nothing changed" checks 
    private EventSnapshot state() {
        return app.events().snapshot(event.getID());
    }

    // ------------------------------------------------------------------ replacement options

    @Test
    void optionsLeaveOutTheCurrentRoomAndTime() {
        SuggestionResult result = app.replacementOptions(event.getID());
        assertFalse(result.isEmpty());
        for (Suggestion s : result.suggestions())
            assertFalse(s.room().equals(lab) && s.slot().equals(at(DAY, 10)), "current plan was offered: " + s);
    }

    @Test
    void optionsUseOriginalRequirementsAndOtherBookingsStillCount() {
        Event other = app.createDraft(plan("Other", 2));
        app.confirmEvent(other.getID(), hall.getID(), at(DAY, 8));
        SuggestionResult result = app.replacementOptions(event.getID());
        for (Suggestion s : result.suggestions()) {
            assertTrue(s.room().getFeatures().contains(RoomFeature.WHITEBOARD), "room without whiteboard offered");
            assertEquals(60, s.slot().durationMinutes());
            assertFalse(s.room().equals(hall) && s.slot().overlaps(at(DAY, 8)), "booked room offered: " + s);
        }
    }

    @Test
    void optionsAreOnlyForScheduledEvents() {
        Event draft = app.createDraft(plan("Draft", 2));
        assertThrows(IllegalStateException.class, () -> app.replacementOptions(draft.getID()));
        app.cancelEvent(event.getID());
        assertThrows(IllegalStateException.class, () -> app.replacementOptions(event.getID()));
        assertThrows(IllegalArgumentException.class, () -> app.replacementOptions(999));
    }

    @Test
    void noOptionsExplainsWhy() {
        // Only Ava can attend anything else, and the minimum is 2
        app.removeAvailability(ben, new TimeInterval(DAY, LocalTime.of(8, 0), LocalTime.of(22, 0)));
        app.removeAvailability(ben, new TimeInterval(DAY.plusDays(1), LocalTime.of(8, 0), LocalTime.of(22, 0)));
        app.removeAvailability(cam, new TimeInterval(DAY, LocalTime.of(8, 0), LocalTime.of(22, 0)));
        app.removeAvailability(cam, new TimeInterval(DAY.plusDays(1), LocalTime.of(8, 0), LocalTime.of(22, 0)));
        SuggestionResult result = app.replacementOptions(event.getID());
        assertTrue(result.isEmpty());
        assertTrue(result.report().attendanceRejections() > 0);
        assertTrue(result.report().describe().contains("No valid room and time"));
    }

    // ------------------------------------------------------------------ preview

    @Test
    void previewIgnoresOnlyThisEventsOwnBookingAndAcceptances() {
        app.recordResponse(event.getID(), ava, Response.ACCEPTED);
        // Overlaps the event's own booking in the Lab and Ava's own acceptance, both ignored
        ReplacementPreview preview = app.previewReplacement(event.getID(), lab.getID(), atHalfPast(DAY, 10));
        assertTrue(preview.eligible().contains(ava));
        assertEquals(3, preview.eligible().size());
    }

    @Test
    void previewChangesNothing() {
        app.recordResponse(event.getID(), ava, Response.ACCEPTED);
        EventSnapshot before = state();
        app.previewReplacement(event.getID(), hall.getID(), at(DAY.plusDays(1), 14));
        assertEquals(before, state());
    }

    @Test
    void previewShowsOldAndNewPlanLosingEligibilityAndResets() {
        app.recordResponse(event.getID(), ava, Response.ACCEPTED);
        app.recordResponse(event.getID(), ben, Response.DECLINED);
        // Cam can make the current time but not DAY+1
        app.removeAvailability(cam, new TimeInterval(DAY.plusDays(1), LocalTime.of(8, 0), LocalTime.of(22, 0)));

        ReplacementPreview preview = app.previewReplacement(event.getID(), hall.getID(), at(DAY.plusDays(1), 14));
        assertEquals(lab, preview.oldRoom());
        assertEquals(at(DAY, 10), preview.oldSlot());
        assertEquals(hall, preview.newRoom());
        assertEquals(at(DAY.plusDays(1), 14), preview.newSlot());
        assertEquals(List.of(ava, ben), preview.eligible());
        assertEquals(List.of(cam), preview.losingEligibility());
        assertTrue(preview.ineligibleReasons().containsKey(cam));
        assertTrue(preview.timeChanged());
        assertEquals(Map.of(ava, Response.ACCEPTED, ben, Response.DECLINED), preview.responsesReset());
        String text = preview.describe(id -> app.students().getStudent(id).getName());
        assertTrue(text.contains("Ava (was ACCEPTED)"));
        assertFalse(text.contains("Cam (was"), "describe should not list Cam's PENDING response");
    }

    @Test
    void roomOnlyPreviewResetsNothing() {
        app.recordResponse(event.getID(), ava, Response.ACCEPTED);
        ReplacementPreview preview = app.previewReplacement(event.getID(), hall.getID(), at(DAY, 10));
        assertFalse(preview.timeChanged());
        assertTrue(preview.responsesReset().isEmpty());
    }

    @Test
    void previewRejectsTheCurrentPlan() {
        assertThrows(IllegalStateException.class, () -> app.previewReplacement(event.getID(), lab.getID(), at(DAY, 10)));
    }

    @Test
    void previewRejectsRoomRuleFailures() {
        Event other = app.createDraft(plan("Other", 2));
        app.confirmEvent(other.getID(), hall.getID(), at(DAY, 13));
        // Booked by another event
        assertThrows(IllegalStateException.class, () -> app.previewReplacement(event.getID(), hall.getID(), atHalfPast(DAY, 12)));
        // Missing the whiteboard
        assertThrows(IllegalStateException.class, () -> app.previewReplacement(event.getID(), plain.getID(), at(DAY, 15)));
        // Closed
        app.addClosure(hall.getID(), at(DAY, 16));
        assertThrows(IllegalStateException.class, () -> app.previewReplacement(event.getID(), hall.getID(), at(DAY, 16)));
    }

    @Test
    void previewRejectsTooFewEligible() {
        app.removeAvailability(ben, new TimeInterval(DAY.plusDays(1), LocalTime.of(8, 0), LocalTime.of(22, 0)));
        app.removeAvailability(cam, new TimeInterval(DAY.plusDays(1), LocalTime.of(8, 0), LocalTime.of(22, 0)));
        assertThrows(IllegalStateException.class, () -> app.previewReplacement(event.getID(), lab.getID(), at(DAY.plusDays(1), 10)));
    }

    @Test
    void previewRejectsWrongLengthOrDate() {
        TimeInterval twoHours = new TimeInterval(DAY, LocalTime.of(13, 0), LocalTime.of(15, 0));
        assertThrows(IllegalStateException.class, () -> app.previewReplacement(event.getID(), lab.getID(), twoHours));
        assertThrows(IllegalStateException.class, () -> app.previewReplacement(event.getID(), lab.getID(), at(DAY.plusDays(2), 10)));
    }

    @Test
    void badInputIsIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> app.previewReplacement(999, lab.getID(), at(DAY, 13)));
        assertThrows(IllegalArgumentException.class, () -> app.previewReplacement(event.getID(), 999, at(DAY, 13)));
        assertThrows(IllegalArgumentException.class, () -> app.previewReplacement(event.getID(), lab.getID(), null));
        assertThrows(IllegalArgumentException.class, () -> app.confirmReplacement(999, lab.getID(), at(DAY, 13)));
        assertThrows(IllegalArgumentException.class, () -> app.confirmReplacement(event.getID(), 999, at(DAY, 13)));
        assertThrows(IllegalArgumentException.class, () -> app.confirmReplacement(event.getID(), lab.getID(), null));
    }

    // ------------------------------------------------------------------ confirm

    @Test
    void timeChangeMovesEventResetsResponsesAndKeepsHistory() {
        app.recordResponse(event.getID(), ava, Response.ACCEPTED);
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY.plusDays(1), 14));

        assertEquals(EventStatus.SCHEDULED, event.getStatus());
        assertEquals(hall, event.getRoom().orElseThrow());
        assertEquals(at(DAY.plusDays(1), 14), event.getScheduled().orElseThrow());
        assertTrue(event.getResponses().values().stream().allMatch(r -> r == Response.PENDING));

        List<ReplanRecord> history = event.getHistory();
        assertEquals(1, history.size());
        ReplanRecord record = history.get(0);
        assertEquals(lab, record.oldRoom());
        assertEquals(at(DAY, 10), record.oldSlot());
        assertEquals(Response.ACCEPTED, record.oldResponses().get(ava));
        assertEquals(hall, record.newRoom());
        assertTrue(record.timeChanged());
    }

    @Test
    void roomOnlyChangeKeepsResponses() {
        app.recordResponse(event.getID(), ava, Response.ACCEPTED);
        app.recordResponse(event.getID(), ben, Response.DECLINED);
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));

        assertEquals(hall, event.getRoom().orElseThrow());
        assertEquals(Response.ACCEPTED, event.getResponses().get(ava));
        assertEquals(Response.DECLINED, event.getResponses().get(ben));
        assertFalse(event.getHistory().get(0).timeChanged());
    }

    @Test
    void oldRoomIsFreedAndNewRoomIsBooked() {
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        Event other = app.createDraft(plan("Other", 2));
        app.confirmEvent(other.getID(), lab.getID(), at(DAY, 10));   // old room is free again
        Event third = app.createDraft(plan("Third", 2));
        assertThrows(IllegalStateException.class, () -> app.confirmEvent(third.getID(), hall.getID(), at(DAY, 10)));
    }

    @Test
    void staleChoiceIsRejectedAndNothingChanges() {
        app.recordResponse(event.getID(), ava, Response.ACCEPTED);
        app.previewReplacement(event.getID(), hall.getID(), at(DAY, 13));   // valid when previewed
        Event other = app.createDraft(plan("Other", 2));
        app.confirmEvent(other.getID(), hall.getID(), at(DAY, 13));        // now the hall is taken
        String lastAction = app.nextUndo().orElseThrow();

        EventSnapshot before = state();
        assertThrows(IllegalStateException.class, () -> app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 13)));
        assertEquals(before, state());
        assertEquals(lastAction, app.nextUndo().orElseThrow(), "a failed replacement must not enter undo history");
    }

    @Test
    void closureAddedAfterPreviewIsRejectedAtConfirm() {
        app.previewReplacement(event.getID(), hall.getID(), at(DAY, 15));
        app.addClosure(hall.getID(), at(DAY, 15));
        EventSnapshot before = state();
        assertThrows(IllegalStateException.class, () -> app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 15)));
        assertEquals(before, state());
    }

    @Test
    void flaggedEventCanBeMovedOutOfAClosure() {
        app.addClosure(lab.getID(), at(DAY, 10));
        assertTrue(app.needsReplan(event.getID()));
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        assertFalse(app.needsReplan(event.getID()));
    }

    @Test
    void historyKeepsEveryReplanOldestFirst() {
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 14));
        List<ReplanRecord> history = event.getHistory();
        assertEquals(2, history.size());
        assertEquals(lab, history.get(0).oldRoom());
        assertEquals(hall, history.get(1).oldRoom());
        assertEquals(at(DAY, 10), history.get(1).oldSlot());
    }

    @Test
    void historyIsReadOnly() {
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        assertThrows(UnsupportedOperationException.class, () -> event.getHistory().clear());
        assertThrows(UnsupportedOperationException.class, () -> event.getHistory().get(0).oldResponses().clear());
    }

    @Test
    void replannedEventCanStillBeCancelledAndKeepsHistory() {
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 14));
        app.cancelEvent(event.getID());
        assertEquals(EventStatus.CANCELLED, event.getStatus());
        assertEquals(1, event.getHistory().size());
    }

    // ------------------------------------------------------------------ undo / redo

    @Test
    void undoRestoresPlanResponsesAndHistoryTogether() {
        app.recordResponse(event.getID(), ava, Response.ACCEPTED);
        EventSnapshot before = state();
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY.plusDays(1), 14));

        app.undo();
        assertEquals(before, state());
        assertTrue(event.getHistory().isEmpty());
        assertEquals(Response.ACCEPTED, event.getResponses().get(ava));
    }

    @Test
    void redoReappliesTheReplacement() {
        app.recordResponse(event.getID(), ava, Response.ACCEPTED);
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY.plusDays(1), 14));
        EventSnapshot after = state();
        app.undo();
        app.redo();
        assertEquals(after, state());
        assertEquals(1, event.getHistory().size());
    }

    @Test
    void undoAfterTwoReplansGoesBackOneStep() {
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        EventSnapshot afterFirst = state();
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 14));
        app.undo();
        assertEquals(afterFirst, state());
        assertEquals(1, event.getHistory().size());
    }

    // ------------------------------------------------------------------ storage support (for Justin's save/load)

    @Test
    void restoreEventKeepsSavedHistory() {
        EventManager manager = new EventManager(id -> true);
        EventDraft plan = new EventDraft("Saved", List.of(1, 2), DAY, DAY, 60, Set.of(), 2);
        ReplanRecord record = new ReplanRecord(lab, at(DAY, 9), Map.of(1, Response.ACCEPTED, 2, Response.PENDING),
                hall, at(DAY, 10));
        Event restored = manager.restoreEvent(5, plan, EventStatus.SCHEDULED,
                Map.of(1, Response.PENDING, 2, Response.PENDING), hall, at(DAY, 10), List.of(record));
        assertEquals(List.of(record), restored.getHistory());
    }

    @Test
    void restoreEventWithoutHistoryStartsEmptyAndNullIsRejected() {
        EventManager manager = new EventManager(id -> true);
        EventDraft plan = new EventDraft("Saved", List.of(1, 2), DAY, DAY, 60, Set.of(), 2);
        Map<Integer, Response> responses = Map.of(1, Response.PENDING, 2, Response.PENDING);
        assertTrue(manager.restoreEvent(5, plan, EventStatus.DRAFT, responses, null, null).getHistory().isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> manager.restoreEvent(6, plan, EventStatus.DRAFT, responses, null, null, null));
        assertTrue(manager.getEvent(6).isEmpty(), "a rejected restore must not add the event");
    }

    @Test
    void replanRecordRejectsMissingFields() {
        assertThrows(IllegalArgumentException.class, () -> new ReplanRecord(null, at(DAY, 9), Map.of(), hall, at(DAY, 10)));
        assertThrows(IllegalArgumentException.class, () -> new ReplanRecord(lab, at(DAY, 9), null, hall, at(DAY, 10)));
    }
}
