## 2026-12-22: The jump event lists the ships that moved (`jump-event-hulls`)
- The owner's answer to `n1222z-q-jump-event-hulls`, "Add the list of ships that moved": `ShipJumpEvent.Post` has `getHulls()`, every hull that jumped by its Sable id, the vessel with the drive first and then each one joined to it. An addon that follows a joined ship can now tell why it moved. A vessel that jumped alone lists itself.
- Nothing else of the event changed, and its old constructor stays (it lists the vessel alone), so an addon built before this loads and reads the event as before.
- Tests: the six rigs of `JumpChainGameTests.jumpsWhole` (the vessel, then the joined hull, on the test listener) and `JumpGoGameTests.aChargedDeckJumpsToAMarkWithWhatFloatsInsideItAndPaysForIt` (a vessel alone).
- Client look: none needed, nothing a player sees changed.
- Left: `Pre`, `Spooling` and `Stopped` still name the vessel only, as what is joined may change until the jump itself.
