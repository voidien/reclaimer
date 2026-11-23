## A survival run from the Starship to the first Dyson launch, played in the test client (2026-11-23, playtest-dyson-tier1)

**What it was:** the second leg of the survival playtest, in the test client on the Omen (world `vrstar1`, the 11-22 run's world, `main` at `402df2dd7`), from the four Starship items to one Dyson Swarm Satellite launched. It reached its goal at 08:29: the Launch Controller read `launches: 1`, the objective read "Dense Swarm / Dyson Sphere tier 1 of 2", and the log card "Dyson Sphere: First Launches" showed.

**The route as played, on real recipes and real machines:**
- Zero-G Precision Frame at the Deployer and the Mechanical Press: two loops of deploy graphite, deploy sheet, press. 12 hand actions, 3 sheets, 2 graphite.
- Quartz Wafers: three cast by the Spout on its Depot, 250 mB of Liquid Silicon each. Two more High-Efficiency Solar Cells at the Deployer (a wafer on the Depot, thread in the Deployer's hand).
- Dyson Swarm Satellite Payload: two loops of deploy plate, deploy cell, fill 250 mB, press. 16 hand actions and 6 trips between the rigs, two of them the 12 blocks to the Spout.
- High-Output Solar Sail: one loop of deploy cell, deploy plate, fill 250 mB of water, press. 8 hand actions; the water went into the Spout by bucket.
- Fabricator: the Solar Tracker Mk II (a Mk I, the sail, 4 andesite alloy, a Motor and a Circuit; 28 Metallic, 50 Silicate, 20 Carbon; 20 s).
- Replicator: the Launch Controller for dust alone (90 Metallic, 65 Silicate, 20 Ice, 70 Carbon; 60 s), 8 Scaffold (8 Silicate), and a Compact Gyro (30 Metallic, 25 Silicate, 10 Carbon).
- The launch complex: the controller, a ring of 55 Scaffold round its 15 x 15 pad, and one Mk II geared 1:2 through a small and a large cog. That ran the controller at 64 RPM with 2,048 SU of 2,048 in use: exactly enough, nothing to spare.
- Sneak-use assembled the complex ("Launch complex assembled", and the model drew). A right-click with the payload loaded it. It wound up for 20 s and launched.
- The whole leg in dust: 148 Metallic, 148 Silicate, 20 Ice, 100 Carbon, and 48 Silicate more for the other 47 Scaffold had they been made.
- One satellite by hand is 28 hand actions and 3 sheets, 2 graphite, 2 plates, 2 cells and 500 mB of silicon. Tier 2 wants 51 of them, so it has to be a belt line. Belts can be made out here: dried kelp comes from the Fabricator (the 11-22 note's "no belts in space" was wrong). A belt line was not played.

**What stood in (by command):**
- Given: 5 High-Purity Graphite, a Liquid Silicon bucket, a water bucket, a Depot, the third Carbon Composite Plate, 4 andesite alloy, a Motor and a Circuit. The graphite and plate chains were played on 11-22; copper and redstone were never gathered, so the Motor and Circuit recipes were not played.
- Dust was set from 55/72/70/9 to 150/150/70/120 before the Fabricator, in place of time in the clouds.
- Placed by command: the Press and both new Depots, 55 of the ring's 63 Scaffold (8 were made), the controller, both cogs and the Mk II.
- Flights between rigs went by `/tp`. After the first real clicks (the Spinner, the Basin, the Spout, a Depot's top), clicks on the Depots and the Deployer went through `/void_reclaimer debug use`. The payload's load and the gyro's install were real clicks.

**Client looks at the day's changes (these stand for the "Not seen in a client" lines of the day's notes):**
- `spinner-by-hand`: a click with 3 graphite put all 3 in, and 6 Carbon Thread came out to an empty hand.
- `basin-click`: 2 Carbon Flakes went in by a click on the Basin's rim, and an empty hand took them out.
- `spout-bucket`: a Liquid Silicon bucket poured 1,000 mB in and came back empty; later a water bucket the same way.
- `feed-hint`: the card "Nothing falls here" came about a second after a Depot reached the inventory, three lines, clear of the hotbar; `hint list` then said seen.
- `mount-letters`: the Torso's empty mounts read St, St, Cm and Ut beside the Core.
- `meter-tenths`: Carbon at 0.3 read "0.3".
- `tracker-mk2-look`: beside a Mk I, the Mk II's dark brass trim shows on its end face. Its blue cell is hard to see from 3 blocks.
- `recipe-toast`: no New Recipes toast on any pickup.
- `roll-readout`: with Q held, "fastest 180.0 a second in the last 5 s" bare, and "fastest 270.0 a second" with a Compact Gyro in the Torso's Utility mount. That is the look the known-issues line "Roll speed; Compact Gyro" waited for; the line is deleted here.
- `replicator-search`: "launch" typed on Tools read "No known design here matches." and "Found under: Blocks".
- `debug-walk`: on foot in a Mech the "Client: view width" line reads "no pace to take off". With a Colossus walking in the arena (`vrtest`, W held) it reads "Client: view width x1.000 (x1.250 before the pace x1.50 came off; FOV Effects 100%)", beside the server's "step 1.25 blocks (0.60 without its size class), pace x1.50".
- `block-tooltips-rest` (the T14's): the eight new lines hovered in the inventory, each once under its name and inside the window at the widest: RCS Thruster, Reaction Wheel Gyroscope, Solar Panel, Solar Tracker, Solar Tracker Mk II, Steam Turbine, Jump Drive, Sub-Light Quantum Receiver. Seven show "Hold [W] to Ponder" under the line; the Jump Drive has no scene and shows none.
- `queue-row-kits`: seen on its branch; the look is in its own note.

**Found and fixed in PRs of their own:**
- A Solar Tracker's network gained one tracker's stress at every load of the world (`tracker-load-capacity`).
- The Body tab's "Queue in the Replicator" row named a frame's kit as its first part (`queue-row-kits`).

**Rows on the Running page:** the two fixes' choices, and one row for each idea below (`n1123c-*`).

**Known issues (each also a line in `docs/known-issues.md`):**
- A world saved before `tracker-load-capacity` keeps the stress its tracker networks had gained until each tracker is picked up and placed again. `vrstar1` has 1,280 SU on its Mk I network and 4,096 on its Mk II's.
- A block cannot be placed in open space: a right-click with Scaffold at nothing does nothing, so a ring has to grow out from a rock or a machine. The Scaffold's own text says only "Place them by hand or build with them using the Nanite Swarm". This is the owner's Later of 2026-11-22 (`n1121b-place-in-space`, a line that says how); a second way seen here would be to set the block at arm's length when the click meets nothing.
- The Spout casts a Quartz Wafer whenever its Depot is empty and it holds 250 mB of Liquid Silicon, so taking a half-made payload off the Depot with an empty hand casts the silicon meant for its fill. A click with an item in hand swaps, which keeps the Depot full.
- A click on the middle of a Basin's side, or on a Deployer's filter slot, lands on Create's filter slot: it sets a filter, the item stays in the hand, and nothing says why. `basin-click`'s put works from the rim.
- An assembled Launch Controller is hard to find: from the pad's side the camera is inside the model and Jade says "Launch Pad". It is reached from behind, beside its shaft.
- `docs/recipes.md` gives the Launch Controller as 64/41/20/60, its price with 2 circuits and a power cell, and not the price for dust alone (90/65/20/70) that the Replicator charged.
- Test tools: a Mech's camera is about 3.2 blocks above its feet and moves with pitch, and the server's eye anchor is at 1.94, so `execute anchored eyes ... facing` aims about 1.3 low and a `/tp` pitch is guesswork. `debug use` is the way to click. `/vrphoto shot` enters photo mode, so keys sent after it move the photo camera until `/vrphoto exit`.

**Not played:** copper, redstone, the Motor and Circuit recipes, more andesite, a belt line, and anything past the first launch. Tier 1 opens no new design (`docs/progression.md`: "Open: tier 1 has no unlock yet"), so the card's Codex entry is all the launch gives.

## Ideas for the owner

- (n1123c-pad-click-loads) **A payload clicked on any Launch Pad block loads its controller.** The controller is one block of 225 and hard to find once the model draws; the pad is what a player sees.
- (n1123c-filter-slot-hint) **Say when Create's filter slot took the click.** On a Basin or Deployer in deep space, either our hand feeding wins over the filter slot, or a line says "Filter set" so the player knows where the click went.
- (n1123c-cast-wants-a-mold) **Cast a wafer only when asked.** The Spout casting onto any empty Depot eats silicon meant for a fill. A mold item on the Depot, or a mode on the Spout, would make casting a choice.
- (n1123c-tier1-unlock) **Give Dyson tier 1 something to open.** Already open in `docs/progression.md`; the playtest felt it: the first launch is the leg's goal and it hands over a Codex entry and nothing to build.
- (n1123c-debug-look) **`/void_reclaimer debug look <pos>`:** turn the real client camera at a point, whatever the body. A Mech's camera is not at the server's eye, so aiming a click by `/tp` is guesswork.
- (n1123c-fold-ideas-before-closes) **The fold should add a note's ideas before it reads Closes lines.** A Closes for an idea arriving in the same fold stays open today, and the fold has to be run in two passes.
- (n1123c-belt-line-playtest) **Next playtest: the belt line for tier 2's 51 satellites** (Deployer, Deployer, Spout and Press over a belt), with copper and redstone gathered and the Motor and Circuit made.
