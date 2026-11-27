## debug-blocks-box: `debug blocks <from> <to>` lists every block in a box (2026-11-27)

The owner's yes at the briefing of 2026-11-27. In the replay a hand-built rig could be read only one cell and one command at a time: 330 cells took four and a half minutes, and only block entities showed, so a Mixer was set on a rock nobody knew was there.

- `debug/BlocksReadout`: `debug blocks <from> <to>` prints every block that is not air, in x, y, z order: place, id, state, and the saved `Speed` of a block entity that has one (every Create kinetic block). Reads only.
- At most 32,768 cells; over 150 blocks it prints the count of each block, most first; an unloaded box is refused.
- Tests: `BlocksReadoutTest` (the words), `BlocksReadoutGameTests` (a plain block, a log with its axis, a Create shaft with its speed, a block outside the box left out).
- `docs/debug-commands.md`: the row.

Client look: in a copy of the save, `/void_reclaimer debug blocks 1721 -281 -3748 1731 -276 -3744` listed the graphite line in one command: the belt's five blocks at -16, both Crushing Wheels at 16 and -16, the Press, the Andesite Belt Funnel with `shape=retracted`, the chest, and the plain rocks the old scan missed (a Basin, a Heater and a Deployer under the crusher among them).

Faults caught: 2 of 2 (the saved speed not read: "the shaft with its state and its speed"; the sort taken out: the list's order).

Known issues: none.
