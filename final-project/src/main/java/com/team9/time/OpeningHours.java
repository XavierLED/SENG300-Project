package com.team9.time;

import java.time.LocalTime;

public final class OpeningHours {
	public static final LocalTime OPEN = LocalTime.of(8, 0);
	public static final LocalTime CLOSE = LocalTime.of(22, 0);
	public static final int STEP_MINUTES = 30;
	
	private OpeningHours() {}
	
	public static boolean isOnBoundary(LocalTime time) {
		return time.getMinute() % STEP_MINUTES == 0 && time.getSecond() == 0 && time.getNano() == 0;
	}
	
	public static boolean isWithin(LocalTime start, LocalTime end) {
		return !start.isBefore(OPEN) && !end.isAfter(CLOSE);
	}
}
