package com.team9.room;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

//Immutable room, validation is in RoomCatalogue
public final class Room {
	private final int id;
	private final String name;
	private final int capacity;
	private final Set<RoomFeature> features;
	
	Room(int id, String name, int capacity, Set<RoomFeature> features) {
		this.id = id;
		this.name = name;
		this.capacity = capacity;
		//defensive copy so that callers can't mutate our state afterwards
		
		this.features = features.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(EnumSet.copyOf(features));
	}
	
	public int getID() { 
		return id; 
	}
	
	public String getName() { 
		return name; 
	}
	
	public int getCapacity() { 
		return capacity; 
	}
	
	public Set<RoomFeature> getFeatures() {
		return features; 
	}
	
	@Override public int hashCode() {
		return id;
	}
	
	@Override public boolean equals(Object o) {
		return o instanceof Room r && r.id == id;
	}
	
	@Override public String toString () {
		return String.format("ID: %d | %s | Capacity: %d | Features: %s", id, name, capacity, features);
	}
}
