package com.team9.export;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.IntFunction;

import com.team9.event.Event;
import com.team9.event.Response;
import com.team9.student.Student;

/**
 * Builds and writes the roster of one event as a UTF-8 CSV file (FR-07).
 * The header is student_id,name,email,response and there is one row per invitee, in invite order.
 * Values are quoted the standard CSV way (RFC 4180): a value holding a comma, a double quote,
 * or a line break is wrapped in double quotes, and each double quote inside it is doubled.
 * Exporting only reads data, so it never changes the application and is not an undoable action.
 * RosterCsv
 */
public final class RosterCsv {
    /** The first line of every roster file */
    public static final String HEADER = "student_id,name,email,response";
    /** CSV rows end with CRLF (RFC 4180). Line breaks inside a quoted value are kept as they are. */
    public static final String LINE_END = "\r\n";

    /** Only static methods, so no instances */
    private RosterCsv() {}

    /**
     * Quotes one value if it needs it
     * @param value the raw value
     * @return the value unchanged, or wrapped in double quotes with inner quotes doubled
     * if it contains a comma, a double quote, a carriage return or a line feed
     * @throws IllegalArgumentException if the value is null
     */
    public static String escape(String value) {
        if (value == null) throw new IllegalArgumentException("A CSV value cannot be null");
        boolean needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        if (!needsQuotes) return value;
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    /**
     * Builds the roster text for an event
     * @param event the event to export
     * @param findStudent looks up a student by ID, giving null if there is no such student
     * @return the whole CSV text: the header, then one row per invitee, every line ending in CRLF
     * @throws IllegalArgumentException if the event or the lookup is null, or an invitee can't be found
     */
    public static String build(Event event, IntFunction<Student> findStudent) {
        if (event == null || findStudent == null)
            throw new IllegalArgumentException("An event and a student lookup are required");
        StringBuilder csv = new StringBuilder(HEADER).append(LINE_END);
        // Responses are kept in invite order, so the rows are too
        for (Map.Entry<Integer, Response> entry : event.getResponses().entrySet()) {
            int studentId = entry.getKey();
            Student student = findStudent.apply(studentId);
            if (student == null)
                throw new IllegalArgumentException("Invitee " + studentId + " of event " + event.getID() + " is not a known student");
            csv.append(studentId).append(',')
               .append(escape(student.getName())).append(',')
               .append(escape(student.getEmail())).append(',')
               .append(entry.getValue()).append(LINE_END);
        }
        return csv.toString();
    }

    /**
     * Writes the roster of an event to a UTF-8 file, replacing the file if it already exists.
     * Missing parent folders are created. The roster is fully built before the file is touched,
     * so a bad event or a missing student leaves the file system unchanged.
     * @param event the event to export
     * @param findStudent looks up a student by ID, giving null if there is no such student
     * @param file where to write the roster
     * @return the absolute path of the written file
     * @throws IllegalArgumentException if any argument is null or an invitee can't be found
     * @throws IOException if the file can't be written
     */
    public static Path write(Event event, IntFunction<Student> findStudent, Path file) throws IOException {
        if (file == null) throw new IllegalArgumentException("A file to export to is required");
        String csv = build(event, findStudent);
        Path target = file.toAbsolutePath();
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        Files.writeString(target, csv, StandardCharsets.UTF_8);
        return target;
    }
}
