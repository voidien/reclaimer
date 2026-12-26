## A test helper that holds movement keys as a real client does (2026-12-26)

Row q-eb6rc, the owner's "Build it". Test code only.

- `gametest/HeldKeys`: `HeldKeys.of(helper, player).press(HeldKeys.FORWARD)`. Each tick it sends, through the server's own packet and payload handlers, what a client with those keys would send in its state: thrust while flying, vanilla's rider input on a seat or in a Bunk, the pilot's keys at a Helm, and no key at a Crew Station. The client it stands for hears of its seat, and of who has the controls (the real `CrewControlsPayload`), two ticks after the server settled it, so a key held through a click arrives late and already down.
- `TestPlayers.onPayload` (package-private) hands it the payloads a player is sent, beside any recording a test makes.
- What the code does, now tested: a key held through the click leaves you in the Bunk, and one pressed anew gets you up and flies on. A key held as you sit down at the Helm flies the ship with no new press. A key held as you sit down at a Crew Station does nothing, and once you are given the controls it flies the ship, again with no new press. No bug was found.
- The other tests that set keys directly are as they were.

Tests: `aKeyHeldThroughTheClickLeavesThemInTheBunk` (main), `aKeyHeldAsThePilotSitsDownFliesTheShip` and `aKeyHeldAsTheCrewSitsDownDoesNothing` (aero, in `CrewStationGameTests`, which has the rig).

Seen to fail (`tools/fault.py`): the Bunk's old fault, keys counted from the click ("a key held through the click got them up"); the pilot's keys dropped; a Crew Station that lets up whoever still thrusts as they sit; and one given the controls still refused.

Left: the helper leaves out the mouse, screens, Shift+key bindings, Shift as the way out of a chair, the roll, pitch and yaw keys, sprinting on foot and the body's own moves. It copies the client controllers' rules by hand, so a change to them has to be made in it too.

Not seen in a client: nothing a player sees changed.
