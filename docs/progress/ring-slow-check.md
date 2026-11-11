## Known issues: a Mech on the ring does not slow it (`ring-slow`, 2026-11-10)
The owner's answer on the page "Next Phase Calls 11-10d" (`ring-slow`: confirm first; keep it if it is the push). Checked in the headless client. No code change.

- **What was done:** `scene boots`, the ring's pig removed, a Mech preset in survival put two blocks from the ring's axis, thrusters switched off. The spin pushed it out and the hold rule took it at the rim ("held by Boots ring, face west, by the ship's spin").
- **Result: it is not the push.** `debug spin` read 1.500 rad/s before the Mech was taken, at the moment it was taken, and for a further 50 seconds with it standing there, read every 4 seconds. The 1.35 of the earlier note did not come back, so nothing here confirms that a body boarding the ring costs it spin.
- **So the earlier 1.35 is unexplained.** It may have come from a Mech flown into the ring with thrusters on (a body pushes vessels), which this check did not do. The pending question "Should a body standing in a spinning ring slow it?" has no case behind it for now: a held body standing on the rim did not slow it.
- **Seen beside it:** the Mech came to rest in the ring's corner, 7.7 to 7.8 blocks from the axis and 37° off the face's up, and crept toward the middle of the face by about 0.01 block a second. `debug held` still reads a speed of 0.038 b/t into the face while it stands (the open note of 2026-11-10 had 0.018).
- **The X key is fine.** The last check blamed X. Checked again on a fresh client: with a Mech in survival, X sets `thrusters_off` in the player's flight settings and X again clears it, although "RCS lock" (at a Helm only) and vanilla's "load toolbar" share the key. Why X did nothing in the earlier session is not known; the likeliest cause is a key sent before the world had settled.

### Decisions pending (for the owner)
- **A corner of the square ring holds a body 37° off the face.** It stands and stays, but it looks odd. Default: left as built (a round ring would not have corners).

### Ideas for the owner
- A debug command `debug thrusters on|off` would let a client check or a script switch a body's thrusters without a key, and would not depend on timing.
