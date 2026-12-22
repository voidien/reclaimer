area: Remote control and helper drones (`link/`, `helper/`)
status: open
checked: 2026-12-22
reachable: yes

A parked shell with a Range Module, left drained on a Charging Pad, comes out of low power (`energy/BodyCharge.giveParked`) but its owner's shell list is not told, so it passes no signal on until the next level save or link attempt reads it again (`LinkState.KnownShell.relays`). The fix: `Links.note` when low power lifts, and the class comment of `RangeModule`, which says the power is read as the shell is left. (`pad-charges-body`, 2026-12-22)
