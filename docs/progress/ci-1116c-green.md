## Full CI green on 31d60227c, and a review of three merges no reviewer had read
- `tools/ci-local.sh` on 31d60227c ran green in 1157 s on the Omen, from a clean checkout with real saves. It was the run the owner asked for after i150, done at the start of the 2026-11-16 evening stretch, and the T14 was told. This PR records it in `HANDOFF.md`'s Full CI line and in `docs/testing.md`. It also sets "Code merges since" to the game-code merges on `main` after 31d60227c, counted with `tools/ci_due.py`'s rules.
- One review workflow read three merges: the antenna's hop key (f5753da9d), the Helm's dead man's switch (33b946fda) and the T14's replicate-shift-dust (ae23f2fc3).
  - **The hop key:** no defects. Its one question, a body's uplink hopping, is already the Running Decisions page's row `n1116s-hop-body-uplink`.
  - **The dead man's switch:** two plausible findings, neither seen in play, both now rows on the Running Decisions page:
    - `n1116r-deadman-merged-part`: a part merged into a multiblock keeps the Helm's stamp, so the switch could zero its new controller every tick.
    - `n1116r-deadman-lingering`: `setDigitalInput(0)` on a removed ship's lingering plot. A `Ships.lingering` guard in `PropulsionThrusters` would fix it.
  - **replicate-shift-dust:** one confirmed gap. The one-price Shift check in `ComponentGameTests.aHeldShiftPaysTheDustAloneAndKeepsTheComponents` runs with an empty inventory, so it cannot fail. It was sent to the T14 with the fix.
- **A stale test world fails eight GameTests (the T14, 2026-11-16).** The T14's `reclaimer-main` held a `run/world` from 2026-11-01 with old saved chunks. Eight chunk, biome and wreck GameTests failed on a change that touched no worldgen. Moving the world aside (`run/world.stale-2026-11-16`) made them pass. If a long-lived checkout fails that same block of tests, try this first.
- The stretch's five debug commands close two "Ideas for the owner" entries, which the next prune can move out:
  - "Count issued parts (2026-11-07, from the T14's review)" is built as `debug issued [player]`.
  - "`body fit` into a named mount (2026-11-11)" is built as `body fit <player> <module> <socket> <index>`.
- Three entries are only partly closed, so they stay:
  - `debug held` now says "parked" and gives the yaw, but the overlay still draws a parked body's flying boxes, not the boxes it is swept by (`BigBoxes.stand`).
  - `debug helm` for scripts reads a Helm by position and names its computer, command, axes and dead man's switch. Still missing: the matched vessel and its picking or keeping range, the last end told, and `debug helm command <name>`.
  - `/vr fabricator dump`: `fabricator info` shows the orders and jobs, but not the saved and unread patterns or the update tag's size in bytes.

## Ideas for the owner
- **Test the hop picker's refusals (2026-11-16, from the review of f5753da9d):** the refusal paths of `HopPicker.show` and `OpenUplinkPayload` are untested, including `NOT_A_SHELL` and `OUT_OF_RANGE`. A GameTest for each would keep the hop key honest.
- **The hop picker's rows could say "from the seat" (2026-11-16, same review):** it would make clear where each distance is measured from.
- **The hop picker could close when its link ends (2026-11-16, same review):** pressing U away from a station could give its own message, "Hop needs a seat at a station", instead of the general one.
- **`debug propulsion` could show each stamp's age and whether it has lapsed (2026-11-16, from the review of 33b946fda):** it could also scan for stamped thrusters that are on no Helm's list. Both dead-man findings would then show in one command.
- **A `ship/` CLAUDE.md of the Propulsion behaviours we rely on (2026-11-16, same review):** a part forwards setters to its controller, a part ticks, and the mode resets on load. It would be written from our own docs and tests only.
- **Check Propulsion's other thruster classes (2026-11-16, same review):** the vector, liquid vector, creative vector and solid fuel thrusters may override `sable$physicsTick` or `tick()` without calling super, which the dead man's switch relies on. Check only where a mixin of ours names them, within the licence limits.
- **Release the dead-man tests' forced chunks (2026-11-16, same review):** the dead-man GameTests leave 9 chunks forced at x 129,000.
- **A failing test for the multiblock dead-man mixin (2026-11-16, same review):** no test fails when that mixin is broken, which `n1116r-deadman-merged-part` would need first.
