package com.team9.scheduling;

import java.util.List;
import java.util.function.Supplier;

import com.team9.event.Event;
import com.team9.event.EventStatus;
import com.team9.room.Room;
import com.team9.time.TimeInterval;

/**
 * The room must have no overlapping SCHEDULED event. Intervals are half-open, so an event ending at 14:00
 * does not conflict with one starting at 14:00. DRAFT and CANCELLED events never reserve a room.
 * RoomFreeRule
 */
public class RoomFreeRule implements RoomRule {
    private final Supplier<List<Event>> allEvents;

    /**
     * @param allEvents all the current events
     */
    public RoomFreeRule(Supplier<List<Event>> allEvents) {
        this.allEvents = allEvents;
    }

    /** Fails if another SCHEDULED event already has this room at an overlapping time. */
    @Override
    public RuleResult check(Room room, TimeInterval interval, Event event) {
        for (Event other : allEvents.get()) {
            if (other.getID() == event.getID()) continue;
            if (other.getStatus() != EventStatus.SCHEDULED) continue;
            if (other.getRoom().isEmpty() || other.getScheduled().isEmpty()) continue;
            if (!other.getRoom().get().equals(room)) continue;
            if (other.getScheduled().get().overlaps(interval))
                return RuleResult.fail("room not free: overlaps event " + other.getID()
                        + " (" + other.getScheduled().get() + ")");
        }
        return RuleResult.pass();
    }
}
