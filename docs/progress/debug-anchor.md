## `debug anchor <pos>`: a Station Anchor's reserve, stops and shift (p1116-debug-batch)
- `/void_reclaimer debug anchor <pos>` (`StationAnchorBlockEntity.debugLines`) reads, in order:
  - what the Anchor is doing (holding, switched to drift, empty and drifting, or not a station), its switch, and whether it has told addons it holds;
  - its reserve against its buffer, the station's upkeep, its share of it, and how many Anchors hold the station;
  - the station's last stop its Anchors paid for (cost, paid, ticks ago), what they paid for stops in the last second, and the part of a unit still owed (`AnchorHold.stopLines`, kept per station while the level is loaded, never saved);
  - how far the station's centre has shifted since it took hold (from where it stood as it loaded, for one held when saved);
  - its chest's filled slots.
- From the Ideas entry "A `debug anchor` readout" (the reserve, the last stop's cost, the FE paid in the last second, how far the station has shifted since it took hold), one of the batch the owner kept on 2026-11-16; the next prune can move that entry out. `<pos>` is the block's own position, in its station's plot, as `debug helm at` takes a Helm's.
- Test: `AnchorHoldGameTests.theDebugAnchorReadsTheReserveTheStopsAndTheShift`: empty, charged, after a hit, a second later, and switched to drift. Seen to fail (`tools/fault.py`, 3 of 3) with the stop not noted, with the last second never moving on, and with the shift read as nothing.
- Not seen in a client: chat lines of a debug command, read whole by the GameTest; in the stretch's batch client look.
