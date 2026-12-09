package com.team9.storage;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
 
import com.team9.event.EventDraft;
import com.team9.event.EventStatus;
import com.team9.event.Response;
import com.team9.room.RoomFeature;
import com.team9.time.TimeInterval;

/**
 * An immutable snapshot of everything CampusPlan saves. This is exactly what the JSON file contains.
 * The records hold plain data only (IDs instead of object references), so the storage layer never needs
 * to know about StudentManager, RoomCatalogue or the other managers. CampusPlanApp converts between
 * the managers and this snapshot.
 * Every record validates that required values are present, so a damaged file fails loudly when it is read.
 * AppData
 * @param formatVersion the version of the file format, see CURRENT_VERSION
 * @param students every student
 * @param rooms every room
 * @param availability the merged availability of each student that has any
 * @param events every event, including scheduled and cancelled ones
 * @param closures every room closure (FR-09), empty if there are none
 */
public record AppData(int formatVersion, List<StudentData> students, List<RoomData> rooms, List<AvailabilityData> availability, List<EventData> events,
		List<ClosureData> closures) {
    public static final int CURRENT_VERSION = 2;
    public static final int P2_VERSION = 1;
	
    /**
     * Checks that every section is present and has no empty entries, then stores unmodifiable copies
     * @throws IllegalArgumentException if a section is missing or contains null
     */
	public AppData {
		if (students == null || rooms == null || availability == null || events == null)
			throw new IllegalArgumentException("The data is missing a section (students/rooms/availability/events");
		
		students = noNulls(students, "students");
		rooms = noNulls(rooms, "rooms");
		availability = noNulls(availability, "availability");
		events = noNulls(events, "events");
		closures = closures == null ? List.of() : noNulls(closures, "closures");
	}
	
    /**
     * Creates a snapshot with no room closures
     */
	public AppData(int formatVersion, List<StudentData> students, List<RoomData> rooms, List<AvailabilityData> availability, List<EventData> events) {
		this(formatVersion, students, rooms, availability, events, List.of());
	}
	
    /**
     * Copies a list after checking it has no null entries (List.copyOf alone would throw a NullPointerException)
     * @param list the list to copy
     * @param section the section name, used in the error message
     * @return an unmodifiable copy
     * @throws IllegalArgumentException if any entry is null
     */
	private static <T> List<T> noNulls(List<T> list, String section) {
		for (T item : list) {
			if (item == null) throw new IllegalArgumentException("The '" + section + "' section contains an empty entry");
		}
		return List.copyOf(list);
	}
	
    /**
     * A saved student
     * @param id the student's ID
     * @param name the student's name
     * @param email the student's email, as entered
     */
	public record StudentData(int id, String name, String email) {
		public StudentData {
			if (name == null || email == null) 
				throw new IllegalArgumentException("A student record is missing its name/email");
		}
	}
	
    /**
     * A saved room
     * @param id the room's ID
     * @param name the room's name
     * @param capacity the number of seats
     * @param features the room's features, may be empty
     */
	public record RoomData(int id, String name, int capacity, List<RoomFeature> features) {
		public RoomData {
			if (name == null || features == null) 
				throw new IllegalArgumentException("A room record is missing its name/features");
			for (RoomFeature feature : features) {
				if (feature == null) throw new IllegalArgumentException("A room record has an empty feature");
			}
			features = List.copyOf(features);
		}
	}
	
    /**
     * A saved student availability
     * @param studentId the student the intervals belong to
     * @param intervals the student's intervals (validated by TimeInterval when read)
     */
	public record AvailabilityData(int studentId, List<TimeInterval> intervals) {
		public AvailabilityData {
			if (intervals == null)
				throw new IllegalArgumentException("An availability record is missing its intervals");
			for (TimeInterval interval : intervals) {
				if (interval == null) throw new IllegalArgumentException("An availability record has an empty interval");
			}
			intervals = List.copyOf(intervals);
		}
	}
	
    /**
     * A saved event
     * @param id the event's ID
     * @param plan the planning fields (validated by EventDraft when read)
     * @param status DRAFT, SCHEDULED or CANCELLED
     * @param responses each invitee's response, keyed by student ID
     * @param roomId the reserved room's ID, null if there is none
     * @param scheduled the scheduled date and time, null if there is none
     * @param history the event's rescheduling history
     */
    public record EventData(int id, EventDraft plan, EventStatus status, Map<Integer, Response> responses, Integer roomId, TimeInterval scheduled, List<ReplanData> history) {
        public EventData {
            if (plan == null || status == null || responses == null)
                throw new IllegalArgumentException("An event record is missing its plan/status/response");
            responses = Collections.unmodifiableMap(new LinkedHashMap<>(responses));
            history = history == null ? List.of() : noNulls(history, "history");
        }
        /**
         * Creates an event record with no rescheduling history
         */
        public EventData(int id, EventDraft plan, EventStatus status, Map<Integer, Response> responses, Integer roomId, TimeInterval scheduled) {
            this(id, plan, status, responses, roomId, scheduled, List.of());
        }
    }

    /**
     * One saved entry of an event's rescheduling history
     * @param oldRoomId the room the event was in before the change
     * @param oldSlot the date and time before the change
     * @param oldResponses every invitee's response before the change
     * @param newRoomId the room the event was moved to
     * @param newSlot the date and time it was moved to
     */
    public record ReplanData(int oldRoomId, TimeInterval oldSlot, Map<Integer, Response> oldResponses, int newRoomId, TimeInterval newSlot) {
        public ReplanData {
            if (oldSlot == null || newSlot == null || oldResponses == null)
                throw new IllegalArgumentException("A history record is missing its times/responses");
            for (Map.Entry<Integer, Response> entry : oldResponses.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null)
                    throw new IllegalArgumentException("A history record has an empty response");
            }
            oldResponses = Collections.unmodifiableMap(new LinkedHashMap<>(oldResponses));
        }
    }
	
    /**
     * A saved room closure (FR-09)
     * @param roomId the closed room's ID
     * @param interval when it is closed (validated by TimeInterval when read)
     */
	public record ClosureData(int roomId, TimeInterval interval) {
		public ClosureData {
			if (interval == null)
				throw new IllegalArgumentException("A closure record is missing its time");
		}
	}
}
