# Risks and Dependencies

## Top 5 project risks

Likelihood and impact are rated Low / Medium / High.

| #   | Risk                                                                                                                                                                                                 | Likelihood | Impact | What we do about it                                                                                                                                                                     |
| --- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------- | ------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| R1  | **The build breaks or parts don't fit together.** Seven people are merging into one repo, and right now `main` doesn't build: a test that always fails, Java 17 instead of 21, and no Maven Wrapper. | High       | High   | Fix the build first. Run `mvnw test` before every merge and paste the result in the merge request. Protect `main` so nobody can push straight to it. Follow the interface contracts.    |
| R2  | **Requirements are unclear and TA answers come late.** We have 8 open questions (see the use cases).                                                                                                 | Medium     | Medium | Ask the TA this week. Write down our assumptions (A-1 to A-8) so the work isn't blocked. Rules live in the managers, so changing one is a small fix.                                    |
| R3  | **Scheduling suggestions (FR-04) are hard to get right, or too slow.** NFR-03 says under 2 seconds for 20 invitees, 20 rooms, 7 days and 100 events.                                                 | Medium     | High   | Start FR-04 at the very beginning of P2. Write tests for the ranking, the tie-break order and the no-result case. Add a timing test for NFR-03.                                         |
| R4  | **Undo/redo or the P3 file upgrade loses or corrupts data.** Undo has to restore the event and its room booking together, and P3 has to load a P2 file.                                              | Medium     | High   | Command pattern with a test for every undo (ADR-003). Put `formatVersion` in the file from P1 and keep a P2 sample file. Back up the old file before the first upgraded save (ADR-002). |
| R5  | **Team members run out of time.** The SENG 300 midterm is on Oct 29 and everyone has other courses.                                                                                                  | High       | Medium | Small issues with one owner each. Weekly check-in on Discord. Blockers go to the TA within 2 teaching days (brief rule). Pair up so each feature has a backup person.                   |

## Dependencies

### Between pieces of work (what must come first)

| This...                      | ...needs this done first                                     | Why                                          |
| ---------------------------- | ------------------------------------------------------------ | -------------------------------------------- |
| All coding                   | Interface contracts agreed                                   | Everyone codes against the same method names |
| All merges                   | Build fixed (Java 21, Maven Wrapper, no always-failing test) | We can't show passing tests otherwise        |
| Availability (FR-02)         | StudentManager (FR-01)                                       | Availability belongs to a student            |
| Draft events (FR-02)         | StudentManager (FR-01)                                       | Invitees must be real students               |
| Save/load (FR-03)            | Model classes and the `DataStore` interface                  | You can't save classes that don't exist yet  |
| Suggestions (FR-04)          | Rooms, availability and events (FR-01, FR-02)                | Suggestions combine all three                |
| Confirm/cancel (FR-05)       | Suggestions (FR-04)                                          | You confirm a suggestion                     |
| Responses (FR-06)            | Confirm (FR-05)                                              | Responses are for scheduled events (A-8)     |
| Undo/redo (FR-08)            | Every action that can be undone                              | Each action needs its own command            |
| P3 file upgrade (FR-09)      | A saved P2 sample file                                       | We have to upgrade a real P2 file            |
| P3 replacement plans (FR-10) | Suggestions, confirm and undo (FR-04, FR-05, FR-08)          | CR-02 reuses all three                       |

### Outside things we depend on

| Dependency                 | Used for                                         |
| -------------------------- | ------------------------------------------------ |
| Java 21 (JDK)              | Required by the brief                            |
| Maven + Maven Wrapper      | Building and testing from a clean clone (NFR-01) |
| JUnit 5                    | Unit and integration tests                       |
| Jackson (JSON library)     | Saving and loading (ADR-002)                     |
| GitLab (csgit.ucalgary.ca) | Repo, issues, merge requests                     |
| The TA                     | Answers to our open questions                    |
