# ADR-002: Save data as JSON through a DataStore interface

**Status:** Proposed (needs the team's OK)

## Context
The brief requires:
- data saved as UTF-8 JSON through a storage interface;
- a missing file means starting empty and offering the sample data;
- a corrupt file gives a clear error and is never silently overwritten;
- a failed save keeps the old file (NFR-05);
- both an in-memory version for tests and a file version.

In P3 we'll have to load a P2 file and upgrade it to a new format.

## Options
- **A. Write the JSON by hand.** No library needed, but it's easy to get wrong.
- **B. Gson library.** Small, but needs extra code for dates and times.
- **C. Jackson library.** Handles `LocalDate`/`LocalTime` directly and is widely used.

Also: write straight over the old file, or write a temporary file first and then swap it in?

## Decision
- Use Jackson.
- Keep everything in one file, `campusplan-data.json`, at the location given in the README.
- Put `"formatVersion": 1` in the file from day one.
- Save to a temporary file first, then replace the old file only if that worked.
- If loading finds any problem, throw `StorageException` and leave the file alone.

## Consequences
- Pro: The version number makes the P3 upgrade easier: P3 sees version 1 and upgrades it to version 2
- Pro: If saving crashes halfway, the old file is still safe
- Pro: `InMemoryDataStore` keeps tests fast and away from real files
- Con: Adds a library (the brief allows downloading dependencies)
- Con: Once we keep the P2 sample file, we can't casually rename JSON fields

## Validation evidence
Planned tests:
- Save to a temp folder, load it back, and check everything matches with the same IDs.
- Load a broken file: check `StorageException` is thrown and the file is unchanged.
- Make a save fail: check the old file is still there.
