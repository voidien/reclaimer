## Artifact traits do what they say: faults from the T14's review
- Traits landed where they did nothing, so `Artifacts.applies` now checks the part: `reaching` and `sturdy` or `frail` need a section with some reach or health, and `ToolModuleType.takes` says which stats a tool can use (a Repair Arm, Tractor Beam and Nanite Swarm break no blocks, and a Salvage Tool spends no energy).
- `brittle` did nothing on the 36 of 41 sections with no wear resistance, because it scaled a share of nothing. `Wear.add` now reads the multiplier as it runs. A section rolled before this keeps its baked resistance as well as the multiplier, so `enduring` counts twice on the few found since #458.
- `unstable` never fired on the five tools that only mine. A mining tool now fails a break now and then, at no cost, which is what the owner's pick says.
- A leak now stops at the reserve like the idle drain. It used to beat the emergency trickle, so a body in full dark never left Low Power.
- A pack's trait can't take a stat below 0.05, and a tier out of range reads as the nearest one, which also stops the crash in the item's name.
