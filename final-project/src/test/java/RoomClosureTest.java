import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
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
import com.team9.closure.RoomClosure;
import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventStatus;
import com.team9.event.Response;
import com.team9.room.Room;
import com.team9.scheduling.Suggestion;
import com.team9.scheduling.SuggestionResult;
import com.team9.storage.InMemoryDataStore;
import com.team9.storage.JsonFileDataStore;
import com.team9.student.StudentManager;
import com.team9.time.TimeInterval;

/**
 * Integration tests for room closures through CampusPlanApp (FR-09, CR-01): the NEEDS_REPLAN flag,
 * closures blocking scheduling and acceptance, undo/redo, and closures surviving a restart.
 * RoomClosureTest
 */
public class RoomClosureTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 8);
    private CampusPlanApp app;
    private Room lab, hall;
    private int a, b, c;

    @BeforeEach
    void setup() {
        StudentManager.getManager().reset();
        app = new CampusPlanApp(new InMemoryDataStore());
        a = app.students().createStudent("Ava", "ava@x.com").getID();
        b = app.students().createStudent("Ben", "ben@x.com").getID();
        c = app.students().createStudent("Cam", "cam@x.com").getID();
        lab = app.rooms().addRoom(1, "Lab", 10, Set.of());
        hall = app.rooms().addRoom(2, "Hall", 50, Set.of());
        for (int id : List.of(a, b, c))
            app.addAvailability(id, new TimeInterval(DAY, LocalTime.of(8, 0), LocalTime.of(22, 0)));
    }

    @AfterEach
    void cleanup() {
        StudentManager.getManager().reset();
    }

    private static TimeInterval time(int startHour, int endHour) {
        return new TimeInterval(DAY, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }

    private Event draft() {
        return app.createDraft(new EventDraft("Study", List.of(a, b, c), DAY, DAY, 60, Set.of(), 2));
    }

    /** A draft scheduled in the lab at 10:00-11:00, where Ava has accepted */
    private Event scheduledInLab() {
        Event event = draft();
        app.confirmEvent(event.getID(), lab.getID(), time(10, 11));
        app.recordResponse(event.getID(), a, Response.ACCEPTED);
        return event;
    }

    private Event current(int id) {
        return app.events().getEvent(id).orElseThrow();
    }

    // -------------------------------NEEDS_REPLAN flag----------------------------------

    @Test
    void scheduledEventOverlappingAClosureIsFlagged() {
        Event event = scheduledInLab();
        assertFalse(app.needsReplan(event.getID()));

        app.addClosure(lab.getID(), time(10, 12));

        assertTrue(app.needsReplan(event.getID()));
        assertEquals(List.of(current(event.getID())), app.flaggedEvents());
    }

    @Test
    void flaggedEventStaysScheduledAndKeepsRoomAndResponses() {
        Event event = scheduledInLab();
        app.addClosure(lab.getID(), time(9, 12));

        Event after = current(event.getID());
        assertEquals(EventStatus.SCHEDULED, after.getStatus());
        assertEquals(lab, after.getRoom().orElseThrow());
        assertEquals(time(10, 11), after.getScheduled().orElseThrow());
        assertEquals(Response.ACCEPTED, after.getResponses().get(a));
    }

    @Test
    void flaggedEventStillOccupiesItsRoom() {
        scheduledInLab();
        app.addClosure(lab.getID(), time(10, 11));
        app.removeClosure(lab.getID(), time(10, 11));
        // With the closure gone the lab is still booked by the first event
        Event other = draft();
        assertThrows(IllegalStateException.class, () -> app.confirmEvent(other.getID(), lab.getID(), time(10, 11)));
    }

    @Test
    void closureThatOnlyTouchesTheEventDoesNotFlagIt() {
        Event event = scheduledInLab();
        app.addClosure(lab.getID(), time(11, 12));
        app.addClosure(lab.getID(), time(8, 10));
        assertFalse(app.needsReplan(event.getID()));
    }

    @Test
    void closureOfAnotherRoomDoesNotFlagTheEvent() {
        Event event = scheduledInLab();
        app.addClosure(hall.getID(), time(10, 11));
        assertFalse(app.needsReplan(event.getID()));
    }

    @Test
    void draftEventsAreNeverFlagged() {
        Event event = draft();
        app.addClosure(lab.getID(), time(8, 22));
        assertFalse(app.needsReplan(event.getID()));
    }

    @Test
    void removingTheLastOverlappingClosureClearsTheFlag() {
        Event event = scheduledInLab();
        app.addClosure(lab.getID(), time(9, 11));
        app.addClosure(lab.getID(), time(10, 12));

        app.removeClosure(lab.getID(), time(9, 11));
        assertTrue(app.needsReplan(event.getID()), "one overlapping closure is still there");

        app.removeClosure(lab.getID(), time(10, 12));
        assertFalse(app.needsReplan(event.getID()));
        assertTrue(app.flaggedEvents().isEmpty());
    }

    @Test
    void cancellingAFlaggedEventClearsTheFlag() {
        Event event = scheduledInLab();
        app.addClosure(lab.getID(), time(10, 11));
        app.cancelEvent(event.getID());
        assertFalse(app.needsReplan(event.getID()));
        assertTrue(app.flaggedEvents().isEmpty());
    }

    @Test
    void duplicateClosureIsRejectedThroughTheApp() {
        app.addClosure(lab.getID(), time(10, 11));
        assertThrows(IllegalArgumentException.class, () -> app.addClosure(lab.getID(), time(10, 11)));
        assertEquals(1, app.closures().getAll().size());
    }

    // -------------------------------closures block scheduling----------------------------------

    @Test
    void closedRoomIsNotSuggested() {
        Event event = draft();
        app.addClosure(lab.getID(), time(8, 22));

        SuggestionResult result = app.suggest(event.getID());

        assertFalse(result.suggestions().isEmpty());
        for (Suggestion s : result.suggestions())
            assertEquals(hall, s.room());
        assertTrue(result.report().roomRejectionsByRule().get("Room closed") > 0);
    }

    @Test
    void slotsNextToAClosureAreStillSuggested() {
        Event event = draft();
        app.addClosure(hall.getID(), time(8, 22));
        app.addClosure(lab.getID(), time(8, 21));

        SuggestionResult result = app.suggest(event.getID());

        assertEquals(1, result.validCount());
        assertEquals(lab, result.suggestions().get(0).room());
        assertEquals(time(21, 22), result.suggestions().get(0).slot());
    }

    @Test
    void confirmingIntoAClosedRoomIsRejectedAndNothingChanges() {
        Event event = draft();
        app.addClosure(lab.getID(), time(10, 12));

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> app.confirmEvent(event.getID(), lab.getID(), time(11, 12)));
        assertTrue(e.getMessage().contains("closed"));
        assertEquals(EventStatus.DRAFT, current(event.getID()).getStatus());
        assertTrue(app.nextUndo().orElseThrow().contains("closure"), "the failed confirm was not recorded");
    }

    @Test
    void confirmingRightAfterAClosureEndsIsAllowed() {
        Event event = draft();
        app.addClosure(lab.getID(), time(9, 10));
        app.confirmEvent(event.getID(), lab.getID(), time(10, 11));
        assertEquals(EventStatus.SCHEDULED, current(event.getID()).getStatus());
    }

    // -------------------------------closures block acceptance----------------------------------

    @Test
    void acceptingAFlaggedEventIsRejectedAndNothingChanges() {
        Event event = scheduledInLab();
        app.addClosure(lab.getID(), time(10, 11));

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> app.recordResponse(event.getID(), b, Response.ACCEPTED));
        assertTrue(e.getMessage().contains("needs replanning"));
        assertEquals(Response.PENDING, current(event.getID()).getResponses().get(b));
    }

    @Test
    void decliningAFlaggedEventIsStillAllowed() {
        Event event = scheduledInLab();
        app.addClosure(lab.getID(), time(10, 11));
        assertTrue(app.recordResponse(event.getID(), b, Response.DECLINED));
        assertEquals(Response.DECLINED, current(event.getID()).getResponses().get(b));
    }

    @Test
    void acceptingWorksAgainOnceTheClosureIsRemoved() {
        Event event = scheduledInLab();
        app.addClosure(lab.getID(), time(10, 11));
        app.removeClosure(lab.getID(), time(10, 11));
        assertTrue(app.recordResponse(event.getID(), b, Response.ACCEPTED));
    }

    // -------------------------------undo and redo----------------------------------

    @Test
    void undoingAnAddRemovesTheClosureAndTheFlag() {
        Event event = scheduledInLab();
        app.addClosure(lab.getID(), time(10, 11));

        assertTrue(app.undo().contains("Add closure"));
        assertTrue(app.closures().isEmpty());
        assertFalse(app.needsReplan(event.getID()));

        assertTrue(app.redo().contains("Add closure"));
        assertTrue(app.needsReplan(event.getID()));
    }

    @Test
    void undoingARemovePutsTheClosureBack() {
        Event event = scheduledInLab();
        app.addClosure(lab.getID(), time(10, 11));
        app.removeClosure(lab.getID(), time(10, 11));

        assertTrue(app.undo().contains("Remove closure"));
        assertEquals(List.of(new RoomClosure(lab.getID(), time(10, 11))), app.closures().getAll());
        assertTrue(app.needsReplan(event.getID()));
    }

    @Test
    void failedClosureChangesAreNotRecorded() {
        app.addClosure(lab.getID(), time(10, 11));
        assertThrows(IllegalArgumentException.class, () -> app.addClosure(lab.getID(), time(10, 11)));
        assertThrows(IllegalArgumentException.class, () -> app.removeClosure(lab.getID(), time(12, 13)));
        assertThrows(IllegalArgumentException.class, () -> app.addClosure(99, time(10, 11)));

        app.undo();
        assertTrue(app.closures().isEmpty());
        // The next step back is the setup's availability, not another closure
        assertFalse(app.nextUndo().orElseThrow().contains("closure"));
    }

    @Test
    void newClosureAfterUndoClearsRedo() {
        app.addClosure(lab.getID(), time(10, 11));
        app.undo();
        assertTrue(app.nextRedo().isPresent());

        app.addClosure(hall.getID(), time(10, 11));

        assertTrue(app.nextRedo().isEmpty());
        assertEquals(List.of(new RoomClosure(hall.getID(), time(10, 11))), app.closures().getAll());
    }

    @Test
    void undoingTheCancelOfAFlaggedEventBringsBackTheFlag() {
        // A restored plan may still need replanning because of an existing closure
        Event event = scheduledInLab();
        app.addClosure(lab.getID(), time(10, 11));
        app.cancelEvent(event.getID());
        assertFalse(app.needsReplan(event.getID()));

        app.undo();

        assertEquals(EventStatus.SCHEDULED, current(event.getID()).getStatus());
        assertTrue(app.needsReplan(event.getID()));
        assertEquals(Response.ACCEPTED, current(event.getID()).getResponses().get(a));
    }

    @Test
    void confirmingAnUnknownEventIsReportedAsUnknownEvenIfTheRoomIsClosed() {
        app.addClosure(lab.getID(), time(10, 11));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> app.confirmEvent(999, lab.getID(), time(10, 11)));
        assertTrue(e.getMessage().contains("Unknown event"));
    }

    // -------------------------------flagged events keep their commitments----------------------------------

    @Test
    void studentWhoAcceptedAFlaggedEventIsStillBusyThen() {
        Event flagged = scheduledInLab();
        app.addClosure(lab.getID(), time(10, 11));

        Event other = draft();
        app.confirmEvent(other.getID(), hall.getID(), time(10, 11));

        // Ava accepted the flagged event, so she can't accept another one at the same time
        assertThrows(IllegalArgumentException.class, () -> app.recordResponse(other.getID(), a, Response.ACCEPTED));
        assertTrue(app.needsReplan(flagged.getID()));
    }

    // -------------------------------speed (NFR-03)----------------------------------

    @Test
    void suggestionsWithClosuresStayUnderTwoSeconds() {
        // 20 invitees, 20 rooms, a 7-day window and 100 existing events, plus closures in every room
        StudentManager.getManager().reset();
        CampusPlanApp big = new CampusPlanApp(new InMemoryDataStore());
        List<Integer> invitees = new java.util.ArrayList<>();
        for (int i = 0; i < 20; i++) {
            int id = big.students().createStudent("Student " + i, "s" + i + "@x.com").getID();
            invitees.add(id);
            for (int d = 0; d < 7; d++)
                big.addAvailability(id, new TimeInterval(DAY.plusDays(d), LocalTime.of(8, 0), LocalTime.of(22, 0)));
        }
        for (int r = 1; r <= 20; r++) {
            big.rooms().addRoom(r, "Room " + r, 30, Set.of());
            for (int d = 0; d < 7; d++)
                big.addClosure(r, new TimeInterval(DAY.plusDays(d), LocalTime.of(8, 0), LocalTime.of(9, 0)));
        }
        for (int e = 0; e < 100; e++) {
            Event booked = big.createDraft(new EventDraft("Booked " + e, invitees.subList(0, 2), DAY, DAY.plusDays(6), 30, Set.of(), 2));
            int room = 1 + e % 20;
            int day = (e / 20) % 7;
            big.confirmEvent(booked.getID(), room, new TimeInterval(DAY.plusDays(day), LocalTime.of(12, 0), LocalTime.of(12, 30)));
        }
        Event event = big.createDraft(new EventDraft("Big", invitees, DAY, DAY.plusDays(6), 60, Set.of(), 2));

        for (int run = 0; run < 10; run++) {
            long start = System.nanoTime();
            SuggestionResult result = big.suggest(event.getID());
            long millis = (System.nanoTime() - start) / 1_000_000;
            assertTrue(millis < 2000, "run " + run + " took " + millis + " ms");
            assertFalse(result.suggestions().isEmpty());
        }
    }

    // -------------------------------saving and loading----------------------------------

    @Test
    void closuresAndFlagsSurviveARestart(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        StudentManager.getManager().reset();
        CampusPlanApp saver = new CampusPlanApp(new JsonFileDataStore(file));
        int ann = saver.students().createStudent("Ann", "ann@x.com").getID();
        int bo = saver.students().createStudent("Bo", "bo@x.com").getID();
        Room room = saver.rooms().addRoom(1, "Lab", 10, Set.of());
        saver.addAvailability(ann, time(8, 22));
        saver.addAvailability(bo, time(8, 22));
        Event event = saver.createDraft(new EventDraft("Talk", List.of(ann, bo), DAY, DAY, 60, Set.of(), 2));
        saver.confirmEvent(event.getID(), room.getID(), time(10, 11));
        saver.recordResponse(event.getID(), ann, Response.ACCEPTED);
        saver.addClosure(room.getID(), time(9, 11));
        saver.addClosure(room.getID(), time(10, 12));
        saver.save();

        StudentManager.getManager().reset();
        CampusPlanApp reloaded = new CampusPlanApp(new JsonFileDataStore(file));
        assertTrue(reloaded.load());

        assertEquals(List.of(new RoomClosure(1, time(9, 11)), new RoomClosure(1, time(10, 12))), reloaded.closures().getAll());
        assertTrue(reloaded.needsReplan(event.getID()));
        Event loaded = reloaded.events().getEvent(event.getID()).orElseThrow();
        assertEquals(EventStatus.SCHEDULED, loaded.getStatus());
        assertEquals(Response.ACCEPTED, loaded.getResponses().get(ann));
    }

    @Test
    void fileWithoutAClosuresSectionLoadsWithNoClosures(@TempDir Path dir) throws Exception {
        // The P2 sample file was saved before closures existed
        Path file = dir.resolve("p2.json");
        Files.copy(Path.of("sample-data", "seed-data.json"), file);
        assertFalse(Files.readString(file).contains("closures"));

        StudentManager.getManager().reset();
        CampusPlanApp loaded = new CampusPlanApp(new JsonFileDataStore(file));
        assertTrue(loaded.load());
        assertTrue(loaded.closures().isEmpty());
        assertTrue(loaded.flaggedEvents().isEmpty());
    }

    @Test
    void closureForAnUnknownRoomInTheFileIsRejected(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        CampusPlanApp saver = new CampusPlanApp(new JsonFileDataStore(file));
        saver.rooms().addRoom(1, "Lab", 10, Set.of());
        saver.addClosure(1, time(9, 11));
        saver.save();
        String text = Files.readString(file).replace("\"roomId\" : 1", "\"roomId\" : 7");
        Files.writeString(file, text);

        StudentManager.getManager().reset();
        CampusPlanApp loaded = new CampusPlanApp(new JsonFileDataStore(file));
        assertThrows(com.team9.storage.StorageException.class, loaded::load);
        assertEquals(text, Files.readString(file), "the file was not changed");
        assertTrue(loaded.isEmpty());
    }

    @Test
    void duplicateOrBadClosuresInTheFileAreRejected(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        StudentManager.getManager().reset();
        CampusPlanApp saver = new CampusPlanApp(new JsonFileDataStore(file));
        saver.rooms().addRoom(1, "Lab", 10, Set.of());
        saver.addClosure(1, time(9, 11));
        saver.addClosure(1, time(13, 14));
        saver.save();
        String saved = Files.readString(file);

        // The same closure twice
        String duplicate = saved.replace("\"start\" : \"13:00:00\"", "\"start\" : \"09:00:00\"").replace("\"end\" : \"14:00:00\"", "\"end\" : \"11:00:00\"");
        Files.writeString(file, duplicate);
        StudentManager.getManager().reset();
        assertThrows(com.team9.storage.StorageException.class, new CampusPlanApp(new JsonFileDataStore(file))::load);
        assertEquals(duplicate, Files.readString(file));

        // A time that breaks the interval rules
        String offStep = saved.replace("\"start\" : \"13:00:00\"", "\"start\" : \"13:15:00\"");
        Files.writeString(file, offStep);
        StudentManager.getManager().reset();
        assertThrows(com.team9.storage.StorageException.class, new CampusPlanApp(new JsonFileDataStore(file))::load);
        assertEquals(offStep, Files.readString(file));
    }

    @Test
    void emptyFileIsReportedAndNotOverwritten(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        Files.writeString(file, "");
        StudentManager.getManager().reset();
        CampusPlanApp loaded = new CampusPlanApp(new JsonFileDataStore(file));
        assertThrows(com.team9.storage.StorageException.class, loaded::load);
        assertThrows(com.team9.storage.StorageException.class, loaded::save);
        assertEquals("", Files.readString(file));
    }
}
