import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.team9.room.*;
import com.team9.event.*;

/**
 * Tests EventDraft (FR-02: reject invalid limits). Uses boundary values and invalid-input partitions.
 * Each test changes ONE field of a valid baseline, so a failure points at exactly one rule.
 * EventDraftTest
 */
public class EventDraftTest {
    private static final LocalDate START = LocalDate.of(2026, 11, 2);
    private static final List<Integer> THREE = List.of(1, 2, 3);

    /** Builds a draft from every field, so each test can vary one at a time */
    private static EventDraft make(String title, List<Integer> invitees, LocalDate start, LocalDate end,
                                   int duration, Set<RoomFeature> features, int minAttendance) {
        return new EventDraft(title, invitees, start, end, duration, features, minAttendance);
    }

    private static EventDraft withTitle(String title) {
        return make(title, THREE, START, START.plusDays(2), 90, Set.of(), 2);
    }

    private static EventDraft withInvitees(List<Integer> invitees, int minAttendance) {
        return make("Study", invitees, START, START.plusDays(2), 90, Set.of(), minAttendance);
    }

    private static EventDraft withWindow(LocalDate start, LocalDate end) {
        return make("Study", THREE, start, end, 90, Set.of(), 2);
    }

    private static EventDraft withDuration(int minutes) {
        return make("Study", THREE, START, START.plusDays(2), minutes, Set.of(), 2);
    }

    private static EventDraft withMinAttendance(int minAttendance) {
        return make("Study", THREE, START, START.plusDays(2), 90, Set.of(), minAttendance);
    }

    private static EventDraft withFeatures(Set<RoomFeature> features) {
        return make("Study", THREE, START, START.plusDays(2), 90, features, 2);
    }

    // ----------------------------------------------------------------------- baseline

    @Test
    void validDraftKeepsEveryField() {
        EventDraft draft = make("Study", THREE, START, START.plusDays(2), 90, Set.of(RoomFeature.PROJECTOR), 2);

        assertEquals("Study", draft.title());
        assertEquals(THREE, draft.invitees());
        assertEquals(START, draft.windowStart());
        assertEquals(START.plusDays(2), draft.windowEnd());
        assertEquals(90, draft.durationMinutes());
        assertEquals(Set.of(RoomFeature.PROJECTOR), draft.requiredFeatures());
        assertEquals(2, draft.minAttendance());
    }

    @Test
    void draftsWithTheSameValuesAreEqual() {
        assertEquals(withFeatures(EnumSet.of(RoomFeature.WHITEBOARD)), withFeatures(EnumSet.of(RoomFeature.WHITEBOARD)));
        assertEquals(withFeatures(Set.of()), withFeatures(Set.of()));
    }

    // -------------------------------------------------------------------------- title

    @Test
    void titleNullEmptyAndWhitespaceAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> withTitle(null));
        assertThrows(IllegalArgumentException.class, () -> withTitle(""));
        assertThrows(IllegalArgumentException.class, () -> withTitle("     "));
    }

    @Test
    void titleLengthBoundaries() {
        assertEquals("A", withTitle("A").title());
        assertEquals(100, withTitle("a".repeat(100)).title().length());
        assertThrows(IllegalArgumentException.class, () -> withTitle("a".repeat(101)));
    }

    @Test
    void titleIsTrimmedBeforeTheLengthCheck() {
        assertEquals("Study", withTitle("  Study  ").title());
        assertEquals(100, withTitle("  " + "a".repeat(100) + "  ").title().length());
    }

    // ----------------------------------------------------------------------- invitees

    @Test
    void inviteesNullListIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> withInvitees(null, 2));
    }

    @Test
    void inviteeCountBoundaries() {
        List<Integer> none = List.of();
        List<Integer> one = List.of(1);
        List<Integer> two = List.of(1, 2);
        List<Integer> twenty = IntStream.rangeClosed(1, 20).boxed().toList();
        List<Integer> twentyOne = IntStream.rangeClosed(1, 21).boxed().toList();

        assertThrows(IllegalArgumentException.class, () -> withInvitees(none, 2));
        assertThrows(IllegalArgumentException.class, () -> withInvitees(one, 2));
        assertEquals(2, withInvitees(two, 2).invitees().size());
        assertEquals(20, withInvitees(twenty, 2).invitees().size());
        assertThrows(IllegalArgumentException.class, () -> withInvitees(twentyOne, 2));
    }

    @Test
    void duplicateInviteesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> withInvitees(List.of(1, 1, 2), 2));
    }

    @Test
    void nullInsideInviteesIsRejectedWithIllegalArgument() {
        List<Integer> withNull = Arrays.asList(1, null, 2);
        assertThrows(IllegalArgumentException.class, () -> withInvitees(withNull, 2));
    }

    @Test
    void inviteesAreCopiedAndCannotBeModified() {
        List<Integer> source = new ArrayList<>(List.of(1, 2, 3));
        EventDraft draft = withInvitees(source, 2);

        source.add(4);

        assertEquals(List.of(1, 2, 3), draft.invitees());
        assertThrows(UnsupportedOperationException.class, () -> draft.invitees().add(5));
    }

    // ------------------------------------------------------------------ date window

    @Test
    void windowLengthBoundaries() {
        // 1 day: start equals end
        assertEquals(START, withWindow(START, START).windowEnd());
        // 7 days: end is start + 6
        assertEquals(START.plusDays(6), withWindow(START, START.plusDays(6)).windowEnd());
        // 8 days: end is start + 7
        assertThrows(IllegalArgumentException.class, () -> withWindow(START, START.plusDays(7)));
    }

    @Test
    void windowEndingBeforeItStartsIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> withWindow(START, START.minusDays(1)));
    }

    @Test
    void windowNullDatesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> withWindow(null, START));
        assertThrows(IllegalArgumentException.class, () -> withWindow(START, null));
    }

    // ---------------------------------------------------------------------- duration

    @Test
    void durationBoundariesAndSteps() {
        assertEquals(30, withDuration(30).durationMinutes());
        assertEquals(150, withDuration(150).durationMinutes());
        assertEquals(180, withDuration(180).durationMinutes());
    }

    @Test
    void durationOutOfRangeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> withDuration(0));
        assertThrows(IllegalArgumentException.class, () -> withDuration(-30));
        assertThrows(IllegalArgumentException.class, () -> withDuration(210));
    }

    @Test
    void durationNotInThirtyMinuteStepsIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> withDuration(15));
        assertThrows(IllegalArgumentException.class, () -> withDuration(45));
        assertThrows(IllegalArgumentException.class, () -> withDuration(181));
    }

    // ------------------------------------------------------------ minimum attendance

    @Test
    void minAttendanceBoundaries() {
        // THREE has 3 invitees, so the valid range is 2 to 3
        assertThrows(IllegalArgumentException.class, () -> withMinAttendance(0));
        assertThrows(IllegalArgumentException.class, () -> withMinAttendance(1));
        assertEquals(2, withMinAttendance(2).minAttendance());
        assertEquals(3, withMinAttendance(3).minAttendance());
        assertThrows(IllegalArgumentException.class, () -> withMinAttendance(4));
    }

    // ------------------------------------------------------------ required features

    @Test
    void featuresNullIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> withFeatures(null));
    }

    @Test
    void featuresEmptyIsValid() {
        assertTrue(withFeatures(Set.of()).requiredFeatures().isEmpty());
    }

    @Test
    void nullInsideFeaturesIsRejectedWithIllegalArgument() {
        Set<RoomFeature> withNull = new HashSet<>(Arrays.asList(RoomFeature.WHITEBOARD, null));
        assertThrows(IllegalArgumentException.class, () -> withFeatures(withNull));
    }

    @Test
    void featuresAreCopiedAndCannotBeModified() {
        Set<RoomFeature> source = EnumSet.of(RoomFeature.WHITEBOARD);
        EventDraft draft = withFeatures(source);

        source.add(RoomFeature.PROJECTOR);

        assertEquals(Set.of(RoomFeature.WHITEBOARD), draft.requiredFeatures());
        assertThrows(UnsupportedOperationException.class, () -> draft.requiredFeatures().add(RoomFeature.ACCESSIBLE));
        assertThrows(UnsupportedOperationException.class, () -> withFeatures(Set.of()).requiredFeatures().add(RoomFeature.ACCESSIBLE));
    }
}