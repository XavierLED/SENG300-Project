The combined documentation for the project.

The following files need to be present within this directory:
1. requirements.pdf - requirements, use cases and acceptance scenarios
2. design.pdf - class diagram, architecture decisions (ADRs) and design patterns
3. plan.pdf - iteration plan, roles and risks
4. traceability.csv - each requirement linked to its scenario, issue, code, tests and status
5. test-report/ - test results and coverage, generated from the tagged release
6. release.txt - the release tag and commit

Added in P2:
7. pattern_catalogue.pdf - each design pattern: the problem, participants and source files, benefits,
   costs, a simpler alternative, a small diagram, and the tests that show the behavior
   (Command for undo/redo, Strategy for the room rules). Updated in P3 for closures and replacement plans.
8. changelog.md - delivered features, resolved defects and design changes, with pull request links

New in P3:
9. user_guide.pdf - how to build, run and use CampusPlan, including room closures, replacement plans,
   saving, older (P2) files, and what each message means
10. change_impact.pdf - the two change requests (CR-01 closures and file upgrade, CR-02 replacement plans),
    what they touched, revised acceptance criteria, the migration approach and the revised ADR-002
11. final_retrospective.pdf - what went well, what did not, lessons and actions for the whole project
12. known_issues.csv - known defects and limitations, each with severity, workaround and planned fix

Also in the repository root: `attribution.md`

## Running the application

From `./final-project/` (Java 21):

    ./mvnw clean test
    ./mvnw -q compile org.codehaus.mojo:exec-maven-plugin:3.1.0:java -Dexec.mainClass=com.team9.Main

The packaged jar does not bundle its libraries, so use the exec command above (known issue KI-01).
Start the program from `final-project/` so `data/` and `sample-data/` are found. Saved data goes to
`data/campusplan.json`. To reset, close the program and delete that file. Sample data loads only into an
empty program. Older (P2) files are upgraded on load and the original is kept as `*.v1.bak`.

## Updating the test report

Run these from `./final-project/` on the commit tagged for the release:

    ./mvnw clean test
    mkdir -p ../docs/test-report
    cp -r ./target/surefire-reports/* ../docs/test-report/
    cp -r ./target/site/jacoco ../docs/test-report/coverage
