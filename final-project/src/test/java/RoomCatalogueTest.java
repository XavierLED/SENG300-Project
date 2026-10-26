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
	@DisplayName("Name: the length limit applies after trimming, so 60 chars + padding is accepted")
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
	
	//------------------------------NFR-02: Failed Adds Change Nothing---------------------------------
	
	@Test
	@DisplayName("NFR-02: every kind of failed add leaves the catalogue unchanged")
	void failedAdds() {
		Room original = add(1, "Room A", 10);
		
		assertThrows(IllegalArgumentException.class, () -> add(2,"", 10));								//bad name
		assertThrows(IllegalArgumentException.class, () -> add(3,"Room C", 0));							//bad capacity
		assertThrows(IllegalArgumentException.class, () -> add(1,"Room D", 10));						//dupe id
		assertThrows(IllegalArgumentException.class, () -> add(4,"Room a", 10));						//dupe name
		assertThrows(IllegalArgumentException.class, () -> catalogue.addRoom(5, "Room E", 10, null));	//null features
		
		assertEquals(List.of(original), catalogue.getAll());
		assertTrue(catalogue.getRoom(2).isEmpty());
		assertTrue(catalogue.getRoom(5).isEmpty());
	}
	
	//------------------------------Lookup---------------------------------

	@Test
	@DisplayName("getRoom: finds an existing ID and returns empty for an unknown one")
	void getRoomByID() {
		Room room = add(7, "Room", 10);
		assertEquals(room, catalogue.getRoom(7).orElseThrow());
		assertTrue(catalogue.getRoom(8).isEmpty());
	}
	
	@Test
	@DisplayName("getByName: ignores case and surrounding whitespaces")
	void getRoomByName() {
		Room room = add(1, "Room", 10);
		assertEquals(room, catalogue.getByName("room").orElseThrow());
		assertEquals(room, catalogue.getByName("    ROOM    ").orElseThrow());
	}
	
	@Test
	@DisplayName("getByName: unknown name and null both return empty")
	void getRoomByNameNull() {
		add(1, "Room", 10);
		assertTrue(catalogue.getByName("Nope").isEmpty());
		assertTrue(catalogue.getByName(null).isEmpty());
	}
	
	@Test
	@DisplayName("getAll: empty catalogue returns an empty list")
	void getAllEmpty() {
		assertTrue(catalogue.getAll().isEmpty());
	}
	
	@Test
	@DisplayName("getAll: ordered by ID ascending regardless of insert order")
	void getAllOrdered() {
		add(5, "E", 10);
		add(1, "A", 4);
		add(3, "C", 5);
		List<Integer> ids = catalogue.getAll().stream().map(Room::getID).toList();
		assertEquals(List.of(1, 3, 5), ids);
	}
	
	@Test
	@DisplayName("getAll: returned list cannot be used to modify the catalogue")
	void getAllUnmodifiable() {
		Room room = add(1, "Room", 10);
		List<Room> all = catalogue.getAll();
		assertThrows(UnsupportedOperationException.class, () -> all.add(room));
		assertThrows(UnsupportedOperationException.class, all::clear);
	}
	
	//------------------------------Filtering---------------------------------
	
	//Builds a small catalogue used by the filter test cases
	private void addFilterRooms() {
		catalogue.addRoom(1, "Tiny", 2, Set.of());
		catalogue.addRoom(2, "Small Board", 5, EnumSet.of(RoomFeature.WHITEBOARD));
		catalogue.addRoom(3, "Medium Full", 6, EnumSet.allOf(RoomFeature.class));
		catalogue.addRoom(4, "Large Projector", 50, EnumSet.of(RoomFeature.PROJECTOR));
	}
	
	private List<Integer> filterIds(int minCapacity, Set<RoomFeature> required) {
		return catalogue.filter(minCapacity, required).stream().map(Room::getID).toList();
	}
	
	@Test
	@DisplayName("Filter: capacity equal to the min is included")
	void filterCapacityIncluded() {
		addFilterRooms();
		assertEquals(List.of(3,4), filterIds(6, Set.of()));
	}
	
	@Test
	@DisplayName("Filter: capacity one below the min is excluded")
	void filterCapacityJustBelowExcluded() {
		addFilterRooms();
		assertEquals(List.of(4), filterIds(7, Set.of()));
	}
	
	@Test
	@DisplayName("Filter: no requirements and min of 1 returns every room")
	void filterNoRequirements() {
		addFilterRooms();
		assertEquals(List.of(1,2,3,4), filterIds(1, Set.of()));
	}
	
	@Test
	@DisplayName("Filter: a single required feature")
	void filterSingleFeature() {
		addFilterRooms();
		assertEquals(List.of(2,3), filterIds(1, EnumSet.of(RoomFeature.WHITEBOARD)));
	}
	
	@Test
	@DisplayName("Filter: multiple required features")
	void filterMultipleFeatures() {
		addFilterRooms();
		assertEquals(List.of(3), filterIds(1, EnumSet.of(RoomFeature.WHITEBOARD, RoomFeature.PROJECTOR)));
	}
	
	@Test
	@DisplayName("Filter: capacity and features combine")
	void filterCapAndFeatures() {
		addFilterRooms();
		assertEquals(List.of(3), filterIds(6, EnumSet.of(RoomFeature.WHITEBOARD)));
		//Small Board has the whiteboard but only 5 seats so only Medium Full works
	}
	
	@Test
	@DisplayName("Filter: no match returns an empty list, not null or exception")
	void filterNoMatchReturnsEmpty() {
		addFilterRooms();
		assertTrue(catalogue.filter(100, Set.of()).isEmpty());
		//Only Medium Full is accessible, so asking for 7+ seats leaves nothing else
		assertTrue(catalogue.filter(7, EnumSet.of(RoomFeature.ACCESSIBLE)).isEmpty());
	}
	
	@Test
	@DisplayName("Filter: null required features is rejected")
	void filterNullFeaturesRejected() {
		assertThrows(IllegalArgumentException.class, () -> catalogue.filter(1, null));
	}
	
	@Test
	@DisplayName("Filter: results are ordered by ID and repeated calls give the same order")
	void filterOrderIsConsistent() {
		addFilterRooms();
		List<Integer> first = filterIds(1, Set.of());
		List<Integer> second = filterIds(1, Set.of());
		assertEquals(first, second);
		assertEquals(first.stream().sorted().toList(), first);
	}
	
	@Test
	@DisplayName("Filter: Does not change the catalogue")
	void filterDoesNotMutate() {
		addFilterRooms();
		catalogue.filter(50, EnumSet.of(RoomFeature.PROJECTOR));
		assertEquals(4, catalogue.getAll().size());
		assertFalse(catalogue.getAll().isEmpty());
	}

}
