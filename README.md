The combined documentation for the project.

The following files need to be present within this directory:
1. requirements.pdf - requirements, use cases and acceptance scenarios
2. design.pdf - class diagram, architecture decisions (ADRs) and design patterns
3. plan.pdf - iteration plan, roles and risks
4. traceability.csv - each requirement linked to its scenario, issue, code, tests and status
5. test-report/ - test results and coverage, generated from the tagged release
6. release.txt - the release tag and commit

New in P2:
7. pattern_catalogue.pdf - each design pattern: the problem, participants and source files, benefits,
   costs, a simpler alternative, a small diagram, and the tests that show the behavior
   (Command for undo/redo, Strategy for the room rules)
8. changelog.md - delivered features, resolved defects and design changes, with pull request links

## Updating the test report

Run these from `./final-project/` on the commit tagged for the release:

    ./mvnw clean test
    mkdir -p ../docs/test-report
    cp -r ./target/surefire-reports/* ../docs/test-report/
    cp -r ./target/site/jacoco ../docs/test-report/coverage

## Release checklist

- `traceability.csv` has rows for every delivered requirement, and statuses match the latest test run.
- `release.txt` names the tag (`p2`) and the commit it points to.
- `changelog.md` has no TODO lines left.
- The sample P2 data file is kept (the P3 migration test needs it).
