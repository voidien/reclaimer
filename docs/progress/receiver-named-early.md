## A hint card at the first truss names the Quantum Receiver (2026-11-23, receiver-named-early)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1123l-receiver-named-early`: "Build it: a short Journal entry at the first truss names the Receiver" (as recommended).

**Why:** a Quantum Receiver gives 131 SU for each truss launched, at 128 RPM, so it starts to pay with the first truss. No entry came with that truss, and tier 3's log names the Titan and a core. In the playtest the Receiver was made only after the shell closed, because the plan said so, not the game.

**Built:** an eleventh one-time hint, `first_truss`. Title "One truss in orbit"; text "Something down here could already drink from it. A Quantum Receiver would turn that into rotation." It comes once the Dyson Sphere holds its first truss module, to every player in the world (the sphere is the world's), last in the order (100). Like every hint it is then kept in the Codex's Journal, as "Hint: One truss in orbit". A world that already has trusses shows it once, the next time no other card is up.

**Extension points:** the hint condition `void_reclaimer:first_truss`, in `docs/design/extension-points.md`.

**Defaults taken alone (on the Running page, `n1123o-receiver-card`):**
- A hint card kept in the Journal, not a milestone with a log. A log comes only with a milestone, and a new milestone is a new objective on the HUD, a new advancement and a step in the order of progression, which the row did not ask for. The card is read at the moment and is in the Journal afterwards.
- The words are the row's, split over the title and the text, with "Quantum Receiver" for "Receiver" so the name is the item's.

**Tests:** `HintGameTests.theFirstTrussNamesTheReceiver` (forty satellites and no truss bring nothing; one truss brings the card and it is remembered).

**Known issues:** none.

- Closes: n1123l-receiver-named-early

Not seen in a client: the card is drawn by the same layer as the ten before it, from a title and a text of the usual length; the GameTest shows it comes up and is remembered.

Seen to fail: three faults, three caught (the condition reading satellites: "satellites alone brought" it; the generated hint given another condition; the condition asking for two trusses).
