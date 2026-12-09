import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.team9.app.CampusPlanApp;
import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventStatus;
import com.team9.event.ReplanRecord;
import com.team9.event.Response;
import com.team9.room.Room;
import com.team9.room.RoomFeature;
import com.team9.scheduling.ReplacementPreview;
import com.team9.scheduling.SuggestionResult;
import com.team9.storage.AppData;
import com.team9.storage.InMemoryDataStore;
import com.team9.storage.JsonFileDataStore;
import com.team9.storage.StorageException;
import com.team9.student.StudentManager;
import com.team9.time.TimeInterval;

/**
 * Integration tests for saving and loading the rescheduling history (FR-10 / CR-02) and for loading a P2 file (CR-01):
 * history survives a save and restart, a P2 file loads with empty history and no manual edits, the original is backed up
 * before the first upgraded save, and undo/redo of a replacement works through the app, including after a restart.
 * Ava, Ben and Cam are invited to a 60 minute whiteboard event (minimum 2) scheduled in the Lab on DAY 10:00.
 * They are free all day on DAY and DAY+1.
 * ReplanStorageTest
 */
public class ReplanStorageTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 14);
    private static final Path P2_SAMPLE = Path.of("sample-data", "seed-data.json");
    private CampusPlanApp app;
    private Room lab, hall;
    private int ava, ben, cam;
    private Event event;

    @BeforeEach
    void setup() {
        StudentManager.getManager().reset();
        app = new CampusPlanApp(new InMemoryDataStore());
        buildScenario(app);
    }

    @AfterEach
    void cleanup() {
        StudentManager.getManager().reset();
    }

    // Fills the given app with students, two rooms, and the event scheduled in the Lab. Keeps handles to them in the fields.
    private void buildScenario(CampusPlanApp target) {
        app = target;
        ava = app.students().createStudent("Ava", "ava@x.com").getID();
        ben = app.students().createStudent("Ben", "ben@x.com").getID();
        cam = app.students().createStudent("Cam", "cam@x.com").getID();
        lab = app.rooms().addRoom(1, "Lab", 10, Set.of(RoomFeature.WHITEBOARD));
        hall = app.rooms().addRoom(2, "Hall", 10, Set.of(RoomFeature.WHITEBOARD));
        for (int id : List.of(ava, ben, cam)) {
            app.addAvailability(id, new TimeInterval(DAY, LocalTime.of(8, 0), LocalTime.of(22, 0)));
            app.addAvailability(id, new TimeInterval(DAY.plusDays(1), LocalTime.of(8, 0), LocalTime.of(22, 0)));
        }
        event = app.createDraft(new EventDraft("Study", List.of(ava, ben, cam), DAY, DAY.plusDays(1), 60,
                Set.of(RoomFeature.WHITEBOARD), 2));
        app.confirmEvent(event.getID(), lab.getID(), at(DAY, 10));
        app.recordResponse(event.getID(), ava, Response.ACCEPTED);
        app.recordResponse(event.getID(), ben, Response.DECLINED);
    }

    // A new app saving to the given file, filled with the scenario (the student manager is shared, so it is emptied first)
    private CampusPlanApp scenarioOn(Path file) {
        StudentManager.getManager().reset();
        CampusPlanApp fresh = new CampusPlanApp(new JsonFileDataStore(file));
        buildScenario(fresh);
        return fresh;
    }

    private static TimeInterval at(LocalDate date, int startHour) {
        return new TimeInterval(date, LocalTime.of(startHour, 0), LocalTime.of(startHour + 1, 0));
    }

    // Closes the app like a restart would: a new app is built from what the file holds
    private CampusPlanApp restart(Path file) throws StorageException {
        StudentManager.getManager().reset();
        CampusPlanApp reloaded = new CampusPlanApp(new JsonFileDataStore(file));
        assertTrue(reloaded.load());
        return reloaded;
    }

    private static long backupCount(Path folder) throws Exception {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(p -> p.getFileName().toString().endsWith(".bak")).count();
        }
    }

    // ------------------------------------------------------------------ history survives save + restart

    @Test
    void historyOfATimeChangeSurvivesSaveAndRestart(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        scenarioOn(file);
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY.plusDays(1), 14));
        app.save();

        CampusPlanApp loaded = restart(file);
        Event back = loaded.events().getEvent(event.getID()).orElseThrow();
        assertEquals(EventStatus.SCHEDULED, back.getStatus());
        assertEquals("Hall", back.getRoom().orElseThrow().getName());
        assertEquals(at(DAY.plusDays(1), 14), back.getScheduled().orElseThrow());
        assertEquals(1, back.getHistory().size());
        ReplanRecord record = back.getHistory().get(0);
        assertEquals("Lab", record.oldRoom().getName());
        assertEquals(at(DAY, 10), record.oldSlot());
        assertEquals("Hall", record.newRoom().getName());
        assertEquals(at(DAY.plusDays(1), 14), record.newSlot());
        assertEquals(Response.ACCEPTED, record.oldResponses().get(ava));
        assertEquals(Response.DECLINED, record.oldResponses().get(ben));
        assertEquals(Response.PENDING, record.oldResponses().get(cam));
        // The date/time changed, so the current responses are all PENDING again and that is what was saved too
        assertEquals(Response.PENDING, back.getResponses().get(ava));
        assertEquals(Response.PENDING, back.getResponses().get(ben));
    }

    @Test
    void historyOfARoomOnlyChangeSurvivesAndKeepsTheResponses(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        scenarioOn(file);
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        app.save();

        Event back = restart(file).events().getEvent(event.getID()).orElseThrow();
        assertEquals("Hall", back.getRoom().orElseThrow().getName());
        assertEquals(Response.ACCEPTED, back.getResponses().get(ava));
        assertEquals(Response.DECLINED, back.getResponses().get(ben));
        assertEquals(1, back.getHistory().size());
        assertFalse(back.getHistory().get(0).timeChanged());
    }

    @Test
    void severalReplacementsKeepTheirOrderAfterARestart(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        scenarioOn(file);
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));                // room only
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY.plusDays(1), 9));     // time only
        app.confirmReplacement(event.getID(), lab.getID(), at(DAY.plusDays(1), 9));      // room only again
        app.save();

        List<ReplanRecord> history = restart(file).events().getEvent(event.getID()).orElseThrow().getHistory();
        assertEquals(3, history.size());
        assertEquals("Lab", history.get(0).oldRoom().getName());
        assertEquals("Hall", history.get(0).newRoom().getName());
        assertEquals(at(DAY.plusDays(1), 9), history.get(1).newSlot());
        assertEquals("Hall", history.get(2).oldRoom().getName());
        assertEquals("Lab", history.get(2).newRoom().getName());
    }

    @Test
    void anEventThatWasNeverReplannedHasEmptyHistoryAfterARestart(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        scenarioOn(file);
        app.save();

        assertTrue(restart(file).events().getEvent(event.getID()).orElseThrow().getHistory().isEmpty());
    }

    @Test
    void aCancelledEventKeepsItsHistoryAfterARestart(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        scenarioOn(file);
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        app.cancelEvent(event.getID());
        app.save();

        Event back = restart(file).events().getEvent(event.getID()).orElseThrow();
        assertEquals(EventStatus.CANCELLED, back.getStatus());
        assertEquals(1, back.getHistory().size());
    }

    @Test
    void theSavedHistoryHoldsRoomIdsNotRoomObjects() throws Exception {
        InMemoryDataStore store = new InMemoryDataStore();
        StudentManager.getManager().reset();
        buildScenario(new CampusPlanApp(store));
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        app.save();

        AppData data = store.load().orElseThrow();
        assertEquals(AppData.CURRENT_VERSION, data.formatVersion());
        AppData.EventData saved = data.events().get(0);
        assertEquals(1, saved.history().size());
        assertEquals(lab.getID(), saved.history().get(0).oldRoomId());
        assertEquals(hall.getID(), saved.history().get(0).newRoomId());
    }

    // ------------------------------------------------------------------ P2 files

    @Test
    void aP2FileLoadsWithEmptyHistoryNoClosuresAndNoManualEdits(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("p2.json");
        Files.copy(P2_SAMPLE, file);
        String before = Files.readString(file);
        assertTrue(before.contains("\"formatVersion\": 1"), "the sample really is a P2 (version 1) file");
        assertFalse(before.contains("history"));

        StudentManager.getManager().reset();
        JsonFileDataStore store = new JsonFileDataStore(file);
        CampusPlanApp loaded = new CampusPlanApp(store);
        assertTrue(loaded.load());

        assertEquals(3, loaded.events().getAll().size());
        for (Event e : loaded.events().getAll())
            assertTrue(e.getHistory().isEmpty(), "event " + e.getID() + " has no history");
        assertTrue(loaded.closures().isEmpty());
        assertEquals(1, store.migratedFromVersion());
        assertEquals(before, Files.readString(file), "loading does not touch the file");
    }

    @Test
    void aP2FileKeepsEveryIdAndResponse(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("p2.json");
        Files.copy(P2_SAMPLE, file);

        CampusPlanApp loaded = restart(file);
        assertEquals(12, loaded.students().getAll().size());
        assertEquals(6, loaded.rooms().getAll().size());
        Event workshop = loaded.events().getEvent(2).orElseThrow();
        assertEquals(EventStatus.SCHEDULED, workshop.getStatus());
        assertEquals("Birch Studio", workshop.getRoom().orElseThrow().getName());
        assertEquals(Response.ACCEPTED, workshop.getResponses().get(6));
        assertEquals(Response.DECLINED, workshop.getResponses().get(9));
        assertEquals(Response.PENDING, workshop.getResponses().get(8));
    }

    @Test
    void aFileWithNoFormatVersionIsTreatedAsP2(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("old.json");
        Files.writeString(file, Files.readString(P2_SAMPLE).replace("\"formatVersion\": 1,", ""));
        assertFalse(Files.readString(file).contains("formatVersion"));

        JsonFileDataStore store = new JsonFileDataStore(file);
        CampusPlanApp loaded = new CampusPlanApp(store);
        StudentManager.getManager().reset();
        assertTrue(loaded.load());
        assertEquals(3, loaded.events().getAll().size());
        assertEquals(1, store.migratedFromVersion());
    }

    @Test
    void aCurrentFileIsNotReportedAsMigrated(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        scenarioOn(file);
        app.save();

        StudentManager.getManager().reset();
        JsonFileDataStore store = new JsonFileDataStore(file);
        assertTrue(new CampusPlanApp(store).load());
        assertEquals(0, store.migratedFromVersion());
    }

    // ------------------------------------------------------------------ backup before the first migrated save

    @Test
    void theFirstSaveAfterAnUpgradeBacksUpTheOriginalFileOnce(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        Files.copy(P2_SAMPLE, file);
        byte[] original = Files.readAllBytes(file);

        CampusPlanApp loaded = restart(file);
        assertEquals(1, backupCount(dir), "Loading implicitly upgrades our file, a backup must be made.");
        loaded.save();

        Path backup = dir.resolve("data.json.v1.bak");
        assertTrue(Files.exists(backup));
        assertTrue(java.util.Arrays.equals(original, Files.readAllBytes(backup)), "the backup is the original, byte for byte");
        String upgraded = Files.readString(file);
        assertTrue(upgraded.contains("\"formatVersion\" : " + AppData.CURRENT_VERSION));
        assertTrue(upgraded.contains("\"history\""));

        // Later saves are of a current file, so no second backup appears and the first one is not replaced
        loaded.addAvailability(0, new TimeInterval(DAY, LocalTime.of(9, 0), LocalTime.of(10, 0)));
        loaded.save();
        loaded.save();
        assertEquals(1, backupCount(dir));
        assertTrue(java.util.Arrays.equals(original, Files.readAllBytes(backup)));
    }

    @Test
    void theUpgradedFileLoadsAgainWithTheSameData(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        Files.copy(P2_SAMPLE, file);
        restart(file).save();

        CampusPlanApp again = restart(file);
        assertEquals(3, again.events().getAll().size());
        assertEquals(Response.ACCEPTED, again.events().getEvent(2).orElseThrow().getResponses().get(6));
        assertTrue(again.events().getEvent(2).orElseThrow().getHistory().isEmpty());
    }

    @Test
    void anExistingBackupWithDifferentContentIsNeverOverwritten(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        Files.copy(P2_SAMPLE, file);
        Path earlier = dir.resolve("data.json.v1.bak");
        Files.writeString(earlier, "an older backup the user made");

        restart(file).save();

        assertEquals("an older backup the user made", Files.readString(earlier));
        assertTrue(Files.exists(dir.resolve("data.json.v1.1.bak")), "the new backup got a numbered name");
        assertEquals(Files.readString(P2_SAMPLE), Files.readString(dir.resolve("data.json.v1.1.bak")));
    }

    @Test
    void ifTheBackupCannotBeMadeTheOriginalIsNotReplaced(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        Files.copy(P2_SAMPLE, file);
        byte[] original = Files.readAllBytes(file);
        // A folder where the backup would go, so the copy fails
        Path blocker = dir.resolve("data.json.v1.bak");
        Files.createDirectory(blocker);
        Files.writeString(blocker.resolve("keep.txt"), "x");
        assertThrows(StorageException.class, ()->restart(file));
        assertTrue(java.util.Arrays.equals(original, Files.readAllBytes(file)), "the original was not replaced");
        try (Stream<Path> leftovers = Files.list(dir)) {
            assertEquals(0, leftovers.filter(p -> p.getFileName().toString().endsWith(".tmp")).count(), "no temp file is left behind");
        }
    }

    @Test
    void aBrokenP2FileGivesAnErrorAndIsNeitherChangedNorBackedUp(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        String broken = Files.readString(P2_SAMPLE).replace("\"students\": [", "\"students\": [ {\"id\": 0}, ");
        Files.writeString(file, broken);

        StudentManager.getManager().reset();
        CampusPlanApp loaded = new CampusPlanApp(new JsonFileDataStore(file));
        assertThrows(StorageException.class, loaded::load);
        assertEquals(broken, Files.readString(file), "the file was not changed");
        assertThrows(StorageException.class, loaded::save, "saving stays blocked so the file can't be overwritten");
        assertEquals(broken, Files.readString(file));
        assertEquals(0, backupCount(dir));
    }
    @Test
    void aP2FileBrokenAfterLoadIsStillBackedUpOnSave(@TempDir Path dir) throws Exception{
        Path file = dir.resolve("data.json");
        String content = Files.readString(P2_SAMPLE);
        String corrupted = content.replace("{", "invalid");
        Files.writeString(file, content);

        StudentManager.getManager().reset();
        CampusPlanApp loaded = new CampusPlanApp(new JsonFileDataStore(file));
        loaded.load();
        Files.writeString(file, corrupted);
        loaded.save();
        assertEquals(1, backupCount(dir));
    }

    @Test
    void aFileFromANewerProgramIsRejectedAndNotChanged(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        String future = Files.readString(P2_SAMPLE).replace("\"formatVersion\": 1", "\"formatVersion\": 99");
        Files.writeString(file, future);

        StorageException error = assertThrows(StorageException.class, () -> new JsonFileDataStore(file).load());
        assertTrue(error.getMessage().contains("99"), "the message names the version");
        assertEquals(future, Files.readString(file));
    }

    @Test
    void versionZeroIsRejected(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        Files.writeString(file, Files.readString(P2_SAMPLE).replace("\"formatVersion\": 1", "\"formatVersion\": 0"));
        assertThrows(StorageException.class, () -> new JsonFileDataStore(file).load());
    }

    // ------------------------------------------------------------------ damaged history in a file

    @Test
    void historyThatUsesAnUnknownRoomIsRejectedAndTheFileIsNotChanged(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        scenarioOn(file);
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        app.save();
        String damaged = Files.readString(file).replace("\"oldRoomId\" : 1", "\"oldRoomId\" : 77");
        assertTrue(damaged.contains("77"));
        Files.writeString(file, damaged);

        StudentManager.getManager().reset();
        CampusPlanApp loaded = new CampusPlanApp(new JsonFileDataStore(file));
        assertThrows(StorageException.class, loaded::load);
        assertTrue(loaded.isEmpty(), "nothing was half loaded");
        assertEquals(damaged, Files.readString(file));
    }

    @Test
    void historyThatDoesNotEndWhereTheEventIsIsRejected(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        scenarioOn(file);
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        app.save();
        // The event says it is in room 2 (Hall), the history says it moved to room 1 (Lab)
        String damaged = Files.readString(file).replace("\"newRoomId\" : 2", "\"newRoomId\" : 1");
        Files.writeString(file, damaged);

        StudentManager.getManager().reset();
        assertThrows(StorageException.class, () -> new CampusPlanApp(new JsonFileDataStore(file)).load());
        assertEquals(damaged, Files.readString(file));
    }

    // ------------------------------------------------------------------ undo / redo through the app

    @Test
    void undoRestoresThePreviousPlanResponsesAndHistoryAsOneStepAndRedoAppliesItAgain() {
        Map<Integer, Response> responsesBefore = Map.copyOf(event.getResponses());
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY.plusDays(1), 14));
        assertEquals(1, event.getHistory().size());
        assertEquals(Response.PENDING, event.getResponses().get(ava));

        assertTrue(app.undo().contains("Replan event"), "the undo menu names the change");
        assertEquals("Lab", event.getRoom().orElseThrow().getName());
        assertEquals(at(DAY, 10), event.getScheduled().orElseThrow());
        assertEquals(responsesBefore, Map.copyOf(event.getResponses()));
        assertTrue(event.getHistory().isEmpty());

        assertTrue(app.redo().contains("Replan event"));
        assertEquals("Hall", event.getRoom().orElseThrow().getName());
        assertEquals(at(DAY.plusDays(1), 14), event.getScheduled().orElseThrow());
        assertEquals(Response.PENDING, event.getResponses().get(ava));
        assertEquals(1, event.getHistory().size());
    }

    @Test
    void aNewChangeAfterUndoClearsRedoForAReplacement() {
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        app.undo();
        assertTrue(app.nextRedo().isPresent());
        app.recordResponse(event.getID(), cam, Response.ACCEPTED);
        assertTrue(app.nextRedo().isEmpty());
    }

    @Test
    void aFailedReplacementIsNotRecordedAndChangesNothing() {
        Map<Integer, Response> before = Map.copyOf(event.getResponses());
        String undoBefore = app.nextUndo().orElseThrow();
        // The Lab at 10:00 is the event's current room and time
        assertThrows(IllegalStateException.class, () -> app.confirmReplacement(event.getID(), lab.getID(), at(DAY, 10)));
        assertEquals(undoBefore, app.nextUndo().orElseThrow(), "nothing new in the history");
        assertEquals(before, Map.copyOf(event.getResponses()));
        assertTrue(event.getHistory().isEmpty());
    }

    @Test
    void savingAfterUndoSavesTheRestoredStateWithEmptyHistory(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        scenarioOn(file);
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY.plusDays(1), 14));
        app.save();
        assertEquals(1, restart(file).events().getEvent(event.getID()).orElseThrow().getHistory().size());

        // Back to the session that did the replacement
        StudentManager.getManager().reset();
        CampusPlanApp session = new CampusPlanApp(new JsonFileDataStore(file));
        assertTrue(session.load());
        session.confirmReplacement(event.getID(), lab.getID(), at(DAY.plusDays(1), 14));
        session.undo();
        session.save();

        Event back = restart(file).events().getEvent(event.getID()).orElseThrow();
        assertEquals("Hall", back.getRoom().orElseThrow().getName());
        assertEquals(1, back.getHistory().size(), "the undone replacement is not in the saved history");
    }

    @Test
    void undoStillWorksWhenAClosureWasAddedMeanwhileAndTheRestoredPlanIsFlagged() {
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        assertFalse(app.needsReplan(event.getID()));
        app.addClosure(lab.getID(), at(DAY, 10));      // the Lab (the old room) closes after the move
        assertFalse(app.needsReplan(event.getID()), "the event is in the Hall now");

        app.undo();                                      // undoes the closure first
        app.undo();                                      // then the replacement
        assertEquals("Lab", event.getRoom().orElseThrow().getName());
        app.redo();
        app.redo();
        assertEquals("Hall", event.getRoom().orElseThrow().getName());
        assertEquals(1, event.getHistory().size());
    }

    @Test
    void aRestoredPlanInAClosedRoomIsFlaggedAgain() {
        app.confirmReplacement(event.getID(), hall.getID(), at(DAY, 10));
        app.undo();
        app.addClosure(lab.getID(), at(DAY, 10));
        assertTrue(app.needsReplan(event.getID()));
        assertEquals(List.of(event), app.flaggedEvents());
    }

    // ------------------------------------------------------------------ the whole demo through the app

    @Test
    void theDemoScenarioWorksOnTheP2SampleAndSurvivesARestart(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        Files.copy(P2_SAMPLE, file);
        CampusPlanApp demo = restart(file);

        // Add a closure on Birch Studio (room 5) during the Intro to Git Workshop (event 2)
        TimeInterval closed = new TimeInterval(LocalDate.of(2026, 11, 5), LocalTime.of(14, 0), LocalTime.of(15, 30));
        demo.addClosure(5, closed);
        assertEquals(List.of(2), demo.flaggedEvents().stream().map(Event::getID).toList());

        // Preview alternatives, and cancelling a preview changes nothing
        SuggestionResult options = demo.replacementOptions(2);
        assertFalse(options.isEmpty());
        var pick = options.suggestions().get(0);
        ReplacementPreview preview = demo.previewReplacement(2, pick.room().getID(), pick.slot());
        assertEquals(pick.slot(), preview.newSlot());
        Event workshop = demo.events().getEvent(2).orElseThrow();
        assertEquals(Response.ACCEPTED, workshop.getResponses().get(6));
        assertEquals(closed, workshop.getScheduled().orElseThrow());
        assertTrue(workshop.getHistory().isEmpty());

        // Confirm, then undo and redo
        demo.confirmReplacement(2, pick.room().getID(), pick.slot());
        assertFalse(demo.needsReplan(2));
        assertEquals(Response.PENDING, workshop.getResponses().get(6));
        assertEquals(1, workshop.getHistory().size());
        demo.undo();
        assertEquals(closed, workshop.getScheduled().orElseThrow());
        assertEquals(Response.ACCEPTED, workshop.getResponses().get(6));
        assertTrue(demo.needsReplan(2), "the restored plan needs replanning again");
        demo.redo();
        assertEquals(pick.slot(), workshop.getScheduled().orElseThrow());

        // Save, restart: closures, history and responses all come back
        demo.save();
        assertTrue(Files.exists(dir.resolve("data.json.v1.bak")));
        CampusPlanApp restarted = restart(file);
        Event back = restarted.events().getEvent(2).orElseThrow();
        assertEquals(pick.slot(), back.getScheduled().orElseThrow());
        assertEquals(1, back.getHistory().size());
        assertEquals(Response.ACCEPTED, back.getHistory().get(0).oldResponses().get(6));
        assertEquals(Response.PENDING, back.getResponses().get(6));
        assertEquals(1, restarted.closures().getAll().size());
    }
}
