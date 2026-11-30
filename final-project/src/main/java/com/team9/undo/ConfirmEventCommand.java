package com.team9.undo;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import com.team9.event.EventManager;
import com.team9.event.EventSnapshot;
import com.team9.room.Room;
import com.team9.time.TimeInterval;

// Confirms a room and time for a draft event 

public class ConfirmEventCommand implements Command {
    private final Supplier<EventManager> events;
    private final int eventId;
    private final Room room;
    private final TimeInterval slot;
    private final BiPredicate<Integer, TimeInterval> isAvailable;
    private EventSnapshot before;

    /**
     * @param events gives the current event manager (looked up each time, since loading replaces it)
     * @param eventId the draft event to schedule
     * @param room the chosen room
     * @param slot the chosen date/time
     * @param isAvailable whether a student's availability covers a slot
     */
    public ConfirmEventCommand(Supplier<EventManager> events, int eventId, Room room, TimeInterval slot,
            BiPredicate<Integer, TimeInterval> isAvailable) {
        this.events = events;
        this.eventId = eventId;
        this.room = room;
        this.slot = slot;
        this.isAvailable = isAvailable;
    }

    // Rechecks and schedules the event, will throw error if it fails
    @Override
    public void execute() {
        EventSnapshot snapshot = events.get().snapshot(eventId);
        events.get().confirm(eventId, room, slot, isAvailable);
        before = snapshot; // only kept once confirm succeeded
    }

    // Puts the event back to how it was before confirming
    @Override
    public void undo() {
        if (before == null) throw new IllegalStateException("Nothing to undo, the confirm never ran");
        events.get().restoreSnapshot(before);
    }

    @Override
    public String describe() {
        return "Confirm event " + eventId + " in " + room.getName() + " at " + slot;
    }
}
