package com.team9.closure;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.IntPredicate;

import com.team9.event.Event;
import com.team9.event.EventStatus;
import com.team9.time.TimeInterval;

/**
 * Keeps the room closures (FR-09, CR-01).
 * - Exact duplicates are rejected, but overlapping closures can both be kept. They act as one block (their union),
 *   because every check asks "does this time overlap ANY closure of the room", which is the same as asking
 *   whether it overlaps the union.
 * - NEEDS_REPLAN is never stored. needsReplan() works it out from the current closures each time it is asked,
 *   so removing the last overlapping closure clears it with no extra work.
 * - Closures never change an event. A flagged event stays SCHEDULED, keeps its room and its responses.
 * ClosureManager
 */
public class ClosureManager {
	private final IntPredicate roomExists;

	//TreeSet keeps closures sorted by room then time, and makes duplicate checks simple
	private final TreeSet<RoomClosure> closures = new TreeSet<>();

	/**
	 * @param roomExists, checks whether a room ID is in the catalogue
	 * @throws IllegalArgumentException if roomExists is null
	 */
	public ClosureManager(IntPredicate roomExists) {
		if (roomExists == null) throw new IllegalArgumentException("A room check is required");
		this.roomExists = roomExists;
	}

	/**
	 * Adds a closure for a room
	 * @param roomId, the room to close
	 * @param interval, when it is closed
	 * @return the new closure
	 * @throws IllegalArgumentException if the room is unknown, the interval is null, or the exact same closure
	 * already exists. Nothing changes when it throws.
	 */
	public RoomClosure add(int roomId, TimeInterval interval) {
		RoomClosure closure = check(roomId, interval);
		if (closures.contains(closure))
			throw new IllegalArgumentException("Room " + roomId + " is already closed at exactly " + interval);
		closures.add(closure);
		return closure;
	}

	/**
	 * Removes one closure. It must match an existing closure exactly (same room, date, start and end).
	 * @param roomId, the room
	 * @param interval, the closure's time
	 * @return the removed closure
	 * @throws IllegalArgumentException if no closure matches. Nothing changes when it throws.
	 */
	public RoomClosure remove(int roomId, TimeInterval interval) {
		if (interval == null) throw new IllegalArgumentException("A closure needs a date and start/end time");
		RoomClosure closure = new RoomClosure(roomId, interval);
		if (!closures.remove(closure))
			throw new IllegalArgumentException("Room " + roomId + " has no closure at exactly " + interval);
		return closure;
	}

	/**
	 * Puts a saved closure back, used when loading. Same rules as add().
	 * @param closure, the saved closure
	 * @throws IllegalArgumentException if the room is unknown or the closure is listed twice
	 */
	public void restore(RoomClosure closure) {
		if (closure == null) throw new IllegalArgumentException("Closure may not be null");
		add(closure.roomId(), closure.interval());
	}

	/**
	 * @return every closure, sorted by room then time (unmodifiable)
	 */
	public List<RoomClosure> getAll() {
		return List.copyOf(closures);
	}

	/**
	 * @param roomId, the room
	 * @return the room's closures in time order, as they were entered (unmodifiable)
	 */
	public List<RoomClosure> forRoom(int roomId) {
		return closures.stream().filter(c -> c.roomId() == roomId).toList();
	}

	/**
	 * Gets the closed time of a room with overlapping and touching closures joined into one block
	 * eg. 09:00-11:00 and 10:00-12:00 show as 09:00-12:00
	 * @param roomId, the room
	 * @return the merged blocks in time order (unmodifiable)
	 */
	public List<TimeInterval> closedBlocks(int roomId) {
		List<TimeInterval> merged = new ArrayList<>();
		for (RoomClosure closure : forRoom(roomId)) {
			TimeInterval next = closure.interval();
			if (!merged.isEmpty()) {
				TimeInterval last = merged.get(merged.size() - 1);
				if (last.overlaps(next) || last.touches(next)) {
					merged.set(merged.size() - 1, last.union(next));
					continue;
				}
			}
			merged.add(next);
		}
		return List.copyOf(merged);
	}

	/**
	 * Checks whether any closure of the room overlaps the time.
	 * Half-open like everything else: a closure ending at 10:00 does not block a slot starting at 10:00.
	 * @param roomId, the room
	 * @param interval, the time to check
	 * @return the first closure that overlaps, or empty if the room is open for the whole time
	 */
	public Optional<RoomClosure> blocking(int roomId, TimeInterval interval) {
		if (interval == null) return Optional.empty();
		return closures.stream()
				.filter(c -> c.roomId() == roomId && c.interval().overlaps(interval))
				.findFirst();
	}

	/**
	 * @param roomId, the room
	 * @param interval, the time to check
	 * @return true if any closure of the room overlaps the time
	 */
	public boolean isClosed(int roomId, TimeInterval interval) {
		return blocking(roomId, interval).isPresent();
	}

	/**
	 * Works out the NEEDS_REPLAN flag: a SCHEDULED event whose room is closed at any point of its time.
	 * DRAFT and CANCELLED events are never flagged.
	 * @param event, the event to check
	 * @return true if the event needs replanning
	 */
	public boolean needsReplan(Event event) {
		if (event == null || event.getStatus() != EventStatus.SCHEDULED) return false;
		if (event.getRoom().isEmpty() || event.getScheduled().isEmpty()) return false;
		return isClosed(event.getRoom().get().getID(), event.getScheduled().get());
	}

	/**
	 * @param events, the events to look through
	 * @return the events that need replanning, in the order given
	 */
	public List<Event> flagged(Collection<Event> events) {
		return events.stream().filter(this::needsReplan).toList();
	}

	/**
	 * @return true if there are no closures
	 */
	public boolean isEmpty() {
		return closures.isEmpty();
	}

	/**
	 * Validates a room and interval and builds the closure
	 */
	private RoomClosure check(int roomId, TimeInterval interval) {
		if (interval == null) throw new IllegalArgumentException("A closure needs a date and start/end time");
		if (!roomExists.test(roomId)) throw new IllegalArgumentException("Unknown room ID: " + roomId);
		return new RoomClosure(roomId, interval);
	}
}
