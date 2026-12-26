## 2026-12-25: the Powered Press works (`powered-press`)
The first PR of the owner's Powered Press (rows `n1225w-press-go`, `n1225w-press-look`, `n1225w-press-name`, `n1225w-press-power`, `n1225w-press-dust` and `n1225w-press-price`, answered today). It works in full, and is in creative mode only: its price, `n1225w-press-price`, comes with the recipe's PR.
- **Powered Press** (`powered_press`, `machine/press`): four things pressed in one stroke of 40 ticks by Create's own pressing recipes, an assembly line's press step among them. 120 FE a tick while it works, 1 Metallic dust for 4 things (config section `press`: `poweredPress`, `energyPerTick`, `ticks`, `itemsPerDust`). How it works: `docs/design/machines-and-materials.md`.
- Hoppers, funnels and pipes go through its item, energy and fluid capabilities (a belt or a Mechanical Arm needs a funnel on the press: an arm has no point for a plain inventory), and a Helper Drone told by hand fetches from it; a redstone signal stops it; goggles and Jade say what it does or waits for.
- Peripheral `powered_press`: `getStatus`, `getProgress`, `getEnergy`, `getEnergyCapacity`, `getDust`, `getDustCapacity`, `isEnabled`, `setEnabled` (`docs/CC_PERIPHERALS.md`).
- Aboard a vessel and on a contraption it keeps what it holds (`HoldsItems`, `DropsWhole`). The Lifter carries it and Create's wrench picks it up.
- Its model is the grey, open one the owner picked, made in the model kit (`tools/art/models/specs/block/powered_press.js`), the ram up and still.
- Not in this PR: the moving ram, light, sound, things shown on the pads; the recipe and its milestone; the Ponder scene.
- Tests: `PressRulesTest`, `PoweredPressGameTests`, `CCPeripheralGameTests.thePoweredPressIsAPeripheral`, `RemovalPathsGameTests.aPoweredPressKeepsEveryItemOnceThroughEveryRemoval`, a row in `StationGameTests.HOLDERS`.
- Seen to fail: 20 of 20 faults caught (`tools/fault.py`): 5 in the sums, 13 in the block, its block entity, its registration and its peripheral, 2 in the Aeronautics suite (a slot not dropped, the slots not cleared as Sable lifts it).
- Its first landing stopped at `EveryItemHasARecipeOrAReasonTest`, which `fastTest` leaves out: the press is on its list with the reason until the recipe PR takes it off.
- Not tested in a run: a real Create funnel (vanilla hoppers are).
- Known issue, as on the Greenhouse: a second Dust Bucket that does not fit is poured out beside the press (`docs/known-issues/press-bucket-poured-out.md`).
- Not seen in a client: the block, its goggles lines and its item. Only the model kit's own still was looked at.

## Decisions pending (for the owner)
- (n1225x-press-broken) **Where does the dust in a broken Powered Press go?** It stays with its item, and the power is lost (taken) / it spills, as a broken Dust Tank's does / it is lost too.
- (n1225x-press-hand) **Is this order right for an empty hand on a Powered Press?** It takes what is made, then gives Metallic dust from the body when the press has none or nothing lies on it, then takes what lies on the pads (taken) / it never gives dust; a Dust Bucket or a pipe does.
- (n1225x-press-shares-dust) **May a Fabricator beside a Powered Press draw on its dust?** No, it is the press's own (taken) / yes, as from a Dust Tank.
- (n1225x-press-start) **When does a stroke start?** As soon as one pad has something, and what is put on during the stroke is pressed too (taken) / only when all four are full, or after a short wait.
- (n1225x-press-tank) **Is a tank of 16 dust (64 things) and power for 40 strokes enough?** Yes (taken) / a bigger tank, which goes longer without a pipe.
