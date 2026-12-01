package com.team9.undo;

import java.util.function.Supplier;

import com.team9.app.AttendanceService;
import com.team9.time.AvailabilityManager;
import com.team9.time.StudentAvailability;
import com.team9.time.TimeInterval;

/**
 * Adds or removes available time for one student through AttendanceService, so removing time that an
 * ACCEPTED event needs is refused. Undo puts the old availability back. An edit that changed nothing
 * is reported by changed(), so the caller can keep it out of the history.
 * AvailabilityCommand
 */
public class AvailabilityCommand implements Command {
    /** Which edit this command performs */
    public enum Kind { ADD, REMOVE }

    private final Supplier<AttendanceService> attendance;
    private final Supplier<AvailabilityManager> availability;
    private final Kind kind;
    private final int studentId;
    private final TimeInterval interval;
    private StudentAvailability before;
    private boolean changed;

    /**
     * @param attendance gives the current attendance service (looked up each time, since loading replaces it)
     * @param availability gives the current availability manager
     * @param kind add or remove
     * @param studentId the student
     * @param interval the time to add or remove
     */
    public AvailabilityCommand(Supplier<AttendanceService> attendance, Supplier<AvailabilityManager> availability,
            Kind kind, int studentId, TimeInterval interval) {
        this.attendance = attendance;
        this.availability = availability;
        this.kind = kind;
        this.studentId = studentId;
        this.interval = interval;
    }

    /** Applies the edit. If it throws nothing has changed. */
    @Override
    public void execute() {
        StudentAvailability snapshot = availability.get().get(studentId);
        if (kind == Kind.ADD) attendance.get().addAvailability(studentId, interval);
        else attendance.get().removeAvailability(studentId, interval);
        changed = !snapshot.equals(availability.get().get(studentId));
        before = changed ? snapshot : null;
    }

    /** Puts back the availability from before the edit */
    @Override
    public void undo() {
        if (before == null) throw new IllegalStateException("Nothing to undo, no availability was changed");
        availability.get().restore(studentId, before);
    }

    /** @return true if the last execute() really changed the student's availability */
    public boolean changed() {
        return changed;
    }

    @Override
    public String describe() {
        return (kind == Kind.ADD ? "Add" : "Remove") + " availability for student " + studentId + ": " + interval;
    }
}
