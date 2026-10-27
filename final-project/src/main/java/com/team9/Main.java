package com.team9;

import com.team9.room.RoomCatalogue;
import com.team9.student.StudentManager;

public class Main {
    public static void main(String[] args) {
        RoomCatalogue catalogue = new RoomCatalogue();
        StudentManager manager = StudentManager.getManager();
        CampusPlanUI ui = new CampusPlanUI(catalogue, manager);
        // Load data here into the room catalogue and manager
        
        //Run the actual ui here
        ui.run();
    }
}