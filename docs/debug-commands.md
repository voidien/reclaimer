# Debug commands

Every debug command, key and script in the project. **Look here before you click through a screen, write a throwaway test or suggest a new tool.** What you want may already exist.

A new command, photo key, test scene or script goes here in the same PR. `DebugCommandsListedTest` fails otherwise.

`<player>` takes a selector such as `@s`. Server commands need op level 2. The longer tools are explained at the end, in "How the tools work".

## Server commands

All start with `/void_reclaimer`.

### Set up a body
| Command | What it does |
|---|---|
| `body preset <player> drone\|mech\|ship\|shuttle\|titan` | A complete basic body: every socket filled, Mk I core, thrusters and storage |
| `body preset <player> <chassis> full` | The same with the rest of the modules on it, to see them all |
| `weather status` | What is coming or here in this level, or how long until the next |
| `weather start <id>` | Starts a kind of weather now, warning and all |
| `weather stop` | Ends it |
| `body separate <player>` | Presses the separation key for a player: a whole Titan comes apart, and one with its half in reach joins it |
| `body fit <player> <module>` | Fits a module from nothing in the first mount that takes it, by the Body tab's rules, replacing what is there, or says why it won't go |
| `body remove <player> <socket>` | Takes a section off into the inventory, with its modules and child sections |
| `body remove <player> <socket> <kind> <index>` | Takes one module off, such as `rotor_front_left thruster 0` |
| `body reset <player>` | Back to the starter Drone, issued as a new one as a death would (the next starter issue number, so parts of the old body no longer fit) |
| `body get <player>` | Size, mass, inventory slots and top speed, then how many saved sections, modules and handed-back items the body keeps that can't be read (`debug/UnreadReadout`): above none, an addon is missing |
| `wear <player> <condition>` | Sets every section's condition, 1 new and 0 spent |

Socket names and module kinds tab-complete.

### Fill reserves
| Command | What it does |
|---|---|
| `energy get <player>`, `energy set <player> <amount>` | Reads or sets energy |
| `dust get <player>`, `dust set <player> <kind> <amount>` | Reads or sets dust of one kind |
| `core list <player>` | The player's Backup Core list as the server keeps it: each listed core (name, position, dimension, charges, id, the selected one marked), the waiting line in order, and the ticks until waiting cores are next offered a slot |
| `core charge <player>` | Fills every Backup Core the player owns |
| `fabricator unreadable <pos> [id\|component]` | Gives the Fabricator at `pos` an item it can't read, kept with its output as a gone mod's would be: one whose id names nothing (`id`, the default) or a stick with a component that names nothing (`component`). To see the unread count, the break warning and the save; returns what the Fabricator now holds unread |
| `replicator unreadable <player>` | Queues a job whose result can't be read back and that took nothing, behind what is queued: the queue marks it, and it is given back when it reaches the front |
| `replicator unread <player>` | How many queued jobs and output items the player's Replicator keeps that can't be read, as saved: above none, an addon is missing |
| `systems list <player>` | The player's log of systems that came online (`online_systems`, the Journal's rows), oldest first: kind, id and the game time it came online at, or "time not saved" for an entry from before 2026-11-12 (`debug/SystemsReadout`) |
| `systems forget <player> <id>` | Takes every entry with that id, frame or sensor, out of the log; the server's next look (about a second) logs it again if the body still has it, with its `SystemOnlineEvent`, as the first time |
| `systems clear <player>` | Empties the log; the next look logs the body's frame and sensors again |

### Move progress
| Command | What it does |
|---|---|
| `milestone grant <player> <milestone>`, `milestone revoke <player> <milestone>` | A revoked milestone whose condition still holds comes back at the next check |
| `milestone why <player> <milestone>` | Each part of a milestone and how far the player has come, as the next check sees it: "dust gathered, the most of one kind: 143/200", "items made: 3/4, missing [...]", "milestone void_reclaimer:expansion not reached yet" (`replicator/MilestoneWhy`) |
| `hint list <player>` | The card on show and its seconds left, then every hint in its order: seen or unseen, the game time it was seen at when that was saved (from 2026-11-12), `when`, `until`, `after`; ids seen that no hint has any more are listed as kept (`hint/Hints`, docs/design/ui.md, "Hints") |
| `hint show <player> <hint>` | Shows that hint now, whatever its conditions and whether it was seen; a bare name is ours |
| `hint reset <player> [<hint>]` | Forgets one hint, or every hint, and ends the card on show: due hints come again at the next check (about a second) |
| `codex list <player>` | Every Codex page under its category's heading, as the Systems list groups them, open or locked for that player, with its `order`, `after`, `icon`, `sprite`, `keys`, `ponder`, `recipes` and `uses`; under "Other", a page naming a category no pack has says which (`codex/Codex`, docs/design/ui.md, "The Codex") |
| `designs new <player>` | The Replicator designs the player has unlocked but not yet seen in its list, which it marks with a dot (`replicator/NewDesigns`, docs/design/ui.md, "New designs") |
| `designs seen <player>` | Marks every design seen, so no dots are left; a milestone granted after it marks its own designs new again |
| `dyson get`, `dyson set satellites <count>`, `dyson set trusses <count>` | Dyson Sphere counters and tier |
| `sky era get`, `sky era set <era>` | Ruined Earth's sky: ruined, healing or restored |
| `sky sectors`, `sky sectors <count>` | Reads restored sectors, or marks the first `<count>` restored; the ground does not change |

### Find things
| Command | What it does |
|---|---|
| `dust locate`, `dust locate <range>` | The nearest cloud from where you are |
| `asteroid locate`, `asteroid locate <size>` | The nearest asteroid in deep space: small, large or giant |

### Ready-made setups
| Command | What it does |
|---|---|
| `debug shipspeed <x> <y> <z>` | Sets the speed of the ship nearest you, in blocks a second along the world's axes, to try a ship in motion with nothing on it to drive it; `0 0 0` stops it |
| `debug shipspin <x> <y> <z>` | Sets the ship nearest you turning, in degrees a second about the world's axes, to try a spinning or tumbling ship (`debug/ShipSpeed.spin`); `0 0 0` stops it |
| `debug hold <targets> [up]`, `debug hold <targets> release`, `debug hold <targets> park` | Holds the targets in the frame of the ship nearest each, `up` being one of the ship's own axes (up by default), at normal gravity, or lets them go (`space/hold/Holds`); `park` holds each as a big body is parked (`Holds.holdParked`: on its own hit boxes, pointing the way it points now, never walking), whatever its thruster switch or size class says, so a Ship or Titan can be looked at parked (`HeldPlayerGameTests.debugHoldParkParksABigBody`); a photo-mode shot's facts then say "held in ship ..." ("held in the world" for the world's own frame) |
| `debug held`, `debug held <targets>` | What the server has of each one's hold: the ship and face holding it, what took it (the hold rule, its Mag Boots, or a command or test), its exact up and how far it leans off the face, its pull, feet, speed and fall in the ship's coordinates, whether it stands and on what face, the up its box stands along where that isn't its exact up (still turning, or the up its client turned to), and its look; or that it isn't held, or that its saved hold waits for its ship and for how long; a body another mod carries (`CarriedEntities`) says what carries it, the flag or the test's id (`space/hold/HoldReadout`) |
| `debug held waiting`, `debug held forget <targets>` | Lists every body in your dimension waiting for a ship that isn't loaded (where it is, the ship, ticks waited and ticks until it gives up), or lets the targets' waits end now: the saved hold is forgotten and the body floats free |
| `debug attractor here <edge>`, `debug attractor clear`, `debug attractor` | A test black hole at your feet in this level (`debug/DebugAttractor`), or clears it, or says where it is: one point that pulls vessels only, a step of the ship layer, as strong as a planned black hole with that edge radius (`space/OrbitMath`: GM = 12 x (3 edge) squared, no pull beyond 20 edges). No bodies, no edge, no danger. Drawn on every client there with the Interstellar look. Saved with the level until cleared, so an orbit survives a restart. One per level |
| `debug speedcheck`, `debug speedcheck <player>` | What the server's speed check has made of the player since login or respawn (`flight/SpeedCheckStats`): how many checks it ran, how many ended in a pull back, how near the limit a passing check came (the share of the distance allowed, with the numbers) and the last pull back. A pull back in legal flight shows as one that went only a little over; a limit set too tight shows as a closest pass near 100% with no pull back. A check needs a second of thruster flight, so a body on foot has none |
| `debug stations` | Every station of the level you're in, nearest first: its heart's block (Station Core or Station Anchor), its blocks against the most it assembles, its Replicator speed, how many chest slots are open, how far it is and whether you are in its reach. A station whose chunk has unloaded is given as it was last seen |
| `debug clamp` | Every Docking Clamp loaded in your level, nearest first (`debug/ClampsReadout`): the ship it sits on (or "on no ship"), where it is and faces, how far, whether it is powered and its face clear, and, empty, what it last answered; holding a vessel, that vessel's name, how many blocks, whether every held block lies in its own ship's plot (`OUTSIDE` when one does not: plot and world positions are the commonest mix-up) and whether it lets go when its power goes or on use |
| `debug dock`, `debug dock on`, `debug dock off` | `debug dock`: the way in for the ship you sit in (at its Helm), as a script's `getApproach()` reads it: the distance from the clamp's face, the closing speed, the drift, how far off a quarter turn and level it is against the clamp's tolerance, whether the clamp is powered and its face clear, whether it is ready, and why it last turned the ship away (`debug/DockDebug`). `on` makes the clamp nearest you dock what sits in front of it now, `off` makes it let its ship go: the calls a script's `dock` and `release` make, with no redstone wired, and it says what the clamp answered |
| `debug orbit` | Every loaded vessel within this level's test black hole's reach, nearest first: how far out, how fast, the speed of a circle there, the lap its speed gives (vis-viva, so an ellipse's too, or "not bound"), and the speed it would come back with after an unload (`ship/motion/ShipResume`); also how many vessels the level remembers speeds for (`debug/OrbitReadout`) |
| `debug holdbodies on\|off` | Turns config `gravity.holdBodies` on or off while the game runs: whether a Gravity Generator's field holds bodies in its frame, its ship's or the world's own |
| `debug rockwear` | Each big rock whose gravity field, whole, reaches you, nearest first: about how many blocks it has, where its core block is and how far, how far its field reaches, whether the core block is there, gone or not loaded, the share of the rock left on record (`RockWear`, measured every five seconds near a player), and its pull where you are, worn and whole (`NaturalFields.readout`); or that none reaches you, with how many mined rocks the level has on record |
| `debug mass` | Every loaded Artificial Mass block in the dimension by the vessel it is on (`MassReadout`): the vessel's mass, how many of its blocks run, what pushed it at its last physics step (2 is two full blocks in normal gravity), and for each block its place, whether it runs, its mass as set and the gravity it stands in, as the pull reads it. Blocks in the world, which pull nothing, are listed apart. Answers "why does this vessel not fall" |
| `debug spin [rate] [x\|y\|z]` | With no number: the spin of the vessel you are in, or of the nearest within 64 blocks: radians a second, turns a minute, its axis, how far you are from the axis, the spin gravity where you stand (and what it would be but for the threshold), and how far out it starts to hold a body (`debug/SpinReadout`). With a number: sets that vessel turning at that many radians a second about its own up, or the axis named, whatever it turned at before; its drift stays. A ring to try spin gravity in is a vessel and `debug spin 1` |
| `debug still`, `debug still on\|off` | Holds you where you are, or lets you go (`debug/DebugStill`); with no word it flips. Your movement runs on your client, so the server tells it to skip your travel: no thrust, drift, fall or walking, whatever body you wear. A `/tp` still moves you, and you stay held where it puts you. For screenshots and `quick.sh hud` sheets, where the test player otherwise drifts about 1.4 blocks a second. It ends when you leave the world |
| `debug use <pos>`, `debug use <pos> sneak` | Uses the block as you would with what your main hand holds, on its face nearest your eyes, sneaking or not, from wherever you are (`debug/DebugUse`): "Used Lever at 10 81 4 on its east face, sneaking: success". In zero-G Shift thrusts, so a sneak-use with real keys drifts off the block; this is the way to check one. Only the server's half of the use runs: a menu opens, a client-only screen does not |
| `debug thrusters on\|off` | Sets your thruster switch (X on foot) without a key: for client checks and scripts, where a key sent too early is lost. It sets, it does not toggle, and says so when your body has no switch (`FlightGameTests.debugThrustersSetsTheSwitch`) |
| `scene <name>` | Builds a setup in deep space through the real code and moves you to it (below) |
| `starship spawn` | A placeholder Test Starship 12 blocks ahead |

Scenes: `arena` (a pale lit floor and walls for judging dark bodies and sizes), `launch` (a complete launch complex with payloads), `drones` (helper drones at work), `station` (a station), `ship` (a small ship with a Helm, fuelled and charged, to sit at and fly; building again goes back to it only while it has a Helm: one without is renamed "Test Ship wreck" and a new ship is built, 24 blocks above while the wreck lies at the spot), `speedway` (nine timed gates, with splits in chat). `heavy` (the ship-cost spike's worst cases, `debug/HeavyShips`: a 5,700-block hollow station, 40 rock pieces drifting into each other, a shuttle flying to and fro through a 16 x 16 frame and a deck of 16 running fans; building again removes the last ones; read `debug shipcost` there). `frames` (bodies held in a ship's frame, `debug/FrameScenes`: a hollow cube station with a Gravity Generator on each inner face, a deck at 45° and a deck at 30° that keeps spinning, 40 and 96 blocks east of the cube, each with pigs and a field reaching 24 blocks, so a Shuttle switched off over a deck fits in it and parks; each generator has an endless FE source behind it, so the fields stay on; needs `debug holdbodies on`). `orbit` (`debug/OrbitScene`: a test black hole of edge 8 and three 5 x 5 decks with a Helm each, `Orbit Test 30`, `60` and `120`, on circles of those radii, laps of about 12, 35 and 99 s; you look on from 90 blocks above, where all three stay loaded; fly farther off than your render distance plus 120 blocks and they unload where they are, frozen, and go on at full speed when you come back; sit at a Helm to ride one; read them with `debug orbit`; building again takes away the loaded decks and starts over). `boots` (Mag Boots and spin gravity, `debug/BootsScene`: a hull deck with a stone strip on its east edge, where boots let go, and a Viewport and an iron block set in it; the same deck rolled 90° to stand on as a wall; and 52 blocks east a square stone ring, nothing magnetic in it, turning at 1.5 rad/s, which pulls 46% of normal on its rim, with a pig inside; change its spin with `debug spin`, read a body with `debug held`; needs `debug holdbodies on`; building again replaces all three).

### The showcase world
Everything the mod has, built idle in a fresh world (`docs/showcase/README.md`). Exhibit and wing names are arguments: `showcase list` names them all.

| Command | What it does |
|---|---|
| `showcase build [all\|hub\|<wing>\|<exhibit>]` | Builds it (again) a little each tick, clearing its room first, and says when each exhibit is done |
| `showcase tour [next\|prev\|hub\|<wing>\|<exhibit>]` | Takes you to it and reads you its label |
| `showcase list` | What is built and by which version, and what the builder is doing |
| `showcase kit [drone\|mech\|ship\|shuttle\|titan]` | Every milestone, full dust and energy, and a full body (a Mech unless named), when you want it |
| `showcase cancel` | Drops every build waiting or under way |

### Remote control
| Command | What it does |
|---|---|
| `link spawn <body>`, `link spawn <body> full` | A shell ahead of you, without crafting one |
| `link status <player>` | How the player's link stands |
| `link shells <player>` | Every shell the player has owned, where it was last seen and how it stands |
| `link force <player> <shell>` | Links to a shell by selector, with no seat or signal |
| `link reach <player> <shell>` | Links by shell id, wherever it is, loading its chunks first |
| `link wake <player>` | Ends the link and wakes the player |
| `link census <player>` | Counts everything carried, in the Replicator's queue and output, and lying nearby, and what changed since the last count. A kind is the item with its components: a stack that isn't plain shows with a mark after its id, so an artifact swapped for a plain part is a change. What a body or the Replicator keeps that can't be read (an item's mod gone) is counted by id behind `unread ` (`unread gone_mod:part`), so a gone mod's items show in a change by name; a Fabricator's contents are not counted |
| `link outboxes <player>` | Each crash-safe copy of a shell the player's link state holds (`link/Outboxes`): shell, epoch, saved once or not, looked at this session or not, whether its chunk's entities are loaded, whether the shell is in the world and at which epoch, and where (`debug/OutboxesReadout`). Reads only: it loads nothing |

### Holo Projector
Writes to a projector with no computer. All start `holo <pos>`:

| Command | What it does |
|---|---|
| `line <line> <text>` | Sets one line of text |
| `scale <scale>` | Sets the size |
| `source <source>` | Shows a data source |
| `billboard <on>` | Turns to face the viewer, or not |
| `model <id>`, `body`, `ship`, `map`, `network`, `globe <globe>` | What it shows |
| `mode <id> [setting]` | Shows any mode of `void_reclaimer:holo_mode` by id, an addon's too, with its setting; an id nothing registered is kept and does nothing, as a gone addon's mode would |
| `clear` | Clears it |

### Readouts
| Command | What it does |
|---|---|
| `debug shield`, `debug shield up`, `debug shield down` | Reads the Climate Shield and whether it could start, or sets it |
| `relic near [range]` | The nearest wrecks to you, up to six, with their designs, kinds, how far they lie from you and from spawn, and whether they have gone dark |
| `relic build <design>` | Builds a wreck of that design 40 blocks ahead of you, a new one each time, to look at it |
| `debug pylon` | The Shield Pylon of the sector you're in: cells left and in the way, Shield Cells, slurry, charge, its shaft's axis, live RPM, and whether it is overstressed |
| `debug railguns` | Every crate in flight in this level: its Catcher, its stacks and its stage, from ticks left to when its row is safe to drop |
| `debug crates` | Every Cargo Crate in this level, loaded or not, from where it was last seen (`railgun/CrateList`): its stacks and who it is for |
| `debug railguns hurry` | Makes them all arrive now |
| `debug probes` | Every probe in this level: where it is aimed, what it carries, how far along it is |
| `debug probes hurry` | Lands them all now, and lets go of any chunk they still hold |
| `debug spires` | The assembled Terraforming Spire towers the server sees in this level, nearest first: where, sector, at work or idle, how far (`debug/SpiresReadout`). It is the list the Planetary Grid is drawn from, so only towers in loaded chunks |
| `debug village` | The Data Monolith of the sector you're in: power, trust, houses, villagers, how long until the next house and tribute, and any cells with something in the way of its ghost |
| `debug village raise` | Fills what's left of its shape, so it rises within a second |
| `debug village power` | Fills its Forge Energy buffer, for a look without a generator |
| `debug charge`, `debug charge <radius>` | Fills the Forge Energy of every block that keeps some within 8 blocks of you (or the radius, up to 64), in the world and aboard the ships near you, and lists them: a Gravity Generator or a machine runs without a source (`debug/DebugCharge`) |
| `debug village trust <0..100>` | Sets how long it has stood so its trust reaches the number (it can't go under what the healed sectors give), so a showcase can show a full village; then `debug village hurry` for each house |
| `debug village hurry` | Makes the next house, tribute, any waiting villager and any decode under way due now |
| `debug prospect`, `debug prospect <player>` | What an Ore Prospector would mark from there, with no sensor or power needed, and how long the scan took |
| `debug sit`, `debug sit <player>` | Sits a player at the Helm of a ship within 64 blocks, with no aiming: with `scene ship`, a ship to fly in two commands |
| `debug helm`, `debug helm <player>` | The last two seconds of a Helm's steering, and the lag from asking to turning |
| `debug chunks`, `debug chunks <where>` | One chunk's ticket and status, and the state of the queue |
| `debug shipcost` | How much of the server tick Sable's physics takes over the last 200 ticks (mean and slowest, timed between its own pre- and post-physics events, after and before every other handler so the ship layer isn't counted as Sable's), the ship layer's own time (`ship/motion`: the corrector, keeper, limit and sweep), and every loaded ship with its blocks, biggest first; also in the log (`debug/ShipCost`). Use it before blaming or tuning ships |
| `debug sweep`, `debug sweep <ship>` | The sweep of fast ships' last 40 physics steps (two seconds) for the ship nearest you, or the one named (tab completes; its name alone or the start of its id works too), in chat and the log (`debug/SweepTrace`, kept by `ship/motion/ShipSweeper`): each step's tick and step, speed and how many boxes of the world and of ships were near its path, every meeting that changed something (met something ahead and how far through the step, so it goes only part of its step; stopped against something it was touching and closing on, with what it lost; pushed by a fast ship that stopped against it), meetings that changed nothing, passes and µs, and after the step what was held back, given back and taken by a contact. A run of steps that met nothing is one line, and a total ends it. Use it before tuning or doubting the sweep A step whose passes ran out with something still changing says `RAN OUT`, and the totals count them; a step whose speed the sweep changed says what it set out at. |
| `debug sweep passes <count>` | At most this many passes of the sweep of fast ships a step (1 to 32; 0 for the usual 8). Past them, the ships the last pass still changed are held where they are for that step and given their speed back after, flagged `RAN OUT` in `debug sweep`. The stop rules never run out in their fuzz test, so this is the way to see that hold work: set 1 and push a ship into a wall. It lasts until the server stops (`ship/motion/ShipSweeper.setPasses`, `ShipSpeedLimitGameTests.aPushThatRunsOutOfPassesIsHeldInPlace`). |
| `debug crash`, `debug crash <ship>` | The crash check's last ticks for the ship nearest you, or the one named (as `debug sweep` names them), in chat and the log (`debug/CrashTrace`, kept by `ship/ShipCrash`, the last 40 ticks in which the ship's speed changed by a quarter of `crash.safeSpeed` or the sweep stopped it, for the last 16 ships): each tick's change (speed and spin), what the sweep says it closed at and what counts, the gate it is held against, every hull block that lost more than the gate (12 at most, the rest counted) with what it met, how fast it was closing on it before the tick and now, what the stop rule counts of that, and whether it counted as a contact; then the result: contacts, crash speed, mass, hardness, how many blocks the speed may break of how many it reached, and which broke (or were kept by an addon). A run of ticks too small to look at is one line, and a total ends it. With `crash.breaksBlocks` off the check does not run and there is nothing to show. Use it before tuning `ShipStops` or `CrashRules`, or when a crash broke too much or too little. |
| `debug artifact <item> <tier> [traits]` | Gives you an artifact of tier 1 to 5, with the traits named, buffs and debuffs in any order, or rolled ones with none named. A bare id is ours. It says what it made |

## Client commands

All start with `/vrphoto`, and they run on the client.

| Command | What it does |
|---|---|
| `at <x> <y> <z> <yaw> <pitch> [fov]` | Puts the camera there |
| `focus crosshair`, `focus body`, `focus <x> <y> <z>` | What the camera orbits |
| `orbit <yaw> <pitch> <distance>` | Moves the camera round the focus |
| `synclag <ms>`, `synclag` | Holds every Replicator sync from the server back that many milliseconds (0 to 10000; 0 turns it off) before this client sees it, to try by hand what a slow link does to the Replicator screen: a click on stale rows, a queue fuller than it looks (`client/debug/ReplicatorLag`). Syncs keep their order; a first sync (joining, respawn, a new dimension) is never held; what you send is not delayed; leaving the world turns it off. With no number it says the lag and how many syncs wait |
| `blackhole here <radius>`, `blackhole clear` | Places a preview black hole on this client only (black hole spike b, `client/render/BlackHoleLook`), its shadow `radius` blocks across and twelve times that ahead of you, or clears it; nothing on the server |
| `debug true\|false` | The debug layer: hit boxes, chunk borders and a panel of facts. The facts are the server's, and at speed a client draws a ship several ticks behind it, so each ship near the camera also gets a "Client sees" line: where this client has it, how far that is from the server's, and where it is from your body. Aim by that line in a client test. Each body the client holds in a ship's frame gets a "Client: holds" line (its ship, up, standing or falling, where the client places it, its feet and its speed in the ship's coordinates), to set against the server's "held in ship" (which gives a point field's up exactly, beside the face, as "exactly x y z"); your own player is there too while you walk in a frame. A "Client: pull" line gives the Gravity Generator pull this client itself feels on your body, whether that is zero-G or gravity, on the ground or not, and whether a walker could engage there: your flight goes by this, not by the server's. The server's player lines say whether you are on thrusters, engaged, on the ground and walking or flying in a frame, and while held, your frame and how many of your moves the server sent back |
| `face <yaw> <pitch>` | Turns your own view, as the mouse would, in or out of photo mode. Use it in a client test: a `/tp` to turn also moves a body in flight back to where the server last had it, many blocks at a ship's speed |
| `debug true\|false` | The debug layer: hit boxes, chunk borders and a panel of facts |
| `labels true\|false` | Socket and mount names over the model, with positions in a shot's text file |
| `markers true\|false` | One fake mark of every kind on the HUD (rock, ore, dust echo, station, lost body, relic, three wrecks, gate), some in view and some pinned to the screen's edge, each with its own layer's colour and label, so the shapes and where the labels land show in one shot (`client/hud/DebugMarkers`; the HUD sweep's `markers` state). The marks come from the camera, not the world, and share the real marks' label placer. Nothing is sent to the server |
| `screen`, `screen NAME` | Opens one of our screens with made-up numbers, so its layout shows with no raised Monolith or seat with shells to build first (`client/debug/DebugScreens`): `shell_picker` (eleven shells over two pages, one of every status, one in another dimension), `monolith` (every line at its widest, a tribute row, a Data Core in the archive), `station_core` (the chest on its last page, 512 slots over 19 pages, a long name cut to fit, a closed slot that still holds something), `station_anchor` (holding, a nine-digit reserve, 128 slots over 5 pages), `gravity_generator` (a box at the largest size, full push strength), `gravity_sphere` (pulling to itself, the shape button locked), `artificial_mass` (65%, the gravity here and which way it pulls), `backup_core` (a 24-letter name, two of three charges, the sunlight bar at 60%), `probe` (a Probe Launcher ready to fire at the world's far corner: a Relay, a casing, twelve coils, a reach of 6,250 blocks, an aim of -29999999 in the box) `probe_map` (that launcher with its Map open: the reach as a ring and one mark of each kind), `fabricator` (a full queue, the front job 60% done on Forge Energy, five stacks in the output, the recipe list the player has) and `fabricator_grid` (that Fabricator on its Grid, an iron pickaxe laid out in the ghost cells). The four before the Probe's show a made-up block entity that stands in no world, since those screens read the block at their place (the Backup Core's stands at the origin, as the Artificial Mass's does, so its picture is the same wherever the player is; its "dark" line reads the sky light there, and the origin may lie in a chunk that is not loaded and read dark whatever the light is); the Probe's and the Fabricator's numbers and slots are made up in their menus, the Probe's map is built as the server would send it, and the Fabricator's queue and pattern are handed to the screen in place of the block's. Six more need no block and show what the player really has: `replicator` (the first recipe tab), `journal` and `codex` (the Codex at its Journal, and where it was left), `body` (the Body tab; `body preset @s mech full` gives a test player a body), `assembly` (the Assembly view) and `body_inventory` (the slots the body locks). The two screens with no opener (the photo tool, which `/vrphoto` itself opens, and the module wheel, which closes itself unless the player holds the wheel key) are listed with their reasons in `DebugScreensTest`, which fails for a new screen with neither. With no name it lists them in chat. The menu is a picture of the client's: its container id (126) is above the 1 to 100 a server hands out, so a click in it reaches no real menu, and a button that sends an order, such as the picker's, sends it for a shell that does not exist, which the server turns down. Then `quick.sh shot NAME` and `quick.sh gui` |
| `overlay true\|false` | Ship, thruster, helper drone and rotation overlays (each ship's facts end with a "motion" line from the ship layer: distance from the origin, Sable's rounding step there, speed, spin, acceleration, "asleep", and how often the precision corrector has moved it, its last gap and its restarts, the speed limit there and Sable's physics steps a tick, with how often the ship was held to it, the sweep of fast ships: how many fast steps it has had (once a step, however many passes; `debug sweep` has each step), how often it met something ahead (and was slowed to end the step touching it) or was stopped going deeper into something, its last sweep's time in µs and where in the step it last met something, and the keeper's state: how long its speeds have held steady, whether a drift or spin is let rest this tick, and how often it was kept moving after Sable put it to sleep), the sweep's meetings of the last 5 seconds (each as the ship's box where it set out, dim yellow, and where it met, yellow, joined by a line; the box it met, red; a white cross where they met with a red arrow the way in; a label and a facts line saying what it met, how far through the step and what it did; freeze time with P to look at one), and big bodies' hit boxes: green free, red in a block, with a line for where the body points. Gravity Generator fields too (`debug/GravityOverlay`): each sphere as three violet rings, its pull in pink, a label, and a white arrow for the pull on you, with the numbers and "stands" or "holds to a surface" in the facts |
| `paint all\|base\|accent` | Draws parts with one of their two passes |
| `time freeze\|step\|slow\|normal` | Drives the server's tick manager |
| `particles` | Every particle alive by class, in chat and the log: a class names the mod that made it |
| `handling`, `handling all` | Mass, speeds, length as drawn, lengths a second, time to top speed and stopping distance, for your body or every built-in one |
| `scale <0-6>` | The GUI scale, 0 for auto, until the game closes: `options.txt` keeps its own |
| `shot <name>` | A screenshot and its facts |
| `sheet <name> [distance]` | Four views |
| `reload` | Reloads resources |
| `exit` | Leaves photo mode |

### Client state: `/vrclient`
Runs on the client, as `/vrphoto` does.

| Command | What it does |
|---|---|
| `/vrclient statics` | Every piece of client state kept for the world you are in, by name, with how many things each holds (`client/ClientResets`): "gravity previews shown: 2". Leaving a world empties them all, so join a second world and read it again: a count that is not 0 straight after joining is a leak from the last world. A client class registers its state from its static initializer, so a class the game has not used yet is not listed |

## Keys

**Photo mode** (its own key binding):

| Key | What it does |
|---|---|
| Drag, `W` `A` `S` `D`, Space, Shift, `LEFT_CONTROL` | Look, move, up, down, and move fast |
| Scroll | Field of view |
| `Q`, `E`, `R` | Roll, and reset it |
| `G` | Debug layer |
| `L` | Labels |
| `K` | Paint: all, base only, accent only |
| `O` | Overlays |
| `P`, `PERIOD`, `COMMA` | Freeze, step one tick, quarter speed |
| `T` | Chat, returning to the free camera when it closes |
| `ENTER`, `F2` | Take a shot |
| `ESCAPE` | Leave |

**Anywhere:** F6 on any screen outlines its widgets and click regions, red where two overlap, and writes `debug/gui.txt`. Left Alt looks around at the Helm.

## Scripts

### In the running game: `tools/client-test/quick.sh`
| Command | What it does |
|---|---|
| `start [world]` | Starts the headless client and returns when the world has loaded. Works in any worktree, a branch's own included: a worktree without the world copies it and `options.txt` from a checkout that has them, and it refuses while another checkout's test client runs. It also refuses while a heavy job (`tools/heavy.sh`: a verify, GameTests, the full CI) holds the machine's lock, since a client started beside one ran the machine out of memory; `VR_CLIENT_ANYWAY=1` starts it anyway, and a start inside `tools/heavy.sh` goes ahead (it holds the lock itself) |
| `window [world]` | Your own game in a real window; it refuses beside a heavy job, as `start` does |
| `idle` | Exit status 0 when no heavy job holds the machine's lock (`tools/heavy.sh`), 1 and a line saying so when one does. What `start` and `window` ask first; `tools/test_quick_idle.py` tests it |
| `swap` | Compiles and replaces changed classes in the running game, in about 3 s |
| `reload` | Copies changed assets and lang in, with no screen open |
| `shot NAME` | A screenshot to `build/client-shots/NAME.png` |
| `photo NAME [distance]` | Four views joined into one picture, with the facts printed |
| `compare A B` | How two shots differ |
| `scale N` | The GUI scale in the running game, 0 for auto, until it closes (`/vrphoto scale`). `gclick` and the others take scale-3 coordinates, so set it back to 3 before clicking |
| `ponder ITEM [SECONDS] [COUNT]` | Plays an item's Ponder scene, as `/ponder ITEM` does (`void_reclaimer:` is added to a bare id; a scene for several items is opened by any of them) and takes a shot every SECONDS (3), COUNT of them (12), joined on one sheet at `build/client-shots/ponder-ITEM.png`, each labelled with its second. A scene's words come and go on a timer, so one shot can miss a line. An item with no scene stops it at once |
| `cmd "/command"` | Runs a command, or says a line, with any screen open, and prints what came back in chat. Nothing is typed: it goes through `debug/commands.txt` in the game folder (`client/debug/CommandFile`, dev runs only), so `data get`, a debug readout or an error is an answer a script can read |
| `gui` | With a screen open, prints its buttons, click regions and overlaps. A widget with no words of its own, such as a list row, is listed by what the narrator calls it, cut to 60 characters (`GuiLayout.name`) |
| `test NAME` | Runs a GameTest in the live client, to watch it |
| `gclick X Y`, `gsclick X Y`, `ghover X Y`, `gdrag X Y DX DY` | Mouse at GUI coordinates, the second with Shift held |
| `key KEYSYM [SECONDS]`, `scroll N` | Presses a key, held for that long if given, or scrolls the wheel |
| `look YAW PITCH` | Turns the view by real mouse motion, in degrees, worked out from the game's mouse sensitivity. Helm and body steering can only be checked this way |
| `mine SECONDS` | Holds the left mouse button, to break a block |
| `use [SECONDS]` | Clicks the right mouse button, or holds it for SECONDS, to use a tool or a block |
| `hud NAME [STATE] [chat]` | The HUD at eight GUI sizes on one sheet, `build/client-shots/hud-NAME.png` (with `chat` as the last word, three chat lines are said before each shot, so every size shows where the chat sits; left alone it fades before the small sizes): it resizes the game's window inside the 1280x720 screen and sets the GUI scale for each (1280x720 at 1, 960x540 at 1, 1280x540 at 1, 1280x720 at 2, 1280x540 at 2, 960x540 at 2, 1280x720 at 3, 640x480 at 2), each shot labelled with its GUI size and who plays at it, then puts back 1280x720 at 3. STATE runs a block of `hud_setup.txt` first (`busy`: every meter lit; `first`: a hint card; `calm`: the storm ended; `markers`: one fake mark of every kind (`/vrphoto markers`); `marks`: the station scene with a Mech shell, held still by `debug still`, for marks and labels in the world). A layout depends only on the GUI size, so a smaller window stands in for a big monitor (docs/design/ui.md, "HUD sweep") |
| `safe` | Creative mode and `scene arena`: somewhere nothing kills the player, for a check that must not be lost to what the world was left as (a copied `vrtest` world killed the player seconds after `/gamemode survival`). Run it right after `start` when the check does not care where it is. The world is saved that way: `cmd "/gamemode survival"` before a check that spends dust or takes damage |
| `stop` | Closes the game and returns once it has gone; a client that has not exited 20 s after closing is killed, and it says so |

Run these from bash. In zsh, a variable holding a command does not split into words.

Behind it: `xt.py` (raw X events), `client.sh` (helpers to source), `bootstrap_world.sh` (makes the test world once), `jei_shots.py` (screenshots JEI's recipe views), `fresh_world.py NAME [--from vrtest] [--seed N] [--creative]` (a new world with another world's settings, a new player and nothing generated, without the menus), `hud_setup.txt` (the named HUD states `quick.sh hud` can light first, a block of commands each).

`tools/showcase.sh [--fresh|--no-build] [all|<wing>|<exhibit>]` builds the showcase world `vrshowcase` in the headless client (a new one with `--fresh`, or the first time; `--no-build` only photographs it), waits for the builder, tours every exhibit and photographs it: `build/showcase/<id>.png` and `.txt`, `index.png` with all of them, and `report.txt` with what the builder said. It holds the heavy-job lock while it runs. The world stays in `run/saves/vrshowcase`.

### Tests and merging
| Script | What it does |
|---|---|
| `tools/gametest.sh main\|aero [filter]` | Runs GameTests, prints failures and kills the server. Starts with no entities, ships or saved level data from the last run, and with the mod's common config at the code's defaults (it deletes the run directory's toml) |
| `tools/gametest-warm.sh start\|run\|status\|stop main\|aero [filter]` | A GameTest server that stays up between runs, for iterating (`-PgametestWarm`, `WarmRuns`): `run` compiles, swaps changed method bodies into the running server and runs the filter's tests, in 1 to 6 s for a class against 30 s cold. A new or renamed method or field, a new test, a mixin, a data file or a config default needs `stop` and `start`; it says so. Between runs it removes players, loaded entities, forced chunks and ships and clears the mod's per-session state (every listener of the server's stop, `WarmRuns.SESSION_STATE`), and it removes a ship an earlier run left unloaded when it comes back, but not saved level data or a test's own statics (a test class clears its own with `WarmRuns.onBegin(reset)` from its static initializer, run as each warm run begins), so a failure is confirmed with `tools/gametest.sh` before it is believed. `run ... [filter] --twice` runs the tests two times over on the one server and lists which passed once and failed the second time: those lean on what their own first run left. Never a merge gate. A cold run of the same suite in the checkout ends it. It takes its own lock: the light one when a run or swap has nothing to compile, the heavy one when it compiles first or starts the server; `weight main\|aero` prints which. Its test is `tools/test_warm_weight.sh` |
| `tools/gametest.sh main bench` | The benchmarks, which no other run includes (a method ending `Bench`, `GameTestFilter`): `ShipCostBench` times nothing, each of `HeavyShips`' cases alone and all of them, rock fields of 10 to 160 and stations 24 to 96 across, logged as `BENCH <case>:` lines; `StationFrameBench` pulls a pig and an armor stand onto a deck turned 0° to 180°, walks them along it and spins it, logged as `FRAME <angle>:` lines, both in `build/gametest-main.log`. `shipCrashYawBench` flies a 9 by 9 deck yawed 0° to 45°, still or spinning, into a glass wall at 8 to 30 blocks a second, logged as `CRASHBENCH` lines: the glass broken and the speed the deck kept. Name one to run it alone `HeldFrameBench` measures bodies held in a ship's frame (`space/hold`): rest on decks turned every way, steps and a walk, grip, the cost of twenty bodies, and leaving a spinning deck, logged as `HOLD <case>:` lines. `tools/gametest.sh aero blackHoleOrbitBench` (black hole spike a) puts a 3 x 3 ship in a circular orbit 40 blocks round a point and pulls it there once a tick, logged as `Orbit spike` lines: each lap's smallest and largest radius and its height drift. `blackHoleEllipseBench` flies an ellipse from 30 to 60 blocks; `blackHoleFollowedChunksBench` keeps only a 3 x 3 window of chunks round the ship loaded; `blackHoleUnloadedChunksBench` loads only the start, then loads the ship's chunks again two seconds after it is lost and logs where it comes back, and its velocity when lost and when back. `shipPrecisionBench` drifts a small ship at 0.1 to 8 blocks a second at 1,000 to 315,000 blocks from the origin, and spins one far out, logged as `PRECISION` lines: how far each went against how far it should have, and how even its steps were. `shipSpeedLimitBench` flies a thin deck flat into a one-block plate at 50 to 200 blocks a second, four ways its physics steps can fall, with the speed limit off, logged as `SPEEDLIMIT` lines: passed through, broke through or stopped, at the run's steps a tick (Sable's `sub_level_substeps_per_tick`). `VR_SABLE_STEPS=10 tools/gametest.sh main shipSpeedLimitBench` runs at another number of steps: the `sablePhysicsSteps` Gradle task writes it into both run folders' `config/sable-server.toml` before each run (Sable's default 2 otherwise). `shipSweepTurnedBench` flies a deck tilted 30° into the plate at the same speeds, raw (no limit, no sweep) and then swept. `shipSweepCostBench` flies eight decks at the limit through open space and logs the sweep's time a sweep and a tick, with the ship cost line |
| `tools/gametest.sh --tick-rate N main\|aero [filter]` | The same, held at N ticks a second and not flat out, 20 for a normal server's pace (`-PgametestTickRate=N`); the main suite takes about 4 minutes at 20. `VR_TICK_RATE=N` does it too, and reaches `tools/restart-test.sh`. A failure here needs the server to be fast. It can't show a test racing background work: a slower tick gives that work more time, not less. `--chunk-delay` does that |
| Workflow `Slow chunks` (`.github/workflows/chunk-delay.yml`) | Both suites at a chunk delay of 40, weekly, so a test that waits a fixed time for a chunk shows up there and not as a flake. It ran on GitHub; the forge has no runner yet, so run `tools/gametest.sh --chunk-delay 40` by hand |
| `tools/gametest.sh --chunk-delay N main\|aero [filter]` | The same, with a chunk's main-thread tasks waiting for every Nth tick and a ship's plot chunks not ticking for their first N ticks (`-PgametestChunkDelay=N`), so a test that needs a chunk within so many ticks fails every time, and not one run in fifty. `VR_CHUNK_DELAY=N` does it too, and reaches `tools/restart-test.sh`. A failure here is a test relying on chunks being quick, or a real wait to look at |
| `tools/gametest.sh --chunk-saves main\|aero [filter]` | The same, with real chunk saves and a real stop, as CI runs both suites (`-PgametestChunkSaves`), and with this script's cleanup of the entities, forced chunks and level attachments a run leaves in the world. `VR_CHUNK_SAVES=1` does it too. Use it rather than a bare `./gradlew ... -PgametestChunkSaves`, which keeps the last run's dropped items: a test counting items then fails for a reason that isn't there (seen 2026-11-07, `anExhibitBuildsIdleAndTheSameTwice`) |
| `./gradlew runGameTestServer -PgametestMaxSeconds=N` | The GameTest server halts itself after N seconds with a thread dump (a `VR_WATCHDOG` line, then every thread's stack, exit status 124; `GameTestWatchdog`), so a stopped or killed wrapper leaves no JVM running. Default 1800; `tools/gametest.sh` passes its own bound plus 300 s and prints the line in its summary; 0 is none; a `-PgametestWarm` server has none. Seen with `-PgametestMaxSeconds=25` on the whole suite |
| `./gradlew runGameTestServer -PwithoutCC -PgametestFilter=GameTestMemoryTests` | A dev run without CC: Tweaked, to see that the mod starts without its optional dependency (`-PwithoutCC` works on any Gradle run). The GameTest classes that name CC types register no tests and the log names each ("GameTests of X are not registered"). A direct run: kill the server JVM afterwards (`docs/testing.md`) |
| `tools/restart-test.sh main\|aero <name>` | Runs a test that spans a restart, on a fresh world, and deletes that world when it ends (`VR_KEEP_RESTART_WORLD=1` keeps it) |
| `tools/verify.sh [all]` | The checks a branch needs before it merges |
| `tools/light.sh ./gradlew TASKS` | Runs a light job (`compileJava`, `compileTestJava`, `classes`, `testClasses`, `fastTest`; nothing else) one at a time, beside a heavy one: it does not wait for `tools/heavy.sh`'s lock. Its test is `tools/test_light.sh` |
| `tools/heavy.sh COMMAND [ARGS...]` | Runs a heavy job (a Gradle build, a GameTest run, the client, a verify, a landing or `ci-local.sh`) only when no other is running on this machine, in any checkout or session; it waits for the Android build too. Wrap every heavy command in it when more than one session or agent works at once |
| `tools/fault.py "main FILTER" FILE OLD NEW [FILE OLD NEW ...]` | Breaks the code on purpose, runs the test, prints how it failed and puts the code back. Also `aero FILTER`, `restart main NAME` and `unit FILTER`. It tells a fault that was caught from one that wasn't, and from a run that proved nothing because it didn't compile. A `unit` run reads its result from JUnit's XML, as Gradle's `-q` prints no test names. The files go into `.fault-backup.json` before the fault goes in; a SIGTERM, SIGINT or SIGHUP (a Bash timeout) puts them back and stops the run, and after a SIGKILL `tools/fault.py --restore` does. `tools/ship.sh` and `tools/verify.sh` refuse to run while that file is there. Several faults run back to back with `--` between them (`"main A" F old new -- "unit *T" G old new`), under one `tools/heavy.sh` hold: all are checked before the first runs, and the exit status is the worst of them |
| `tools/fault.py --warm "main FILTER" FILE OLD NEW ...` | The same check on the warm GameTest server, which has to be up (`tools/gametest-warm.sh start`): the fault is swapped into the running server, the test runs in seconds and the good code is swapped back (`tools/gametest-warm.sh swap`). For iterating on a test only (owner, 2026-11-11): **the fault check before a ship is run cold, without `--warm`**. It takes only a changed method body in a class under `src/main/java` that is no mixin, and refuses anything else; `unit` and `restart` faults in the same list run cold as always |
| `python3 tools/test_fault.py` | Tests how it reads a unit run, which faults go to the warm server, and that its fault never outlives it (the backup, `--restore`, a SIGTERM mid-run), on a throwaway folder |
| `python3 tools/test_fresh_world.py` | Tests `fresh_world.py` on a made-up world in a throwaway folder; CI runs it |
| `tools/ship.sh "commit subject" "merge title" body.md` | Commits, merges main, runs `fastTest` and `tools/verify.sh`, then lands the branch with `tools/land.sh`, stopping at the first failure. The verify gets 400 s, or `SHIP_VERIFY_TIMEOUT` seconds (a slower machine: the T14 needs about 600), and a run stopped at that limit says so. It stops a branch that removes more than 50 lines under `src/main` that main's last 20 merges added (a squash that undoes main; `SHIP_DELETIONS_MEANT=1` when the removals are meant). It regenerates a conflicted `en_us.json`; `$CLAUDE_SESSION_URL` goes on the commit and the merge. `SHIP_FOLD=1` also folds `docs/progress/*.md` into `PROGRESS.md` in the same landing, for a phase's last PR (the body may be one of those notes: it is copied before the fold removes it) |
| `python3 tools/datagen_cache.py` | Drops datagen cache lines whose file on disk changed since (after a checkout, stash or merge), so the next `runData` really writes them; `tools/verify.sh` and `tools/ship.sh` run it first |
| `python3 tools/decision-page/build.py build\|extract\|answer ...` | Builds a decisions page for the owner from a JSON file of rows, reads the rows back out of a published page, and moves an answered row to "Answered already" (the `decision-page` skill) |
| `python3 tools/test_datagen_cache.py` | Tests it on a throwaway folder |
| `tools/test-slots.sh` | How many GameTest servers this machine runs at once (`VR_GAMETEST_SLOTS` overrides it) |
| `tools/verified.sh` | Records and reads which commits passed |
| `tools/test_verified.sh` | Tests that record |
| `tools/land.sh BRANCH ["title" [body.md]]` | Merges a verified branch into `main` on the forge, with no checkout and no force, and moves the primary checkout to it, and the local `main` branch forward (never back, nor while a worktree has it checked out). The title and body go in the merge commit |
| `tools/test_land.sh` | Tests `land.sh` against a local bare repository |
| `tools/rule-files.txt` | The files the unit tests read (the `CLAUDE.md` files, `HANDOFF.md`, the skills, the lists), as one regex: `tools/verify.sh` runs `fastTest` for a docs-only branch that touches one, and `tools/land.sh` won't land it unchecked |
| `tools/test_ship.sh` | Tests that `ship.sh` stops a branch that undoes main, hands over to main's newer copy of itself after merging main, and lands a folding ship whose body is one of the folded notes |
| `tools/ci-local.sh [--no-restart] [COMMIT]` | What CI ran on `main`, here, in the `reclaimer-ci` worktree with no run folders: build, tool tests, both suites with real saves, datagen up to date, and every restart test from `build.yml`, in two lanes side by side where `tools/test-slots.sh` has room (the second lane in a `reclaimer-ci2` worktree, which the run makes itself; `VR_CI_LANES=1` runs them in a row; `--no-restart` skips the main ones) |
| `tools/ci-lanes.sh [--aero-only] LANES LANE [WORKFLOW]` | The restart tests of `build.yml` (Aeronautics steps first, then the main matrix) and one lane's share of them, as `suite name` lines: every LANES-th test, so the lanes hold each once. `tools/ci-local.sh` runs on it; `tools/test_ci_lanes.sh` tests it |
| `tools/timed.sh SECONDS PATTERN command...` | Runs a command with a time limit and a thread dump on a hang |

### Looking things up
| Script | What it does |
|---|---|
| `tools/mcsrc.sh 'text'`, `tools/mcsrc.sh -f Name` | Searches the decompiled Minecraft and NeoForge sources |
| `python3 tools/progression.py [--check] [--page FILE]` | Writes `docs/recipes.md` from the generated data, fails if it's stale, or builds the Progression Map page from `tools/progression_page.html` |
| `python3 tools/reachability.py` | Works out what a survival player can really get, in about a second, and writes `docs/reachability.md`. Add a scenario to ask what a change would open |
| `/ponder <id>` | Ponder's own command: opens a scene straight away, such as `/ponder void_reclaimer:heater`, with no item to hover over. Close it with E |
| `python3 tools/ponder_structures.py` | Writes every Ponder scene's structure from the layouts in the script, after changing one |
| `python3 tools/relic_templates.py` | Writes the relic templates from their text layers in `tools/relic_templates/`, after changing one; `--check` says if any is out of date |

To check this list against the game's own, a temporary GameTest can print `dispatcher.getAllUsage(root.getChild("void_reclaimer"), source, false)`: the true list of every command.

`tools/progress_fold.py` folds `docs/progress/` into `PROGRESS.md`. It takes no arguments: `-h` or `--help` prints how it works, and any other argument is refused before a file is touched (it used to run the real fold). The art tools are in `tools/art/README.md`.

## How the tools work
Moved from `CLAUDE.md` on 2026-11-06: what the tools above do inside, for the ones that take some explaining.
- **Fast client:** `tools/client-test/quick.sh`: `start`, `swap` (a saved edit in the running game in about 3 s), `reload` (changed assets, models, animations and lang in about 15 s; F3+T after `./gradlew processResources` by hand), `shot`, `photo NAME` (four views and the facts in about 5 s), `compare A B`, `gui`, `cmd`, `test NAME` (a GameTest in the live client, slow, only when a log is not enough), `stop`. See `HANDOFF.md`.
- **Debug layer (G in photo mode):** `client/camera/PhotoDebug` turns on hit boxes and chunk borders, draws a crosshair, an outline on what the camera looks at and a panel of facts from `debug/DebugReadout` (common code, read on the integrated server's thread, so it is the real state: the first block or entity along the view with its properties, block entity, Create rotation, inventory, tanks, FE and saved NBT; the place's dimension, light, dust cloud and sky era; the player's body and reserves). Leaving photo mode restores the hit-box and chunk-border settings. Every photo-mode screenshot also writes the full facts to `screenshots/<name>.txt`.
- **Labels (L in photo mode):** `client/render/body/BoneProbe` reads each socket and mount from the render matrices in `BodyPartsLayer` (so animation and scale are included, and the rig and module positions cannot disagree), drawn as names over the model; sockets blue, mounts gold, dim when empty. The text file then lists them in blocks from the feet along the body's own axes (right, up, forward). In a GUI pass the same points are GUI pixels.
- **GUI layout (F6 on any screen, `client/debug/GuiDebug`):** outlines every visible widget and click region, red where two overlap (`debug/GuiLayout`, pure), with the mouse's GUI position, and writes the list to `debug/gui.txt` in the game folder; a screen with click regions that are not widgets implements `GuiDebug.Regions`.
- **Test scenes (`debug/TestScenes`, `/void_reclaimer scene arena|launch|drones|station|speedway|ship|heavy|frames|orbit|boots`):** a ready setup in deep space through the real assembly code, each with its own spot, safe to build again; the player is moved to a view of it. `arena` is a pale lit floor and two walls with a line every 16 blocks, for judging dark bodies and sizes. `speedway` is nine timed gates, a straight, a slalom and a straight, with each split in chat (`debug/GateTimer`), for tuning flight by the clock.
- **Showcase world (`debug/showcase/`, `/void_reclaimer showcase build|tour|list|kit|cancel`, `docs/showcase/README.md`):** every exhibit of the mod built idle in a fresh world by a tick-spread queue (`BuildQueue`), with labels, supply chests, a hub and a tour. An exhibit is one class in its wing's package and a row in its wing's page; its GameTest is generated (`ShowcaseExhibitGameTests`, `ShowcaseAeroGameTests`).
- **Scripted (`client/camera/PhotoScript`, client command `/vrphoto`):** `at x y z yaw pitch [fov]`, `focus crosshair|body|<x y z>`, `orbit yaw pitch distance`, `debug true|false`, `labels true|false`, `reload`, `shot name`, `sheet name [distance]` (four views, `PhotoSheet`; no distance fits the body, `BodyBounds`), `exit`. Shots are taken a few frames after the camera moves, from the finished frame (`RenderFrameEvent.Post`). T in photo mode opens chat and returns to the free camera when it closes.
- **Ship overlay (O in photo mode; `/vrphoto overlay true`):** `debug/ShipOverlay` draws each ship's box, centre of mass (magenta), velocity (blue) and an arrow per thruster, grey for what it could push and orange for what it pushes now, and adds the same facts to a shot's text file. `debug/LogisticsOverlay` adds each helper drone's route, heading, job and phase, and the Create rotation of nearby machines, red when overstressed. `debug/BoxOverlay` adds each big body's hit boxes, green when free and red inside a block, and a line for where it points. `debug/DebugShapes` (pure) carries lines and labels from the server to the client; new overlays add to it.
- **Item census (`/void_reclaimer link census <player>`, `debug/ItemCensus`):** counts everything a body carries and the items lying near it, and says what changed since the last count: run it before and after anything that moves items. What a body or the Replicator keeps unread (an item's mod gone) is counted by id behind `unread `.
- **Parts (`/void_reclaimer body remove <player> <socket> [<kind> <index>]`, `body preset <player> <chassis> [full]`):** takes one section or module off into the inventory, with tab completion, or builds a whole body: the quick way to see a body with a part missing.
- **Helm (`/void_reclaimer debug helm [player]`, `debug/HelmTrace`):** the last two seconds of a Helm's steering: the mouse, the turn it asked for, the ship's real spin, what its thrusters can do, and the lag from asking to turning. Use it before tuning `AimController`.
- **Chunks (`/void_reclaimer debug chunks [x z]`, `debug/ChunkReadout`):** one chunk's ticket level, status and entity state, plus how many chunks are held, finished and waiting, and the state of the queue. Use it when a chunk will not tick: a long queue looks just like a stuck chunk.
- **Paint (K in photo mode, `/vrphoto paint all|base|accent`):** draws a body's parts with the base texture only or the accent mask only, to see which pass a fault in the paint comes from. A whole-model rig's own body has no accent mask, so there it changes only the modules. Leaving photo mode restores it.
- **Tooltip (`/vrphoto tooltip [item]`, `client/debug/TooltipText`):** the tooltip of what the main hand holds, or of any item written as `/give` takes it (`minecraft:stick`, or with components in brackets), as numbered lines of text in chat and the log (`[tooltip]`): the lines the game would draw, with what other mods add and the advanced lines when F3+H is on, a blank line said as "(blank)" and a coloured line followed by its colour. It does not enter photo mode. Use it to check a tooltip with no mouse over a slot and no screenshot (`tools/client-test/quick.sh cmd "/vrphoto tooltip"`, then grep the log).
- **HUD layers (`/vrphoto layers`, `client/debug/LayerCensus`):** every HUD layer of the next frame, ours, vanilla's and other mods', numbered in the order drawn, in chat and the log (`[layers]`), with "(hidden)" after one whose drawing was cancelled (the client config's `hud.hiddenLayers`, the goggles readout at a Helm, or another mod). The ids are the ones `hiddenLayers` takes. It does not enter photo mode; with the HUD off (F1) it answers when the HUD is back.
- **Handling (`/vrphoto handling [all]`, `debug/HandlingReadout`):** your body's mass, top speed, top speed in its own lengths a second, acceleration, braking, time to top speed and stopping distance, or every built-in body's, in chat and the log. It is a client command because only the model knows a body's length. Use it before tuning speeds.
- **Time (P freeze, period step, comma quarter speed, in photo mode; `/vrphoto time freeze|step|slow|normal`):** `debug/DebugTime` drives the server's tick manager. Leaving photo mode restores normal time, and only if photo mode changed it, so a player's own `/tick` settings stay.
