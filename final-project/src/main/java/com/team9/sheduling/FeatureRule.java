package com.team9.scheduling;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import com.team9.event.Event;
import com.team9.room.Room;
import com.team9.room.RoomFeature;
import com.team9.time.TimeInterval;

/**
 * The room must provide every feature the event requires.
 * FeatureRule
 */
public class FeatureRule implements RoomRule {

    @Override
    public RuleResult check(Room room, TimeInterval interval, Event event) {
        Set<RoomFeature> missing = EnumSet.noneOf(RoomFeature.class);
        missing.addAll(event.getPlan().requiredFeatures());
        missing.removeAll(room.getFeatures());
        if (missing.isEmpty()) return RuleResult.pass();
        return RuleResult.fail("missing " + missing.stream().map(Enum::name).collect(Collectors.joining(", ")));
    }
}
