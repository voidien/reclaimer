## The Colossus shell (2026-11-21, `colossus-shell`, Colossus PR 5)
The last PR of the Colossus plan (build order step 9; row `n1119m-colossus-small`, all four small defaults kept on the owner's answer of 2026-11-19).
- `Remote Shell: Colossus` (`colossus_shell`) unfolds into the preset Colossus (`Bodies.preset`, since its chassis declares no basic body): the five heavy pieces, the Mech's limbs, a Core Mk III, Mk I thrusters and storage pods. At the Starship milestone, in the Replicator's Tools, beside the Frigate and the Shuttle shells.
- Prices by `link.shellPrices`: `parts` 445/330/150/225 dust, 480 s: its parts' dust-only prices added up (442/329/150/222), rounded up to 5. `reduced` 335/250/115/170 (360 s), `premium` 560/415/190/285 (600 s), `cheap` 110/85/40/55 (180 s). Dust only, as the Shuttle shell is.
- It rides a probe (`#void_reclaimer:probe_payloads`), as the Mech's and the Frigate's shells do; the Titan's does not.
- Item art: the shared shell placeholder (`item/body_blueprint`).
- **The Frigate and the Shuttle shells cost a few dust less than their parts** since the reprice, which the new test found: Frigate `parts` 950/700 metallic/silicate under 958/706, Shuttle 490/365/200 under 492/367/202. Both rose to their parts: Frigate 960/710/380/585, Shuttle 495/370/205/280. Their `reduced` and `premium` prices are unchanged (a few dust off their quarters).
- Tests: `RemoteShellGameTests.aDustOnlyShellCostsAtLeastItsParts` (every dust-only shell, the Drone's to the Colossus's, against its parts' own recipes), `aColossusShellRidesAProbe`, and the Colossus shell added to `theSeatAndTheShellsCanBeMade` and `theConfigKeepsOneSetOfShellPrices`.
- Not seen in a client: the item's name and icon in the Replicator's Tools (a shell like the others; the placeholder icon is shared).

Seen to fail (`tools/fault.py`, 2026-11-21): 2 of 2 caught. With the Colossus shell's `parts` metallic cut to 400 (under its parts' 442), `aDustOnlyShellCostsAtLeastItsParts` failed naming it; with the shell out of `probe_payloads.json`, `aColossusShellRidesAProbe` failed.

## Decisions pending
- `n1121a-colossus-shell-price`: **Default taken: dust only at its parts' dust-only prices**, as the Shuttle shell. The other choice is the Titan's way: the heavy pieces as items plus a dust fee, so the plates, cells and circuits inside them are made, not paid in dust.
- `n1121a-shell-prices-up`: **Default taken: the Frigate's and the Shuttle's `parts` prices rose by up to 10 dust to their parts**, as the Mech shell's did with its Mk II core (2026-11-11), since a shell scrapped gives its parts back. The other choice is to leave them a few dust under.

## Answered
- `n1120z-walking-arms` (from `colossus-boxes`): **"Only in flight"**, the owner's answer in the briefing of 2026-11-21. Kept as built: other bodies, helper drones and lightning meet a Colossus's arm boxes only while it flies.
- `n1119o-cc-no-yield` / `t1120a-no-yield-held`: **"Build it"**, the owner's answer in the same briefing (after the Running page's "Keep: not built until you say" of 10:59 the same morning). The T14 builds it (CC track).
