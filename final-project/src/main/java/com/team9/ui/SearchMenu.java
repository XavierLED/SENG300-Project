package com.team9.ui;

import java.util.List;

/**
 * Abstract class to depict a search menu
 * SearchMenu
 * 
 * @param <C> The class of object to search.
 */
public abstract class SearchMenu<C> {
    List<C> searchList;

    public SearchMenu(List<C> input) {
        // Clone the input list
        this.searchList = input.stream().toList();
    }

    /**
     * Searches the provided input and prompts a given message.
     * This function is blocking and overwrites stdout
     * This function will return a C value from search
     * @param message The message to prompt
     * @return The identified value from search or null if no value was found
     */
    public C search(String message, String errorMessage){
        // Do this infinitely
        while(true){
        if(searchList.size() == 0){
            ConsoleUtil.waitForInput("No searchable items.");
            return null;
        }
        // Display the search list
        display(searchList);
        // Get the result from the search list
        String result = ConsoleUtil.readString(message, errorMessage, null, false);
        // Filter our search list
        List<C> filteredList = searchList.stream().filter((object)->filter(object, result)).toList();
        // If there's no results notify the user
        if(filteredList.size() == 0){
            // If no continuation then we terminate
            if(!ConsoleUtil.getConfirmation("No results found for your search. Continue? (yes/no): ")) return null;
            // Otherwise continue
            continue;
        }
        // Get a choice from the user
        int choice = ConsoleUtil.readChoice("Please choose a possible selection: ", "Invalid selection, please try again.", filteredList.stream().map((object)->object.toString()).toArray(String[]::new));
        // Chose to exit we continue
        if(choice == -1) return null;
        // Return the chosen list
        return filteredList.get(choice);
        }
    }
    /**
     * The abstract function
     * @param object
     * @return
     */
    protected abstract boolean filter(C object, String input);
    /**
     * Displays the list of objects. This is called before our message.
     * Default just prints everything on a new line
     * @param object
     */
    private void display(List<C> objects){
        for(C object : objects){
            System.out.println(object.toString());
        }
    }
}
