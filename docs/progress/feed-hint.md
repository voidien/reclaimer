## A one-time hint that nothing falls into a machine out here (2026-11-23, feed-hint)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1122b-feed-by-hopper-hint`: "Build it: one hint card at the first Create machine".

**Built:** a hint card, "Nothing falls here": "An item I throw at a machine floats beside it. I feed machines through a Hopper or a Funnel, or by a right-click with the item." It comes once, the first time the inventory holds a machine that has to be fed: our Spinner, or Create's Crushing Wheel, Millstone, Basin, Mechanical Press, Mechanical Mixer, Depot, Deployer, Spout or Encased Fan. In the survival run of 2026-11-22 an hour went on throwing shards at Crushing Wheels with no word from the game.

**Extension points:** the machines are the item tag `#void_reclaimer:fed_machines`; the hint condition is `holds_fed_machine`. Both are in `docs/design/extension-points.md`.

**Defaults taken alone (on the Running page, `n1123a-feed-hint-choices`):**
- It comes when the machine reaches the inventory (made or picked up), not when it is placed: the moment before the first throw.
- One card for all the machines, not one each. It does not say which machine takes a right-click (the Basin, the Depot's top, the Spinner and the Heater do; Crushing Wheels need a Hopper).
- Last in the order (80), after the full-hotbar hint.

**Tests:** `HintGameTests.theFirstMachineToFeedBringsItsHint` (a stick brings nothing, a Basin in the inventory brings the card, and it is remembered); `HintTest` counts nine hint files.

Closes (n1122b-feed-by-hopper-hint).

Seen to fail: three faults, three caught (the condition always false: no card; always true: a stick brought it; the Basin taken out of the generated tag: no card).
