package com.team9.scheduling;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

import com.team9.room.Room;
import com.team9.time.TimeInterval;

/**
 * One valid room and time for an event (FR-04), with the reason each invitee who cannot attend cannot.
 * Suggestion
 * @param room the suggested room
 * @param slot the suggested date and start/end time
 * @param eligible IDs of the invitees who could attend, in invite order
 * @param ineligibleReasons for each invitee who could not attend, why (in invite order)
 * @param unusedSeats how many seats the room has beyond the number of invitees
 */
public record Suggestion(Room room, TimeInterval slot, List<Integer> eligible, Map<Integer, String> ineligibleReasons,
                         int unusedSeats) {

    /** Copies the collections so the suggestion cannot be changed afterwards (the invite order is kept) */
    public Suggestion {
        eligible = List.copyOf(eligible);
        ineligibleReasons = Collections.unmodifiableMap(new LinkedHashMap<>(ineligibleReasons));
    }

    /**
     * Explains this suggestion in plain text: the room, who can attend, and who cannot and why
     * @param nameOf turns a student ID into the name to show
     * @return multi-line text
     */
    public String describe(IntFunction<String> nameOf) {
        StringBuilder text = new StringBuilder();
        text.append(room.getName()).append(" (capacity ").append(room.getCapacity()).append(", ")
                .append(unusedSeats).append(" unused seats) on ").append(slot).append('\n');
        text.append("   ").append(eligible.size()).append(" can attend: ");
        text.append(String.join(", ", eligible.stream().map(id -> nameOf.apply(id)).toList())).append('\n');
        for (Map.Entry<Integer, String> entry : ineligibleReasons.entrySet())
            text.append("   Cannot attend: ").append(nameOf.apply(entry.getKey())).append(" - ")
                    .append(entry.getValue()).append('\n');
        return text.toString();
    }
}
