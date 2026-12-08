package com.team9.undo;

import java.util.function.Supplier;

import com.team9.closure.ClosureManager;
import com.team9.time.TimeInterval;

/**
 * Adds or removes one room closure (FR-09). Undo does the opposite, so the NEEDS_REPLAN flags go back too,
 * since they are worked out from the closures. Events and responses are never touched.
 * ClosureCommand
 */
public class ClosureCommand implements Command {
    /** Which edit this command performs */
    public enum Kind { ADD, REMOVE }

    private final Supplier<ClosureManager> closures;
    private final Kind kind;
    private final int roomId;
    private final TimeInterval interval;
    private boolean done;

    /**
     * @param closures gives the current closure manager (looked up each time, since loading replaces it)
     * @param kind add or remove
     * @param roomId the room
     * @param interval the closure's time
     */
    public ClosureCommand(Supplier<ClosureManager> closures, Kind kind, int roomId, TimeInterval interval) {
        this.closures = closures;
        this.kind = kind;
        this.roomId = roomId;
        this.interval = interval;
    }

    /** Adds or removes the closure. If it throws nothing has changed. */
    @Override
    public void execute() {
        if (kind == Kind.ADD) closures.get().add(roomId, interval);
        else closures.get().remove(roomId, interval);
        done = true;
    }

    /** Reverses the add or remove */
    @Override
    public void undo() {
        if (!done) throw new IllegalStateException("Nothing to undo, the closure was never changed");
        if (kind == Kind.ADD) closures.get().remove(roomId, interval);
        else closures.get().add(roomId, interval);
    }

    @Override
    public String describe() {
        return (kind == Kind.ADD ? "Add" : "Remove") + " closure for room " + roomId + ": " + interval;
    }
}
