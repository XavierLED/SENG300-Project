import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
 
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import com.team9.room.RoomFeature;
import com.team9.storage.AppData;
import com.team9.storage.AppData.EventData;
import com.team9.storage.AppData.RoomData;
import com.team9.storage.AppData.StudentData;
import com.team9.storage.InMemoryDataStore;
import com.team9.storage.JsonFileDataStore;
import com.team9.storage.StorageException;
import com.team9.student.StudentManager;
import com.team9.time.TimeInterval;
 
/**
 * Integration tests for CampusPlanApp: saving, reloading and the failure paths (FR-03, NFR-02, NFR-05).
 * StudentManager is a singleton, so it is reset before and after every test.
 * CampusPlanAppTest
 */
public class CampusPlanAppTest {
    private static final LocalDate START = LocalDate.of(2026, 11, 2);
 
    @BeforeEach
    void resetBefore() {
        StudentManager.getManager().reset();
    }
 
    @AfterEach
    void resetAfter() {
        StudentManager.getManager().reset();
    }
 
    private static EventDraft plan(int a, int b) {
        return new EventDraft("Study", List.of(a, b), START, START.plusDays(1), 60, Set.of(), 2);
    }
 
    /** A 60 minute slot, matching plan() */
    private static TimeInterval slot() {
        return new TimeInterval(START, LocalTime.of(9, 0), LocalTime.of(10, 0));
    }
 
    private static Map<Integer, Response> responses(int a, Response ra, int b, Response rb) {
        Map<Integer, Response> map = new LinkedHashMap<>();
        map.put(a, ra);
        map.put(b, rb);
        return map;
    }
 
    private static AppData emptyData() {
        return new AppData(AppData.CURRENT_VERSION, List.of(), List.of(), List.of(), List.of());
    }
 
    // ----------------------------------------------------------------- round trip
 
    @Test
    void fullRoundTripThroughARealFilePreservesIdsAndState(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        CampusPlanApp app = new CampusPlanApp(new JsonFileDataStore(file));
 
        int ann = app.students().createStudent("Ann Lee", "ann@x.com").getID();
        int bo = app.students().createStudent("Bo Chan", "bo@x.com").getID();
        Room lab = app.rooms().addRoom(1, "Lab", 10, Set.of(RoomFeature.WHITEBOARD));
        TimeInterval nine = new TimeInterval(START, LocalTime.of(9, 0), LocalTime.of(11, 0));
        app.availability().addInterval(ann, nine);
 
        EventDraft plan = plan(ann, bo);
        Event drafted = app.events().createDraft(plan);   // id 1
        app.events().restoreEvent(5, plan, EventStatus.DRAFT,
                responses(ann, Response.ACCEPTED, bo, Response.DECLINED), null, null);
        app.events().restoreEvent(7, plan, EventStatus.SCHEDULED,
                responses(ann, Response.PENDING, bo, Response.PENDING), lab, slot());
        app.save();
 
        // Simulate a restart: the student singleton is cleared and a brand new app loads the file
        StudentManager.getManager().reset();
        CampusPlanApp reloaded = new CampusPlanApp(new JsonFileDataStore(file));
        assertTrue(reloaded.load());
 
        assertEquals("Ann Lee", reloaded.students().getStudent(ann).getName());
        assertEquals("bo@x.com", reloaded.students().getStudent(bo).getEmail());
        assertEquals(lab, reloaded.rooms().getRoom(1).orElseThrow());
        assertEquals(Set.of(RoomFeature.WHITEBOARD), reloaded.rooms().getRoom(1).orElseThrow().getFeatures());
        assertEquals(List.of(nine), reloaded.availability().get(ann).intervals());
        assertTrue(reloaded.availability().get(bo).isEmpty());
 
        assertEquals(List.of(1, 5, 7), reloaded.events().getAll().stream().map(Event::getID).toList());
        assertEquals(plan, reloaded.events().getEvent(drafted.getID()).orElseThrow().getPlan());
        Event answered = reloaded.events().getEvent(5).orElseThrow();
        assertEquals(Response.ACCEPTED, answered.getResponses().get(ann));
        assertEquals(Response.DECLINED, answered.getResponses().get(bo));
        Event scheduled = reloaded.events().getEvent(7).orElseThrow();
        assertEquals(EventStatus.SCHEDULED, scheduled.getStatus());
        assertEquals(lab, scheduled.getRoom().orElseThrow());
        assertEquals(slot(), scheduled.getScheduled().orElseThrow());
    }
 
    @Test
    void newEventIdsAfterLoadDoNotCollideWithSavedOnes() throws Exception {
        InMemoryDataStore store = new InMemoryDataStore();
        CampusPlanApp app = new CampusPlanApp(store);
        int a = app.students().createStudent("Ann", "ann@x.com").getID();
        int b = app.students().createStudent("Bo", "bo@x.com").getID();
        app.events().restoreEvent(7, plan(a, b), EventStatus.DRAFT,
                responses(a, Response.PENDING, b, Response.PENDING), null, null);
        app.save();
 
        StudentManager.getManager().reset();
        CampusPlanApp reloaded = new CampusPlanApp(store);
        reloaded.load();
 
        assertEquals(8, reloaded.events().createDraft(plan(a, b)).getID());
    }
 
    // ------------------------------------------------------------ missing / empty
 
    @Test
    void loadWithNothingSavedReturnsFalseAndStaysEmpty(@TempDir Path dir) throws Exception {
        CampusPlanApp app = new CampusPlanApp(new JsonFileDataStore(dir.resolve("data.json")));
        assertFalse(app.load());
        assertTrue(app.isEmpty());
    }
 
    @Test
    void loadIntoANonEmptyApplicationIsRejected() throws Exception {
        CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore(emptyData()));
        app.students().createStudent("Ann", "ann@x.com");
        assertThrows(IllegalStateException.class, app::load);
    }
 
    // ------------------------------------------------------------------- corrupt data
 
    @Test
    void corruptFileBlocksSavingAndIsNeverOverwritten(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("data.json");
        Files.writeString(file, "{ this is not json");
        CampusPlanApp app = new CampusPlanApp(new JsonFileDataStore(file));
 
        assertThrows(StorageException.class, app::load);
        assertThrows(StorageException.class, app::save);
 
        assertEquals("{ this is not json", Files.readString(file));
    }
 
    @Test
    void inconsistentDataIsRejectedAndLeavesTheApplicationEmpty() {
        // The event is SCHEDULED in room 9, but only room 1 exists
        AppData bad = new AppData(AppData.CURRENT_VERSION,
                List.of(new StudentData(1, "Ann", "ann@x.com"), new StudentData(2, "Bo", "bo@x.com")),
                List.of(new RoomData(1, "Lab", 10, List.of())),
                List.of(),
                List.of(new EventData(1, plan(1, 2), EventStatus.SCHEDULED,
                        responses(1, Response.PENDING, 2, Response.PENDING), 9, slot())));
        CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore(bad));
 
        assertThrows(StorageException.class, app::load);
 
        // Students were imported before the failure, they must have been rolled back
        assertTrue(app.isEmpty());
        assertTrue(app.students().getAll().isEmpty());
    }
 
    @Test
    void duplicateStudentIdsInSavedDataAreRejectedAndNothingIsLoaded() {
        AppData bad = new AppData(AppData.CURRENT_VERSION,
                List.of(new StudentData(1, "Ann", "ann@x.com"), new StudentData(1, "Bo", "bo@x.com")),
                List.of(), List.of(), List.of());
        CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore(bad));
 
        assertThrows(StorageException.class, app::load);
 
        assertTrue(app.students().getAll().isEmpty());
    }
 
    @Test
    void roomWithAnInvalidCapacityInSavedDataIsRejected() {
        AppData bad = new AppData(AppData.CURRENT_VERSION, List.of(),
                List.of(new RoomData(1, "Lab", 0, List.of())), List.of(), List.of());
        CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore(bad));
 
        assertThrows(StorageException.class, app::load);
 
        assertTrue(app.isEmpty());
    }
 
    // ------------------------------------------------------------------------- seed
 
    @Test
    void loadSeedFillsAnEmptyApplicationOnly() throws Exception {
        AppData seed = new AppData(AppData.CURRENT_VERSION,
                List.of(new StudentData(1, "Ann", "ann@x.com"), new StudentData(2, "Bo", "bo@x.com")),
                List.of(new RoomData(1, "Lab", 10, List.of(RoomFeature.PROJECTOR))), List.of(), List.of());
        InMemoryDataStore seedStore = new InMemoryDataStore(seed);
        CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore());
 
        app.loadSeed(seedStore);
 
        assertEquals(2, app.students().getAll().size());
        assertEquals(1, app.rooms().getAll().size());
        assertThrows(IllegalStateException.class, () -> app.loadSeed(seedStore));
    }
 
    @Test
    void missingSeedIsReportedAndDoesNotBlockSaving() throws Exception {
        CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore());
 
        assertThrows(StorageException.class, () -> app.loadSeed(new InMemoryDataStore()));
 
        app.save();   // still allowed, nothing unreadable would be overwritten
    }
}