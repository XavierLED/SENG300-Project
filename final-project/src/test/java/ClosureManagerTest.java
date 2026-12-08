import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.team9.closure.ClosureManager;
import com.team9.closure.RoomClosure;
import com.team9.room.RoomCatalogue;
import com.team9.time.TimeInterval;

/**
 * Unit tests for the room closure rules (FR-09, CR-01): adding, duplicates, overlapping closures acting as
 * one block, removing, and the half-open overlap check.
 * ClosureManagerTest
 */
public class ClosureManagerTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 8);
    private RoomCatalogue rooms;
    private ClosureManager closures;

    @BeforeEach
    void setup() {
        rooms = new RoomCatalogue();
        rooms.addRoom(1, "Lab", 10, Set.of());
        rooms.addRoom(2, "Hall", 50, Set.of());
        closures = new ClosureManager(id -> rooms.getRoom(id).isPresent());
    }

    private static TimeInterval time(int startHour, int endHour) {
        return new TimeInterval(DAY, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }

    // -------------------------------adding----------------------------------

    @Test
    void addingAClosureStoresIt() {
        RoomClosure added = closures.add(1, time(9, 11));
        assertEquals(new RoomClosure(1, time(9, 11)), added);
        assertEquals(List.of(added), closures.getAll());
    }

    @Test
    void exactDuplicateIsRejectedAndNothingChanges() {
        closures.add(1, time(9, 11));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> closures.add(1, time(9, 11)));
        assertTrue(e.getMessage().contains("already closed"));
        assertEquals(1, closures.getAll().size());
    }

    @Test
    void sameTimeInAnotherRoomIsNotADuplicate() {
        closures.add(1, time(9, 11));
        closures.add(2, time(9, 11));
        assertEquals(2, closures.getAll().size());
    }

    @Test
    void overlappingClosuresAreBothKept() {
        closures.add(1, time(9, 11));
        closures.add(1, time(10, 12));
        assertEquals(2, closures.forRoom(1).size());
    }

    @Test
    void unknownRoomIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> closures.add(99, time(9, 11)));
        assertTrue(closures.isEmpty());
    }

    @Test
    void nullTimeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> closures.add(1, null));
        assertTrue(closures.isEmpty());
    }

    @Test
    void closureTimesFollowTheAvailabilityRules() {
        // TimeInterval does the checking, so these can't even be built
        assertThrows(IllegalArgumentException.class, () -> new TimeInterval(DAY, LocalTime.of(9, 15), LocalTime.of(10, 0)));
        assertThrows(IllegalArgumentException.class, () -> new TimeInterval(DAY, LocalTime.of(11, 0), LocalTime.of(10, 0)));
        assertThrows(IllegalArgumentException.class, () -> new TimeInterval(DAY, LocalTime.of(7, 30), LocalTime.of(9, 0)));
        assertThrows(IllegalArgumentException.class, () -> new TimeInterval(DAY, LocalTime.of(21, 0), LocalTime.of(22, 30)));
    }

    // -------------------------------overlaps act as one block----------------------------------

    @Test
    void overlappingClosuresShowAsOneBlock() {
        closures.add(1, time(9, 11));
        closures.add(1, time(10, 12));
        assertEquals(List.of(time(9, 12)), closures.closedBlocks(1));
    }

    @Test
    void touchingClosuresShowAsOneBlock() {
        closures.add(1, time(9, 10));
        closures.add(1, time(10, 11));
        assertEquals(List.of(time(9, 11)), closures.closedBlocks(1));
    }

    @Test
    void separateClosuresStaySeparate() {
        closures.add(1, time(9, 10));
        closures.add(1, time(14, 15));
        assertEquals(List.of(time(9, 10), time(14, 15)), closures.closedBlocks(1));
    }

    @Test
    void aSlotAcrossTwoOverlappingClosuresIsBlocked() {
        closures.add(1, time(9, 11));
        closures.add(1, time(10, 12));
        assertTrue(closures.isClosed(1, time(11, 12)));
        assertTrue(closures.isClosed(1, time(8, 13)));
    }

    // -------------------------------half-open overlap check----------------------------------

    @Test
    void slotThatOnlyTouchesAClosureIsNotBlocked() {
        closures.add(1, time(9, 11));
        assertFalse(closures.isClosed(1, time(11, 12)));
        assertFalse(closures.isClosed(1, time(8, 9)));
    }

    @Test
    void closureOnlyBlocksItsOwnRoomAndDate() {
        closures.add(1, time(9, 11));
        assertFalse(closures.isClosed(2, time(9, 11)));
        assertFalse(closures.isClosed(1, new TimeInterval(DAY.plusDays(1), LocalTime.of(9, 0), LocalTime.of(11, 0))));
    }

    // -------------------------------removing----------------------------------

    @Test
    void removingAClosureOpensTheRoomAgain() {
        closures.add(1, time(9, 11));
        closures.remove(1, time(9, 11));
        assertTrue(closures.isEmpty());
        assertFalse(closures.isClosed(1, time(9, 11)));
    }

    @Test
    void removingOneOfTwoOverlappingClosuresKeepsTheOther() {
        closures.add(1, time(9, 11));
        closures.add(1, time(10, 12));
        closures.remove(1, time(9, 11));
        assertFalse(closures.isClosed(1, time(9, 10)));
        assertTrue(closures.isClosed(1, time(10, 11)));
    }

    @Test
    void removingAClosureThatDoesNotExistIsRejected() {
        closures.add(1, time(9, 11));
        assertThrows(IllegalArgumentException.class, () -> closures.remove(1, time(9, 10)));
        assertThrows(IllegalArgumentException.class, () -> closures.remove(2, time(9, 11)));
        assertEquals(1, closures.getAll().size());
    }
}
