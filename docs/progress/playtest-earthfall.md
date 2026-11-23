## Earthfall: a portal from the Mech's own dust, a fly-through, and a fall that killed the body (2026-11-23, playtest-earthfall)

**What it was:** the eighth leg of the survival playtest, in the test client on the Omen (world `vrstar1`, `main` at `e816ebb96`), in three sittings between 16:59 and 17:21, about 15 minutes of play. Earthfall has been the HUD's objective since tier 2 and had never been played. **The portal was made and lit from what the Mech carried, and on the fourth crossing a Mech stood on Ruined Earth with full health, two minutes after the portal.** On the way there one Mech flew through the lit portal without crossing, one died of the arrival's fall, and one died of a command of mine. What was given or moved by command is listed under "What stood in".

**Played on real recipes and real machines:**
- **The Replicator makes a portal from one Mech's dust.** Tools tab, Portal Igniter; Blocks tab, Atmospheric Portal Frame, marked "New design", twice. The queue read 3/5 and the dust went from 99 / 75 / 130 / 112 to 7 / 1 / 74 / 68 at once; a third batch said "Needs 33 more Metallic." in orange. Sixteen frames and the igniter were in the output 55 seconds later. Sixteen frames are one 3 x 3 portal with its corners, the smallest the tooltip allows.
- **Lit by one click.** The igniter on a frame block: the ring went pale and a teal sheet filled it; the igniter was used up. No line of chat and no toast came with it.
- **Crossed, slowly.** From a block and a half in front, W tapped for half a second: through, with the arrival line in chat, 300 blocks up over the far side of the planet.
- **Space engages the thrusters.** On the second trip, Space held for three seconds on arrival: the HUD said HOVER and the fall stopped 27 blocks down, at y 273. The Mech hangs there at no cost: its energy rose from 135 to 157 of 250 in half a minute of hovering. The HUD's objective had moved on to "First Green: 0 / 1 sectors restored", with marks for the wreck ("WRECK 208 b") and the way back ("GATE 516 b").

**Findings:**
- **A Mech flown at the portal goes through it, and this is not fixed.** W held for 4 seconds from 8 blocks back: the Mech passed the sheet and coasted 38 blocks beyond it, still in deep space, with nothing said. Only a slow drift crosses (a half-second tap from a block and a half away). The portal waits for a body to be in its pane six ticks in a row (`AtmosphericPortalBlock.TRAVEL_TICKS`), and I took that for the cause: a branch with the wait at 0 and a new GameTest (a player one tick in the pane must travel; its fault was caught) passed its tests. In the client it changed nothing: at 9 to 13 blocks a second the Mech went through again, while the action bar showed the pane's own line, "No Landing Module: the way down is open, but a landing at speed is a crash". So the client finds the body in the pane and the server never sends it, wait or no wait. The branch is not shipped. What is left is a trace on the server while flying at the portal. It is the first thing a player does with a portal, so it is the next fix.
- **Pressing nothing on arrival kills the body in under 13 seconds.** On Earth a Mech moves like a walking player until Space engages its thrusters (`docs/design/earth.md`, "Walk or fly"), so it arrives at y 300 in free fall. On the first trip I was reading my position by command and pressed nothing: "Dev fell from a high place", 233 blocks down. The arrival line says "Thrusters powered, dampener on, and a Mech engages them first", which names no key, and it is three rows of chat to read in about seven seconds of fall. The idea `n1123m-arrival-names-space`.
- **Earthfall was earned by the fall that killed the body.** `milestone why` after the death: "[met] set foot in void_reclaimer:ruined_earth". The milestone, its designs and the next objective all came with a death screen. Whether a fatal landing should count is the owner's; the idea `n1123m-earthfall-alive`.
- **A frame block at speed costs two thirds of a Mech.** My first run was aimed 0.3 blocks low. After 3 seconds of W the Mech hit the bottom of the frame and stopped dead: a red "G-FORCE" line on the HUD, health 20 to 7. It grew back in about 80 seconds. The rule is the owner's (blocks hurt by speed); the frame of a 3 x 3 portal is a narrow target for a body 2.2 tall.
- **The death screen's new line was seen in play.** "Your body's wreck holds 45 stacks; this Drone carries 18" (today's `death-trips`), under "Signal lost. The body is gone; I am not. Restoring from the last backup." The wreck lies on Earth, 464 blocks from the gate, and the respawn is a bare Drone in deep space: getting it back means a second crossing and a descent in a Drone.
- **Lighting the portal says nothing.** A frame that will not light gets a line from the igniter (too small, not closed); one that lights gets none. Not asked for; noted.

**The descent, once Space is held:**
- **Shift sinks, and letting go stops.** Two seconds of Shift is 12 blocks, eight seconds 88: about 11 blocks a second once moving, and the Mech hangs still again when the key is up. From rest a short hold does little: 0.4 seconds sinks 0.4 blocks, a second 2.4.
- **The debris belt was not met.** On a straight line down from y 281 no rock came near and none was seen; the sky is a flat brown haze until the ground shows at about y 100. The belt's rocks may lie off that line; nothing was looked for.
- **Landed.** Short holds for the last 15 blocks, the last ones half a second each: on the ground at y 67 with 20 of 20 health, on Ashen Slag, the HUD's HOVER gone. Energy was 234 of 250. Both of my wrecks stood about 15 blocks off, with their mark on the HUD.

**My errors:**
- **The low aim.** Feet set 0.3 blocks under the opening's floor by `/tp`; the Mech took 13 damage on the frame.
- **Hands off the keys on arrival.** I sent commands to read the position instead of pressing Space, and the body died. A player reading the chat line would lose the same seconds.
- **A second death, by my own command.** At y 99 I turned the view with a `/tp` to film the landing. The teleport dropped the hover and the Mech fell the last 32 blocks. Not the game's fault; the view is turned with the mouse now.
- **A fix that did not fix.** I wrote the wait's change and its test before flying the case in the client. The look came before the ship, so nothing wrong was merged; it cost about ten minutes.

**What stood in:**
- **Placed by command:** the 16 frames, taken from the pockets and set as a ring at the base (a block cannot be placed in open space, the owner's Later `n1121b-place-in-space`).
- **Restored by command:** the Mech body after each of the two deaths (`body preset`), its pockets empty, and its health after the second. The first Mech's wreck, with 45 stacks, is on Earth.
- **Moved by command:** the Mech to the portal's front for each run, and out of Earth when the client was stopped after the second crossing.
- **Clicks** were made with `debug use`.

**Real:** the Replicator's three jobs on the Mech's own dust, the lighting, every flight at the portal on the W key, the four crossings, the fall and the first death, the Space key and the hover, the whole descent on the Shift key, the landing.

**Not played:** the wrecks' salvage, anything on the ground, the 459 blocks to the gate and the way back. The Mech is left standing on Earth.

**Recorded:** clips of the lighting, the hit on the frame, the fly-through, the crossing with the hover, and the last of the descent; three were sent to the owner (the lighting, the fly-through, the crossing and hover). They are not in the repo.

**Known issues:** the fly-through and the arrival fall, both in `docs/known-issues.md`.

## Ideas for the owner
- (n1123m-arrival-names-space) **Name the key in the Mech's arrival line, and put it where it is read in time.** "Hold Space to engage your thrusters" as the first words, on the action bar or as a title, with the long line after it in chat. A Mech arrives in free fall and has about seven seconds; the line now says "a Mech engages them first" in the middle of three rows of chat.
- (n1123m-earthfall-alive) **Should a fatal fall count as Earthfall?** The milestone is "set foot in Ruined Earth", and the body that sets foot at 70 blocks a second dies doing it. Giving it at the first landing the body survives would make the milestone mean an arrival; keeping it as it is means a first death still opens the Earth designs.
