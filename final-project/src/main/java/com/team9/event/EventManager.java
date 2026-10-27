package com.team9.event;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.IntPredicate;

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
}