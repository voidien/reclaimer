## 2026-11-17: `vr here` says where the computer stands (`n1116z-ap-vr-here`)
The owner answered the Running page's row `n1116z-ap-vr-here` "Build it" (2026-11-17), changing the earlier "say if you want it". A script or a player had to run `status` on a pocket computer, or write calls to the Helm by hand, to learn where the ship was and what was near.

- **The program:** `here` (`rom/programs/here.lua`, its help page `help/here.txt`) and `vr here`, with `here` in the table of `vr` and in the Tab completion of the autorun file. It reads the Helm beside the computer and the Cortex of a pocket computer a body holds, and says what it finds in one paged text (`docs/CC_PERIPHERALS.md`, under `status`): the vessel (docked to a station, or the Helm on no ship), the place, the nose's compass heading and pitch, the speed, the nearest black hole found and whether it pulls here, and the cloud. The place is the Helm's when both are there. A Cortex no body holds counts as none, as `status` treats it.
- **Tests:** `LuaProgramsTest` (six `here*` tests on CC's Lua VM against stand-ins for the Helm and the Cortex, and the `vr` list, run and completion tests with the new command) and `ShippedProgramsTest` (it is in the ROM with a help page, and it finds the Helm and the Cortex by their real types, calls only what each offers and reads only keys their tables have).
- **No Java changed:** the program calls what the Helm and the Cortex already offer.

### Decisions pending (for the owner)
- **What should `here` say?** The row named "the vessel, the Helm's heading and speed, the cloud and the black hole near, from the Cortex or the Helm" and no wording. The default is the lines above, in that order, one a fact; a line is cheap to add, drop or reword (`here.lua`, and the `LuaProgramsTest` expectations).

### Ideas for the owner
- (n1117b-helm-get-cloud) **A `getCloud()` on the Helm** so `here` can say the cloud beside a Helm, not only on a pocket computer's Cortex: the cloud is sampled at a place (`SkyReadings.cloud(DustField.Sample)`) and the Helm has its place, so it is a few lines and a `Helm` row in `CC_PERIPHERALS.md`. Say if you want it.
