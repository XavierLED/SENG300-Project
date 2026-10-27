package com.team9.ui;

import java.util.Scanner;
/**
 * Class that implements some basic terminal UI (TUI) features.
 * Utility
 */
public class util {
    // Adds a new scanner instance
    private static Scanner scanner = new Scanner(System.in);
	/**
	 * Prints a message, and waits for an input to continue
	 * @param message The message to send
	 */
    public static void waitForInput(String message){
		System.out.println(message + "\nPress [Enter] to continue.");
		scanner.nextLine();
	}
    /**
     * Main function to debug and run utility scanner tests
     * @param args
     */
    public static void main(String[] args) {
		waitForInput("Hello");
    }
}
