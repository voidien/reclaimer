## 2026-11-19: oxygen, PR 1: the Spire's third input
**What:** the first half of oxygen (build order step 7). The Oxygen Calls page (https://claude.ai/artifact/UPESsdZeXcHGvdZgzx71pY) was left unanswered, and the briefing of 2026-11-19 said to take every row as recommended; the Running page's row `n1119d-pages-oxygen` lets the owner change that. The plan, two PRs, is in `docs/design/plans.md`, "Oxygen". This one makes oxygen a Spire input; the Greenhouse that makes it comes next. Until then the Electrolyzer is the only source.

**Built:**
- **The Spire's third input:** every pulse burns 8 buckets of oxygen (config `terraform.oxygen`, 8 000 mB) beside its water and slurry.
  - It comes from a third tank, the same size as the others (`terraform.tank`).
  - The tank takes any fluid of `#void_reclaimer:spire/oxygen`, which holds `#c:oxygen`, so the Electrolyzer's Oxygen Gas counts.
  - Pipes fill it through the Spire's fluid handler, now three tanks, and a bucket fills it by hand.
  - A Spire short of oxygen does not start (`Start.NO_OXYGEN`): "The Spire's tank needs more oxygen: an Electrolyzer makes it.", goggles "It needs more oxygen" and "Oxygen: n / 8000 mB".
- **Saving:** the tank is saved as `oxygen`. A Spire saved before it loads with the tank empty.
- **Addons:** `SpirePulseCostEvent` gains `getOxygen`/`setOxygen`. The old six-value constructor stays and takes no oxygen.
- **CC:** `getCost` and `getStock` give `oxygen`.
- **Tags:** new common fluid tags `c:oxygen` (Oxygen Gas) and `c:hydrogen` (Hydrogen Gas, and TFMG's `tfmg:hydrogen` when present).
- The Spire exhibit's supplies add the oxygen buckets, and the exhibit's "idle and empty" check reads the new tank.

**Tests:** the Spire's GameTests now load and check oxygen:
- `SpireCostGameTests.aPulseNeedsEveryPartOfItsCost`: no oxygen, then one millibucket short, piped in as Oxygen Gas;
- `theChargeNeedsRotationAndPaysWhenItEnds`: the oxygen left after a pulse;
- `anAddonCanRefuseOrChangeAPulsesCost`: the event's oxygen; a refused or free pulse keeps it;
- `automationOnlyPutsThingsIn`: oxygen goes to its own tank, and hydrogen is refused;
- `CCPeripheralGameTests`' Spire test: `pulse()` says `no_oxygen`, and `getCost` and `getStock` give it.
- `aPlayerLoadsItByHand`: a bucket of Oxygen Gas empties into the oxygen tank;
- `theStockAndTheChargeSurviveAReload`: the oxygen comes back.

Seen to fail (`tools/fault.py`, 6 of 6 caught):
- the start check for oxygen dropped ("no oxygen"; the computer read `[false, no_rotation]`);
- the pulse not draining oxygen ("oxygen left 8100");
- the fluid handler not filling the oxygen tank ("refused oxygen");
- the tank not saved ("the Spire did not come back whole");
- `#void_reclaimer:spire/oxygen` naming hydrogen instead of `#c:oxygen`, in the generated tag ("refused oxygen");
- `getStock` giving no oxygen ("getStock {oxygen=0, ...}").

Not seen in a client: the goggles and refusal lines are text, checked against the lang file by runData; the tank holds what the GameTests read.
