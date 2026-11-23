## The first Dyson Shell Truss Module, made and launched (2026-11-23, playtest-truss2)

**What it was:** the rest of the fourth leg of the survival playtest, in the test client on the Omen (world `vrstar1`, `main` at `f4ee285b3`), 30 minutes by the clock. It went from tier 2 (51 satellites, no truss) to **one Dyson Shell Truss Module made on the single rigs and launched**: `dyson get` reads "51 satellites, 1 truss modules". Every machine step ran on its real recipe; the two powders, most of the cryo-ice and the carrying were given, as listed under "What stood in".

**Played on real recipes and real machines:**
- **Four Solar Panels on the Heater:** the three panels from the chest went on by a sneaking click each, on the Heater's south, north and bottom faces (the fourth was on its east). All four are lit, the one underneath too. The Heater then reads Seething in every sample, with its buffer level (40 FE a tick in, 40 out).
- **Purified Water:** 1 Crushed Cryo-Ice clicked into the Basin melted in about 4 s, and the 250 mB of water was Purified Water 12 s later. The Spout's 1,000 mB of water, taken by bucket and poured into the Basin, was Purified Water in under a minute.
- **Coolant Fluid, and the question the first part left open:** with Purified Water and Crushed Cryo-Ice both in the hot Basin, Coolant is made first (250 mB, about 10 s). The "water from cryo-ice" recipe only runs on ice that has no Purified Water left to pair with: I clicked a stack of three in beside 250 mB, got one Coolant, and the other two ice melted into 500 mB of plain water. Two more ice beside 500 mB gave the rest: 750 mB of Coolant in the Spout, the truss's three fills.
- **Liquid Silicon and Slurry:** three Pure Silicon Dust in the hot Basin were 750 mB of Liquid Silicon in 20 s; three Fine Carbon Powder clicked in after them were three Silicon-Carbide Slurry, one every 4 s.
- **Tiles:** the three Slurry on the Press's Depot were three Thermal Shielding Tiles, 6 s each at 16 RPM.
- **The Zero-G Precision Frame** by hand: two loops of Deployer (graphite), Deployer (sheet), Press, the part carried between two Depots. No step failed or mis-pressed.
- **The truss** by hand: three loops of Deployer (Tile), Deployer (sheet), Spout (Coolant), Press. Twelve station steps and six loads of the Deployer's hand, none failed. The Spout was empty after the third fill.
- **The launch:** a click with the truss on the Launch Controller loaded it. It did not wind up (see the rain, below); once the weather was clear it wound up in 20 s and launched.

**Findings:**
- **Rain dims the sun in deep space, unseen.** Vanilla's weather cycle runs in deep space, where nothing shows it. While it "rains" the effective sky light is 12 of 15, so a Solar Tracker gives 80% of its stress and a Solar Panel 8 FE a tick for 10. The Launch Controller at 64 RPM needs 2,048 SU, exactly one Mk II's full output: in the rain its network read 1,638 of 2,048 and it stood still with the truss loaded, with no word why. The Heater on four panels ran its buffer down (62, 54, 46 FE) and would flicker again in a long rain. A known issue below and the idea `n1123h-space-rain-sun`.
- **The hot Basin eats the Slurry.** The first three Slurry lay in the Basin's output for 8 s, and then the Heater's heat turned them, one after another, into 750 mB of Levitite Blend ("levitite blend from slurry" is a heated recipe, and a Basin's recipes read its output too). All three were gone in 20 s. The second three were taken out with an empty hand as soon as the third was mixed. Liquid Silicon needs the heat and the Slurry is made from it in the same Basin, so the natural place to make Slurry is the one place it does not last. The idea `n1123h-slurry-levitite`.
- **A pump on the Basin takes what is poured in.** Create's pipes draw from a Basin's input tank as well as its output: Purified Water poured in by bucket went straight back to the Spout until the Spout was full (1,000 mB), and only the 250 mB that did not fit stayed to become Coolant. It is also where the first part's 1,000 mB of water had gone. With one Basin, one pump and one Spout the fluids are juggled by bucket: the Spout holds one fluid, and whatever does not match it stays in the Basin. Create's rule, not ours; noted for the day a second Basin is the answer.
- **Surplus cryo-ice melts.** A click puts the whole held stack in the Basin, so ice beyond what the Purified Water can pair with becomes plain water on a hot Heater. Noted only.

**What stood in:**
- **Given by command:** 5 of the 6 Crushed Cryo-Ice (one was in the chest), 6 Pure Silicon Dust and 8 Fine Carbon Powder (no washing fan or Millstone stands in this world; the two graphite for the Frame were pressed for real from two of the powder).
- **Carried by command:** the three Solar Panels, the eight Micro-Alloy Sheets and a bucket from the chest 20 blocks off; single items split off a stack for the Deployer's hand.
- **Clicks** were made with `debug use` (the server's half of a right-click, on the face nearest the eyes) from spots reached by `/tp`.
- **The body** was the preset Mech of the first part.
- **The weather** was set clear by command to see the launch.
- **The machines** stood from the earlier legs, some placed by command then.

**Not played:** the powders' own steps (Silicon Grit through a washing fan, Carbon Flakes through a Millstone, Raw Ice Shards through Crushing Wheels); a belt line for 50 trusses (the Dyson objective reads "0 / 50 truss modules (tier 3)"); the 750 mB of Levitite Blend still in the Basin.

**Known issue:** While vanilla's rain runs in deep space (nothing shows it there), Solar Trackers give 80% of their stress and Solar Panels 8 FE a tick for 10, so a network sized to a tracker's full output stops: a Launch Controller at 64 RPM on one Mk II stood still with its payload loaded.

## Ideas for the owner
- (n1123h-space-rain-sun) **The sun in deep space should not dim in rain.** Deep space has no weather to see, yet vanilla's rain cycle takes a fifth off every Solar Tracker and Solar Panel there, and a launcher on one Mk II stops with no sign why. Read the sky light without the rain's darkening in deep space (`Sunlight.at`, shared by the trackers, the panels and the Backup Core), or keep deep space's weather clear for good. Ruined Earth keeps its rain.
- (n1123h-slurry-levitite) **Slurry should outlast the Basin it is made in.** On a lit Heater the Slurry turns into Levitite Blend 8 s after it is mixed. Either "levitite blend from slurry" asks for something more than heat (a second ingredient, so it is a choice), or the Thermal Shielding Tile is pressed from something the Basin gives as a fluid, or a line in the Tile's or the Slurry's tooltip says "take it out, or the heat makes Levitite of it".
