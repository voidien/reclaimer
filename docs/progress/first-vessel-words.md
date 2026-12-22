## 2026-12-22: The Codex says how blocks become a vessel (`first-vessel-words`)
- A new Codex page, "First vessel", under Vessels just before the Helm's, opens at Starship. In six steps: the hull, a Helm, thrusters, a gyroscope, power, and the joining. Before, no text of ours said what makes a vessel of a pile of blocks.
- The joining names the Station Anchor first. Simulated's Physics Assembler takes only glued blocks, and Super Glue needs slime and Honey Glue honey, which nothing in deep space gives; the page says that too. Its Recipes and Ponder buttons are the Station Anchor's.
- It says to switch the Anchor's hold off to fly: a charged Anchor holds its vessel still.
- A Helm that is not on a vessel says the next step in its goggles and Jade lines: "By a Station Anchor, or glue and a Physics Assembler". The Helm's tooltip and its Replicator text say it too.
- Tests: `CodexEntryTest.theFirstVesselPageGivesTheSteps` and `whatTheFirstVesselPageNamesOpensByStarship`; `FirstVesselGameTests` (what an Assembler takes, what glue is made of, what an Anchor takes, that a hull an Anchor joined flies once its hold is off, and the power's way from a panel to the thrusters); `GogglesGameTests.theGogglesReadAHelmAndAClampOffAVessel`. Seen to fail: 9 faults with `tools/fault.py`, all caught (three in the unit tests, six in the GameTests).
- Client look: the page opened in the Codex's Systems list, under Vessels above Helm, and read to its end by scrolling; the Helm's goggles and Jade lines on a Helm set down alone in the arena.
- Known issues: none.
- Left: the page's ready ship, `first-ship-draft`, waits for the owner's look.

## Decisions pending (for the owner)
- (n1222y-da-first-vessel-page) Decided alone: the words of the "First vessel" page, its place before the Helm's page, and the Station Anchor named before the Physics Assembler.
- (n1222y-da-helm-next-step) Decided alone: the Helm's goggles line for a Helm not on a vessel, and "join the hull with a Station Anchor" in its tooltip.
- (n1222y-q-glue-in-space) No glue can be made in deep space, so the Physics Assembler joins nothing there but itself and one block. Default taken: nothing changed, the page says what glue is made of. Recommended: a Fabricator recipe for Super Glue from Carbon and Ice dust and iron.
