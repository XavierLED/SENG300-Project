package com.team9.undo;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventManager;
import com.team9.event.EventStatus;
import com.team9.event.Response;

/**
 * Creates a draft event. Undo removes it again, redo brings it back with the same ID.
 * CreateDraftCommand
 */
public class CreateDraftCommand implements Command {
    private final Supplier<EventManager> events;
    private final EventDraft plan;
    private Integer createdId;

    /**
     * @param events gives the current event manager (looked up each time, since loading replaces it)
     * @param plan the planning fields of the new draft
     */
    public CreateDraftCommand(Supplier<EventManager> events, EventDraft plan) {
        this.events = events;
        this.plan = plan;
    }

    /** Creates the draft (the first time), or restores it under its old ID (redo). Nothing changes if it throws. */
    @Override
    public void execute() {
        if (createdId == null) {
            Event event = events.get().createDraft(plan);
            createdId = event.getID();
            return;
        }
        // Redo: bring back the same event, with every invitee PENDING, exactly as it was created
        Map<Integer, Response> pending = new LinkedHashMap<>();
        for (int studentId : plan.invitees()) pending.put(studentId, Response.PENDING);
        events.get().restoreEvent(createdId, plan, EventStatus.DRAFT, pending, null, null);
    }

    /** Removes the draft that execute() created */
    @Override
    public void undo() {
        if (createdId == null) throw new IllegalStateException("Nothing to undo, the draft was never created");
        events.get().removeDraft(createdId);
    }

    /** @return the ID of the draft this command created, or null if it has not run yet */
    public Integer createdId() {
        return createdId;
    }

    @Override
    public String describe() {
        return "Create draft event " + (createdId == null ? "" : createdId + " ") + "\"" + plan.title() + "\"";
    }
}
