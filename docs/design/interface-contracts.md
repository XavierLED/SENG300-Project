# Interface Contracts

These are the methods each part of the app gives to the rest, so we can build our parts separately and plug them together later.

## Rules for everyone
- **Bad input** throws `IllegalArgumentException` with a message the UI can show (e.g. "Name must be 1-100 characters").
- **Wrong state** throws `IllegalStateException` (e.g. editing a SCHEDULED event, or confirming an out-of-date suggestion).
- **File problems** throw `StorageException` (our own exception class).
- **If a method throws, nothing changes** (NFR-02). Check everything first, then change data.
- **Only the manager changes its own objects.** For example, only `StudentManager` can change a `Student` (the update methods are package-private, like Christopher already did). Lists are returned read-only, so the UI can't change them.
- **The UI only calls these methods.** No rules or checks go in the UI. This means every part can be tested with JUnit without the UI (NFR-04).
- Dates use `LocalDate`, times use `LocalTime`, and IDs are `int`.

## Shared types
| Type | What it holds |
|---|---|
| `Student` | id, name, email |
| `Room` | id, name, capacity, `Set<Feature>` |
| `Feature` (enum) | WHITEBOARD, PROJECTOR, ACCESSIBLE |
| `TimeInterval` | date, start, end (start included, end not included, so 13:00-14:00 and 14:00-15:00 don't overlap) |
| `EventDetails` | title, invitee IDs, first day, last day, duration (minutes), features, minimum attendance |
| `Event` | id, details, status, room and time (only when SCHEDULED), a response for each invitee |
| `EventStatus` (enum) | DRAFT, SCHEDULED, CANCELLED |
| `Response` (enum) | PENDING, ACCEPTED, DECLINED |

## StudentManager (FR-01, P1), already started by Christopher
| Method | Input | Returns | Errors |
|---|---|---|---|
| `createStudent(name, email)` | name, email | new `Student` with a new ID | IAE: bad name, bad email, email already used |
| `getStudent(id)` | student ID | the `Student` | IAE: no student with that ID |
| `editName(student, name)` | student, new name | nothing | IAE: bad name |
| `editEmail(student, email)` | student, new email | nothing | IAE: bad email, email used by another student |
| `searchName(text)` / `searchEmail(text)` | part of a name/email | list of matches (empty if none) | IAE: text is empty |
| `getAllStudents()` | none | read-only list | none |

## RoomCatalogue (FR-01, P1)
| Method | Input | Returns | Errors |
|---|---|---|---|
| `getAllRooms()` | none | read-only list of rooms | none |
| `getRoom(id)` | room ID | the `Room` | IAE: no room with that ID |
| `filterRooms(minCapacity, features)` | minimum capacity, required features | rooms with at least that capacity and all the features (empty if none) | IAE: capacity not 1-100 |

## AvailabilityManager (FR-02, P1)
| Method | Input | Returns | Errors |
|---|---|---|---|
| `addAvailability(studentId, interval)` | student ID, date + start + end | nothing (merges with overlapping/touching times) | IAE: no such student, not on a half hour, start not before end, outside 08:00-22:00 |
| `removeAvailability(studentId, interval)` | student ID, interval | nothing | IAE: no such student. ISE: student has ACCEPTED an event in that time (message lists the events) |
| `getAvailability(studentId)` | student ID | read-only list of intervals | IAE: no such student |
| `isAvailable(studentId, interval)` | student ID, interval | `true` if one free time covers the whole interval | none |

## CommitmentChecker (small interface)
| Method | Input | Returns | Errors |
|---|---|---|---|
| `acceptedEventsDuring(studentId, interval)` | student ID, interval | SCHEDULED events the student ACCEPTED that overlap the interval (empty if none) | none |

`EventManager` implements this. `AvailabilityManager` uses it in `removeAvailability`, so the two managers don't depend on each other in a loop.

## EventManager (event planning; FR-02 in P1, FR-05/06 in P2)
| Method | Input | Returns | Errors |
|---|---|---|---|
| `createDraft(details)` | `EventDetails` | new `Event`, DRAFT, everyone PENDING | IAE: any Draft Event rule broken (UC-07) |
| `editDraft(eventId, details)` | event ID, new `EventDetails` | nothing (replaces all details at once) | IAE: rule broken. ISE: event isn't a DRAFT |
| `getEvent(eventId)` | event ID | the `Event` | IAE: no event with that ID |
| `getEvents()` | none | read-only list | none |
| `confirm(eventId, suggestion)` *(P2)* | event ID, chosen suggestion | nothing (event becomes SCHEDULED) | ISE: not a DRAFT, or the suggestion is out of date |
| `cancel(eventId)` *(P2)* | event ID | nothing (event becomes CANCELLED) | ISE: already cancelled. The UI asks "Are you sure?" **before** calling |
| `recordResponse(eventId, studentId, response)` *(P2)* | event, student, response | nothing | IAE: student not invited. ISE: event not SCHEDULED, student not free, or already accepted another event at the same time |

## SchedulingService (scheduling, FR-04, P2)
| Method | Input | Returns | Errors |
|---|---|---|---|
| `suggest(eventId)` | event ID | `SuggestionResult`: up to 5 suggestions (room, time, eligible students, ineligible students with reasons) **or**, if none, the two reject counts (room / not enough people) | IAE: no such event. ISE: event isn't a DRAFT |

`suggest` never changes data. The same data always gives the same order.

## DataStore (storage, FR-03, P1)
`DataStore` is an **interface** with two versions (the brief requires both):
- `JsonFileDataStore`: the real one, which saves to a JSON file
- `InMemoryDataStore`: for tests, so they don't touch real files

| Method | Input | Returns | Errors |
|---|---|---|---|
| `load()` | none | `AppData` (all students, rooms, availability, events, next IDs, file version). Empty if there's no file yet | `StorageException`: file is corrupt. The file is not changed |
| `save(data)` | `AppData` | nothing | `StorageException`: save failed. The old file is kept |
| `exists()` | none | `true` if a saved file exists | none |

`SeedLoader.loadSeed()` loads the sample data. It throws ISE if the app isn't empty.

## Undo/redo (FR-08, P2)
| Type / method | What it does |
|---|---|
| `interface Command` | `execute()`, `undo()`, `describe()` |
| `CommandHistory.run(command)` | Runs the command. If it works, saves it for undo and clears redo. If it throws, nothing is saved |
| `CommandHistory.undo()` / `redo()` | Undoes/redoes the last command. ISE if there's nothing to undo/redo |
| `canUndo()` / `canRedo()` | For the UI menu |

- Keeps at least 20 commands.
- Failed actions, exports and seed loading are not recorded.
- History is lost when the app closes (allowed by the brief).

## How we work without waiting for the UI
- Each person codes their manager and tests it with JUnit, using `InMemoryDataStore`.
- The CLI person can start early by calling these methods. If a method isn't done yet, they just print a placeholder.
- If someone needs to change a method signature, update this file in a merge request so everyone sees it.

## Things to agree with the team
1. **`StudentManager` is a singleton right now.** Tests share one copy, so data from one test leaks into the next. I suggest a normal constructor instead. Ask Christopher.
2. **What `getStudent` does when the ID isn't found:** throw (as above) or return `null`? We should pick one way for every manager.
3. **Room IDs:** `int` like students, or text like "R101"?
