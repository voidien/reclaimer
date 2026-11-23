## The belt line to Dyson tier 2, played in the test client (2026-11-23, playtest-belt-line)

**What it was:** the third leg of the survival playtest, in the test client on the Omen (world `vrstar1`, `main` at `f5c694ed9`), from one satellite launched to tier 2. It answers the row `n1123c-belt-line-playtest`: copper, zinc, quartz and redstone were mined, the Motor and the Circuit made, brass mixed, and one belt line built that turns a Micro-Alloy Sheet into a launched satellite with no hand on it. The 51st satellite went up through the line and the objective changed to "Earthfall / Set foot in Ruined Earth".

**The route as played, on real recipes and real machines:**
- **Ore Prospector:** found with the Replicator's search box, made for dust alone (40 Metallic, 30 Silicate, 20 Ice, 30 Carbon, 90 s) and fitted in the Head's Sensor mount. K marked zinc, quartz, copper and rich rock on the HUD with distances, and "Ping follows Zinc Asteroid Ore" at the top.
- **Mining Laser** in the Right hand's Tool mount (the Matter Harvester went to the pack); the tool wheel on the grave key picks between it and the Tractor Beam.
- **Copper, zinc and quartz** at the large Silicate rock: 12 s of laser dug about 3 blocks, the drops hung in the hole, and 6 s of Tractor Beam pulled them in. About 5 minutes gave 7 raw copper, 2 raw zinc and 3 quartz.
- **Redstone** at a large Metallic rock: K marked a vein 19 blocks in; about 85 s of laser in three goes dug along the mark, and one pull of the Tractor Beam brought 33 redstone. About 2.5 minutes from arriving.
- **Ingots:** an Encased Fan on a Solar Tracker blowing through a lit Heater onto a Depot: 7 raw copper became 7 ingots within 8 s, 2 raw zinc 2 ingots within 9 s.
- **Brass:** 2 zinc and 7 copper ingots into a Basin over a lit Heater by a click each; the Mechanical Mixer at 32 RPM (one tracker on a Large Cogwheel) made 4 brass ingots in under 7 s. The Press made a brass sheet about every 6 s at 16 RPM.
- **Fabricator:** a Circuit and a Motor, a click each; the Motor took 6 s.
- **The belt line**, beside the Launch Controller: one belt 18 long with 14 stations two blocks above it, all at 16 RPM.
  - In order: Deployer (graphite), Deployer (sheet), Press, the same three again (the Zero-G Precision Frame), then Deployer (plate), Deployer (cell), Spout, Press, the same four again (the payload).
  - A Barrel with an Andesite Funnel starts it; an Andesite Funnel and two Hoppers end it in the controller.
  - Seven Solar Trackers turn it: three on the first eight stations (640 of 768 SU), one on the three between the Spouts (256 of 256), one on the last Press, one on the belt, and the controller's Mk II. The Spouts are not kinetic and break the shaft line, so each stretch needs its own.
  - Each Deployer was handed 8 of its item by a click on its hand, each Spout a bucket of Liquid Silicon by the new bucket click.
- **One sheet in the barrel:** the frame was done at about 27 s, the payload at about 61 s, it was in the controller at 65 s and launched at 86 s. It worked the first time: no jam, nothing pressed out of turn.
- **Three sheets at once:** payloads reached the controller at 65, 73 and 80 s and launched at 86, 106 and 125 s. The line makes a payload every 7 to 8 s; the launcher's 20 s wind-up sets the pace at 3 a minute, so 50 satellites are about 17 minutes of launching.
- **What 50 payloads take**, counted from the recipes: 150 Micro-Alloy Sheets, 100 High-Purity Graphite, 100 Carbon Composite Plates, 100 High-Efficiency Solar Cells and 25 buckets of Liquid Silicon for the Spouts. In dust that is roughly 300 Metallic, 500 Carbon and 400 Silicate, and ice for the water. The dust is small; the time is in the single machines upstream (150 sheets are 15 minutes of one Press at 16 RPM).
- **Tier 2:** the Journal has "Dyson Sphere: Dense Swarm" ("Fifty-one satellites, close enough now to share their light ... The drafts for both are ready"), and the objectives list Earthfall, Structural Lattice and First Green. The Replicator's search found the Portal Igniter.

**What stood in (by command):**
- Every block of the line was set by `/setblock` or given: 7 trackers, 8 Deployers, 4 Presses, 2 Spouts, the belt item, the barrel, 2 funnels, 2 hoppers, 2 cogs. One Deployer, one Press and one Spout were owned from the earlier legs; none of the rest was made.
- The line's materials were given: 24 Micro-Alloy Sheets, 16 each of graphite, plates and cells, 4 buckets of Liquid Silicon. Their chains were played on 11-22. Sheets went into the barrel by command.
- 45 of the 51 satellites: `dyson set satellites 50` after five real launches, then one more real one.
- The fan rig's and the mixer rig's trackers, a Heater and a Depot were set in place (owned, moved on 11-22). Dust was set from 2/2/50/20 to 150 each before the Prospector, for time in the clouds.
- Flights by `/tp`: 1,200 blocks to the Silicate rock, 2,400 more to the Metallic one, and back. Clicks on machines went through `/void_reclaimer debug use` after the first of each kind; the belt was joined and both funnels placed by that use with the item in hand.

**Found and fixed in a PR of its own:**
- The Fabricator paid a Circuit and a Motor with three of my four brass sheets: brass sheets count as plates, by design, and the first matching slot paid (`pay-order`).

**Known issues (each also a line in `docs/known-issues.md`):**
- A belt cannot be fed by hand in deep space. Create's belt takes no item from a click, and an item let go over a belt is pushed out of the block and drifts off for good, so a line has to start from a container with a funnel. Nothing of ours says so; the "Nothing falls here" card names hoppers and funnels for machines.
- A belt cannot reach the Launch Controller. Its four sides are two ring blocks, the pad and its shaft; it takes items from any side, but only its top and bottom are free and nothing falls. What worked: a funnel on the belt's last tile into a Hopper, into a second Hopper on top of the controller.
- A Mechanical Mixer needs 30 RPM and the Solar Tracker gives 16. On a tracker alone it stands still and says why only through goggles. A Large Cogwheel diagonal to the Mixer doubles the speed (the 11-22 run did the same); nothing of ours says so, and mixing comes long before the Mk II.
- A tool held on rock past its reach does nothing and says nothing. A Mech's hand reaches 5.5 blocks and the Mining Laser 16, and the only cue is vanilla's block outline, while the Prospector's mark gives the distance to the ore (19 b). The Matter Harvester's "nothing" early in this leg was most likely this.
- Two Ore Prospector labels sit on top of each other when their marks are close (Zinc and Quartz at the Silicate rock).
- The Dyson objective's bar counts tiers, not launches: "Dyson Sphere tier 1 of 2" stood at half with 1 satellite of 51, and "tier 2 of 3" reads 67% with no truss launched.
- Nothing tells the kind of a far rock. Redstone is only in large Metallic and Carbon rocks; `asteroid locate large` from six spots up to 2,400 blocks apart answered Silicate five times, and a player has no such command.
- One solar flare took a Mech in the open from 20 health to 5.9, with a 10 s warning. It lived, and cover was three blocks away; two flares in a row in the open would not be survived. Health was back to 20 about twenty minutes later.

**Fine and seen:** the Prospector's marks and ping; the laser and the Tractor Beam together; the fan through the Heater; every step of both sequenced recipes on a moving belt; the bucket click on a Spout over a belt; the launcher taking payloads from a Hopper; the Journal's tier 2 entry.

**Not played:** the 45 satellites between, the upstream lines that would feed this one (sheets, graphite, plates, cells and silicon each by belt), anything of tier 2's own (the portal, the Cargo Railgun, Solar Core Mk III), and making the line's machines: a Deployer wants a Brass Hand and an Electron Tube, eight of them 32 brass sheets. The card at the moment tier 2 came was not seen: the shots came a few seconds late.

- Closes: n1123c-belt-line-playtest

## Ideas for the owner

- (n1123d-belt-hand-feed) **A right-click with an item puts it on a belt.** The hand feeding the Basin got on 11-23, for Create's belt, keeping the belt's own clicks (a shaft, a casing, a dye, a wrench, an empty hand). A line then starts with no barrel and funnel.
- (n1123d-controller-belt-input) **Let a belt reach the Launch Controller.** Its sides are all taken. Either the two ring blocks beside it pass items in, or a payload funnelled or belted into any Launch Pad edge block reaches it (with `n1123c-pad-click-loads`, the pad becomes the way in for hands and belts alike).
- (n1123d-mixer-speed-hint) **Say that a Mixer wants 30 RPM.** One line on the Solar Tracker's tooltip or in its Ponder scene: "16 RPM: a Large Cogwheel beside a small one doubles it, which a Mechanical Mixer needs."
- (n1123d-pay-says-which) **The Fabricator's row names what a tagged input will take.** "1 x Plate" could read "1 x Plate (takes Brass Sheet)" when the body holds no Plate, so a stand-in is never spent unseen. `pay-order` already spends our own item first.
- (n1123d-out-of-reach-cue) **"Out of reach" on the tool line** while the trigger is held and no block is within the tool's reach, and the reach beside the tool's name ("Mining Laser 16 b").
- (n1123d-rock-kinds-afar) **Tell a far rock's kind.** The Ore Prospector, or a later sensor, could mark the nearest large rock of each kind at any distance (a dot and "Metallic rock 2,400 b"), since redstone and iron are only in some kinds and a wrong guess is a long flight.
- (n1123d-objective-bar-launches) **The Dyson objective's bar counts launches.** "Dyson Sphere tier 1 of 2" with "1 / 51 satellites" under it, and the bar at 2%, in place of a bar that stands at half from the first launch.
- (n1123d-flare-harm) **Is a flare's harm right?** 14 of a Mech's 20 health for one flare in the open, with 10 s of warning. Recommended: keep, since cover is cheap, but it is the owner's number.
- (n1123d-payload-line-blueprint) **Ship the payload line as a blueprint and a Ponder scene.** The line is 14 stations in a fixed order and worked the first time; as a Create schematic the Nanite Swarm can print, or a scene on the payload's item, a player need not derive it from two recipes. The scene could also show the barrel-and-funnel start and the hopper end.
