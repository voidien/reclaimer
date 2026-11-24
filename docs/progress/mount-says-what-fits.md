## The Body tab offers a held module its mount, and an empty mount says what a click does (2026-11-23, mount-says-what-fits)
**Asked by:** nobody: found in the replay of the first hours (the stretch of 2026-11-23, order item 2), built alone under the briefing's latitude for UI. On the Running page as `n1123p-mount-says-what-fits`.

**Why:** the first thing a new player makes is the Dust Sensor, and its tooltip says "Install it in a sensor slot." In the Body tab a click on "Sensor dome" showed the dome, a small square marked "Sn" and the line "Swap in another section: No other one in your inventory.", with the sensor in the hotbar. The square had no tooltip (an empty mount set its tooltip's line and then cleared the item the tooltip hangs on). Only a click on the square listed the sensor. Three clicks, two of them guessed.

**Built (client only, `client/screen/BodyPanel`):**
- A section just opened, by a click on its row or Enter, shows chosen its first empty mount the inventory holds a module for (`firstToFill`): the panel reads "Install Sensor module:" with the Dust Sensor under it, and one more click fits it. With every mount full, or nothing held that fits, nothing is chosen and the section's own swaps show, as before. A click on the chosen mount lets it go, as before.
- An empty mount under the mouse has a tooltip: "Sensor mount: empty", then "Click to list the modules that fit", or "The modules that fit are listed below" on the chosen one.

**Tests:** `BodyPanelOfferMountTest` (the first empty mount of a held kind is offered; a full one is passed by; nothing held or nothing empty offers none).

Seen to fail: three faults in `BodyPanel.firstToFill`, three caught by `BodyPanelOfferMountTest`: a full mount offered ("expected: <Optional[Mount[socket=head, kind=SENSOR, index=1]]> but was: <Optional[Mount[socket=head, kind=SENSOR, index=0]]>"), a mount offered whatever is held ("expected: <Optional.empty> but was: <Optional[Mount[socket=head, kind=SENSOR, index=0]]>"), and the last such mount in place of the first ("expected: <...index=0]]> but was: <...index=1]]>").

**Seen in the client** (the branch's worktree, a copy of the replay's world `vrfirst6`, before the merge): with the Dust Sensor taken out of its mount and in the hotbar, a click on "Sensor dome" opened it with the mount lit, "Install Sensor module:" under it and the Dust Sensor to click; the mount's tooltip read "Sensor mount: empty / The modules that fit are listed below". A click on the mount let it go: "Swap in another section: No other one in your inventory." came back and the tooltip read "Sensor mount: empty / Click to list the modules that fit".

**Known issues:** none.

