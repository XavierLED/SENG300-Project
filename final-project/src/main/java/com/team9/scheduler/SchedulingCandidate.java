package com.team9.scheduler;

import java.util.List;

import com.team9.room.Room;
import com.team9.student.Student;
import com.team9.time.TimeInterval;

/**
 * This represents one of the provided scheduling candidates generated our scheduler
 * SchedulingCandidate
 * @param accepted Whether or not this candidate is accepted
 * @param interval The time interval for this candidate
 * @param room The room for the candidate
 * @param eligibleStudents The list of eligible students for the booking
 */
public record SchedulingCandidate(boolean accepted, TimeInterval interval, Room room, List<Student> eligibleStudents) {
}
