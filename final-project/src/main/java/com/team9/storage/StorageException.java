package com.team9.storage;

/**
 * Thrown when saved data cannot be read, is corrupt or inconsistent, or cannot be written.
 * This is a checked exception on purpose, so every caller (including the CLI) must decide how to show it.
 * The message is written for the person at the keyboard, not for a developer.
 * StorageException
 */
public class StorageException extends Exception {
	
    /**
     * Creates an exception with a user-readable message
     * @param message what went wrong and what happened to the data
     */
	public StorageException(String message) {
		super(message);
	}
	
	
    /**
     * Creates an exception with a user-readable message and the underlying cause
     * @param message what went wrong and what happened to the data
     * @param cause the underlying error
     */
	public StorageException(String message, Throwable cause) {
		super(message, cause);
	}
}
