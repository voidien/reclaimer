## CC: `setMode` and `getModes` on the Holo Projector (approved idea i167, 2026-11-12)

A program can now choose any registered Holo Projector mode, an addon's too, the way `setSource` chooses a readout. Only the peripheral changed (`compat/cc/HoloPeripheral`): no saved data, no packet, nothing in `display/`.

- **`getModes()`**: every id in `void_reclaimer:holo_mode`, by the names `getMode()` gives (ours bare, an addon's by its whole id), sorted.
- **`setMode(mode[, subject])`**: a bare id means ours. A mode that is not registered is refused (`false, "unknown_mode"`), so a program cannot put a projector into the kept-and-does-nothing state of a removed addon's mode.
  - **An addon's mode** goes through `HoloProjector.show(mode, subject)`, the same call an addon's own code makes: the subject is handed over as it is and the mode's refresh runs at once. A subject longer than 256 characters is refused (`"bad_subject"`): it is saved with the block and sent to every client.
  - **Ours are set up as their own functions set them**: `"model"` needs a model id (`setModel`'s rule), `"globe"` a globe's name (`"unknown_globe"` otherwise), `"map"` takes `"network"` or nothing, and `"text"`, `"readout"`, `"body"` and `"ship"` take no subject (one given is dropped). `"readout"` keeps the chosen source and composes at once; `"text"` starts empty.
- `docs/CC_PERIPHERALS.md` has both rows; `docs/design/plans.md` ("Modes") and the `holo_mode` row of `docs/design/extension-points.md` say a program can choose one. The idea's line is gone from `docs/approved-ideas.md`.

**Tests:** `CCPeripheralGameTests.theHoloProjectorIsAPeripheral` (main): both functions are on the block; `getModes()` is the seven built-ins and the GameTest pack's `void_reclaimer_test:tally`; `setMode` for that mode with a subject (the mode, the subject and the first refresh's line), an unregistered id, a bare `tally`, a subject of 257 characters and of 256; each built-in with a good and a bad subject, by a bare and a whole id; the four with no subject drop one given.

**Seen to fail:** 9 of 9 faults caught (`tools/fault.py`): an unregistered mode taken; the subject not handed to an addon's mode; a subject kept by one of ours; the length limit off by one; `model` with no id taken; `globe` not checked; `map network` showing a plain map; `map` with any subject taken; `getModes` giving whole ids.

**Still owed in the game:** a real computer calling `setMode` (no addon mode exists outside the GameTest pack, so `setMode("globe", "earth")` and `getModes()` are what a player can try).

## Decisions pending (for the owner)
- **`getModes()` gives the names `getMode()` gives** (`"text"`, not `"void_reclaimer:text"`), so `setMode(getMode())` and a loop over `getModes()` read alike. `getSources()` gives whole ids. Default taken: match `getMode()`. Say if both lists should be whole ids.
- **A built-in mode chosen by `setMode` is checked as its own function checks it**, and is not put through raw. Default taken: checked, since `setMode("globe", "mars")` straight through would show a globe that is none. Say if `setMode` should refuse the built-ins and leave them to their own functions.
- **256 characters for an addon mode's subject.** Default taken: a constant in the peripheral (`HoloPeripheral.MAX_SUBJECT`); the API's `show` has no limit of its own. Say if it should be config, or a limit in `show` for every caller.

## Ideas for the owner
- **`getSubject()`**: a program can set a mode's subject and cannot read it back (`getModel()` reads it only for a model).
- **A limit on the subject in `HoloProjector.show` itself**, so an addon's own code and the debug command (i179) cannot save a huge string either.
- **A mode's own check of its subject**: `HoloMode` could carry a predicate, so `setMode("addon:radar", "sideways")` could answer `bad_subject` from the addon, as ours do.
