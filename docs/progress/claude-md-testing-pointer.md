## Docs: CLAUDE.md's "Testing" becomes a pointer (2026-12-11, claude-md-testing-pointer)

- The owner asked (2026-12-11, after `/fit suggest`) to act on the context savings that fit how the project is built. `CLAUDE.md`'s "Testing" section keeps its heading (cited by `tools/fault.py`) and the GameTest-skill trigger, and points at `docs/testing.md`, where its five lines now sit word for word under "Unit tests". It frees about 500 characters of `CLAUDE.md`, which had 271 left under its 27,000 cap (`ContextSizeTest`).
- The rest of the `/fit` advice, outside the repo: hookify off for this project (the owner), the old root text dumps kept out of searches through `.git/info/exclude` (not deleted), and the memory index pruned (two wrong entries gone, 16 finished-stretch lines moved to the older index).
- Known issues: none. Not seen in a client: docs only.

## Decisions pending (for the owner)
- None.
