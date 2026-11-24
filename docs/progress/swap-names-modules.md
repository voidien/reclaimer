## A section swap that sends modules back names them (2026-11-24, swap-names-modules)
**Asked by:** the owner, Running page row `n1124c-swap-returns-modules` (answered 2026-11-24: the swap says what came off by name, and the Codex line is made true). Found in the replay of 2026-11-24.

**Why:** in the replay one click on the Mech Torso made the Drone a Mech, and the Drone's four sections came back to the inventory with what they held: the Thruster Mk I, the Dust Sensor and the Nanite Swarm. The body read "Accel 0.000" in open space with no word of why, and the Codex's Body page said "a bigger frame takes my parts with it". The rule is sound (a module rides in a section, and a torso alone has no Back, Head or hand) and nothing is lost; only the words were missing or wrong.

**Changed:**
- `body/BodyRules`: `modulesAmong` (the modules among the items a change returned) and `modulesReturnedKey` (the line for that many, none for zero; `MODULES_NAMED` = 3).
- `body/Bodies.installSection`: after a swap that went through, a grey chat line names them: "Thruster Mk I, Dust Sensor and Nanite Swarm returned: fit them once their sections are in." One: "Dust Sensor returned: fit it once its section is in."; more than three: three names "and 2 more". Lang `message.void_reclaimer.body.module_returned`, `modules_returned_2`, `_3`, `_more`. Chat, not the action bar: three names are wider than the action bar (427 px at GUI scale 3), which does not wrap. Taking a section off by its own button says nothing: there the player asked for it.
- The Codex's Body page ends "A new frame keeps my core; the old sections come off with their modules, to be fitted again." in place of "and a bigger frame takes my parts with it".
- `docs/design/body.md` says it.

**Not changed:** the swap itself (the row's second option, refitting a module by itself, was not ticked).

**Tests:** `BodyRefusalWordsTest.aSwapThatSendsModulesBackNamesThem` (no line for none; a place for each name up to three, then the count of the rest; each line says to fit them; the Codex says the same); `BodyGameTests.mechTorsoSwitchesTheLayout` now also checks that the modules the swap would name are the modules the inventory gains (at least the sensor and a thruster).

**Fault checks (2 of 2 caught):** the three-name line cut to two places in `en_us.json`: `aSwapThatSendsModulesBackNamesThem` failed ("3 modules: ... expected: <3> but was: <2>"); `modulesAmong` cut to its first module: `mechTorsoSwitchesTheLayout` failed ("the swap names 1 modules returned, the inventory gained 2").

**Client look:** owed; it is done on `main` after the merge, with the other replay fixes, and written in the next note.

- Closes: n1124c-swap-returns-modules

**Also seen in the client (owed by `needs-every-dust`, a88e9a138):** 2026-11-24 08:39, world `vrfirst6`, a Mech in survival: the Matter Harvester's detail box (40 / 25 / 10 / 20 against 24.1 / 21.0 held) read "Needs more: 16 Metallic, 4 Silicate." in amber on one line, its description under it; a minute earlier, with 23 held, it read 17. The Backup Core's screen was not looked at.

**Known issues:** none new.
