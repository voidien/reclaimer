## turtle-tank-spill-tidy: the turtle test takes its spilt dust with it (2026-11-27)

One of the two tests that failed in another batch order (`docs/progress/flare-harm-test.md`), found by reading. Test code only.

- **What leaked.** `CCDustCollectorTurtleGameTests.aTurtleWithTheCloudCollectorScoopsTheCloudIntoTheTankItFaces` fills the
  Dust Tank in front of its turtle to the brim with the cloud's kind and then removes its blocks. A removed Dust Tank lets its
  dust out as a puff (`DustSpills`), which a body gathers 100 times as fast as a cloud's. The test stands in the cloud nearest
  the origin, on the line east from its centre, and `DustGameTests` flies its players east from that same centre: in an order
  where batch `cc_dust_collector_turtle` runs before the default batch, `flyingThroughCloudCollectsItsKind`'s new player came
  out holding 67.5 Ice more than it had gathered. On `main` the turtle's batch runs after the default one, so it never showed.
- **The fix.** The test forgets the puffs where its two tanks stood (`DustSpills.forget`) and fails if one is still there.
- **Seen to hold:** with a batch `weather_flare` added on a scratch branch, to get the failing order back, the whole main suite
  passed (1846 tests), the turtle's batch 148th and the default batch 284th.
- **The other test, `HeldHandoffGameTests.aStandingBodyLetGoIsLiftedClearNotKicked`, is not a leak and is not fixed.** No batch
  runs before it only in the failing order. It passed in that order alone, on an old world and on a fresh one, and failed again
  only with the Aeronautics suite running beside it, as a verify runs them. Diagnostic lines in that run: the
  tick after the pig is let go it has moved sideways exactly as it should and 0.084 up, and stands; no field pulls it, nothing
  holds it. So the deck meets it again and it steps up. Why only then is not found (time-boxed). The test's message now says
  how much of the kick was up and whether the body stands, and the known-issues line has the way to see it again.

Faults caught: 1 of 1 (the two `DustSpills.forget` calls taken out: "the broken tanks' dust was left in the cloud").

Not seen in a client: test code only.

Known issues: the pig test's failure in one order under load is not explained (in `docs/known-issues.md`, reworded).
