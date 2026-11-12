## One client reset point, and `/vrclient statics` (i102, part one, 2026-11-12)

- **What:** `client/ClientResets` is the one place client state that belongs to a world is emptied when the player leaves it. A client class registers its state from its static initializer (a name, a count, how to empty it); `ClientResetEvents` empties them all on logout and answers `/vrclient statics`, which lists each by name with how many things it holds.
- **On it now (six):** the test black hole and the station preview (their own logout handlers are gone), and four that were never cleared: the gravity previews a player switched on (kept by dimension and position, so another world's generator at the same spot showed its field), the launch streaks in the sky, the Cloud Scanner's shapes, and the dust meter's last amounts.
- **Tests:** `ClientResetsTest` (everything is emptied, one that throws stops nothing, a name registered twice is kept once). **Seen in the client:** `/vrclient statics` listed the six, with the dust meter holding 4 and the rest 0. **Not yet seen across two worlds:** the headless client has one world.
- **Left of i102:** relic marks, beacons, the Leave Shell confirm, pilot state, holo caches, the boot layer, the death screen's cards. Each needs a look at what it holds and when; one small PR an area. The line in `docs/approved-ideas.md` says so.

## Ideas for the owner

- **A second test world for the headless client** (`quick.sh world NAME`): leaving one world and joining another is the only way to see a cross-world leak, and `/vrclient statics` is made for exactly that check.
