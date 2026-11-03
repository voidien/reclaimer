## Basin rigs
- `BasinRigGameTests` runs every mixing and compacting recipe on a real Basin in deep space, at the heat it asks for: `mixer`, `mixer_heated` on a Blaze Burner, and `compactor`. Coal doesn't pass for superheat, and a stopped motor or an empty burner fails every recipe on that rig.
- Two things a Ponder scene or a layout has to get right: a Mixer has no shaft and meshes like a cogwheel, so one stands beside it, and a burner's default state is the empty one, with no block entity.
