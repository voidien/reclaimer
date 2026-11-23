## Twenty-one known issues the code has moved under, read against today's code (2026-11-23, `known-issues-recheck2`)
Second step of the known-issues sweep of `docs/known-issues.md` (after `known-issues-recheck`, which read the seven "not rechecked" lines). Nothing in the game changed.

A throwaway script (not committed) matched each line of the file to the source files it names and listed the commits on `main` since the line's last date that touched them. Of about 300 lines, 29 had any commit behind them, and 21 of those were open lines (the others are in "Fixed since", or accepted). A read-only agent was asked what the code does today for each, and what the listed commits changed, not whether the line is right. Two of its changes were read again here before they went in (`Socket.required`'s only reads: the codec's getter and `BuiltinBodies` line 186; the two defaults `ConfigStale` gained, `dockReach` and `dockMostSpeed`, in `Config`).

- **Still so, 14 lines (dated, text kept):** the Dust Sensor's per-frame cloud lookup; a cancelled `BodyHoldEvent.Enter` (untested in the game); held mobs on ladders; the lean step, its untested `worldSweep`, the many-mobs cost and the sneak edge stop; a ship landing beside a walker in the world frame; a parked big body's one small entity box; its boxes built five times a tick; a parked body let go with its thrusters off; items and crates in a gravity field past 64 blocks; a hold made again in mid-air; the in-a-block screen of a held body; the Blueprint Printer on a vessel; a shell's wreck rebuilt from its outbox; the one-row action bar at 320 x 240. Each now ends "Checked 2026-11-23, still so." before its source tag.
- **Still so in the code, part not shown by it or still open, 5 lines (noted):** the pilot HUD and parked-vessel line (Ctrl+Z needs a run), the station split (which part Sable keeps is Sable's choice), a Backup Core on a vessel that docks away offline (whether the block reaches `onRemove` is Sable's side), and the ghosts line (the Sable split). `tools/fault.py`'s missed fault in a chain: none of the commits since 2026-11-19 is about it, so it stays open.
- **Changed, 2 lines (rewritten):** `Socket.required` is no longer read nowhere: the colossus-arms PR (a5707a128) copies it into a new `Socket` in `BuiltinBodies`, and the codec writes it, but nothing acts on it. The config-stale line listed three old defaults; `ConfigStale.changed` has two more since the dock numbers of 2026-11-21 (`dockReach`, `dockMostSpeed`), now named.
- **Gone: none.** No line was deleted.

The finder matches by file name only, which is why it did not list the `Socket.required` line for its new read in another file; the idea `t1123b-ki-stale-lines` (in `known-issues-recheck`) would do better to match the symbols a line quotes as well.

Seen to fail: nothing to fail, docs only.

Client look: not applicable, nothing built.

## Ideas for the owner
From the agent's read; none built (the first two change what the code does, the third and fourth are tests whose shape wants a call):
- (t1123b-parked-boxes-once) **Build a parked body's boxes once a tick.** `Holds.bigBody` builds them anew at each of its five calls a tick for one parked body (the known issue "A parked body's boxes are built several times a tick"); keeping them on the `Hold`, keyed by the tick, the feet and the yaw, would close it. Hot path in `space/hold`, so not built without a yes.
- (t1123b-world-sweep-test) **A GameTest of a step of world blocks beside a deck.** Taking `step` out of `Holds.worldSweep` fails no test today (`HeldWorldGameTests` only steps in the world frame, where `worldNear` is empty); one with a step beside a turned deck would cover the known issue "Leaning over 40 degrees toward a step".
- (t1123b-config-stale-pair) **A test pairing each changed default with `ConfigStale`.** It would hold a snapshot of the defaults and fail when one changes with no `ConfigStale.changed` entry, so the file of old defaults and the known-issues line stay in step without anyone remembering. The snapshot is a file to keep current, so the owner's call.
