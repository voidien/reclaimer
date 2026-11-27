## tracker-shade-near: only a block close above, or a wide roof, shades sunlight, and a shaded tracker says so (2026-11-26)

The owner's answer on row `n1126f-shaded-tracker-says-nothing` ("only a block within a few blocks overhead shades a tracker", with the note that a block hundreds of blocks away does not matter "unless it's a lot of blocks and it would create a huge shadowed area"). Replay finding 74: the launch pad's own ring, ten blocks over a Solar Tracker, took a tenth of its output, and Crushing Wheels that ask all 256 SU stood still with nothing saying why.

- **The rule** (`machine/Sunlight.lit`, `letOff`, `coveredNear`): the game takes one step off the sky light of everything under a lone block at any height. One step of shade is now let off unless a block that stops sky light stands in the `sunShadeReach` (config, 8) blocks straight above. A block close above costs a tenth as before; a lone block farther up costs nothing; a wide cover far overhead, which takes more than one step in its middle, still shades, by one step less.
- **Who follows it:** everything that reads `Sunlight.at`: both Solar Trackers, the Solar Panel, the Greenhouse and the Backup Core (my default; row `n1126h-shade-rule-for-all-sunlight`).
- **The word:** a tracker with part of its light taken says "Shaded: something stands above it" in gold under its sunlight line, in goggles and Jade (`Sunlight.shaded`). The block's own line names the eight blocks, and the Codex Machines page has one sentence.
- Tests: `SolarTrackerGameTests.onlyABlockCloseAboveOrAWideRoofShadesATracker` (open, a block at the reach, a lone block four higher with the game's light checked at 14, a 7 x 7 roof there), `SolarOutputTest.oneStepOfShadeIsLetOffUnlessSomethingStandsNearAbove`.

Client look: in world `vrtest`, goggles on, a Solar Tracker alone in deep space: goggles and Jade both read "Sunlight: 100% of full, 16 RPM and 256 SU". With a stone block 5 above: "Sunlight: 90% of full, 16 RPM and 230 SU" and under it, in gold, "Shaded: something stands above it", in both boxes, each on one line. With the stone 12 above instead: 100%, 256 SU and no Shaded line. Picture `tracker-shaded-line.png` in the replay's clips folder. The live rig in `vrfirst6` (a tracker ten under the pad's ring) was not looked at yet.

## Decisions pending (for the owner)
- The rule covers all sunlight (panel, Greenhouse, Backup Core), not the trackers alone: row `n1126h-shade-rule-for-all-sunlight`; my default is one rule for all.
