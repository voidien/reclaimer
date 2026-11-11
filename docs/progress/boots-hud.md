## HUD: BOOTS over the held-down box (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (boots-hud): a small BOOTS mark while Mag Boots hold.

- The held-down box left of the hotbar reads "BOOTS" in the accent colour, in place of the dim "DOWN", while the body's Mag Boots are what holds it (`client/hud/HeldDownLayer`, `HeldDownMark.label`). Nothing new is sent: the hold's boots mark already reaches the client.
- Files: `client/hud/HeldDownLayer.java`, `HeldDownMark.java`, `datagen/ModLangProvider.java` and the generated lang (`hud.void_reclaimer.held_boots`), `HeldDownMarkTest.theLabelNamesTheBootsWhileTheyHold`, `docs/design/ui.md`.
- **Seen in the client** on `scene boots`: a Mech with Mag Boots fitted (`body fit @s void_reclaimer:mag_boots`), thrusters off over the hull deck, reads BOOTS in the accent colour.
- **In-game check:** `/void_reclaimer scene boots`, a Mech in survival, thrusters off (X) on the hull deck: the box reads BOOTS; inside a Gravity Generator's field it reads DOWN.
