## Machines: mirrored light speeds Spires and Greenhouses on Earth (2026-12-09, swarm-earth-light)

- The owner's answers of 2026-12-06 (rows n1206d-swarm-earth, n1206f-swarm-earth-speed): the swarm's light satellites brighten Ruined Earth's sun, up to +50% at 500 light satellites, rising evenly from none. `dyson/MirroredLight.factor(light, bonus)` is 1 + bonus x (light / 500), capped at 500; `MirroredLight.at(level)` is that on Ruined Earth (the light count from deep space's attachment, `DysonSphereData.lightSatellites`, so the mapping share beams none) and 1 anywhere else. Config `dyson.earthLightBonus` (0.5).
- A Terraforming Spire's charge gains the factor each tick (a pulse costs the same). A Greenhouse's oxygen a second and the water it drinks both scale by it (rounded), on top of its sun and Earth's sky-era share.
- CC: `getMirroredLight()` on both the Spire and the Greenhouse, the factor (1 off Earth); `docs/CC_PERIPHERALS.md`. Design: `docs/design/earth.md`, "Mirrored light"; `docs/design/machines-and-materials.md`, "Earth".
- Tests: `MirroredLightTest` (unit: none, half, full, past full, a negative count, a negative bonus); `SpireCostGameTests.aFullSwarmsMirroredLightChargesATowerFaster` (the steepest charge step at 64 RPM with 0, 500 light, and 500 all mapping satellites: 1.5 times, then 1 time; the peripheral says 1.5); `GreenhouseGameTests.aFullSwarmsMirroredLightSpeedsAGreenhouseOnEarth` (restored sky, 500 light satellites: 1.5 times the oxygen from 1.5 times the water; the peripheral agrees); `CCPeripheralGameTests` lists the new function and reads 1 in deep space for both blocks.
- Seen to fail (`tools/fault.py`): unit, 3 of 3 (the cap at 500 dropped; a negative bonus let through; a negative count let through); GameTest, 5 of 5 (the Spire's charge without the factor; the Greenhouse's oxygen, then its water, without it; the light read as every live satellite; both peripherals saying 1).
- Not seen in a client: no new text a player reads but a config tooltip and the CC docs.
- Old wording: none.
- A fix for the parent branch's test (swarm-mapping-split): `SwarmDishGameTests.halfTheSwarmMappingHalvesADish` shared the batch `swarm_dish` with the two-dish test, and the two set the world-wide swarm over each other (this branch's verify: "took 153, not 26 satellites' 78" and "take 0/0"); it has a batch of its own now, `swarm_dish_split`.
- Known issues: the goggles do not show the factor yet.

## Decisions pending (for the owner)

- (n1209j-light-lua, OPEN) The CC name and value: `getMirroredLight()` on both blocks, the factor (1 to 1.5). Default taken as listed. Other options: the bonus alone (0 to 0.5); a percent (0 to 50).
- (n1209j-light-water, OPEN) Whether a Greenhouse in mirrored light also drinks more water. Default taken: yes, water scales with oxygen, so a bucket still makes the same oxygen and only the speed rises. Other option: water stays the same, so the light makes oxygen from nothing.
- (n1209j-light-night, OPEN) Whether the Spire's bonus holds at night. Default taken: yes, day and night (the Spire's charge reads no sun today; the satellites beam round the clock, as row n1206g-swarm-earth-days lights restored sectors at night). Other option: only while Earth's sun is up. The Greenhouse makes nothing in the dark either way.
- (n1209j-da-light-goggles) The factor is not on the goggles or Jade in this PR, so it needs no client look; a later UI PR can add a line. Wording and layout; decided alone.
- (n1209j-da-light-batch) The two GameTests share a batch of their own (`earth_mirrored_light`): both set the world-wide sphere, which every Spire and Greenhouse on Earth reads. Test; decided alone.
- (n1209j-da-light-test) The Spire test compares the steepest charge step over ten ticks, not the total, because Create drops a sourceless shaft's speed now and then. Test; decided alone.
