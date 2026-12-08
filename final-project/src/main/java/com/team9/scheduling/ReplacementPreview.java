package com.team9.scheduling;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

import com.team9.event.Response;
import com.team9.room.Room;
import com.team9.time.TimeInterval;

/**
 * What would happen if a replacement plan were confirmed (FR-10 / CR-02). Building one changes nothing.
 *
 * @param eventId the event being replanned
 * @param oldRoom the event's current room
 * @param oldSlot the event's current date/time
 * @param newRoom the proposed room
 * @param newSlot the proposed date/time
 * @param eligible the invitees who could attend the new time, in invitee order
 * @param ineligibleReasons why each other invitee could not attend the new time
 * @param losingEligibility invitees who could attend the old time but not the new one
 * @param responsesReset the current response of every invitee whose response would go back to PENDING.
 * Empty for a room-only change, since that keeps every response.
 */
public record ReplacementPreview(int eventId, Room oldRoom, TimeInterval oldSlot, Room newRoom, TimeInterval newSlot,
        List<Integer> eligible, Map<Integer, String> ineligibleReasons, List<Integer> losingEligibility,
        Map<Integer, Response> responsesReset) {

    /** Copies the lists and maps so the preview can't change after it is built */
    public ReplacementPreview {
        eligible = List.copyOf(eligible);
        ineligibleReasons = Collections.unmodifiableMap(new LinkedHashMap<>(ineligibleReasons));
        losingEligibility = List.copyOf(losingEligibility);
        responsesReset = Collections.unmodifiableMap(new LinkedHashMap<>(responsesReset));
    }

    /** @return true if the date or time changes, which resets every response to PENDING */
    public boolean timeChanged() {
        return !oldSlot.equals(newSlot);
    }

    /**
     * Builds a readable description for the user to check before confirming
     * @param nameOf gives a student's name from their ID
     * @return the description
     */
    public String describe(IntFunction<String> nameOf) {
        StringBuilder text = new StringBuilder();
        text.append("Current plan:  ").append(oldRoom.getName()).append(" on ").append(oldSlot).append('\n');
        text.append("Proposed plan: ").append(newRoom.getName()).append(" on ").append(newSlot).append('\n');
        text.append(eligible.size()).append(" can attend: ")
                .append(String.join(", ", eligible.stream().map(nameOf::apply).toList())).append('\n');
        for (Map.Entry<Integer, String> entry : ineligibleReasons.entrySet())
            text.append("   Cannot attend: ").append(nameOf.apply(entry.getKey())).append(" - ")
                    .append(entry.getValue()).append('\n');
        text.append("Losing eligibility: ").append(losingEligibility.isEmpty() ? "nobody"
                : String.join(", ", losingEligibility.stream().map(nameOf::apply).toList())).append('\n');
        if (!timeChanged()) {
            text.append("Only the room changes, so every response is kept.\n");
        } else if (responsesReset.isEmpty()) {
            text.append("The time changes, so responses reset to PENDING (none are set yet).\n");
        } else {
            text.append("The time changes, so these responses reset to PENDING:\n");
            for (Map.Entry<Integer, Response> entry : responsesReset.entrySet())
                text.append("   ").append(nameOf.apply(entry.getKey())).append(" (was ").append(entry.getValue()).append(")\n");
        }
        return text.toString();
    }
}
