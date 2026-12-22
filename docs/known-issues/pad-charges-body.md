area: Remote control and helper drones (`link/`, `helper/`)
status: open
checked: 2026-12-22
reachable: yes

A body big enough to stand on two Charging Pads keeps the one that charged it first for as long as it gives anything (`energy/BodyCharge.Now.open`): when that pad is empty but for a trickle (20 FE a second is 2 energy), the full pad beside it gives nothing. A slow charge, nothing lost. The fix: another block may take over when the last charge was cut short by power. (`pad-charges-body`, 2026-12-22)
