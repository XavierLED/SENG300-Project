package com.team9.history;

import java.util.ArrayDeque;

public class History {

    private static Deque<> undoStack = new Deque<>(20);
    private static Deque<> redoStack = new Deque<>(20);

    public static void newAction(){
        this.redoStack = new Deque<>(20);
        //push new state to undoStack (I assume)
    }

    public static void undo(){}

    public static void redo(){}
}
