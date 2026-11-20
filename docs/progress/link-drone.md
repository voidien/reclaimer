## `link drone <player>`: the drone tags the link keeps beside the live drone (2026-11-19)

The approved idea `n1117e-link-drone-readout` (the owner, 2026-11-19, the ideas page). A taken-over drone's tag (number, stack, battery, job, place) was only seen by reading the player file; the drone takeover's review found three bugs that this would have shown at a glance.

- `link drone <player>` (`debug/DroneTagReadout`): the drone tag the link took while a drone is flown; then for each drone row its number, place and whether it is flown, its outbox's tag if it has one, and the live drone where the row's level has it loaded. Each tag and the live drone read as the same five things (link number, stack, battery, job, place), so a copy that disagrees with the drone shows. A stack the drone can't read shows by id. Read only: nothing is loaded for it. With no drone: "No helper drone in the link state."
- Tests: unit test `DroneTagReadoutTest` (a saved drone's five things, and a tag without them reading as a drone's defaults); GameTest `DroneTakeoverGameTests.linkDroneShowsTheTagsTheLinkKeepsBesideTheLiveDrone` runs the command with no drone, flying one (the tag taken, its row, no live drone) and after the wake (its row, its outbox's tag and the live drone, each at link 1 with the same stack, battery and job).
- Seen to fail: 5 of 5 faults caught (`tools/fault.py`): the live drone's number off by one, the row's "flown now" left off, the outbox line left out (by the GameTest), a saved tag's number read as 0, a tag with no battery read as empty (by the unit test).
- Not seen in a client: chat lines only, their text checked by the tests.
- Docs: `docs/debug-commands.md` (`link drone`); `docs/approved-ideas.md` drops the row.
