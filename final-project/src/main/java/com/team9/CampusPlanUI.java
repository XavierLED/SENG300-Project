package com.team9;

import java.io.InvalidClassException;
import java.util.Arrays;

import com.team9.room.RoomCatalogue;
import com.team9.student.Student;
import com.team9.student.StudentManager;
import com.team9.time.AvailabilityManager;
import com.team9.ui.ConsoleUtil;
import com.team9.ui.StudentSearchMenu;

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
     * 
     * @param catalogue      The room catalogue
     * @param studentManager The student manager
     */
    CampusPlanUI(RoomCatalogue catalogue, StudentManager studentManager) {
        // If we have alreayd initialized the UI, throw an error
        if (initialized)
            throw new IllegalAccessError("Cannot initialize multiple CampusUI classes.");
    }

    private record MenuChoice(String name, Runnable function) {
    };

    /**
     * Runs the UI loop.
     */
    public void run() {
        for (;;) {
            // The menu choices and where they go.
            MenuChoice[] menuChoices = {
                    new MenuChoice("Manage Students", this::studentMenu),
                    new MenuChoice("Manage Rooms", this::roomsMenu),
                    new MenuChoice("Manage Events", this::eventMenu),
                    new MenuChoice("Manage Availablility", this::availabilityMenu),
                    new MenuChoice("Load Data", this::loadMenu),
            };
            // Gets the user choice for the initial menu
            int userChoice = ConsoleUtil.readChoice("Please select a choice: ", "Invalid choice. Please try again.",
                    Arrays.asList(menuChoices).stream().map((choice) -> choice.name).toArray(String[]::new));
            // If the choice is -1 return.
            if (userChoice == -1)
                break;
            // Otherwise select and run the runnable function
            menuChoices[userChoice].function.run();
        }
        System.out.println("Thank you for using CampusPlan.");
    }

    /**
     * The student menu for editing/creating/searching students
     */
    private void studentMenu() {
        for (;;) {
            System.out.println("Welcome to the student menu.");
            String[] choices = {
                    "View Students",
                    "Edit Students",
                    "Create Student",
            };
            // Gets the user choice for the initial menu
            int userChoice = ConsoleUtil.readChoice("Please select a choice: ", "Invalid choice. Please try again.",
                    choices);
            // If the choice is -1 return.
            if (userChoice == -1)
                break;
            switch (userChoice) {
                case 0:
                    new StudentSearchMenu(StudentManager.getManager().searchName(""))
                            .search("Search available students: ", "Invalid student choice");
                    break;
                case 1:
                    Student student = new StudentSearchMenu(StudentManager.getManager().searchName(""))
                            .search("Search available students: ", "Invalid student choice");
                    if (student == null)
                        break;
                    int choice = ConsoleUtil.readChoice("Please select a choice: ", "Invalid choice. Please try again.",
                            new String[] {
                                    "Edit Name",
                                    "Edit Email"
                            });
                    try {
                        switch (choice) {
                            case 0:
                                StudentManager.getManager().editName(student, ConsoleUtil
                                        .readString("Please enter a name: ", "Invalid name provided", null, false));
                                break;
                            case 1:
                                StudentManager.getManager().editEmail(student, ConsoleUtil
                                        .readString("Please enter a email: ", "Invalid email provided", null, false));
                                break;
                            default:
                                break;
                        }
                    } catch (RuntimeException error) {
                        ConsoleUtil.waitForInput(error.getMessage());
                    }
                    break;
                case 2:
                    String name = ConsoleUtil.readString("Please enter the student name: ", "Invalid name provided.",
                            null, false);
                    String email = ConsoleUtil.readString("Please enter the student email", "Invalid email provided.",
                            null, false);
                    try {
                        StudentManager.getManager().createStudent(name, email);
                        ConsoleUtil.waitForInput("Successfully created new student.");
                    } catch (RuntimeException e) {
                        ConsoleUtil.waitForInput(e.getMessage());
                    }
                    break;
                default:
                    break;
            }
        }
    }

    /**
     * The runnable function for the room menu
     * This has the following options to search by name + capacity
     * Also filters by required features.
     * Displays all the rooms
     * Has filtering option
     */
    private void roomsMenu() {

    }

    /**
     * Allows the ability to create, edit, and view draft events and planning
     * constraints
     * View available events as well.
     */
    private void eventMenu() {

    }

    /**
     * Seperate menu to manage the availability of individual students
     * This will be able to edit and set a manager for this
     */
    private void availabilityMenu() {

    }

    /**
     * Loads data from a source file for rooms and students
     */
    private void loadMenu() {

    }
}
