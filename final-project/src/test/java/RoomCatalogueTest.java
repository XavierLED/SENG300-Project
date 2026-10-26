import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
 
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
 
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.team9.room.*;

/**
 * Unit tests for RoomCatalogue
 * Covers validation bounds, uniqueness, immutability, lookup, filtering, ordering
 */
public class RoomCatalogueTest {
	private RoomCatalogue catalogue;
	
	//A new catalogue for every test, no shared states since it isn't a singleton
	@BeforeEach
	void SetUp() {
		catalogue = new RoomCatalogue();
	}
	
	//Shortcut for adding a room with empty features
	private Room add(int id, String name, int capacity) {
		return catalogue.addRoom(id, name, capacity, Set.of());
	}
	
	//------------------------------name validation---------------------------------
	
	@Test
	@DisplayName("Name: empty string is rejected")
	void nameEmptyRejected() {
		assertThrows(IllegalArgumentException.class, () -> add(1, "", 10));
	}
	
	@Test
	@DisplayName("Name: whitespace-only string is rejected (empty after trimming)")
	void nameWhitespaceOnlyRejected() {
		assertThrows(IllegalArgumentException.class, () -> add(1, "    ", 10));
	}
	
	@Test
	@DisplayName("Name: null is rejected")
	void nameNullRejected() {
		assertThrows(IllegalArgumentException.class, () -> add(1, null, 10));
	}
	
	@Test
	@DisplayName("Name: 1 character is the lower boundary and is accepted")
	void nameOneCharAccepted() {
		assertEquals("A", add(1, "A", 10).getName());
	}
	
	@Test
	@DisplayName("Name: 60 characters is the upper boundary and is accepted")
	void nameSixtyCharsAccepted() {
		assertEquals(60, add(1, "A".repeat(60), 10).getName().length());
	}
	
	@Test
	@DisplayName("Name: 61 characters rejected")
	void nameSixtyOneCharsRejected() {
		assertThrows(IllegalArgumentException.class, () -> add(1, "a".repeat(61), 10));
	}
	
	@Test
	@DisplayName("Name: the length lim applies after trimming, so 60 chars + padding is accepted")
	void nameLengthMeasuredAfterTrim() {
		Room room = add(1, "   " + "a".repeat(60) + "      ", 10);
		assertEquals("a".repeat(60), room.getName());
	}
	
	@Test
	@DisplayName("Name: stored trimmed")
	void nameStoredTrimmed() {
		assertEquals("Lab", add(1, "  Lab  ", 10).getName());
	}
	
	//------------------------------capacity validation---------------------------------

	@Test
	@DisplayName("Capacity: 0 is rejected")
	void capacityZeroRejected() {
		assertThrows(IllegalArgumentException.class, () -> add(1, "Room", 0));
	}
	
	@Test
	@DisplayName("Capacity: negative is rejected")
	void capacityNegativeRejected() {
		assertThrows(IllegalArgumentException.class, () -> add(1, "Room", -5));
	}
	
	@Test
	@DisplayName("Capacity: 1 is lower boundary and is accepted")
	void capacityOneAccepted() {
		assertEquals(1, add(1, "Room", 1).getCapacity());
	}
	
	@Test
	@DisplayName("Capacity: 100 is upper boundary and is accepted")
	void capacityHundredAccepted() {
		assertEquals(100, add(1, "Room", 100).getCapacity());
	}
	
	@Test
	@DisplayName("Capacity: 101 is rejected")
	void capacityHundredOneAccepted() {
		assertThrows(IllegalArgumentException.class, () -> add(1, "Room", 101));
	}
	
	//------------------------------features validation---------------------------------
	
	@Test
	@DisplayName("Features: null set is rejected")
	void featuresNullRejected() {
		assertThrows(IllegalArgumentException.class, () -> catalogue.addRoom(1, "Room", 10, null));
	}
	
	@Test
	@DisplayName("Features: empty set is valid (a room with no features)")
	void featuresEmptyAccepted() {
		Room room = add(1, "Room", 10);
		assertTrue(room.getFeatures().isEmpty());
	}
	
	@Test
	@DisplayName("Features: all three features can be held")
	void featuresAllThreeAccepted() {
		Room room = catalogue.addRoom(1, "Room", 10, EnumSet.allOf(RoomFeature.class));
		assertEquals(3, room.getFeatures().size());
	}
	
	@Test
	@DisplayName("Features: changing the features set afterwards does not change the room")
	void featuresDefensiveCopy() {
		Set<RoomFeature> mutable = EnumSet.of(RoomFeature.WHITEBOARD);
		Room room = catalogue.addRoom(1, "Room", 10, mutable);
		mutable.add(RoomFeature.PROJECTOR);
		assertEquals(Set.of(RoomFeature.WHITEBOARD), room.getFeatures());
	}
	
	@Test
	@DisplayName("Features: the set returned by a room cannot be modified")
	void featuresReturnedSetUnmodifiable() {
		Room withFeatures = catalogue.addRoom(1, "Room", 10, EnumSet.of(RoomFeature.WHITEBOARD));
		Room withoutFeatures = add(2, "Room2", 10);
		assertThrows(UnsupportedOperationException.class, () -> withFeatures.getFeatures().add(RoomFeature.PROJECTOR));
		assertThrows(UnsupportedOperationException.class, () -> withoutFeatures.getFeatures().add(RoomFeature.PROJECTOR));
	}
	
	//------------------------------uniqueness validation---------------------------------
	
	@Test
	@DisplayName("Uniqueness: Duplicate ID is rejected")
	void duplicateRejected() {
		add(1, "Room", 10);
		assertThrows(IllegalArgumentException.class, () -> add(1, "Room2", 10));
	}
	
	@Test
	@DisplayName("Uniqueness: Duplicate name is rejected when it differs only by case")
	void duplicateNameCaseRejected() {
		add(1, "Room", 10);
		assertThrows(IllegalArgumentException.class, () -> add(2, "RoOM", 10));
	}
	
	@Test
	@DisplayName("Uniqueness: Duplicate name is rejected when it differs only by padded whitespace")
	void duplicateNamePaddingRejected() {
		add(1, "Room", 10);
		assertThrows(IllegalArgumentException.class, () -> add(2, "   Room   ", 10));
	}

}
