area: Body (`body/`, rendering, G-force, wear)
status: open
checked: 2026-12-22

A Drone's torso utility module (`mount_utility_1`) and the second tool on its claw (`tool_claw__mount_tool_2`) are not drawn on it: neither look's rig (`body_rigs/drone.json`, `drone_gyroscope_mk2.json`) gives them a place, and the mining probe's rig had none either. The modules work. Found by the check that every module of the Mech has a place (`knight-swap`, `UtilityModuleGameTests.everyModuleOfTheMechHasAPlaceOnBothItsLooks`); the mending is a place for each in the gyroscope's rig, then that test can read the Drone too.
