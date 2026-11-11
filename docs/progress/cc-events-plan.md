## Decisions pending (for the owner)
- **CC events: names start `vr_`** (`vr_fabricator_done`, `vr_docked`). The plan for CC item 1 needs a naming rule before the first event ships, because scripts will be written against the names. Default taken in the plan only (no code yet): the short prefix `vr_`, so an event of ours cannot clash with another mod's and a script can tell ours at a glance. The alternatives: no prefix, as CC's own events have (`modem_message`); or the full `void_reclaimer_`.

- **CC events: a script calls `listen()` once.** `local f = peripheral.wrap("left"); f.listen(); local _, side, recipe = os.pullEvent("vr_fabricator_done")`. Default taken: this, because it keeps every function a block has today. The alternative: events with no `listen()`, at the cost of CC's built-in inventory, energy and tank functions on those blocks (or writing those again ourselves).

## Ideas for the owner
- **Docking and the Relay going dark have no event of ours** (`api.event` has none for either), though both are moments an addon would want. The CC plan adds one for each as the first half of that block's PR; they would be worth having even without CC.

## Docs: the plan for CC computer events (CC track, item 1)
- Plan only, no code in this PR (the owner's yes to building the track came on 2026-11-11, the page's row n1111j-cc-code, after it was written): `docs/design/ships-and-stations.md`, "CC: Tweaked track", item 1.
- **The finding:** all 25 of our peripherals are CC generic sources, which are never told what computers are attached, so none can queue an event. A real `IPeripheral` would be told, but it replaces the generic peripheral whole, CC's built-in `inventory`, `energy_storage` and `fluid_storage` functions included, which seven of the event blocks have today. So the sources stay and each event block gains `listen()` and `stopListening()`; a detached computer is dropped when the next event finds it gone.
- The plan gives: the shared classes (`ListeningComputers`, `CCEventBridge`), the event's shape, a table of 20 CC events with the event of ours each comes from, the order of eight PRs, the tests, and what the first PR has to prove.
- Checked against CC: Tweaked 1.120.2's API sources (`GenericSource`, `LuaFunction`, `IPeripheral`, `AttachedComputerSet`), not from memory.
