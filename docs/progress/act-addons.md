## Ships: Advanced Electricity's computers, updated and kept working aboard (act-addons, 2026-12-26)
Step 1 of the computers and servers plan (the owner's go of 2026-12-26, `n1226s-computers-go`): these become the mod's main computers, CC: Tweaked stays optional.
- **What changed:** Create: Advanced Electricity is 1.1.1 and Create: Advanced Computer Technic 1.0.5, in the build, the pack and the versions we ask for. Our code needed no change.
- **Kept as a test:** two computers, a server rack and a WiFi router on a vessel in deep space. They keep their power, data cables, WiFi, start-up program and computer ids standing still, aboard, in flight, and after the vessel is unloaded and loaded again.
- **Known from the trial:** a program starts again from its beginning when a ship is assembled or loaded. WiFi does not reach from a vessel to the ground 20 blocks away, so ship to ship goes through our Relays (step 7).

Tests: `ComputersAboardGameTests` (one, its power a creative source); `tools/test_cf_pack.py`.

Seen to fail (`tools/fault.py`, two faults, both caught): the rack's data cable left out, the program not set to start by itself.

Not seen in a client: no screen or model of ours changed. Everyone who plays together needs a pack with the new versions.
