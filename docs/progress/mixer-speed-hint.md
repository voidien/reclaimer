## The Solar Tracker says what a Mixer needs (2026-11-23, mixer-speed-hint)

The owner's answer on the Running page (row `n1123d-mixer-speed-hint`, "Build it: a line in the Solar Tracker's Ponder scene and tooltip"). In the belt-line playtest a Mechanical Mixer on a Solar Tracker alone stood still (it needs 30 RPM, the tracker gives 16) and only goggles said why.

**Built (text only):** the Solar Tracker's Ponder scene ends with a fifth line, "A Mechanical Mixer wants 30 RPM: a Large Cogwheel on the shaft driving a small Cogwheel doubles the tracker's 16 to 32", and the block's tooltip reads "Turns a shaft by sunlight alone, at 16 RPM in deep space's sun; it needs open sky above it. A Mixer wants 30 RPM: a Large Cogwheel driving a small one doubles it." (rewritten to stay under the tooltips' 170 characters) The scene's structure is unchanged: the line points at the shaft, it draws no cogwheels.

**Tests:** none new: two lang lines and a scene step; `fault.py datagen` on the lang line (see below).

Fault caught, one of one after a green baseline (`fault.py datagen`): the scene's lang line cut to "A Mixer" changed `en_us.json`. `BlockItemTooltipsTest` held the first, longer tooltip to 170 characters (it was 223).

Client look: `quick.sh ponder void_reclaimer:solar_tracker`: the scene's fifth line shows at 26 seconds, pointing at the shaft, after "Four of them, or one Solar Tracker Mk II ..." at 22. The tooltip was not looked at in the game; `BlockItemTooltipsTest` holds its length.

The known-issues line "A Mechanical Mixer needs 30 RPM and a Solar Tracker gives 16" (playtest-belt-line) is deleted.

- Closes: n1123d-mixer-speed-hint
