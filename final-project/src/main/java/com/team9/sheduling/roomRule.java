package com.team9.scheduling;

import java.util.List;
import java.util.Optional;

import com.team9.event.Event;
import com.team9.room.Room;
import com.team9.time.TimeInterval;

/**
 *Strategy interface for one room-level scheduling rule
 *Each rule answers one question about a candidate and if the answer is no says why
 *SchedulingService holds a list of rules and runs them in a fixed order, so new rules are added as a new class without changing the scheduler.
 *RoomRule
 */
public interface RoomRule {

    /**
     * Checks one candidate against this rule. Must not change any data.
     * @param room the candidate room
     * @param interval the candidate date and start/end time
     * @param event the event being planned
     * @return a passing result, or a failing result with the reason
     */
    RuleResult check(Room room, TimeInterval interval, Event event);

    /**
     * Runs the rules in list order and stops at the first failure. Order matters because the "no result"
     * report counts each rejected candidate once, under the first rule it failed.
     * @param rules the rules, in the order they must run
     * @param room the candidate room
     * @param interval the candidate interval
     * @param event the event being planned
     * @return the first failing result, or empty if every rule passed
     */
    static Optional<RuleResult> firstFailure(List<? extends RoomRule> rules, Room room, TimeInterval interval, Event event) {
        for (RoomRule rule : rules) {
            RuleResult result = rule.check(room, interval, event);
            if (!result.passed()) return Optional.of(result);
        }
        return Optional.empty();
    }
}
