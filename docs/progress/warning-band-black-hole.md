## UI: a flying body's black hole row in the warning band (2026-12-11, warning-band-black-hole)

- UI plan, the other HUD clusters: the warning band's second row (`warning-band`'s n1211m-da-band-gforce-first). A flying body's black hole row (`client/hud/BlackHoleHudLine`) moves from the vessel's cluster at the bottom right into the warning band over the body's cluster at the bottom left (`BodyClusterLayer`), its lowest row, under the G-force meter. The Helm's black hole row stays in the vessel's cluster, saying it for the vessel (`PilotHudLayer`, untouched); the body's row still never shows at a Helm.
- The row now carries the style guide's shapes, as the G-force meter beside it does, so it reads without its colour: ▲ in the reach (amber), ■ at or past the body's point of no return and in the inner band (red) (`BlackHoleHudLine.marked`). The rules (the point of no return per body, the band winning over the point) are unchanged.
- With the mark the smallest forms ("HOLE 1.3k b", "WEAR 1.3k b") no longer fit the 62 px at GUI 320, so each state gets a last form without the unit: "HOLE %s" and "WEAR %s" (`hud.void_reclaimer.black_hole.tiny`, `black_hole_band.tiny`). At GUI 480 "PAST NO RETURN: EDGE 999 b" with its mark is 13 px too wide, so the past row reads "■ NO RETURN: EDGE 999 b" there.
- Docs: `docs/design/ui.md` (the warning band bullet, the flying body's black hole row, the plan's "other HUD clusters" step).
- Tests: `BlackHoleHudLineTest.theRowIsMarkedCautionInTheReachAndCriticalPastThePoint` (new) and the forms test with the new last forms; `HudShortFormsTest.theWarningBandsMarkedRowsFitOnTheSmallestGui` (new: the marked tiny forms and the marked G-force short form fit at GUI 320) and the GUI 480 test measured with the mark in the band's room; `HudSlotsTest`: the vessel's cluster loses the row, the band at its tallest is the black hole row and the G-force meter while flying, the meter alone at a Helm, at every size, health and seat with the pinned objective at its lowest (the seeded `theWarningBandStandsOverTheBodysCluster` already covers any band height).
- Seen to fail: `tools/fault.py`, 3 of 3 caught: the marks swapped between states, the tiny form dropped, the tiny lang line given its unit back.
- Client look: see below.
- Known issues: none new.
- Ref: `warning-band-black-hole`, after `warning-band` (954de9043).

## Decisions pending (for the owner)
- n1211o-da-band-order: the band stacks the lasting warnings lowest (the black hole row, and later the tether and LOW POWER), the G-force meter over them, so a G-force spike that comes and goes never shifts a lasting row. Decided alone (layout).
- n1211o-da-bh-marks: the body's black hole row is marked ▲ in the reach and ■ at or past its point of no return and in the inner band, the red states both critical. Decided alone (wording).
- n1211o-da-bh-tiny: on the smallest GUI the marked row drops the unit ("▲ HOLE 1.3k", "■ WEAR 10") rather than wrap onto two rows or lose the mark. Decided alone (wording).
