## Tooling: look-jade-state, a look leaves Jade's panel as it found it (2026-12-20)
The known issue `look-scene-camera`: `look_goggles off` (and `look_scene`, which calls it) hid Jade's panel by pressing its show-overlay key, a toggle, so a look that started with the panel already hidden turned it on for its shots.

- `tools/client-test/look_lib.sh`: `look_jade_shown` reads Jade's saved config (`LOOK_JADE_JSON`, else `run/config/jade/jade.json`; Jade's toggle saves it, read in its `JadeClient` key handling): the panel shows unless `general.displayTooltip` is false, and the key does anything only in the `TOGGLE` display mode. `look_goggles off` presses the key only when the panel shows; `on` presses it back only if `off` did, as before. No file is Jade's default, shown.
- `tools/verify.sh` runs the new `tools/test_look_goggles.py` when `look_lib` changes, and `tools/test_quick_ccrun.py` when `cc_text.py` changes too (missed by `ccrun-drawing-chars`).

Tests: `tools/test_look_goggles.py` (a shown panel pressed off and back on with the goggle lines hidden; a hidden panel left alone; no file pressed as shown; a mode with no toggle pressed nothing).

Faults caught (`tools/fault.py`, 3 of 3, `tool python3 tools/test_look_goggles.py`): the key pressed whatever the file says; the display mode not read; no file read as hidden.

Not seen in a client: the test runs `look_goggles` against a stand-in `quick.sh`; that Jade saves its toggle to `jade.json` was read from its `JadeClient` (`JsonConfig.save` after `setDisplayTooltip`), not watched.

Known issues: none.

## Decisions pending (for the owner)
- (n1220a-da-look-jade-state) `look_goggles off` presses Jade's toggle only while `jade.json` says the panel shows, so a look leaves it as it found it (`look-jade-state`).
