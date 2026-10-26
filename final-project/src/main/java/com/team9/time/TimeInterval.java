package com.team9.time;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * An immutable, half-open time interval [start, end) on a single date
 * Half-open meaning an interval ending at 14:00 does not conflict with one starting at 14:00
 * Every instance is guaranteed valid, constructor only rejects anything that breaks the interval rules, so
 * invalid intervals cannot exist anywhere else in the system.
 * TimeInterval
 * 
 * @param date, the single date the interval falls on
 * @param start, the inclusive start time, on 30-min boundary, no earlier than 08:00
 * @param end, the exclusive end time, on 30-min boundary, no later than 22:00
 */
public record TimeInterval(LocalDate date, LocalTime start, LocalTime end) implements Comparable<TimeInterval>{
	
	/**
	 * Validates the interval rules
	 * @throws IllegalArgumentException if any value is null, a time is off a 30-min boundary,
	 * start is not before end, or if interval is outside opening hours
	 */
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
	
	/**
	 * Gets length of interavl
	 * @return the duration in minutes, always a positive multiple of 30
	 */
	public int durationMinutes() {
		return (int) Duration.between(start, end).toMinutes();
	}
	
	/**
	 * Checks if the inteval fully contains another (used for "availability covers the whole event")
	 * @param other, the interval that must fit inside this one
	 * @return true if same date, this starts no later than "other" and ends no earlier than "other"
	 */
	public boolean covers(TimeInterval other) {
		return date.equals(other.date) && !start.isAfter(other.start) && !end.isBefore(other.end);
	}
	
	/**
	 * Checks if 2 intervals share any time. Half-open, intervals that only touch do NOT overlap
	 * @param other, the interval to compare with
	 * @return true if same date, and each starts STRICTLY before the other ends
	 */
	public boolean overlaps(TimeInterval other) {
		return date.equals(other.date) && start.isBefore(other.end) && other.start.isBefore(end);
	}
	
	/**
	 * Checks whether 2 intervals are adjacent: one ends exactly when other starts
	 * @param other, the interval to compare with
	 * @return true if same date, and one's end equals other's start
	 */
	public boolean touches(TimeInterval other) {
		return date.equals(other.date) && (end.equals(other.start) || other.end.equals(start));
	}
	
	/**
	 * Combines 2 overlapping or adjacent intervals into one
	 * @param other, the interval to merge with
	 * @return the smallet interval covering both
	 * @throws IllegalArgumentException if the intervals don't overlap or touch
	 */
	public TimeInterval union(TimeInterval other) {
		if (!overlaps(other) && !touches(other))
			throw new IllegalArgumentException("Cannot merge separated intervals: " + this + " and " + other);
		LocalTime newStart = start.isBefore(other.start) ? start : other.start;
		LocalTime newEnd = end.isAfter(other.end) ? end : other.end;
		return new TimeInterval(date, newStart, newEnd);
	}
	
	/**
	 * Orders by date, then start, then end
	 * Resulting sorted list is chronological
	 */
	@Override
	public int compareTo(TimeInterval other) {
		int byDate = date.compareTo(other.date);
		if (byDate != 0) return byDate;
		
		int byStart = start.compareTo(other.start);
		if (byStart != 0) return byStart;
		
		return end.compareTo(other.end);
	}
	
	/**
	 * Returns the string representation of the class
	 * <date> <start>-<end>
	 * eg. 2026-10-12 14:00-15:30
	 */
	@Override
	public String toString() {
		return date + " " + start + "-" + end;
	}
}
