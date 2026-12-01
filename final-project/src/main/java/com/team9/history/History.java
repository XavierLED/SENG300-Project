package com.team9.history;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Keeps the undo and redo history for the current session (FR-08). Nothing is saved to disk.
 * History
 */
public class History {
    private static final int LIMIT = 20;

    private final Deque<Action> undoStack = new ArrayDeque<>();
    private final Deque<Action> redoStack = new ArrayDeque<>();

    /**
     * One successful user mutation, with the steps to reverse it and to apply it again
     */
    private record Action(OperationType type, Runnable undo, Runnable redo) {}

    /**
     * Records a mutation. Call this only AFTER the operation has succeeded, so failed operations never
     * enter history. Exports change nothing and should not be recorded. Recording clears redo.
     * @param type the kind of operation
     * @param undo puts all related data and reservations back to how they were before the operation
     * @param redo puts all related data and reservations back to how they were after the operation
     * @throws IllegalArgumentException if any argument is null
     */
    public void newAction(OperationType type, Runnable undo, Runnable redo) {
        if (type == null || undo == null || redo == null)
            throw new IllegalArgumentException("Type, undo and redo are required");
        undoStack.push(new Action(type, undo, redo));
        if (undoStack.size() > LIMIT) undoStack.removeLast(); // forget the oldest
        redoStack.clear();
    }

    /**
     * Reverses the most recent mutation
     * @return the type of the operation that was undone
     * @throws IllegalStateException if there is nothing to undo
     */
    public OperationType undo() {
        if (!canUndo()) throw new IllegalStateException("Nothing to undo");
        Action action = undoStack.peek();
        action.undo().run();
        // Only move the action once it has worked, so an error leaves history unchanged
        redoStack.push(undoStack.pop());
        return action.type();
    }

    /**
     * Applies the most recently undone mutation again
     * @return the type of the operation that was redone
     * @throws IllegalStateException if there is nothing to redo
     */
    public OperationType redo() {
        if (!canRedo()) throw new IllegalStateException("Nothing to redo");
        Action action = redoStack.peek();
        action.redo().run();
        undoStack.push(redoStack.pop());
        return action.type();
    }

    /**
     * Checks whether there is a mutation to undo
     * @return true if undo() has something to reverse
     */
    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    /**
     * Checks whether there is a mutation to redo
     * @return true if redo() has something to apply
     */
    public boolean canRedo() {
        return !redoStack.isEmpty();
    }
}
