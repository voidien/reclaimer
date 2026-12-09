## Tooling: GitHub CI waits out a 429 before any test (2026-12-09, ci-fetch-backoff)

`ci-download-retries` was the wrong cure: the next run (48397700515, on da3c34686) failed a fifth restart job the same way, 18 s in. Its uploaded log gives the cause: `Could not GET 'https://repo.maven.apache.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar'. Received status code 429 from server: Too Many Requests` (through the plugin portal's redirect). Maven Central rate-limits the runners' burst of downloads, and Gradle does not retry a 429.
- `.github/workflows/build.yml`: each job (build, restart, aeronautics) now runs `./gradlew help -q` after `setup-gradle`, which resolves the build script's classpath, and tries again after 20, 40, 60 and 80 s; the test's own run then finds the jars cached. Only the fetch is tried again, never a test. The retry properties of `ci-download-retries` are gone.
- Tests: none can make Maven Central answer 429. The YAML parses (js-yaml); `tools/test_known_issues.py` reads only the "Tool tests" step, which is unchanged. The next runs on `main` show the step.
- Not seen in a client: a CI change.

## Decisions pending (for the owner)
- None.
