## Tools: `tools/gametest.sh --chunk-saves`
- `tools/gametest.sh --chunk-saves main|aero [filter]` (or `VR_CHUNK_SAVES=1`) runs a suite with real chunk saves and a real stop, as CI does (`-PgametestChunkSaves`). It keeps the script's cleanup of the entities, forced chunks and level attachments that a run leaves in the world.
- Why: on 2026-11-07 a bare `./gradlew runGameTestServer -PgametestChunkSaves`, run while reviewing i026, kept an earlier run's dropped item in the world. `ShowcaseBuilderGameTests.anExhibitBuildsIdleAndTheSameTwice` then failed ("1 items lie about") on every run, with no bug behind it. It passes with the cleanup. This came from the review's ideas, and the owner said to go ahead (2026-11-07).
- Checked: `tools/gametest.sh --chunk-saves main anExhibitBuildsIdleAndTheSameTwice` passed, and 15 region files were written during the run, so saves were on.
- Docs: `docs/debug-commands.md` (a new row), `docs/testing.md`.
