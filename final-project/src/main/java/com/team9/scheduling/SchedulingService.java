package com.team9.scheduling;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.IntFunction;
import java.util.function.Supplier;

import com.team9.closure.RoomClosure;
import com.team9.event.EligibilityRules;
import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventStatus;
import com.team9.event.Response;
import com.team9.room.Room;
import com.team9.time.OpeningHours;
import com.team9.time.StudentAvailability;
import com.team9.time.TimeInterval;

/**
 * Finds the best rooms and times for a draft event (FR-04). It never changes any data.
 * <p>
 * A candidate is one room at one start time on one date of the event's window. The room rules (Strategy pattern,
 * see RoomRule) run first, in a fixed order. Then the attendance rule: enough invitees must be eligible
 * (see EligibilityRules). Valid candidates are ranked by most eligible invitees, then earliest date and time,
 * then fewest unused seats, then lowest room ID, so the order is always the same. The best five are returned.
 * SchedulingService
 */
public class SchedulingService {
    /** How many suggestions are shown */
    public static final int MAX_SUGGESTIONS = 5;

    private record NamedRule(String label, RoomRule rule) {}

    private final Supplier<List<Event>> events;
    private final Supplier<List<Room>> rooms;
    private final IntFunction<StudentAvailability> availability;
    private final List<NamedRule> roomRules;

    /**
     * Creates a service with the standard room rules: capacity, features, room free.
     * @param events gives every event (looked up on each search)
     * @param rooms gives every room
     * @param availability gives a student's availability by ID
     * @throws IllegalArgumentException if an argument is null
     */
    public SchedulingService(Supplier<List<Event>> events, Supplier<List<Room>> rooms,
            IntFunction<StudentAvailability> availability) {
        this(events, rooms, availability, (roomId, interval) -> Optional.empty());
    }

    /**
     * Creates a service with the standard room rules plus room closures (FR-09):
     * capacity, features, room closed, room free.
     * @param events gives every event (looked up on each search)
     * @param rooms gives every room
     * @param availability gives a student's availability by ID
     * @param closures gives the closure blocking a room at a time, or empty if the room is open
     * @throws IllegalArgumentException if an argument is null
     */
    public SchedulingService(Supplier<List<Event>> events, Supplier<List<Room>> rooms,
            IntFunction<StudentAvailability> availability,
            BiFunction<Integer, TimeInterval, Optional<RoomClosure>> closures) {
        if (events == null || rooms == null || availability == null || closures == null)
            throw new IllegalArgumentException("Events, rooms, availability and closures are required");
        this.events = events;
        this.rooms = rooms;
        this.availability = availability;
        // The order matters: it decides which reason a rejected candidate is counted under
        this.roomRules = List.of(
                new NamedRule("Room too small", new CapacityRule()),
                new NamedRule("Missing a required feature", new FeatureRule()),
                new NamedRule("Room closed", new RoomOpenRule(closures)),
                new NamedRule("Room already booked", new RoomFreeRule(events)));
    }

    /**
     * Searches every room, date and start time for the event
     * @param event the draft event to plan
     * @return up to five suggestions and the counts behind them
     * @throws IllegalArgumentException if the event is null
     * @throws IllegalStateException if the event is not a DRAFT
     */
    public SuggestionResult suggest(Event event) {
        if (event == null) throw new IllegalArgumentException("Event is required");
        if (event.getStatus() != EventStatus.DRAFT)
            throw new IllegalStateException("Only DRAFT events can be planned, but event " + event.getID()
                    + " is " + event.getStatus());
        return search(event, null, null);
    }

    /**
     * Suggests replacement room/time combinations for a SCHEDULED event. Uses the events original
     * invitees, duration, features, minimum attendance and date window, and the same rules and ranking as suggest.
     * The events current room and time is left out. Only this events own booking and accepted invitees are ignored,
     * every other conflict and closure still applies. Nothing is changed.
     * @param event the scheduled event to replan
     * @return up to five ranked replacements, and the rejection counts if there are none
     * @throws IllegalArgumentException if event is null
     * @throws IllegalStateException if the event is not SCHEDULED
     */
    public SuggestionResult suggestReplacements(Event event) {
        if (event == null) throw new IllegalArgumentException("Event is required");
        if (event.getStatus() != EventStatus.SCHEDULED)
            throw new IllegalStateException("Only SCHEDULED events can be replanned, but event " + event.getID()
                    + " is " + event.getStatus());
        return search(event, event.getRoom().orElseThrow(), event.getScheduled().orElseThrow());
    }

    /**
     * Checks one replacement choice against every rule and shows what confirming it would change (FR-10 / CR-02).
     * Used for the preview AND again at confirmation, so a choice that went out of date is rejected. Nothing is changed.
     * @param event the scheduled event to replan
     * @param room the proposed room
     * @param slot the proposed date/time
     * @return the preview
     * @throws IllegalArgumentException if any argument is null
     * @throws IllegalStateException if the event is not SCHEDULED, or the choice is the current plan, has the wrong
     * length, is outside the date window, fails a room rule, or too few invitees could attend
     */
    public ReplacementPreview previewReplacement(Event event, Room room, TimeInterval slot) {
        if (event == null || room == null || slot == null)
            throw new IllegalArgumentException("Event, room and time are required");
        if (event.getStatus() != EventStatus.SCHEDULED)
            throw new IllegalStateException("Only SCHEDULED events can be replanned, but event " + event.getID()
                    + " is " + event.getStatus());
        Room oldRoom = event.getRoom().orElseThrow();
        TimeInterval oldSlot = event.getScheduled().orElseThrow();
        if (room.equals(oldRoom) && slot.equals(oldSlot))
            throw new IllegalStateException("That is the event's current room and time, choose a different one");

        EventDraft plan = event.getPlan();
        if (slot.durationMinutes() != plan.durationMinutes())
            throw new IllegalStateException("The chosen time lasts " + slot.durationMinutes()
                    + " minutes but the event needs " + plan.durationMinutes());
        if (slot.date().isBefore(plan.windowStart()) || slot.date().isAfter(plan.windowEnd()))
            throw new IllegalStateException("The chosen date " + slot.date() + " is outside the event's window "
                    + plan.windowStart() + " to " + plan.windowEnd());
        for (NamedRule rule : roomRules) {
            RuleResult result = rule.rule().check(room, slot, event);
            if (!result.passed()) throw new IllegalStateException(room.getName() + " can't be used: " + result.reason());
        }

        List<Event> allEvents = events.get();
        List<Integer> eligible = new ArrayList<>();
        Map<Integer, String> reasons = new LinkedHashMap<>();
        List<Integer> losing = new ArrayList<>();
        for (int studentId : plan.invitees()) {
            StudentAvailability free = availability.apply(studentId);
            Optional<String> reason = EligibilityRules.ineligibleReason(studentId, slot, free, event.getID(), allEvents);
            if (reason.isEmpty()) {
                eligible.add(studentId);
            } else {
                reasons.put(studentId, reason.get());
                if (EligibilityRules.ineligibleReason(studentId, oldSlot, free, event.getID(), allEvents).isEmpty())
                    losing.add(studentId);
            }
        }
        if (eligible.size() < plan.minAttendance())
            throw new IllegalStateException("Only " + eligible.size() + " of " + plan.invitees().size()
                    + " invitees can attend at " + slot + ", but the minimum is " + plan.minAttendance());

        // A changed date/time resets every response that isn't already PENDING
        Map<Integer, Response> resets = new LinkedHashMap<>();
        if (!slot.equals(oldSlot))
            for (Map.Entry<Integer, Response> entry : event.getResponses().entrySet())
                if (entry.getValue() != Response.PENDING) resets.put(entry.getKey(), entry.getValue());

        return new ReplacementPreview(event.getID(), oldRoom, oldSlot, room, slot, eligible, reasons, losing, resets);
    }

    /**
     * Tries every room at every 30-minute start in the event's window and ranks the valid ones (section 3 rules)
     * @param event the event to plan
     * @param skipRoom with skipSlot, the one combination to leave out (the current plan when replanning), or null
     * @param skipSlot the time that goes with skipRoom, or null
     * @return the top suggestions and the rejection counts
     */
    private SuggestionResult search(Event event, Room skipRoom, TimeInterval skipSlot) {
        EventDraft plan = event.getPlan();
        List<Event> allEvents = events.get();
        List<Room> allRooms = rooms.get();

        List<Suggestion> valid = new ArrayList<>();
        Map<String, Integer> byRule = new LinkedHashMap<>();
        for (NamedRule rule : roomRules) byRule.put(rule.label(), 0);
        int checked = 0, roomRejections = 0, attendanceRejections = 0;

        for (LocalDate date = plan.windowStart(); !date.isAfter(plan.windowEnd()); date = date.plusDays(1)) {
            for (LocalTime start = OpeningHours.OPEN;
                    !start.plusMinutes(plan.durationMinutes()).isAfter(OpeningHours.CLOSE);
                    start = start.plusMinutes(OpeningHours.STEP_MINUTES)) {
                TimeInterval slot = new TimeInterval(date, start, start.plusMinutes(plan.durationMinutes()));

                // Who can attend does not depend on the room, so work it out once per time
                List<Integer> eligible = new ArrayList<>();
                Map<Integer, String> reasons = new LinkedHashMap<>();
                for (int studentId : plan.invitees()) {
                    Optional<String> reason = EligibilityRules.ineligibleReason(
                            studentId, slot, availability.apply(studentId), event.getID(), allEvents);
                    if (reason.isEmpty()) eligible.add(studentId);
                    else reasons.put(studentId, reason.get());
                }
                boolean enoughPeople = eligible.size() >= plan.minAttendance();

                for (Room room : allRooms) {
                    // The current plan is not a replacement, so it isn't counted at all
                    if (room.equals(skipRoom) && slot.equals(skipSlot)) continue;
                    checked++;
                    String failedRule = firstFailedRule(room, slot, event);
                    if (failedRule != null) {
                        roomRejections++;
                        byRule.merge(failedRule, 1, Integer::sum);
                    } else if (!enoughPeople) {
                        attendanceRejections++;
                    } else {
                        valid.add(new Suggestion(room, slot, eligible, reasons,
                                room.getCapacity() - plan.invitees().size()));
                    }
                }
            }
        }

        valid.sort(Comparator
                .comparingInt((Suggestion s) -> s.eligible().size()).reversed()
                .thenComparing(Suggestion::slot)
                .thenComparingInt(Suggestion::unusedSeats)
                .thenComparingInt(s -> s.room().getID()));
        List<Suggestion> top = List.copyOf(valid.subList(0, Math.min(MAX_SUGGESTIONS, valid.size())));
        return new SuggestionResult(top, valid.size(),
                new NoResultReport(checked, roomRejections, attendanceRejections, byRule));
    }

    /**
     * Runs the room rules in order and returns the label of the first one that fails
     * @return the label of the failed rule, or null if every rule passed
     */
    private String firstFailedRule(Room room, TimeInterval slot, Event event) {
        for (NamedRule rule : roomRules)
            if (!rule.rule().check(room, slot, event).passed()) return rule.label();
        return null;
    }
}
