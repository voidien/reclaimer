## The owner's answers for the repo review (2026-11-06, start of a 7-hour stretch)
- **Scope:** review the whole repository (six read-only reviewers by area), check each finding by hand, fix the confirmed bugs in small PRs, then carry on in the project's order.
- **The four finished ship branches** (per-ship speed limit, ship history read, dust drag on ships, fast crashes): land all four, the never-run fast-crash branch after its tests and faults.
- **The Station Anchor:** a small tier of the Station Core's own code (name, id, owner, HUD list, sneak-use assembly) with its numbers: 2,000 blocks, Replicator 1.5, a 9-slot chest, plus the hold. Later tiers are more rows.
- **Design calls the review raised:** build the clear ones (such as data recipe types for the Spinner and Electrolyzer), record the rest.
- **Keys:** J was both Separate and Relic Scan; **Separate moves** to a free key, Relic Scan keeps J. **Q and E keep rolling at a Helm**, and vanilla's Drop and Inventory clicks are swallowed while piloting.
- **Big bodies through the portal on a ship:** **allowed**: riding a Sable ship through the Atmospheric Portal is a way down to Earth for a Ship- or Titan-class body, though flying in alone it stays in orbit.

## Ideas for the owner
- From the review (2026-11-06), each with why it helps:
  - **`KeyDefaultsTest`:** fails when two of our default keys share one, or one shares a vanilla in-game key; would have caught J and Q/E.
  - **One client reset point** on logout (relic marks, beacons, Leave Shell confirm, pilot state, holo caches), and a `/vrclient statics` readout of client caches, so leaks across worlds show in the headless client.
  - **`ExtensionPointsListedTest`:** compares registries, tags, chunk generators and `api.event` classes with `extension-points.md` (four rows were missing); and a unit test that fails on plain `ResourceLocation.CODEC` in `api/`.
  - **A datapack check at server start** (or a command) that resolves every id a datapack entry points to and logs dangling ones once, before a typo crashes a pulse.
  - **Fragile third-party mixins in their own non-required config**, so an addon update turns a feature off instead of stopping the game.
  - **`everyBlockThatHoldsItemsDropsThemWhenBroken`:** the twin of `StationGameTests.HOLDERS`, filling and breaking every item-holding block.
  - **One rule for dust refunds** (the Fabricator refunds past capacity, the Replicator caps it), in one shared helper.
  - **Mark an unreadable Replicator job** in the queue ("unknown item, cancel to recover").
  - **One `Ships.worldPos` / `Ships.inOwnPlot` helper** and a GameTest that puts each positional block (Backup Core, Tether Anchor, Relay) on a station: plot-versus-world mix-ups are now the commonest bug class.
  - **Listed blocks re-note themselves in `onLoad`** (Backup Core, Relay, Monolith, Pylon), so assembly, set-down and the portal can't drop or orphan a row.
  - **Debug readouts:** `core list` (each Backup Core row against what is really there), `debug clamp` (docked positions and whether they are in the station's plot), outboxes in `link status`, a speed-check counter (`/vr flight stats`).
  - **One per-player cache helper** cleared on logout and server stop, replacing scattered static maps.
  - **The sweep's `fast()` counts spin:** a long spinning ship's tips can pass through walls unswept today.
  - **Reset debug switches** (`ShipSweeper.passes`, `ShipSpeedLimit.measuring`) on server stop.
  - **A railgun restart pair** for "crate crashed beside a Catcher, Catcher then charged, reload".
  - **Seat charge after the seat is gone:** breaking the seat while linked still charges at the seat rate; decide whether it should stop.
  - **`helper/` rule:** any block lookup outside the drone's own cell checks `isLoaded` first.
  - **Probe payloads and drone cargo as raw tags**, as `BodyHost` keeps its items, so a removed mod's item waits instead of vanishing.
  - **`WindDrift` may keep Earth ships from ever sleeping**, so `ShipRestedEvent` may never fire there: a GameTest with a landed ship would settle it.
  - **A "Helm controls" client-test scene** (sit, item in hand, press Q and E).
