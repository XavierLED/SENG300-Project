package com.team9.app;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;

import com.team9.event.EventManager;
import com.team9.room.RoomCatalogue;
import com.team9.storage.AppData;
import com.team9.storage.DataStore;
import com.team9.storage.StorageException;
import com.team9.student.StudentManager;
import com.team9.time.AvailabilityManager;

public class CampusPlanApp {
	private final DataStore store;
	private final StudentManager students = StudentManager.getManager();
	private final IntPredicate studentExists = id -> students.getStudent(id) != null;
	private RoomCatalogue rooms = new RoomCatalogue();
	private AvailabilityManager availability = new AvailabilityManager(studentExists);
	private EventManager events = new EventManager(studentExists);
	private boolean saveBlocked = false;
	
	public CampusPlanApp(DataStore store) {
		if (store == null) throw new IllegalArgumentException("A data store is required");
		this.store = store;
	}
	
	public StudentManager students() {
		return students;
	}
	
	public RoomCatalogue rooms() {
		return rooms;
	}
	
	public AvailabilityManager availability() {
		return availability;
	}
	
	public EventManager events() {
		return events;
	}
	
	public boolean isEmpty() {
		return students.getAll().isEmpty() && rooms.getAll().isEmpty() & availability.getAll().isEmpty() && events.getAll().isEmpty();
	}
	
	public void save() throws StorageException {
		if (saveBlocked)
			throw new StorageException("Saving is disabled since saved data couldn't be loaded and would be overwritten. Fix or move the data file, then restart");
		store.save(snapshot());
	}
	
	public boolean load() throws StorageException {
		Optional<AppData> saved = Optional.empty();
		try {
			saved = store.load();
			if (saved.isPresent()) {
				apply(saved.get());
			}
		} catch (StorageException e) {
			saveBlocked = true;
			throw e;
		}
		return saved.isPresent();
	}
	
	public void loadSeed(DataStore seedSource) throws StorageException {
		AppData seed = seedSource.load().orElseThrow(() -> new StorageException("No seed data was found"));
		apply(seed);
	}
	
	private AppData snapshot() {
		//TODO: copies current state of managers into snapshot
	}
	
	private void apply(AppData data) throws StorageException {
		//TODO: Builds manangers from a snapshot
	}
}
