package com.team9;
 
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
 
import com.team9.app.CampusPlanApp;
import com.team9.event.Event;
import com.team9.event.EventDraft;
import com.team9.event.EventStatus;
import com.team9.event.ReplanRecord;
import com.team9.event.Response;
import com.team9.closure.RoomClosure;
import com.team9.room.Room;
import com.team9.room.RoomFeature;
import com.team9.scheduling.ReplacementPreview;
import com.team9.scheduling.Suggestion;
import com.team9.scheduling.SuggestionResult;
import com.team9.storage.JsonFileDataStore;
import com.team9.storage.StorageException;
import com.team9.student.Student;
import com.team9.time.TimeInterval;
import com.team9.ui.ConsoleUtil;
import com.team9.ui.EventSearchMenu;
import com.team9.ui.RoomSearchMenu;
import com.team9.ui.StudentSearchMenu;

/**
 * Singleton class that runs and manages the menu
 * ONLY HANDLES INPUT OUTPUT, every rule and change goes through CampusPlanApp
 * CampusPlanUI
 */
public class CampusPlanUI {
    private static boolean initialized = false;
    private final CampusPlanApp app;
    private final Path seedFolder;

    /**
     * The constructor for the campus plan UI
     * 
     * @param app, the application which owns the managers and storage
     * @param seedFolder, the folder directory holding sample-data files
     * @throws IllegalStateException if UI has been created already
     * @throws IllegalArgumentException if an arg is null
     * 
     */
    CampusPlanUI(CampusPlanApp app, Path seedFolder) {
        // If we have alreayd initialized the UI, throw an error
        if (initialized)
            throw new IllegalStateException("Cannot initialize multiple CampusUI classes.");
        if (app == null || seedFolder == null)
        	throw new IllegalArgumentException("The app and seed folder are required");
        
        initialized = true;
        this.app = app;
        this.seedFolder = seedFolder;
    }

    private record MenuChoice(String name, Runnable function) {
    };
    
    private record SeedOption(String name, String fileName) {
    };

    /**
     * Runs the UI loop.
     */
    public void run() {
        // The menu choices and where they go.
        MenuChoice[] menuChoices = {
        		new MenuChoice("Manage Students", this::studentMenu),
                new MenuChoice("Manage Rooms", this::roomsMenu),
                new MenuChoice("Manage Events", this::eventMenu),
                new MenuChoice("Manage Availability", this::availabilityMenu),
                new MenuChoice("Undo last change", this::undoLast),
                new MenuChoice("Redo last undone change", this::redoLast),
                new MenuChoice("Save / Load Data", this::dataMenu),
        };
        String[] names = Arrays.stream(menuChoices).map(MenuChoice::name).toArray(String[]::new);
        for (;;) {
        	//Gets user choice
        	int userChoice = ConsoleUtil.readChoice("Please select a choice: ", "Invalid choice, try again.", names);
        	if (userChoice == -1) break;
        	menuChoices[userChoice].function().run();
        }
        //Give user a chance to save their work
        if (ConsoleUtil.getConfirmation("Save changes before exiting? (yes/no): ")) 
        	save();
        System.out.println("Thank you for using CampusPlan!");
    }

    //--------------------------------------------STUDENTS MENU--------------------------------------------------
    /**
     * The student menu for editing/creating/searching students
     */
    private void studentMenu() {
        for (;;) {
            System.out.println("Welcome to the student menu.");
            String[] choices = {
                    "View Students",
                    "Edit Students",
                    "Create Student",
            };
            // Gets the user choice for the initial menu
            int userChoice = ConsoleUtil.readChoice("Please select a choice: ", "Invalid choice. Please try again.",
                    choices);
            // If the choice is -1 return.
            if (userChoice == -1)
                break;
            switch (userChoice) {
                case 0:
                    chooseStudent("Search available students: ");
                    break;
                case 1: {
                    Student student = chooseStudent("Search available students: ");
                    if (student == null)
                        break;
                    int choice = ConsoleUtil.readChoice("Please select a choice: ", "Invalid choice. Please try again.",
                            new String[] {
                                    "Edit Name",
                                    "Edit Email"
                            });
                    try {
                        switch (choice) {
                            case 0:
                                app.students().editName(student, ConsoleUtil.readString("Please enter a name: ", "Invalid name provided", null, true));
                                ConsoleUtil.waitForInput("Updated: " + student);
                                break;
                            case 1:
                                app.students().editEmail(student, ConsoleUtil.readString("Please enter an email: ", "Invalid email provided", null, true));
                                ConsoleUtil.waitForInput("Updated: " + student);
                                break;
                            default:
                                break;
                        }
                    } catch (RuntimeException e) {
                        ConsoleUtil.waitForInput(e.getMessage());
                    }
                    break;
                }
                case 2: {
                    String name = ConsoleUtil.readString("Please enter the student name: ", "Invalid name provided.", null, false);
                    String email = ConsoleUtil.readString("Please enter the student email", "Invalid email provided.", null, false);
                    try {
                        Student created = app.students().createStudent(name, email);
                        ConsoleUtil.waitForInput("Successfully created new student: " + created);
                    } catch (RuntimeException e) {
                        ConsoleUtil.waitForInput(e.getMessage());
                    }
                    break;
                }
                default:
                    break;
            }
        }
    }
    
    /*
     * Lets user search and pick a student, cleans up the code a bit to have this separated
     * @param prompt, the message shown above search box
     * @return the chosen student (or null if exited)
     */
    private Student chooseStudent(String prompt) {
    	return new StudentSearchMenu(app.students().getAll()).search(prompt, "Invalid student choice");
    }

    //--------------------------------------------ROOMS MENU--------------------------------------------------
    /**
     * The runnable function for the room menu
     * This has the following options to search by name + capacity
     * Also filters by required features.
     * Displays all the rooms
     * Has filtering option
     */
    private void roomsMenu() {
    	for (;;) {
    		System.out.println("Welcome to the room menu.");
    		int userChoice = ConsoleUtil.readChoice("Please select a choice: ", "Invalid choice, try again", new String[] {
    				"View all rooms",
    				"Filter rooms by capacity and features",
    				"Search rooms by name or capacity",
    				"View room closures",
    				"Close a room for a date and time",
    				"Remove a room closure",
    				"Show events that need replanning"
    			});
    		if (userChoice == -1) {
    			break;
    		}
    		
    		switch (userChoice) {
    			case 0:
    				showRooms(app.rooms().getAll());
    				break;
    			case 1:
    				int minCapacity = ConsoleUtil.readInt("Minimum capacity (1-100): ", "Please enter a whole number in that range", 1, 100);
    				Set<RoomFeature> required = chooseFeatures("Require");
    				showRooms(app.rooms().filter(minCapacity, required));
    				break;
    			case 2:
    				new RoomSearchMenu(app.rooms().getAll()).search("Search rooms: ", "Invalid room choice");
    				break;
    			case 3:
    				showClosures();
    				break;
    			case 4:
    				addClosure();
    				break;
    			case 5:
    				removeClosure();
    				break;
    			case 6:
    				showFlaggedEvents();
    				break;
    			default:
    				break;
    		}
    	}
    }

    /**
     * Shows every room's closures, with overlapping ones joined into one closed block (FR-09)
     */
    private void showClosures() {
    	if (app.closures().isEmpty()) {
    		ConsoleUtil.waitForInput("No rooms are closed.");
    		return;
    	}
    	StringBuilder text = new StringBuilder("Room closures:");
    	for (Room room : app.rooms().getAll()) {
    		List<RoomClosure> closures = app.closures().forRoom(room.getID());
    		if (closures.isEmpty())
    			continue;
    		text.append("\n").append(room.getName()).append(":");
    		closures.forEach(c -> text.append("\n  closed ").append(c.interval()));
    		text.append("\n  closed overall: ").append(app.closures().closedBlocks(room.getID()).stream()
    				.map(TimeInterval::toString).collect(Collectors.joining(", ")));
    	}
    	ConsoleUtil.waitForInput(text.toString());
    }

    /**
     * Closes a room for a date and time, then lists the events that now need replanning (FR-09)
     */
    private void addClosure() {
    	Room room = new RoomSearchMenu(app.rooms().getAll()).search("Search for the room to close: ", "Invalid room choice");
    	if (room == null)
    		return;
    	try {
    		app.addClosure(room.getID(), readInterval());
    		List<Event> flagged = app.flaggedEvents();
            ConsoleUtil.waitForInput("Closure added." + (flagged.isEmpty() ? " No events need replanning." : "\n" + describeFlagged(flagged) + "\nUse \"Show events that need replanning\" in this menu (or Manage Events > Replan) to move them."));
    	} catch (IllegalArgumentException e) {
    		// Duplicate closure or an invalid time
    		ConsoleUtil.waitForInput(e.getMessage());
    	}
    }

    /**
     * Removes one of the closures, picked from a list (FR-09)
     */
    private void removeClosure() {
    	List<RoomClosure> all = app.closures().getAll();
    	if (all.isEmpty()) {
    		ConsoleUtil.waitForInput("No rooms are closed.");
    		return;
    	}
    	String[] choices = all.stream()
    			.map(c -> app.rooms().getRoom(c.roomId()).map(Room::getName).orElse("room " + c.roomId()) + " closed " + c.interval())
    			.toArray(String[]::new);
    	int choice = ConsoleUtil.readChoice("Which closure do you want to remove?", "Invalid choice, try again", choices);
    	if (choice == -1)
    		return;
    	RoomClosure picked = all.get(choice);
    	try {
    		app.removeClosure(picked.roomId(), picked.interval());
    		List<Event> flagged = app.flaggedEvents();
    		ConsoleUtil.waitForInput("Closure removed." + (flagged.isEmpty() ? " No events need replanning." : "\n" + describeFlagged(flagged)));
    	} catch (IllegalArgumentException e) {
    		ConsoleUtil.waitForInput(e.getMessage());
    	}
    }

    /**
     * Shows every SCHEDULED event whose room is closed during it (FR-09)
     */
    private void showFlaggedEvents() {
        List<Event> flagged = app.flaggedEvents();
        if (flagged.isEmpty()) {
            ConsoleUtil.waitForInput("No events need replanning.");
            return;
        }
        System.out.println(describeFlagged(flagged));
        String[] choices = flagged.stream().map(e -> e.toString()).toArray(String[]::new);
        int choice = ConsoleUtil.readChoice("Choose an event to replan:", "Invalid choice, try again", choices);
        if (choice != -1)
            replanEvent(flagged.get(choice));
    }

    /**
     * @param flagged the events with the NEEDS_REPLAN flag
     * @return one line per event
     */
    private String describeFlagged(List<Event> flagged) {
    	StringBuilder text = new StringBuilder("Events that need replanning (NEEDS_REPLAN):");
    	for (Event event : flagged)
    		text.append("\n ").append(event.getScheduled().orElseThrow()).append(" | ").append(event)
    			.append(" | room ").append(event.getRoom().map(Room::getName).orElse("?"));
    	return text.toString();
    }
    
    /**
     * Shows a list of rooms, or says none match
     * @param rooms, the rooms to show
     */
    private void showRooms(List<Room> rooms) {
    	if (rooms.isEmpty()) {
    		ConsoleUtil.waitForInput("No rooms match.");
    		return;
    	}
    	ConsoleUtil.waitForInput(rooms.stream().map(Room::toString).collect(Collectors.joining("\n")));
    }
    
    /**
     * Asks yes/no for every room feature
     * @param s, the word used in question 
     * @return the features user agreed to
     */
    private Set<RoomFeature> chooseFeatures(String s) {
    	Set<RoomFeature> chosen = EnumSet.noneOf(RoomFeature.class);
    	
    	for (RoomFeature feature : RoomFeature.values()) {
    		if (ConsoleUtil.getConfirmation(s + " " + feature + "? (yes/no): "))
    			chosen.add(feature);
    	}
    	return chosen;
    }
    
    //--------------------------------------------EVENTS MENU--------------------------------------------------
    /**
     * Allows the ability to create, edit, and view draft events and planning
     * constraints
     * View available events as well.
     */
    private void eventMenu() {
    	for (;;) {
    		System.out.println("Welcome to the event menu.");
    		int userChoice = ConsoleUtil.readChoice("Please select a choice: ", "Invalid choice, try again", new String[] {
    				"View event details",
    				"List events by date",
    				"Create draft event",
    				"Edit draft event",
    				"Confirm a room and time",
    				"Cancel event",
    				"Export event roster (CSV)",
    				"Record attendance response",
    				"Suggest rooms and times (top 5)",
                    "Replan a scheduled event"
    			});
    		if (userChoice == -1)
    			break;
    		switch (userChoice) {
    			case 0:
    				Event event = chooseEvent();
    				if (event != null)
    					ConsoleUtil.waitForInput(describe(event));
    				break;
    			case 1:
    				listEvents();
    				break;
    			case 2:
    				createDraft();
    				break;
    			case 3:
    				editDraft();
    				break;
    			case 4:
    				confirmEvent();
    				break;
    			case 5:
    				cancelEvent();
    				break;
    			case 6:
    				exportRoster();
    				break;
    			case 7:
    				recordResponse();
    				break;
    			case 8:
    				suggestRoomsAndTimes();
    				break;
                case 9:
                    replanChosenEvent();
                    break;
    			default:
    				break;
    		}
    	}
    }

    /**
     * Lists events by date, optionally only one status and/or one date (FR-07)
     */
    private void listEvents() {
    	EventStatus[] statuses = EventStatus.values();
    	String[] choices = new String[statuses.length + 1];
    	choices[0] = "All statuses";
    	for (int i = 0; i < statuses.length; i++)
    		choices[i + 1] = statuses[i] + " only";

    	int choice = ConsoleUtil.readChoice("Which events do you want to list?", "Invalid choice, try again", choices);
    	if (choice == -1)
    		return;
    	EventStatus status = choice == 0 ? null : statuses[choice - 1];

    	LocalDate date = null;
    	if (ConsoleUtil.getConfirmation("Only show events on one date? (yes/no)"))
    		date = readDate("Date");

    	String filters = (status == null ? "" : " " + status + " only") + (date == null ? "" : " on " + date);
    	List<Event> listed = app.listEvents(status, date);
    	if (listed.isEmpty()) {
    		ConsoleUtil.waitForInput("No events found" + (filters.isEmpty() ? "" : " (" + filters.trim() + ")") + ".");
    		return;
    	}
    	StringBuilder text = new StringBuilder("Events by date" + (filters.isEmpty() ? "" : " (" + filters.trim() + ")") + ":");
    	for (Event event : listed) {
    		String when = event.getScheduled()
    				.map(slot -> slot.date() + " " + slot.start() + "-" + slot.end())
    				.orElse("window " + event.getPlan().windowStart() + " to " + event.getPlan().windowEnd());
    		text.append("\n ").append(when).append(" | ").append(event);
    		if (app.needsReplan(event.getID()))
    			text.append(" | NEEDS_REPLAN");
    	}
    	ConsoleUtil.waitForInput(text.toString());
    }

    /**
     * Exports the roster of one event to a CSV file (FR-07)
     */
    private void exportRoster() {
    	Event event = chooseEvent();
    	if (event == null)
    		return;

    	String defaultName = "roster-event-" + event.getID() + ".csv";
    	String fileName = ConsoleUtil.readString("File to save to (leave blank for " + defaultName + "): ", "Invalid file name.", null, true).trim();
    	if (fileName.isEmpty())
    		fileName = defaultName;

    	try {
    		Path file = Path.of(fileName);
    		if (Files.exists(file) && !ConsoleUtil.getConfirmation(file.toAbsolutePath() + " already exists. Replace it? (yes/no)")) {
    			ConsoleUtil.waitForInput("Export cancelled, nothing was written.");
    			return;
    		}
    		Path written = app.exportRoster(event.getID(), file);
    		ConsoleUtil.waitForInput("Roster exported to " + written);
    	} catch (InvalidPathException e) {
    		ConsoleUtil.waitForInput("That is not a valid file name: " + e.getMessage());
    	} catch (IllegalArgumentException | IOException e) {
    		ConsoleUtil.waitForInput("The roster was not exported: " + e.getMessage());
    	}
    }
    
    /**
     * Records one invitee's response to an event (FR-06). AttendanceService enforces the rules (invitees only,
     * ACCEPTED only on a scheduled event, available for the whole time, no clash), and a refusal changes nothing.
     */
    private void recordResponse() {
    	Event event = chooseEvent();
    	if (event == null)
    		return;
    	ConsoleUtil.waitForInput(describe(event));
    	Student student = chooseStudent("Search for the invitee who is responding: ");
    	if (student == null)
    		return;
    	int choice = ConsoleUtil.readChoice("Response from " + student.getName() + ":", "Invalid choice, try again",
    			new String[] { "Accept", "Decline", "Back to pending" });
    	if (choice == -1)
    		return;
    	Response response = switch (choice) {
    		case 0 -> Response.ACCEPTED;
    		case 1 -> Response.DECLINED;
    		default -> Response.PENDING;
    	};
    	try {
    		boolean changed = app.recordResponse(event.getID(), student.getID(), response);
    		ConsoleUtil.waitForInput(changed
    				? "Recorded: " + student.getName() + " - " + response
    				: student.getName() + " already had that response, nothing changed.");
    	} catch (IllegalArgumentException e) {
    		ConsoleUtil.waitForInput("Response not recorded: " + e.getMessage());
    	}
    }
    
    /**
     * Lets user search for an event and pick
     * @return event or null if exited
     */
    private Event chooseEvent() {
    	return new EventSearchMenu(app.events().getAll()).search("Search events by title or ID: ", "Invalid event choice");
    }
    
    /**
     * Creates a new draft event from user input
     */
    private void createDraft() {
    	EventDraft plan = readPlan();
    	if (plan == null)
    		return;
    	try {
    		Event event = app.createDraft(plan);
    		ConsoleUtil.waitForInput("Created draft event: \n" + event);
    	} catch (IllegalArgumentException e) {
    		ConsoleUtil.waitForInput(e.getMessage());
    	}
    }
    
    /**
     * Replaces the plan of existing draft with newly entered values
     */
    private void editDraft() {
    	Event event = chooseEvent();
    	if (event == null)
    		return;
    	if (event.getStatus() != EventStatus.DRAFT) {
    		ConsoleUtil.waitForInput("Only DRAFT events can be edited, but this event is " + event.getStatus());
    		return;
    	}
    	
    	System.out.println("Enter the new details. Responses will be reset to PENDING.");
    	EventDraft plan = readPlan();
    	
    	if (plan == null)
    		return;
    	try {
    		app.editDraft(event.getID(), plan);
    		ConsoleUtil.waitForInput("Updated draft event:\n" + event);
    	} catch (IllegalArgumentException e) {
    		ConsoleUtil.waitForInput(e.getMessage());
    	}
    }
    
    /**
     * Confirms a room and time for a draft event. All rules are checked by the app, not here.
     * When FR-04 suggestions exist, the room/date/time questions can be replaced by picking a suggestion.
     */
    private void confirmEvent() {
    	Event event = chooseEvent();
    	if (event == null)
    		return;
    	if (event.getStatus() != EventStatus.DRAFT) {
    		ConsoleUtil.waitForInput("Only DRAFT events can be confirmed, but this event is " + event.getStatus());
    		return;
    	}
    	System.out.println(describe(event));
    	Room room = new RoomSearchMenu(app.rooms().getAll()).search("Search for the room: ", "Invalid room choice");
    	if (room == null)
    		return;
    	LocalDate date = readDate("Date");
    	LocalTime start = readTime("Start time");
    	TimeInterval slot;
    	try {
    		slot = new TimeInterval(date, start, start.plusMinutes(event.getPlan().durationMinutes()));
    	} catch (IllegalArgumentException e) {
    		ConsoleUtil.waitForInput("That time is not valid: " + e.getMessage() + "\nNothing was changed.");
    		return;
    	}
    	try {
    		app.confirmEvent(event.getID(), room.getID(), slot);
    		ConsoleUtil.waitForInput("Event scheduled:\n" + describe(event));
    	} catch (IllegalArgumentException | IllegalStateException e) {
    		ConsoleUtil.waitForInput("The event was not scheduled: " + e.getMessage() + "\nNothing was changed.");
    	}
    }

    // Cancels an event after asking the user to confirm
    private void cancelEvent() {
    	Event event = chooseEvent();
    	if (event == null)
    		return;
    	if (event.getStatus() == EventStatus.CANCELLED) {
    		ConsoleUtil.waitForInput("This event is already cancelled.");
    		return;
    	}
    	System.out.println(describe(event));
    	if (!ConsoleUtil.getConfirmation("Are you sure you want to cancel this event? It cannot be scheduled again. (yes/no): ")) {
    		ConsoleUtil.waitForInput("The event was not cancelled. Nothing was changed.");
    		return;
    	}
    	try {
    		app.cancelEvent(event.getID());
    		ConsoleUtil.waitForInput("Event cancelled. Its room and the invitees' time are free again.");
    	} catch (IllegalArgumentException | IllegalStateException e) {
    		ConsoleUtil.waitForInput("The event was not cancelled: " + e.getMessage());
    	}
    }

    /**
     * Reads every planning field for user, doesn't do any validation itself
     * @return the plan, or null if user exited/values get rejected
     */
    private EventDraft readPlan() {
    	String title = ConsoleUtil.readString("Event title: ", "Invalid title.", null, true);
    	List<Integer> invitees = chooseInvitees();
    	
    	if (invitees == null)
    		return null;
    	
    	LocalDate windowStart = readDate("First possible date");
    	LocalDate windowEnd = readDate("Last possible date");
    	int duration = ConsoleUtil.readInt("Duration in minutes, 30-180: ", "Please enter whole number in range (Steps of 30 only).", 30, 180);
    	Set<RoomFeature> features = chooseFeatures("Room must have");
    	int minAttendance = ConsoleUtil.readInt("Minimum atendance (2 to " + invitees.size() + "): ", "Please enter a whole number in that range.", 2, invitees.size());
    	
    	try {
    		return new EventDraft(title, invitees, windowStart, windowEnd, duration, features, minAttendance);
    	} catch (IllegalArgumentException e) {
    		ConsoleUtil.waitForInput("That event was not created: " + e.getMessage());
    		return null;
    	}
    }
    
    /**
     * Lets user pick 2-20 distinct invitees
     * @return the invitee IDs, or null if exited with < 2
     */
    private List<Integer> chooseInvitees() {
    	List<Integer> chosen = new ArrayList<>();
    	for(;;) {
    		Student student = chooseStudent("Search for invitee number " + (chosen.size() + 1) + ": ");
    		if (student == null) {
    			//User left search
    			if (chosen.size() >= 2)
    				return chosen;
    			ConsoleUtil.waitForInput("An event needs at least 2 invitees, so nothing was created.");
    			return null;
    		}
    		
    		if (chosen.contains(student.getID())) {
    			ConsoleUtil.waitForInput(student.getName() + " is already invited!");
    			continue;
    		}
    		
    		chosen.add(student.getID());
    		System.out.println("Invited so far: " + chosen.stream()
    					.map(id -> app.students().getStudent(id.intValue()).getName())
    					.collect(Collectors.joining(", ")));
    		//Project maximum
    		if (chosen.size() == 20)
    			return chosen;
    		if (chosen.size() >= 2 && !ConsoleUtil.getConfirmation("Add another invitee? (yes/no): "))
    			return chosen;
    	}
    }
    
    /**
     * Builds a human-readable description of an event, with invitee responses shown separately from availability
     * @param event, the event to display
     * @return the description
     */
    private String describe(Event event) {
    	EventDraft plan = event.getPlan();
    	StringBuilder text = new StringBuilder();
    	text.append(event).append('\n');
    	
    	text.append("Window: ").append(plan.windowStart()).append(" to ").append(plan.windowEnd()).append('\n');
    	text.append("Duration: ").append(plan.durationMinutes()).append(" minutes\n");
    	text.append("Required Features: ").append(plan.requiredFeatures().isEmpty() ? "none" : plan.requiredFeatures()).append('\n');
    	text.append("Minimum attendance: ").append(plan.minAttendance()).append('\n');
    	
    	event.getRoom().ifPresent(room -> text.append("Room: ").append(room.getName()).append('\n'));
    	event.getScheduled().ifPresent(slot -> text.append("Scheduled: ").append(slot).append('\n'));
    	if (app.needsReplan(event.getID()))
    		text.append("NEEDS_REPLAN: the room is closed during this event. Reschedule or cancel it.\n");
        if (!event.getHistory().isEmpty()) {
            text.append("Rescheduling history (read only):\n");
            int number = 1;
            for (ReplanRecord record : event.getHistory()) {
                text.append("  ").append(number++).append(". ").append(record.oldRoom().getName()).append(" on ").append(record.oldSlot())
                        .append(" -> ").append(record.newRoom().getName()).append(" on ").append(record.newSlot())
                        .append(record.timeChanged() ? " (responses reset)" : " (responses kept)").append('\n');
                text.append("     Responses before: ").append(record.oldResponses().entrySet().stream()
                        .map(r -> nameOf(r.getKey()) + " " + r.getValue()).collect(Collectors.joining(", "))).append('\n');
            }
        }
    	// Responses and eligibility are reported separately (FR-06)
    	text.append("Invitees:\n");
    	text.append(app.attendance().summarize(event.getID()).describe(id -> {
    		Student student = app.students().getStudent(id);
    		return student == null ? "student " + id : student.getName();
    	}));
    	
    	return text.toString();
    }
    /**
     * Finds the best rooms and times for a draft event (FR-04), explains each one, and lets the user confirm one.
     * When nothing qualifies, shows the counts that explain why. All rules are in the app, not here.
     */
    private void suggestRoomsAndTimes() {
    	Event event = chooseEvent();
    	if (event == null)
    		return;
    	if (event.getStatus() != EventStatus.DRAFT) {
    		ConsoleUtil.waitForInput("Only DRAFT events can be planned, but this event is " + event.getStatus());
    		return;
    	}

    	SuggestionResult result;
    	try {
    		result = app.suggest(event.getID());
    	} catch (IllegalArgumentException | IllegalStateException e) {
    		ConsoleUtil.waitForInput("No suggestions could be made: " + e.getMessage());
    		return;
    	}
    	if (result.isEmpty()) {
    		ConsoleUtil.waitForInput(result.report().describe());
    		return;
    	}

    	IntFunction<String> nameOf = id -> {
    		Student student = app.students().getStudent(id);
    		return student == null ? "student " + id : student.getName();
    	};
    	List<Suggestion> suggestions = result.suggestions();
    	System.out.println("Best " + suggestions.size() + " of " + result.validCount() + " valid options for \""
    			+ event.getPlan().title() + "\" (needs at least " + event.getPlan().minAttendance() + " attendees):");
    	String[] choices = new String[suggestions.size()];
    	for (int i = 0; i < suggestions.size(); i++) {
    		Suggestion suggestion = suggestions.get(i);
    		System.out.print((i + 1) + ". " + suggestion.describe(nameOf));
    		choices[i] = suggestion.room().getName() + ", " + suggestion.slot() + " (" + suggestion.eligible().size() + " can attend)";
    	}

    	int choice = ConsoleUtil.readChoice("Choose an option to schedule it:", "Invalid choice, try again", choices);
    	if (choice == -1)
    		return;
    	Suggestion picked = suggestions.get(choice);
    	if (!ConsoleUtil.getConfirmation("Schedule \"" + event.getPlan().title() + "\" in " + picked.room().getName() + " at " + picked.slot() + "? (yes/no): ")) {
    		ConsoleUtil.waitForInput("Nothing was scheduled.");
    		return;
    	}
    	try {
    		// The app checks every rule again, so an out-of-date suggestion is refused and nothing changes
    		app.confirmEvent(event.getID(), picked.room().getID(), picked.slot());
    		ConsoleUtil.waitForInput("Event scheduled:\n" + describe(event));
    	} catch (IllegalArgumentException | IllegalStateException e) {
    		ConsoleUtil.waitForInput("The event was not scheduled: " + e.getMessage() + "\nNothing was changed.");
    	}
    }
    private void replanChosenEvent() {
        Event event = chooseEvent();
        if (event != null)
            replanEvent(event);
    }

    private void replanEvent(Event event) {
        if (event.getStatus() != EventStatus.SCHEDULED) {
            ConsoleUtil.waitForInput("Only SCHEDULED events can be replanned, but this event is " + event.getStatus());
            return;
        }
        System.out.println(describe(event));

        SuggestionResult result;
        try {
            result = app.replacementOptions(event.getID());
        } catch (IllegalArgumentException | IllegalStateException e) {
            ConsoleUtil.waitForInput("No replacement options could be made: " + e.getMessage());
            return;
        }
        if (result.isEmpty()) {
            offerKeepOrCancel(event, result);
            return;
        }

        List<Suggestion> options = result.suggestions();
        System.out.println("Best " + options.size() + " of " + result.validCount() + " replacement options for \""
                + event.getPlan().title() + "\" (needs at least " + event.getPlan().minAttendance() + " attendees):");
        String[] choices = new String[options.size()];
        for (int i = 0; i < options.size(); i++) {
            Suggestion option = options.get(i);
            System.out.print((i + 1) + ". " + option.describe(this::nameOf));
            choices[i] = option.room().getName() + ", " + option.slot() + " (" + option.eligible().size() + " can attend)";
        }
        int choice = ConsoleUtil.readChoice("Choose an option to preview:", "Invalid choice, try again", choices);
        if (choice == -1) {
            ConsoleUtil.waitForInput("Nothing was changed.");
            return;
        }
        Suggestion picked = options.get(choice);

        ReplacementPreview preview;
        try {
            preview = app.previewReplacement(event.getID(), picked.room().getID(), picked.slot());
        } catch (IllegalArgumentException | IllegalStateException e) {
            ConsoleUtil.waitForInput("That option can no longer be used: " + e.getMessage() + "\nNothing was changed.");
            return;
        }
        System.out.println("Preview of the change (nothing is changed yet):");
        System.out.print(preview.describe(this::nameOf));
        if (!ConsoleUtil.getConfirmation("Confirm? (yes/no): ")) {
            ConsoleUtil.waitForInput("The replacement was not confirmed. Nothing was changed.");
            return;
        }
        try {
            app.confirmReplacement(event.getID(), picked.room().getID(), picked.slot());
            ConsoleUtil.waitForInput("Event replanned (use \"Undo last change\" to reverse it):\n" + describe(event));
        } catch (IllegalArgumentException | IllegalStateException e) {
            ConsoleUtil.waitForInput("The event was not replanned: " + e.getMessage() + "\nNothing was changed.");
        }
    }

    private void offerKeepOrCancel(Event event, SuggestionResult result) {
        System.out.println(result.report().describe());
        int choice = ConsoleUtil.readChoice("What do you want to do with \"" + event.getPlan().title() + "\"?", "Invalid choice, try again",
                new String[] { "Keep the event as it is (it stays flagged if its room is closed)", "Cancel the event" });
        if (choice != 1) {
            ConsoleUtil.waitForInput("The event was kept as it is. Nothing was changed.");
            return;
        }
        if (!ConsoleUtil.getConfirmation("Are you sure you want to cancel this event? It cannot be scheduled again. (yes/no): ")) {
            ConsoleUtil.waitForInput("The event was not cancelled. Nothing was changed.");
            return;
        }
        try {
            app.cancelEvent(event.getID());
            ConsoleUtil.waitForInput("Event cancelled. Its room and the invitees' time are free again.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            ConsoleUtil.waitForInput("The event was not cancelled: " + e.getMessage());
        }
    }

    private String nameOf(int id) {
        Student student = app.students().getStudent(id);
        return student == null ? "student " + id : student.getName();
    }
    //--------------------------------------------UNDO / REDO--------------------------------------------------
    /**
     * Undoes the most recent change (FR-08). Data and reservations go back together.
     */
    private void undoLast() {
    	if (app.nextUndo().isEmpty()) {
    		ConsoleUtil.waitForInput("There is nothing to undo.");
    		return;
    	}
    	try {
    		ConsoleUtil.waitForInput("Undone: " + app.undo());
    	} catch (RuntimeException e) {
    		ConsoleUtil.waitForInput("Could not undo: " + e.getMessage());
    	}
    }

    /**
     * Applies the most recently undone change again (FR-08)
     */
    private void redoLast() {
    	if (app.nextRedo().isEmpty()) {
    		ConsoleUtil.waitForInput("There is nothing to redo.");
    		return;
    	}
    	try {
    		ConsoleUtil.waitForInput("Redone: " + app.redo());
    	} catch (RuntimeException e) {
    		ConsoleUtil.waitForInput("Could not redo: " + e.getMessage());
    	}
    }

    //--------------------------------------------AVAILABILITY MENU--------------------------------------------------
    /**
     * Seperate menu to manage the availability of individual students
     * This will be able to edit and set a manager for this
     */
    private void availabilityMenu() {
    	Student student = chooseStudent("Select a student to manage availablity: ");
    	if (student == null)
    		return;
    	
    	for (;;) {
    		int userChoice = ConsoleUtil.readChoice("Availability for " + student.getName() + ":", "Invalid choice, try again", new String[] {
    				"View availability",
    				"Add available time",
    				"Remove available time"
    			});
    		if (userChoice == -1)
    			break;
    		try {
    			switch (userChoice) {
    				case 0:
    					List<TimeInterval> intervals = app.availability().get(student.getID()).intervals();
    					ConsoleUtil.waitForInput(intervals.isEmpty() 
    							? student.getName() + " has no availability recorded, so is unavailable at all times." 
    							: intervals.stream().map(TimeInterval::toString).collect(Collectors.joining("\n")));
    					break;
    				case 1:
    					ConsoleUtil.waitForInput(app.addAvailability(student.getID(), readInterval())
    							? "Availability added."
    							: "That time was already available, nothing changed.");
    					break;
    				case 2:
    					// Through AttendanceService so removal is refused if it would break an accepted event
    					ConsoleUtil.waitForInput(app.removeAvailability(student.getID(), readInterval())
    							? "Availability removed."
    							: "That time was not available, nothing changed.");
    					break;
    				default:
    					break;
    			}
    		} catch (IllegalArgumentException e) {
    			//Includes invalid intervals (like not on a 30min boundary)
    			ConsoleUtil.waitForInput(e.getMessage());
    		}
    	}
    }
    
    /**
     * Reads a date, start/end time. TimeInterval validaes them when it is created
     * @return the interval
     * @throws IllegalArgumentException if the interval breaks the interval rules
     */
    private TimeInterval readInterval() {
    	LocalDate date = readDate("Date");
    	LocalTime start = readTime("Start time");
    	LocalTime end = readTime("End time");
    	return new TimeInterval(date, start, end);
    }
    
    /**
     * Keeps asking until user inputs vlaid date
     * @param label, what the date is for
     * @return date
     */
    private LocalDate readDate(String label) {
		for (;;) {
			String text = ConsoleUtil.readString(label + " (yyyy-mm-dd): ", "Invalid input", null, false);
			try {
				return LocalDate.parse(text);
			} catch (DateTimeParseException e) {
				System.out.println("Please enter a date in format stated.");
			}
		}
    }
    
    /**
     * Keeps asking until user inputs valid time
     * @param label, what the time is for
     * @return time
     */
    private LocalTime readTime(String label) {
    	for (;;) {
    		String text = ConsoleUtil.readString(label + " (hh:mm, 24-hour): ", "Invalid input.", null, false);
    		try {
    			return LocalTime.parse(text);
    		} catch (DateTimeParseException e) {
    			System.out.println("Please enter a time in format stated.");
    		}
    	}
    }

    //--------------------------------------------DATA STUFF--------------------------------------------------
    /**
     * Saves the data, or loads data from a source file for rooms and students
     */
    private void dataMenu() {
    	SeedOption[] seeds = {
    			new SeedOption("Main sample data (12 students, 6 rooms, 3 events)", "seed-data.json"),
    			new SeedOption("Scenario: a valid suggestion exists", "seed-suggestion.json"),
    			new SeedOption("Scenario: no valid suggestion", "seed-no-suggestion.json"),
    	};
    	
    	String[] choices = new String[seeds.length + 1];
    	choices[0] = "Save data now";
    	
    	for (int i = 0; i < seeds.length; i++) {
    		choices[i+1] = "Load sample data: " + seeds[i].name();
    	}
    	
    	int userChoice = ConsoleUtil.readChoice("Please select a choice: ", "Invalid choice. Try again", choices);
    	if (userChoice == -1)
    		return;
    	if (userChoice == 0) {
    		save();
    		return;
    	}
    	
    	loadSeed(seeds[userChoice - 1]);
    }
    
    /**
     * Saves everything and tells result
     */
    private void save() {
    	try {
    		app.save();
    		ConsoleUtil.waitForInput("Data saved");
    	} catch (StorageException e) {
    		ConsoleUtil.waitForInput(e.getMessage());
    	}
    }
    
    /**
     * Loads a sample data file into the empty app. It's not saved until use chooses to
     * @param seed, sample data to load
     */
    private void loadSeed(SeedOption seed) {
    	if (!app.isEmpty()) {
    		ConsoleUtil.waitForInput("Sample data can only be loaded into an empty application.\n"
    				+ "To start over, move or delete the data file (data/campusplan.json) and restart.");
    		return;
    	}
    	
    	Path file = seedFolder.resolve(seed.fileName());
    	try {
    		app.loadSeed(new JsonFileDataStore(file));
    		ConsoleUtil.waitForInput("Loaded " + file + ".\nChoose \"Save Data Now\" to keep it.");
    	} catch (StorageException e) {
    		ConsoleUtil.waitForInput("Could not load " + file + ": " + e.getMessage());
    	}
    }
}