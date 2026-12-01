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
- **TODO FR-04 Scheduling suggestions** (Christopher), add PR link once merged
- **TODO FR-06 Attendance responses** (Marut), add PR link once merged
- **TODO FR-08 Undo/redo** (Xavier), add PR link once merged

### Resolved defects

- Typing a bad date or time (like `abc`) anywhere a date or time is asked crashed the app.
  `readDate`/`readTime` caught `IllegalArgumentException`, but parsing throws
  `DateTimeParseException`. Now they ask again.
  ([PR #1](https://github.com/XavierLED/SENG300-Project/pull/1))
- Merge conflicts between FR-05 and FR-07 (event menu, `EventManager`, `traceability.csv`)
  resolved, keeping both features. ([PR #2](https://github.com/XavierLED/SENG300-Project/pull/2))

### Design changes

- **Command pattern for undo/redo (first pattern, ADR-003):** new `com.team9.undo.Command`
  interface with `ConfirmEventCommand` and `CancelEventCommand`. Each command snapshots the event
  (`EventSnapshot`) before it runs, so undo can put it back exactly.
  `CampusPlanApp.perform()` is where the undo history will plug in.
  ([PR #2](https://github.com/XavierLED/SENG300-Project/pull/2))
- **`CommitmentChecker` interface:** `EventManager.acceptedEventsDuring(studentId, interval)`
  finds a student's overlapping ACCEPTED events, for eligibility and response checks.
  ([PR #2](https://github.com/XavierLED/SENG300-Project/pull/2))
- **New `com.team9.export` package:** `RosterCsv` builds and writes the roster file.
  The UI goes through `CampusPlanApp.exportRoster(...)` and `listEvents(...)`, same as other
  features (NFR-04). Export only reads data, so it is not added to undo history.
  ([PR #1](https://github.com/XavierLED/SENG300-Project/pull/1))
- **TODO second design pattern** (Justin), add PR link once merged
- Moved the team repo from GitLab to GitHub, and P2 roles were set in
  `docs/plan/iteration-plan.md`.

### Docs

- `docs/traceability.csv`: FR-05 and FR-07 rows added
  ([PR #1](https://github.com/XavierLED/SENG300-Project/pull/1),
  [PR #2](https://github.com/XavierLED/SENG300-Project/pull/2),
  [PR #4](https://github.com/XavierLED/SENG300-Project/pull/4)).
- `attribution.md`: P2 entries added.

### Tests

- 181 tests pass on `main` (Java 21, `./mvnw clean test`) as of PR #2 / PR #4.
  Update this number after the last merges and the `p2` tag.

## P1 (2026-10-26)

- FR-01 to FR-03: students, room catalogue and filtering, availability, draft events,
  JSON save/load with seed data, and the CLI menus.
- Phase A/B docs: requirements, use cases, design, 3 ADRs, risks and iteration plan.
