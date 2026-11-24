## A Mech through the portal is told the key: "Hold Space to engage your thrusters" (2026-11-23, arrival-engage-line)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1123m-arrival-names-space`: "Build it" (as recommended): "Hold Space to engage your thrusters" as the first words, on the action bar or as a title, with the long line after it in chat.

**Why:** a Mech arrives over Ruined Earth in free fall and has seconds. The arrival line said "a Mech engages them first", named no key, and is three rows of chat (`playtest-earthfall`).

**Built:** `earth/EngageHint`. As a walking body with no Landing Module comes through the portal, it is shown "Hold Space to engage your thrusters" (the jump key as bound) as a vanilla subtitle under an empty title, in the middle of the screen under the crosshair, in the title's default times (about five seconds). The long arrival line still goes to chat, after it. A Drone, which always flies there, is shown nothing, nor is a Mech with a Landing Module, which the module brings down.

**Found on the way, and why it is a title and not the action bar:**
- The HUD has said "FALLING: SPACE FOR THRUSTERS" in red, above the hotbar, for the whole of any Mech's fall since 2026-11-02 (`FlightHudLayer`). The row and the playtest note did not know it.
- At the arrival that red line cannot be read: the long arrival line's rows of chat are drawn over the left half of it, and over the left half of the action bar too. My first build put the new line on the action bar, and a real crossing in the client showed "...ge your thrusters". So the line is a subtitle, which the chat does not reach.
- That first build also repeated the line every two seconds while a Mech fell. With the red HUD line already there for every fall, the repeat was taken out again; nothing repeats.

**Defaults taken alone (on the Running page, `n1123o-engage-title`):**
- A title (subtitle), not the action bar, for the reason above.
- The vanilla title's default times, as "Shield Up" uses: setting other times would change them for every later title.
- The red HUD line stays where it is, half under the chat at the arrival. Moving it is the row's question.

**Tests:** `UtilityModuleGameTests.anArrivingMechIsToldToEngageItsThrusters` (a Drone and a Mech with a Landing Module are sent no title packet; a Mech is sent the subtitle with the jump key as a keybind, then an empty title); `EngageHintTest` (who is told).

Client look: a full Mech in survival, sent through a portal pane in deep space. On the far side "Hold Space to engage your thrusters" stood under the crosshair in white, whole, about 254 GUI px wide, clear of the chat, while the chat's rows covered the left half of the red line and of the action bar.

**Known issues:** the red "FALLING" line is half under the chat at the arrival (row `n1123o-engage-title`). The known-issues line on the Mech's arrival is deleted: its other half, a body that presses nothing still dies and Earthfall is granted by that fall, is the owner's "Keep" on `n1123m-earthfall-alive`.

- Closes: n1123m-arrival-names-space

Seen to fail: seven faults, seven caught (a Drone told; a Landing Module ignored; the check turned round; the title packet left out: "sent 1 title packets"; the key written as a word and not a keybind; and both halves of the pure rule in the unit test).
