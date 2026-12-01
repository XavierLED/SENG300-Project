package com.team9.undo;


public interface Command {

    /**
     * Performs the action. If it throws nothing has changed.
     * Also used for redo.
     */
    void execute();

    /** Reverses the action, putting back everything it changed. */
    void undo();

    /** @return a short description for the undo/redo menu */
    String describe();
}
