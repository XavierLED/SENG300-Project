package com.team9.room;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Represents an individual room within the CampusPlan project.
 * Room
 */

public final class Room {
	private final int id;
	private final String name;
	private final int capacity;
	private final Set<RoomFeature> features;
	
	/**
	 * Note that room is immutable, and is only be validated with RoomCatalogue
	 * @param id, the immutable ID of the room
	 * @param name, the name of the room (already trimmed)
	 * @param capacity, how much people the room can support
	 * @param features, what the room includes, can be empty but not null
	 */
	Room(int id, String name, int capacity, Set<RoomFeature> features) {
		this.id = id;
		this.name = name;
		this.capacity = capacity;
		//defensive copy so that callers can't mutate our state afterwards
		
		//returns an immutable empty set if "features" is empty, else return the expected set
		this.features = features.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(EnumSet.copyOf(features));
	}
	
	/**
	 * Gets the ID of the room
	 * @return the room id
	 */
	public int getID() { 
		return id; 
	}
	
	/**
	 * Gets the name of the room
	 * @return the room name
	 */
	public String getName() { 
		return name; 
	}
	
	/**
	 * Gets the capacity of the room
	 * @return the number of seats in the room
	 */
	public int getCapacity() { 
		return capacity; 
	}
	
	/**
	 * Gets a set of features the room includes
	 * @return Set<RoomFeature>, an unmodifiable set of room features
	 */
	public Set<RoomFeature> getFeatures() {
		return features; 
	}
	
	/**
	 * Implements hashcode via ID
	 */
	@Override 
	public int hashCode() {
		return id;
	}
	
	/**
	 * Implements equals via comparision of the IDs
	 */
	@Override 
	public boolean equals(Object o) {
		return o instanceof Room r && r.id == id;
	}
	
	/**
	 * Returns a human-readable string representation of the room
	 * ID: <id> | <name> | Capacity: <capacity> | Features: <features>
	 */
	@Override 
	public String toString () {
		return String.format("ID: %d | %s | Capacity: %d | Features: %s", id, name, capacity, features);
	}
}
