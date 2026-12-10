## Known issue: dev runs never load Sodium (ki-dev-sodium)

2026-12-10, docs. Found by `framecost-sodium-line` (96c3b4ae2): Sodium's Modrinth jar is a launch-service wrapper and FML drops the real mod nested in it, so dev runs and the test client have never run Sodium, though `CLAUDE.md` and `docs/toolchain.md` say they always do.

## What was built
- `docs/known-issues/dev-runs-no-sodium.md`, under "Tests and tools", and `docs/known-issues.md` built again.

## Decisions pending (for the owner)
- (Question: tools; row `n1210n-q-dev-sodium`.) Whether to make dev runs load Sodium (unpack the nested mod and its Fabric API jars into `localRuntime`, then a round of client looks). Until then: unchanged, the framecost report says Sodium is not loaded.

Not seen in a client: a docs change.
