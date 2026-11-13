## Tools: `helm_controls.sh` reads the Helm's trace while the key is held (i120 fix, 2026-11-13)
The script that landed as 6658a719 read `debug helm` straight after each key came up, and its sign check held only where the ship keeps spinning: on a ship whose RCS lock is on, the lock is already braking the spin the other way, so "Wanted turn now" says the opposite (the Omen's run: roll 1.00 with a spin of -76 after Q) and both roll checks failed. The T14's own test world has the lock off (the HUD says "RCS lock OFF"), which hid it, and which also explains the T14's earlier "keeps spinning" finding (the idea in this file's earlier note is corrected in "Ideas for the owner": not a bug).

Now each key is held for 3 s in the background and the trace is read in the middle of it, so what is read is what the key asks for (-1.00 for Q, +1.00 for E), lock on or off. All six lines are `ok` on the T14's lock-off world; the Omen's lock-on world was the one that failed before.

**Seen to fail:** the old script on a lock-on ship (the Omen's run, read from it); the fixed one with Q swapped for W fails its Q line, as the first version did.
