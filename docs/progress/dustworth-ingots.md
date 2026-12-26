## Replicator: what needs an ingot has a worth in dust (2026-12-26, dustworth-ingots)
The owner's Build it on `q-41tqb`; it settles `n1226r-recycler-parts`.

- **`DustWorth` no longer waits for ever on a circle.** Gold, copper, zinc, redstone and the like are made only from themselves in another shape (an ingot from its nuggets and its block). When nothing more can be priced, the search finds the things that wait on nothing but each other, counts them as none as an input, and goes on for what needed them. They keep no worth of their own, so the Recycler still leaves a gold ingot. What only waits on a circle, a Motor say, is never taken for one, and the order of the recipes changes nothing: all 3,663 ways the game loads give the same answer forwards and backwards. It takes about 30 ms, once per recipe load.
- **A worth found without leaving a circle out stays** (decision below), so no item that had a worth changed.
- **Iron is not one of them.** The task and the older notes say an iron ingot has no worth. It has one, and had before: the Fabricator makes it from 4 Metallic Dust. So the Recycler gives 3 dust for an iron ingot, as it did; not touched here.
- **No recipe loop pays** with the new worths (`noRecipeLoopPaysInTheRecycler`): 0 loops, so nothing joins `#void_reclaimer:never_recycled`. The recipes that give dust for an input no dust pays for are 82 now. The Light Ion Drive fell from +104.75 to +26.75, the Ion Drive from +82.5 to +4.5, and the Core Mk III is off the list. New on it: extending a map +12, the Powered Press +9, a Power Cell +7, a Motor +1.5 and a TFMG Steel Mechanism +0.125.

**Mend prices that changed, a stage (a fifth of the worth):** four, each free in dust before. Light Alloy Plating and its stairs 0.4, its slab 0.2, the Light Cover Frame 0.52. No other block that wears changed.

**What got a worth that had none, 127 items, in dust:**
- Ours: Jump Drive 656, Survey Scanner 240, Folded Solar Wing 225, Solar Tracker Mk II 167.78, Powered Press 128.22, HUD Link Mk II 108, Superconductor 104, Power Cell 36, Solar Panel 28, Circuit 12, Motor 10.22, Light Cover Frame 2.61, Light Alloy Plating and its stairs 2, its slab 1.
- The game's: Recovery Compass 124, Crafter 20, Spyglass 18, Compass and Map 16, Piston, Sticky Piston, Detector Rail and Activator Rail 4, Lantern and Soul Lantern 3.56.
- Create: Schematicannon 72, Pulse Timer 18, Speedometer, Stressometer, Packager and Repackager 16, Track Station 8, Redstone Requester 4, Industrial and Weathered Iron Window 3 (pane 1.13), Copper Backtank 2, Cart Assembler, Sticker and Copper Diving Boots 1.78, Brass Tunnel 1.5, Steam Engine 0.89, Brass Funnel 0.75, Ornate Iron Window 0.67 (pane 0.25), Clutch, Gearshift, Mechanical Pump, Gantry Shaft and Flywheel 0.22.
- TFMG: every Multimeter (17), Voltmeter, Polarizer and Steel Distillation Controller 16, Concrete Hose 13.72, Flarestack 11, Exhaust 6, Electric Diode 2, Air Intake 1.26, Coke Oven 1, Turbo 0.89, Engine Gearbox 0.67, Industrial Mixer 0.33; 0.22 each: Radial Engine, Winding Machine, Electric Pump, Steel Gearbox, the Steel, Lead, Cast Iron, Aluminum and Nickel Flywheels, the Brass, Steel, Aluminum, Cast Iron and Plastic Pumps; the large Steel and Aluminum Cogwheels and the Transmission 0.11, the small Cogwheels and the Electrician's Wrench 0.06.
- Simulated: Laser Pointer 18, Gimbal Sensor 16, Redstone Magnet 2, Copper Handle 1.33, Directional Gearshift 0.44.
- Create Propulsion: Liquid Burner 20, Vector Thruster 17, Liquid Vector Thruster 16.44, Solid Fuel Thruster 2.78, Ion Thruster 1, both Tilt Adapters 0.67, Thruster 0.44.
- Crafts & Additions: Portable Energy Interface 1, Redstone Relay 0.59. The advanced electricity addon: Air Hose 10.5, Flare Stack 4, Pylon Top 3, Flare Stack Pipe 2, Air Pump 0.89, Subsea Converter 0.48, Pole Lightning Rod and Relay 0.44. Advanced Computer Technic: Radio Tower 9, Satellite Dish 0.22. CC: Tweaked: Turtle 28.

Tests: `DustWorthTest` (a circle of three shapes and what needs it, a circle with a way in from dust, a circle behind another, a way that would undercut, a long chain listed last first; the three about circles and the undercut one in both orders) and the GameTest `aMotorHasAWorthAndAnIngotNoDustMakesHasNone`. Run beside them: `RecyclerLoop`, `RecyclerRules`, `BlockWear` and `ReplicatorGameTests`.

Seen to fail: eight faults, all caught. Unit: circles never opened (no Motor), everything that waits taken for a circle (no Motor), a later way let undercut (20 became 5), the rounds not counted afresh after a new price (the long chain worth 0), a circle's own things priced. GameTest: circles never opened (the Circuit has no worth), the undercut (a Relay 159, not 195), a price given to a circle (a gold ingot worth 1).

Not seen in a client: no text or screen changed; the Swarm's mend takes a little dust for the four blocks above.

Known issues: none.

## Decisions pending (for the owner)
- (n1226i-dustworth-keeps-prices) **A worth found without leaving an ingot out stays.** Many things have two ways: dust alone, or less dust and some parts. With the parts' gold and redstone counted as nothing, the second way looks cheaper than it is. Built: it prices only what has no other price, so nothing that had a worth changed. The other option is the plain cheapest way: 244 items would fall. A Relay would go from 195 to 159 and a Hull Link from 6 to 1; Create's andesite alloy (0.89), Aeronautics' Steam Vent (80) and many more would go to nothing, so the Recycler would refuse them. Mending a stage would cost less too: a Viewport 0.05 for 0.3, Armored Plating 0.6 for 1.
