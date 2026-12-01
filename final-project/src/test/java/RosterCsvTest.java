import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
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
import com.team9.event.EventManager;
import com.team9.event.EventStatus;
import com.team9.event.Response;
import com.team9.export.RosterCsv;
import com.team9.room.Room;
import com.team9.room.RoomCatalogue;
import com.team9.storage.InMemoryDataStore;
import com.team9.student.Student;
import com.team9.student.StudentManager;
import com.team9.time.TimeInterval;

/**
 * Tests the roster CSV export (FR-07): the header, one row per invitee, quoting of commas,
 * quotes and line breaks, UTF-8 output, and failed exports that leave files alone.
 * StudentManager is a singleton, so it is reset before and after every test.
 * RosterCsvTest
 */
public class RosterCsvTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);
    private static final String CRLF = "\r\n";
    private final StudentManager students = StudentManager.getManager();

    @TempDir
    Path tempDir;

    @BeforeEach
    void resetBefore() {
        students.reset();
    }

    @AfterEach
    void resetAfter() {
        students.reset();
    }

    /** A draft event inviting the given students, built with its own manager */
    private Event draftFor(Student... invitees) {
        List<Integer> ids = Arrays.stream(invitees).map(Student::getID).toList();
        EventManager manager = new EventManager(id -> students.getStudent(id) != null);
        return manager.createDraft(new EventDraft("Study", ids, DAY, DAY, 60, Set.of(), 2));
    }

    // ------------------------------------------------------------------ escape

    @Test
    void plainValuesAreNotQuoted() {
        assertEquals("Ada Lovelace", RosterCsv.escape("Ada Lovelace"));
        assertEquals("ada@uni.ca", RosterCsv.escape("ada@uni.ca"));
        assertEquals("", RosterCsv.escape(""));
    }

    @Test
    void aValueWithACommaIsQuoted() {
        assertEquals("\"Lee, Sam\"", RosterCsv.escape("Lee, Sam"));
    }

    @Test
    void quotesInsideAValueAreDoubledAndTheValueIsQuoted() {
        assertEquals("\"Sam \"\"The Man\"\" Lee\"", RosterCsv.escape("Sam \"The Man\" Lee"));
        assertEquals("\"\"\"\"", RosterCsv.escape("\""));
    }

    @Test
    void lineBreaksAreKeptInsideQuotes() {
        assertEquals("\"line1\nline2\"", RosterCsv.escape("line1\nline2"));
        assertEquals("\"line1\r\nline2\"", RosterCsv.escape("line1\r\nline2"));
        assertEquals("\"line1\rline2\"", RosterCsv.escape("line1\rline2"));
    }

    @Test
    void aValueWithEverySpecialCharacterIsQuotedOnce() {
        assertEquals("\"a,\"\"b\"\"\nc\"", RosterCsv.escape("a,\"b\"\nc"));
    }

    @Test
    void escapingNullIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> RosterCsv.escape(null));
    }

    // ------------------------------------------------------------------ build

    @Test
    void theFirstLineIsTheRequiredHeader() {
        Event event = draftFor(students.createStudent("Ada", "ada@uni.ca"), students.createStudent("Bo", "bo@uni.ca"));

        String csv = RosterCsv.build(event, students::getStudent);

        assertTrue(csv.startsWith("student_id,name,email,response" + CRLF));
    }

    @Test
    void thereIsOneRowPerInviteeInInviteOrderWithTheirResponse() {
        Student bo = students.createStudent("Bo", "bo@uni.ca");
        Student ada = students.createStudent("Ada", "ada@uni.ca");
        Student cy = students.createStudent("Cy", "cy@uni.ca");
        // Invited in the order cy, ada, bo, which is not ID order
        Event event = draftFor(cy, ada, bo);

        String csv = RosterCsv.build(event, students::getStudent);

        String expected = "student_id,name,email,response" + CRLF
                + cy.getID() + ",Cy,cy@uni.ca,PENDING" + CRLF
                + ada.getID() + ",Ada,ada@uni.ca,PENDING" + CRLF
                + bo.getID() + ",Bo,bo@uni.ca,PENDING" + CRLF;
        assertEquals(expected, csv);
    }

    @Test
    void everyResponseTypeIsWrittenAsItsName() {
        Student a = students.createStudent("A", "a@uni.ca");
        Student b = students.createStudent("B", "b@uni.ca");
        Student c = students.createStudent("C", "c@uni.ca");
        Map<Integer, Response> responses = new LinkedHashMap<>();
        responses.put(a.getID(), Response.ACCEPTED);
        responses.put(b.getID(), Response.DECLINED);
        responses.put(c.getID(), Response.PENDING);
        EventManager manager = new EventManager(id -> students.getStudent(id) != null);
        Room room = new RoomCatalogue().addRoom(1, "Lab", 10, Set.of());
        Event event = manager.restoreEvent(1,
                new EventDraft("Study", List.of(a.getID(), b.getID(), c.getID()), DAY, DAY, 60, Set.of(), 2),
                EventStatus.SCHEDULED, responses, room, new TimeInterval(DAY, LocalTime.of(9, 0), LocalTime.of(10, 0)));

        String[] lines = RosterCsv.build(event, students::getStudent).split(CRLF);

        assertEquals(a.getID() + ",A,a@uni.ca,ACCEPTED", lines[1]);
        assertEquals(b.getID() + ",B,b@uni.ca,DECLINED", lines[2]);
        assertEquals(c.getID() + ",C,c@uni.ca,PENDING", lines[3]);
    }

    @Test
    void namesAndEmailsWithSpecialCharactersAreQuotedInTheRow() {
        Student comma = students.createStudent("Lee, Sam", "sam@uni.ca");
        Student quote = students.createStudent("Jo \"JJ\" Park", "o\"neil,x@uni.ca");
        Student lineBreak = students.createStudent("Two\nLines", "two@uni.ca");
        Event event = draftFor(comma, quote, lineBreak);

        String csv = RosterCsv.build(event, students::getStudent);

        assertTrue(csv.contains(comma.getID() + ",\"Lee, Sam\",sam@uni.ca,PENDING" + CRLF));
        assertTrue(csv.contains(quote.getID() + ",\"Jo \"\"JJ\"\" Park\",\"o\"\"neil,x@uni.ca\",PENDING" + CRLF));
        assertTrue(csv.contains(lineBreak.getID() + ",\"Two\nLines\",two@uni.ca,PENDING" + CRLF));
    }

    @Test
    void anInviteeWhoIsNotAStudentIsRejected() {
        Event event = draftFor(students.createStudent("Ada", "ada@uni.ca"), students.createStudent("Bo", "bo@uni.ca"));

        assertThrows(IllegalArgumentException.class, () -> RosterCsv.build(event, id -> null));
    }

    @Test
    void aMissingEventOrLookupIsRejected() {
        Event event = draftFor(students.createStudent("Ada", "ada@uni.ca"), students.createStudent("Bo", "bo@uni.ca"));

        assertThrows(IllegalArgumentException.class, () -> RosterCsv.build(null, students::getStudent));
        assertThrows(IllegalArgumentException.class, () -> RosterCsv.build(event, null));
    }

    // ------------------------------------------------------------------ write (real files in a temp folder)

    @Test
    void theFileIsWrittenAsUtf8() throws IOException {
        Student zoe = students.createStudent("Zoë Núñez", "zoe@uni.ca");
        Student li = students.createStudent("李华", "li@uni.ca");
        Event event = draftFor(zoe, li);
        Path file = tempDir.resolve("roster.csv");

        RosterCsv.write(event, students::getStudent, file);

        byte[] expected = RosterCsv.build(event, students::getStudent).getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(expected, Files.readAllBytes(file));
        assertTrue(Files.readString(file, StandardCharsets.UTF_8).contains("Zoë Núñez"));
        assertTrue(Files.readString(file, StandardCharsets.UTF_8).contains("李华"));
    }

    @Test
    void missingFoldersAreCreated() throws IOException {
        Event event = draftFor(students.createStudent("Ada", "ada@uni.ca"), students.createStudent("Bo", "bo@uni.ca"));
        Path file = tempDir.resolve("exports").resolve("nov").resolve("roster.csv");

        Path written = RosterCsv.write(event, students::getStudent, file);

        assertTrue(Files.exists(file));
        assertEquals(file.toAbsolutePath(), written);
    }

    @Test
    void anExistingFileIsReplacedNotAppended() throws IOException {
        Event event = draftFor(students.createStudent("Ada", "ada@uni.ca"), students.createStudent("Bo", "bo@uni.ca"));
        Path file = tempDir.resolve("roster.csv");
        Files.writeString(file, "old contents that are longer than the new roster will be, old old old old old old");

        RosterCsv.write(event, students::getStudent, file);

        assertEquals(RosterCsv.build(event, students::getStudent), Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void aFailedBuildLeavesTheExistingFileUnchanged() throws IOException {
        Event event = draftFor(students.createStudent("Ada", "ada@uni.ca"), students.createStudent("Bo", "bo@uni.ca"));
        Path file = tempDir.resolve("roster.csv");
        Files.writeString(file, "keep me");

        assertThrows(IllegalArgumentException.class, () -> RosterCsv.write(event, id -> null, file));
        assertEquals("keep me", Files.readString(file));
    }

    @Test
    void writingIntoAFolderPathFailsWithAnIOException() throws IOException {
        Event event = draftFor(students.createStudent("Ada", "ada@uni.ca"), students.createStudent("Bo", "bo@uni.ca"));
        Path folder = Files.createDirectory(tempDir.resolve("a-folder"));

        assertThrows(IOException.class, () -> RosterCsv.write(event, students::getStudent, folder));
        assertTrue(Files.isDirectory(folder));
    }

    @Test
    void aNullFileIsRejected() {
        Event event = draftFor(students.createStudent("Ada", "ada@uni.ca"), students.createStudent("Bo", "bo@uni.ca"));

        assertThrows(IllegalArgumentException.class, () -> RosterCsv.write(event, students::getStudent, null));
    }

    // ------------------------------------------------------------------ through CampusPlanApp

    @Test
    void theAppExportsTheRosterOfAnEventByID() throws IOException {
        CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore());
        Student ada = app.students().createStudent("Ada", "ada@uni.ca");
        Student bo = app.students().createStudent("Lee, Bo", "bo@uni.ca");
        Event event = app.events().createDraft(new EventDraft("Study", List.of(ada.getID(), bo.getID()), DAY, DAY, 60, Set.of(), 2));
        Path file = tempDir.resolve("roster.csv");

        app.exportRoster(event.getID(), file);

        List<String> lines = List.of(Files.readString(file, StandardCharsets.UTF_8).split(CRLF));
        assertEquals(List.of(
                "student_id,name,email,response",
                ada.getID() + ",Ada,ada@uni.ca,PENDING",
                bo.getID() + ",\"Lee, Bo\",bo@uni.ca,PENDING"), lines);
    }

    @Test
    void exportingAnUnknownEventIsRejectedAndWritesNothing() {
        CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore());
        Path file = tempDir.resolve("roster.csv");

        assertThrows(IllegalArgumentException.class, () -> app.exportRoster(99, file));
        assertFalse(Files.exists(file));
    }

    @Test
    void exportingDoesNotChangeTheEvent() throws IOException {
        CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore());
        Student ada = app.students().createStudent("Ada", "ada@uni.ca");
        Student bo = app.students().createStudent("Bo", "bo@uni.ca");
        Event event = app.events().createDraft(new EventDraft("Study", List.of(ada.getID(), bo.getID()), DAY, DAY, 60, Set.of(), 2));
        Map<Integer, Response> before = Map.copyOf(event.getResponses());

        app.exportRoster(event.getID(), tempDir.resolve("roster.csv"));

        assertEquals(before, event.getResponses());
        assertEquals(EventStatus.DRAFT, event.getStatus());
        assertEquals(List.of(event), app.listEvents(null, null));
    }
}
