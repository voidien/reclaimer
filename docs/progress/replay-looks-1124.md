## The client looks of 2026-11-24's replay fixes, and the replay's seventh sitting (2026-11-24, replay-looks-1124)
**Docs only.** The looks each of the stretch's notes left owed, done in one sitting on `main` (`868303367`, then `6116ab70e` for the swap line), and what the survival replay in `vrfirst6` found after them.

**Client looks, all as written:**
- `first-truss-milestone`: with the sphere at 51 satellites, `milestone why` reads "Dyson truss modules launched: 0/1" under a met tier 2; at the first truss the toast "Dyson Sphere: One truss in orbit, Press R to read it in the Codex." arrives, with no change of tier. In the replay world (before tier 1) the Journal's objectives list Starship, First Launches and Dense Swarm, and no First Truss.
- `first-block-words`: a stack of stone used at nothing, 300 blocks above the arena: "Nothing to set it against: the Nanite Swarm builds in open space" on the action bar.
- `tool-hand-full-cue`: the mining button held with rock in the hand: "EMPTY HAND NEEDED" in amber on the tool's line. "OUT OF REACH 6.2 b" was also seen in play, from too far.
- `echo-names-dust`: a pulse in the replay world: "~ faint echo, Silicate" in Silicate's colour; Silicate was the kind held least (1.0), so the scarce-kind rule showed too.
- `rock-and-ore-page`: "Rock and ore" stands under Making in the Codex, its text whole in the pane. The Journal's Starship row reads "Reach Expansion, mine a rock for ..." (cut to one line: the idea below).
- `swap-names-modules` with `swap-names-before-commit` (the T14's fix): a Drone with every module, a Mech Torso swapped in from the Body tab: "Dust Sensor, Thruster Mk I, Thruster Mk I and 4 more returned: fit them once their sections are in." in grey in the chat.
- `swarm-box-slow`: a Mech with the Nanite Swarm and Scaffold in the pack, in open space: the white box at 0.0 b/s, none at 12.8 b/s, and back once the dampener had stopped the body. With no block in the pack there is no box at any speed.

**The replay, seventh sitting (`reclaimer-w21/run/p19-notes.md`):** the Fabricator placed on the rock and read (Iron Ingot for 4 Metallic dust; Andesite Alloy wants 2 Iron Nugget and 2 Andesite). Then the Mech, mining where it stood, went under the rock's surface into its shade and could not be moved; it took most of the sitting to get it out and to find out why (the known issue below). On the lit side Jade named a flecked block "Rich Metallic Asteroid Rock", and one was taken whole. Andesite, iron and the press were not reached. The world is saved with the Mech free, twenty blocks off the lit face.

**Known issues:**
- A Mech held by a rock's own field can come to rest where no key moves it: the line in `docs/known-issues.md` under "Held bodies" is rewritten with the repeatable case (it said "once ... not reproduced").

- Closes: none

## Ideas for the owner
- (n1124d-journal-hint-cut) **The Journal gives an objective's hint one line.** The Starship hint ends at "mine a rock for ...". Two lines for the first objective in the list would show it whole; leaving out the part already reached ("Reach Expansion,") is a smaller second step. On the Running page.
- (n1124d-rich-rock-whole) **A whole Rich Metallic Asteroid Rock has no use a player can find.** The Matter Harvester takes it whole, and JEI's uses for it are only its block tags; its worth (five times the dust) comes only when a Drill grinds it. A tooltip line ("Grind it with a drill for five times the dust"), or the Harvester grinding rich rock as it does ore, would say so. On the Running page.
- (n1124d-held-says-so) **Nothing on screen says a body is held by a rock, or that Space lets go.** The HUD shows "GRAV 0.2 g" and a small "DOWN" mark. When a held body has not moved for a few seconds while its keys are pressed, a line such as "Held by the rock: Space lets go" would have ended each of today's four stops in seconds. It does not replace finding the cause. On the Running page.
- (n1124d-edge-mark-in-rock) **The Dust Sensor's "EDGE" mark reads like a way out from inside a rock.** It is the cloud's edge. Small, and only a problem in the dark; noted, not on the page.
