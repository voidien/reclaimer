## Full CI green after the Titan's second core; two backlog lines were already done (2026-11-13)
- The full CI ran on `main` at d2f2219a (titan-neck-core, i044, which changed saved data, so it was due at once): green in 852 s on the Omen, every step `ok`. `HANDOFF.md`'s "last ran on" line names the run, and its counter is 1: the T14's i115 restart pair (fed4427c) landed after it, which makes the next full CI due at once; the T14 runs that one.
- The T14 found two "Build it" lines already done, and the Omen checked them: i109 (`Ships.inPlots`, `worldCentre` and `inWorld` are the helper; the Relay, the Tether Anchor and the Backup Core each have a test on a station) and i110 (the Relay, Monolith and Pylon re-note every second, the Backup Core relists itself once its owner is online, and the Spire re-notes in `onLoad`). Both lines leave `docs/approved-ideas.md`.

## Ideas for the owner
- (From the T14's Titan review) A debug `body migrate-preview <player>` that says what loading a body of an older format would change (for the Titan: which neck gets a Core Mk I), before a save is opened for real.
- (From the T14's Titan review) The Titan shell's recipe could take a `#void_reclaimer:tier4_cores` tag instead of the Core Mk IV item, so an addon's tier 4 core works too (extensibility rule 3).
- (From the T14's Titan review) Now that the shell takes a Core Mk IV, the "cheap" `shellPrices` fee could drop by about one core's metallic cost, so the shell's total price stays where it was.

## Decisions pending (for the owner)
None.
