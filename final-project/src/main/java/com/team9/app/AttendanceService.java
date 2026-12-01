package com.team9.app;

import java.util.Optional;

import com.team9.app.AttendanceSummary.Eligibility;
import com.team9.app.AttendanceSummary.Row;
import com.team9.event.EligibilityRules;
import com.team9.event.Event;
import com.team9.event.EventManager;
import com.team9.event.EventStatus;
import com.team9.event.Response;
import com.team9.time.AvailabilityManager;
import com.team9.time.StudentAvailability;
import com.team9.time.TimeInterval;

/**
 * 
 */
public class AttendanceService {
	private final EventManager events;
	private final AvailabilityManager availability;
	
	/**
	 * Creates the service over managers it coordinates
	 * @param events, the event manager
	 * @param availability, the availability manager
	 * @throws IllegalArgumentException if either is null
	 */
	public AttendanceService(EventManager events, AvailabilityManager availability) {
		if (events == null || availability == null)
			throw new IllegalArgumentException("Both managers are required");
		this.events = events;
		this.availability = availability;
	}
	
	/**
	 * 
	 * @param eventId
	 * @param studentId
	 * @param response
	 * @return
	 * @throws IllegalArgumentException
	 */
	public boolean recordResponse(int eventId, int studentId, Response response) throws IllegalArgumentException {
		if (response == null) throw new IllegalArgumentException("A response is required");
		Event event = events.getEvent(eventId).orElseThrow(() -> new IllegalArgumentException("Unknown event ID: " + eventId));
		
		if (!event.getResponses().containsKey(studentId))
			throw new IllegalArgumentException("Student " + studentId + " is not invited to event " + eventId);
		
		if (response == Response.ACCEPTED && event.getStatus() == EventStatus.SCHEDULED && event.getResponses().get(studentId) != Response.ACCEPTED) {
			TimeInterval slot = event.getScheduled().orElseThrow(() -> new IllegalStateException("Scheduled event " + eventId + " has no time"));
			Optional<String> reason = EligibilityRules.ineligibleReason(studentId, slot, availability.get(studentId), eventId, events.getAll());
			if (reason.isPresent()) throw new IllegalArgumentException("Cannot accept: " + reason.get());
		}
		return events.recordResponse(eventId, studentId, response);
	}

}
