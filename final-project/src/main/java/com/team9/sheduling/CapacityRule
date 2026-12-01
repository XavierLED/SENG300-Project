package com.team9.scheduling;

import com.team9.event.Event;
import com.team9.room.Room;
import com.team9.time.TimeInterval;

/**
 * The room must hold every invitee, even if only some of them are eligible
 * CapacityRule
 */
public class CapacityRule implements RoomRule {

    @Override
    public RuleResult check(Room room, TimeInterval interval, Event event) {
        int invitees = event.getPlan().invitees().size();
        if (room.getCapacity() < invitees)
            return RuleResult.fail("room too small (capacity " + room.getCapacity() + ", " + invitees + " invitees)");
        return RuleResult.pass();
    }
}
