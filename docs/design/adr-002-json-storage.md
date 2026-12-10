# ADR-002: Save data as JSON through a DataStore interface

**Status:** Accepted (P1 decision; revised for P3 on 2026-12-09)

## Context
The brief requires:
- data saved as UTF-8 JSON through a storage interface;
- a missing file means starting empty and offering the sample data;
- a corrupt file gives a clear error and is never silently overwritten;
- a failed save keeps the old file (NFR-05);
- both an in-memory version for tests and a file version.

In P3 we'll have to load a P2 file and upgrade it to a new format.

**P3 (CR-01) adds:** a P2 file must load without manual edits, keep every ID and response, start with
empty closures and rescheduling history, and be saved in the new format. The original must be backed up
before the first migrated save, and a migration error must be reported without overwriting the original.

## Options
- **A. Write the JSON by hand.** No library needed, but it's easy to get wrong.
- **B. Gson library.** Small, but needs extra code for dates and times.
- **C. Jackson library.** Handles `LocalDate`/`LocalTime` directly and is widely used.

Also: write straight over the old file, or write a temporary file first and then swap it in?

**P3, for the upgrade:**
- **A. A one-off converter script** the operator runs by hand.
- **B. Two readers,** one class per format version.
- **C. Upgrade the JSON tree in the loader,** then map it once to the current `AppData`.

## Decision
- Use Jackson.
- Keep everything in one file, `campusplan-data.json`, at the location given in the README.
- Put `"formatVersion": 1` in the file from day one.
- Save to a temporary file first, then replace the old file only if that worked.
- If loading finds any problem, throw `StorageException` and leave the file alone.

**P3 revision: option C.**
- The loader reads `formatVersion`. A missing version is treated as version 1 (P2). Versions below 1 or
  above 2 are rejected and the file is not touched.
- The original is copied to `<file>.v1.bak` **before** the upgrade is applied. An existing backup with
  different content is never overwritten (a numbered name is used); an identical one is reused. A file
  that does not parse or validate is never backed up or replaced.
- The upgrade happens in memory: add an empty `closures` list, add an empty `history` list to each event,
  set `formatVersion` to 2, then map to `AppData` with the strict settings. IDs, responses and
  availability are copied unchanged.
- `AppData` describes only the current format (version 2).

## Consequences
- Pro: The version number makes the P3 upgrade easier: P3 sees version 1 and upgrades it to version 2
- Pro: If saving crashes halfway, the old file is still safe
- Pro: `InMemoryDataStore` keeps tests fast and away from real files
- Con: Adds a library (the brief allows downloading dependencies)
- Con: Once we keep the P2 sample file, we can't casually rename JSON fields
- P3 Pro: One data model and one set of tests; the upgrade step is small and visible
- P3 Pro: The file on disk stays in the old format until the operator saves, so a failed upgrade never costs data
- P3 Con: The backup is taken at load time rather than at the first save (known issue KI-02), which also leaves a `.v1.bak` next to the sample seed files
- P3 Con: Every future format change needs another upgrade step and a sample file of the old format kept in `sample-data/`

## Validation evidence
Delivered tests in `ReplanStorageTest`:
- `aP2FileLoadsWithEmptyHistoryNoClosuresAndNoManualEdits`, `aP2FileKeepsEveryIdAndResponse`, `aFileWithNoFormatVersionIsTreatedAsP2`: a P2 file loads with every ID and response kept.
- `theFirstSaveAfterAnUpgradeBacksUpTheOriginalFileOnce`, `theUpgradedFileLoadsAgainWithTheSameData`, `anExistingBackupWithDifferentContentIsNeverOverwritten`, `aP2FileBrokenAfterLoadIsStillBackedUpOnSave`: the original is backed up once and never overwritten.
- `ifTheBackupCannotBeMadeTheOriginalIsNotReplaced`, `aBrokenP2FileGivesAnErrorAndIsNeitherChangedNorBackedUp`, `aFileFromANewerProgramIsRejectedAndNotChanged`, `versionZeroIsRejected`: a failed or unsupported upgrade leaves the file alone.
- `historyThatUsesAnUnknownRoomIsRejectedAndTheFileIsNotChanged`, `historyThatDoesNotEndWhereTheEventIsIsRejected`: inconsistent saved data is rejected.
