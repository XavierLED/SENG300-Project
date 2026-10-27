# Iteration Plan (P1, P2, P3)

**Owners marked TBD still need to be agreed by the team.** The brief asks us to rotate the coordinator and release roles between iterations.

| Iteration | Due | Coordinator | Release lead |
|---|---|---|---|
| P1 | Mon 26 Oct 2026, 11:59 PM | TBD | TBD |
| P2 | Mon 16 Nov 2026, 11:59 PM | TBD | TBD |
| P3 | Wed 9 Dec 2026, 11:59 PM | TBD | TBD |

## P1: Requirements and first release (FR-01 to FR-03)

| Task | Req | Owner | Acceptance criteria (how we know it's done) |
|---|---|---|---|
| Fix the build | NFR-01 | TBD | `mvnw test` passes from a clean clone on Java 21, with no always-failing test |
| Phase A: TA questions, assumptions, backlog | all | TBD | At least 5 TA questions with answers; the backlog lists FR-01 to FR-11 and NFR-01 to NFR-05 |
| Phase B: design and plan | all | Kulmaan | At least 6 use cases with errors, class diagram, contracts, 3 ADRs, risks and this plan, all in the docs |
| Students | FR-01 | Christopher (started) | Create, view, edit and search work; duplicate email rejected (case-insensitive); a JUnit test for each rule passes |
| Rooms | FR-01 | TBD | Rooms load from the seed JSON; filtering by capacity and features returns the right rooms (tests) |
| Availability | FR-02 | TBD | Overlapping/touching times merge; 09:15, end before start, and times outside 08:00-22:00 are rejected (tests) |
| Draft events | FR-02 | TBD | Create and edit drafts; every Draft Event rule has a test that shows it's rejected |
| Save and load | FR-03, NFR-05 | TBD | After save and restart the data and IDs are the same; no file means start empty and offer seed data; corrupt file gives an error and the file is unchanged (tests use a temp folder) |
| Sample data | FR-03 | TBD | At least 12 students, 6 rooms, 7 days of availability and 3 events; one dataset with a valid suggestion and one with none |
| CLI menus | FR-01 to FR-03 | TBD | Every P1 action can be done from the menu, and errors show a clear message |
| Release | all | TBD | `p1` tag; `release.txt` (repo URL, tag, commit, Java version, test date); `traceability.csv`; test report; 4-minute demo showing a student record, a rejected duplicate, availability entry, room filtering, draft creation and restart; retrospective |

## P2: Build and integrate (FR-04 to FR-08)

| Task | Req | Owner | Acceptance criteria |
|---|---|---|---|
| TA checkpoint (week 4) | none | TBD | 5-minute checkpoint done; each TA finding recorded in its issue with the action taken |
| Scheduling suggestions | FR-04, NFR-03 | TBD | All 6 acceptance examples in brief §3 pass as tests; the same data always gives the same order; under 2 seconds for 20 invitees, 20 rooms, 7 days and 100 events |
| Confirm and cancel | FR-05 | TBD | An out-of-date suggestion is rejected and nothing changes; cancel asks for confirmation; a cancelled event can't be scheduled again |
| Responses | FR-06 | TBD | ACCEPTED is rejected if the student isn't free or has accepted an overlapping event; responses and eligible counts are shown separately |
| List and export | FR-07 | TBD | Events list by date and status; the CSV has the header `student_id,name,email,response` and handles commas, quotes and line breaks (tests) |
| Undo/redo | FR-08 | TBD | 20+ steps; a new action after undo clears redo; failed actions and exports aren't recorded (tests) |
| Second design pattern | none | TBD | Pattern implemented and tested; `pattern_catalogue.pdf` written |
| Release | all | TBD | `p2` tag; P2 sample JSON kept for P3; `changelog.md`; 6-minute demo; known defects recorded with severity |

## P3: Change, harden, deliver (CR-01, CR-02)

| Task | Req | Owner | Acceptance criteria |
|---|---|---|---|
| Change-impact analysis (week 7) | FR-09, FR-10 | TBD | Impact analysis, revised acceptance criteria, migration approach and an updated ADR submitted |
| Room closures | FR-09 (CR-01) | TBD | Duplicate closures rejected; overlapping closures act as one; scheduled events that overlap a closure show NEEDS_REPLAN; removing the last closure clears the flag |
| P2 file upgrade | FR-09 (CR-01) | TBD | The P2 sample file loads with no manual edits, keeping all IDs and responses; the original is backed up before the first upgraded save; an upgrade error doesn't overwrite the file |
| Replacement plans | FR-10 (CR-02) | TBD | The preview shows the old and new room/time, who's eligible, who loses eligibility and which responses reset; confirming is all-or-nothing; a date/time change resets responses to PENDING but a room-only change keeps them; undo restores the whole change; history survives a restart |
| Final delivery | FR-11 | TBD | User guide, known issues, final retrospective, `p3` tag, group demo (8 min) and individual demos (5 min each) |
