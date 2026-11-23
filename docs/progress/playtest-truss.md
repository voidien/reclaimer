## Toward the first Dyson truss: the Heater on one panel, and the death loop (2026-11-23, playtest-truss)

**What it was:** the start of the fourth leg of the survival playtest, in the test client on the Omen (world `vrstar1`, `main` at `1c04e0ff9`), from tier 2 (51 satellites, no truss) toward a first Dyson Shell Truss Module. It was paused after 14 minutes of play, when the owner's answers to 39 page rows came in and the builds they asked for went first. **No truss was made and none was launched.**

**Played on real recipes and real machines:**
- **Fabricator:** 6 iron ingots (4 Metallic, 2 s each) and 4 Solar Panels (2 iron, a redstone, 4 Metallic, 16 Silicate, 5 s each).
- **Water:** 1 Crushed Cryo-Ice in the Basin on the fuelled Heater melted at once; the pump moved it to the Spout; an empty bucket took 1,000 mB from the Spout and poured it into the Basin (the bucket clicks of 2026-11-23).
- **The Heater on one Solar Panel:** superheat takes 40 FE a tick and one panel gives 10. The Heater spends 40 the moment it holds 40, so it is Seething for one tick in four and cold (or Kindled, with fuel) for the other three: its block state flips five times a second for as long as the panel is lit, and its 8,000 FE buffer never fills. Read from the block: energy 30, 20, 30; state seething, none, none, seething. Purified Water, a superheated recipe, did not start in 12 s. Nothing says what is missing. It is a known issue below and the idea `n1123e-heater-steady`; no fix was made, since which behaviour is right is the owner's (a row, `n1123f-heater-steady-choices`).

**The death loop at tier 2, played after an error of mine:** a teleport of mine for a click put the Mech's feet inside the Basin's block, and 14 s later the body died of the crash rule ("Dev experienced kinetic energy"). No player gets there that way, but what follows a death was then played to its end:
- The death screen says "Signal lost. The body is gone; I am not. Restoring from the last backup." and offers only Respawn: this world has no charged Backup Core.
- Respawn is a bare Drone (12 health, 18 slots, 10 b/s) at the world's spawn, 670 blocks from the base. The dust is kept. A HUD mark "WRECK 670 b" points home.
- The wreck is the Mech itself ("Remote Shell", every part at half condition), and it drifts: 27 blocks in 6 minutes (0.075 b/s, 270 blocks an hour), away from the base.
- A right-click on it salvages 18 stacks at a time: "Salvaged 18 stacks; 24 more will not fit". Three clicks emptied it (18, 18 and 6: the items, then the Mech's 13 sections as items, then the Core Mk II and the tools) and the wreck was gone. The issued Thruster Mk I did not come back.

**What stood in, and my two errors, named as mine:**
- The death itself (my teleport into a block), above.
- Between salvage clicks the pockets were emptied into a chest by command, standing in for stowing by hand. My stow script then wrote 9 stacks past a chest's 27 slots and cleared them from the Drone: nine Mech sections were deleted (a thigh, two shins, a foot, two upper arms, two forearms, a hand). The body was given back by `/void_reclaimer body preset @s mech full`, not rebuilt in the Body tab, so the rebuild from half-condition parts was not played.
- The later client looks of this day's builds were taken in this world, on that preset body. After them the Basin's 1,000 mB of water was found gone (11:25); the cause was not looked into (a Fluid Pipe and the leg's pump touch that Basin).

**Not played:** three more panels (40 FE a tick) and Purified Water; whether Coolant (Purified Water and Crushed Cryo-Ice, no heat) wins over "water from cryo-ice" (heated) when both match on a hot Heater; the Slurry, three Thermal Shielding Tiles, the truss on the single rigs and a launch.

**Known issue:** A Heater fed less than its 40 FE a tick flips between Seething and cold (or Kindled) every few ticks, never fills its buffer and never starts a superheated recipe, and nothing says it needs more power.

**Not issues, noted only:** a plain click on a Heater with a block in the hand shows its readout and places nothing, and a sneaking click places it, as with any container; a search for "solar panel" in the Fabricator lists ours and Crafts & Additions' three.

## Ideas for the owner
- (n1123e-heater-steady) **A Heater on too little power should hold steady or say so.** Either it seethes only from a reserve (and then runs it down), or it stays Kindled and its goggles read "needs 40 FE a tick, gets 10". Today it flickers five times a second and looks broken. (Running row `n1123f-heater-steady-choices`.)
- (n1123e-wreck-drift) **A wreck beside the player's own machines drifts away.** At 270 blocks an hour a player who takes an hour to fly 670 blocks back finds the wreck a long way off. It could hold still when it is made within a few blocks of a placed block, or stop drifting after a minute.
- (n1123e-death-trips) **Say on the death screen what the walk back will take.** The Drone holds 18 stacks and the wreck held 42: three trips, with somewhere to empty the pockets between. One line, "Your body's wreck holds 42 stacks; this Drone carries 18", would say so before the flight.
