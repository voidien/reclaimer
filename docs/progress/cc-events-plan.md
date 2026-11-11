## Decisions pending (for the owner)
- **CC events: names start `vr_`** (`vr_fabricator_done`, `vr_docked`). The plan for CC item 1 needs a naming rule before the first event ships, because scripts will be written against the names. Default taken in the plan only (no code yet): the short prefix `vr_`, so an event of ours cannot clash with another mod's and a script can tell ours at a glance. The alternatives: no prefix, as CC's own events have (`modem_message`); or the full `void_reclaimer_`.
- **CC item 1 is still plan only.** The track says "do not start on code" (2026-11-08). The plan is written and split into eight small PRs; say the word and the first (the Fabricator's events) can start.

## Ideas for the owner
- **Docking and the Relay going dark have no event of ours** (`api.event` has none for either), though both are moments an addon would want. The CC plan adds one for each as the first half of that block's PR; they would be worth having even without CC.

## Docs: the plan for CC computer events (CC track, item 1)
- Plan only, no code: `docs/design/ships-and-stations.md`, "CC: Tweaked track", item 1.
- **The finding:** all 25 of our peripherals are CC generic sources, which are never told what computers are attached, so none can queue an event. A block that sends events has to become a real `IPeripheral` through CC's block capability (as the five door and anchor peripherals already are), keeping its type name and functions.
- The plan gives: the three shared classes (`AttachedComputers`, `EventPeripheral`, `CCEventBridge`), the event's shape, a table of 20 CC events with the event of ours each comes from, the order of eight PRs, the tests, and two things to check in the first PR.
- Checked against CC: Tweaked 1.120.2's API sources (`GenericSource`, `LuaFunction`, `IPeripheral`, `AttachedComputerSet`), not from memory.
