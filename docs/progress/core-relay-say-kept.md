## 2026-12-22: The Station Core, Station Anchor and Link Relay say how many stacks they keep for a missing mod (`core-relay-say-kept`)
- Their goggles and Jade show a yellow "N kept for a missing mod" line when they keep stacks of a mod that is gone, in the Fabricator's own words, so no new text. Before this the items only seemed gone until the block was broken. What is kept, and how it is saved, is unchanged.
- `KeepsUnread.count` counts what can't be read now (a kept stack that can be read again does not count, as for `keepsAny`). `StationGoggles.State` carries the count for the Core and the Anchor, and the Relay's update tag carries it for the Relay: the client is sent the number, never the stacks.
- Tests: `StationGogglesTest.aHeartSaysHowManyStacksItKeepsForAMissingModOnlyWhenItKeepsSome`; `KeptItemsGameTests.aStationCoreKeepsWhatItCantRead`, `aStationAnchorKeepsWhatItsChestCantRead` and `aRelayKeepsAnIonShieldItCantRead` now check the line and the update tag too. Seven faults, all caught: two in `StationGogglesTest`, five in `KeptItemsGameTests`.
- Not tested: that a Relay whose count changes while it stands sends its client a new update (the count is in the hash its other lines use; only a load or a debug command changes it).
- Not seen in a client: the line is the Fabricator's, in the same colour, in readouts that already add and drop lines.
- Known issues: L134 narrowed. The Relic Locker and the Uplink Seat have no goggle readout, so they still don't say it.

## Decisions pending (for the owner)
- (n1221q-da-core-relay-say-kept) The Station Core, Station Anchor and Link Relay use the Fabricator's line "N kept for a missing mod", in yellow, after their other station lines. Default taken: the same words, no new ones.
