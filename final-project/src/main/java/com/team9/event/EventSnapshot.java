package com.team9.event;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.team9.room.Room;
import com.team9.time.TimeInterval;


public record EventSnapshot(int eventId, EventDraft plan, EventStatus status, Map<Integer, Response> responses,
        Room room, TimeInterval scheduled, List<ReplanRecord> history) {

    // Copies the responses and history so the snapshot can't change after it is taken 
    public EventSnapshot {
        responses = Collections.unmodifiableMap(new LinkedHashMap<>(responses));
        history = List.copyOf(history);
    }

   
    static EventSnapshot of(Event event) {
        return new EventSnapshot(event.getID(), event.getPlan(), event.getStatus(), event.getResponses(),
                event.getRoom().orElse(null), event.getScheduled().orElse(null), event.getHistory());
    }
}
