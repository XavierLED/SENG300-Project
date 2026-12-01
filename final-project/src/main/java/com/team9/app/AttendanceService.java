package com.team9.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;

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
 * Application operations for attendance (FR-06). Needs both eventmanager and availabilitymanager
 * The UI must record responses and remove availability through this class. Calling EventManager.recordResponse
 * or availabilityManager.removeInterval directly skips the availablity/conflict rules
 * 
 * Every operation checks everything first and changes data only when it will suceed for NFR-02
 * AttendanceService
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
	
	/**
	 * Adds available time. Adding can never break accepted event, so no checks needed
	 * @param studentId, the student
	 * @param interval, the time to add
	 * @throws IllegalArgumentException if student is unknown or interval is null
	 */
	public void addAvailability(int studentId, TimeInterval interval) throws IllegalArgumentException {
		availability.addInterval(studentId, interval);
	}
	
	/**
	 * Removes available time, unless that removal would leave the student without availablity for an event
	 * they have ACCEPTED. In that case, the edit is rejected and message names the affected events
	 * 
	 * @param studentId, the student
	 * @param interval, the time to remove
	 * @throws IllegalArgumentException if student is unknown, interval is null, or accepted event would be broken.
	 */
	public void removeAvailability(int studentId, TimeInterval interval) throws IllegalArgumentException {
		//minus() returns a new availability so we can test the result before storing anything
		StudentAvailability proposed = availability.get(studentId).minus(interval);
		List<Event> broken = EligibilityRules.acceptedEventsNotCoveredBy(studentId, proposed, events.getAll());
		
		if (!broken.isEmpty()) {
			String list = broken.stream().map(e -> "event " + e.getID() + " \"" + e.getPlan().title() + "\" at " + e.getScheduled().orElseThrow()).collect(Collectors.joining("; "));
			throw new IllegalArgumentException("Cannot remove that time, student " + studentId + " has accepted " + list + ". Change the response or cancel event first.");
		}
		availability.removeInterval(studentId, interval);
	}
	
	/**
	 * Builds the attendance summary of an event: response counts and eligiblity reported separately
	 * @param eventId, the event in question
	 * @return the summary
	 * @throws IllegalArgumentException if the event is unknown
	 */
	public AttendanceSummary summarize(int eventId) throws IllegalArgumentException {
		Event event = events.getEvent(eventId).orElseThrow(() -> new IllegalArgumentException("Unknown event ID: " + eventId));
		
		//Only a SCHEDULED event has time to be eligible for
		Optional<TimeInterval> slot = event.getStatus() == EventStatus.SCHEDULED ? event.getScheduled() : Optional.empty();
		List<Row> rows = new ArrayList<>();
		int accepted = 0, declined = 0, pending = 0, eligible = 0;
		
		for (Map.Entry<Integer, Response> entry : event.getResponses().entrySet()) {
			int studentId = entry.getKey();
			Response response = entry.getValue();
			
			switch(response) {
				case ACCEPTED -> accepted++;
				case DECLINED -> declined++;
				case PENDING -> pending++;
			}
			
			if (slot.isEmpty()) {
				rows.add(new Row(studentId, response, Eligibility.NOT_EVALUATED, null));
				continue;
			}
			
			//This event's own acceptance is ignored, so it don't clash with itself
			Optional<String> reason = EligibilityRules.ineligibleReason(
					studentId, slot.get(), availability.get(studentId), eventId, events.getAll());
			if (reason.isPresent()) {
				rows.add(new Row(studentId, response, Eligibility.INELIGIBLE, reason.get()));
			} else {
				eligible++;
				rows.add(new Row(studentId, response, Eligibility.ELIGIBLE, null));
			}
 		}
		return new AttendanceSummary(eventId, event.getStatus(), List.copyOf(rows), accepted, declined, pending, slot.isPresent() ? OptionalInt.of(eligible) : OptionalInt.empty());
	
	
	}

}
