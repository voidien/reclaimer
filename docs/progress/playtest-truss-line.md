## The belt line re-tooled for trusses, and tier 3 (2026-11-23, playtest-truss-line)

**What it was:** the fifth leg of the survival playtest, in the test client on the Omen (world `vrstar1`, `main` at `d0bc93139`), 32 minutes by the clock (14:30 to 15:02). The satellite belt line of the third leg was re-tooled for Dyson Shell Truss Modules and **made and launched five trusses with no hand on them between the belt's start and the sky**. Tier 3 was then reached on a truss the line made, with 44 of the 50 set by command. Every machine step ran on its real recipe; the materials were given and the blocks were moved by command, as listed under "What stood in".

**Played on real recipes and real machines:**
- **Frames on the front six stations.** Three sheets clicked onto the belt's first tile as one stack (the belt hand feed of this morning) were three Zero-G Precision Frames 36 s later: the first step at +4 s, the first Frame at +24 s, then one every 6 s. A stack on a belt is worked one item at a time by each station.
- **Frames taken off by hand.** An empty-hand click on a belt takes what lies on that tile (Create's own). The Deployer after the Frame stations, its hand emptied on purpose, held each Frame under it until I took it: an empty Deployer is a stop.
- **The re-tool.** New layout, west to east: Deployer (Tile), Deployer (sheet), Spout, Solar Tracker, Press, three times over (x 503 to 517). Twelve blocks changed place. It needed **one new Spout** (three for two); a Press and two Deployers were left over, and the three trackers at the head now carry 128 of 768 SU. Every group turned at 16 RPM at once: each tracker after a Spout drives a Press and two Deployers, 256 of 256 SU.
- **Loading.** Four Thermal Shielding Tiles or four sheets into each Deployer's hand by a click; a Coolant Fluid Bucket on each Spout (1,000 mB, the bucket back empty).
- **Run 1, one Frame:** first step at +3 s, the truss done at +49 s (twelve steps: 3 s a Deployer, about 6 s a Press, the Spout in passing), in the controller at +54 s, launched at +74 s. It worked the first time.
- **Run 2, three Frames as one stack:** trusses done at +51, +59 and +66 s; the controller held all three; launches at +74, +94 and +114 s. A truss comes off every 7 to 8 s, and the launcher's 20 s wind-up is the pace, as it was for satellites: three a minute, fifty in about 17 minutes.
- **Tier 3:** with the count set to 49, the fiftieth truss went down the line and launched at +74 s. `dyson get`: "51 satellites, 50 truss modules (shell complete at 2000), skybox tier 3". The milestone Structural Lattice is reached, and the Journal has its entry ("... the Titan is drafted, and a core strong enough to drive it.").

**Findings:**
- **An empty-handed Deployer stops the belt, and nothing says so.** I had emptied the four payload Deployers to let Frames ride through to the end. The first Frame stopped under the first of them and the other three queued behind it, back into the Press. Create's rule: an empty hand waits for an item. The Deployer shows no sign, and the same happens the moment any Deployer on a line uses its last item. The idea `n1123j-held-hint`.
- **A silicon Spout turns bare Frames into gyroscopes.** With the Deployers made to pass, the satellite Spout (750 mB of Liquid Silicon left from the third leg) filled three Frames: Liquid Silicon on a Precision Frame is the first step of the Reaction Wheel Gyroscope. Three Incomplete Reaction Wheel Gyroscopes went on to the end and lie in the Hopper on the controller, which refuses them. On a satellite line that is loaded right no bare Frame reaches the Spout (the plate Deployer changes it first), so this bites only someone taking Frames off the far end, as I was.
- **An empty Spout stops the belt too.** The fourth Frame stood under the drained Spout for 70 s and would have for good: a Spout with nothing in it holds any item that some fluid could fill.
- **So one belt cannot serve as both lines.** Frames have to leave the belt before the payload stations. And a truss line does not fit behind its Frame stations: 6 stations for the Frame and 15 for the truss (12 machines and a tracker after each Spout) are 21, and this belt is 18 long. Trusses want two belts, or a re-tool between batches as here.
- **The Spouts are what a player feeds.** After four trusses every hand and every Spout was empty: a Deployer's hand takes a stack (64 trusses' worth), a Spout one bucket (four trusses' worth). For fifty trusses that is 13 buckets a Spout, 38 bucket clicks, one every 80 s at launch pace, unless Coolant is piped to all three. The idea `n1123j-truss-scene`.
- **A click with a stack swaps hands with a Deployer.** It does not add to what the Deployer holds: to top one up I took its three out and handed four in. Noted only.
- **After tier 3 nothing names the shell.** The Journal's objectives read Earthfall, First Green and Restoration, and the HUD's pinned objective stayed "Earthfall: Set foot in Ruined Earth" through all the truss work. The 2,000 trusses of tier 4 show only in `dyson get`. I did not look into whether that is the list's order or a gap.

**What 50 trusses take** (counted from the recipes): 50 Frames (150 sheets, 100 graphite), 150 Tiles (150 Slurry: 150 Pure Silicon Dust and 150 Fine Carbon Powder), 150 more sheets, and 37,500 mB of Coolant (150 batches of Purified Water and Crushed Cryo-Ice). 300 sheets are 30 minutes of one Press at 16 RPM. The time is upstream of the line, as it was for satellites.

**My errors:** I read the three gyroscopes at first as the doing of the solar cells I had handed the Deployers; the recipes showed it was the Spout, and no command had been run on the wrong reading. Three Frames went to it (7 sheets in, 4 Frames out). I planned the Frames run without reading what an empty Deployer or the Spout does to a bare Frame.

**What stood in:**
- **Given by command:** 28 Micro-Alloy Sheets, 8 High-Purity Graphite, 15 Thermal Shielding Tiles, 6 Coolant Fluid Buckets and, for the tier 3 run, 1 Precision Frame. Each was made for real once in the earlier legs.
- **Moved by command:** the re-tool's twelve blocks and the new Spout (`/fill` and `/setblock`), standing in for a wrench and hands. The 750 mB of Liquid Silicon in the second Spout went with its block.
- **44 trusses** by `dyson set trusses 49`.
- **Clicks** were made with `debug use` from a spot under the line reached by `/tp`.
- **The body** was the preset Mech.

**Real:** every Deployer hand loaded and emptied by a click, every Spout filled by a bucket click, sheets and Frames put on the belt by a click, Frames taken off it by an empty hand; seven Frames (three of them then lost to the Spout) and five trusses made by the line, and the five launched from it.

**Not seen:** the moment tier 3 came (a toast, a sound): my picture was 2 s late and the chat was full of my own commands. From beside the line the sky looked the same before and after (a picture compare showed only the chat changing); I did not look toward the sun. **Not played:** a Coolant pipe to the Spouts; the Tiles' and the Coolant's own steps at this scale; the Titan that tier 3 drafts.

**Known issues:** none of ours. The three holds are Create's rules.

## Ideas for the owner
- (n1123j-held-hint) **A hint card for the stop nobody explains.** "A Deployer with nothing in its hand holds what comes under it on a belt, and so does a Spout with nothing in its tank." Once, the first time the player holds a Deployer or a Spout, as the "Nothing falls here" card comes with the first machine. It is one entry in the hint registry.
- (n1123j-truss-scene) **A Ponder scene for the truss line.** The satellite line has one since this morning; the truss line is a different shape (three groups of Deployer, Deployer, Spout, tracker, Press on a belt of its own, Frames from a second belt) and its Spouts run dry every four trusses. The scene would show the two belts and one pipe feeding the three Spouts from a tank.
