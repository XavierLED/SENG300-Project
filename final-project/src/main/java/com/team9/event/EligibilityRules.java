package com.team9.event;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.team9.time.StudentAvailability;
import com.team9.time.TimeInterval;

/**
 * 
 */
public class EligibilityRules {
	private EligibilityRules() {}
	
	/**
	 * 
	 * @param studentId
	 * @param slot
	 * @param ignoredEventId
	 * @param events
	 * @return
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
	 * 
	 * @param studentId
	 * @param slot
	 * @param availability
	 * @param ignoredEventId
	 * @param events
	 * @return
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
	 * 
	 * @param studentId
	 * @param proposed
	 * @param events
	 * @return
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
