## Client looks: the night's owed looks, in one batch (2026-12-12, look-batch-1211c)

Looks owed by PRs merged without one, seen in the test client on main's builds of 12-11/12:
- `ship-orbit-rock` and `scene-orbit-rock-aboard` (the VESSEL panel by a rock): Client look: `scene orbit rock aboard`, seated at the Helm with an Orbital Computer fitted, the VESSEL panel read "SPEED 13.4 b/s, CIRCLE 13.4 b/s / PASSES 134-134 B OFF THE ROCK, LAP 130 s / ON A CIRCLE: NO BURN NEEDED" (look-1211c, `build/client-shots/look-1211c-rock-hud-10s.png`); after `orbit-one-felt`, "SPEED 10.3 b/s, CIRCLE 10.3 b/s / PASSES 79 TO 79 B OFF THE ROCK, LAP 100 s" (look-1211e).
- `cp-reach-aboard` (the vessel you stand on is in reach): Client look: in the same scene, seated, in survival, the terminal key (K) then the Control tab: "VESSEL: ROCK ORBIT TEST 278 3/256 / Helm, 0 blocks: 100% / Artificial Mass, 1 block: 100% / Creative Generator, 2 blocks: 100%", where it had read "Helm, 1 blocks: out of reach" (look-1211f, `build/client-shots/look-1211f-control-tab.png`; the GUI dump named `ControlScreen`).
- Found on the way: E opens no screen while seated at the Helm; the body screen opens with K, on its Inventory tab, and the Control tab's key is unbound by default (the look clicks the tab where `quick.sh gui` puts it).
- Decisions pending (for the owner): none.
- Ref: `look-batch-1211c`.
