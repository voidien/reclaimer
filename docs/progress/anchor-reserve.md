## Station Anchor A2, part one: the reserve and the hold (2026-11-12)

The owner's go of 2026-11-12 ("Go, all three"), from the answers of 2026-11-05. The Station Anchor now runs on Forge Energy and holds its station still.

- **Reserve:** `StationAnchorBlockEntity` takes FE on any face (the energy capability, `MachineSetup`), up to `station.anchorFeBuffer` (100,000); nothing comes out. Saved with its switch and the station it holds.
- **Hold:** `station/AnchorHold`, a new step of the ship layer after `MassPull` and before the speed limit. An Anchor that is assembled, switched to hold and charged takes its station's speeds away after every physics step and tells the keeper (`ShipKeeper.letRest`). Each stop costs by the motion's energy (`AnchorRules.energy`, `cost`: `station.anchorFePerEnergy`, 10 FE a unit, rounded down, the part dropped carried to the station's next stop, so a steady push is paid for bit by bit). A reserve that can't pay pays what it has, and the station keeps the speed of the energy left (`AnchorRules.left`). Empty, it drifts; charged again, it takes hold on its own.
- **Upkeep:** `station.anchorFeUpkeep` (10 FE a tick) while it holds, times one plus `station.anchorOverDrain` (4) times the share over `station.anchorMaxBlocks`.
- **Switch:** hold or drift, on by default; only CC can turn it until the screen lands (`getHold`, `setHold`; also `getEnergy`, `getEnergyCapacity`, `getEnergyUse`, `isHolding`).
- **Events:** `ShipAnchoredEvent` and `ShipLetGoEvent` (`isEmpty`), told only, posted through `ShipEvents.ask` (now public). A broken Anchor, or a station set down, lets go as the block goes (`StationAnchorBlock.onRemove`).
- **Tests:** `AnchorRulesTest`; `AnchorHoldGameTests.aChargedAnchorHoldsItsStationStill` and `anAnchorGivesWayToAHitItsReserveCannotPay` (X 5_200 and 5_400), fault-checked four ways: no stop, no give-way, no payment, no let-go event; and `aSteadyPushIsPaidForBitByBit` (X 5_600), fault-checked by dropping the carried part. The CC and save tests cover the new functions and fields.
- **Review (the reviewer agent, once):** nine findings, seven fixed here. A broken Anchor's let-go no longer swallows another Anchor's on the same station (the memory is by the Anchor's own id, and ends when that Anchor takes hold again). A stop's cost under one FE is carried, not dropped: a steady push under about 1.8 blocks a second squared on the test deck was held for nothing. A listener that switches or breaks the Anchor as it takes hold is obeyed in that step. The upkeep reads only the cached block count (it built the station's name every tick). A reserve over a buffer made smaller in the config is cut to it. Energy that is no number costs nothing and energy without end is never free. The events' docs say where they really come from.
- **Measured:** a deck of 25 iron blocks and the Anchor has a mass of 101, so a stop from 2 blocks a second costs 2,020 FE; a hit moved the held deck 0.05 blocks before it was stopped.

## Known issues: Station Anchor A2, the hold

- A held station is stopped after the physics step that moved it, so each hit shifts it by one step of the hit's speed, and it is never put back where it was.
- Thrusters firing on a held station burn its reserve, but little: a stop costs by energy, and a steady push arrives in small steps (a push of 1 block a second squared on a 100-mass deck: about 12 FE a second, beside 200 of upkeep), and the price changes with how many physics steps a tick has.
- An Anchor built into any ship holds it, not only a station it assembled itself (a Helm ship with a charged Anchor aboard stands still).
- If Sable unloads the Anchor's own chunk while its ship stays loaded, the hold ends with no let-go event (not seen; Sable's side was not read).
- The reserve, the switch and whether it holds show only through CC until the screen (part three); the goggles say nothing of them yet.
- No restart test: the reserve and switch are covered by the save test only.
- No test of a broken Anchor's let-go, of a station set down, of two Anchors on one station, or of the upkeep over the block limit in the game (the unit test covers the number).

## Decisions pending (for the owner)

- **The Anchor's four numbers are mine:** reserve 100,000 FE, upkeep 10 FE a tick (a full reserve holds for about 8 minutes with nothing coming in), 10 FE for each unit of a hit's energy (a 100-mass deck stopped from 2 blocks a second: 2,020 FE), and over the block limit the upkeep times one plus four times the share over (twice the limit: five times). Default: keep them as placeholders until you have tried it.
- **A held station still shifts a little under a hit** (one physics step of the hit's speed, 0.05 blocks in the test) and is not put back. Default: leave it; putting it back means teleporting the ship each step.
- **Thrusters on a held station drain the reserve** instead of moving it. Default: leave it; the switch is how you fly a station.
- **What a steady push costs a held station.** By energy, as you answered for hits, a steady push is nearly free (see the known issues). The other way is to price by the push itself (mass times the speed taken away), which costs the same however the steps fall and makes a thruster a real drain. Default: by energy, with the small parts carried over.
- **An Anchor on a ship that is no station of its own** (a Helm ship, a docked visitor) holds that ship too. Default: leave it, since the switch lets it go; the other way is to hold only the station the Anchor assembled.
- **Two Anchors on one station each pay the full upkeep.** Default: leave it; the other way is to share one upkeep.

## Ideas for the owner

- An event that lets an addon change what a stop costs (armour, a better Anchor), beside the two told-only events.
- A `debug anchor` readout: the reserve, the last stop's cost, the FE paid in the last second and how far the station has shifted since it took hold.
- (the reviewer) CC events for the Anchor, `vr_anchor_held` and `vr_anchor_let_go` through `listen()`, as the Railgun just got: a script could sound an alarm when the reserve runs dry.
- (the reviewer) A broken Anchor keeps its charge on the item, as it keeps its name; breaking a full one now loses up to 100,000 FE.
