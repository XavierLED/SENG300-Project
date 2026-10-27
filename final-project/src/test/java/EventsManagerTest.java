import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
 
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
 
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventManager;
import com.team9.event.EventStatus;
import com.team9.event.Response;
import com.team9.room.RoomFeature;
 
/**
 * Tests EventManager (FR-02: create, edit, and view draft events; reject invalid references).
 * Students 1 to 25 exist, every other ID is unknown.
 * EventsManagerTest
 */
public class EventsManagerTest {
    private static final LocalDate START = LocalDate.of(2026, 11, 2);
    private EventManager manager;
 
    /** Creates a fresh manager before each test, so tests never share state */
    @BeforeEach
    void setup() {
        manager = new EventManager(id -> id >= 1 && id <= 25);
    }
 
    private static EventDraft draft(String title, List<Integer> invitees) {
        return new EventDraft(title, invitees, START, START.plusDays(2), 90,
                Set.of(RoomFeature.WHITEBOARD), 2);
    }
 
    private static void forceStatus(Event event, EventStatus status) throws Exception {
        Field field = Event.class.getDeclaredField("status");
        field.setAccessible(true);
        field.set(event, status);
    }
 
    @Test
    void createDraftStoresAPendingDraft() {
        EventDraft plan = draft("Study", List.of(1, 2, 3));
        Event event = manager.createDraft(plan);
 
        assertEquals(plan, event.getPlan());
        assertEquals(EventStatus.DRAFT, event.getStatus());
        assertEquals(3, event.getResponses().size());
        for (Response response : event.getResponses().values()) assertEquals(Response.PENDING, response);
        assertTrue(event.getRoom().isEmpty());
        assertTrue(event.getScheduled().isEmpty());
    }

    @Test
    void createDraftAssignsSequentialIds() {
        assertEquals(1, manager.createDraft(draft("A", List.of(1, 2))).getID());
        assertEquals(2, manager.createDraft(draft("B", List.of(1, 2))).getID());
        assertEquals(3, manager.createDraft(draft("C", List.of(1, 2))).getID());
    }

    @Test
    void createDraftWithUnknownInviteeIsRejectedAndStoresNothing() {
        assertThrows(IllegalArgumentException.class, () -> manager.createDraft(draft("A", List.of(1, 99))));
        assertTrue(manager.getAll().isEmpty());
    }

    @Test
    void createDraftInviteeIdBoundaries() {
        manager.createDraft(draft("A", List.of(1, 25)));
        assertThrows(IllegalArgumentException.class, () -> manager.createDraft(draft("B", List.of(0, 1))));
        assertThrows(IllegalArgumentException.class, () -> manager.createDraft(draft("C", List.of(1, 26))));
        assertEquals(1, manager.getAll().size());
    }

    @Test
    void failedCreateDoesNotConsumeAnId() {
        manager.createDraft(draft("A", List.of(1, 2)));
        assertThrows(IllegalArgumentException.class, () -> manager.createDraft(draft("Bad", List.of(1, 99))));
        assertEquals(2, manager.createDraft(draft("B", List.of(1, 2))).getID());
    }

    @Test
    void createDraftNullIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> manager.createDraft(null));
        assertTrue(manager.getAll().isEmpty());
    }
 
    @Test
    void editDraftReplacesThePlanAndKeepsTheId() {
        Event created = manager.createDraft(draft("Old", List.of(1, 2, 3)));
        EventDraft newPlan = draft("New", List.of(4, 5));
 
        Event edited = manager.editDraft(created.getID(), newPlan);
 
        assertSame(created, edited);
        assertEquals(1, edited.getID());
        assertEquals(newPlan, manager.getEvent(1).orElseThrow().getPlan());
        assertEquals(1, manager.getAll().size());
    }
 
    @Test
    void editDraftResetsResponsesToTheNewInvitees() {
        Event event = manager.createDraft(draft("Old", List.of(1, 2, 3)));
        manager.editDraft(event.getID(), draft("New", List.of(3, 4)));
        assertEquals(List.of(3, 4), List.copyOf(event.getResponses().keySet()));
        for (Response response : event.getResponses().values()) assertEquals(Response.PENDING, response);
    }
 
    @Test
    void editDraftUnknownEventIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> manager.editDraft(77, draft("A", List.of(1, 2))));
    }
 
    @Test
    void editDraftWithUnknownInviteeIsRejectedAndChangesNothing() {
        EventDraft original = draft("Old", List.of(1, 2, 3));
        Event event = manager.createDraft(original);
 
        assertThrows(IllegalArgumentException.class, () -> manager.editDraft(event.getID(), draft("New", List.of(1, 98))));
 
        assertEquals(original, event.getPlan());
        assertEquals(List.of(1, 2, 3), List.copyOf(event.getResponses().keySet()));
    }
 
    @Test
    void editDraftNullIsRejectedAndChangesNothing() {
        EventDraft original = draft("Old", List.of(1, 2));
        Event event = manager.createDraft(original);
        assertThrows(IllegalArgumentException.class, () -> manager.editDraft(event.getID(), null));
        assertEquals(original, event.getPlan());
    }

    @Test
    void editDraftOnNonDraftEventIsRejectedAndChangesNothing() throws Exception {
        EventDraft original = draft("Old", List.of(1, 2));
        Event scheduled = manager.createDraft(original);
        Event cancelled = manager.createDraft(original);
        forceStatus(scheduled, EventStatus.SCHEDULED);
        forceStatus(cancelled, EventStatus.CANCELLED);
 
        assertThrows(IllegalArgumentException.class, () -> manager.editDraft(scheduled.getID(), draft("New", List.of(3, 4))));
        assertThrows(IllegalArgumentException.class, () -> manager.editDraft(cancelled.getID(), draft("New", List.of(3, 4))));
 
        assertEquals(original, scheduled.getPlan());
        assertEquals(original, cancelled.getPlan());
    }
 
    @Test
    void editDraftDoesNotAffectOtherEvents() {
        EventDraft other = draft("Other", List.of(5, 6));
        manager.createDraft(draft("First", List.of(1, 2)));
        Event second = manager.createDraft(other);
 
        manager.editDraft(1, draft("First edited", List.of(1, 2, 3)));
 
        assertEquals(other, second.getPlan());
    }

    @Test
    void getEventFindsExistingAndNotMissing() {
        Event created = manager.createDraft(draft("A", List.of(1, 2)));
        assertSame(created, manager.getEvent(created.getID()).orElseThrow());
        assertEquals(Optional.empty(), manager.getEvent(99));
        assertEquals(Optional.empty(), manager.getEvent(0));
    }
 
    @Test
    void newManagerHasNoEvents() {
        assertTrue(manager.getAll().isEmpty());
    }
 
    @Test
    void getAllIsOrderedById() {
        manager.createDraft(draft("A", List.of(1, 2)));
        manager.createDraft(draft("B", List.of(1, 2)));
        manager.createDraft(draft("C", List.of(1, 2)));
        List<Integer> ids = manager.getAll().stream().map(Event::getID).toList();
        assertEquals(List.of(1, 2, 3), ids);
    }
 
    @Test
    void getAllCannotBeModified() {
        manager.createDraft(draft("A", List.of(1, 2)));
        List<Event> all = manager.getAll();
        assertThrows(UnsupportedOperationException.class, () -> all.clear());
        assertEquals(1, manager.getAll().size());
    }
}