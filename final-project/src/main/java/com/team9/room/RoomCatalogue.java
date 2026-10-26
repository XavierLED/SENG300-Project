package com.team9.room;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

public class RoomCatalogue {
	public static final int MAX_NAME = 60;
	public static final int MIN_CAPACITY = 1;
	public static final int MAX_CAPACITY = 100;
	
	private final Map<Integer, Room> rooms = new TreeMap<>();
	
	public Room addRoom(int id, String name, int capacity, Set<RoomFeature> features) throws IllegalArgumentException {
		//todo
		return null;
	}
	
	public Optional<Room> getRoom(int id) {
		return Optional.ofNullable(rooms.get(id));
	}
	
	public Optional<Room> getByName(String name) {
		//todo
		return null;
	}
	
	public List<Room> filter(int minCapacity, Set<RoomFeature> requiredFeatures) throws IllegalArgumentException {
		//todo filtering
		return null;
	}
}
