## Modular body PR 1a: which body docks into which, as chassis data (2026-11-19)

Build order step 8, the modular body, first PR. The Modular Body page was answered on 2026-11-19, all 16 rows as recommended (`n1119k-body-*`). Its row `n1119k-body-pairs` says: pairs are named per frame in datapacks, a Drone docks into a Mech, and a Mech docks into a Frigate, Shuttle or Titan. The plan's PR 1 (the saved docked body and the pure rules) is split in two. This part has no saved data. PR 1b adds the docked body to the body's save, with the reviewer and a full CI after it.

- `api/body/Chassis` gains a tenth field, `docks`: the chassis of the smaller bodies that may dock into a body on this one as its core. In a chassis file it is an optional list of chassis ids, none by default, so existing files and addons' chassis read as before. A bare id is ours, and an id no chassis has is kept and matches nothing.
- The old nine-field constructor still works and takes none.
- New `withDocks` and `takes`. Every `with...` keeps the pairs.
- Built-ins (`BuiltinBodies`, regenerated chassis files): the Mech takes the Drone. The Frigate (`ship`), the Shuttle and the Titan take the Mech.
- Unit test `ChassisDocksTest` (4) checks:
  - the built-in pairs;
  - that a Frigate does not take a Drone straight away;
  - the round trip;
  - that a file with no `docks` key takes none, and that a Drone writes no key;
  - that a bare id is ours and an unknown one is kept;
  - that the old constructor takes none.
- Docs:
  - `docs/design/body.md`: a new "Modular body: docking" with the page's answers, the PR plan and the traps PR 1b must mind;
  - the `void_reclaimer:chassis` row in `docs/design/extension-points.md`.

Seen to fail (`tools/fault.py`, 3 of 3 caught):
- the Mech's pair left out: "void_reclaimer:mech ==> expected: <[...drone]> but was: <[]>";
- `takes` true for any chassis with pairs: "a Drone docks into a Mech, not straight into a Frigate";
- `docks` a required key: "no docks key for a chassis that takes none, so existing files stay as they are".

Not seen in a client: data only, with nothing a player sees or does yet.
