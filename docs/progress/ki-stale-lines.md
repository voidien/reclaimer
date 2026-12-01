## Known issues: three lines read again against the code (2026-12-01)
- From a read-only triage of the open list on main 2a2d204c7, for this stretch's known-issue sweep; the fixes it picked are their own branches.
- **L116** (Mag Clamp test gaps): "`lock()` reads no `heldAboard`, so it makes a second joint on the pair" read like a bug. It is the normal two-clamp case: `ship/MagClamps` keeps a set of clamps per ship and only the pull reads `heldAboard`. The line now calls it a test gap.
- **L88**: its first half, a parked vessel that moves walks its thrusters every tick, is meant: the parking hold is braking it with them, and only a vessel at rest skips the walk (`HelmBlockEntity`'s tick). What is left, Ctrl+Z beside other mods' Ctrl bindings, needs a run, so the line moved to "Still to look at in a running game".
- **L34**: its own test (`aMechAnAddonWontLetBeHeldStaysOnItsThrustersOnAWall`) shows nothing is stuck; only a look in a client is left, so it moved there too.
- The count stays 152: 147 issues and 5 things to look at in a running game.
- Not seen in a client: docs only, no player text.

## Ideas for the owner
- (n1201c-tickcost-all-handlers) **`debug tickcost` covers the other ~45 tick handlers** (Links, Signal, Stations, Holds, DustSpills, DriftingRocks and more), three lines each or one shared wrapper, and block-entity tickers, which no handler timing reaches today. (From `vrtickcost`, merged b387d3586, whose note went in without its ideas.)
- (n1201c-bench-reads-tickcost) **The bench cases read `TickCost`'s numbers** (the audit's many loose items, 200 relays, 20 ghosted ships), so a bench reports each handler's cost and not only the whole tick. (From `vrtickcost` too.)
- (n1201c-portal-tilted-helper) **A `ShipPortalGameTests` helper that crosses a tilted ship with crew at given spots**: tilted crossings with standing crew had no test at all (from the triage).
- The triage's other three ideas are rows on the Running page already: a kind line in each known-issue file (n1130y-ki-waits-line), the oldest checks first (n1130y-ki-checked-age), and ShipFrame's speed beside Sable's in a debug readout (n1130y-debug-frame).

## Decisions pending (for the owner)
- None. (`vrtickcost`'s command name, decided alone and in its own note, is Running page row n1201c-da-tickcost-name.)
