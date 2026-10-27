package com.team9;

import java.io.InvalidClassException;
import java.util.Arrays;

import com.team9.room.RoomCatalogue;
import com.team9.student.StudentManager;
import com.team9.time.AvailabilityManager;
import com.team9.ui.ConsoleUtil;

/**
 * Singleton class that runs and manages are menu
 * CampusPlanUI
 */
public class CampusPlanUI {
    private static boolean initialized = false;
    private RoomCatalogue roomCatalogue;
    private StudentManager studentManager;
    /**
     * The constructor for the campus plan UI
     * <ADD the other dependencies for other functionalities>
     * @param catalogue The room catalogue
     * @param studentManager The student manager
     */
    CampusPlanUI(RoomCatalogue catalogue, StudentManager studentManager){
        // If we have alreayd initialized the UI, throw an error
        if(initialized) throw new IllegalAccessError("Cannot initialize multiple CampusUI classes.");
    }
    private record MenuChoice(String name, Runnable function){}; 
    /**
     * Runs the UI loop.
     */
    public void run(){
        for(;;){
            // The menu choices and where they go.
            MenuChoice[] menuChoices = {
                new MenuChoice("Manage Students", this::studentMenu),
                new MenuChoice("Manage Rooms", this::roomsMenu),
                new MenuChoice("Manage Events", this::eventMenu),
                new MenuChoice("Manage Availablility", this::availabilityMenu),
                new MenuChoice("Load Data", this::loadMenu),
            };
            // Gets the user choice for the initial menu
            int userChoice = ConsoleUtil.readChoice("Please select a choice: ", "Invalid choice. Please try again.", Arrays.asList(menuChoices).stream().map((choice)->choice.name).toArray(String[]::new));
            // If the choice is -1 return.
            if(userChoice == -1) break;
            // Otherwise select and run the runnable function
            menuChoices[userChoice].function.run();
        }
        System.out.println("Thank you for using CampusPlan.");
    }
    private void studentMenu(){
        System.out.println("HELLO");
        ConsoleUtil.waitForInput("Accessed student menu");
    }
    private void roomsMenu(){

    }
    private void eventMenu(){

    }
    private void availabilityMenu(){

    }
    private void loadMenu(){

    }
}
