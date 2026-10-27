package com.team9.time;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntPredicate;
/**
 * Class to manage availability specific to a student
 * AvailabilityManager
 */
public class AvailabilityManager {
    private final IntPredicate studentExists;
    private final Map<Integer, StudentAvailability> byStudent = new HashMap<>();
    /**
     * Creates a manager with no availability for any student
     * @param studentExists wether or not the student exists (boolean)
     */
    public AvailabilityManager(IntPredicate studentExists) {
        this.studentExists = studentExists;
    }
    /**
     * Checks if a student's id exists
     * @param id the id of the student
     * @throws IllegalArgumentException if the supplied arguments are invalid
     */
    private void requireStudent(int id) {
        if (!studentExists.test(id)) throw new IllegalArgumentException("Unknown student ID: " + id);
    }
    /**
     * Returns a student's availability
     * @param studentId the id of the student
     * @throws IllegalArgumentException if the supplied arguments are invalid
     * @return the availability of the student
     */
    public StudentAvailability get(int studentId) {
        requireStudent(studentId);
        return byStudent.getOrDefault(studentId, StudentAvailability.empty());
    }
    /**
     * Adds an interval to a student's availability
     * @param studentId the id of the student
     * @param interval the time interval to be added to student's availiability
     * @throws IllegalArgumentException if the supplied arguments are invalid
     */
    public void addInterval(int studentId, TimeInterval interval) {
        byStudent.put(studentId, get(studentId).plus(interval));   // get() checks the student
    }
    /**
     * Removes an interval to a student's availability
     * @param studentId the id of the student
     * @param interval the time interval to be removed from to student's availiability
     * @throws IllegalArgumentException if the supplied arguments are invalid
     */
    public void removeInterval(int studentId, TimeInterval interval) {
        byStudent.put(studentId, get(studentId).minus(interval));
    }
    
    /**
     * Gets the stored availability of every student which has one. Used when saving
     * @return an unmodifiable map from student ID to availability, ordered by ID
     */
    public Map<Integer, StudentAvailability> getAll() {
    	return Collections.unmodifiableMap(new TreeMap<>(byStudent));
    }
    
    /**
     * Sets a student's availability exactly as it was saved, used by loading functions
     * @param studentId, the id of student
     * @param availability, the saved availability
     * @throws IllegalArgumentException if student is unknown or availability is null
     */
    public void restore(int studentId, StudentAvailability availability) {
    	requireStudent(studentId);
    	if (availability == null) throw new IllegalArgumentException("Availability must not be null");
    	byStudent.put(studentId, availability);
    }
}