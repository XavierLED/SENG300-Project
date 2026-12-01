package com.team9.undo;

import java.util.function.Supplier;

import com.team9.app.AttendanceService;
import com.team9.event.EventManager;
import com.team9.event.EventSnapshot;
import com.team9.event.Response;

/**
 * Records one invitee's response through AttendanceService, so the eligibility rules are applied.
 * Undo puts the event back as it was. A response that was already the same changes nothing, and
 * changed() says so, so the caller can keep it out of the history.
 * RecordResponseCommand
 */
public class RecordResponseCommand implements Command {
    private final Supplier<AttendanceService> attendance;
    private final Supplier<EventManager> events;
    private final int eventId;
    private final int studentId;
    private final Response response;
    private EventSnapshot before;
    private boolean changed;

    /**
     * @param attendance gives the current attendance service (looked up each time, since loading replaces it)
     * @param events gives the current event manager
     * @param eventId the event answered
     * @param studentId the invitee answering
     * @param response the new response
     */
    public RecordResponseCommand(Supplier<AttendanceService> attendance, Supplier<EventManager> events,
            int eventId, int studentId, Response response) {
        this.attendance = attendance;
        this.events = events;
        this.eventId = eventId;
        this.studentId = studentId;
        this.response = response;
    }

    /** Records the response. If it throws nothing has changed. */
    @Override
    public void execute() {
        EventSnapshot snapshot = events.get().snapshot(eventId);
        boolean result = attendance.get().recordResponse(eventId, studentId, response);
        changed = result;
        before = result ? snapshot : null;
    }

    /** Puts the event back as it was before the response */
    @Override
    public void undo() {
        if (before == null) throw new IllegalStateException("Nothing to undo, no response was changed");
        events.get().restoreSnapshot(before);
    }

    /** @return true if the last execute() really changed the response */
    public boolean changed() {
        return changed;
    }

    @Override
    public String describe() {
        return "Set student " + studentId + " to " + response + " for event " + eventId;
    }
}
