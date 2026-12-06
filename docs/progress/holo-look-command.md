## Debug: /void_reclaimer holo <pos> look <block> <source> (2026-12-05, holo-look-command)
- The owner's yes (2026-12-05 evening briefing, idea `n1205c-idea-holo-look-command`): one command sets up a readout's client look. `holo <pos> look <block> <source>` puts a Holo Projector at `<pos>` showing `<source>`, the block two east of it with the readout pinned to it, and the player six south of them, facing north at both (`command/HoloCommand.look`, its set-up `HoloCommand.setUp`). Refused, before anything is placed, when the projector's, the block's or the standing place is not loaded (the readouts-gravity look placed blocks into unloaded chunks), and when the pin is refused (`holo.sourceRange` under 2). Listed in `docs/debug-commands.md`, Holo Projector.
- **Tests:** `HoloGameTests.theHoloLookCommandSetsUpAPinnedReadout`: the projector, the block two east, the pin and the source. Faults: 2 of 2 caught (no pin; the block three east).
- Left: the block is placed bare: a machine that needs power to show its running lines needs it given (a Gravity Generator dark until it has FE).
- Left: the command does not switch the client to photo mode; `/vrphoto` and `/vrphoto focus` still do that.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205d-da-holo-look-command-1: the layout is fixed (block two east, the player six south facing north), not given as arguments. Why: one look every readout PR shares, and a command short enough to type; `pin` and the vanilla `tp` move either afterwards.
- Decided alone, yours to undo: n1205d-da-holo-look-command-2: the command replaces whatever stood at the two places. Why: a debug set-up in deep space, where those places are almost always empty; checking first would only refuse.
