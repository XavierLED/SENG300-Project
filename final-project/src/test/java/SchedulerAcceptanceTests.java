import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.team9.event.EventManager;
import com.team9.room.RoomCatalogue;
import com.team9.scheduler.Scheduler;
import com.team9.student.StudentManager;
import com.team9.time.AvailabilityManager;

public class SchedulerAcceptanceTests {
    private EventManager manager;
    private RoomCatalogue catalogue;
    private AvailabilityManager availabilityManager;
    private StudentManager studentManager = StudentManager.getManager();
    private Scheduler scheduler;

    @BeforeEach
    void setup() {
        manager = new EventManager(id -> id >= 1 && id <= 25);
        catalogue = new RoomCatalogue();
        availabilityManager = new AvailabilityManager((id) -> studentManager.getStudent(id) != null);
        studentManager.reset();
        scheduler = new Scheduler(manager, catalogue, availabilityManager);
    }

    @Test
    void sixInviteesFiveEligible() {
       
    }

    @Test
    void fiveEligibleMinimumSix() {
       
    }

    @Test
    void roomCapacityFiveEventInvitesSix() {
       
    }

    @Test
    void adjacentReservationsAllowedButOverlapRejected() {
        
    }

    @Test
    void studentAcceptedOverlappingEvent() {
       
    }

    @Test
    void deterministicTieBreak() {
       
    }
}
