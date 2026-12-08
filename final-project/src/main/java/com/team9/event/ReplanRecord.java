package com.team9.event;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import com.team9.room.Room;
import com.team9.time.TimeInterval;

/**
 * One entry in an events read only rescheduling history
 * It keeps the plan and responses the event had before a replacement plan was confirmed
 * and the room and time it was moved to.
 *
 * @param oldRoom the room the event was in before the change
 * @param oldSlot the date/time the event had before the change
 * @param oldResponses every invitee's response before the change, in invitee order
 * @param newRoom the room the event was moved to
 * @param newSlot the date/time the event was moved to
 */

public record ReplanRecord(Room oldRoom, TimeInterval oldSlot, Map<Integer, Response> oldResponses,
        Room newRoom, TimeInterval newSlot) {

    /**
     * Checks every field is present and copies the responses so the record never changes
     * @throws IllegalArgumentException if any field is null or a response is null
     */
    public ReplanRecord {
        if (oldRoom == null || oldSlot == null || oldResponses == null || newRoom == null || newSlot == null)
            throw new IllegalArgumentException("Old and new room, time and the old responses are all required");
        for (Map.Entry<Integer, Response> entry : oldResponses.entrySet())
            if (entry.getKey() == null || entry.getValue() == null)
                throw new IllegalArgumentException("Old responses may not contain null");
        oldResponses = Collections.unmodifiableMap(new LinkedHashMap<>(oldResponses));
    }

    // @return true if the date or time changed which means every response was reset to PENDING 
    public boolean timeChanged() {
        return !oldSlot.equals(newSlot);
    }
}
