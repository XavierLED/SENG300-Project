package com.team9.room;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Holds, validates, and filters the campuses room catalogue for CampusPlan
 * Rooms are loaded in from seed, and are read-only after
 * NOT a singleton class, so tests can create a fresh catalogue each time and storage layer can be swapped in
 * RoomCatalogue
 */
public class RoomCatalogue {
	public static final int MAX_NAME = 60;	//max room name length after trimming (in characters)
	public static final int MIN_CAPACITY = 1;	//minimum capacity allowed for a room
	public static final int MAX_CAPACITY = 100;		//maximum capacity allowed for a room
	
	//TreeMap keeps rooms sorted by ID numbers ascending
	private final Map<Integer, Room> rooms = new TreeMap<>();
	
	/**
	 * Validates and adds a room to the catalogue, used by the seed/JSON loader
	 * @param id the id of the room, must not already be in use
	 * @param name, the name of the room, trimmed to 1-60 chars and unique ignoring case
	 * @param capacity, the number of seats, must be 1-100
	 * @param features, features the room continues, can be empty
	 * @return the newly created room
	 * @throws IllegalArgumentException for any invalid argument or a duplicate
	 */
	public Room addRoom(int id, String name, int capacity, Set<RoomFeature> features) throws IllegalArgumentException {
		//Null checks first, bad input gives a clear error message
		if (name == null) throw new IllegalArgumentException("Room name is required");
		if (features == null) throw new IllegalArgumentException("Features must not be null");
		
		//Trim inputs before validating them, the legnth rule applies to the trimmed name
		name = name.trim();
		if (name.isEmpty() || name.length() > MAX_NAME)
			throw new IllegalArgumentException("Room must be 1-" + MAX_NAME + " characters");
		if (capacity < MIN_CAPACITY || capacity > MAX_CAPACITY)
			throw new IllegalArgumentException("Room capacity must be " + MIN_CAPACITY + "-" + MAX_CAPACITY);
		
		//Checks if the room ID/name already exists (case-insensitive)
		if (rooms.containsKey(id))
			throw new IllegalArgumentException("Duplicate room ID: " + id);
		if (getByName(name).isPresent())
			throw new IllegalArgumentException("Duplicate room name: " + name);
		
		//Only reached when everything has been validated, catalog only now gets updated
		Room room = new Room(id, name, capacity, features);
		rooms.put(id, room);
		return room;
	}
	
	/**
	 * Retrieves the room using a specified ID
	 * @param id, the ID of the room to retrieve
	 * @return the matching room (or empty if none)
	 */
	public Optional<Room> getRoom(int id) {
		return Optional.ofNullable(rooms.get(id));
	}
	
	/**
	 * Retrieves the room using a specified name
	 * @param name, the name of the room to retrieve
	 * @return the matching room, empty if none (or name is null)
	 */
	public Optional<Room> getByName(String name) {
		//null name cannot match anything
		if (name == null) return Optional.empty();
		
		String trimmed = name.trim();
		return rooms.values().stream()
				.filter(room -> room.getName().equalsIgnoreCase(trimmed))
				.findFirst();
	}
	
	/**
	 * Gets every room in the catalogue
	 * @return an unmodifable list of all rooms, ordered by ID ascending
	 */
	public List<Room> getAll() {
		//gets a copy which callers can use instead of the actual 
		return List.copyOf(rooms.values());
	}
	
	/**
	 * Filters the catalogue by minimum capacity and required features (FR-01)
	 * @param minCapacity, only rooms with a capacity greater/equal to this are returned
	 * @param requiredFeatures, only rooms with these features included are returned
	 * @return an unmodifiable list of matching rooms, ordered by ID ascending. Empty if none match
	 * @throws IllegalArgumentException if requiredFeatures is null
	 */
	public List<Room> filter(int minCapacity, Set<RoomFeature> requiredFeatures) throws IllegalArgumentException {
		//Null checker to throw error message
		if (requiredFeatures == null) throw new IllegalArgumentException("Required features may not be null");
		
		return rooms.values().stream()
				.filter(room -> room.getCapacity() >= minCapacity)	//equal capacity matches
				.filter(room -> room.getFeatures().containsAll(requiredFeatures))	//needs to contain every required feature
				.toList();
	}
}
