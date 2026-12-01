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
import java.util.function.IntPredicate;
 
import com.team9.room.Room;
import com.team9.time.TimeInterval;

/**
 * Creates, edits, and looks up events for CampusPlan.
 * EventManager
 */
public class EventManager {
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