# Changelog

All changes for each release of CampusPlan. Links point to the pull requests on GitHub
(we track work in PRs, see each PR for the tests that were run).

Repo: https://github.com/XavierLED/SENG300-Project

## P3 (2026-12-09)

### Delivered features

- **FR-09 Room closures and affected events** ([PR #18](https://github.com/XavierLED/SENG300-Project/pull/18), Kulmaan)
  - New `com.team9.closure` package: `ClosureManager` and `RoomClosure`. "Close a room for a date and
    time", "Remove a room closure" and "View room closures" are in the Manage Rooms menu. A closure uses
    the same rules as availability (08:00-22:00, 30-minute steps, end after start). Duplicate closures and
    unknown rooms are refused. Overlapping or touching closures are kept and shown as one closed block.
  - Every SCHEDULED event that overlaps a closure is flagged **NEEDS_REPLAN** (event list, event details
    and "Show events that need replanning"). The flag is worked out from the current closures, not stored:
    the event keeps its status, room and responses, and the flag clears when the last overlapping closure
    is removed or the event is cancelled. A closure that only touches the event does not flag it.
  - New `RoomOpenRule` (Strategy): closed rooms are not suggested or confirmed. Accepting a response on a
    flagged event is refused (PENDING and DECLINED are still allowed).
  - Adding and removing closures can be undone and redone (`ClosureCommand`).
  - 45 tests in `ClosureManagerTest` (16) and `RoomClosureTest` (29).
- **FR-10 Replacement plans** ([PR #19](https://github.com/XavierLED/SENG300-Project/pull/19), Tyler;
  [PR #20](https://github.com/XavierLED/SENG300-Project/pull/20), Justin)
  - "Replan a scheduled event" (Manage Events) offers up to five alternatives using the event's original
    invitees, duration, required features, minimum attendance and date window. The current room and time are
    left out. Only the event's own booking and acceptances are ignored; all other bookings and closures count.
    When nothing qualifies, the reasons are reported.
  - A preview shows the current and proposed plan, who can attend, who loses eligibility and which responses
    would reset. Nothing changes until the organizer confirms.
  - Confirming re-checks every rule and changes the event in one step (`EventManager.reschedule`,
    `RescheduleEventCommand`). A refused confirmation changes nothing. A new date or time resets all
    responses to PENDING; a room-only change keeps them. The old plan and responses are kept in a read-only
    **rescheduling history** (`ReplanRecord`) shown in the event details.
  - Undo and redo treat a replacement as one operation and restore plan, responses and history together.
  - 28 tests in `ReplacementPlanTest`.
- **P2 file upgrade (part of FR-09 / CR-01)** ([PR #21](https://github.com/XavierLED/SENG300-Project/pull/21), Christopher)
  - Files saved by P2 (format version 1, or no version) load without edits: IDs, responses and availability
    are kept, closures and history start empty, and the next save writes **format version 2**.
  - The original is copied to a backup (for example `campusplan.json.v1.bak`) immediately before an upgrade.
    An existing backup with different content is never overwritten. A file that cannot be read is never
    backed up or replaced, and a newer version is rejected with a message.
  - Loading is strict (unknown rooms in closures or history, history that does not end at the event's
    current plan, and malformed JSON are errors). Saving still writes a temporary file and swaps it in.
  - 27 tests in `ReplanStorageTest`, using the retained P2 sample file `sample-data/seed-data.json`.
- **FR-11 Integrated application and delivery** (Marut)
  - Documents: `user_guide.pdf`, `change_impact.pdf`, `final_retrospective.pdf`, `known_issues.csv` and an
    updated `pattern_catalogue.pdf` (Command now includes `ClosureCommand` and `RescheduleEventCommand`;
    Strategy now includes `RoomOpenRule`).
  - Group demo and individual demos recorded from the documented commands.

### Resolved defects

- The P2 build problems listed below under P2 stay fixed. The P3 work added two defects found during
  review and fixed before merge ([PR #21](https://github.com/XavierLED/SENG300-Project/pull/21)):
  the backup was taken at a later save point (the original could change before it was copied), and
  malformed JSON was not treated as an error by the upgrader.
- The leftover `com.team9.scheduler` package (and its empty `SchedulerAcceptanceTests`) was removed.
  It is no longer in the project.

### Design changes

- **Format version 2 (ADR-002 revised, see `change_impact.pdf`):** the loader reads the version, upgrades the
  JSON tree, then maps it to `AppData` (new `closures` list and per-event `history`).
- **Command pattern extended:** `ClosureCommand` and `RescheduleEventCommand` use the existing `Command`
  and `History`; `EventSnapshot` now also carries the rescheduling history. No change to `History`.
- **Strategy pattern extended:** `RoomOpenRule` was added to the rule list in the order capacity, features,
  room open, room free. Replacement options use the same rules.
- `AttendanceService` now takes the `ClosureManager`, and the event list and details show NEEDS_REPLAN.

### Docs

- `docs/user_guide.pdf`, `docs/change_impact.pdf`, `docs/final_retrospective.pdf`,
  `docs/known_issues.csv` added; `docs/pattern_catalogue.pdf` updated.
- `docs/traceability.csv`: FR-09, FR-10 and FR-11 rows added.
- `docs/plan/iteration-plan.md`: P3 roles and task owners updated.
- `attribution.md`: P3 entries added.

### Tests

- 380 test cases in 19 test classes (the P2 total was 280 at PR #14; P3 adds 100).
  The official count and coverage come from `./mvnw clean test` on the `p3` tag (see `docs/test-report/`).

### Known limitations

See `docs/known_issues.csv`. The main ones: only the best five options are shown, the packaged jar needs the
Maven run command, undo history is not saved, and past-dated closures are accepted.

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
- **FR-04 Scheduling suggestions** ([PR #13](https://github.com/XavierLED/SENG300-Project/pull/13), Christopher)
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
- **FR-06 Attendance responses** ([PR #8](https://github.com/XavierLED/SENG300-Project/pull/8), Marut)
  - "Record attendance response" in the event menu. ACCEPTED is only allowed on a SCHEDULED event, and
    only if the student is available for the whole time and has no overlapping ACCEPTED event.
    PENDING and DECLINED are always allowed. A refused response changes nothing.
  - Removing availability is refused when an ACCEPTED scheduled event needs that time, and the message
    names the events.
  - Event details show responses (accepted, declined, pending) separately from the eligible count and
    the reason each ineligible invitee cannot attend.
  - 45 tests in `AttendanceServiceTest` and `EligibilityRulesTest`.
- **FR-08 Undo/redo** ([PR #10](https://github.com/XavierLED/SENG300-Project/pull/10), Xavier)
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
  ([PR #14](https://github.com/XavierLED/SENG300-Project/pull/14))
  Undo history now lives only in `CampusPlanApp`.  
  ([PR #14](https://github.com/XavierLED/SENG300-Project/pull/14))
- Refusing to remove availability printed "has acceptedevent 2" with a missing space. Fixed. The main
  menu label "Manage Availablility" was also corrected.  
  ([PR #14](https://github.com/XavierLED/SENG300-Project/pull/14))
- Merge conflicts between FR-05 and FR-07 (event menu, `EventManager`, `traceability.csv`)
  resolved, keeping both features. ([PR #2](https://github.com/XavierLED/SENG300-Project/pull/2))

### Design changes

- **Command pattern for undo/redo (first pattern, ADR-003):** new `com.team9.undo.Command`
  interface with `ConfirmEventCommand` and `CancelEventCommand`. Each command snapshots the event
  (`EventSnapshot`) before it runs, so undo can put it back exactly.
  ([PR #2](https://github.com/XavierLED/SENG300-Project/pull/2))
  - `CampusPlanApp.perform()` now runs a command and records it in `History`, so only successful
    commands enter the history. New commands: `CreateDraftCommand`, `EditDraftCommand`,
    `RecordResponseCommand` and `AvailabilityCommand`, next to the two from PR #2. ([PR #10](https://github.com/XavierLED/SENG300-Project/pull/10))
  - `EventManager.removeDraft(...)` was added so that undoing a create can remove the draft again.
  - `History` now keeps a short description of each change for the undo/redo messages.
- **`CommitmentChecker` interface:** `EventManager.acceptedEventsDuring(studentId, interval)`
  finds a student's overlapping ACCEPTED events, for eligibility and response checks.
  ([PR #2](https://github.com/XavierLED/SENG300-Project/pull/2))
- **New `com.team9.export` package:** `RosterCsv` builds and writes the roster file.
  The UI goes through `CampusPlanApp.exportRoster(...)` and `listEvents(...)`, same as other
  features (NFR-04). Export only reads data, so it is not added to undo history.
  ([PR #1](https://github.com/XavierLED/SENG300-Project/pull/1))
- **Strategy pattern for room rules (second pattern, described in `pattern_catalogue.pdf`)** (Justin, delivered with [PR #13](https://github.com/XavierLED/SENG300-Project/pull/13)):
  `RoomRule` interface with `CapacityRule`, `FeatureRule` and `RoomFreeRule`. `SchedulingService` runs
  them in a fixed order, so a new rule is a new class and the "no result" report can count each
  rejection under the first rule it failed.
- **New `com.team9.scheduling` classes for FR-04:** `SchedulingService`, `Suggestion`, `SuggestionResult`
  and `NoResultReport`. `CampusPlanApp.suggest(...)` is the only entry point for the UI, and a search
  never changes data, so it is not added to undo history.
- **UI changes go through `CampusPlanApp`:** create and edit draft, record response and availability
  edits now call `CampusPlanApp` methods (not the managers directly), so each can be undone.
- `com.team9.scheduler.Scheduler` (an earlier draft of the search) was no longer used by the app in P2 and was deleted in P3.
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
