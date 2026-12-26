# Void Reclaimer: CC functions

A line a function; `help vr/<page>` for the page. Events: `help vr/events`. CC's own API in short: `help vr/cc-api`.

## factory-machines: Factory machines (void_reclaimer:cloud_siphon, void_reclaimer:electrolyzer, void_reclaimer:spinner)
- getDensity() -> number: Cloud density at the siphon as of its last sample (0 outside a cloud)
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number
- getItems() -> table: The output slots
- getItems() -> table: Input and output slots
- getPower() -> number: Power from the shaft (and any addon), 1 at 64 RPM; electricity tops it...
- getProgress() -> number
- getSpeed() -> number
- getStatus() -> string: What the siphon is doing, as the word its goggles say
- getTanks() -> list: Water, oxygen and hydrogen, in that order

## dyson-launch-chain: Dyson launch chain (void_reclaimer:kinetic_drive_base, void_reclaimer:launch_controller, void_reclaimer:payload_chamber, void_reclaimer:quantum_receiver)
- assemble() -> string: Assembles the complex
- disassemble() -> string: Sets the complex down
- getItems() -> table: The controller's payload slots
- getItems() -> table: The chamber's slots
- getLaunches() -> number: Payloads this complex has fired
- getLaunches() -> number: Payloads this driver has fired
- getProgress() -> number: Wind-up of the next launch, 0 to 1
- getSpeed() -> number
- getSpeed() -> number: The speed it turns the network at (RPM), 0 before any truss is launched
- getSphere() -> table
- getStressCapacity() -> number: Stress capacity it adds, in SU (capacity per RPM times its speed)
- hasPayload() -> boolean: Whether a payload is loaded
- hasPayload() -> boolean: Whether the chamber above holds a payload ready to fire
- isAssembled() -> boolean: Whether the ring is complete and the pad filled
- isAssembled() -> boolean: Whether the Payload Chamber and Barrel Nozzle sit on top of this base
- listen() -> boolean: Asks for this block's events on the calling computer
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_launch

## spawn-and-travel: Spawn and travel

## ship-thrusters: Ship thrusters (void_reclaimer:airship_propeller, void_reclaimer:bio_engine, void_reclaimer:chemical_thruster, void_reclaimer:gyroscope, void_reclaimer:ion_thruster, void_reclaimer:rcs_thruster)
- getAirflow() -> number: How fast it moves air at this speed
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number
- getForce() -> number: The force it pushes with right now
- getPower() -> number: The power it runs at now, 0 to 15
- getPower() -> number: The share of its push it gives now, 0 to 15
- getSpeed() -> number
- getTanks() -> list: The fuel tank
- getThrottle() -> number: The throttle it runs at, 0 to 1
- getThrust() -> number: How hard it pushes at this speed in thin air's terms, by the share a...
- getTurn() -> number: How fast it is changing the ship's spin right now, degrees per second...
- isActive() -> boolean: Whether it is turning fast enough to push
- isFiring() -> boolean
- release() -> boolean: Gives it back to redstone, if this computer holds it; whether it did
- release() -> boolean: Gives it back to a Helm, if this computer holds it; whether it did
- release() -> boolean: Lets it push fully again, if this computer holds it; whether it did
- setPower(power: number): Sets its power, a whole 0 to 15 as redstone's, and holds it from...
- setPower(power: number): Scales its push, a whole 0 (none) to 15 (full), held until `release()`;...
- setPowerNormalized(power: number): Sets its power as a share, 0 to 1, and holds it as `setPower` does
- setPowerNormalized(power: number): Scales its push as a share, 0 to 1, held as `setPower` does
- setTurn(pitch: number, yaw: number, roll: number): Orders a turn, held until `release()` or the computer goes

## helm: Helm (void_reclaimer:helm)
- approachDock() -> boolean: Autopilot
- clearAutopilot() -> boolean: Ends the calling computer's autopilot command
- clearInput() -> boolean: Lets go of the Helm
- clearMatchedVessel(): Ends the speed match
- faceDirection(x: number, y: number, z: number) -> boolean: Autopilot
- faceVelocity() -> boolean: Autopilot
- getAcceleration() -> number: The most the thrusters can speed the vessel up in any one way, in...
- getApproach() -> table or nil: The way in to the nearest free Docking Clamp on another ship within...
- getAttitude() -> table: Which way the ship points, degrees
- getAutopilot() -> table or nil: The script's autopilot command
- getBalance() -> table or nil: The balance of the vessel the Helm is built into (docs/design/ui.md,...
- getBlackHoles() -> list: The black holes found so far in the Helm's level, nearest first (black...
- getCollisionWarning() -> table or nil: What the vessel would meet along its motion, within ten seconds and 640...
- getCrew() -> java.util.List: Everyone in the vessel's chairs, the Helm's sitter first
- getDockedTo() -> string or nil: The name of the station holding the vessel, or nil when it is not...
- getEnergy() -> number: Forge Energy the Helm holds to charge its pilot's body with; flying...
- getEnergyCapacity() -> number: The most Forge Energy the Helm holds
- getG() -> table: The G-force the vessel's blocks feel, in g (n1118c-helm-getg)
- getGravity() -> table: The gravity at the Helm, where its vessel has carried it, in shares of...
- getInput() -> table or nil: What the Helm's script last set
- getLastAutopilotEnd() -> table or nil: How the last autopilot command ended, or nil when none has since the...
- getLogbook() -> java.util.Map or nil: The vessel's log, or nil when it has none
- getMatchedVessel() -> string or nil: The name of the vessel the Helm matches speed with ("" for one with no...
- getOnScriptLoss() -> string: `"hold"` or `"coast"`
- getOrbit() -> table or nil: The orbit of the Helm's vessel round the black hole that pulls it (item...
- getPilot() -> string or nil: The name of whoever flies the vessel, from the Helm or a Crew Station,...
- getPilotCharge() -> number: The energy a second the Helm gave its pilot's body at its last look,...
- getPosition() -> table or nil: Where the Helm is in the world right now
- getRegistryNumber() -> string or nil: The vessel's registry number, such as "VR-0412", or nil on a station...
- getRotation() -> table: How well the ship can turn each way, 0 to 1
- getScriptTimeout() -> number: The dead man's switch, in seconds
- getSpeedCap() -> number: The Helm's top speed in blocks per second (the config...
- getSpin() -> table: The ship's turning rate, degrees per second, as the pilot reads it
- getSupplies() -> table: Fuel and energy across the ship's thrusters
- getThrusterCount() -> number: Thrusters the Helm found on its ship
- getTranslation() -> table: How well the ship can push each way, 0 to 1
- getVelocity() -> table: The ship's speed along the Helm's axes, blocks per second
- getVesselName() -> string or nil: The vessel's name, or nil when it has none
- getWear() -> table or nil: The condition of the vessel the Helm is built into (block wear PR 8a)
- giveControls(name: string) -> values: Gives the controls to the player named `name`, who sits in this Helm or...
- hasControl() -> boolean: Whether the calling computer's input flies the vessel now
- holdPosition([x: number], [y: number], [z: number]) -> boolean: Autopilot
- isDocked() -> boolean: Whether a station's Docking Clamp holds the vessel
- isHoldingAfterScriptLoss() -> boolean: Whether the Helm holds its vessel because its script was lost
- isOnShip() -> boolean: Whether the Helm is built into a ship
- isParked() -> boolean: Whether the parking hold is on
- isTransponderOn() -> boolean or nil: Whether the vessel's transponder is on, so that others' contacts show...
- listen() -> boolean: Asks for the events of this Helm's ship on the calling computer
- matchNearestVessel() -> boolean: Matches speed with the nearest other vessel in range
- matchVelocity() -> boolean: Autopilot
- setDampener(on: boolean): Turns the script's dampener on or off
- setInput(surge: number, sway: number, heave: number, roll: number, pitch: number, yaw: number): Flies the vessel from the calling computer
- setOnScriptLoss(mode: string): What the Helm does when its script's computer is lost (shut down,...
- setParked(parked: boolean): Turns the parking hold on or off
- setRcsLock(on: boolean): Turns the script's RCS lock on or off (the owner's answer of 2026-11-11)
- setTransponder(on: boolean): Turns the vessel's transponder on or off
- setVesselName(name: string): Names the vessel, docked or not; "" takes its name away
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_autopilot_done, vr_black_hole_found, vr_docked, vr_docked_here, vr_hangar_left, vr_hangar_parked, vr_orbit_entered, vr_orbit_left, vr_pilot_left, vr_pilot_seated, vr_ship_caught_up, vr_ship_closing, vr_ship_crash, vr_ship_hit, vr_ship_rested, vr_ship_resumed, vr_undocked

## station-core: Station Core (void_reclaimer:station_core)
- assemble() -> string: Assembles the blocks connected to the core into a station, as sneak-use...
- disassemble() -> string: Disassembles the station back into the world, as sneak-use does
- getBuilder() -> string: The name of the player who built the station (placed its heart), or nil...
- getChestSize() -> number: How many slots of the station's chest are open now
- getDronesCharging() -> number: How many Helper Drones are close enough to charge from this core
- getFilledSlots() -> number: How many of the station chest's slots hold something
- getName() -> string: The station's name
- getPosition() -> table: Where the core is in the world right now (a station moves)
- isAssembled() -> boolean: Whether the core is built into an assembled station (a Sable ship)...
- preview() -> table: What sneak-use would do now, without doing it
- setName(name: string): Renames the station (an empty name restores the default), cut at 32...
- share(name: string) -> boolean: Shows the station's HUD marker to the player called `name` too, as its...
- sharedWith() -> java.util.List: The names of the players the station's builder shared its HUD marker...
- unshare(name: string) -> boolean: Takes the player called `name` off the station's list (online or not)

## block-names: Block names (void_reclaimer:backup_core, void_reclaimer:station_anchor, void_reclaimer:station_core)
- getLabel() -> string: The block's name
- setLabel(name: string) -> boolean: Renames the block (an empty name restores its default); a name over 32...

## block-settings: Block settings (void_reclaimer:control_settings)
- getSettings() -> list: The block's settings a Control Panel row shows now, in the row's order
- setSetting(...) -> values: Sets the setting `id` (a bare id is ours) to `value`

## station-anchor: Station Anchor (void_reclaimer:station_anchor)
- assemble() -> string: Assembles the blocks connected to the anchor into a station, as...
- disassemble() -> string: Sets the station down as blocks, as sneak-use does
- getBuilder() -> string: The name of the player who built the station (placed its heart), or nil...
- getChestSize() -> number: How many slots of its chest are open now
- getEnergy() -> number: Forge Energy in the anchor's reserve
- getEnergyCapacity() -> number: The most Forge Energy the reserve holds
- getEnergyUse() -> number: Forge Energy the anchor uses each tick it holds its station as it is now
- getHold() -> boolean: The switch
- getHoldCost() -> number: Forge Energy holding its station has cost each tick beyond...
- getMaxBlocks() -> number: The most blocks the anchor assembles into one station
- getName() -> string: The station's name
- getPosition() -> table: Where the anchor is in the world right now (a station moves)
- getTimeLeft() -> number: Whole seconds its reserve lasts at its upkeep and what holding has cost...
- isAssembled() -> boolean: Whether the anchor is built into an assembled station (a Sable ship)...
- isHolding() -> boolean: Whether the anchor holds its station still right now
- preview() -> table: What sneak-use would do now, without doing it, as at a Station Core...
- setHold(hold: boolean): Sets the switch
- setName(name: string): Renames the station (an empty name restores the default), cut at 32...
- share(name: string) -> boolean: Shows the station's HUD marker to the player called `name` too, as its...
- sharedWith() -> java.util.List: The names of the players the station's builder shared its HUD marker...
- unshare(name: string) -> boolean: Takes the player called `name` off the station's list (online or not)

## asteroid-tug: Asteroid Tug (void_reclaimer:asteroid_tug)
- getHeldBlocks() -> number: How many blocks the held rock had when grabbed, or 0
- getStatus() -> string: What the tug last did or found
- grab() -> string: Grabs the rock touching the tug's face; returns the status
- isHeldFast() -> boolean: Whether the held rock is held fast now
- isHolding() -> boolean: Whether the tug holds a rock (held fast or not
- release() -> string: Lets the held rock go; returns the status

## mag-clamp: Mag Clamp (void_reclaimer:mag_clamp)
- getComputerOn() -> boolean: Whether a computer turned the clamp on (redstone may turn it on as well)
- getEnergy() -> number: Forge Energy stored
- getEnergyCapacity() -> number: Forge Energy it can hold
- getStatus() -> string: What the clamp last did or found
- isHeldFast() -> boolean: Whether the held ship is held fast now
- isLocked() -> boolean: Whether the clamp holds a ship (held fast or not
- isOn() -> boolean: Whether the clamp is on
- isPulling() -> boolean: Whether the clamp is pulling another ship in, from up to four blocks in...
- listen() -> boolean: Asks for this clamp's events on the calling computer
- setOn(on: boolean): Turns the clamp on or off from the computer; it locks or lets go at its...
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_mag_let_go, vr_mag_locked

## docking-clamp: Docking Clamp (void_reclaimer:docking_clamp, void_reclaimer:docking_collar)
- dock() -> string: Docks the ship touching the clamp's face, or keeps a rock there a ship...
- getDockedName() -> string: The docked ship's name, or an empty string
- getKeepRocks() -> boolean: Whether the clamp keeps a loose rock at its face a ship, held by a...
- getKeptBlocks() -> number: How many blocks the rock the clamp keeps a ship has; 0 when it keeps...
- getStatus() -> string: What the clamp last did or found
- isDocked() -> boolean: Whether a ship is docked
- listen() -> boolean: Asks for this clamp's events on the calling computer
- release() -> string: Lets the docked ship, or the kept rock, go; returns the status
- setKeepRocks(keep: boolean): Sets `getKeepRocks`, for the next rock
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_docked, vr_rock_kept, vr_rock_let_go, vr_undocked

## hangar-cradle: Hangar Cradle (void_reclaimer:hangar_cradle)
- getPadSize() -> table: The pad's longer and shorter side, in blocks
- getShipName() -> string: The name of the ship parked, or on its way in; an empty string for none...
- getStatus() -> string: What the pad does, or why it takes nothing
- isOn() -> boolean: Whether the pad is on
- isParked() -> boolean: Whether a ship is parked on the pad
- listen() -> boolean: Asks for this pad's events on the calling computer
- release() -> string: Lets the parked ship go; returns leaving, or empty with none parked, or...
- setOn(on: boolean): Switches the pad on or off, as sneak-use does
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_hangar_left, vr_hangar_parked

## repair-bay: Repair Bay (void_reclaimer:repair_bay)
- getNeeds() -> table: Everything the rest of the work on the held vessel wants against what...
- getStatus() -> table: Whether the bay is formed and why not
- getWork() -> table: The bay's work on the vessel it holds
- listen() -> boolean: Asks for this bay's events on the calling computer
- start() -> string: Takes hold of the one vessel wholly inside the box again, after it was...
- stop() -> string: Lets the held vessel go; it is not held again until it has left the...
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_repair_done, vr_repair_short

## uplink-seat: Uplink Seat (void_reclaimer:uplink_seat)
- getFacing() -> string: The way it faces, as a side's name (`"north"` and so on)
- getOccupant() -> string: That player's name, or an empty string
- getRange() -> number: How far the seat reaches now, in blocks
- getSeatId() -> string: The seat's id, which it keeps for good
- isOccupied() -> boolean: Whether a player is linked from this seat
- isShielded() -> boolean: Whether it has an Ion Shield Upgrade

## crew-station: Crew Station (void_reclaimer:crew_station)
- getSitter() -> string or nil: The name of whoever sits here, or nil
- hasHelm() -> boolean: Whether there is a Helm aboard for this station to work with
- isFlying() -> boolean: Whether whoever sits here flies the vessel

## bunk: Bunk (void_reclaimer:bunk)
- getOccupant() -> string or nil: The name of whoever lies in it, or nil
- isCharging() -> boolean: Whether it charges the body in it

## table: Table (void_reclaimer:table)
- getItem() -> values: What lies on the table

## intake: Intake (void_reclaimer:intake)
- getKind() -> values: The dust kind it scoops now, as an id; nil when it scoops none
- getRate() -> number: Dust a second it puts into its tank
- getStatus() -> string: What it does, as of its last look, once a second
- hasTank() -> boolean: Whether a tank that takes dust, or any fluid, is beside it

## suit-rack: Suit Rack (void_reclaimer:suit_rack)
- getSet() -> list: The modules on the rack, in order

## wall-shelf-and-tool-hooks: Wall Shelf and Tool Hooks (void_reclaimer:shelf)
- getItems() -> table: What it shows, by place from 1 at the top left
- getPlaces() -> number: How many places it has
- getUnread() -> number: How many things of a mod that is gone it keeps and can't show

## relay: Relay (modem, void_reclaimer:relay)
- close(channel: number): Closes `channel` for the calling computer
- closeAll(): Closes every channel the calling computer has open on this relay
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number: The size of the buffer
- getEnergyUse() -> number: Forge Energy it uses each tick while it runs
- getRange() -> number: How far it reaches now, in blocks, while it has power
- getRelayCount() -> number: How many relays this dimension knows
- getRelayId() -> string: The relay's id, which it keeps for good
- isOnline() -> boolean: Whether it has power; a dark relay passes nothing on
- isOpen(channel: number) -> boolean: Whether the calling computer has `channel` open on this relay
- isShielded() -> boolean: Whether it has an Ion Shield Upgrade
- isWireless() -> boolean: True
- listen() -> boolean: Asks for this relay's events on the calling computer
- open(channel: number): Opens `channel` (0 to 65535, 128 at a time) for the calling computer,...
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- transmit(channel: number, replyChannel: number, payload: any): Sends `payload` on `channel`, to be heard as `modem_message` (the name...
- events: vr_relay_offline, vr_relay_online

## gravity-generator: Gravity Generator (void_reclaimer:gravity_generator)
- getBox() -> java.util.Map: The box's sides in blocks
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number: The size of the buffer
- getEnergyUse() -> number: Forge Energy it uses each tick it runs, for its field as set now
- getMaxRadius() -> number: The largest radius this world allows
- getMode() -> string: "point" (toward itself) or "plane" (onto the face it stands on)
- getRadius() -> number: The field's radius, in blocks
- getShape() -> string: "sphere" or "box"
- getStrength() -> number: The field's strength, from -1 to 1 of normal gravity
- isOn() -> boolean: Whether its own switch is on; it still needs power and no redstone...
- isOnline() -> boolean: Whether its field is on
- isPowered() -> boolean: Whether a redstone signal switches it off, which a script can't override
- setBox(width: number, height: number, depth: number) -> java.util.Map: Sets the box's sides, each kept to 1 up to `getMaxRadius()`
- setMode(mode: string) -> string: Sets the mode, "point" or "plane"
- setOn(on: boolean) -> boolean: Switches it on or off (saved)
- setRadius(radius: number) -> number: Sets the radius, kept to 1 up to `getMaxRadius()`
- setShape(shape: string) -> string: Sets the shape, "sphere" or "box"
- setStrength(strength: number) -> number: Sets the strength, kept to -1 up to 1; returns what it was set to

## artificial-mass: Artificial Mass (void_reclaimer:artificial_mass)
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number: The size of the buffer
- getEnergyUse() -> number: Forge Energy it uses each tick it runs, for its mass as set now
- getGravity() -> java.util.Map: The gravity where the block stands now, whether it runs or not
- getMass() -> number: The mass it is set to, from 0 to 1
- getPulledMass() -> number: The mass fields pull on now
- isOnline() -> boolean: Whether it has mass now
- isPowered() -> boolean: Whether a redstone signal switches it off, which a script can't override
- setMass(asked: number) -> number: Sets the mass, kept to 0 up to 1 and to the nearest twentieth, as the...

## hull-door-pressure-door-and-hull-hatch: Hull Door, Pressure Door and Hull Hatch (void_reclaimer:hull_door)
- close() -> boolean: Closes it; false if it was closed already or redstone holds it open
- isOpen() -> boolean: Whether it is open
- isPowered() -> boolean: Whether a redstone signal holds it open, which a script can't override
- open() -> boolean: Opens it; false if it was open already or redstone holds it
- toggle() -> boolean: Opens it if closed, closes it if open; false if redstone holds it

## sealed-door: Sealed Door (void_reclaimer:wreck_door)
- isOpen() -> boolean: Whether it is open

## sliding-hatch-blast-door-and-hangar-door: Sliding Hatch, Blast Door and Hangar Door (void_reclaimer:iris_hatch, void_reclaimer:sliding_hatch)
- close() -> boolean: Shuts the door; false if it was shut already or redstone holds it open
- getOpenness() -> number: How far open the door is going, from 0 shut to 1 open
- getSize() -> table: The door's size
- getSpeed() -> number: The door's speed, as a share of the usual
- isMoving() -> boolean: Whether it is still on its way
- isOpen() -> boolean: Whether the door is open at all, partway or more
- isPowered() -> boolean: Whether a redstone signal at any block of the door holds it open, which...
- open() -> boolean: Opens the door fully; false if it was so already or redstone holds it
- setOpenness(openness: number) -> boolean: Sends the door partway, from 0 shut to 1 open; false if it is there...
- setSpeed(speed: number) -> number: Sets the door's speed, from 0.25 to 4 times the usual
- toggle() -> boolean: Shuts the door if it is open at all, opens it fully if shut; false if...

## airlock-panel: Airlock Panel (void_reclaimer:airlock_panel)
- cycle() -> boolean: Shuts the open door and opens the next one, as a hand on the panel...
- getDoorCount() -> number: How many doors its room has, the nearest to the panel counted first; 0...
- getOpenDoor() -> number or nil: The door that stands open, counted from 1, or nil
- getState() -> string: What its lamp shows
- openDoor(door: number) -> boolean: Opens one door, counted from 1, once the others are shut; false if it...

## hull-redstone-link: Hull Redstone Link (void_reclaimer:hull_link)
- getFrequency() -> values: The ids of the two items of its frequency, nil for an empty slot; nil,...
- getSignal() -> number: The strength it sends or receives now, 0 to 15
- isOwnVessel() -> boolean: Whether it talks only to the Hull Redstone Links of its own vessel that...
- isReceiver() -> boolean: Whether it receives; else it sends
- send(strength: number): Has it send at least `strength` (0 to 15), whatever the redstone beside...
- setFrequency([first: string], [second: string]): Sets both items of its frequency by their ids, nil or nothing for an...
- setOwnVessel(own: boolean): Keeps it to its own vessel, or lets it talk to every link in reach
- setReceiver(receiver: boolean): Has it receive, or send

## iris-hatch: Iris Hatch

## alarm-panel: Alarm Panel (void_reclaimer:alarm_panel)
- getReason() -> string or nil: Why it sounds
- isSounding() -> boolean: Whether the alarm sounds
- silence(): Silences the alarm, whatever set it off
- sound(): Sounds the alarm aboard until it is silenced

## hull-lamp-light-strip-nav-light-and-alarm-light: Hull Lamp, Light Strip, Nav Light and Alarm Light (void_reclaimer:ship_light)
- getColor() -> string: The dye its face is tinted with, by name
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number: The size of the buffer
- getEnergyUse() -> number: Forge Energy it uses each tick while it shines
- isFlashing() -> boolean: Whether it flashes while it shines; false for a Hull Lamp or a Light...
- isHeldByRedstone() -> boolean: Whether a redstone signal holds it off, which a script can't override
- isLit() -> boolean: Whether it shines now
- isOn() -> boolean: Whether it is switched on; it still needs power, and no redstone...
- setColor(name: string): Dyes it, as a dye does but free
- setFlashing(flashing: boolean): Makes a Nav Light flash or shine steadily; an error on a light that...
- setOn(on: boolean): Switches it on or off

## hull-camera: Hull Camera (void_reclaimer:hull_camera)
- getFacing() -> string: The way it looks, as a side's name (`"up"`, `"north"` and so on)
- getId() -> number: Its id
- getLabel() -> string or nil: Its name, or nil when it has none
- getRange() -> number: How far it sees, in blocks
- getTurn() -> values: The yaw and pitch it was last turned to, in degrees from its facing (0,...
- getZoom() -> number: Its zoom, 1 to 4 (1 until set)
- setLabel(name: string) -> boolean: Names it (an empty name clears it), as any rename of a block does...
- setRange(blocks: number) -> number: Sets how far it sees, in blocks
- setZoom(zoom: number) -> number: Sets its zoom, kept between 1 (its whole view) and 4
- turn(yaw: number, pitch: number) -> values: Turns it `yaw` degrees right of its facing (left below 0) and `pitch`...

## video-screen: Video Screen (void_reclaimer:video_screen, void_reclaimer:wall_screen)
- getCameras() -> list: The Hull Cameras loaded now in the screen's dimension, by id, each a...
- getFeed() -> number or nil: The id of the camera the joined screen shows, or nil when it shows none
- setFeed([id: number]): Sets the camera the joined screen shows, by its id; nil, 0 or below...

## wall-screen: Wall Screen (void_reclaimer:wall_screen)
- getPicture() -> string: The picture the joined screen shows while no camera is on, by name;...
- getPictures() -> list: The names of every picture
- setPicture(name: string): Shows that picture on the joined screen while no camera is on

## registry-plate: Registry Plate (void_reclaimer:registry_plate)
- getLogbook() -> table or nil: The vessel's log, or nil when it has none
- getRegistryNumber() -> string or nil: The vessel's registry number, such as "VR-0412", or nil on a station...
- getVesselName() -> string or nil: The name the plate shows, a vessel's or a station's, or nil for none
- isTransponderOn() -> boolean or nil: Whether the vessel's transponder is on, so that others' contacts show...
- setTransponder(on: boolean): Turns the vessel's transponder on or off
- setVesselName(name: string): Names the vessel, docked or not; "" takes its name away

## wired-hull-plate-and-wired-conduit: Wired Hull Plate and Wired Conduit (void_reclaimer:wired_plate)
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number: The size of the buffer
- getEnergyPerStep() -> number: The most Forge Energy it hands on to each touching block in one step (4...

## cover-frame: Cover Frame (void_reclaimer:cover_frame)
- getCover() -> string or nil: The id of the block it looks like, or nil for a bare frame

## marking: Marking (void_reclaimer:marking)
- getColor() -> string: Its dye, by name; a warning sign shows none and stays yellow and black
- getMarking() -> string: The name of what it shows
- getMarkings() -> list: Every name there is

## stenciled-plate: Stenciled plate (void_reclaimer:stenciled_plate)
- getColor(side: string) -> string or nil: The dye of what `side` shows, or nil for a bare one
- getMarking(side: string) -> string or nil: The name of what `side` shows, or nil for a bare one
- getMarkings() -> list: Every name there is
- getSides() -> list: The painted sides, by the way each faces

## hull-battery: Hull Battery (void_reclaimer:hull_battery)
- getEnergy() -> number: Forge Energy stored
- getEnergyCapacity() -> number: The most it stores
- getTransferRate() -> number: The most Forge Energy it takes in from one source, or hands to each...

## jump-drive: Jump Drive (void_reclaimer:jump_drive)
- canJump(name: string, [options: table]) -> values: Whether this drive's vessel could start a jump to the owner's place...
- cancel() -> boolean: Stops this drive's vessel's spool, if it has one; nothing was paid
- getChargeRate() -> number: The most Forge Energy this drive takes in a tick
- getDrives() -> number: How many drives are aboard this vessel and pool their charge, this one...
- getEnergy() -> number: Forge Energy this drive holds
- getEnergyCapacity() -> number: The most this drive holds
- getPlaces() -> list: The places this drive's owner knows, marks first then known places,...
- getSpool() -> table or nil: This drive's vessel's spool, or nil
- getVesselCapacity() -> number: The most the drives aboard this vessel hold together
- getVesselEnergy() -> number: Forge Energy the drives aboard this vessel hold together
- jump(name: string, [options: table]) -> values: Starts this drive's vessel spooling for a jump to the owner's place...
- listen() -> boolean: Starts this computer's jump events from the drive
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_jump_spooling, vr_jump_stopped, vr_jumped

## cargo-railgun-and-railgun-catcher: Cargo Railgun and Railgun Catcher (void_reclaimer:cargo_railgun, void_reclaimer:railgun_catcher)
- canFire() -> values: True, or false and why it can't fire now
- fire() -> values: Fires all it holds at its Catcher
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number: How much the buffer holds
- getLoad() -> number: How many of its slots hold something
- getRange() -> number: How far a railgun reaches now, in blocks
- getReachable() -> list: The Catchers a railgun can fire to, one table each (relay-cc)
- getTarget() -> table: Where a railgun's Catcher is, as `x`, `y` and `z`, or nothing
- listen() -> boolean: Asks for this block's events on the calling computer (`CCEventBridge`)
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_railgun_arrived, vr_railgun_fired, vr_relay_failing

## probe-launcher: Probe Launcher (void_reclaimer:probe_launcher)
- canFire() -> values: True, or false and why it can't fire now
- fire() -> values: Fires at its target
- getCoils() -> number: How many coils are fitted
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number
- getHeading() -> table: Which way it faces
- getRange() -> number: How far it fires now, in blocks
- getTarget() -> table: Where it is aimed, or nothing
- isBlind() -> boolean: Whether it ignores its target and fires as far as it can the way it...
- listen() -> boolean: Asks for this block's events on the calling computer
- setBlind(blind: boolean)
- setTarget(x: number, y: number, z: number): Aims it at a place
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_probe_fired

## charging-pad: Charging Pad (void_reclaimer:charging_pad)
- clearJob(id: string): Takes the drone's job away
- getBodiesCharging() -> number: How many bodies standing on it it charged at its last look, about a...
- getDrones() -> list: The drones in reach of the pad, the nearest first, each a table
- getDronesCharging() -> number: How many drones it charged at its last look, about a second ago
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number: The size of the buffer
- getEnergyUse() -> number: Forge Energy it uses each tick for each drone it charges
- getRange() -> number: How far it reaches, in blocks
- getWatchSignal() -> number: The redstone strength the pad gives now, 0 to 15
- listen() -> boolean: Asks for this pad's events on the calling computer
- setCollect(id: string, x: number, y: number, z: number, [tankX: number], [tankY: number], [tankZ: number]): Sets the drone to collect cloud dust at the position and bring it to...
- setFerry(id: string, sourceX: number, sourceY: number, sourceZ: number, destinationX: number, destinationY: number, destinationZ: number): Sets the drone to ferry
- setMine(id: string, mineX: number, mineY: number, mineZ: number, destinationX: number, destinationY: number, destinationZ: number): Sets the drone to mine
- setRepair(id: string): Sets the drone to repair round this pad (block wear PR 7)
- setWatch(id: string): Sets the drone to watch from this pad (the watch drone, 2026-11-19)
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_watch

## heater: Heater (void_reclaimer:heater)
- getBurnTicks() -> number: Ticks left on the piece burning now
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number: The size of the buffer
- getFuel() -> number: Pieces of fuel waiting in its slot
- getHeat() -> string: "cold", "heated" or "superheated"

## solar-tracker: Solar Tracker (void_reclaimer:solar_tracker, void_reclaimer:solar_tracker_mk2)
- getOutputShare() -> number: The share of its full output the light gives, 0 to 1
- getSpeed() -> number: The speed it turns the network at (RPM), 0 in the dark
- getStressCapacity() -> number: Stress capacity it adds, in SU (capacity per RPM times its speed)
- getSunlight() -> number: The effective sky light it turns by, 0 to 15; deep space's sun is 10,...

## solar-panel: Solar Panel (void_reclaimer:folded_solar_wing, void_reclaimer:solar_panel)
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number: The size of the buffer
- getFacing() -> number: How much its top faces the sky, 0 to 1
- getGeneration() -> number: Forge Energy it makes each tick in the light it has now
- getOutputShare() -> number: The share of its full output the light gives, 0 to 1
- getSunlight() -> number: The effective sky light it makes energy by, 0 to 15; deep space's sun...

## folded-solar-wing: Folded Solar Wing (void_reclaimer:folded_solar_wing)
- getOpenness() -> number: How far out it is now, 0 folded to 1 all the way; it makes power only...
- getWings() -> number: How many wings move as one with it, itself among them
- hasRoom() -> boolean: Whether it has the room to unfold
- isOpen() -> boolean: Whether it is out, or on its way out
- setOpen(open: boolean): Unfolds or folds it and the wings beside it; an error with what is in...

## swarm-dish: Swarm Dish (void_reclaimer:swarm_dish)
- getDishesSharing() -> number: How many loaded dishes that see the sun share the swarm's power now
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number: The size of the buffer
- getGeneration() -> number: Forge Energy it took in its last tick
- getMappingShare() -> number: The share of the live satellites that map signals instead of beaming...
- getSatellites() -> java.util.Map: The live satellites that beam light and those that map, as `{ light =...
- getSwarmPower() -> number: The swarm's whole power now, in Forge Energy a tick, before it is shared
- seesSun() -> boolean: Whether it sees the sun, as it last looked (once a second)
- setMappingShare(share: number) -> number: Sets the swarm's mapping share, 0 to 1, for every dish; returns the...

## greenhouse: Greenhouse (void_reclaimer:greenhouse)
- getCapacity() -> number: The size of each of its two tanks, in millibuckets
- getMirroredLight() -> number: How many times as fast it works in the Dyson swarm's mirrored light,...
- getOxygen() -> number: Millibuckets of oxygen in its tank
- getOxygenMade() -> number: Millibuckets of oxygen it made in its last second
- getRate() -> number: Millibuckets of oxygen it makes each second in full sun
- getSunShare() -> number: The share of its full output the sun gives it, 0 to 1
- getWater() -> number: Millibuckets of water in its tank

## powered-press: Powered Press (void_reclaimer:powered_press)
- getDust() -> table: The dust in its tank
- getDustCapacity() -> number: The most dust its tank holds
- getEnergy() -> number: Forge Energy it holds
- getEnergyCapacity() -> number: The most it holds
- getProgress() -> number: How far through its stroke it is, 0 to 1
- getStatus() -> string: What it does
- isEnabled() -> boolean: Whether it may work
- setEnabled(enabled: boolean): Switches it on or off

## recycler: Recycler (void_reclaimer:recycler)
- getDust() -> table: The dust in its tank
- getDustCapacity() -> number: The most of each kind its tank holds
- getEnergy() -> number: Forge Energy it holds
- getEnergyCapacity() -> number: The most it holds
- getProgress() -> number: How far it is with the item it works on, 0 to 1
- getStatus() -> string: What it does
- isEnabled() -> boolean: Whether it may work
- setEnabled(enabled: boolean): Switches it on or off

## steam-turbine: Steam Turbine (void_reclaimer:steam_turbine)
- getBurnTicks() -> number: Ticks left on the piece of fuel burning now
- getFuel() -> number: Pieces of fuel waiting
- getIce() -> number: Ice items waiting to melt
- getSpeed() -> number: The speed it turns the network at (RPM), 0 while it stands still
- getStressCapacity() -> number: Stress capacity it adds, in SU (capacity per RPM times its speed)
- getWater() -> number: Water in its tank, in mB
- getWaterCapacity() -> number: The tank's size, in mB
- isRunning() -> boolean: Whether it is boiling, and so turning, now

## fabricator: Fabricator (void_reclaimer:fabricator)
- canCraft(recipe: string) -> values: True if `craft` would queue `recipe` now (the same checks, nothing...
- cancel(index: number) -> boolean: Cancels job `index` (from 1, as `getJobs` lists them) and puts what it...
- clearStock(recipe: string) -> boolean: Takes away the standing order for `recipe`
- clearUnreadSavedPatterns() -> number: Lets go of the saved patterns it can't read, for good
- clearUnreadStock() -> number: Lets go of the standing orders it can't read, for good
- craft(recipe: string, [count: number]) -> values: Queues `count` jobs (one when left out) of `recipe` (a crafting...
- forgetPattern(recipe: string) -> boolean: Forgets the pattern saved for `recipe`
- getEnergy() -> number: Forge Energy in its buffer
- getEnergyCapacity() -> number: The size of its buffer
- getJobs() -> list: The queue, the job being worked first
- getMissing(recipe: string) -> list: What the storage touching it is short of for `recipe`, one `{name,...
- getOutput() -> table: Its output slots
- getOutputMode() -> string: Where what a job makes goes
- getPattern() -> table: The pattern laid out in its Grid
- getPatternRecipe() -> string: The crafting recipe the pattern lays out, as an id, or nil
- getPayMode() -> string: Where a job's items are paid from
- getQueueLimit() -> number: How many jobs its queue holds at most
- getSavedPatterns() -> values: Its saved patterns, in the order saved, then how many saved patterns it...
- getStock() -> values: Its standing orders, in the order given, then how many saved orders it...
- getStorage() -> list: What the storage touching it holds, that a job could use
- isPowered() -> boolean: Whether its last tick of work ran on power, so faster
- isWaitingForRoom() -> values: Whether the job in front is done and waits for room in the output; and,...
- listen() -> boolean: Asks for this Fabricator's events on the calling computer
- planTree(item: string, [count: number]) -> values: What a tree of `count` (one when left out) of `item` would take and make
- queueTree(item: string, [count: number]) -> values: Queues the tree `planTree` describes as ONE job, paid from the storage...
- savePattern(recipe: string) -> values: Saves a pattern for `recipe`
- setOutputMode(mode: string): Sets `getOutputMode`
- setPayMode(mode: string): Sets `getPayMode`
- setStock(recipe: string, keep: number) -> values: Gives the Fabricator a standing order
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_fabricator_done

## dust-tank: Dust Tank (void_reclaimer:dust_tank)
- getCapacity() -> number: The most it holds of each kind (`dust.tankCapacity`)
- getDust() -> table: What it holds
- getTotal() -> number: All it holds, every kind together

## strapped-fuel-tank: Strapped Fuel Tank (void_reclaimer:strapped_fuel_tank)
- getFilled() -> number: How full it is, 0 to 1
- getPieces() -> number: How many blocks the tank is made of
- getTank() -> table: What the tank holds

## storage-link-cable: Storage Link Cable (void_reclaimer:storage_link_cable)
- getNetwork() -> table: The run this cable is in

## storage-label: Storage Label (void_reclaimer:storage_label)
- clearFilter() -> boolean: Blanks the label; false, changing nothing, while the slot holds a real...
- getFilter() -> values: What the label shows
- isOverflow() -> boolean: Whether the label is marked as an overflow
- setFilter(item: string) -> boolean: Shows a plain item by its id; false, changing nothing, while the slot...
- setOverflow(overflow: boolean): Marks the label as an overflow, or takes the mark off, as a wrench...

## blueprint-printer: Blueprint Printer (void_reclaimer:blueprint_printer)
- getEnergy() -> number: Forge Energy in the buffer
- getEnergyCapacity() -> number: The size of the buffer
- getEnergyUse() -> number: Forge Energy each block it prints costs
- getLeft() -> number: Cells of the schematic left to fill, in reach or not, as of its last...
- getMissing() -> string or nil: The id of the first item its last pass could not find in the storage...
- getPrinted() -> number: Blocks it has printed
- getRange() -> number: How far from it a cell may be, in blocks
- getStatus() -> string: What it is doing
- isPaused() -> boolean: Whether a computer has paused it (a redstone signal pauses it too,...
- setPaused(paused: boolean): Pauses it, or lets it go on

## holo-projector: Holo Projector (void_reclaimer:holo_projector)
- clear()
- getHeight() -> number
- getLine(n: number) -> string: Line `n` (from 1); `""` past the last one
- getLines() -> list: Every line, as a list of strings
- getMode() -> string: What the projector shows now
- getModel() -> string or nil: The model shown, or nil when it is showing something else
- getModes() -> list: Every mode this projector can show, by the names `getMode` gives (ours...
- getPin() -> values: `x, y, z`
- getScale() -> number
- getSize() -> values: `lines, chars`
- getSource() -> string: The chosen readout kind's id
- getSources() -> list: Every readout kind's id, sorted
- pin(x: number, y: number, z: number) -> values: Pins the readout to the block at this offset from the projector (`x, y,...
- setBillboard(billboard: boolean): Whether the picture turns to face the viewer
- setBody(): Shows each viewer their own body
- setColor(...): The colour of lines that have none of their own
- setContactMap(): Shows a map of what a Vessel Sensor sees
- setGlobe(globe: string) -> values: Shows a globe with its live progress
- setHeight(height: number): Blocks above the projector, 0 to 4 (held to that range)
- setLine(...) -> values: `setLine(n, text[, color])`
- setLines(lines: table): `setLines({ "a", "b" })`
- setMap(): Shows a top-down map of the blocks around the projector, with dust,...
- setMode(mode: string, [subject: string]) -> values: `setMode(mode[, subject])`
- setModel(model: string) -> boolean: Shows a GeckoLib model, turning slowly
- setNetworkMap(): Shows a map of this dimension's relays and what the lit ones reach,...
- setScale(scale: number): Size of the picture, 0.25 to 4 (held to that range)
- setShip(): Shows a miniature of the ship the projector stands on, or else the...
- setSource(source: string) -> values: Shows a readout from now on; see `getSources()`
- unpin(): Back to the nearest block of the kind

## vessel-sensor: Vessel Sensor (void_reclaimer:vessel_sensor)
- getEnergy() -> number: Forge Energy in the sensor's buffer
- getEnergyCapacity() -> number: The size of the sensor's buffer
- getRange() -> number: How far `scan()` reaches, in blocks
- getScanCost() -> number: Forge Energy each `scan()` takes
- listen() -> boolean: Asks for this sensor's events on the calling computer (CC track, item...
- range(dx: number, dy: number, dz: number, [reach: number]) -> table: The rangefinder (the owner's answer of 2026-12-13)
- scan() -> list: The vessels within `getRange()` blocks of the sensor, nearest first
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_vessel_entered, vr_vessel_left, vr_vessel_sensor_unpowered

## sky-sensor: Sky Sensor (void_reclaimer:sky_sensor)
- getCloud() -> table: The dust cloud here
- getDyson() -> table: The Dyson Sphere
- getWeather() -> table: The weather of this block's dimension
- listen() -> boolean: Asks for this sensor's events on the calling computer
- stopListening() -> boolean: Ends `listen` for the calling computer; false if it was not listening
- events: vr_weather_ended, vr_weather_started, vr_weather_warning

## survey-scanner: Survey Scanner (void_reclaimer:survey_scanner)
- getCooldown() -> number: Seconds until this block may `scan()` again
- getLimit() -> number: How many ore blocks `scan()` lists at most
- getRange() -> number: How far `scan()` reaches, in blocks
- scan() -> list: The ore blocks within `getRange()` of this block, nearest first, at...

## matter-extractor: Matter Extractor (void_reclaimer:matter_extractor)
- getDust() -> table: The dust in its store
- getDustCapacity() -> number: The most of each dust kind its store holds (a Dust Tank's,...
- getEnergy() -> number: Forge Energy it holds
- getEnergyCapacity() -> number: The most it holds
- getRate() -> number: The loot rolls a minute it earned at the last pass
- getShare() -> number: The share of its black hole kind's full yield it earned at the last pass
- getSharing() -> number: How many extractors worked the same black hole at the last pass, this...
- getStanding() -> string or nil: Where its vessel stood at the last pass, once a second
- getWaiting() -> number: How many items wait for room in its output
- getWhyNot() -> string or nil: What stopped it at the last pass, as a name (`"not_formed"`,...
- isFormed() -> boolean: Whether its 3 x 3 x 3 casing is formed

## display-api: The display API
- get(name: string) -> values: A handle on the display `name`, or `nil, "no_display"` when this...
- list() -> list: The names of the displays this computer can reach now, as a list
- mirror(...) -> values: `display.mirror(layer, { names })`
- unmirror(...) -> values: `display.unmirror(layer[, { names }])`

## turtle-upgrades: Turtle upgrades
