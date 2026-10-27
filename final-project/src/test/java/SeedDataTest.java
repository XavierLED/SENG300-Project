import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
 
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
 
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.team9.app.CampusPlanApp;
import com.team9.event.EventStatus;
import com.team9.room.Room;
import com.team9.storage.InMemoryDataStore;
import com.team9.storage.JsonFileDataStore;
import com.team9.student.Student;
import com.team9.student.StudentManager;
import com.team9.time.TimeInterval;

/**
 * Checks files in sample-data really load and meet requirements
 */
public class SeedDataTest {
	private static final Path FOLDER = Path.of("sample-data");
	
	@BeforeEach
	void resetBefore () {
		resetStudents();
	}
	
	@AfterEach
	void resetAfter() {
		resetStudents();
	}
	
	private static void resetStudents() {
		StudentManager.getManager().reset();
	}
	
	private static CampusPlanApp loaded(String fileName) throws Exception {
		CampusPlanApp app = new CampusPlanApp(new InMemoryDataStore());
		app.loadSeed(new JsonFileDataStore(FOLDER.resolve(fileName)));
		return app;
	}

	@Test
	void mainSeedsMeetsTheMinimum() throws Exception {
		CampusPlanApp app = loaded("seed-data.json");
		
		assertTrue(app.students().getAll().size() >= 12);
		assertTrue(app.rooms().getAll().size() >= 6);
		assertTrue(app.events().getAll().size() >= 3);
		
		//Varied capacities and features
		long capacities = app.rooms().getAll().stream().map(Room::getCapacity).distinct().count();
		assertTrue(capacities >= 5);
		assertTrue(app.rooms().getAll().stream().anyMatch(room -> room.getFeatures().isEmpty()));
		assertTrue(app.rooms().getAll().stream().anyMatch(room -> room.getFeatures().size() == 3));
		
		//Avialabilites spread over 7 days
		Set<LocalDate> days = new HashSet<>();
		for (Student student : app.students().getAll())
			for (TimeInterval interval: app.availability().get(student.getID()).intervals())
				days.add(interval.date());
		assertEquals(7, days.size());
	}
	
	@Test
	void mainSeedHasDraftAndScheduledEvents() throws Exception {
		CampusPlanApp app = loaded("seed-data.json");
		assertTrue(app.events().getAll().stream().anyMatch(event -> event.getStatus() == EventStatus.DRAFT));
		assertTrue(app.events().getAll().stream().anyMatch(event -> event.getStatus() == EventStatus.SCHEDULED));
	}
	
	@Test
	void scenarioDatasetsLoad() throws Exception {
		for (String file : new String[] {"seed-suggestion.json", "seed-no-suggestion.json"}) {
			resetStudents();
			CampusPlanApp app = loaded(file);
			assertEquals(6, app.students().getAll().size(), file);
			assertEquals(3, app.rooms().getAll().size(), file);
			assertEquals(1, app.events().getAll().size(), file);
		}
	}
	
	@Test
	void seedSurvivesSaveRestart(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("data.json");
		CampusPlanApp app = new CampusPlanApp(new JsonFileDataStore(file));
		
		app.loadSeed(new JsonFileDataStore(FOLDER.resolve("seed-data.json")));
		app.save();
		
		resetStudents();
		CampusPlanApp reloaded = new CampusPlanApp(new JsonFileDataStore(file));
		assertTrue(reloaded.load());
		
		assertEquals(12, reloaded.students().getAll().size());
		assertEquals(6, reloaded.rooms().getAll().size());
		assertEquals(3, reloaded.events().getAll().size());

	}
}
