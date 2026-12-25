# Intake

Type `void_reclaimer:intake`. Read-only: an Intake scoops by being flown mouth first through a dust cloud or a comet's tail, into a tank beside it. It looks once a second, and these say what it saw then.

- `getStatus()`: `"scooping"`, `"still"` (in a cloud, not flying mouth first), `"no_cloud"` (nor a comet's tail), `"no_tank"`, `"full"` (its tank has no room) or `"covered"` (a block is in front of its mouth)
- `getRate()`: dust a second it puts into its tank
- `getKind()`: the dust kind it scoops, as an id; nil when it scoops none
- `hasTank()`: whether a Dust Tank or a fluid tank is beside it
