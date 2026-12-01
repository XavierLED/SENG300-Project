package com.team9.event;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.team9.room.RoomFeature;
import com.team9.time.OpeningHours;

/**
 * The immutable, validated planning fields of an event
 * Every instance is guaranteed valid due to constructor rejecting anything that breaks event rules
 * EventDraft
 * @param title the the title of the event
 * @param invitees the IDs of the invited students
 * @param windowStart the first time the event may happen on
 * @param windowEnd the last time the event may happen on
 * @param durationMinutes total time the event will last
 * @param requiredFeatures features the room must have
 * @param minAttendance the least number of people that must be able to show up
 */
public record EventDraft(String title, List<Integer> invitees, LocalDate windowStart, LocalDate windowEnd, int durationMinutes, Set<RoomFeature> requiredFeatures, int minAttendance) {
    
	/**
	 * Validates the fields and stores trimmed, defensively copied values
	 * @throws IllegalArgumentException if any value is missing or not viable for an event
	 */
	public EventDraft {
        if (title == null || invitees == null || windowStart == null || windowEnd == null || requiredFeatures == null) {
            throw new IllegalArgumentException("Missing a required field");
        }
        if (invitees.stream().anyMatch(Objects::isNull) || requiredFeatures.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Invitees and features cannot contain null");
        }
        title = title.trim();
        if (title.isEmpty() || title.length() > 100){
            throw new IllegalArgumentException("Title is not 1-100 characters");
        }
        Set<Integer> inviteesHash = new HashSet<>(invitees);
        if (inviteesHash.size() != invitees.size()){
            throw new IllegalArgumentException("Invitees must be distinct");
        }
        if (invitees.size() < 2 || invitees.size() > 20){
            throw new IllegalArgumentException("Invite 2-20 students");
        }
        if (windowEnd.isBefore(windowStart) || ChronoUnit.DAYS.between(windowStart, windowEnd) + 1 > 7) {
            throw new IllegalArgumentException("Date window must be 1-7 consecutive days");
        }
        if (durationMinutes < 30 || durationMinutes > 180 || durationMinutes % OpeningHours.STEP_MINUTES != 0) {
            throw new IllegalArgumentException("Duration must be 30-180 minutes in 30-minute steps");
        }
        if (minAttendance < 2 || minAttendance > invitees.size()) {
            throw new IllegalArgumentException("Minimum attendance must be 2 to the invitee count");
        }
        invitees = List.copyOf(invitees);
        requiredFeatures = requiredFeatures.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(requiredFeatures));
    }
}