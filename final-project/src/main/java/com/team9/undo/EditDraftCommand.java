package com.team9.undo;

import java.util.function.Supplier;

import com.team9.event.EventDraft;
import com.team9.event.EventManager;
import com.team9.event.EventSnapshot;

/**
 * Replaces the plan of a draft event. Undo puts back the old plan and the old responses.
 * EditDraftCommand
 */
public class EditDraftCommand implements Command {
    private final Supplier<EventManager> events;
    private final int eventId;
    private final EventDraft plan;
    private EventSnapshot before;

    /**
     * @param events gives the current event manager (looked up each time, since loading replaces it)
     * @param eventId the draft to edit
     * @param plan the new planning fields
     */
    public EditDraftCommand(Supplier<EventManager> events, int eventId, EventDraft plan) {
        this.events = events;
        this.eventId = eventId;
        this.plan = plan;
    }

    /** Replaces the plan. If it throws nothing has changed. */
    @Override
    public void execute() {
        EventSnapshot snapshot = events.get().snapshot(eventId);
        events.get().editDraft(eventId, plan);
        before = snapshot; // only kept once the edit succeeded
    }

    /** Puts back the plan and responses from before the edit */
    @Override
    public void undo() {
        if (before == null) throw new IllegalStateException("Nothing to undo, the edit never ran");
        events.get().restoreSnapshot(before);
    }

    @Override
    public String describe() {
        return "Edit draft event " + eventId + " \"" + plan.title() + "\"";
    }
}
