## Replay of 2026-11-25, late evening: the High-Efficiency Solar Cell and the Starship milestone (2026-11-25, `replay-1125d`)
The last 45 minutes of the Omen's stretch of 2026-11-25 (20:50 to 21:17), after the note `replay-1125c` was shipped: survival world `vrfirst6` played on, by a player's means, with my checks named as checks. Docs only: nothing in the game was changed. The full log is `run/p19-notes.md` in the client worktree, under "### 20:50" and "### 21:12". This note corrects `replay-1125c`, which says the Deployer was two andesite short.
- **Where it stands: the STARSHIP milestone is reached (21:17).** The HIGH-EFFICIENCY SOLAR CELL was made at 21:16 and taken; the game said "Log: The Starship. +64 new designs." and the objective now reads "First Launches, 0 / 1 satellite (tier 1)". Shot: `build/client-shots/cell-1125d.png`. The Mech is free at 1724.2 -281.4 -3741.4 with the cell in the pack.
- **Andesite from outside the rock: six in three minutes.** Hovering free 4 blocks west of the andesite rock (never held), the Harvester reached six andesite on its outer face, one 4 second hold each, and the Tractor Beam drew all six in. The hollow, which took the Mech twice and gave three andesite in 30 minutes, is never needed. A player who sees the hollow first learns that the hard way.
- **Made:** Andesite Casing, the Deployer, Copper Casing, the Spout, a Bucket, three Cogwheels. A Bucket on the Basin took the Liquid Silicon; poured into the Spout over an empty Depot it cast the QUARTZ WAFER (21:05; 250 mB used, 750 mB stayed in the Spout). Carbon Thread used on the Deployer over the wafer gave the cell within 6 seconds, through one empty cell between the Deployer and the Depot.
- **Finding 54: a Deployer faces the player who sets it, so over a Depot it must be set from underneath.** Clicked from above it faced up, twice; holding Shift did not turn it round. Set from below, looking up, it faced down. On the ground nobody stands under a Depot; in zero-G it is the only way I found, and nothing says so. Each wrong try cost a 4 second Harvester hold and a draw with the beam.
- **The Mechanical Press was lost a second time** to a flying drop (finding 50): mined to make room for the Spout, its drop was not found by the beam. Row `n1125d-drops-fly-ten-blocks` already asks.
- **The Fabricator's output waited unseen behind a full pack again** (Dried Kelp; the T14's "PACK FULL" build, `n1125b-full-pack-cue`, is coded and parked).
- **A Depot gives its item only from its top face too:** an empty hand on its east face took nothing (the "top face" word, `n1125b-depot-top-word`, was answered Later).
- **My aim, not the game:** the Spout once landed on the Depot's side and two cogs on the Spout; a click lands on what the crosshair meets first.
- **Checks that were not play:** reads by `/execute if block` and `/data get` as my eyes. No `/tp`, no `/setblock` in these sittings.
- Not seen in a client: nothing was built. Client look: the whole note is a client replay.

## Ideas for the owner
- (n1125e-deployer-faces-you) **Say which way a Deployer will face, or let Shift turn it.** In the Journal's machine page or the Deployer's tooltip: "faces you when set; set it from the far side of what it should work on". Words only. Not built.

## Decisions pending (for the owner)
- None new. The next leg is First Launches (one tier 1 satellite).
