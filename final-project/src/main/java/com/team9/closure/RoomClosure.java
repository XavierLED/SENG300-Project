package com.team9.closure;

import com.team9.time.TimeInterval;

/**
 * One closure of one room for a date and start/end time (FR-09, CR-01).
 * The interval follows the same rules as availability (30-min steps, 08:00-22:00, start before end),
 * since TimeInterval already rejects anything else.
 * Two closures are duplicates when they have the same room and exactly the same interval.
 * RoomClosure
 *
 * @param roomId, the ID of the closed room
 * @param interval, when the room is closed
 */
public record RoomClosure(int roomId, TimeInterval interval) implements Comparable<RoomClosure> {

	/**
	 * @throws IllegalArgumentException if the interval is null
	 */
	public RoomClosure {
		if (interval == null) throw new IllegalArgumentException("A closure needs a date and start/end time");
	}

	/**
	 * Orders by room ID, then chronologically
	 */
	@Override
	public int compareTo(RoomClosure other) {
		int byRoom = Integer.compare(roomId, other.roomId);
		if (byRoom != 0) return byRoom;
		return interval.compareTo(other.interval);
	}

	/**
	 * eg. room 3 closed 2026-12-08 09:00-11:00
	 */
	@Override
	public String toString() {
		return "room " + roomId + " closed " + interval;
	}
}
