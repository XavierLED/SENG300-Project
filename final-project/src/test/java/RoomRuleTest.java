import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.team9.event.*;
import com.team9.room.*;
import com.team9.scheduling.*;
import com.team9.time.TimeInterval;

/**
 * Tests the Strategy pattern used for scheduling rules
 * RoomRuleTest
 */
public class RoomRuleTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);

    private RoomCatalogue rooms;
    private EventManager events;

    @BeforeEach
    void setUp() {
        rooms = new RoomCatalogue();
        events = new EventManager(id -> true);   // every student ID counts as existing
    }

    private static TimeInterval at(int startHour, int endHour) {
        return new TimeInterval(DAY, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0));
    }

    /** A draft event with n invitees (IDs 1..n) and the given required features */
    private Event draft(int invitees, Set<RoomFeature> features) {
        List<Integer> ids = new ArrayList<>();
        for (int i = 1; i <= invitees; i++) ids.add(i);
        return events.createDraft(new EventDraft("Study", ids, DAY, DAY.plusDays(2), 60, features, 2));
    }

    /** Stores an already SCHEDULED event in the given room and interval */
    private Event scheduled(int id, Room room, TimeInterval when) {
        EventDraft plan = new EventDraft("Booked", List.of(1, 2), DAY, DAY.plusDays(2), when.durationMinutes(), Set.of(), 2);
        return events.restoreEvent(id, plan, EventStatus.SCHEDULED,
                Map.of(1, Response.PENDING, 2, Response.PENDING), room, when);
    }

    // ---------------------------- CapacityRule ----------------------------

    @Test
    @DisplayName("CapacityRule: room holds 5, event invites 6 -> fails (acceptance example)")
    void capacityTooSmall() {
        Room room = rooms.addRoom(1, "Small", 5, Set.of());
        RuleResult result = new CapacityRule().check(room, at(9, 10), draft(6, Set.of()));
        assertFalse(result.passed());
        assertTrue(result.reason().contains("room too small"));
    }

    @Test
    @DisplayName("CapacityRule: capacity exactly equal to invitee count passes (boundary)")
    void capacityExactlyEnough() {
        Room room = rooms.addRoom(1, "Exact", 6, Set.of());
        assertTrue(new CapacityRule().check(room, at(9, 10), draft(6, Set.of())).passed());
    }

    @Test
    @DisplayName("CapacityRule: capacity one below invitee count fails (boundary)")
    void capacityOneBelow() {
        Room room = rooms.addRoom(1, "Almost", 5, Set.of());
        assertFalse(new CapacityRule().check(room, at(9, 10), draft(6, Set.of())).passed());
    }

    // ---------------------------- FeatureRule ----------------------------

    @Test
    @DisplayName("FeatureRule: no required features always passes")
    void featuresNoneRequired() {
        Room room = rooms.addRoom(1, "Plain", 10, Set.of());
        assertTrue(new FeatureRule().check(room, at(9, 10), draft(3, Set.of())).passed());
    }

    @Test
    @DisplayName("FeatureRule: missing WHITEBOARD is named in the reason")
    void featureMissingNamed() {
        Room room = rooms.addRoom(1, "Plain", 10, Set.of(RoomFeature.PROJECTOR));
        RuleResult result = new FeatureRule().check(room, at(9, 10), draft(3, Set.of(RoomFeature.WHITEBOARD)));
        assertFalse(result.passed());
        assertEquals("missing WHITEBOARD", result.reason());
    }

    @Test
    @DisplayName("FeatureRule: room with extra features still passes")
    void featureSuperset() {
        Room room = rooms.addRoom(1, "Full", 10, Set.of(RoomFeature.WHITEBOARD, RoomFeature.PROJECTOR));
        assertTrue(new FeatureRule().check(room, at(9, 10), draft(3, Set.of(RoomFeature.WHITEBOARD))).passed());
    }

    @Test
    @DisplayName("FeatureRule: every missing feature is listed")
    void featureAllMissingListed() {
        Room room = rooms.addRoom(1, "Plain", 10, Set.of());
        RuleResult result = new FeatureRule().check(room, at(9, 10),
                draft(3, Set.of(RoomFeature.WHITEBOARD, RoomFeature.PROJECTOR)));
        assertEquals("missing WHITEBOARD, PROJECTOR", result.reason());
    }

    // ---------------------------- RoomFreeRule ----------------------------

    @Test
    @DisplayName("RoomFreeRule: events 13:00-14:00 and 14:00-15:00 in the same room are allowed (acceptance example)")
    void roomFreeAdjacentAllowed() {
        Room room = rooms.addRoom(1, "Lab", 10, Set.of());
        scheduled(10, room, at(13, 14));
        RoomFreeRule rule = new RoomFreeRule(events::getAll);
        assertTrue(rule.check(room, at(14, 15), draft(3, Set.of())).passed());
    }

    @Test
    @DisplayName("RoomFreeRule: adjacent on the other side (12:00-13:00 vs 13:00-14:00) is allowed")
    void roomFreeAdjacentBeforeAllowed() {
        Room room = rooms.addRoom(1, "Lab", 10, Set.of());
        scheduled(10, room, at(13, 14));
        assertTrue(new RoomFreeRule(events::getAll).check(room, at(12, 13), draft(3, Set.of())).passed());
    }

    @Test
    @DisplayName("RoomFreeRule: a real overlap is rejected and names the clashing event")
    void roomFreeOverlapRejected() {
        Room room = rooms.addRoom(1, "Lab", 10, Set.of());
        scheduled(10, room, at(13, 15));
        RuleResult result = new RoomFreeRule(events::getAll).check(room, at(14, 16), draft(3, Set.of()));
        assertFalse(result.passed());
        assertTrue(result.reason().contains("event 10"));
    }

    @Test
    @DisplayName("RoomFreeRule: same time in a different room is fine")
    void roomFreeOtherRoomIgnored() {
        Room lab = rooms.addRoom(1, "Lab", 10, Set.of());
        Room hall = rooms.addRoom(2, "Hall", 10, Set.of());
        scheduled(10, lab, at(13, 15));
        assertTrue(new RoomFreeRule(events::getAll).check(hall, at(13, 15), draft(3, Set.of())).passed());
    }

    @Test
    @DisplayName("RoomFreeRule: a DRAFT event never reserves a room")
    void roomFreeDraftIgnored() {
        Room room = rooms.addRoom(1, "Lab", 10, Set.of());
        draft(3, Set.of());   // an unscheduled draft exists
        assertTrue(new RoomFreeRule(events::getAll).check(room, at(13, 15), draft(3, Set.of())).passed());
    }

    @Test
    @DisplayName("RoomFreeRule: a CANCELLED event no longer reserves its room")
    void roomFreeCancelledIgnored() {
        Room room = rooms.addRoom(1, "Lab", 10, Set.of());
        EventDraft plan = new EventDraft("Old", List.of(1, 2), DAY, DAY.plusDays(2), 60, Set.of(), 2);
        events.restoreEvent(10, plan, EventStatus.CANCELLED,
                Map.of(1, Response.PENDING, 2, Response.PENDING), null, null);
        assertTrue(new RoomFreeRule(events::getAll).check(room, at(13, 14), draft(3, Set.of())).passed());
    }

    @Test
    @DisplayName("RoomFreeRule: the event being planned does not conflict with its own reservation")
    void roomFreeIgnoresOwnReservation() {
        Room room = rooms.addRoom(1, "Lab", 10, Set.of());
        Event own = scheduled(10, room, at(13, 14));
        assertTrue(new RoomFreeRule(events::getAll).check(room, at(13, 14), own).passed());
    }

    // ---------------------------- RuleResult ----------------------------

    @Test
    @DisplayName("RuleResult: a failure without a reason is rejected")
    void resultFailureNeedsReason() {
        assertThrows(IllegalArgumentException.class, () -> RuleResult.fail(" "));
        assertThrows(IllegalArgumentException.class, () -> RuleResult.fail(null));
    }

    // ---------------------------- ordered runner (Strategy list) ----------------------------

    @Test
    @DisplayName("firstFailure: all rules pass -> empty")
    void runnerAllPass() {
        Room room = rooms.addRoom(1, "Lab", 10, Set.of(RoomFeature.WHITEBOARD));
        List<RoomRule> rules = List.of(new CapacityRule(), new FeatureRule(), new RoomFreeRule(events::getAll));
        assertTrue(RoomRule.firstFailure(rules, room, at(9, 10), draft(3, Set.of(RoomFeature.WHITEBOARD))).isEmpty());
    }

    @Test
    @DisplayName("firstFailure: a fake rule that always fails has its reason reported")
    void runnerReportsFakeRuleReason() {
        Room room = rooms.addRoom(1, "Lab", 10, Set.of());
        RoomRule alwaysFails = (r, i, e) -> RuleResult.fail("fake failure");
        Optional<RuleResult> failure = RoomRule.firstFailure(List.of(alwaysFails), room, at(9, 10), draft(3, Set.of()));
        assertTrue(failure.isPresent());
        assertEquals("fake failure", failure.get().reason());
    }

    @Test
    @DisplayName("firstFailure: stops at the first failing rule, so later rules are not counted")
    void runnerStopsAtFirstFailure() {
        Room room = rooms.addRoom(1, "Tiny", 2, Set.of());   // fails capacity AND feature
        List<RoomRule> rules = List.of(new CapacityRule(), new FeatureRule());
        Event event = draft(6, Set.of(RoomFeature.WHITEBOARD));
        assertTrue(RoomRule.firstFailure(rules, room, at(9, 10), event).get().reason().startsWith("room too small"));
    }

    @Test
    @DisplayName("firstFailure: rule order decides which reason is reported")
    void runnerOrderMatters() {
        Room room = rooms.addRoom(1, "Tiny", 2, Set.of());
        Event event = draft(6, Set.of(RoomFeature.WHITEBOARD));
        List<RoomRule> featureFirst = List.of(new FeatureRule(), new CapacityRule());
        assertEquals("missing WHITEBOARD", RoomRule.firstFailure(featureFirst, room, at(9, 10), event).get().reason());
    }

    @Test
    @DisplayName("Adding a new rule needs no change to the existing rules (open for extension)")
    void runnerAcceptsNewRule() {
        Room room = rooms.addRoom(1, "Lab", 10, Set.of());
        RoomRule closed = (r, i, e) -> i.start().isBefore(LocalTime.of(10, 0))
                ? RuleResult.fail("room closed") : RuleResult.pass();
        List<RoomRule> rules = new ArrayList<>(List.of(new CapacityRule(), new FeatureRule()));
        rules.add(closed);
        assertEquals("room closed", RoomRule.firstFailure(rules, room, at(9, 10), draft(3, Set.of())).get().reason());
        assertTrue(RoomRule.firstFailure(rules, room, at(10, 11), draft(3, Set.of())).isEmpty());
    }
}
