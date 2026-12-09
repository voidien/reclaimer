## Tooling: GitHub CI retries a dependency download (2026-12-09, ci-download-retries)

Four restart jobs on GitHub failed today before any test ran: "Could not download gson-2.10.1.jar", about 18 s in (runs 48365978204, 48372594664, 48381613750 and 48387039644). The Gradle cache had restored, and the one buildscript jar it lacked failed to download in a runner's network blip. Gradle retries a timeout, a dropped connection, a 5xx or a 429 only a few times within about a second by default.
- `.github/workflows/build.yml`: each job (build, restart, aeronautics) adds a step after `setup-gradle` that writes `org.gradle.internal.repository.max.retries=6` and `initial.backoff=1000` (ms, doubling) as system properties into the runner's own Gradle home. Nothing local changes.
- Tests: none can make a runner's network fail. The YAML parses (js-yaml), and the next runs on `main` show the step. `tools/test_known_issues.py` reads only the "Tool tests" step, which is unchanged.
- Not seen in a client: a CI change.

## Decisions pending (for the owner)
- None.
