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

}
