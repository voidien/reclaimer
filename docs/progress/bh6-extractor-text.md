## Black holes Phase 6: the Matter Extractor's Replicator text says what it makes, that it pauses full and works only while loaded (2026-11-30)
- **What changed:** black holes Phase 6's step 9c, and the Extractor's part of the owner's answer `n1129d-bh5-keep-loaded` ("a lit Relay aboard, as now; say so in the Core's, Anchor's and Extractor's text"). Its Replicator description gains: "What it draws comes out in it, the black hole's materials and its dust, and it pauses while it is full. It works only while its vessel is loaded: far from you a lit Relay aboard keeps it loaded." Stacked on `bh6-extractor-output` (PR 7), whose output and pause the text names.
- **Tests:** the rules it states: the pause is PR 7's `aFullMatterExtractorPausesUntilItsOutputHasRoom`, and a lit Relay keeping a vessel loaded is the Relay's own tests; new here, `MatterExtractorPassGameTests.aMatterExtractorThatDoesNotTickIsNeverRead` at `(465_400, 80, 400)`: an extractor whose block stops ticking, as in a chunk that is not ticking, is still unread 50 ticks on.
- **Fault checks (`tools/fault.py`):** FAULTS_RESULT
- Not seen in a client: the Replicator's description goes in the stretch's client-look batch.

## Decisions pending (for the owner)
- Decided alone, yours to undo (row `n1130c-da-extractor-text`, Running Decisions page): the two sentences added to the Matter Extractor's Replicator description. Why: the owner's keep-loaded answer asked for it, and a player choosing to build one should know it fills up and stops far away.
