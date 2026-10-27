# Repository, Build and Tests

- **Repo:** https://csgit.ucalgary.ca/xavier.bester/sneg300-project (private GitLab repo)
- **Build:** Maven project in `final-project/`, package `com.team9`
- **Tests:** JUnit 5, run by the Maven Surefire plugin. Reports are copied to `docs/test-report/`
- **Workflow:** one feature branch per task, a merge request for every change, and approval from a teammate (not the author) before merging
- **CI:** not used (optional in the brief)

## Still to fix before the P1 release

- `pom.xml` targets Java 17, but the brief requires Java 21
- Add the Maven Wrapper (`mvnw`), so the build runs from a clean clone (NFR-01)
- Remove `SanityTest.failTest()`. It always fails, so `mvn package` stops
- Mark the JUnit dependency as `<scope>test</scope>`
- Protect `main` on GitLab so nobody can push straight to it
