# Class Diagram

This shows every class in CampusPlan, what each one is responsible for, and which way the dependencies go. An arrow points from the class that uses something to the class it uses.

## Layers
- **UI:** `CampusPlanCLI` reads input and shows output. No rules here.
- **Managers:** `StudentManager`, `RoomCatalogue`, `AvailabilityManager`, `EventManager`, `SchedulingService`, `CommandHistory`. All the rules live here.
- **Model:** `Student`, `Room`, `TimeInterval`, `Event` and the enums. This is just the data.
- **Storage:** the `DataStore` interface, with `JsonFileDataStore` (the real file) and `InMemoryDataStore` (for tests).

Dependencies only go down: the UI knows the managers, but the managers don't know the UI. That's why the managers can be tested without the UI (NFR-04).

```mermaid
classDiagram
    direction TB

    class CampusPlanCLI {
        +run()
    }

    class StudentManager {
        +createStudent(name, email) Student
        +getStudent(id) Student
        +editName(student, name)
        +editEmail(student, email)
        +searchName(text) List~Student~
        +searchEmail(text) List~Student~
        +getAllStudents() List~Student~
    }
    class RoomCatalogue {
        +getAllRooms() List~Room~
        +getRoom(id) Room
        +filterRooms(minCapacity, features) List~Room~
    }
    class AvailabilityManager {
        +addAvailability(studentId, interval)
        +removeAvailability(studentId, interval)
        +getAvailability(studentId) List~TimeInterval~
        +isAvailable(studentId, interval) boolean
    }
    class EventManager {
        +createDraft(details) Event
        +editDraft(eventId, details)
        +getEvent(eventId) Event
        +getEvents() List~Event~
        +confirm(eventId, suggestion)
        +cancel(eventId)
        +recordResponse(eventId, studentId, response)
    }
    class SchedulingService {
        +suggest(eventId) SuggestionResult
    }
    class CommitmentChecker {
        <<interface>>
        +acceptedEventsDuring(studentId, interval) List~Event~
    }

    class CommandHistory {
        +run(command)
        +undo()
        +redo()
        +canUndo() boolean
        +canRedo() boolean
    }
    class Command {
        <<interface>>
        +execute()
        +undo()
        +describe() String
    }

    class DataStore {
        <<interface>>
        +load() AppData
        +save(data)
        +exists() boolean
    }
    class JsonFileDataStore
    class InMemoryDataStore
    class SeedLoader {
        +loadSeed()
    }
    class AppData {
        formatVersion
        students
        rooms
        availability
        events
        nextIds
    }
    class StorageException

    class Student {
        -int id
        -String name
        -String email
    }
    class Room {
        -int id
        -String name
        -int capacity
        -Set~Feature~ features
    }
    class TimeInterval {
        -LocalDate date
        -LocalTime start
        -LocalTime end
    }
    class Event {
        -int id
        -EventDetails details
        -EventStatus status
        -Room room
        -TimeInterval time
        -Map~Student, Response~ responses
    }
    class EventDetails {
        title
        inviteeIds
        firstDay
        lastDay
        durationMinutes
        features
        minAttendance
    }
    class Feature {
        <<enumeration>>
        WHITEBOARD
        PROJECTOR
        ACCESSIBLE
    }
    class EventStatus {
        <<enumeration>>
        DRAFT
        SCHEDULED
        CANCELLED
    }
    class Response {
        <<enumeration>>
        PENDING
        ACCEPTED
        DECLINED
    }

    CampusPlanCLI --> StudentManager
    CampusPlanCLI --> RoomCatalogue
    CampusPlanCLI --> AvailabilityManager
    CampusPlanCLI --> EventManager
    CampusPlanCLI --> SchedulingService
    CampusPlanCLI --> CommandHistory
    CampusPlanCLI --> DataStore

    StudentManager "1" o-- "*" Student
    RoomCatalogue "1" o-- "*" Room
    AvailabilityManager "1" o-- "*" TimeInterval
    EventManager "1" o-- "*" Event

    AvailabilityManager --> StudentManager : checks student exists
    AvailabilityManager --> CommitmentChecker : checks ACCEPTED events
    EventManager ..|> CommitmentChecker
    EventManager --> StudentManager : checks invitees exist
    EventManager --> AvailabilityManager : checks free time
    SchedulingService --> EventManager
    SchedulingService --> RoomCatalogue
    SchedulingService --> AvailabilityManager

    CommandHistory "1" o-- "*" Command

    JsonFileDataStore ..|> DataStore
    InMemoryDataStore ..|> DataStore
    DataStore ..> AppData : loads / saves
    DataStore ..> StorageException : throws
    SeedLoader --> AppData

    Event --> EventDetails
    Event --> EventStatus
    Event --> Response
    Event --> Room
    Event --> TimeInterval
    Room --> Feature
```

## Error handling
- Bad input → `IllegalArgumentException`
- Wrong state → `IllegalStateException`
- File problem → `StorageException`

The CLI catches these and shows the message. When something throws, nothing changes.

## Why there's a CommitmentChecker
- `EventManager` uses `AvailabilityManager` to check that someone is free before they can ACCEPT.
- `AvailabilityManager` also needs to know about ACCEPTED events, so it can block removing that free time.
- If the two used each other directly, they'd make a loop.
- So `AvailabilityManager` only knows a small interface, `CommitmentChecker`, and `EventManager` implements it.

## Flow diagram: Create Student and Save

```mermaid
sequenceDiagram
    actor O as Organizer
    participant CLI as CampusPlanCLI
    participant SM as StudentManager
    participant DS as DataStore

    O->>CLI: choose "Create student", type name and email
    CLI->>SM: createStudent(name, email)
    alt name or email is bad, or email already used
        SM-->>CLI: throws IllegalArgumentException("Email already used by student 3")
        CLI-->>O: show the error (nothing is saved)
    else everything is valid
        SM->>SM: trim, check rules, give a new ID
        SM-->>CLI: new Student
        CLI-->>O: show "Created student 13"
    end

    O->>CLI: choose "Save"
    CLI->>DS: save(appData)
    alt save fails
        DS-->>CLI: throws StorageException
        CLI-->>O: show the error (old file is kept)
    else save works
        DS-->>CLI: done
        CLI-->>O: show "Saved"
    end
```
