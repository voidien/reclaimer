## 2026-11-18: the death screen reads a shell's reach from the spawn
A known issue from the death screen's shell card (i047, 2026-11-07, `docs/known-issues.md`): the death screen listed every shell as if it could be woken in, and its rows were read from where the body died. But waking in a shell is a link from the new Drone at the spawn, and `Links.onRespawn` refuses one out of reach from there, so a shell beside the wreck far from the spawn was offered, chosen, and then the player woke in a new Drone with "That shell is out of the network's range from here".

- `link/Links.deathRows` reads each shell's reach from `Links.shellWakePlace`: the deep space spawn the player wakes at with no Backup Core chosen, their own respawn point there if they have one (`SpawnHandler`). The distance shown is still from the death spot, as the card says ("N blocks from here"). `Signal.rowsWakingAt` (new) gives those rows.
- `client/screen/DeathScreenCores`: a shell out of reach is still listed, its name dim and its line "Out of range from the spawn" (`screen.void_reclaimer.respawn.shell.out_of_range`); it can't be clicked or chosen with the keyboard.
- GameTest `MainWreckGameTests.aShellOutOfRangeIsNotWokenInFromTheDeathScreen` now also checks the list: the shell 6 blocks from the wreck and 223,000 from the spawn reads out of range, still measured from the wreck, and one beside the spawn reads ready. Seen to fail.
- `docs/design/replicator-and-tools.md` (the death screen) says so; the known-issues line is gone.

Client look: 2026-11-18 in the test client, a drone shell set down at the spawn and one at (21500, 220, 20000), then `/kill` there in survival: the death screen listed "Remote Shell 3, 29368 blocks from here" (the one at the spawn, measured from the death spot) as a normal card and "Remote Shell 4, Out of range from the spawn" (the one beside the body) dim; `quick.sh gui` showed no overlaps.

**Decisions pending (for the owner):**
- `n1118e-death-reach`: a shell the new body could not reach from the spawn is still listed on the death screen, dim, with "Out of range from the spawn", and can't be chosen (kept), or it is left off the list. I took listing it: the player sees the shell is still there and why it can't be used, as the Shell Picker shows an out-of-range shell.
