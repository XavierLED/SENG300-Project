package com.team9.time;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public final class StudentAvailability {
	private static final StudentAvailability EMPTY = new StudentAvailability(List.of());
	
	private final List<TimeInterval> intervals;
	
	private StudentAvailability(List<TimeInterval> intervals) {
		this.intervals = intervals;
	}
	
	public static StudentAvailability empty() {
		return EMPTY;
	}
	
	public static StudentAvailability of(Collection<TimeInterval> input) {
		if (input == null) throw new IllegalArgumentException("Intervals may not be null");
		
		for (TimeInterval interval : input) {
			if (interval == null) throw new IllegalArgumentException("Intevals may not contain null");
		}
		
		return new StudentAvailability(merge(input));
	}
	
	public StudentAvailability plus(TimeInterval added) {
		//TODO adds an interval, merging it with any overlapping/touching
		return null;
	}
	
	public StudentAvailability minus(TimeInterval removed) {
		//TODO removes an interval, if it falls in the middle of an existing interval, it gets split
		return null;
	}
	
	public boolean covers(TimeInterval slot) {
		if (slot == null) throw new IllegalArgumentException("Slot may not be null");
		return intervals.stream().anyMatch(interval -> interval.covers(slot));
	}
	
	public List<TimeInterval> intervals() {
		return intervals;
	}
	
	public List<TimeInterval> intervalsOn(LocalDate date) {
		return intervals.stream().filter(interval -> interval.date().equals(date)).toList();
	}
	
	public boolean isEmpty() {
		return intervals.isEmpty();
	}
	
	private static List<TimeInterval> merge(Collection<TimeInterval> input) {
		//TODO Sorts intervals and merges any that overlap/touch
		return null;
	}
	
	@Override
	public boolean equals(Object o) {
		return o instanceof StudentAvailability other && intervals.equals(other.intervals);
	}
	
	@Override
	public int hashCode() {
		return intervals.hashCode();
	}
	
	@Override
	public String toString() {
		return intervals.toString();
	}
}
