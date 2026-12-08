package com.team9.event;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiPredicate;
import java.util.function.IntPredicate;
 
import com.team9.room.Room;
import com.team9.time.TimeInterval;

/**
 * Creates, edits, and looks up events for CampusPlan.
 * EventManager
 */
public class EventManager implements CommitmentChecker {
    private final IntPredicate studentExists;
    private final Map<Integer, Event> events = new TreeMap<>();
    private int nextId = 1;

    /**
     * Creates a manager with no events
     * @param studentExists wether or not a student exists
     */
    public EventManager(IntPredicate studentExists) {
        this.studentExists = studentExists;
    }

    /**
     * Checks that every invitee is an existing student
     * @param draft the draft to check
     * @throws IllegalArgumentException if any invitee ID is unknown
     */
    private void checkReferences(EventDraft draft) {
        for (int studentId : draft.invitees())
            if (!studentExists.test(studentId)) throw new IllegalArgumentException("Unknown student ID: " + studentId);
    }

    /**
     * Creates a new draft event
     * @param draft the planning fields
     * @return the new event
     * @throws IllegalArgumentException if the draft is null or an invitee does not exist
     */
    public Event createDraft(EventDraft draft) throws IllegalArgumentException {
        if (draft == null) throw new IllegalArgumentException("Draft is required");
        checkReferences(draft);
        Event event = new Event(nextId, draft);
        events.put(nextId, event);
        nextId++;
        return event;
    }
    
    /**
     * Rebuilds an event exactly as it was saved, keeping its ID. Used by the storage layer when loading (FR-03)
     * Everything is validated BEFORE anything is stored, so bad record changes nothing (NFR-02)
     * After a successful restore, new events get IDs larger than every restored ID
     * 
     * @param id, the saved ID of the event, must be positive and not already in use
     * @param plan, the saved planning fields
     * @param status, the saved status
     * @param responses, the saved responses, must contain exactly one non-null response per invitee
     * @param room, the saved room, null if none. Must be given together with 'scheduled'
     * @param scheduled, the saved date/time. Null if none. Must fit plan's duration/date window
     * @return the restored event
     * @throws IllegalArgumentException if ID is invalid/duplicated, anything needed is null/doesn't exist, etc.
     */
    public Event restoreEvent(int id, EventDraft plan, EventStatus status, Map<Integer, Response> responses, Room room, TimeInterval scheduled) throws IllegalArgumentException {
    	return restoreEvent(id, plan, status, responses, room, scheduled, List.of());
    }

    /**
     * Rebuilds an event exactly as it was saved, including its rescheduling history (FR-10).
     * Same rules as the version without history. Older saved files have no history, so pass an empty list.
     *
     * @param history, the saved rescheduling history, oldest first. Must not be null or contain null
     * @return the restored event
     * @throws IllegalArgumentException if anything is invalid, including a null history or history entry
     */
    public Event restoreEvent(int id, EventDraft plan, EventStatus status, Map<Integer, Response> responses, Room room, TimeInterval scheduled,
    		List<ReplanRecord> history) throws IllegalArgumentException {
    	if (history == null) throw new IllegalArgumentException("History is required (use an empty list if there is none)");
    	for (ReplanRecord record : history)
    		if (record == null) throw new IllegalArgumentException("History may not contain null");
    	if (id < 1) throw new IllegalArgumentException("Event ID must be positive " + id);
    	if (events.containsKey(id)) throw new IllegalArgumentException("Duplicate event ID: " + id);
    	if (plan == null || status == null || responses == null) {
    		throw new IllegalArgumentException("Plan, status, responses are all required");
    	}
    	checkReferences(plan);
    	
    	//Responses must cover exactly the invitees, with no null keys/values
    	for (Map.Entry<Integer, Response> entry : responses.entrySet()) {
    		if (entry.getKey() == null || entry.getValue() == null)
    			throw new IllegalArgumentException("Responses may not contain null");
    	}
    	
    	//Status, room and time must agree with each other
    	Set<Integer> invitees = new HashSet<>(plan.invitees());
    	if (!invitees.equals(responses.keySet())) 
    		throw new IllegalArgumentException("Responses must cover exactly the invited students");
    	
    	if ((room == null) != (scheduled == null)) 
    		throw new IllegalArgumentException("Room and schedule time must be given together");
    	if (status == EventStatus.SCHEDULED && room == null)
    		throw new IllegalArgumentException("A SCHEDULED event needs a room and a scheduled time");
    	if (status == EventStatus.DRAFT && room != null)
    		throw new IllegalArgumentException("A DRAFT event cannot have a room or a scheduled time");
    	if (scheduled != null) {
    		if (scheduled.durationMinutes() != plan.durationMinutes())
    			throw new IllegalArgumentException("Scheduled time doesn't match the event duration");
    		if (scheduled.date().isBefore(plan.windowStart()) || scheduled.date().isAfter(plan.windowEnd()))
    			throw new IllegalArgumentException("Scheduled date is outside the event's date window");
    	}
    	
    	//Everything is valid, now data is unchanged. Responses stored in invitee order
    	Map<Integer, Response> ordered = new LinkedHashMap<>();
    	for (int studentId : plan.invitees()) {
    		ordered.put(studentId, responses.get(studentId));
    	}
    	Event event = new Event(id, plan);
    	event.restore(status, ordered, room, scheduled);
    	event.restoreHistory(history);
    	events.put(id, event);
    	
    	//Keep generated IDs unique after loading
    	nextId = Math.max(nextId, id+1);
    	return event;
    }

    /**
     * Replaces the plan of a draft event. Responses are reset to PENDING for the new invitee list.
     * @param id the ID of the event to edit
     * @param draft the new planning fields
     * @return the edited event
     * @throws IllegalArgumentException if the event is unknown or not a draft, the draft is null,
     * or an invitee does not exist
     */
    public Event editDraft(int id, EventDraft draft) throws IllegalArgumentException {
        Event event = events.get(id);
        if (event == null) throw new IllegalArgumentException("Unknown event ID: " + id);
        if (event.getStatus() != EventStatus.DRAFT)
            throw new IllegalArgumentException("Only DRAFT events can be edited, but event " + id + " is " + event.getStatus());
        if (draft == null) throw new IllegalArgumentException("Draft is required");
        checkReferences(draft);
        event.replacePlan(draft);
        return event;
    }
    
    /**
     * Records one invitee's response, this checks only the rules that belong to the event itself.
     * It doesn't check availability or clashes with other events
     * @param eventId, the ID of the event
     * @param studentId, the invitee answering
     * @param response, the new response
     * @return true if the response changed, false if it already had a value
     * @throws IllegalArgumentException if the event is unknown, cancelled, response is null, student not invited, or ACCEPTED is set on event that isn't SCHEDULED
     */
    public boolean recordResponse(int eventId, int studentId, Response response) throws IllegalArgumentException {
    	Event event = events.get(eventId);
    	if (event == null) throw new IllegalArgumentException("Unknown event ID: " + eventId);
    	if (response == null) throw new IllegalArgumentException("A response is required");
    	if (event.getStatus() == EventStatus.CANCELLED)
    		throw new IllegalArgumentException("Event " + eventId + " is cancelled, its responses cannot be changed");
    	if (!event.getResponses().containsKey(studentId))
    		throw new IllegalArgumentException("Student " + studentId + " is not invited to event " + eventId);
    	if (response == Response.ACCEPTED && event.getStatus() != EventStatus.SCHEDULED)
    		throw new IllegalArgumentException("A student can only accept a SCHEDULED event, but event is " + event.getStatus());
    	if (response == Response.ACCEPTED && event.getStatus() != EventStatus.SCHEDULED)
    		throw new IllegalArgumentException();
    	if (event.getResponses().get(studentId) == response) return false;
    	
    	event.setResponse(studentId, response);
    	return true;
    }

    /**
     * Find an event by ID
     * @param id the ID of the event
     * @return the matching event, empty if it doesn't exist
     */
    public Optional<Event> getEvent(int id) {
        return Optional.ofNullable(events.get(id));
    }

    /**
     * Gets every event
     * @return a list of all events ordered by ID ascending
     */
    public List<Event> getAll() {
        return List.copyOf(events.values());
    }


    /**
     * Finds an event or throws IllegalArgumentException.
     * @param id the event ID
     * @return the event
     * @throws IllegalArgumentException if there is no event with that ID
     */
    private Event require(int id) {
        Event event = events.get(id);
        if (event == null) throw new IllegalArgumentException("Unknown event ID: " + id);
        return event;
    }

    @Override
    public List<Event> acceptedEventsDuring(int studentId, TimeInterval interval) {
        if (interval == null) throw new IllegalArgumentException("Interval is required");
        return events.values().stream()
                .filter(e -> e.getStatus() == EventStatus.SCHEDULED)
                .filter(e -> e.getResponses().get(studentId) == Response.ACCEPTED)
                .filter(e -> e.getScheduled().map(slot -> slot.overlaps(interval)).orElse(false))
                .toList();
    }

    /**
     * Lists events by date (FR-07), optionally only one status and/or only one date.
     * An event with a scheduled time is placed at its scheduled date and start time. An event with no
     * scheduled time (such as a draft) is placed at the start of its date window, before any event
     * scheduled on that same day. Ties are broken by ID, so the order never changes between calls.
     * @param status the status to keep, or null to keep every status
     * @param date the date to keep, or null to keep every date. An event with a scheduled time is on its
     * scheduled date. An event with no scheduled time is on every day of its date window.
     * @return the matching events, earliest first
     */
    public List<Event> listByDate(EventStatus status, LocalDate date) {
        return events.values().stream()
                .filter(event -> status == null || event.getStatus() == status)
                .filter(event -> date == null || isOn(event, date))
                .sorted(Comparator.comparing(EventManager::sortTime).thenComparingInt(Event::getID))
                .toList();
    }

    /**
     * Checks whether an invited person can attend a slot and they  havent accepted another event
     * @param studentId the invitee
     * @param slot the proposed date/time
     * @param isAvailable whether the student's availability covers the slot
     * @return true if the invitee is eligible
     */
    private boolean isEligible(int studentId, TimeInterval slot, BiPredicate<Integer, TimeInterval> isAvailable) {
        return isAvailable.test(studentId, slot) && acceptedEventsDuring(studentId, slot).isEmpty();
    }

    /**
     * Confirms a chosen room and time for a draft event.
     *
     * @param eventId the draft event to schedule
     * @param room the chosen room
     * @param slot the chosen date and start/end time
     * @param isAvailable whether a student's availability covers a slot (from AvailabilityManager)
     * @return the scheduled event
     * @throws IllegalArgumentException if the event is unknown or an argument is null
     * @throws IllegalStateException if the event is not a DRAFT, or the choice is out of date or breaks a rule:
     * wrong duration, outside the date window, room too small, missing a feature, room already booked,
     * or not enough eligible invitees
     */
    public Event confirm(int eventId, Room room, TimeInterval slot, BiPredicate<Integer, TimeInterval> isAvailable) {
        Event event = require(eventId);
        if (room == null || slot == null || isAvailable == null)
            throw new IllegalArgumentException("Room, time and availability are required");
        if (event.getStatus() == EventStatus.CANCELLED)
            throw new IllegalStateException("Event " + eventId + " is cancelled and cannot be scheduled again");
        if (event.getStatus() != EventStatus.DRAFT)
            throw new IllegalStateException("Only DRAFT events can be confirmed, but event " + eventId + " is " + event.getStatus());

        EventDraft plan = event.getPlan();
        if (slot.durationMinutes() != plan.durationMinutes())
            throw new IllegalStateException("The chosen time lasts " + slot.durationMinutes()
                    + " minutes but the event needs " + plan.durationMinutes());
        if (slot.date().isBefore(plan.windowStart()) || slot.date().isAfter(plan.windowEnd()))
            throw new IllegalStateException("The chosen date " + slot.date() + " is outside the event's window "
                    + plan.windowStart() + " to " + plan.windowEnd());
        if (room.getCapacity() < plan.invitees().size())
            throw new IllegalStateException(room.getName() + " holds " + room.getCapacity()
                    + " but the event invites " + plan.invitees().size());
        if (!room.getFeatures().containsAll(plan.requiredFeatures()))
            throw new IllegalStateException(room.getName() + " is missing a required feature (needs "
                    + plan.requiredFeatures() + ", has " + room.getFeatures() + ")");

        for (Event other : events.values()) {
            if (other.getID() == eventId || other.getStatus() != EventStatus.SCHEDULED) continue;
            boolean sameRoom = other.getRoom().map(room::equals).orElse(false);
            boolean overlaps = other.getScheduled().map(slot::overlaps).orElse(false);
            if (sameRoom && overlaps)
                throw new IllegalStateException(room.getName() + " is already booked at that time by event "
                        + other.getID() + " (" + other.getPlan().title() + ", " + other.getScheduled().get() + ")");
        }

        long eligible = plan.invitees().stream().filter(id -> isEligible(id, slot, isAvailable)).count();
        if (eligible < plan.minAttendance())
            throw new IllegalStateException("Only " + eligible + " of " + plan.invitees().size()
                    + " invitees can attend at " + slot + ", but the minimum is " + plan.minAttendance());

        // Every check passed, only now does anything change
        event.schedule(room, slot);
        return event;
    }

    /**
     * Cancels an event, The event, its room/time, and its responses are kept as a record, but the room and
     * the invited people's accepted time are freed up because conflict checks only count SCHEDULED events.
     *
     * @param eventId the event to cancel
     * @return the cancelled event
     * @throws IllegalArgumentException if the event is unknown
     * @throws IllegalStateException if the event is already cancelled
     */
    public Event cancel(int eventId) {
        Event event = require(eventId);
        if (event.getStatus() == EventStatus.CANCELLED)
            throw new IllegalStateException("Event " + eventId + " is already cancelled");
        event.cancel();
        return event;
    }

    

    /**
     * Moves a SCHEDULED event to a new room and time. The old plan and responses go into the
     * events read only history. A changed date or time resets every response to PENDING, a room only change keeps them.
     * Who can attend and room closures are checked by SchedulingService.previewReplacement, which must be called
     * first. This method rechecks everything it can on its own, and changes nothing if
     * any check fails.
     *
     * @param eventId the scheduled event to move
     * @param room the new room
     * @param slot the new date and start/end time
     * @return the rescheduled event
     * @throws IllegalArgumentException if the event is unknown or the room or slot is null
     * @throws IllegalStateException if the event is not SCHEDULED, the choice is the current room and time,
     * the time has the wrong length or is outside the date window, the room is too small or missing a feature,
     * or another scheduled event already has the room at that time
     */
    public Event reschedule(int eventId, Room room, TimeInterval slot) {
        Event event = require(eventId);
        if (room == null || slot == null)
            throw new IllegalArgumentException("Room and time are required");
        if (event.getStatus() != EventStatus.SCHEDULED)
            throw new IllegalStateException("Only SCHEDULED events can be replanned, but event " + eventId + " is " + event.getStatus());
        if (room.equals(event.getRoom().orElse(null)) && slot.equals(event.getScheduled().orElse(null)))
            throw new IllegalStateException("That is the event's current room and time, choose a different one");

        EventDraft plan = event.getPlan();
        if (slot.durationMinutes() != plan.durationMinutes())
            throw new IllegalStateException("The chosen time lasts " + slot.durationMinutes()
                    + " minutes but the event needs " + plan.durationMinutes());
        if (slot.date().isBefore(plan.windowStart()) || slot.date().isAfter(plan.windowEnd()))
            throw new IllegalStateException("The chosen date " + slot.date() + " is outside the event's window "
                    + plan.windowStart() + " to " + plan.windowEnd());
        if (room.getCapacity() < plan.invitees().size())
            throw new IllegalStateException(room.getName() + " holds " + room.getCapacity()
                    + " but the event invites " + plan.invitees().size());
        if (!room.getFeatures().containsAll(plan.requiredFeatures()))
            throw new IllegalStateException(room.getName() + " is missing a required feature (needs "
                    + plan.requiredFeatures() + ", has " + room.getFeatures() + ")");

        // The event's own booking is ignored, every other scheduled event still counts
        for (Event other : events.values()) {
            if (other.getID() == eventId || other.getStatus() != EventStatus.SCHEDULED) continue;
            boolean sameRoom = other.getRoom().map(room::equals).orElse(false);
            boolean overlaps = other.getScheduled().map(slot::overlaps).orElse(false);
            if (sameRoom && overlaps)
                throw new IllegalStateException(room.getName() + " is already booked at that time by event "
                        + other.getID() + " (" + other.getPlan().title() + ", " + other.getScheduled().get() + ")");
        }

        // Every check passed, only now does anything change
        event.reschedule(room, slot);
        return event;
    }

    // ------------------------------------------------------------------ FR-08: undo support

    /**
     * Removes a draft event again. Used only to undo the creation of a draft (FR-08), so the draft must
     * not have been scheduled or cancelled. If it was the most recently created event its ID is handed out again.
     * @param eventId the draft to remove
     * @throws IllegalArgumentException if the event is unknown
     * @throws IllegalStateException if the event is not a DRAFT
     */
    public void removeDraft(int eventId) {
        Event event = require(eventId);
        if (event.getStatus() != EventStatus.DRAFT)
            throw new IllegalStateException("Only a DRAFT event can be removed, but event " + eventId + " is " + event.getStatus());
        events.remove(eventId);
        if (eventId == nextId - 1) nextId = eventId;
    }

    /**
     * Copies the current state of an event so it can be put back later
     * @param eventId the event
     * @return the snapshot
     * @throws IllegalArgumentException if the event is unknown
     */
    public EventSnapshot snapshot(int eventId) {
        return EventSnapshot.of(require(eventId));
    }

    /**
     * Puts an event back exactly as it was when the snapshot was taken
     * @param snapshot a snapshot from snapshot(int)
     * @throws IllegalArgumentException if the snapshot is null or its event is unknown
     */
    public void restoreSnapshot(EventSnapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("Snapshot is required");
        Event event = require(snapshot.eventId());
        event.replacePlan(snapshot.plan());
        event.restore(snapshot.status(), snapshot.responses(), snapshot.room(), snapshot.scheduled());
        event.restoreHistory(snapshot.history());
    }

    /**
     * Checks whether an event falls on a date
     * @param event the event
     * @param date the date
     * @return true if it is scheduled on that date, or it has no scheduled time and the date is in its window
     */
    private static boolean isOn(Event event, LocalDate date) {
        return event.getScheduled()
                .map(slot -> slot.date().equals(date))
                .orElse(!date.isBefore(event.getPlan().windowStart()) && !date.isAfter(event.getPlan().windowEnd()));
    }

    /**
     * Gets the time an event is sorted by in listByDate
     * @param event the event
     * @return its scheduled start, or the first day of its window at midnight if it has no scheduled time
     */
    private static LocalDateTime sortTime(Event event) {
        return event.getScheduled()
                .map(slot -> slot.date().atTime(slot.start()))
                .orElse(event.getPlan().windowStart().atStartOfDay());
    }
}
