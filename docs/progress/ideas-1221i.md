## 2026-12-21: ideas from the 12-21 logistics stretch (`ideas-1221i`)

- Three ideas raised while building station-drones, fluid-blocks and dust-pour, kept here so the fold puts them under "Ideas for the owner"; each is a row on the Running Decisions page with Build it / Later / No.
- Two branches wait for the next stretch, `clamp-moving-parts` and `station-keeps-glue` stacked on it: one of the clamp's four faults was not caught, so the lander left both out. What they fix is the known issue `docking-leaves-moving-parts`.

## Ideas for the owner
- (n1221i-idea-drones-left-out) **Say which drones a Station Core leaves out** (from the station-drones review): when a core keeps more drones working than its cap allows, its goggles line and its CC peripheral say "keeps 4 of 6 drones" and name the ones left out, so a player knows why a miner stopped. (`debug tickets` says it since tickets-drones, for debugging.)
- (n1221i-idea-bucket-open-space) **A bucket poured into open space** (from fluid-blocks): in zero-G a bucket needs a block to pour against; it could pour at a fixed reach into empty air, as the poured block then stays still there anyway.
- (n1221i-idea-dust-bucket) **A Dust Bucket** (from dust-pour): today only an open Create pipe end pours a pool of dust and takes one back; a bucket that picks up a pool and pours it elsewhere, its kind kept on the bucket (`void_reclaimer:dust_kind`), would let a player move dust by hand as with every other fluid.
- (n1221k-idea-drone-links-follow) **A drone's links follow their block when a station is assembled or set down** (from station-keeps-glue): a Helper Drone knows its chest, pad and tank by where they stand, so lifting a base into a station, or setting it down, stops every drone of that base until each is linked again. The Far Screens list already follows its machines (`control/BlockFinder`).
- (n1221l-idea-recall-far-vessel) **The recall key reaches an anchor on a vessel that has unloaded** (from tether-ship-away): a Tether Anchor on the ground is recalled to from any distance in its dimension, one aboard only while its vessel is loaded, so the recall fails when it is wanted most. The teleport would wake the vessel first, then set the player down beside the anchor for the same energy and cooldown.

## Decisions pending (for the owner)
- (n1221k-q-portal-shells-drones) A parked shell or a Helper Drone aboard a ship stays behind when the ship crosses the Atmospheric Portal, and nobody is told. Left as it is (known issue `portal-leaves-shells-drones`) until the owner picks: take them along, or turn the ship back with a line.
