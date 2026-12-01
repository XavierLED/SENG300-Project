package com.team9.event;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.team9.time.StudentAvailability;
import com.team9.time.TimeInterval;

/**
 * The attendance rules
 * One student can attend a time slot (is eligible) when:
 * 	1. Their availability covers the entire slot,
 *  2. They have no overlapping ACCEPTED attedance at another event
 *  
 *  Only ACCEPTED responses at SCHEDULED events reserve participant time.
 *  PENDING, DECLINED, drafts and cancelled events never do.
 *  
 *  EligibilityRules
 */
public class EligibilityRules {
	private EligibilityRules() {}
	
	/**
	 * Finds an event where the student is ACCEPTED and which overlaps the slot (half-open, so touching is okay)
	 * @param studentId, the student to check
	 * @param slot, the time they would like to attend
	 * @param ignoredEventId, an event to skip, normally the event being accepted or replanned
	 * @param events, every event to look through
	 * @return the first clashing event. Empty if there is none
	 */
	public static Optional<Event> overlappingAcceptedEvent(int studentId, TimeInterval slot, int ignoredEventId, Collection<Event> events) {
		for (Event other : events) {
			if (other.getID() == ignoredEventId) continue;	//only scheduled events hold time
			if (other.getStatus() != EventStatus.SCHEDULED) continue; //only accepted events reserves time
			if (other.getResponses().get(studentId) != Response.ACCEPTED) continue;
			
			Optional<TimeInterval> otherSlot = other.getScheduled();
			if (otherSlot.isPresent() && otherSlot.get().overlaps(slot)) return Optional.of(other);
		}
		return Optional.empty();
	}
	
	/**
	 * Explains why a student cannot attend a slot, using 2 eligibility rules
	 * @param studentId, the student to check
	 * @param slot, the time they would like to attend
	 * @param availability, the student's availability
	 * @param ignoredEventId, an event to skip when looking for clashes
	 * @param events, every event to check
	 * @return a short reason/empty if student is eligible
	 */
	public static Optional<String> ineligibleReason(int studentId, TimeInterval slot, StudentAvailability availability, int ignoredEventId, Collection<Event> events) {
		if (!availability.covers(slot))
			return Optional.of("Not available for the whole time (" + slot + ")");
		
		Optional<Event> clash = overlappingAcceptedEvent(studentId, slot, ignoredEventId, events);
		if (clash.isPresent()) {
			Event other = clash.get();
			return Optional.of("Already accepted event " + other.getID() + " \"" + other.getPlan().title() + "\" at " + other.getScheduled().orElseThrow());
		}
		return Optional.empty();
	}
	
	/**
	 * Finds the SCHEDULED event where the student is ACCEPTED but a proposed availability would
	 * no longer cover the event time. Used to reject availability edits which would break an acceptance
	 * 
	 * @param studentId, the student whose availability would change
	 * @param proposed, the availablity as it would be AFTER the edit
	 * @param events, every event to check
	 * @return the events that would be broken. Empty if edit is perfectly safe.
	 */
	public static List<Event> acceptedEventsNotCoveredBy(int studentId, StudentAvailability proposed, Collection<Event> events) {
		List <Event> broken = new ArrayList<>();
		
		for (Event event : events) {
			if (event.getStatus() != EventStatus.SCHEDULED) continue;
			if (event.getResponses().get(studentId) != Response.ACCEPTED) continue;
			
			Optional<TimeInterval> slot = event.getScheduled();
			if (slot.isPresent() && !proposed.covers(slot.get())) 
				broken.add(event);
		}
		return List.copyOf(broken);
 	}

}
