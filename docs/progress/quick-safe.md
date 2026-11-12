## `quick.sh safe` (i133, 2026-11-12)

- **What:** `tools/client-test/quick.sh safe` puts the test player in creative mode at the arena scene, so a client check is not lost to whatever the copied `vrtest` world was left as. `start` itself is unchanged: checks that depend on where the world left the player keep working.
- **Seen in the client:** creative, standing in the arena. The world keeps the game mode when it saves, and the row says so.
- Rows in `docs/debug-commands.md` and the `client-test` skill.

## Decisions pending (for the owner)

- **`quick.sh safe` is its own step; `start` does not run it.** The idea offered either. Default taken: a separate step, because making `start` move the player would change every existing check that relies on the saved place. Say "in start" to have `start` do it unless told `start WORLD keep`.
