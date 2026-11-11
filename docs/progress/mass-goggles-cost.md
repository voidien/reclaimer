## Artificial Mass: dearer to run, and the goggles say which way it pulls (2026-11-11)
Two of the owner's answers on the running decisions page (`m-cost` "Dearer to run", `m-goggles` "Add which way it pulls").

- **Cost:** `massFeBase` 5 to 10 and `massFePerMass` 40 to 80 FE a tick, so a full block uses 90 (was 45). Config defaults only: an install that already wrote its config keeps the old numbers.
- **Goggles and Jade:** "Gravity here 100%, pulling down" (`ArtificialMassBlockEntity.pullFace`): the nearest of the block's six faces to the pull it feels; no direction under half a percent. The face rides in the update tag beside the strength and is never saved.
- GameTest `fieldsPullAVesselByItsMassBlocksAndNoOther` reads the line on the server and on a client's copy; fault-checked (the tag sending no face).

## Decisions pending (for the owner)
- **How much dearer** (taken alone): twice, 10 + 80 FE a tick. The buffer stays 20,000 FE, so a full block now runs 11 seconds on it.
- **The direction's words** (taken alone): down, up, north, south, west, east, and aboard a vessel they are the vessel's own grid, not the compass, since the reader stands on its deck. The screen still shows the strength only.
