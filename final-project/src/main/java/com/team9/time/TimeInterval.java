package com.team9.time;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

public record TimeInterval(LocalDate date, LocalTime start, LocalTime end) implements Comparable<TimeInterval>{
	
	public TimeInterval {
		if (date == null || start == null || end == null)
			throw new IllegalArgumentException("Date, start, and end are all required");
		if (!OpeningHours.isOnBoundary(start) || !OpeningHours.isOnBoundary(end))
			throw new IllegalArgumentException("Times must be on 30-min boundaries");
		if (!start.isBefore(end))
			throw new IllegalArgumentException("Start must be before end");
		if (!OpeningHours.isWithin(start,end))
			throw new IllegalArgumentException("Interval must be within opening hours");
	}
	
	public int durationMinutes() {
		return (int) Duration.between(start, end).toMinutes();
	}
	
	public boolean covers(TimeInterval other) {
		return date.equals(other.date) && !start.isAfter(other.start) && !end.isBefore(other.end);
	}
	
	public boolean overlaps(TimeInterval other) {
		return date.equals(other.date) && start.isBefore(other.end) && other.start.isBefore(end);
	}
	
	public boolean touches(TimeInterval other) {
		return date.equals(other.date) && (end.equals(other.start) || other.end.equals(start));
	}
	
	public TimeInterval union(TimeInterval other) {
		//TODO
		return other;
	}
	
	@Override
	public int compareTo(TimeInterval other) {
		int byDate = date.compareTo(other.date);
		if (byDate != 0) return byDate;
		
		int byStart = start.compareTo(other.start);
		if (byStart != 0) return byStart;
		
		return end.compareTo(other.end);
	}
	
	@Override
	public String toString() {
		return date + " " + start + "-" + end;
	}
}
