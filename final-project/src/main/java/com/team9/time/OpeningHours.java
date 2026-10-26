package com.team9.time;

import java.time.LocalTime;

/**
 * Source of CampusPlan's daily opening and closing hours, and time intervals, which can be changed here
 * Availability, events, room schedules should share these rules
 * OpeningHours
 */
public final class OpeningHours {
	public static final LocalTime OPEN = LocalTime.of(8, 0);		//Rooms open at 8:00 AM
	public static final LocalTime CLOSE = LocalTime.of(22, 0);		//Rooms close at 10:00 PM
	public static final int STEP_MINUTES = 30;						
	
	/**
	 * Util class, not meant to be instantiated
	 */
	private OpeningHours() {}
	
	/**
	 * Checks whether or not a time sits on a 30-minute boundary (e.g. 09:00 or 09:30)
	 * @param time, the time to check. Musn't be null
	 * @return true if the minute is 00 or 30 with no seconds/fractions
	 */
	public static boolean isOnBoundary(LocalTime time) {
		return time.getMinute() % STEP_MINUTES == 0 && time.getSecond() == 0 && time.getNano() == 0;
	}
	
	/**
	 * Checks whether a start and end time both fall within opening hours
	 * @param start, the start time. Must not be null
	 * @param end, the end time. Must not be null
	 * @return true if the start is no earlier than 09:00 and the end is no later than 22:00
	 */
	public static boolean isWithin(LocalTime start, LocalTime end) {
		return !start.isBefore(OPEN) && !end.isAfter(CLOSE);
	}
}
