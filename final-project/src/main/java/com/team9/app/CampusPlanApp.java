package com.team9.app;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;

import com.team9.closure.ClosureManager;
import com.team9.closure.RoomClosure;
import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventManager;
import com.team9.event.EventStatus;
import com.team9.event.ReplanRecord;
import com.team9.event.Response;
import com.team9.export.RosterCsv;
import com.team9.history.History;
import com.team9.history.OperationType;
import com.team9.room.Room;
import com.team9.room.RoomCatalogue;
import com.team9.room.RoomFeature;
import com.team9.scheduling.ReplacementPreview;
import com.team9.scheduling.SchedulingService;
import com.team9.scheduling.SuggestionResult;
import com.team9.storage.AppData;
import com.team9.storage.AppData.AvailabilityData;
import com.team9.storage.AppData.ClosureData;
import com.team9.storage.AppData.EventData;
import com.team9.storage.AppData.ReplanData;
import com.team9.storage.AppData.RoomData;
import com.team9.storage.AppData.StudentData;
import com.team9.storage.DataStore;
import com.team9.storage.StorageException;
import com.team9.student.StudentManager;
import com.team9.time.AvailabilityManager;
import com.team9.time.StudentAvailability;
import com.team9.time.TimeInterval;
import com.team9.undo.AvailabilityCommand;
import com.team9.undo.CancelEventCommand;
import com.team9.undo.ClosureCommand;
import com.team9.undo.Command;
import com.team9.undo.ConfirmEventCommand;
import com.team9.undo.CreateDraftCommand;
import com.team9.undo.EditDraftCommand;
import com.team9.undo.RecordResponseCommand;
import com.team9.undo.RescheduleEventCommand;

/**
 * The application-operations layer: owns the managers and the DataStore and connects them.
 * The CLI talks to this class, never to the DataStore, so business rules stay out of the menus (NFR-04).
 * CampusPlanApp
 */
public class CampusPlanApp {
	private final DataStore store;
	private final StudentManager students = StudentManager.getManager();
	private final IntPredicate studentExists = id -> students.getStudent(id) != null;
	private RoomCatalogue rooms = new RoomCatalogue();
	private AvailabilityManager availability = new AvailabilityManager(studentExists);
	private EventManager events = new EventManager(studentExists);
	// Looks up the current catalogue each time, since loading replaces it
	private ClosureManager closures = new ClosureManager(id -> rooms.getRoom(id).isPresent());
	private AttendanceService attendance = new AttendanceService(events, availability, closures);
	private boolean saveBlocked = false;
	// Undo/redo for this session only, never saved (FR-08)
	private final History history = new History();
	
    /**
     * Creates an empty application that saves to and loads from the given store
     * @param store where the data is kept
     */
	public CampusPlanApp(DataStore store) {
		if (store == null) throw new IllegalArgumentException("A data store is required");
		this.store = store;
	}
	
    /** @return the student manager */
	public StudentManager students() {
		return students;
	}
	
    /** @return the room catalogue (do not keep this reference) */
	public RoomCatalogue rooms() {
		return rooms;
	}
	
    /** @return the availability manager (do not keep this reference) */
	public AvailabilityManager availability() {
		return availability;
	}
	
    /** @return the event manager (do not keep this reference) */
	public EventManager events() {
		return events;
	}
	
	public AttendanceService attendance() { return attendance; }
	
    /** @return the room closures (do not keep this reference) */
	public ClosureManager closures() {
		return closures;
	}
	
    
    /**
     * Runs a user action and records it for undo. If the command throws, nothing has changed and nothing is
     * recorded, so failed operations never enter the history (FR-08).
     * @param type the kind of operation
     * @param command the action to run
     */
    private void perform(OperationType type, Command command) {
        command.execute();
        record(type, command);
    }

    /**
     * Puts an action that has already succeeded into the undo history. Undo reverses it, redo runs it again.
     * @param type the kind of operation
     * @param command the command that was run
     */
    private void record(OperationType type, Command command) {
        history.newAction(type, command.describe(), command::undo, command::execute);
    }

    /**
     * Creates a draft event. This can be undone.
     * @param plan the planning fields
     * @return the new event
     * @throws IllegalArgumentException if the plan is null or an invitee does not exist (nothing changes)
     */
    public Event createDraft(EventDraft plan) {
        CreateDraftCommand command = new CreateDraftCommand(this::events, plan);
        perform(OperationType.CREATE, command);
        return events.getEvent(command.createdId()).orElseThrow();
    }

    /**
     * Replaces the plan of a draft event and resets its responses. This can be undone.
     * @param eventId the draft to edit
     * @param plan the new planning fields
     * @return the edited event
     * @throws IllegalArgumentException if the event is unknown or not a draft, or the plan is invalid (nothing changes)
     */
    public Event editDraft(int eventId, EventDraft plan) {
        perform(OperationType.EDIT, new EditDraftCommand(this::events, eventId, plan));
        return events.getEvent(eventId).orElseThrow();
    }

    /**
     * Records an invitee's response, applying the eligibility rules (FR-06). This can be undone.
     * Setting the response an invitee already has changes nothing and is not added to the history.
     * @param eventId the event
     * @param studentId the invitee
     * @param response the new response
     * @return true if the response changed
     * @throws IllegalArgumentException if the response is refused (nothing changes)
     */
    public boolean recordResponse(int eventId, int studentId, Response response) {
        RecordResponseCommand command = new RecordResponseCommand(this::attendance, this::events, eventId, studentId, response);
        command.execute();
        if (command.changed()) record(OperationType.EDIT, command);
        return command.changed();
    }

    /**
     * Adds available time for a student. This can be undone. Adding time that is already available changes
     * nothing and is not added to the history.
     * @param studentId the student
     * @param interval the time to add
     * @return true if the availability changed
     * @throws IllegalArgumentException if the student is unknown or the interval is null (nothing changes)
     */
    public boolean addAvailability(int studentId, TimeInterval interval) {
        AvailabilityCommand command = new AvailabilityCommand(this::attendance, this::availability,
                AvailabilityCommand.Kind.ADD, studentId, interval);
        command.execute();
        if (command.changed()) record(OperationType.EDIT, command);
        return command.changed();
    }

    /**
     * Removes available time for a student, unless an ACCEPTED event needs it (FR-06). This can be undone.
     * @param studentId the student
     * @param interval the time to remove
     * @return true if the availability changed
     * @throws IllegalArgumentException if the student is unknown, the interval is null, or an accepted event
     * would be broken (nothing changes)
     */
    public boolean removeAvailability(int studentId, TimeInterval interval) {
        AvailabilityCommand command = new AvailabilityCommand(this::attendance, this::availability,
                AvailabilityCommand.Kind.REMOVE, studentId, interval);
        command.execute();
        if (command.changed()) record(OperationType.EDIT, command);
        return command.changed();
    }

    /**
     * Closes a room for a date and time (FR-09). Events in the room at that time get the NEEDS_REPLAN flag,
     * but keep their status, room and responses. This can be undone.
     * @param roomId the room to close
     * @param interval when it is closed
     * @throws IllegalArgumentException if the room is unknown, the interval is null, or the exact same closure
     * already exists (nothing changes)
     */
    public void addClosure(int roomId, TimeInterval interval) {
        perform(OperationType.CREATE, new ClosureCommand(this::closures, ClosureCommand.Kind.ADD, roomId, interval));
    }

    /**
     * Removes a room closure (FR-09). If it was the last closure over an event, the event's flag clears.
     * This can be undone.
     * @param roomId the room
     * @param interval the closure's exact time
     * @throws IllegalArgumentException if there is no such closure (nothing changes)
     */
    public void removeClosure(int roomId, TimeInterval interval) {
        perform(OperationType.DELETE, new ClosureCommand(this::closures, ClosureCommand.Kind.REMOVE, roomId, interval));
    }

    /**
     * Checks the NEEDS_REPLAN flag of an event (FR-09). It is worked out from the current closures, never saved.
     * @param eventId the event
     * @return true if the event is SCHEDULED and its room is closed at any point of its time
     * @throws IllegalArgumentException if the event is unknown
     */
    public boolean needsReplan(int eventId) {
        Event event = events.getEvent(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown event ID: " + eventId));
        return closures.needsReplan(event);
    }

    /**
     * Lists every event with the NEEDS_REPLAN flag (FR-09), by date
     * @return the flagged events, earliest first
     */
    public List<Event> flaggedEvents() {
        return closures.flagged(events.listByDate(EventStatus.SCHEDULED, null));
    }

    /**
     * Finds the best rooms and times for a draft event (FR-04). Reads only, so it is not added to the history.
     * @param eventId the draft event
     * @return up to five suggestions, or the counts that explain why there are none
     * @throws IllegalArgumentException if the event is unknown
     * @throws IllegalStateException if the event is not a DRAFT
     */
    public SuggestionResult suggest(int eventId) {
        Event event = events.getEvent(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown event ID: " + eventId));
        return scheduling().suggest(event);
    }

    /**
     * Builds a scheduling service on the current data. Built fresh each time, since loading replaces the managers.
     * @return the scheduling service
     */
    private SchedulingService scheduling() {
        return new SchedulingService(events::getAll, rooms::getAll, availability::get, closures::blocking);
    }

    /**
     * Finds an event or throws
     * @param eventId the event ID
     * @return the event
     * @throws IllegalArgumentException if there is no event with that ID
     */
    private Event requireEvent(int eventId) {
        return events.getEvent(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown event ID: " + eventId));
    }

    /**
     * Finds a room or throws
     * @param roomId the room ID
     * @return the room
     * @throws IllegalArgumentException if there is no room with that ID
     */
    private Room requireRoom(int roomId) {
        return rooms.getRoom(roomId).orElseThrow(() -> new IllegalArgumentException("Unknown room ID: " + roomId));
    }

    /**
     * Suggests replacement room/time combinations for a scheduled event. Changes nothing.
     * If the result is empty, result.report().describe() explains why.
     * @param eventId the scheduled event
     * @return up to five ranked replacements
     * @throws IllegalArgumentException if the event is unknown
     * @throws IllegalStateException if the event is not SCHEDULED
     */
    public SuggestionResult replacementOptions(int eventId) {
        return scheduling().suggestReplacements(requireEvent(eventId));
    }

    /**
     * Shows what confirming a replacement would change, without changing anything. The preview includes the
     * old and new room/time, who can attend, who loses eligibility, and which responses would reset.
     * @param eventId the scheduled event
     * @param roomId the proposed room's ID
     * @param slot the proposed date/time
     * @return the preview
     * @throws IllegalArgumentException if the event or room is unknown, or slot is null
     * @throws IllegalStateException if the event is not SCHEDULED or the choice breaks a rule
     */
    public ReplacementPreview previewReplacement(int eventId, int roomId, TimeInterval slot) {
        Event event = requireEvent(eventId);
        Room room = requireRoom(roomId);
        if (slot == null) throw new IllegalArgumentException("A time is required");
        return scheduling().previewReplacement(event, room, slot);
    }

    /**
     * Confirms a replacement plan. Rechecks every rule against the current data, then moves the event
     * in one step. A changed date or time resets every response to PENDING; a room-only change keeps them. The old
     * plan and responses are kept in the event's history. Can be undone and redone as one operation.
     * @param eventId the scheduled event
     * @param roomId the new room's ID
     * @param slot the new date/time
     * @throws IllegalArgumentException if the event or room is unknown, or slot is null
     * @throws IllegalStateException if the event is not SCHEDULED or the choice is out of date or breaks a rule.
     * Nothing changes when anything is thrown.
     */
    public void confirmReplacement(int eventId, int roomId, TimeInterval slot) {
        requireEvent(eventId);
        Room room = requireRoom(roomId);
        if (slot == null) throw new IllegalArgumentException("A time is required");
        perform(OperationType.EDIT, new RescheduleEventCommand(this::events, this::scheduling, eventId, room, slot));
    }

    /**
     * Reverses the most recent change (FR-08). Data and reservations go back together.
     * @return a description of what was undone
     * @throws IllegalStateException if there is nothing to undo
     */
    public String undo() {
        String description = history.nextUndoDescription().orElseThrow(() -> new IllegalStateException("Nothing to undo"));
        history.undo();
        return description;
    }

    /**
     * Applies the most recently undone change again (FR-08)
     * @return a description of what was redone
     * @throws IllegalStateException if there is nothing to redo
     */
    public String redo() {
        String description = history.nextRedoDescription().orElseThrow(() -> new IllegalStateException("Nothing to redo"));
        history.redo();
        return description;
    }

    /** @return a description of the change undo() would reverse, or empty if there is none */
    public Optional<String> nextUndo() {
        return history.nextUndoDescription();
    }

    /** @return a description of the change redo() would apply, or empty if there is none */
    public Optional<String> nextRedo() {
        return history.nextRedoDescription();
    }

    /**
     * Confirms a room and time for a draft event.
     * @param eventId the draft event
     * @param roomId the chosen room's ID
     * @param slot the chosen date/time
     * @throws IllegalArgumentException if the event or room is unknown, or slot is null
     * @throws IllegalStateException if the event is not a DRAFT or the choice is out of date / breaks a rule.
     * Nothing changes when anything is thrown.
     */
    public void confirmEvent(int eventId, int roomId, TimeInterval slot) {
        Room room = rooms.getRoom(roomId).orElseThrow(() -> new IllegalArgumentException("Unknown room ID: " + roomId));
        // A closed room can't take new events (FR-09). An unknown event is reported first.
        if (events.getEvent(eventId).isEmpty())
            throw new IllegalArgumentException("Unknown event ID: " + eventId);
        if (slot != null) {
            Optional<RoomClosure> closed = closures.blocking(roomId, slot);
            if (closed.isPresent())
                throw new IllegalStateException(room.getName() + " is closed " + closed.get().interval());
        }
        perform(OperationType.EDIT, new ConfirmEventCommand(this::events, eventId, room, slot,
                (studentId, s) -> availability.get(studentId).covers(s)));
    }

    /**
     * Cancels an event. The UI must ask for confirmation before calling this.
     * @param eventId the event to cancel
     * @throws IllegalArgumentException if the event is unknown
     * @throws IllegalStateException if the event is already cancelled
     */
    public void cancelEvent(int eventId) {
        perform(OperationType.DELETE, new CancelEventCommand(this::events, eventId));
    }

    /**
     * Checks whether the application holds no data at all
     * @return true if there are no students, rooms, availability or events
     */
	public boolean isEmpty() {
		return students.getAll().isEmpty() && rooms.getAll().isEmpty() && availability.getAll().isEmpty() && events.getAll().isEmpty() && closures.isEmpty();
	}

    /**
     * Lists events by date, earliest first (FR-07)
     * @param status only list events with this status, or null for every status
     * @param date only list events on this date, or null for every date
     * (an event with no scheduled time counts as on every day of its date window)
     * @return the events in date order, ties broken by ID
     */
	public List<Event> listEvents(EventStatus status, LocalDate date) {
		return events.listByDate(status, date);
	}

    /**
     * Exports one event's roster as a UTF-8 CSV file (FR-07).
     * This only reads data, so it is not a mutation and does not go into undo/redo.
     * @param eventId the event to export
     * @param file where to write the CSV (replaced if it exists)
     * @return the absolute path of the written file
     * @throws IllegalArgumentException if the event doesn't exist or the file is null
     * @throws IOException if the file can't be written
     */
	public Path exportRoster(int eventId, Path file) throws IOException {
		Event event = events.getEvent(eventId)
				.orElseThrow(() -> new IllegalArgumentException("Unknown event ID: " + eventId));
		return RosterCsv.write(event, students::getStudent, file);
	}

    /**
     * Saves everything to the store
     * @throws StorageException if the data cannot be written (the previous save is left untouched), 
     * or if saving is blocked because the saved data could not be loaded and must not be overwritten
     */
	public void save() throws StorageException {
		if (saveBlocked)
			throw new StorageException("Saving is disabled since saved data couldn't be loaded and would be overwritten. Fix or move the data file, then restart");
		store.save(snapshot());
	}
	
    /**
     * Loads the saved data into this (empty) application. Call once at startup.
     * Nothing is changed if loading fails. After a failure saving is blocked, so a damaged file is never overwritten.
     * @return true if saved data was loaded, false if nothing had been saved yet (offer the seed data)
     * @throws StorageException if the saved data is unreadable, corrupt, or inconsistent
     * @throws IllegalStateException if the application already holds data
     */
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
	
    /**
     * Loads sample data from another store (for example the seed file) into this empty application.
     * It is not saved until save() is called, and it is outside undo/redo.
     * @param seedSource where the seed data is read from
     * @throws StorageException if the seed data is missing, unreadable, or inconsistent
     * @throws IllegalStateException if the application already holds data
     */
	public void loadSeed(DataStore seedSource) throws StorageException {
		AppData seed = seedSource.load().orElseThrow(() -> new StorageException("No seed data was found"));
		apply(seed);
	}
	
    /**
     * Copies the current state of the managers into a snapshot
     * @return the snapshot to save
     */
	private AppData snapshot() {
		List<StudentData> studentData = students.getAll().stream()
                .map(s -> new StudentData(s.getID(), s.getName(), s.getEmail())).toList();
		
        List<RoomData> roomData = rooms.getAll().stream()
                .map(r -> new RoomData(r.getID(), r.getName(), r.getCapacity(), List.copyOf(r.getFeatures()))).toList();
        
        List<AvailabilityData> availabilityData = new ArrayList<>();
        
        for (Map.Entry<Integer, StudentAvailability> entry : availability.getAll().entrySet()) {
            if (!entry.getValue().isEmpty())
                availabilityData.add(new AvailabilityData(entry.getKey(), entry.getValue().intervals()));
        }
        
        List<EventData> eventData = events.getAll().stream()
                .map(e -> new EventData(e.getID(), e.getPlan(), e.getStatus(), new LinkedHashMap<>(e.getResponses()),
                        e.getRoom().map(Room::getID).orElse(null), e.getScheduled().orElse(null),
                        e.getHistory().stream().map(r -> new ReplanData(r.oldRoom().getID(), r.oldSlot(),
                                r.oldResponses(), r.newRoom().getID(), r.newSlot())).toList())).toList();
        
        List<ClosureData> closureData = closures.getAll().stream()
                .map(c -> new ClosureData(c.roomId(), c.interval())).toList();
        
        return new AppData(AppData.CURRENT_VERSION, studentData, roomData, availabilityData, eventData, closureData);
	}

    private static List<ReplanRecord> restoreHistory(EventData saved, RoomCatalogue savedRooms) {
        List<ReplanRecord> records = new ArrayList<>();
        for (ReplanData h : saved.history()) {
            Room oldRoom = savedRooms.getRoom(h.oldRoomId()).orElseThrow(() -> new IllegalArgumentException(
                    "Event " + saved.id() + " history uses unknown room " + h.oldRoomId()));
            Room newRoom = savedRooms.getRoom(h.newRoomId()).orElseThrow(() -> new IllegalArgumentException(
                    "Event " + saved.id() + " history uses unknown room " + h.newRoomId()));
            if (!h.oldResponses().keySet().equals(new HashSet<>(saved.plan().invitees())))
                throw new IllegalArgumentException("Event " + saved.id() + " history has responses that do not match its invitees");
            if (!records.isEmpty()) {
                ReplanRecord previous = records.get(records.size() - 1);
                if (!previous.newRoom().equals(oldRoom) || !previous.newSlot().equals(h.oldSlot()))
                    throw new IllegalArgumentException("Event " + saved.id() + " history entries do not follow on from each other");
            }
            records.add(new ReplanRecord(oldRoom, h.oldSlot(), h.oldResponses(), newRoom, h.newSlot()));
        }
        if (!records.isEmpty()) {
            ReplanRecord last = records.get(records.size() - 1);
            Room current = saved.roomId() == null ? null : savedRooms.getRoom(saved.roomId()).orElse(null);
            if (current == null || !last.newRoom().equals(current) || !last.newSlot().equals(saved.scheduled()))
                throw new IllegalArgumentException("Event " + saved.id() + " history does not end at the event's current room and time");
        }
        return records;
    }

    /**
     * Builds the managers from a snapshot. Everything goes through the same validation as normal use,
     * so an inconsistent file is rejected instead of loaded. All or nothing: new managers are filled first
     * and only swapped in once everything succeeded.
     * @param data the snapshot to load
     * @throws StorageException if the data is inconsistent (the application is left empty)
     * @throws IllegalStateException if the application already holds data
     */
	private void apply(AppData data) throws StorageException {
		if (!isEmpty()) throw new IllegalStateException("Data can only be loaded into an empty application");
		 
        RoomCatalogue newRooms = new RoomCatalogue();
        AvailabilityManager newAvailability = new AvailabilityManager(studentExists);
        EventManager newEvents = new EventManager(studentExists);
        ClosureManager newClosures = new ClosureManager(id -> newRooms.getRoom(id).isPresent());
        try {
            // Students first, because availability and events check their student IDs against them
            List<Map<String, String>> records = new ArrayList<>();
            for (StudentData s : data.students())
                records.add(Map.of("id", String.valueOf(s.id()), "name", s.name(), "email", s.email()));
            students.importStudents(records);
 
            for (RoomData r : data.rooms()) {
                Set<RoomFeature> features = EnumSet.noneOf(RoomFeature.class);
                features.addAll(r.features());
                newRooms.addRoom(r.id(), r.name(), r.capacity(), features);
            }
 
            Set<Integer> seen = new HashSet<>();
            for (AvailabilityData a : data.availability()) {
                if (!seen.add(a.studentId()))
                    throw new IllegalArgumentException("Availability is listed twice for student " + a.studentId());
                newAvailability.restore(a.studentId(), StudentAvailability.of(a.intervals()));
            }
 
            for (EventData e : data.events()) {
                Room room = null;
                if (e.roomId() != null) {
                    Optional<Room> found = newRooms.getRoom(e.roomId());
                    if (found.isEmpty())
                        throw new IllegalArgumentException("Event " + e.id() + " uses unknown room " + e.roomId());
                    room = found.get();
                }
                newEvents.restoreEvent(e.id(), e.plan(), e.status(), e.responses(), room, e.scheduled(), restoreHistory(e, newRooms));
            }
 
            // Closures last, they only check their room IDs (FR-09)
            for (ClosureData c : data.closures())
                newClosures.restore(new RoomClosure(c.roomId(), c.interval()));
        } catch (RuntimeException ex) {
            // Students are the only part that already touched shared state, put them back to empty
            students.reset();
            throw new StorageException("The saved data is inconsistent and was not loaded: " + ex.getMessage(), ex);
        }
        // Everything was valid, now swap the new managers in
        rooms = newRooms;
        availability = newAvailability;
        events = newEvents;
        closures = newClosures;
        attendance = new AttendanceService(events, availability, closures); //load and loadSeed replace managers, so this is needed
        history.clear(); // old undo steps would refer to data that no longer exists
	}
}
