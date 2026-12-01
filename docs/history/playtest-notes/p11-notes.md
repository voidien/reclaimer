# Playtest part 11 (2026-11-23, 08:00-08:40 CST, w21 at main 402df2dd7, world vrstar1): Starship to Dyson tier 1. REACHED 08:29.

## Client looks at today's changes (all seen, all fine)
- Spinner by hand: a click with 3 High-Purity Graphite put all 3 in; 6 Carbon Thread came out to an empty hand about 45 s later.
- Basin click: 2 Carbon Flakes went in by a click on the Basin's rim; an empty hand took them out. FINDING: a click on the middle of a Basin's side lands on Create's filter slot ("Recipe Filter") and sets a filter, the item stays in the hand, nothing says why. The Deployer has the same slot (a stray thread filter from 11-22 was on it).
- Bucket into the Spout: a Liquid Silicon bucket poured 1,000 mB in, empty bucket back. Later a water bucket the same way (real use in the sail's fill step).
- Hint card "Nothing falls here": came about a second after a Depot reached the inventory, three lines, clear of the hotbar. `hint list` then says seen.
- Body tab marks: the Torso's empty mounts read St, St, Cm, Ut beside the Core.
- Dust meter under 1: Carbon set to 0.3 read "0.3" (then put back to 9).
- Mk II tracker beside a Mk I: the Mk II's dark brass trim shows on its end face; the blue cell is hard to see from 3 blocks.
- No New Recipes toast: none on any pickup (oak planks given: nothing top right).
- Roll line: Q held 1.5 s: "Client: body roll 90.0 degrees, turning 0.0 a second, fastest 180.0 a second in the last 5 s". With a Compact Gyro made in the Replicator (30 M, 25 S, 10 C dust only) and installed in the Torso's Utility mount: "fastest 270.0 a second". CLOSES the known-issues line "Roll speed; Compact Gyro" (docs/known-issues.md line 209): delete it in the note's PR.
- "Client: view width" line: on foot in a Mech it reads "no pace to take off". NOT YET SEEN with a Colossus walking (needs vrtest: scene arena, body preset colossus, hold W, /vrphoto shot).
- Replicator search on vrstar1: "launch" on Tools: "No known design here matches." / "Found under: Blocks"; on Blocks: Launch Controller, Launcher Coil, Probe Launcher.

## The route as played (real recipes on real machines)
- Rigs: Deployer 485 -364 -160 (down) over Depot 485 -366 -160; Mechanical Press 484 -364 -160 [facing=east] over Depot 484 -366 -160, both on the Mk I tracker at 486 -364 -160 with the Spinner at 487 (stress 224 of 256); Spout 488 -363 -150 over a Depot at 488 -365 -150.
- Zero-G Precision Frame: 2 loops of deploy graphite, deploy sheet, press = 12 hand actions (put, 2 feeds of the Deployer's hand, take, put under the press, take), 4 trips of one block. 3 sheets, 2 graphite.
- Quartz Wafers: the Spout cast one on its empty Depot at once (250 mB each), and another as soon as the first was taken. 3 cast in all.
- High-Efficiency Solar Cell x2 more at the Deployer (wafer on the Depot, thread to the hand).
- Dyson Swarm Satellite Payload: 2 loops of deploy plate, deploy cell, fill 250 mB, press = 16 hand actions, 6 trips (two of them the 12 blocks to the Spout). FINDING: the Spout casts a wafer whenever its Depot is empty, so taking the half-made payload off with an empty hand would have cast the last 250 mB into a wafer; I kept the Depot full by swapping (a click with an item in hand swaps).
- High-Output Solar Sail (for the Mk II): 1 loop: deploy cell, deploy plate, fill 250 mB water (bucket into the Spout by hand), press = 8 hand actions.
- Fabricator: Solar Tracker Mk II (Mk I + sail + 4 andesite alloy + Motor + Circuit, 28 M 50 S 20 C, 20 s).
- Replicator: Launch Controller, dust only 90 M 65 S 20 Ice 70 C, 60 s (64/41/20/60 with 2 circuits and a power cell); Scaffold x8 (8 S, 5 s).
- Launch complex: controller 520 -360 -190 facing north, ring x 513..527, z -190..-204 at y -360; small cog 520 -360 -189, large cog 521 -359 -189, Mk II 521 -359 -188 (all axis z). One Mk II geared 1:2 ran the controller at 64 RPM with stress 2,048 of 2,048: exactly enough, nothing to spare.
- Sneak-use assembled it ("Launch complex assembled", the model drew). A real right-click with the payload loaded it (Jade: "Waiting for a payload / 0 waiting, 0 launched"). Wind-up 20 s, launch at 08:29:17: launches 1, objective "Dense Swarm / Dyson Sphere tier 1 of 2", log card "Dyson Sphere: First Launches / Press R to read it in the Codex."
- Whole leg in dust: 148 Metallic, 148 Silicate, 20 Ice, 100 Carbon (Mk II 28/50/0/20, controller 90/65/20/70, Scaffold 8 S, gyro 30/25/0/10); 48 Silicate more for the other 47 Scaffold.
- One satellite = 3 sheets + 2 graphite (Frame) + 2 plates + 2 cells + 500 mB silicon; 28 hand actions by hand feeding. Tier 2 wants 51: it has to be a belt line (dried kelp comes from the Fabricator, so belts can be made: the 11-22 "no belts in space" was wrong). NOT played: a belt line under Deployer, Deployer, Spout, Press.

## Stand-ins (by command)
- Given: 3 graphite (Spinner look) and 2 graphite (Frame), 1 Liquid Silicon bucket, 1 Depot (hint look, then set under the Spout), 1 Carbon Composite Plate (the third), 1 water bucket, 4 andesite alloy, 1 Motor, 1 Circuit, 1 oak planks.
- Dust set from 55/72/70/9 to 150/150/70/120 before the Fabricator (cloud time).
- Placed by command: the Press and its Depot (owned since 11-22), the Depot under the Spout, 55 Scaffold of the ring (8 were really made), the controller, both cogs (moved from the old rigs), the Mk II; the mixer rig's Mk I picked up by command.
- Flights between rigs by /tp. After the first real clicks (Spinner, Basin, Spout, a Depot's top), clicks on Depots and the Deployer went through `/void_reclaimer debug use` (the server's half of a right-click). The payload load and the gyro install were real clicks.
- Never played: copper, redstone, the Motor and Circuit recipes themselves, more andesite.

## Findings
1. BUG, fixed (branch tracker-load-capacity, shipping): a Solar Tracker's network gains one tracker's stress at every load of the world (256 -> 1,280 seen; Mk II 2,048 -> 4,096 after one restart). vrstar1 keeps its phantom stress until a tracker is re-placed.
2. Body tab "Queue in the Replicator" row shows each hull twice: the second is the frame's kit, named as its first part (fix on branch queue-row-kits in reclaimer-w3, WIP commit).
3. A block cannot be placed in open space: a right-click with Scaffold at nothing does nothing, so a ring has to grow from a rock or a machine. The Scaffold's text says only "Place them by hand or build with them using the Nanite Swarm".
4. Basin and Deployer filter slots take the click (above).
5. Spout casting eats silicon meant for a fill (above).
6. The Launch Controller is hard to find once assembled: from the pad side the camera is inside the model and Jade says "Launch Pad"; it is reached from behind, beside its shaft.
7. Tier 1 opens nothing (docs/progression.md says so: "Open: tier 1 has no unlock yet"): the card promises a Codex entry and no new design.
8. Tools: a Mech's camera is about 3.2 above its feet and the server's eye anchor 1.94, and the camera moves with pitch, so `execute anchored eyes ... facing` aims 1.3 low and a /tp pitch is guesswork. `debug use` saved the run. `/vrphoto shot` enters photo mode, so keys after it roll the photo camera: `/vrphoto exit` first.

## Ideas for the owner (ids n1123c-*)
- (n1123c-fold-ideas-before-closes) the fold should add a note's ideas before it reads Closes lines: a Closes for an idea arriving in the same fold stays open today.
- (n1123c-scaffold-in-space) let a Scaffold be placed in open space at arm's length when the click meets nothing.
- (n1123c-pad-click-loads) a click with a payload on any Launch Pad block loads its controller.
- (n1123c-filter-slot-hint) say on the Basin's goggles/Jade line when a filter is set, or let our Basin click win over the filter slot in deep space.
- (n1123c-cast-wants-a-mold) casting a wafer only when the Depot holds a mold or the Spout is told to, so a fill is not cast away.
- (n1123c-debug-look) `/void_reclaimer debug look <pos>`: turn the real client camera at a point, whatever the body.
- (n1123c-tier1-unlock) give Dyson tier 1 something to open (already open in progression.md).
- (n1123c-belt-line-playtest) next playtest: the belt line for 51 satellites.
