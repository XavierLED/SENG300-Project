# ADR-003: Use the Command pattern for undo/redo

**Status:** Proposed (needs the team's OK)

## Context
In P2 (FR-08) we need undo/redo:
- related data has to come back together (e.g. the event *and* its room booking);
- at least 20 steps;
- a new action after an undo clears the redo list;
- failed actions and exports don't count.

The brief also requires one design pattern that supports undo. In P3 (CR-02), a whole replacement plan must be undone in one step.

## Options
- **A. Command pattern:** each change is an object with `execute()` and `undo()`.
- **B. Snapshots (Memento):** copy all the data before every change and put the copy back on undo.
- **C. No pattern:** a big if/else in the CLI for each type of action.

## Decision
Command. `History` keeps two stacks, one for undo and one for redo. `CampusPlanApp.perform()` executes the command, and only if it works does it go on the undo stack and clear redo.

## Consequences
- Pro: Each undo only touches what actually changed
- Pro: In P3, a full replacement plan can be one command, so it undoes in one step
- Pro: It's our own code, which the brief requires (a framework feature doesn't count)
- Con: We have to write `undo()` carefully for every action (e.g. undoing Confirm must free the room and set the event back to DRAFT)
- Snapshots stay as a backup plan if one command's undo gets too complicated

## Validation evidence
Planned tests for P2:
- undo after scheduling (event goes back to DRAFT and the room is freed);
- redo after undo;
- a new action after undo clears redo;
- a failed action doesn't go into history;
- after 21 actions, at least 20 can be undone.
