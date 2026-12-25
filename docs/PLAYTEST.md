# Void Reclaimer playtest checklist

From the first grain of dust to the first Dyson launch. Written from the code and the recipe data on `main`, not from a play-through, so a step that doesn't behave as written is exactly what to report.

**How to use it.** Work top to bottom. Each stage has *Do*, *Expect*, and a **Skip** line: commands that jump past the waiting, so you can test a later stage without playing the earlier ones. Ticking a box means it matched. Anything that didn't: note the stage, what you did and what happened (screenshot if it is visual).

## 0. Setup
- [ ] Launch with `./gradlew runClient` (Sodium, ModernFix, FerriteCore and ImmediatelyFast load with it) or a build with the same mods.
- [ ] Make a **new** world. The `voidReclaimerStarterNebula` game rule (off by default) puts four small dust pockets 450 blocks from spawn, but it is locked in when the world is first entered, so decide at creation. With it off the first cloud may be far away; use `dust locate`.
- [ ] Allow cheats (the commands below need op). Stay in survival to play; use creative only to look around.
- [ ] Mods > Void Reclaimer > Config opens a settings screen. Change `body.minLight` (client > Body) and check it saves.

Handy commands (op):
| Goal | Command |
|---|---|
| Nearest dust cloud | `/void_reclaimer dust locate` |
| Nearest asteroid | `/void_reclaimer asteroid locate` (or `... locate large`, `giant`) |
| Dust (clamped to your storage) | `/void_reclaimer dust set @s void_reclaimer:metallic 200` (also `silicate`, `ice`, `carbon`) |
| Energy | `/void_reclaimer energy set @s 100` |
| Unlock a milestone | `/void_reclaimer milestone grant @s void_reclaimer:expansion` (`revoke` undoes it) |
| Ready-made body | `/void_reclaimer body preset @s drone|mech|colossus [full]`, `/void_reclaimer body reset @s` |
| Dyson counters | `/void_reclaimer dyson set satellites 60`, `... trusses 50`, `/void_reclaimer dyson get` |
| Items | `/give @s void_reclaimer:<item> <n>` |
| Fly to a place | `/tp @s x y z` |

Keys: **R** Replicator, **Z** dampener, **B** sensor pulse, **N** cloud scanner, **G** hold to recall to a Tether Anchor, **the key under Esc** (grave accent) module wheel, **Left Alt** hold to free look, **V** creative thrusters.

## 1. Spawn and flight
- [ ] A new world puts you in deep space: black sky, stars, a small distant sun, no gravity, no hunger bar (an energy bar sits in its place).
- [ ] WASD thrust along where you look, Space and Shift go up and down. Top speed is about 10 m/s for the starter drone. With the dampener on (Z) you stop when you let go; off, you drift.
- [ ] Drifting through space shows specks streaking past; speed and dampener state show in the bottom-left cluster once the HUD Link is installed (before it, only warnings show).
- [ ] You look like a small rusty gyroscope in third person (F5), brighter than pure black; clean brass and iron once a Core Mk II is fitted.
- [ ] Energy slowly charges in sunlight and drops with thrust. At 0 you are in low power: thrusters offline, no damage.
- **Skip:** `/void_reclaimer energy set @s 100`.

## 2. First dust
- [ ] Find a cloud (`dust locate`, or fly toward the starter nebula). Inside you feel drag and the dust meter fills; flying through gathers far more than sitting still.
- [ ] Dust is per kind (Metallic, Silicate, Ice, Carbon) and stops at the storage cap (200 per kind at the start).
- **Skip:** `/void_reclaimer dust set @s void_reclaimer:metallic 200`, same for the others.

## 3. Replicator and the first body parts
- [ ] **R** opens the Replicator; the game keeps running. Tabs: Tools, Modules, Parts, Blocks, Raw, Logs, Body. Locked recipes show `???` and a hint.
- [ ] Awakening is granted at once (Scaffold, Dust Sensor, Thruster Mk I, Rotor Arm). **First Dust** appears with the first dust and unlocks the Drone Kit, Core Mk I, tools and the four Raw recipes.
- [ ] You start as a Drone (Body tab: Drone, every section installed), so no kit comes first. Queue a job such as the Dust Sensor. Dust is taken when queued; cancelling refunds it. A finished job lands in the inventory (or the buffer; "Collect output").
- [ ] Body tab: install parts from the inventory; wrong ones are dimmed with a reason. Check locked inventory rows grey out and storage pods unlock more.
- [ ] Craft a **Dust Sensor** and install it in a sensor slot: readout inside a cloud, **B** pulse (5 energy, 10 s cooldown), **N** scanner mesh.
- [ ] Jobs pause in low power.
- **Skip:** `/void_reclaimer milestone grant @s void_reclaimer:first_dust`, fill dust, then wait out the 80 s or use a smaller part.

## 4. Tools and structures
- [ ] **Scaffold** (8 per job). Place blocks by hand. **First Structure** is a first base: make a **Backup Core** (it opens at First Dust and costs all four dusts) and place 10 blocks for its platform; it unlocks the Tether Anchor and Brass Trim. Ten blocks alone are not enough.
- [ ] **Nanite Swarm** (tool module, empty hand): right-click builds the offhand block or Scaffold in empty space ahead; sneak + scroll changes range (outline shown). Costs energy.
- [ ] **Salvage Tool** breaks Scaffold, Tether Anchor and Backup Core with no drop and refunds dust.
- [ ] **Tether Anchor**: right-click to clip; you drift up to 16 blocks then get pulled back. Hold **G** to recall (long hold teleports for 25 energy, 60 s cooldown).
- [ ] **Backup Core** (up to 3 per player, charges cost 10 metallic + 10 silicate). Die with `/kill @s`: the death screen offers charged cores; the "WRECK n b" marker points at your items once the HUD Link is installed. Two dust kinds reach **Diversified** (Solar Core, Electrolyzer, Spinner, Cloud Siphon).
- [ ] **First Structure** opens the **Remote Shell: Diver** (140 Metallic, which a new Drone holds): use it, fly up to the Diver it sets down and right-click it to climb in. The Drone stays parked. A Diver Suit offered to the Drone's core socket is refused and says so.
- **Skip:** `milestone grant @s void_reclaimer:first_structure` and `diversified`, then `body preset @s diver`.

## 5. Asteroids and the Mech
- [ ] `asteroid locate`, fly there. Rock can't be broken by hand or any other tool.
- [ ] **Mechanical Drill** (tool module) breaks it, drops nothing and refunds dust of the rock's kind; **Matter Harvester** drops the block. Both cost energy and stop in low power.
- [ ] Fill any one dust kind to its cap: **Expansion** unlocks the Mech parts, Core Mk II, Storage Mk II, Thruster Mk II.
- [ ] **Remote Shell: Mech** (215 Metallic: fit a Storage Mk I first): use it, fly up to the Mech it sets down and right-click it to climb in. The Drone stays parked. A Mech Torso offered to the Drone's core socket on the Body tab is refused and says so.
- **Skip:** `milestone grant @s void_reclaimer:expansion`, then `body preset @s mech`.

## 6. Nebula materials (Create)
You need Create machines for this stage: Basin, Mechanical Press, Millstone, Crushing Wheels, Encased Fan, Blaze Burner, Deployer, Spout, Depot, a rotation source (a creative motor is fine). The Replicator's **Raw** tab makes the four raw items: 8 dust of a kind gives 4 items.
- [ ] **Ice:** Raw Ice Shards > Crushing Wheels > Crushed Cryo-Ice > heated basin > Water > superheated basin > Purified Water. Water Bucket in an Encased Fan blowing through Powder Snow > Packed Ice + empty Bucket (freezing). Packed Ice > Press > Coolant Frame Plate. Purified Water + Crushed Cryo-Ice > basin > Coolant Fluid.
- [ ] **Carbon:** Carbon Flakes > Millstone > Fine Carbon Powder; + Water > basin > Carbon Paste > Press > Carbon Composite Plate; Powder > Press > High-Purity Graphite; Silicon-Carbide Slurry (powder + Liquid Silicon) > Press > Thermal Shielding Tile; Slurry + Composite Plate > compacting > 2 Silicon-Carbide Coating.
- [ ] **Silicon:** Silicon Grit > Encased Fan washing > Pure Silicon Dust > heated basin > Liquid Silicon. A Spout over a Depot that holds a **Wafer Mould** (the Replicator, dust only) casts 250 mB Liquid Silicon into a Quartz Wafer and leaves the mould; an empty Depot casts nothing. Liquid Silicon + Metallic Grains > Doped Silicon Ingot; Wafer + Carbon Thread > Deployer > High-Efficiency Solar Cell; Doped Ingot + Create Electron Tube > Advanced Sensor Unit.
- [ ] **Metallic:** Metallic Grains > Encased Fan blasting > Refined Metal Nodule > Press > Micro-Alloy Sheet.
- [ ] **Electrolyzer** (shaft through two opposite faces, 16 RPM minimum, water in by pipe): 250 mB water makes 125 mB Oxygen + 250 mB Hydrogen. Oxygen + Hydrogen > superheated basin > Nebulite Propellant. **Spinner**: 1 graphite > 2 Carbon Thread.
- [ ] Making one item from each chain (Coolant Frame Plate, Carbon Composite Plate, High-Efficiency Solar Cell, Micro-Alloy Sheet) reaches **Starship** (see stage 8).
- **Skip:** `/give @s void_reclaimer:micro_alloy_sheet 16` (and the other item ids, e.g. `high_purity_graphite`, `carbon_composite_plate`, `high_efficiency_solar_cell`, `thermal_shielding_tile`, `quartz_wafer`, `carbon_thread`), and `/give @s create:precision_mechanism 4`.

## 7. Frame and payloads
Sequenced Assembly on a belt (Deployer, Spout, Press in order; the transitional item shows progress).
- [ ] **Zero-G Precision Frame**: Micro-Alloy Sheet base; Deploy Graphite, Deploy Micro-Alloy Sheet, Press; 2 loops.
- [ ] **Dyson Swarm Satellite Payload**: Frame base; Deploy Composite Plate, Deploy Solar Cell, Spout Liquid Silicon, Press; 2 loops.
- [ ] **Dyson Shell Truss Module**: Frame base; Deploy Thermal Shielding Tile, Deploy Micro-Alloy Sheet, Spout Coolant Fluid, Press; 3 loops.
- [ ] RCS Thruster, Reaction Wheel Gyroscope and Atmospheric Catalyst Core also assemble (they are plain items for now; nothing uses them yet).
- [ ] **Sub-Light Quantum Receiver**: Micro-Alloy Sheet base; Deploy Solar Cell, Deploy Composite Plate, Deploy Precision Mechanism, Spout Coolant Fluid; no press.
- **Skip:** `/give @s void_reclaimer:dyson_swarm_satellite_payload 4`, `.../dyson_shell_truss_module 4`, `.../quantum_receiver`.

## 8. Launch Complex, the first launch
The Launch Complex replaced the Mass Driver on 2026-12-09 (`docs/design/plans.md`, "Launch complex"); the three Mass Driver blocks have no recipe now.
- [ ] At Starship the pinned objective becomes **First Launches** with a card, "What one satellite needs": a Swarm Satellite Payload, a **Launch Controller** (Replicator, at Starship) in the middle of one side of an empty 15 x 15 pad ringed by 55 Scaffold or Portal Frame blocks, 64 RPM or more at 2,048 SU on its shaft (one Solar Tracker Mk II geared up), and the payload loaded by hand, funnel or hopper.
- [ ] On firing: the launch rumble for a body on the pad, and `dyson get` rises by one; the objective moves on to **Dense Swarm**.
- **Skip:** `/void_reclaimer scene launch` builds a complete complex with payloads that launches on its own (2 satellites in under 40 s, seen 2026-12-20).
- [ ] Satellites: 1 to 50 is sky tier 1, 51 or more tier 2. Trusses: 50 is tier 3 (swarm lattice), 2000 is tier 4 (shell complete). Each tier adds an AI log entry (placeholder text).
- [ ] The Quantum Receiver turns once any truss is launched; its output grows with the trusses launched; a beam to the sun is drawn.
- **Skip:** `/void_reclaimer dyson set satellites 60`, `... trusses 50`, `... trusses 2000`.

## 9. Starship and bigger bodies
- [ ] **Starship** milestone: hold the four chain items. Unlocks Core Mk III, the five Colossus pieces and the Colossus Core Kit; the Colossus itself is its Remote Shell.
- [ ] A Colossus needs a Core Mk III. Note: very expensive parts exceed the base dust cap, so build storage pods first (`dust set` is clamped to your capacity).
- [ ] Look at each body in third person (use a lit room; the `full` presets show every module): Drone (gyroscope), Mech, Colossus. Camera distance grows with the body.
- **Skip:** `milestone grant @s void_reclaimer:starship`, then `body preset @s colossus full`.

## 9b. Round 2: screens, cameras and the start of the game
New since the last round. Each box is something to try; tell me what looks wrong or feels off (sizes, speeds and offsets are guesses).
- [ ] **Start:** in a brand-new world the AI log (Replicator Logs tab, and the toast) tells you to press R and build a Dust Sensor. You begin with 25 metallic, 30 silicate and 5 carbon dust, enough for the Dust Sensor, Thruster Mk I, Scaffold and Rotor Arm. **First Dust** and **Diversified** must *not* be unlocked yet; flying through a cloud unlocks them.
- [ ] **Hum:** before you have a Dust Sensor, face a cloud within 512 blocks: you hear the tone (no bar). With the sensor the bar and markers appear.
- [ ] **Dust meter** (top left): icon, bar and number per kind (placeholder icons: diamond, block, cross, disc). It dims after about 10 s without a change; with a screen open it shows the names.
- [ ] **Health bar:** one bar with `health / max` above it, longer and taller for a bigger body; try `body preset @s colossus`.
- [ ] **Replicator (R):** each unlocked recipe shows a description when you hover it and in the box under the list; prices are icon plus amount (hover an icon for held / needed); drag a waiting job in the queue to reorder it (the first one never moves); with JEI, hover a result and press R or U.
- [ ] **Inventory (E):** opens our screen: the rows your body has unlocked (the others darker), no armor or crafting slots, a 3D preview of your body and the dust reserves. Shift-click moves between the hotbar and the rows. The Replicator, Body and Logs tabs switch screens; R opens the Replicator.
- [ ] **Death:** `/kill` with a charged Backup Core: the death screen shows a card per choice (name, charge pips, distance) and a placeholder AI line under the score.
- [ ] **Orbit camera:** third person (F5), press O and move the mouse: the camera swings round the body without turning it; scroll zooms; O again eases it back. O in first person says it works in third person.
- [ ] **Photo mode (F8):** the HUD hides and the camera is free: drag with the left mouse button to look, WASD and Space/Shift to move (Ctrl fast), scroll for FOV, Q/E to roll, R resets roll, Enter takes a screenshot, Escape or F8 leaves.
- [ ] **Mech:** `body preset @s mech full`: it leans into its motion (forward, back, sideways), keeps the flying animation while cruising, its flames follow its feet, and swinging a tool moves only the right arm.

## 9c. Round 3: block info, Ponder and the first base (2026-11-04)
New tonight. Tell me what reads wrong, overflows or is missing.
- [ ] **Goggles:** wear Create's Engineer's Goggles and look at our machines: the Heater, Charging Pad, Relay (it counts the relays in its dimension), Backup Core, Electrolyzer, Spinner, Cloud Siphon, Shield Pylon, Quantum Receiver (its stress capacity now follows the shell), Probe Launcher, Launch Controller, Cargo Railgun and Catcher, Terraforming Spire, and on a ship the Ion and RCS Thrusters, Gyroscope, Chemical Thruster and Bio Engine. Each says what it is doing or what it lacks.
- [ ] **Jade:** the dev run has Jade. Looking at those machines shows the same lines under the block's name, with Jade's own energy, fluid and item bars. An Old Locker in a wreck shows nothing of what it holds. On a ship Jade needs Jade Sable Compat, which the dev run has (since 2026-11-20); a player adds it themselves.
- [ ] **Ponder:** hold W over an item, or `/ponder void_reclaimer:<item>`, for the Heater, Quantum Receiver, Probe Launcher, Relay, Charging Pad, Backup Core, Uplink Seat, Cargo Railgun (and Catcher), Ion and RCS Thrusters and Gyroscope (one scene), Bio Engine, Holo Projector, Station Core and Docking Clamp (one scene), Data Monolith, Launch Controller, Terraforming Spire, Helm and Shield Pylon. The words are guesses at what a player needs: tell me what's wrong or missing.
- [ ] **First base:** in a new world, ten placed blocks no longer reach First Structure; a Backup Core made, and ten blocks, do.
- [ ] **Heater:** under a Basin it heats as a Blaze Burner does, on Carbon Flakes, and Forge Energy superheats it.
- **Skip:** `/void_reclaimer milestone grant @s void_reclaimer:restoration` for the late machines, `/void_reclaimer dyson set trusses 40` for a Receiver.
- [ ] **Fabricator:** make one in the Replicator (First Dust) and right-click it. The list shows what you can make first, the rest greyed; hovering a row says what it takes and what you have. A chest touching the Fabricator counts too: put planks in one beside it and the sticks light up, and queuing takes the planks from you first, then the chest. Click queues one, shift-click fills the queue; click a job in the queue to cancel it and get its items back. The bar under the first job fills over 2 s, then the item lands in the output. JEI shows the Fabricator on crafting recipes. Try it on a station too. Give it Forge Energy (a Create Crafts & Additions source, or `/data merge block <pos> {energy:8000}`): it says "4x faster" and a job takes half a second. In a new world there is no crafting table recipe; the Replicator makes oak logs and planks. Search "tube": the Fabricator's own Electron Tube recipe takes iron, redstone, quartz and dust, and JEI shows it under a Fabricator tab. Press Grid, pick up a stack and click cells to lay ghosts: the recipe shows, and Make queues it from your inventory.
- [ ] **Fabricator, auto-crafting (a computer):** put planks in a chest touching a Fabricator and a CC computer beside it; in the Lua prompt `f = peripheral.find("Fabricator")`, `f.craft("stick", 2)` queues two jobs paid from the chest (no body needed), `f.setStock("stick", 12)` keeps twelve sticks in the chest and the output: it queues a job a second until they are there, then stops, and `f.getStock()` says `stocked`. Take sticks out and it makes more; take the planks out and the status reads `missing_items`.
- [ ] **Objectives:** open the Replicator's Logs tab: the next three milestones show at the top with their numbers, hint and bar, and they move as you play. In a new world: First Dust first.
- [ ] **Hull plates:** at First Structure the Replicator makes 8 Hull Plates; craft slabs and stairs, or cut them. At Expansion the Fabricator makes Light Alloy Plates (with aluminum) and Armored Plates (with iron). The Replicator also makes Viewports and Deck Grating: build a window and a catwalk, and look through both; six viewports craft sixteen panes, and a Mechanical Saw cuts a plate into two gratings. Eight Hull Plates around a dye paint them plum, cyan, pale, dark or hazard (yellow); the Replicator makes Hazard Plates too. Hull Doors and Hull Hatches (First Structure) open by hand and by redstone; place a hatch looking down into a floor hole, up at a ceiling or straight at a wall, and it sits flush there, hinged on the block you placed it against. At Diversified, build a wall of Sliding Hatches: they join into one door that slides into the wall by hand or redstone (try 4 x 3, and a computer's `setOpenness(0.5)` and `setSpeed(0.25)`). At Expansion, lay Iris Hatch segments in a square (up to 16 x 16) in a floor or wall: the blades draw back from the middle until the square is clear; fly a shuttle through a big one. Hull Frames lie along the face you place them on; Hull Trusses are see-through. At Diversified the Replicator makes Hull Lamps: dark until a cable gives them Forge Energy (or `/data merge block <pos> {energy:4000}`); touching lamps and Light Strips share it, a lever next to one switches it off, and the goggles say why a light is dark. Build a small ship from each grade and fly it: light alloy should feel lightest. Fly armored plating through the debris belt and into a rock: it should hold where light alloy breaks. Placeholder textures.

## 9d. Multiplayer (LAN and a server, 2026-12-11)
Void Reclaimer was built singleplayer first; this is the first time it is played by several people at once, so anything odd between players is worth a report.

**Hosting.**
- **Open to LAN** (Esc > Open to LAN, with cheats on for the commands above): the simplest. The host's game is the server; guests join from Multiplayer.
- **A dedicated server:** a NeoForge 21.1.265 (or newer 21.1) server with the same mods as the players, but not the client-only ones (Sodium, ImmediatelyFast; ModernFix and FerriteCore are fine on both). Accept the EULA, start it once, then stop it and edit `server.properties`.
- **Flying:** a server with `allow-flight=false` (the default) kicks a player who floats too long where there is gravity. Nobody in deep space is ever kicked for it (a body coasting round a big rock, or held on a deck, was, before the fix `deep-space-no-float-kick`); a body hovering on Earth on its thrusters was kicked before the fix `flying-kick`. With an older build, set `allow-flight=true`.
- **One config for everyone:** a server sends the values of its `config/void_reclaimer-common.toml` to every player who joins (and again when it reloads), and their games fly by those while connected; their own files are never written, and they are back on their own numbers when they leave (`config-sync`). Only the server's (the LAN host's) file matters. With an older build, copy the server's file to every player. A config file written by an older build keeps its old numbers: since `crash-softer` (2026-12-13) the crash defaults are `instantLimit` 62.5, `atTopSpeed` 0.5 and `wearsFirst` true, so edit those three in the server's `void_reclaimer-common.toml` or delete the file to get them.
- **Commands:** everything under `/void_reclaimer` needs op: on LAN, cheats on; on a server, `/op NAME` in its console.
- **Spawning:** new players arriving at the deep space spawn take the first free place on square rings round it, 8 blocks apart (`spawn.spread` in the config, 8 by default since `spawn-spread-8`; a config file written before keeps its 4), so two bodies never start inside each other.
- **Alone, before the test:** `/void_reclaimer debug standin add` puts a stand-in second player beside you wearing your body, and `debug standin follow` has it walk your path two seconds behind (`stop`, `remove`), to see another body from outside without a second person (`standin-player`).
- **Record the session:** at the start, the host (or an op) runs `/void_reclaimer debug record start`; it writes every player's position, speed, hold state, pull backs, ping and the server's TPS each second, and the joins, deaths, holds and the like, into `void_reclaimer/playtest/<date-time>/` in the server's folder (the game folder on LAN), until `debug record stop` or the server stops. When something odd happens, anyone with op types `/void_reclaimer debug record mark what happened` so it can be found later. After the test it goes into the server's bundle (§10).
- **Never miss a recording:** `-Dvoid_reclaimer.record=true` in the Java arguments starts recording on its own: on a dedicated server in `user_jvm_args.txt` (the server's `debug record`, from the moment it is up), and in each player's launcher profile (the client's recording, on joining any world). Then no one has to remember the start commands.
- **Recording (everyone):** each player runs `/vrclient record start` on joining and presses Backslash ("Mark This Moment (play-test recording)", rebind it in Controls) the moment something looks wrong (a snap, a stutter, a body in the wrong place), or `/vrclient mark what happened` in chat. The files land in the game folder's `void_reclaimer/playtest/`; after the test, `/vrclient record bundle` zips them with your log into the one file to send (§10).
- **Teleporting from a server console:** the console's commands run in the Overworld, so a plain `/tp` there says "Navigation error: no viable route". Name the dimension: `/execute in void_reclaimer:deep_space run tp NAME x y z`, or `tp NAME OTHER` from a player's chat.

**Check.**
- [ ] Each player spawns in deep space with a starter body, and sees the others' bodies, with their parts and size, moving smoothly.
- [ ] Flying beside another player: no rubber-banding, no kick. Note which of you was the host.
- [ ] Each player has their own dust, Replicator queue, milestones and Journal: one player's crafting or unlocks don't show for another.
- [ ] Two players aboard one ship: one at the Helm, one standing on the deck. Does the one on the deck stay put while the ship moves, on both screens?
- [ ] Remote control: each player links only their own shells and drones.
- [ ] **Bodies near each other (new since 2026-12-22):** each of you sets a Remote Shell down beside the other. A right-click on your own climbs in and leaves your old body parked, on both screens. On the other player's it says "This shell belongs to someone else" and nothing changes. Sneak and right-click on your own asks once before it scraps it.
- [ ] **A Diver with a Runner beside another player:** the bot leaves the pack, flies to its Fabricator and comes back, and the other player sees it fly and sees its crate. Two Divers with the same Fabricator as home: each gets their own stacks back, and nothing goes missing. Count one kind of item before and after.
- [ ] **A guest's parked body aboard the host's ship:** jump with it, then go through the Atmospheric Portal and back. It stands on the same spot of the deck each time, once. With its owner out of the game the portal leaves it behind and says so; a jump takes it along.
- [ ] **Two vessels joined by a docking connector, one of each player:** a jump by one takes both, with whoever stands on them. If your friend didn't expect that, say so: it is an open question.
- [ ] Stations and helper drones of two players near each other.
- [ ] Station marks: each player is marked only the stations whose Station Core or Anchor they placed (one with no recorded builder, placed by a machine, shows to everyone). `/void_reclaimer debug stations` and the CC Station Core still list every station.
- [ ] A player leaves and rejoins: their body, link and inventory are as they left them.
- [ ] The server's config reaches everyone: a player's log says `[config] flying on the server's void_reclaimer-common.toml` on joining, and `[config] back on this game's own` on leaving.
- [ ] Flying around inside the ship or station you last touched (where no Gravity Generator's field holds you: held, you walk, and the limit leaves you alone): thrust stops at 4 b/s from it ("Speed limit 4.0 b/s" shows above the speed), and a body coming in faster is braked, which drains energy as the dampener's brake does. Gentle enough, or too slow? The "Speed Limit Near Vessels" key (unbound: bind it in Controls) switches it off for you alone; the server's `flight.interiorSpeedLimit` sets the speed (0 turns it off for everyone).
- [ ] A guest standing on the deck of a fast-moving vessel (the Helm at full speed): no "moved too quickly" in the server log, no snapping back.
  Before the test, `tools/client-test/mp.sh check-held` runs this on the dev machine under 150 ms of lag: a second player let go three times from a deck at 60 b/s, then `PASS` or `WARN` from `debug speedcheck`'s pull-back counts.

Known, so you don't report them again: in the pack from 59246670b another player's thrusters show no exhaust trail and make no sound. Fixed on `main` since `remote-thrust` (2026-12-20, protocol 21): a pack built after it shows both.

## 9e. Sharing the play-test pack
- **The mod:** `./gradlew build` makes `build/libs/void_reclaimer-0.1.0.jar`.
- **What it needs** (the generated `neoforge.mods.toml` is the true list): Minecraft 1.21.1, NeoForge 21.1.265 or newer; GeckoLib 4.9.3+, Create 6.0.10 (6.0.x), Create Aeronautics 1.3.2 (1.3.x), Sable 2.0.6 (2.0.x), Create Crafts & Additions 1.7.2+, Create Propulsion 1.1.5 (1.1.x), TFMG 1.2.0+, and two small Create addons from CurseForge: Create: Advanced Electricity (`light_bulb_addon_create_crafts_and__addions`) and Advanced Computer Technic. Optional: JEI 19+, Jade 15.10+, CC: Tweaked 1.120.2+. For the client, recommended: Sodium 0.8.13, ModernFix, FerriteCore, ImmediatelyFast (the dev runs' versions are in `gradle.properties`).
- **Licences:** the two small Create addons are All Rights Reserved: never put their jars in a pack you hand out; each player downloads them from CurseForge. A Modrinth pack (`.mrpack`) can only link files on Modrinth (and GitHub or GitLab), not CurseForge, so it cannot carry them either. Check every other mod's licence before bundling its jar.
- **The easy way for a few testers:** make the instance in Prism Launcher (or the CurseForge app) with the mods above from Modrinth and CurseForge, add our jar, and share the instance's export as a CurseForge-format pack: it lists each mod that is on CurseForge by its id, so the launcher downloads it, and carries the rest inside as files: our jar, and any mod found only on Modrinth (check that one's licence first, or have testers download it). Testers import the file. A dedicated server gets the same mods' jars in its `mods` folder, minus the client-only ones.
- **The script (2026-12-12, `cf-pack`):** `./gradlew jar`, then `python3 tools/pack/cf_pack.py build` writes `build/pack/void-reclaimer-0.1.0.zip`, a CurseForge-format pack: `manifest.json` names every mod by its CurseForge project and file (from the committed `tools/pack/cf-lock.json`, so it needs no network), and our jar rides inside under `overrides/mods`. It warns when the jar is older than the last commit touching `src/`. `--minimal` leaves out the recommended mods (JEI, Jade, Sodium, ModernFix, FerriteCore, ImmediatelyFast). `python3 tools/pack/cf_pack.py server` makes a dedicated server folder (`build/pack/server`: the server-side mods from CurseForge's CDN, our jar, NeoForge installed; accept the EULA in `eula.txt` before the first start). After a dependency's version changes in `gradle.properties`: `resolve` (looks the files up on CurseForge), then `verify` (each CurseForge file must be byte for byte the jar Gradle tested), then `check`. CC: Tweaked is not on CurseForge in the build we need (no NeoForge build of 1.120.2 for 1.21.1), so its Modrinth jar rides inside the pack (`cf-pack-with-cc`, 2026-12-12; the default on `build` and `server` since 2026-12-23, `pack-cc-default`, the owner's call; `--no-cc` leaves it out) under `overrides/mods`, checked by SHA-1 against the lock (taken from the Gradle cache when it is the same file, else downloaded once into `build/pack/cache`), and `modlist.html` links its source, as its licence (the ComputerCraft Public License) asks; a pack built without it is `void-reclaimer-0.1.0-no-cc.zip`, and a tester who wants CC: Tweaked then takes it from Modrinth.
- **A pack for a newer build:** on the latest main, `./gradlew jar`, then `python3 tools/pack/cf_pack.py build` (add `--no-cc` or `--minimal` as wanted); it needs no network and warns when the jar is older than the last commit touching `src/`. Bump `mod_version` in `gradle.properties` to tell builds apart (the zip's name and the pack's version follow it). When a dependency's version changed in `gradle.properties`, `build` refuses until `resolve`, `verify` and `check` have run; commit the new `tools/pack/cf-lock.json`. When only our mod changed, testers need not import again: they swap the new `void_reclaimer-*.jar` into their instance's `mods` folder.
- **Every player on the same pack:** a client and a server whose network protocols differ refuse each other at the join (protocol 11 since `station-marks-own`, 2026-12-14), so hand out the new pack to everyone at once.
- **Importing it:** the CurseForge app imports the zip whole (Create Custom Profile, then Import). Prism Launcher imports it too (Add Instance > Import), but Create: Advanced Electricity's author blocks third-party launchers, so Prism shows it as a manual download: open its link, download the file, drop it in the folder Prism names, and the import carries on (checked with Prism 12.0.0, 2026-12-12). Every other mod downloads on its own.
- **Reaching a server over the internet:** on one LAN, nothing extra. Otherwise, for whoever runs the server (testers install nothing but the pack):
  - **Tailscale:** share the server machine with each tester (Share in the admin console); they add the machine's `100.x` address or MagicDNS name, port 25565. Each tester installs Tailscale.
  - **playit.gg** (no install for testers): the server machine runs the free playit agent, which gives an address such as `name.joinmc.link`; testers type it as a server address. The home IP stays hidden and no router is touched.
  - **Port forwarding:** forward TCP 25565 on the router to the server machine and hand out the public IP. Nothing to install, but the IP is public and the port is open to anyone; it fails behind an ISP's CGNAT.
  - **A rented server** (a VPS or a Minecraft host): upload the `server` folder; nobody's home machine needs to stay on.
  - **In Docker** (2026-12-12, `cf-pack-docker`, the owner's yes; off unless asked): `python3 tools/pack/cf_pack.py server --docker` also writes `build/pack/server/docker-compose.yml`, which runs that folder's own `run.sh` in a Java 21 container (`eclipse-temurin:21-jre`) as the folder's owner, the folder mounted as it is (so `debug record` bundles, `logs/` and crash reports stay in it), port 25565, the JVM let use 75% of an 8 GB cap, restarted up to 3 times after a crash. Accept the EULA in `eula.txt`, then `docker compose up -d` in the folder; `docker attach void-reclaimer` is the console (Ctrl+P, Ctrl+Q leaves it), `docker compose down` stops it and the world saves (Java runs as the container's first process and has two minutes; checked end to end on 2026-12-13, `docker-stop-saves`: before, a stop killed it unsaved). Worth it for a server reached from the internet (it keeps a bad mod away from the rest of the machine); on LAN or Tailscale plain `run.sh` does as well. RCON is not mapped: add `25575:25575` under `ports` when `mp.sh`'s `server cmd` should reach it.
  - Whichever way: keep `online-mode=true` in `server.properties` (each player signs in with their own account) and turn the whitelist on (`/whitelist on`, `/whitelist add NAME`). A dev client from `./gradlew runClient` has no real session and needs `online-mode=false` or a LAN world opened with `-PlanOffline` (section 9d): not for a server on the internet.

## 9f. A server that stays up (2026-12-23)
`tools/pack/server_home.py` gives the server folder of section 9e a permanent home with backups (`server-home`). HOME is any empty folder, PACK the folder `cf_pack.py server --docker` made.
1. `python3 tools/pack/server_home.py setup HOME --from PACK`. It starts nothing.
2. Read the EULA (https://aka.ms/MinecraftEULA); to accept it, write `eula=true` in `HOME/eula.txt`. A seed goes in `HOME/server.properties` as `level-seed=`, before the first start.
3. In HOME: `docker compose up -d`. It comes back by itself after a crash or a reboot, until `docker compose down`. A `/stop` in the game only restarts it.
4. Players: `python3 HOME/server_home.py console HOME "whitelist add NAME"`, and `"op NAME"` for whoever runs it.
5. Hourly backups: `systemctl --user link HOME/systemd/void-reclaimer-backup.{service,timer}`, then `systemctl --user enable --now void-reclaimer-backup.timer`. They need the account to stay on after logout (`loginctl enable-linger`). They are on the same disk as the world: copy `HOME/backups` to another machine now and then.
- **To put a backup back:** `docker compose down`, `python3 HOME/server_home.py list HOME`, `... restore HOME NAME`, `docker compose up -d`. The world that was there goes to `HOME/replaced/`.
- **A new pack:** `docker compose down`, `python3 tools/pack/server_home.py update HOME --from PACK`, `docker compose up -d`, and hand every player the matching pack.

## 9g. Players from outside: WireGuard (2026-12-23)
One private connection per player to the server of section 9f. A player reaches the game's port on this machine and nothing else (`tools/pack/wg_home.py`). LINK is any folder outside the repo; it holds private keys.
1. Once: `sudo pacman -S wireguard-tools`. On the router, forward UDP 51820 to this machine, and give this machine a fixed address there. If the router's own internet address differs from the one a "what is my IP" page shows, the provider shares addresses (CGNAT) and this cannot work until they give you one of your own.
2. `python3 tools/pack/wg_home.py setup LINK --endpoint HOST`, HOST being your internet address, or better a dynamic DNS name, since home addresses change.
3. `python3 tools/pack/wg_home.py add LINK NAME` for each player.
4. Put it in place: `sudo install -m600 LINK/wg-vr.conf /etc/wireguard/`, `sudo ufw allow 51820/udp`, `sudo systemctl enable --now wg-quick@wg-vr`. After a later `add` or `remove`: the same `install`, then `sudo systemctl reload wg-quick@wg-vr`, which drops nobody.
5. Give each player their own `LINK/players/NAME.conf` privately. They import it in the WireGuard app (https://www.wireguard.com/install/), switch it on and join `10.77.0.1` in Minecraft. One file works on one device at a time.
- **Is it up?** `sudo wg show` lists each player with their last handshake. A player can `ping 10.77.0.1`. No handshake at all: the port forward, the firewall or the address.
- **The address changed:** `python3 tools/pack/wg_home.py endpoint LINK HOST`, and hand every player their file again.
- The whitelist still decides who may join. Whoever plays on the server's own machine joins `localhost`; on the same home network, the machine's address there.

## 9h. Ship identity and the portal (2026-12-24)
- [ ] Build a new ship with a Helm: within a second it has a name of its own and a number (VR-0001). A ship from before today keeps no name until you give it one.
- [ ] Sneak and use the Helm, on foot and while flying: the ship's log opens. Rename the ship there, switch the transponder off: the other player's Mk II contacts call it "Vessel" again.
- [ ] Put Registry Plates on the hull, a row of four and a block of six: one large name with the number under it. Read it from 100 blocks away.
- [ ] Dock to a station and to another ship: the plate keeps showing its own ship's name. Undock: same name, same number, same log.
- [ ] Fly some way, jump once, crash once: the log counts each.
- [ ] Take two ships through one portal, the first left lying at the gate: the second comes out beside it, with room for whoever stands on its deck.
- [ ] Dock a ship with a piston door, open the door while docked, undock with it open: the door leaves with the ship.

## 9i. Bridges for more than one, and hangar bays (2026-12-24)
- [ ] One sits at the Helm, one at a Crew Station beside it. The second presses Take or Hand Over Controls (Enter): the one flying is asked, and hands over with the same key. The ship answers only to who has the controls.
- [ ] The one flying gets up, dies or leaves the game: whoever sits at the Helm flies.
- [ ] Go through the portal, dock and jump with both seated: both stay in their chairs. Then with the second standing on the deck: they stay on it, and both still see the ship on the other side.
- [ ] Lay Hangar Cradles in a rectangle inside a big ship, a little larger than the shuttle. Fly the shuttle in slowly, stop over the pad and let go of the keys: it is turned true, drawn down and held. Fly the big ship off and turn it: the shuttle stays.
- [ ] Hold a flight key in the parked shuttle: it leaves with a small push. Fly straight back in once it is clear.
- [ ] A comparator on the pad, wired to sliding hatches: they open for a ship coming or going and shut on a parked one. Keep the wire off the pad's own edge, where a signal switches it off.

## 9j. Pieces that do something (2026-12-25)
- [ ] Fill a Crew Locker, a Medicine Cabinet and a Cargo Crate aboard a vessel (the crate holds 27 stacks, as a chest). Fly, jump, dock, leave the game and come back: all is still there. The other player opens the same one while you have it open: you both see each change.
- [ ] Carry a full Cargo Crate with a Lifter from one vessel to the other.
- [ ] Put a drill and a locker on one piston or bearing: what the drill breaks is in the locker when it stops.
- [ ] Use an empty hand on a Suit Rack: every module you can take off hangs there, and the rack shows a suit only while a set hangs on it. Again: they go back on, each in its place, and the rack is bare. Then let the other player use it with a body of another size: what does not fit stays on the rack.
- [ ] Put a turtle in front of a Suit Rack and run `suit.swap()` while you stand still before the rack: your set changes. With the other player standing there instead, it changes nothing and says why: a turtle works only for the player who placed it.
- [ ] Put single things and whole stacks on a Wall Shelf and Tool Hooks, and take them back. Each place holds a whole stack; more than one of a thing shows as two.
- [ ] Lay an Intake with its mouth forward and a Dust Tank behind it, and fly through a cloud: goggles give the rate, 0.2 dust a block in the thickest dust, twice what a body gathers. Does it feel worth its place on the hull? In a comet's tail it scoops Comet Dust.
- [ ] Two Hull Redstone Links with the same two items, one on a lamp: they work over the gap between two vessels. Sneak with an empty hand on both to keep each to its own vessel: now each hears only links aboard its own vessel that are kept so too.
- [ ] Hit a vessel with an alarm light aboard: the light goes off, and the wall switch panel stops it.
- [ ] Paint a landing circle over 5 by 5 plates, a number on the hull and a warning sign at the airlock, once with Markings and once with the Stencil. Both must look right from 50 blocks away and as the vessel turns.
- [ ] Put up a glass dome and a wide window, and dye them. Walk under the dome, then bump into it with a vessel.

## 10. Report
For anything wrong, send: stage number, what you did, what you expected, what happened, the world's mods (Sodium and the others loaded?), a screenshot if visual, and `logs/latest.log` if the game crashed or errors showed in chat.

After a multiplayer test, each player runs `/vrclient record bundle` before leaving the world: it zips their recordings, `logs/latest.log` and the logs of their last two games, recent crash reports, the mod's config and a list of their system and mods into one file in `void_reclaimer/playtest-bundles/` (click the path in chat to open the folder). Send that one file. With `-Dvoid_reclaimer.record=true` in the launcher profile, leaving the world (by the menu, by closing the game's window, or by being kicked) makes the bundle on its own, though a crash does not: if you forgot the command, send the newest zip in that folder. If the game crashed, start it again, join any world and run `/vrclient record bundle` there: it takes the crash report and the crashed game's log. Whoever ran a dedicated server runs `/void_reclaimer debug record bundle` there after `debug record stop` (in the server console, or as an op) and sends the zip it names, `void_reclaimer/playtest-bundles/<date-time>-server.zip` in the server's folder: it holds the recordings, the server's log, recent crash reports and its mod list. With `-Dvoid_reclaimer.record=true` in the server's `user_jvm_args.txt` the zip is made for the operator: when `debug record stop` runs, or else when the server stops (the server log's `[playtest] server bundle:` line names it); send the newest one. Without that option, run the command by hand. A LAN host's own `/vrclient record bundle` already holds the server's recordings.

Whoever collects the zips runs `python3 tools/playtest_report.py *.zip > report.md` in a checkout of the mod's source: one Markdown report of the newest server recording in them, with every player's pull backs, snaps, carried moves, kicks and let-go grace, the marks, each client's frame rate, the bundles' systems side by side, and each bundle's crash reports and log lines naming the mod (`docs/debug-commands.md`, the report's paragraph). A weekend of several sessions: add `--all` for one report per server recording, oldest first, each with the clients that overlap it. A LAN host with the recording on finds two zips of their own (theirs and the server's, made as the world closes): send both; the report reads each recording once.

Known gaps, so you don't report them again: the Mass Driver, and machines have static models (no spinning), first person still shows the vanilla hand for the Drone and the Mech, sounds are vanilla stand-ins, and some item icons are placeholders (`docs/art/ASSETS.md`).
