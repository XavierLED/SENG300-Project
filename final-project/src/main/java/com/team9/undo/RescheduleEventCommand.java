package com.team9.undo;

import java.util.function.Supplier;

import com.team9.event.Event;
import com.team9.event.EventManager;
import com.team9.event.EventSnapshot;
import com.team9.room.Room;
import com.team9.scheduling.SchedulingService;
import com.team9.time.TimeInterval;

/**
 * Confirms a replacement plan for a scheduled event (FR-10 / CR-02). Undo puts back the previous room, time,
 * responses and history as one step (FR-08); redo rechecks and applies it again.
 * RescheduleEventCommand
 */
public class RescheduleEventCommand implements Command {
    private final Supplier<EventManager> events;
    private final Supplier<SchedulingService> scheduling;
    private final int eventId;
    private final Room room;
    private final TimeInterval slot;
    private EventSnapshot before;

    /**
     * @param events gives the current event manager (looked up each time, since loading replaces it)
     * @param scheduling gives a scheduling service built on the current data, used to recheck the choice
     * @param eventId the scheduled event to move
     * @param room the new room
     * @param slot the new date/time
     */
    public RescheduleEventCommand(Supplier<EventManager> events, Supplier<SchedulingService> scheduling,
            int eventId, Room room, TimeInterval slot) {
        this.events = events;
        this.scheduling = scheduling;
        this.eventId = eventId;
        this.room = room;
        this.slot = slot;
    }

    /** Rechecks the choice against the current data, then moves the event. Throws and changes nothing if it is no longer valid. */
    @Override
    public void execute() {
        Event event = events.get().getEvent(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown event ID: " + eventId));
        scheduling.get().previewReplacement(event, room, slot); // throws if out of date or invalid
        EventSnapshot snapshot = events.get().snapshot(eventId);
        events.get().reschedule(eventId, room, slot);
        before = snapshot; // only kept once the change succeeded
    }

    /** Puts back the previous plan, responses and history */
    @Override
    public void undo() {
        if (before == null) throw new IllegalStateException("Nothing to undo, the replacement never ran");
        events.get().restoreSnapshot(before);
    }

    @Override
    public String describe() {
        return "Replan event " + eventId + " to " + room.getName() + " at " + slot;
    }
}
