## Build: the jar names the commit it was built from, and the startup log says it (2026-12-01)
- **What changed:** the owner's answer to row n1201a-r-build-stamp ("Stamp the commit in the jar and the startup log, keep 0.1.0 shown"). Every jar was `void_reclaimer 0.1.0`, so no crash log or mod list could say which build it came from (known issue L74 speaks of "an older jar" nobody could name).
  - `build.gradle`: the `jar` task's manifest gains `Implementation-Commit`, the short hash with `-dirty` when tracked files had changes, or `unknown` when git can't be asked (no git, or a source zip with no `.git`). It comes from a `ValueSource` (`GitCommitStamp`, running `git describe --always --dirty --exclude=*`) wired lazily into the jar, so nothing runs git while configuring: the configuration cache keeps no copy, and a new commit or a dirty tree rebuilds only the jar. A `ValueSource` rather than `providers.exec`, because a missing git binary throws there even with `ignoreExitValue`.
  - `BuildStamp` (new, pure): reads the stamp from a manifest, with "dev" when there is no manifest or no stamp, and builds the startup line.
  - `VoidReclaimer` logs one INFO line first thing: `Void Reclaimer 0.1.0 (commit 0e214ce62)`, the version from the mod info and the commit from the mod file's manifest. The dev runs (`runClient`, `runGameTestServer`) load the mod from the classes folders, with no jar manifest, and say `(commit dev)`: the simplest way, with no generated resource that would change on every commit and make the unit tests run again.
  - The shown version stays `mod_version` 0.1.0: the jar's name and the mod list do not change.
  - `docs/toolchain.md` says all this, with how to read a jar's stamp.
- **Tests:**
  - `BuildStampTest` (unit, in `fastTest`): a stamped manifest names its commit (trimmed), none or a blank one says "dev", and the startup line's form.
  - The jar built with `tools/heavy.sh ./gradlew jar`; its manifest read `Implementation-Commit: 0e214ce62-dirty` (built on the uncommitted branch over main 0e214ce62). The first try, with `commandLine` called bare inside the exec closure, wrote `unknown`: the closure did not reach the exec spec from inside a `ValueSource`, so the spec is now passed by name.
  - Faults: 4 of 4 caught (one `tools/fault.py` chain, unit `*BuildStampTest`):
    - A blank stamp not read as "dev": `aRunWithNoStampSaysDev` fails, "expected: <dev> but was: <>".
    - The stamp not trimmed: `aStampedJarNamesItsCommit` fails, "expected: <0e214ce62-dirty> but was: < 0e214ce62-dirty >".
    - No check for a missing manifest: `aRunWithNoStampSaysDev` fails with a NullPointerException on `manifest`.
    - The startup line without "(commit ...)": `theStartupLineNamesVersionAndCommit` fails, "but was: <Void Reclaimer 0.1.0 0e214ce62>".
  - Not seen: the startup line in a real game log. The jar path (`getSecureJar().moduleDataProvider().getManifest()`) compiles and falls back to "dev" on any error, but no run loaded the built jar.
  - `./gradlew fastTest` passes.
- **Also:** the `build.gradle` comment on the Sable and Aeronautics run-time lines no longer says our code doesn't compile against them (stale since Sable's compileOnly line; n1201a-d-stale-design left it for the next `build.gradle` PR).

## Ideas for the owner
- (n1201c-ci-jar-commit) **The full CI checks the built jar names a commit:** one line in `tools/ci-local.sh` that reads `META-INF/MANIFEST.MF` from the jar and fails on a missing or "unknown" `Implementation-Commit`; the stamp fell back to "unknown" once while this was built, with nothing failing.
- (n1201c-debug-commit) **The crash report and a debug readout name the commit too**, so a bug report names its build without anyone reading the log.

## Decisions pending (for the owner)
- None.
