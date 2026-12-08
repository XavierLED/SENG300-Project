package com.team9.event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.team9.room.Room;
import com.team9.time.TimeInterval;

/**
 * Represents one event within CampusPlan.
 * *Note* Event does not validate anything itself. Rules are enforced by EventDraft and EventManager,
 * and only EventManager (same package) is meant to call the package-private mutators.
 * Event
 */
public class Event {
    private final int id;
    private EventDraft plan;
    private EventStatus status = EventStatus.DRAFT;
    //Attendance response only, student availability is held in StudentAvailability
    private Map<Integer, Response> responses;
    // Only set once the event is scheduled (P2)
    private Room room;
    private TimeInterval scheduled;
    // Read-only record of every confirmed replacement plan, oldest first (FR-10)
    private List<ReplanRecord> history = new ArrayList<>();

    /**
     * Private constructor only called by EventManager
     * @param id the immutable ID of the event
     * @param plan the planning fields for the event
     */
    Event(int id, EventDraft plan) {
        this.id = id;
        this.plan = plan;
        this.responses = pendingFor(plan);
    }

    /**
     * Builds a map of the responses of every invitee
     * @param plan the planning fields of the event
     * @return a new mutable map from student ID's to their availability
     */
    private static Map<Integer, Response> pendingFor(EventDraft plan) {
        Map<Integer, Response> map = new LinkedHashMap<>();
        for (int studentId : plan.invitees()) map.put(studentId, Response.PENDING);
        return map;
    }

    /** @return the ID of the event */
    public int getID() {
        return id;
    }

    /** @return the current planning fields */
    public EventDraft getPlan() {
        return plan;
    }

    /** @return Status of the event */
    public EventStatus getStatus() {
        return status;
    }

    /** @return an unmodifiable view of each invitee's availability */
    public Map<Integer, Response> getResponses() {
        return Collections.unmodifiableMap(responses);
    }

    /** @return the reserved room for the event */
    public Optional<Room> getRoom() {
        return Optional.ofNullable(room);
    }

    /** @return the scheduled date and time of the event */
    public Optional<TimeInterval> getScheduled() {
        return Optional.ofNullable(scheduled);
    }

    /** @return the rescheduling history, oldest first. Read only, empty if the event was never replanned */
    public List<ReplanRecord> getHistory() {
        return List.copyOf(history);
    }

    /**
     * Replaces the plan and resets every response to PENDING for the new invitee list.
     * Only meant to be called by EventManager on a DRAFT event.
     * @param newPlan the new validated plan
     */
    void replacePlan(EventDraft newPlan) {
        this.plan = newPlan;
        this.responses = pendingFor(newPlan);
    }
    
    /**
     * Sets ones invitee's response. Only meant to be called by EventManager.recordResponse
     * Pre-validated by that call.
     * @param studentId, the invitee, already checked to be invited
     * @param response, the new response
     */
    void setResponse(int studentId, Response response) {
    	responses.put(studentId, response);
    }
    
    /**
     * Sets the saved stae ofa this event when it loaded from storage
     * @param status, the saved status
     * @param responses, the saved responses. Already checked to cover exactly the invitees
     * @param room, the saved room (or null if none)
     * @param scheduled, the saved date/time (or null)
     */
    void restore(EventStatus status, Map<Integer, Response> responses, Room room, TimeInterval scheduled) {
    	this.status = status;
    	//Copy so later changes to the caller's map can't change this event
    	this.responses = new LinkedHashMap<>(responses);
    	this.room = room;
    	this.scheduled = scheduled;
    }

    // Reserves a room and time for this event and marks it SCHEDULED.
    
    void schedule(Room room, TimeInterval slot) {
        this.status = EventStatus.SCHEDULED;
        this.room = room;
        this.scheduled = slot;
    }

    // Marks this event CANCELLED. The room, time, and responses are kept as a record
     
    void cancel() {
        this.status = EventStatus.CANCELLED;
    }

    /**
     * Moves a SCHEDULED event to a new room and time (FR-10). The old plan and responses are added to the history first.
     * A changed date or time resets every response to PENDING; a room-only change keeps them.
     * Only meant to be called by EventManager.reschedule, after every rule has been rechecked.
     * @param newRoom the room to move to
     * @param newSlot the date/time to move to
     */
    void reschedule(Room newRoom, TimeInterval newSlot) {
        ReplanRecord record = new ReplanRecord(room, scheduled, responses, newRoom, newSlot);
        history.add(record);
        if (record.timeChanged())
            this.responses = pendingFor(plan);
        this.room = newRoom;
        this.scheduled = newSlot;
    }

    /**
     * Replaces the whole history, used by undo and when loading saved data.
     * Only meant to be called by EventManager.
     * @param saved the history to put back, oldest first
     */
    void restoreHistory(List<ReplanRecord> saved) {
        this.history = new ArrayList<>(saved);
    }

    /** Implements hashcode via ID */
    @Override
    public int hashCode() {
        return id;
    }

    /** Implements equals via comparison of the IDs */
    @Override
    public boolean equals(Object o) {
        return o instanceof Event e && e.id == this.id;
    }

    /** Returns: ID: [id of event] | [title of event] | [status of event] | Invitees: [number of invitees] */
    @Override
    public String toString() {
        return String.format("ID: %d | %s | %s | Invitees: %d", id, plan.title(), status, plan.invitees().size());
    }
}