## The Spinner takes graphite and gives thread by hand (2026-11-23, spinner-by-hand)

**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1122b-spinner-by-hand`: "Build it: graphite in by hand, thread out to an empty hand".

**Built:** a click on the Spinner with High-Purity Graphite puts the whole stack in (what fits), and a click with an empty main hand takes the Carbon Thread out, into that hand. Anything else in the hand falls through, so a wrench still turns the block and a block can still be placed against it. It goes through the slots a hopper sees (`machine/HandFed`, handled once in `MachineBlock`), so the rules are the same: graphite only goes in, thread only comes out. Another kinetic machine joins by implementing `HandFed`.

**Defaults taken alone (on the Running page, `n1123a-spinner-hand-choices`):**
- The whole stack goes in at one click, as the Heater takes its fuel.
- Graphite put in cannot be taken back out by hand, as a hopper cannot take it either; breaking the Spinner drops it.
- Only the Spinner is hand-fed. The Cloud Siphon, which only gives items out, is not.

**Tests:** `MachineGameTests.aHandFeedsAndEmptiesTheSpinner` (a stick refused, graphite taken, an empty hand does not take graphite back, a full hand takes no thread, an empty hand takes the thread). Seen to fail with the insert and the take each broken.

Closes (n1122b-spinner-by-hand).
