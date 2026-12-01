package com.team9.scheduler;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * The scheduler class algorithm, implemented as a singleton
 * Scheduler
 */

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.xml.datatype.Duration;

import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventManager;
import com.team9.event.EventStatus;
import com.team9.event.Response;
import com.team9.room.Room;
import com.team9.room.RoomCatalogue;
import com.team9.student.Student;
import com.team9.student.StudentManager;
import com.team9.time.AvailabilityManager;
import com.team9.time.OpeningHours;
import com.team9.time.TimeInterval;

public class Scheduler {

    private EventManager eventManager;
    private RoomCatalogue catalogue;
    private AvailabilityManager availabilityManager;

    public Scheduler(EventManager eventManager, RoomCatalogue catalogue, AvailabilityManager availabilityManager) {
        this.eventManager = eventManager;
        this.catalogue = catalogue;
        this.availabilityManager = availabilityManager;
    }

    /**
     * Finds valid room candidates for an event
     * 
     * @param event This event should have an event draft attached to it.
     * @return
     */
    public List<SchedulingCandidate> findCandidates(Event event) {
        List<SchedulingCandidate> foundCandidates = new ArrayList<>();
        for (Room room : catalogue.getAll()) {
            // Check room constraints and cry
            boolean roomValid = room.getCapacity() >= event.getPlan().invitees().size() && room.getFeatures().containsAll(event.getPlan().requiredFeatures());

            // Enumerate every date in the event window.
            for (LocalDate date = event.getPlan().windowStart(); !date.isAfter(event.getPlan().windowEnd()); date = date.plusDays(1)) {
                // Enumerate every possible 30-minute start time.
                for (LocalTime start = OpeningHours.OPEN; !start.plusMinutes(event.getPlan().durationMinutes()).isAfter(OpeningHours.CLOSE); start = start.plusMinutes(30)){
                    // Increment it constantly
                    LocalTime end = start.plusMinutes(event.getPlan().durationMinutes());
                    TimeInterval interval = new TimeInterval(date, start, end);
                    // Find eligible invitees.
                    List<Student> eligibleStudents = new ArrayList<>();
                    // Stream all of our students
                    for (Student student : event.getPlan().invitees().stream().map((id)-> StudentManager.getManager().getStudent(id)).toList()){
                       if(!availabilityManager.get(student.getID()).covers(interval)) continue;
                        if(eventManager.getAll().stream().anyMatch((testEvents)-> testEvents.getID() != event.getID() && testEvents.getStatus() == EventStatus.SCHEDULED && testEvents.getResponses().containsKey(student.getID()) && testEvents.getResponses().get(student.getID()) == Response.ACCEPTED)) continue;
                        eligibleStudents.add(student);
                    }
                    // No rooms have any scheduling conflicts by default
                    boolean roomAvailable = true;
                    // Check whether the entire candidate qualifies.
                    boolean accepted = roomValid
                            && roomAvailable
                            && eligibleStudents.size() >= event.getPlan().minAttendance();

                    // Add every candidate, valid or invalid.
                    foundCandidates.add(new SchedulingCandidate(
                            accepted,
                            interval,
                            room,
                            eligibleStudents));
                }
            }
        }

        // Sort candidates using the required tie-break order.
        foundCandidates.sort(
                Comparator
                        // Entire valid candidates first.
                        .comparing(SchedulingCandidate::accepted)
                        .reversed()
                        .thenComparing(Comparator.comparingInt( (SchedulingCandidate c) -> c.eligibleStudents().size()).reversed()) // Most eligible students first.
                        // Earliest date/time first.
                        .thenComparing(SchedulingCandidate::interval)
                        // Fewest unused seats first.
                        .thenComparingInt(c -> c.room().getCapacity() - event.getPlan().invitees().size())
                        // Lowest room ID first.
                        .thenComparingInt(c -> c.room().getID()));
        return foundCandidates;
    }

}
