package com.team9.ui;

import java.util.List;

import com.team9.room.Room;
/**
 * Implements a search menu for a room
 * RoomSearchMenu
 */
public class RoomSearchMenu extends SearchMenu<Room>{

    /**
     * Constructor for the student search menu. 
     * @param input The input list. This is redundant because of the singleton student manager
     */
    public RoomSearchMenu(List<Room> input) {
        super(input);
    }
    /**    (non-Javadoc)
     * Filter the room by name and capacity
     * @see com.team9.ui.SearchMenu#filter(java.lang.Object, java.lang.String)
     */
    @Override
    protected boolean filter(Room object, String input) {
        return object.getName().startsWith(input.toLowerCase().trim()) | (Integer.toString(object.getCapacity()).startsWith(input));
    }

}
