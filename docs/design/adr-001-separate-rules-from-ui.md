# ADR-001: Keep business rules separate from the UI

**Status:** Proposed (needs the team's OK)

## Context
The brief says the UI must hand all work to other classes, and the rules must be testable without the UI (NFR-04). Seven of us are coding at the same time, and the CLI isn't finished yet.

## Options
1. **Put the rules inside the CLI code** (e.g. check the email inside the menu code). Quick to write, but the only way to test is typing into the CLI, and the rules would have to be copied if we ever add a GUI.
2. **Layers:** UI -> managers (rules) -> model -> DataStore. The UI only calls manager methods.
3. **Put the rules inside a GUI framework's controllers** (like JavaFX). This ties the rules to that framework.

## Decision
Option 2. Each part gets its own package (`com.team9.cli`, `com.team9.student`, `com.team9.event`, ...), and dependencies only point down. See the class diagram and the interface contracts.

## Consequences
- Pro: Every rule can be tested with JUnit without the UI
- Pro: People can code in parallel using the interface contracts
- Pro: Switching from CLI to a GUI later only changes the UI layer
- Con: More classes and more passing objects around
- Con: We have to be strict: no rules in the CLI (reviewers check this in merge requests)

## Validation evidence
Planned for P1: JUnit tests for `StudentManager` (e.g. duplicate email rejected) that run with no CLI. Test links get added here once they're merged.
