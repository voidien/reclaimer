## An idea for the verify stamp (2026-11-25, `verify-stamp-idea`)
The idea below came out of the kept-items ship that was refused after a full verify (`verify-stamp-note`). Docs only.

## Ideas for the owner
- (t1125f-verify-not-stamped-line) **`tools/verify.sh` could say when it does not stamp.** A verify of a tree with uncommitted changes under `src`, `tools`, `.github`, `build.gradle` or `gradle.properties` passes in silence and records nothing, and `tools/ship.sh` finds out only at the end ("has not passed tools/verify.sh here"), after a whole 14-minute run. An `else` printing "not stamped: uncommitted changes in ..." next to "done in Ns" (and the ship stopping early on a dirty tree before it runs the verify) would have saved the run. A small tools change; not built.
