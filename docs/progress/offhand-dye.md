## A dye in the off hand dyes a ship light (2026-11-19)
A known issue from ship lights taking a dye (i008, 2026-11-12): with the main hand empty and a dye in the off hand, a right-click on a Hull Lamp or Light Strip only read the light. The game tries the main hand first and the off hand only when the main hand's use takes no action, and the empty hand's readout (`useWithoutItem`) always took it.

- `ShipLightBlock.useWithoutItem` passes when the off hand holds a dye that would colour the light (another colour, and the player may build), so the click reaches the off hand and the dye goes on as from the main hand; otherwise the empty hand reads the light as before. One rule says what a dye does for both hands (`takesDye`).
- Test: GameTest `HullGameTests.aDyeInTheOffHandDyesAShipLight` (spot 276_000), which clicks as the game does, main hand then off hand: an empty hand reads the light; a red dye in the off hand colours it and one is used up; a dye of its own colour in the off hand leaves the click to the readout and is kept.
- Docs: `docs/design/ships-and-stations.md` (the lights' "Dyed" part); the off-hand item is taken out of the ship lights line in `docs/known-issues.md`.
- Not seen in a client: the GameTest makes the click in the game's own order (main hand, then the off hand when the first takes no action), through the server's `useItemOn` that a real click reaches.

Seen to fail (`tools/fault.py`, 2 of 2 caught): the off-hand pass taken out (the click does not reach the off hand's dye); a dye of the light's own colour counted as taking (the empty hand's readout is held back and nothing is dyed).
