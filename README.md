# CampusPlan Student Project

CampusPlan is a local command-line application (Java 21) that helps a student society organizer collect student availability, describe the events they want to run, and keep it all saved between runs. Everything uses fictional students and a fictional room catalogue, and nothing talks to real email, calendars, or booking systems.

**This README describes release P1** (students, rooms, availability, draft events, and JSON storage). Scheduling suggestions, attendance responses, roster export, and undo/redo arrive in P2, and room closures and rescheduling in P3 (see Known Limitations).

# Installation Instructions

## Prerequisites

1. **Java 21 (JDK).** Install it from [Oracle](https://www.oracle.com/java/technologies/javase/jdk21-archive-downloads.html) or OpenJDK. Check with `java -version`, which must report version 21.
2. **Git**, to clone the repository.
3. **Internet access for the first build only.** The Maven Wrapper downloads Maven and the project dependencies once.

You do **not** need to install Maven. The project includes the Maven Wrapper (`mvnw` on macOS/Linux, `mvnw.cmd` on Windows).

## Get the code

After cloning the repository, enter the project directory:

    cd ./final-project/

**Run every command in this README from inside `./final-project/`.** The program finds `data/` and `sample-data/` relative to the folder it is started from.

Check that the wrapper works (this also shows which Java it found):

    ./mvnw -version

On Windows use `mvnw.cmd` wherever this README says `./mvnw`.

## Build

    ./mvnw clean compile

## Test

    ./mvnw clean test

This runs the unit and integration tests. Afterwards:

- Test reports are in `target/surefire-reports/`
- The coverage report is `target/site/jacoco/index.html`

To copy the reports into the submission folder:

    mkdir -p ../docs/test-report
    cp -r ./target/surefire-reports/* ../docs/test-report/
    cp -r ./target/site/jacoco ../docs/test-report/coverage

## Run

    ./mvnw -q compile exec:java

`-q` hides Maven's own messages so only the CampusPlan menu is shown. Enter the number of a menu item to select it, and enter `0` to go back or exit. When you leave the main menu the program asks whether to save.

### A first run, step by step

1. Start the program. With no saved data it prints `No saved data found, starting empty.`
2. Choose **Save / Load Data**, then **Load sample data: Main sample data**.
3. Explore **Manage Students**, **Manage Rooms** (filter by capacity and features), **Manage Availability**, and **Manage Events**.
4. Choose **Save / Load Data**, then **Save data now**, or answer `yes` when asked to save on exit.
5. Start the program again. It prints `Loaded saved data from data/campusplan.json` and everything is still there.

# Dataset

## Where the data file is

The program saves to **`data/campusplan.json`** (UTF-8 JSON), relative to `./final-project/`. The folder and file are created the first time you save. This file is generated while the program runs and is not committed to Git.

- If the file is **missing**, the program starts empty and offers the sample data.
- If the file is **corrupt or unreadable**, the program prints a clear error, starts empty, and **disables saving** so the damaged file is never overwritten. Fix or move the file (see below) and restart.
- Saves are written to a temporary file and then moved into place, so a failed save never destroys the previous valid file.

## How to seed the dataset

Sample data can only be loaded into an **empty** application (a fresh start with no `data/campusplan.json`). In the program choose **Save / Load Data** and pick one of these:

| Menu item | File in `sample-data/` | Contents |
|---|---|---|
| Main sample data | `seed-data.json` | 12 students, 6 rooms with varied capacities and features, 7 days of varied availability (2 to 8 November 2026), 3 events (two drafts, one scheduled) |
| Scenario: a valid suggestion exists | `seed-suggestion.json` | 6 students, 3 rooms, 1 draft event for which exactly one valid suggestion exists |
| Scenario: no valid suggestion | `seed-no-suggestion.json` | The same data with minimum attendance 6, so no suggestion qualifies |

Loading sample data does not save it. Choose **Save data now** to keep it. To try a different dataset, reset first (below).

## Reset and backup

Stop the program before touching the data file.

**Back up** the current data:

    mkdir -p data
    cp data/campusplan.json data/campusplan.backup.json

**Reset** to an empty application (the next start offers the sample data again):

    mv data/campusplan.json data/campusplan.old.json

You can also delete the file instead of moving it.

**Restore** a backup (or recover from a corrupt file you have fixed):

    cp data/campusplan.backup.json data/campusplan.json

# Known Limitations

- **P1 scope only.** Not yet available: scheduling suggestions, confirming and cancelling scheduled events, recording attendance responses, roster CSV export, and undo/redo (P2); room closures, replacement plans, and migration of older data files (P3).
- **Command-line interface only**, with one operator and no login. Students cannot be deleted, and rooms cannot be edited (the catalogue is loaded from the sample data).
- **Availability updates** are done by adding or removing a span of time. This is our reading of "update availability" and is recorded as an assumption in `requirements.pdf`.
- **Editing a draft event replaces the whole plan** and resets every response to PENDING.
- **Time rules.** All times are local (no time zones), on 30-minute boundaries, between 08:00 and 22:00, and an interval must fall on a single date.
- **Student manager is a singleton.** Only one application instance runs at a time, and tests reset it between runs.
- **The data file format is version 1.** A file with any other version is rejected with an error.
- **The program must be started from `./final-project/`**, because it uses relative paths for `data/` and `sample-data/`.

# Component Layout

```
final-project/
├── pom.xml, mvnw, mvnw.cmd, .mvn/      build (Maven Wrapper)
├── README.md, attribution.md
├── sample-data/                        seed-data.json, seed-suggestion.json, seed-no-suggestion.json
├── data/                               campusplan.json (created at runtime, not in Git)
└── src/
    ├── main/java/com/team9/            source code (below)
    └── test/java/com/team9/            tests, in matching packages
```

(`../docs/` holds `requirements.pdf`, `design.pdf`, `plan.pdf`, `traceability.csv`, `test-report/`, and `release.txt`.)

| Package | Layer | Responsibility |
|---|---|---|
| `com.team9` (`Main`, `CampusPlanUI`) | Presentation | Starts the program and runs the menus. Handles input and output only. |
| `com.team9.ui` | Presentation | Console helpers (`ConsoleUtil`) and the search menus. |
| `com.team9.app` | Application operations | `CampusPlanApp` owns the managers and the storage, and offers save, load, and sample-data loading. |
| `com.team9.student`, `room`, `time`, `event` | Domain rules | Students, the room catalogue and filtering, time intervals and availability, and draft events. No dependency on the interface or on files. |
| `com.team9.storage` | Persistence | The `DataStore` interface, `InMemoryDataStore` (for tests), and `JsonFileDataStore` (the real file). |

**Dependency direction:** the interface calls `app`, `app` calls the domain packages and `storage`, and `storage` reads and writes plain snapshot data (`AppData`) that `app` converts to and from the domain. The domain rules can be tested without the interface or any file (NFR-04).

See `../docs/design.pdf` for the class diagram, design patterns, and architecture decisions, and `attribution.md` for AI use and third-party sources.
