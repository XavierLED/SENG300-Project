# Changelog

All changes for each release of CampusPlan. Links point to the pull requests on GitHub
(we track work in PRs, see each PR for the tests that were run).

Repo: https://github.com/XavierLED/SENG300-Project

## P2 (2026-11-30)

### Delivered features

- **FR-05 Confirm and cancel** ([PR #2](https://github.com/XavierLED/SENG300-Project/pull/2), Tyler)
  - "Confirm a room and time" re-checks duration, date window, room capacity, required features,
    room clashes and minimum attendance before scheduling. If any check fails, nothing changes.
  - "Cancel event" asks "Are you sure?" first. Answering no changes nothing.
    A cancelled event keeps its record and responses, frees the room and invitees' time,
    and can't be scheduled again.
  - 26 tests in `ConfirmCancelTest`.
- **FR-07 List and export** ([PR #1](https://github.com/XavierLED/SENG300-Project/pull/1), Kulmaan)
  - "List events by date": earliest first, ties by ID, with optional status and date filters.
  - "Export event roster (CSV)": UTF-8 file with header `student_id,name,email,response`,
    one row per invitee. Commas, quotes and line breaks are quoted correctly.
  - 36 tests in `EventListingTest` and `RosterCsvTest`.
- **FR-04 Scheduling suggestions** ([PR #13] (https://github.com/XavierLED/SENG300-Project/pull/13), Christopher)
  - "Suggest rooms and times (top 5)" in the event menu searches every room, date and 30-minute start
    in the event's window. A candidate must pass the room rules (capacity, required features, room
    free) and enough invitees must be eligible. The best five are ranked by most eligible invitees,
    then earliest date and time, then fewest unused seats, then lowest room ID, so the order never changes.
  - Each suggestion explains who can attend and, for everyone who cannot, why (not available for the
    whole time, or already accepted an overlapping event).
  - When nothing qualifies, the report shows how many candidates were rejected because of the room
    (split by rule) and how many because too few invitees could attend. Each candidate is counted once.
  - Picking a suggestion schedules it through the same confirm check as FR-05, so an out-of-date
    suggestion is refused and nothing changes.
  - 18 tests in `SchedulingServiceTest`, including the sample data scenarios and a speed check
    (20 invitees, 20 rooms, 7-day window, 100 events, under 2 seconds over 10 runs).
- **FR-06 Attendance responses** ([PR #8] (https://github.com/XavierLED/SENG300-Project/pull/8), Marut)
  - "Record attendance response" in the event menu. ACCEPTED is only allowed on a SCHEDULED event, and
    only if the student is available for the whole time and has no overlapping ACCEPTED event.
    PENDING and DECLINED are always allowed. A refused response changes nothing.
  - Removing availability is refused when an ACCEPTED scheduled event needs that time, and the message
    names the events.
  - Event details show responses (accepted, declined, pending) separately from the eligible count and
    the reason each ineligible invitee cannot attend.
  - 45 tests in `AttendanceServiceTest` and `EligibilityRulesTest`.
- **FR-08 Undo/redo** ([PR #10] (https://github.com/XavierLED/SENG300-Project/pull/10), Xavier)
  - "Undo last change" and "Redo last undone change" in the main menu. Creating, editing, confirming
    and cancelling events, recording responses, and adding or removing availability can all be undone
    and redone. Data and reservations go back together.
  - The last 20 changes are kept for the session (nothing is saved to disk). A new change after an
    undo clears redo. Failed operations, changes that did not change anything, exports and suggestion
    searches are never recorded.
  - 16 tests in `UndoRedoTest`.

### Resolved defects

- Typing a bad date or time (like `abc`) anywhere a date or time is asked crashed the app.
  `readDate`/`readTime` caught `IllegalArgumentException`, but parsing throws
  `DateTimeParseException`. Now they ask again.
  ([PR #1](https://github.com/XavierLED/SENG300-Project/pull/1))
- `EventManager` contained unfinished undo calls (`history.newAction(...)` in `createDraft`, `editDraft`
  and `cancel`) that did not compile and would have recorded each change twice. They were removed. 
  ([PR #14] (https://github.com/XavierLED/SENG300-Project/pull/14))
  Undo history now lives only in `CampusPlanApp`.  
  ([PR #14] (https://github.com/XavierLED/SENG300-Project/pull/14))
- Refusing to remove availability printed "has acceptedevent 2" with a missing space. Fixed. The main
  menu label "Manage Availablility" was also corrected.  
  ([PR #14] (https://github.com/XavierLED/SENG300-Project/pull/14))
- Merge conflicts between FR-05 and FR-07 (event menu, `EventManager`, `traceability.csv`)
  resolved, keeping both features. ([PR #2](https://github.com/XavierLED/SENG300-Project/pull/2))

### Design changes

- **Command pattern for undo/redo (first pattern, ADR-003):** new `com.team9.undo.Command`
  interface with `ConfirmEventCommand` and `CancelEventCommand`. Each command snapshots the event
  (`EventSnapshot`) before it runs, so undo can put it back exactly.
  ([PR #2](https://github.com/XavierLED/SENG300-Project/pull/2))
  - `CampusPlanApp.perform()` now runs a command and records it in `History`, so only successful
    commands enter the history. New commands: `CreateDraftCommand`, `EditDraftCommand`,
    `RecordResponseCommand` and `AvailabilityCommand`, next to the two from PR #2. (TODO add PR link)
  - `EventManager.removeDraft(...)` was added so that undoing a create can remove the draft again.
  - `History` now keeps a short description of each change for the undo/redo messages.
- **`CommitmentChecker` interface:** `EventManager.acceptedEventsDuring(studentId, interval)`
  finds a student's overlapping ACCEPTED events, for eligibility and response checks.
  ([PR #2](https://github.com/XavierLED/SENG300-Project/pull/2))
- **New `com.team9.export` package:** `RosterCsv` builds and writes the roster file.
  The UI goes through `CampusPlanApp.exportRoster(...)` and `listEvents(...)`, same as other
  features (NFR-04). Export only reads data, so it is not added to undo history.
  ([PR #1](https://github.com/XavierLED/SENG300-Project/pull/1))
- **Strategy pattern for room rules (second pattern, TODO ADR number)** (Justin, TODO add PR link once merged):
  `RoomRule` interface with `CapacityRule`, `FeatureRule` and `RoomFreeRule`. `SchedulingService` runs
  them in a fixed order, so a new rule is a new class and the "no result" report can count each
  rejection under the first rule it failed.
- **New `com.team9.scheduling` classes for FR-04:** `SchedulingService`, `Suggestion`, `SuggestionResult`
  and `NoResultReport`. `CampusPlanApp.suggest(...)` is the only entry point for the UI, and a search
  never changes data, so it is not added to undo history.
- **UI changes go through `CampusPlanApp`:** create and edit draft, record response and availability
  edits now call `CampusPlanApp` methods (not the managers directly), so each can be undone.
- `com.team9.scheduler.Scheduler` (an earlier draft of the search) is no longer used by the app.
  TODO decide whether to delete it.
- Moved the team repo from GitLab to GitHub, and P2 roles were set in
  `docs/plan/iteration-plan.md`.

### Docs

- `docs/traceability.csv`: FR-04, FR-05, FR-06, FR-07, FR-08 rows added
  ([PR #1](https://github.com/XavierLED/SENG300-Project/pull/1),
  [PR #2](https://github.com/XavierLED/SENG300-Project/pull/2),
  [PR #4](https://github.com/XavierLED/SENG300-Project/pull/4),
  [PR #12](https://github.com/XavierLED/SENG300-Project/pull/12),
  [PR #14](https://github.com/XavierLED/SENG300-Project/pull/14)).
- `attribution.md`: P2 entries added.

### Tests

- 181 tests passed on `main` (Java 21, `./mvnw clean test`) as of PR #2 / PR #4.
  The FR-04, FR-06 and FR-08 work adds about 34 new tests (`SchedulingServiceTest`, `UndoRedoTest`)
  on top of the FR-06 tests.

  Total Tests by PR #14 = 280 tests

## P1 (2026-10-26)

- FR-01 to FR-03: students, room catalogue and filtering, availability, draft events,
  JSON save/load with seed data, and the CLI menus.
- Phase A/B docs: requirements, use cases, design, 3 ADRs, risks and iteration plan.
