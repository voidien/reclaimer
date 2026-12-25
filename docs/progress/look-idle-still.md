## Looks: the look check holds a body's idle still (look-idle-still, 2026-12-25)

- The Drone's gyroscope rings turn all the time in the assembly view, so its picture depended on the moment it was shot: `hatch-sky-light`'s look check read 1,927 pixels changed there with nothing changed, and the same code shot alone 42,314. `tools/client-test/look-regress.sh` now sends `/vrphoto still true` once, before the first look; it did so for the two body scenes only.
- Seen: the 13 looks that draw a body, shot twice (2026-12-25): the assembly view, both inventories and the Body tab came out the same but for the renderer's noise. The assembly view has no wider tolerance now (`look_regress.py`, `ANIMATED`); the scenes keep theirs, as a Mech's sheet still moved by up to 190 pixels.
- Five looks of the baseline moved, only in how far the rings have turned: `assembly`, `body`, `body_inventory`, `vanilla_inventory`, `vanilla_creative:inventory`. They were looked at side by side and taken into the baseline.
- Tools only: nothing in the game changes. Test: `tools/test_look_regress.py`.
- Left: what still moves a Mech's sheet at the arena by up to 190 pixels is not known.
