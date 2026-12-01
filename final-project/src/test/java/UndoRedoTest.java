import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.team9.app.CampusPlanApp;
import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventStatus;
import com.team9.event.Response;
import com.team9.room.Room;
import com.team9.storage.AppData;
import com.team9.storage.InMemoryDataStore;
import com.team9.storage.StorageException;
import com.team9.student.StudentManager;
import com.team9.time.TimeInterval;

/**
 * Tests for undo and redo (FR-08) through CampusPlanApp: every kind of change can be undone and redone,
 * data and reservations go back together, a new change clears redo, and failed operations or exports are never recorded.
 * UndoRedoTest
 */
public class UndoRedoTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 9);
    private InMemoryDataStore store;
    private CampusPlanApp app;
    private Room lab;
    private int a, b, c;

    @TempDir
    Path folder;

    @BeforeEach
    void setup() {
        StudentManager.getManager().reset();
        store = new InMemoryDataStore();
        app = new CampusPlanApp(store);
        a = app.students().createStudent("Ava", "ava@x.com").getID();
        b = app.students().createStudent("Ben", "ben@x.com").getID();
        c = app.students().createStudent("Cam", "cam@x.com").getID();
        lab = app.rooms().addRoom(1, "Lab", 10, Set.of());
    }

    @AfterEach
    void cleanup() {
        StudentManager.getManager().reset();
    }

    private static TimeInterval slot(int startHour, int hours) {
        return new TimeInterval(DAY, LocalTime.of(startHour, 0), LocalTime.of(startHour + hours, 0));
    }

    private EventDraft plan(String title) {
        return new EventDraft(title, List.of(a, b, c), DAY, DAY.plusDays(1), 60, Set.of(), 2);
    }

    private void everyoneFree() {
        for (int id : List.of(a, b, c)) app.addAvailability(id, new TimeInterval(DAY, LocalTime.of(8, 0), LocalTime.of(22, 0)));
    }

    /** A draft event, scheduled at 10:00 in the lab */
    private Event scheduledEvent() {
        everyoneFree();
        Event event = app.createDraft(plan("Study"));
        app.confirmEvent(event.getID(), lab.getID(), slot(10, 1));
        return event;
    }

    /** How many changes can be undone. Undoes everything and redoes it again, so the history ends as it was. */
    private int historyDepth() {
        int depth = 0;
        while (app.nextUndo().isPresent()) {
            app.undo();
            depth++;
        }
        for (int i = 0; i < depth; i++) app.redo();
        return depth;
    }

    private Event current(int id) {
        return app.events().getEvent(id).orElseThrow();
    }

    // -------------------------------each kind of change----------------------------------

    @Test
    void undoingACreateRemovesTheDraftAndRedoBringsBackTheSameEvent() {
        Event event = app.createDraft(plan("Study"));
        int id = event.getID();

        assertTrue(app.undo().contains("Create draft event"));
        assertTrue(app.events().getEvent(id).isEmpty());

        assertTrue(app.redo().contains("Create draft event"));
        assertEquals(EventStatus.DRAFT, current(id).getStatus());
        assertEquals("Study", current(id).getPlan().title());
        assertEquals(List.of(a, b, c), current(id).getPlan().invitees());
    }

    @Test
    void anUndoneCreateGivesItsIdToTheNextDraft() {
        int first = app.createDraft(plan("One")).getID();
        app.undo();
        assertEquals(first, app.createDraft(plan("Two")).getID());
    }

    @Test
    void undoingAnEditPutsBackTheOldPlanAndRedoAppliesTheNewOne() {
        Event event = app.createDraft(plan("Old title"));
        app.editDraft(event.getID(), plan("New title"));
        assertEquals("New title", current(event.getID()).getPlan().title());

        app.undo();
        assertEquals("Old title", current(event.getID()).getPlan().title());

        app.redo();
        assertEquals("New title", current(event.getID()).getPlan().title());
    }

    @Test
    void undoingAConfirmGoesBackToDraftAndFreesTheRoom() {
        Event event = scheduledEvent();
        assertEquals(EventStatus.SCHEDULED, current(event.getID()).getStatus());

        app.undo();

        assertEquals(EventStatus.DRAFT, current(event.getID()).getStatus());
        assertTrue(current(event.getID()).getRoom().isEmpty());
        // The room is free again, so another event can take the same room and time
        Event other = app.createDraft(plan("Other"));
        app.confirmEvent(other.getID(), lab.getID(), slot(10, 1));
        assertEquals(EventStatus.SCHEDULED, current(other.getID()).getStatus());
    }

    @Test
    void redoAfterUndoConfirmSchedulesTheSameRoomAndTime() {
        Event event = scheduledEvent();
        app.undo();
        app.redo();

        assertEquals(EventStatus.SCHEDULED, current(event.getID()).getStatus());
        assertEquals(lab, current(event.getID()).getRoom().orElseThrow());
        assertEquals(slot(10, 1), current(event.getID()).getScheduled().orElseThrow());
    }

    @Test
    void undoingACancelRestoresTheScheduledEventWithItsResponses() {
        Event event = scheduledEvent();
        app.recordResponse(event.getID(), a, Response.ACCEPTED);
        app.cancelEvent(event.getID());
        assertEquals(EventStatus.CANCELLED, current(event.getID()).getStatus());

        app.undo();
        assertEquals(EventStatus.SCHEDULED, current(event.getID()).getStatus());
        assertEquals(lab, current(event.getID()).getRoom().orElseThrow());
        assertEquals(Response.ACCEPTED, current(event.getID()).getResponses().get(a));

        app.redo();
        assertEquals(EventStatus.CANCELLED, current(event.getID()).getStatus());
    }

    @Test
    void undoingAResponseRestoresThePreviousOneAndRedoSetsItAgain() {
        Event event = scheduledEvent();
        assertTrue(app.recordResponse(event.getID(), a, Response.ACCEPTED));
        assertTrue(app.recordResponse(event.getID(), a, Response.DECLINED));

        app.undo();
        assertEquals(Response.ACCEPTED, current(event.getID()).getResponses().get(a));
        app.undo();
        assertEquals(Response.PENDING, current(event.getID()).getResponses().get(a));
        app.redo();
        assertEquals(Response.ACCEPTED, current(event.getID()).getResponses().get(a));
    }

    @Test
    void undoingAnAvailabilityAddOrRemoveRestoresTheOldAvailability() {
        TimeInterval morning = new TimeInterval(DAY, LocalTime.of(9, 0), LocalTime.of(12, 0));
        TimeInterval inside = new TimeInterval(DAY, LocalTime.of(10, 0), LocalTime.of(11, 0));
        assertTrue(app.addAvailability(a, morning));
        assertTrue(app.removeAvailability(a, inside));
        assertEquals(2, app.availability().get(a).intervals().size());

        app.undo(); // the removal
        assertEquals(List.of(morning), app.availability().get(a).intervals());
        app.undo(); // the add
        assertTrue(app.availability().get(a).isEmpty());
        app.redo();
        app.redo();
        assertEquals(2, app.availability().get(a).intervals().size());
    }

    // -------------------------------the history rules----------------------------------

    @Test
    void twentyChangesCanAllBeUndoneAndRedone() {
        for (int i = 0; i < 20; i++)
            app.addAvailability(a, new TimeInterval(DAY.plusDays(i), LocalTime.of(9, 0), LocalTime.of(10, 0)));
        assertEquals(20, app.availability().get(a).intervals().size());

        for (int i = 0; i < 20; i++) app.undo();
        assertTrue(app.availability().get(a).isEmpty());
        assertTrue(app.nextUndo().isEmpty());

        for (int i = 0; i < 20; i++) app.redo();
        assertEquals(20, app.availability().get(a).intervals().size());
        assertTrue(app.nextRedo().isEmpty());
    }

    @Test
    void aNewChangeAfterAnUndoClearsRedo() {
        app.createDraft(plan("One"));
        app.undo();
        assertTrue(app.nextRedo().isPresent());

        app.createDraft(plan("Two"));

        assertTrue(app.nextRedo().isEmpty());
        assertThrows(IllegalStateException.class, () -> app.redo());
    }

    @Test
    void undoAndRedoWithNothingToDoAreRefused() {
        assertThrows(IllegalStateException.class, () -> app.undo());
        assertThrows(IllegalStateException.class, () -> app.redo());
    }

    @Test
    void aFailedOperationIsNotRecordedAndChangesNothing() {
        Event event = scheduledEvent();
        int depthBefore = historyDepth();

        // Event already scheduled, unknown event, a plan that cannot replace a scheduled event, unknown student, null plan
        assertThrows(IllegalStateException.class, () -> app.confirmEvent(event.getID(), lab.getID(), slot(12, 1)));
        assertThrows(IllegalArgumentException.class, () -> app.cancelEvent(999));
        assertThrows(IllegalArgumentException.class, () -> app.editDraft(event.getID(), plan("Too late")));
        assertThrows(IllegalArgumentException.class, () -> app.recordResponse(event.getID(), 999, Response.DECLINED));
        assertThrows(IllegalArgumentException.class, () -> app.createDraft(null));

        assertEquals(depthBefore, historyDepth());
        assertTrue(app.nextRedo().isEmpty());
    }

    @Test
    void aRefusedResponseAndAnAvailabilityEditThatBreaksAnAcceptanceAreNotRecorded() {
        Event event = scheduledEvent();
        app.recordResponse(event.getID(), a, Response.ACCEPTED);
        int depthBefore = historyDepth();

        assertThrows(IllegalArgumentException.class,
                () -> app.removeAvailability(a, new TimeInterval(DAY, LocalTime.of(9, 0), LocalTime.of(11, 0))));

        assertEquals(depthBefore, historyDepth());
        assertEquals(Response.ACCEPTED, current(event.getID()).getResponses().get(a));
    }

    @Test
    void aResponseThatChangesNothingAndAnExportAreNotRecorded() throws Exception {
        Event event = scheduledEvent();
        app.recordResponse(event.getID(), a, Response.DECLINED);
        int depthBefore = historyDepth();

        assertFalse(app.recordResponse(event.getID(), a, Response.DECLINED)); // already DECLINED
        assertFalse(app.addAvailability(a, slot(10, 1)));                      // already available
        assertFalse(app.removeAvailability(a, new TimeInterval(DAY.plusDays(3), LocalTime.of(9, 0), LocalTime.of(10, 0)))); // never available
        app.exportRoster(event.getID(), folder.resolve("roster.csv"));
        app.suggest(app.createDraft(plan("Another")).getID()); // the draft is recorded, the search is not
        app.undo();

        assertEquals(depthBefore, historyDepth());
    }

    // -------------------------------undo and saving----------------------------------

    @Test
    void savingAfterAnUndoSavesTheRestoredState() throws StorageException {
        Event event = scheduledEvent();
        app.undo(); // back to a draft
        app.save();

        AppData saved = store.load().orElseThrow();
        AppData.EventData data = saved.events().stream().filter(e -> e.id() == event.getID()).findFirst().orElseThrow();
        assertEquals(EventStatus.DRAFT, data.status());
        assertEquals(null, data.roomId());
        assertEquals(null, data.scheduled());
    }

    @Test
    void theDescriptionsNameWhatWillBeUndoneAndRedone() {
        Event event = scheduledEvent();
        assertEquals("Confirm event " + event.getID() + " in Lab at " + slot(10, 1), app.nextUndo().orElseThrow());
        app.undo();
        assertEquals("Confirm event " + event.getID() + " in Lab at " + slot(10, 1), app.nextRedo().orElseThrow());
    }
}
