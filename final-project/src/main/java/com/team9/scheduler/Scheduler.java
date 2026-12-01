package com.team9.scheduler;
/**
 * The scheduler class algorithm, implemented as a singleton
 * Scheduler
 */

import java.util.ArrayList;
import java.util.List;

import com.team9.event.Event;
import com.team9.event.EventManager;
import com.team9.room.RoomCatalogue;
import com.team9.time.AvailabilityManager;

public class Scheduler {
    private static Scheduler scheduler = new Scheduler();
    private Scheduler(){};
    public static Scheduler getScheduler(){
        return Scheduler.scheduler;
    }
    public List<SchedulingCandidate> findCandidates(Event event, EventManager eventManager, RoomCatalogue catalogue, AvailabilityManager availabilityManager){
        List<SchedulingCandidate> foundCandidates = new ArrayList<>();
        return foundCandidates;
    }
}
