## Replay vrfirst6: the hands-free payload line stands and runs, a rig with gives (2026-11-26, `replay-1126f`)
Docs only. The owner's briefing answer of 2026-11-26 10:25 ("Rig with gives": build the whole line now, missing machines by command, each logged, see it run, record clips). The log is in the Omen's `run/p19-notes.md` ("2026-11-26 midday").

- **It ran.** One Micro-Alloy Sheet clicked onto the belt's start came out as a Swarm Satellite Payload, went through the funnel into the launch ring, on to the Launch Controller, and was launched about 75 s later with no hand on the line (`launches` 1 to 2). Three sheets clicked on as one stack were taken one at a time and launched 20 s apart (`launches` 5; the objective reads "Dense Swarm 5 / 51 satellites (tier 2)"). The ring passing a payload on to the controller was seen for the first time in the replay. Clips: `rig-payload-line-first-sheet.mp4`, `rig-payload-line-three-sheets.mp4` in `~/Videos/void-reclaimer-replay-2026-11-25/`.
- **Where:** west of the pad, as the `payload_line` scene has it: the belt at y -269 (one below the pad), x 1692..1709, z -3753, running east at the ring block 1710 -268 -3753; the machines at y -267.
- **A check, not play (by command):** the 17 blocks of the machine row (set with `/setblock`, not given and hand-set: a Deployer must be set from below to face down, and a row of 17 by scripted hand would not have fitted the stretch; row n1126d-rig-set-by-command asks), two more Solar Trackers at the head, the belt's two Shafts, the belt's tracker and its pair of Cogwheels; and the gives: the Deployers' parts (4 each), two Liquid Silicon Buckets, four Micro-Alloy Sheets.
- **By hand, in play:** the Mechanical Belt (a click on each Shaft, 17 blocks apart, first try), the Andesite Funnel on the ring block's outer face over the belt's last block, every Deployer's part, both Spouts' buckets, the sheets.
- **Finding 70:** the scene's one Solar Tracker at the head does not turn the first section: 6 Deployers and 2 presses ask 640 SU at 16 RPM against its 256. Three trackers did (768). The sections after the Spouts are fine on one each.
- **Finding 71:** a Solar Tracker turns one way only, and on the belt's shaft it ran the belt west, away from the ring; a rock laid on it rode back and was held under an empty Deployer. A pair of Cogwheels between tracker and shaft turned it round.
- **Finding 72:** a Deployer takes its part only by a click on the face its hand comes out of (Create's rule); a click on its side does nothing and says nothing.
- **Not explained:** a Solar Tracker could not be sneak-set against the belt's start. Flying, Shift is thrust-down and the Mech sank 8 blocks in two seconds; with the thrusters off by debug command the click still set nothing.
- **Fixes seen in the client this stretch:** the Tractor Beam (`beam-no-place`, baa12588b): in a copy of the save with every pack slot full but the hand, a Depot drop drawn in stayed out at the body, "PACK FULL" showed and nothing was set down; with one pack slot emptied it landed there, not in the hand (`beam-pack-full.png`).
- **What stands:** the line whole, every Deployer and Spout empty (four payloads made). The save from before the rig is `run/vrfirst6-bak-1126c`, after it `run/vrfirst6-bak-1126d`.

## Known issues
- The payload line's scene shows one Solar Tracker at the head of a section of eight machines that asks 640 SU; one gives 256 (replay finding 70).
- A Solar Tracker turns one way only: a belt on its shaft may run the wrong way, and only a gear pair turns it (replay finding 71).
- A block could not be sneak-set against a belt, flying (the Mech sinks) or with the thrusters off (cause not known; `replay-1126f`).

## Ideas for the owner
- (n1126d-head-tracker-short) **The payload line's scene shows and says three trackers at its head.**
- (n1126d-belt-runs-one-way) **The scene's belt is driven by a real tracker through a pair of Cogwheels, with a sentence saying why.**
- (n1126d-deployer-hand-face) **A Machines page line: a Deployer takes its part only on its hand's face.**

## Decisions pending (for the owner)
- (n1126d-rig-set-by-command) The rig's machine row was set by command, not given and hand-set. Default taken: leave it, the rig ran. The other way: build the row again by hand from the kept save.
- (n1126d-sneak-place-on-belt) A block could not be sneak-set against a belt. Default: find the cause next stretch.
