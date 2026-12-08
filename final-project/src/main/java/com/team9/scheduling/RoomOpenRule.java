package com.team9.scheduling;

import java.util.Optional;
import java.util.function.BiFunction;

import com.team9.closure.RoomClosure;
import com.team9.event.Event;
import com.team9.room.Room;
import com.team9.time.TimeInterval;

/**
 * The room must not be closed at any point of the time (FR-09, CR-01). Closures are half-open like events,
 * so a closure ending at 10:00 does not block a slot starting at 10:00.
 * RoomOpenRule
 */
public class RoomOpenRule implements RoomRule {
    private final BiFunction<Integer, TimeInterval, Optional<RoomClosure>> blocking;

    /**
     * @param blocking gives the closure that blocks a room at a time, or empty if the room is open
     */
    public RoomOpenRule(BiFunction<Integer, TimeInterval, Optional<RoomClosure>> blocking) {
        if (blocking == null) throw new IllegalArgumentException("A closure lookup is required");
        this.blocking = blocking;
    }

    /** Fails if any closure of the room overlaps the time. */
    @Override
    public RuleResult check(Room room, TimeInterval interval, Event event) {
        Optional<RoomClosure> closure = blocking.apply(room.getID(), interval);
        return closure.isPresent()
                ? RuleResult.fail("room closed: " + room.getName() + " is closed " + closure.get().interval())
                : RuleResult.pass();
    }
}
