## 2026-12-25: A look script can place a block by hand (look-place)

- **`look_place ITEM X Y Z [FACE]`** in `tools/client-test/look_lib.sh`: puts the item in the hand and clicks the block it stands against through `debug use`, so it lands at X Y Z as a player sets it down. `/setblock` skips joining and turning: a look at six joined screens showed six pictures and passed for a fault of the block (the crew cabin look, 2026-12-25). A test helper, built under the owner's standing yes; no game code.
- Listed in `docs/debug-commands.md` beside `look_scene`.

Tests: `tools/test_look_lib.sh` has ten new checks (each of the six faces, the default, a refused use, a bad face, a broken coordinate).

Seen to fail: the up face clicking the block itself, a refused use passing, and the hand left full each failed their check.

Not seen in a client: the helper itself; the same commands by hand placed the joined screens in the crew cabin look. Next: the looks of the deco families can use it.
