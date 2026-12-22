## 2026-12-22: The Mech is the knight (body overhaul: `knight-swap`)
- The Mech is drawn as the armoured clockwork knight: salvaged (rust, scrap, primer) below a Core Mk III, clean (andesite, iron, brass, copper) from one on. `body_rigs/mech.json` is the salvaged look and names the clean one in `looks`; the model kit writes both files. Its size, box and stats are as `mech-one` left them.
- **Modules:** every mount has a place on both looks, the torso's utility mount too, which the old Mech never drew (it stands on the pack, behind the neck); its core is the light in its chest.
- **Trim:** the Cogwheel Crown sits on the helm, and the Brass Trim has a new model (`module/brass_trim.js`) that frames the breastplate, with straps over the shoulders. Either cosmetic mount takes either. The Running Lights sit over the visor or on the belt.
- **Sitting:** a new pose key, `seated`: in a Helm, on Create's seat, and for the main body left in an Uplink Seat (which stood on the seat's top before; a body with the pose is drawn down in it now, one without is not). A seated body does not lean.
- The Colossus keeps the old Mech model and its files. The old Brass Trim's shapes for the Drone and the Frigate are gone with its model: a Drone takes no trim, and the Frigate is being taken out.
- Tests: `BodyRigMountsTest`, `BodyRigSpecTest`, `BodyRigBonesTest`, `BodyRigNoseTest`, `KnightRigTest`, `BodyPaintLayersTest` (which core gives which look), `BodyLookTest` (the seat); new `UtilityModuleGameTests.everyModuleOfTheMechHasAPlaceOnBothItsLooks`. `fastTest` green; `UtilityModuleGameTests`, `UplinkSeatGameTests`, `UplinkModuleGameTests` and `LinkGameTests` 114 of 114.
- Seen to fail with `tools/fault.py`, 10 of 10: the clean look from a Core Mk II, a seated body that idles, a body with no seat pose drawn down in the seat, a rig with no `seated`, the Colossus's pod left with no arm, a brass trim that floats, a crown on the chest, a utility module that goes with the pack, one sunk in the back thruster, and a boot's thruster with no place.
- CLIENT_LINE
- Known issues: `drone-modules-not-drawn` (new, older than this): a Drone's utility module and the second tool on its claw are not drawn.
- Left: in first person the hand is still vanilla's bare arm in the player's skin, as it was for the old Mech.

## Decisions pending (for the owner)
- (n1222z-q-knight-brass-trim) **The Brass Trim is a new model, made for the knight.** The old plate hung loose on the new breastplate. Taken: a brass frame round the breastplate with corner plates and shoulder straps; the item's name, recipe and icon are as they were.
- (n1222z-q-knight-lamps) **Running Lights on the head mount sit over the visor**, where the crown goes on top. Taken: a row of three lamps on the brow; the other mount puts them on the belt.
- (n1222z-q-knight-first-person-arm) **In first person the Mech still shows vanilla's bare arm in the player's skin.** Taken: left as it was.
- (n1222z-q-uplink-seat-sits) **The main body sits in the Uplink Seat**, where every body stood on top of it. Taken: only a body whose model can sit does; the others stand as before.
