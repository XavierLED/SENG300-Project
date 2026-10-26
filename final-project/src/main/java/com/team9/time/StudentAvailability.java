package com.team9.time;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * The availability of ONE student: a chronological list of non-overlapping and non-adjacent intervals
 * This class is immutable. plus() and minus() returns a new StudentAvailability object
 * 			-failed edits cannot corrupt existing data (NFR-02)
 * Missing availability means unavailable, so a student with no entry is empty()
 * 
 * StudentAvailability
 */
public final class StudentAvailability {
	private static final StudentAvailability EMPTY = new StudentAvailability(List.of());
	
	//Invariant: sorted, merged, unmodifiable
	private final List<TimeInterval> intervals;
	
	/**
	 * Private constructor, callers go through empty(), of(), plus(), minus()
	 * @param intervals, an already merged/sorted list
	 */
	private StudentAvailability(List<TimeInterval> intervals) {
		this.intervals = intervals;
	}
	
	/**
	 * Gets an availability with no intervals (the student is unavaiable at every time)
	 * @return the empty availability
	 */
	public static StudentAvailability empty() {
		return EMPTY;
	}
	
	/**
	 * Builds availability from any collection of intervals, merging overlapping and adjacent ones
	 * Used when loading from storage**
	 * @param input, the intervals in any order, may overlap
	 * @return the merged availability
	 * @throws IllegalArgumentException if the collection/element is null
	 */
	public static StudentAvailability of(Collection<TimeInterval> input) {
		if (input == null) throw new IllegalArgumentException("Intervals may not be null");
		
		for (TimeInterval interval : input) {
			if (interval == null) throw new IllegalArgumentException("Intevals may not contain null");
		}
		
		return new StudentAvailability(merge(input));
	}
	
	/**
	 * Adds an interval, merging it with any it overlaps or touches
	 * @param added, the interval to add
	 * @return a new availability including the interval
	 * @throws IllegalArgumentException if added is null
	 */
	public StudentAvailability plus(TimeInterval added) {
		if (added == null) throw new IllegalArgumentException("Interval may not be null");
		
		List<TimeInterval> all = new ArrayList<>(intervals);
		all.add(added);
		return new StudentAvailability(merge(all));
	}
	
	/**
	 * Removes an interval, if it falls in the middle of an existing interval, that interval is split
	 * Eg. removing 10:00-11:00 from 09:00-12:00 leaves 09:00-10:00 and 11:00-12:00
	 * Removing time that was already unavailable does nothing
	 * 
	 * @param removed, the span to remove
	 * @return a new availability without that time
	 * @throws IllegalArgumentException if removed is null
	 */
	public StudentAvailability minus(TimeInterval removed) {
		if (removed == null) throw new IllegalArgumentException("Interval may not be null");
		
		List<TimeInterval> result = new ArrayList<>();
		for (TimeInterval existing : intervals) {
			//Untouched intervals are kept as they are
			if (!existing.overlaps(removed)) {
				result.add(existing);
				continue;
			}
			//Keep whatever sticks out on left and on right of removed span
			//Two pieces can never be adjacent because the removed span sits between them
			if (existing.start().isBefore(removed.start()))
				result.add(new TimeInterval(existing.date(), existing.start(), removed.start()));
			if (removed.end().isBefore(existing.end()))
				result.add(new TimeInterval(existing.date(), removed.end(), existing.end()));
		}
		return new StudentAvailability(List.copyOf(result));
	}
	
	/**
	 * Checks whether the student is available for a whole event slot
	 * Since adjacent intervals were merged, one interval must cover the slot itself
	 * So 09:00-10:00 + 10:00-11:00 correctly covers 09:30-10:30
	 * 
	 * @param slot, the event's date and start/end
	 * @return true only if a single interval covers the complete slot
	 * @throws IllegalArgumentException if slot is null
	 */
	public boolean covers(TimeInterval slot) {
		if (slot == null) throw new IllegalArgumentException("Slot may not be null");
		return intervals.stream().anyMatch(interval -> interval.covers(slot));
	}
	
	/**
	 * Gets every interval in chronological order
	 * @return an unmodifiable merged list
	 */
	public List<TimeInterval> intervals() {
		return intervals;
	}
	
	/**
	 * Gets the intervals falling on one date
	 * @param date, the date to look at
	 * @return an unmodifiable chronological list, empty if none
	 */
	public List<TimeInterval> intervalsOn(LocalDate date) {
		return intervals.stream().filter(interval -> interval.date().equals(date)).toList();
	}
	
	/**
	 * Checks if student has no availability at all
	 * @return true if there are no intervals
	 */
	public boolean isEmpty() {
		return intervals.isEmpty();
	}
	
	/**
	 * Sorts intervals and merges any that overlap/touch
	 * @param input, the raw intervals
	 * @return a sorted, merged, unmodifiable list
	 */
	private static List<TimeInterval> merge(Collection<TimeInterval> input) {
		List<TimeInterval> sorted = new ArrayList<>(input);
		List<TimeInterval> merged = new ArrayList<>();
		Collections.sort(sorted);
		
		for (TimeInterval next : sorted) {
			if (!merged.isEmpty()) {
				TimeInterval last = merged.get(merged.size()-1);
				
				//Because the list is sorted, next can only join the most recent interval
				//touches() is what makes 09:00-10:00 and 10:00-11:00 become one interval
				if (last.overlaps(next) || last.touches(next)) {
					merged.set(merged.size()-1, last.union(next));
					continue;
				}
			}
			merged.add(next);
		}
		return List.copyOf(merged);
 	}
	
	/**
	 * 2 availabilities are equal when they hold the same merged intervals
	 */
	@Override
	public boolean equals(Object o) {
		return o instanceof StudentAvailability other && intervals.equals(other.intervals);
	}
	
	/**
	 * Implements hashcode via the intervals
	 */
	@Override
	public int hashCode() {
		return intervals.hashCode();
	}
	
	/**
	 * Returns the intervals as a string
	 */
	@Override
	public String toString() {
		return intervals.toString();
	}
}
