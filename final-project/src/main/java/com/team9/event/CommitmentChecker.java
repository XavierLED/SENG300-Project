package com.team9.event;
import java.util.List;
import com.team9.time.TimeInterval;


//checks if the user is already committed to another event during the time interval
public interface CommitmentChecker {

    List<Event> acceptedEventsDuring(int studentId, TimeInterval interval);

}
