## After the lattice: Coolant piped to the truss line, and the closed shell (2026-11-23, playtest-after-lattice)

**What it was:** the sixth leg of the survival playtest, in the test client on the Omen (world `vrstar1`, `main` at `1768051d4`), 28 minutes by the clock (15:05 to 15:33) and a 3-minute second look at 15:36. Three things: what tier 3 drafted, a Coolant feed for the truss line's three Spouts, and what the game does when the shell closes. **The feed worked and the line launched six more trusses through it, after a run that failed on my own pipe.** Tier 4 was reached on a truss the line made, with 1,943 of the last 1,944 set by command. Every machine step ran on its real recipe; the materials were given and the blocks were placed by command, as listed under "What stood in".

**Played on real recipes and real machines:**
- **Coolant in by an Item Drain.** A Coolant Fluid Bucket clicked on an Item Drain: 1,000 mB in it and the bucket back. Create's own way in, and it takes our bucket.
- **One pump feeds three Spouts.** A Mechanical Pump at 16 RPM (64 SU, on a tracker of its own) and a pipe run with a branch into each Spout: 9 s after the bucket all three Spouts were full (from 750 mB), with 250 mB left in the drain. Under load the first Spout went 1,000, 822, 982 and 750 mB, and was back at 1,000 within 5 s of the next bucket.
- **Recovery of half-made parts.** Six Incomplete Truss Modules, each one loop done, clicked back onto the belt's first tile one at a time (they do not stack). Each picked up where it was: Tile, sheet, Coolant and Press of its second loop, then the third, a finished truss at the end. All six launched, one every 20 s. A half-made part fed back at the belt's start loses nothing.
- **The closing truss.** With the count set to 1,999, one Frame went down the line and launched at about +82 s. `dyson get`: "51 satellites, 2000 truss modules (shell complete at 2000), skybox tier 4". The milestone Complete Shell is reached.

**Findings:**
- **A Fluid Tank takes no bucket by hand.** Four clicks with a Coolant Fluid Bucket on a Fluid Tank: nothing, the bucket still full. It is Create's rule (only a creative player's bucket fills a tank). Our bucket click covers the Spout alone (`#void_reclaimer:filled_by_click`, this morning's answer), so bucketed fluid reaches a tank only through an Item Drain, or by pipe straight from a Basin. The idea `n1123k-tank-bucket`.
- **A pipe above a Solar Tracker takes a tenth of its light, and a group with no margin then stands still.** My first pipe run went straight over two trackers. Each gave 14.4 SU a RPM for 16: 230 SU for the 256 its Press and two Deployers ask. Both groups were overstressed and stopped. The tracker's goggles have a line for it ("Sunlight: 90% of full", by the code); I had not looked. It is the trap of this morning's rain again: a group sized to exactly one tracker has nothing to spare. The idea `n1123k-tracker-shade`.
- **Stopped stations let the belt's items pass unworked.** Create's rule: a Deployer or Press that does not turn is not in the way. Six Frames rode past the two dead groups, were pressed once by the third, and dropped into the end Hoppers as Incomplete Truss Modules. Six Frames in, no truss, no launch, and nothing on the screen.
- **What the controller refuses clogs the Hopper on it.** That Hopper held 3 Incomplete Gyroscopes (leg 5's) and 2 Incomplete Trusses: five stacks of things the Launch Controller will never take, so no truss could reach it any more. A Hopper passes on only what its target takes. Create's answer is a filter on the Funnel before it; noted only.
- **The pump fills the nearest Spout first.** At the end of the recovery the three Spouts held 250, 140 and 1,000 mB with the drain empty: the far one stood full while the second ran down to less than one fill. One pump does not level them; the drain has to be kept ahead of the line.
- **Tier 3's drafts are a long errand, not a next step.** The Replicator's search finds "Remote Shell: Titan. New design" with, in orange, "Needs room for 1400 Metallic; you can hold 600." From the recipe files: every Titan section wants Void Alloy (1 to 8, the Titan Core Kit 13) and more dust than the Mech holds at once (the Core Kit 1,650 Metallic; the Mech holds 600 of a kind). This world holds no Void Alloy. Not played.
- **The shell's closing shows at the sun, and the sun is overhead.** From beside the line the sky looked the same at tiers 2, 3 and 4, and leg 5 said so too. Looking straight up, with the count set by command: at 56 trusses a bright sun in a cloud of specks; at 1,000 a dim sun behind a fine lattice; at 1,999 no sun, a dark disc with a faint lattice; at 2,000 a gold-rimmed shell of bright rings and spokes. The last truss changes the sky more than the 1,943 before it. Pictures: `build/client-shots/t34-row.png` in `reclaimer-w21` (not in the repo).
- **What the game says at tier 4.** A toast for under 15 s: "Dyson Sphere: Complete Shell / Press R to read it in the Codex." The Journal's entry: "The shell is closed. Nothing this star gives off leaves without passing through something I made. It is more power than one machine should hold, and I am still one machine." The HUD's objective stays "Earthfall: Set foot in Ruined Earth", and that is the list's order, not a gap: Complete Shell stands behind Earthfall, First Green and Restoration (order 103), so the 2,000 trusses are never the pinned objective. This settles leg 5's open question.
- **Tier 4 opens no recipe.** No design and no recipe names it. It gives the advancement, the entry, the sky, and the Quantum Receiver's full 262,144 SU. `docs/progression.md` keeps "a last core or thruster" open, the owner's.

**What 2,000 trusses take** (from the recipes and this line's pace): 12,000 sheets, 6,000 Tiles and 1,500 buckets of Coolant, and at one launch every 20 s, 11 hours of launching on one Launch Controller. `docs/progression.md`: tier 4 "stays a long goal". The figures only; no change is proposed.

**My errors:**
- **The pipe.** I laid it over the trackers without reading what a block above one costs, and started a six-Frame run without a look at the stress. The re-pipe (one block north, a branch above each Spout only) also left the run open for a few seconds, and the pump emptied the drain's 750 mB into space.
- **A second jam.** To load the first two Deployers I emptied the last two, and an empty Deployer holds what comes under it, finished trusses too: leg 5's finding of an hour before, not applied. Two trusses stood for 3 minutes with four parts behind them, until a Carbon Composite Plate in each empty hand let them pass.
- **Full pockets.** My stow script crashed twice on 26 of 27 slots. Nothing was lost (counted); the click helper now stops instead.
- **A wrong line in my notes.** I wrote that nothing opens the Codex from the toast. The code does: R opens the Journal while a log's toast shows (`ClientReplicatorController.start`). My R came after a restart, with the toast long gone.

**What stood in:**
- **Given by command:** 7 Zero-G Precision Frames, 21 Thermal Shielding Tiles, 21 Micro-Alloy Sheets and 6 Coolant Fluid Buckets. Each was made for real in an earlier leg.
- **Placed by command:** the Fluid Tank, then the Item Drain in its place, the pump, its cogwheel and tracker, every pipe, and the re-pipe.
- **Moved by command:** the two end Hoppers emptied (standing in for opening them), and 17 stacks of spares put in a chest.
- **1,943 trusses** by `dyson set trusses 1999`. Of the shell's 2,000, 13 are real (1 by hand in leg 4, 12 by the line) and 1,987 are the command's.
- **The four sky pictures:** `dyson set trusses` at 56, 1,000, 1,999 and back to 2,000.
- **Clicks** were made with `debug use` from a spot reached by `/tp`. **The body** was the preset Mech.

**Real:** every bucket through the drain, the pump's feed, the six incompletes put back by a click and finished by the line, seven trusses made and launched, the closing launch and its toast.

**Not seen:** the toast's sound (the headless client has none); R pressed while the toast showed. **Not played:** the Titan, Void Alloy, the Jump Drive; the Tiles' and the Coolant's own steps at any scale; a Quantum Receiver on the closed shell.

**Known issues:** none of ours. The tank's bucket rule, the passing of unworked items, the Hopper's and the pump's order are Create's.

## Ideas for the owner
- (n1123k-tank-bucket) **A bucket fills a Fluid Tank by a click.** One line: `create:fluid_tank` joins `#void_reclaimer:filled_by_click`, as the Spout did this morning. A player with a bucket and a tank expects it, and the Item Drain is not an obvious door. The yes of this morning was for the Spout only, so it is asked.
- (n1123k-tracker-shade) **Say that a block above a tracker costs light.** A line on the Solar Tracker's tooltip, such as "Keep the block above it clear: even a pipe takes a tenth of its light." The goggles say 90% once the player looks, and by then a full group has stopped. The other way, letting see-through blocks pass all the light, would change the Solar Panel and the Greenhouse too (`machine/Sunlight`).
