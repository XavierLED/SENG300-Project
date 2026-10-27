package com.team9.ui;
/**
 * Copyright Mon, 20 Apr 26 03:25:46 +0000 Oliver Debliek and Christopher Ressl [T12].
 * All rights reserved.
 * This code is provided "as-is" without warranty of any kind.
 * Use at your own risk.
 */
import java.util.Map;
import java.util.Scanner;
import java.util.Set;

public class ConsoleUtil {
	
	private static Scanner inputScanner = new Scanner(System.in);
	
	/**
	 * Reads in user input from the console until a valid integer within the range 
	 * [{@code minValue}, {@code maxValue}] is entered by the user and returned by this function.
	 * @param initMsg The initial message to print to the console prior to retrieving user input.
	 * @param errorMsg The error message to print to the console after the user enters an invalid input.
	 * @param minValue The minimum integer value the user can enter.
	 * @param maxValue The maximum integer value the user can enter.
	 * @return An integer in the range [{@code minValue}, {@code maxValue}] inputed by the user.
	 */
	public static int readInt(String initMsg, String errorMsg, int minValue, int maxValue) {
		System.out.println(initMsg);
		
		String input;
		
		do {
			System.out.print("> ");
			input = inputScanner.nextLine().trim();
			
			try {
				int value = Integer.parseInt(input);
				if (minValue <= value && value <= maxValue) {
					System.out.println();
					return value;
				}
			} catch (Exception e) {}
			
			System.out.println(errorMsg);
			
		} while (true);
	}
	
	/**
	 * Reads in user input from the console until a valid double within the range 
	 * [{@code minValue}, {@code maxValue}] is entered by the user and returned by this function.
	 * @param initMsg The initial message to print to the console prior to retrieving user input.
	 * @param errorMsg The error message to print to the console after the user enters an invalid input.
	 * @param minValue The minimum double value the user can enter.
	 * @param maxValue The maximum double value the user can enter.
	 * @return A double in the range [{@code minValue}, {@code maxValue}] inputed by the user.
	 */
	public static double readDouble(String initMsg, String errorMsg, double minValue, double maxValue) {
		System.out.println(initMsg);
		
		String input;
		
		do {
			System.out.print("> ");
			input = inputScanner.nextLine().trim();
			
			try {
				double value = Double.parseDouble(input);
				if (minValue <= value && value <= maxValue) {
					System.out.println();
					return value;
				}
			} catch (Exception e) {}
			
			System.out.println(errorMsg);
			
		} while (true);
	}
	
	/**
	 * Reads in user input from the console until a valid key to the provided map is entered 
	 * by the user and its corresponding entry value is returned by this function.
	 * @param <T> The data-type stored in the provided map and returned by this function.
	 * @param initMsg The initial message to print to the console prior to retrieving user input.
	 * @param errorMsg The error message to print to the console after the user enters an invalid input.
	 * @param entryMap The map of outputs to return given the corresponding registered key string inputs.
	 * @param preciseInputs A boolean indicating whether the users input should not be cleaned (converted to
	 *                      lower-case and trimmed of whitespace on the edges) before checking for if it
	 *                      is present in {@code entryMap}.
	 * @return The corresponding entry value obtained from the provided map using the first valid input
	 *         entered by the user.
	 */
	public static <T> T readEntry(String initMsg, String errorMsg, Map<String, T> entryMap, boolean preciseInputs) {
		System.out.println(initMsg);
		
		String input;
		
		do {
			System.out.print("> ");
			input = inputScanner.nextLine();
			if (!preciseInputs) input = input.trim().toLowerCase();
			
			if (entryMap.containsKey(input)) {
				System.out.println();
				return entryMap.get(input);
			}
			
			System.out.println(errorMsg);
			
		} while (true);
	}
	
	/**
	 * Reads in user input from the console until a valid element to the provided set is entered 
	 * by the user and is returned by this function.
	 * @param initMsg The initial message to print to the console prior to retrieving user input.
	 * @param errorMsg The error message to print to the console after the user enters an invalid input.
	 * @param validInputs The set of valid inputs the user can enter. If this set is null, the first
	 *                 string entered by the user will be returned.
	 * @param preciseInputs A boolean indicating whether the users input should not be cleaned (converted to
	 *                      lower-case and trimmed of whitespace on the edges) before checking for if it
	 *                      is present in {@code validInputs} and/or returning it.
	 * @return The first valid input string entered by the user.
	 */
	public static String readString(String initMsg, String errorMsg, Set<String> validInputs, boolean preciseInputs) {
		System.out.println(initMsg);
		
		String input;
		
		do {
			System.out.print("> ");
			input = inputScanner.nextLine();
			if (!preciseInputs) input = input.trim().toLowerCase();
			
			if (validInputs == null || validInputs.contains(input)) {
				System.out.println();
				return input;
			}
			
			System.out.println(errorMsg);
			
		} while (true);
	}
	/**
	 * Continuously prompts a user for a valid choice from [1,n]
	 * @param initMsg The initial message displayed above the choices
	 * @param errorMsg The error message when an invalid choice has been chosen
	 * @param choices An list of choices for the user to pick from, size() must be > 1
	 * @return The integer index that the user chose, i.e if they chose 1 we return zero
	 */
	public static int readChoice(String initMsg, String errorMsg, String[] choices){
		// If we have no choices
		if(choices.length < 1) throw new IllegalArgumentException("There must be at least one choice within our list of choices.");
		// Our prompt string
		String message = initMsg;
		// Iterate over our choices
		for(int index = 0; index < choices.length; index++){
			// Add to our message of the format newline 1. blah blah blah
			message += String.format("%n%d. %s", index + 1, choices[index]);
		}
		// Add our exit message
		message += "\nEnter 0 to exit.";
		// Return the choice - 1
		return readInt(message, errorMsg, 0, choices.length) - 1;
	}
	/**
	 * Gets a confirmation from the user in the form of yes/no
	 * @return whether or not the user entered yes
	 */
	public static boolean getConfirmation(String initMessage){
		// Get the confirmation from the user
		String confirmation = readString(initMessage, "Unrecognized input. Enter either \"yes\" or \"no\".\"", Set.of("yes", "no"), false);
		// Return whether or not the user entered yes
		return confirmation.equals("yes");
	}
	/**
	 * Pauses the program until the user enters anything in the console.
	 * @param initMsg The initial message to print to the console prior to waiting for user input. 
	 */
	public static void waitForInput(String initMsg) {
		System.out.println(initMsg + "\n Press [Enter] to continue.");
		inputScanner.nextLine();
		System.out.println();
	}
	/**
	 * Trys to parse an integer
	 * Returning null if it cannot be parsed
	 * @param input The string to convert to an integer
	 * @return null if invalid otherwise the integer
	 */
	public static Integer tryParseInt(String input){
		try{
			Integer result = Integer.parseInt(input);
			return result;
		}catch(NumberFormatException exception){
			 return null;
		}
	}
	/**
	 * Tests the console utility function
	 * @param args
	 */
	public static void main(String[] args) {
		
	}
	
}
