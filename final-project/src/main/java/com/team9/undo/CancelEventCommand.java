package com.team9.undo;
import java.util.function.Supplier;
import com.team9.event.EventManager;
import com.team9.event.EventSnapshot;

// Cancels an event. Undo restores its previous status, room, time and responses 
 
public class CancelEventCommand implements Command {
    private final Supplier<EventManager> events;
    private final int eventId;
    private EventSnapshot before;

    /**
     * @param events gives the current event manager (looked up each time, since loading replaces it)
     * @param eventId the event to cancel
     */
    public CancelEventCommand(Supplier<EventManager> events, int eventId) {
        this.events = events;
        this.eventId = eventId;
    }

    // Cancels the event. Throws error and changes nothing if it is unknown or already cancelled.
    @Override
    public void execute() {
        EventSnapshot snapshot = events.get().snapshot(eventId);
        events.get().cancel(eventId);
        before = snapshot;
    }

    // Puts the event back exactly as it was before cancelling
    @Override
    public void undo() {
        if (before == null) throw new IllegalStateException("Nothing to undo, the cancel never ran");
        events.get().restoreSnapshot(before);
    }

    @Override
    public String describe() {
        return "Cancel event " + eventId;
    }
}
