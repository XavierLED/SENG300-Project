# Design Pattern Proposals (for P2)

The brief says we need two design patterns in our own code. One must support undo/redo, and the other must solve a different problem. These are our two picks.

## Pattern 1: Command (undo/redo)

**Problem:** FR-08 needs undo and redo for every successful change, and related data has to come back together (e.g. an event and its room booking).

**Participants (planned files):**
| Class | Role | File |
|---|---|---|
| `Command` | interface with `execute()`, `undo()`, `describe()` | `undo/Command.java` |
| `CreateStudentCommand`, `ConfirmEventCommand`, ... | one class per action | `undo/*Command.java` |
| `CommandHistory` | keeps the undo and redo stacks | `undo/CommandHistory.java` |
| `StudentManager`, `EventManager`, ... | do the real work when a command runs | existing manager files |

**How they work together:** the CLI makes a command and gives it to `CommandHistory.run()`. If it works, it goes on the undo stack and the redo stack is cleared. Undo calls `undo()` on the last command and moves it to redo.

```mermaid
classDiagram
    class Command {
        <<interface>>
        +execute()
        +undo()
        +describe() String
    }
    class CommandHistory {
        -Deque~Command~ undoStack
        -Deque~Command~ redoStack
        +run(command)
        +undo()
        +redo()
    }
    class ConfirmEventCommand {
        -int eventId
        -Suggestion choice
        +execute()
        +undo()
    }
    CommandHistory o-- Command
    ConfirmEventCommand ..|> Command
    ConfirmEventCommand --> EventManager
```

**Benefits:** each undo only reverses what changed; a whole P3 replacement plan can be one command.
**Costs:** one class per action, and each `undo()` has to be written and tested carefully.
**Simpler alternative:** copy all the data before every change (snapshot) and put it back on undo. Easier, but it uses more memory and is less clear about what changed. This is our fallback (see ADR-003).

**Tests to show it works:** undo after scheduling, redo after undo, a new action after undo clears redo, a failed action isn't recorded, and 20+ steps of undo.

## Pattern 2: Strategy (scheduling rules)

**Problem:** FR-04 has to explain **why** a room or student doesn't qualify ("room too small", "missing WHITEBOARD", "not free 13:00-15:00"). In P3, room closures (CR-01) add a new rule. We don't want one giant if/else in `SchedulingService` that we keep editing.

**Participants (planned files):**
| Class | Role | File |
|---|---|---|
| `RoomRule` | interface: `check(room, interval, event)` returns pass or a reason | `scheduling/RoomRule.java` |
| `CapacityRule`, `FeatureRule`, `RoomFreeRule` | one rule each | `scheduling/*Rule.java` |
| `ClosureRule` | added in P3 for CR-01 | `scheduling/ClosureRule.java` |
| `SchedulingService` | runs every rule on each candidate | `scheduling/SchedulingService.java` |

**How they work together:** `SchedulingService` has a list of rules. For each room and time it asks every rule. If one fails, the candidate is dropped and the reason is counted for the "no result" message.

```mermaid
classDiagram
    class RoomRule {
        <<interface>>
        +check(room, interval, event) RuleResult
    }
    class SchedulingService {
        -List~RoomRule~ rules
        +suggest(eventId) SuggestionResult
    }
    class CapacityRule
    class FeatureRule
    class RoomFreeRule
    class ClosureRule
    SchedulingService o-- RoomRule
    CapacityRule ..|> RoomRule
    FeatureRule ..|> RoomRule
    RoomFreeRule ..|> RoomRule
    ClosureRule ..|> RoomRule
```

**Benefits:** each rule is small and tested on its own; adding the P3 closure rule doesn't change the scheduler; reasons come straight from the rule that failed.
**Costs:** more small classes, and we have to keep the rule order the same so the counts stay correct.
**Simpler alternative:** a few if-statements inside `SchedulingService`. Fine for 3 rules, but it gets messy once closures and reasons are added.

**Tests to show it works:** each rule alone (e.g. a room for 5 with 6 invitees fails `CapacityRule`), and the scheduler with a fake rule that always fails, to check the reason is reported.

## Note
These are proposals. The final choice and the real file names go in `pattern_catalogue.pdf` at P2. If the team picks Pattern 2, `RoomRule` will be added to the class diagram then.
