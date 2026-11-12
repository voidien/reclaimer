## Tests: a Station Anchor charges a drone at its share (2026-11-12)
The owner's yes to idea i134 (`docs/approved-ideas.md`, "Tests and CI"); struck there.
- `HelperBatteryGameTests.anAnchorChargesADroneAtItsShareOfACores`: one Helper Drone in a dark box gains charge beside a Station Anchor, then beside a Station Core, five seconds each; the Anchor's gain must be its share of the Core's (`station.anchorDroneChargeShare`, 0.5), within 0.1.
- No change to the game.
