## The Replicator's "Needs" line names every dust that is short (2026-11-24, needs-every-dust)
**Asked by:** nobody: a fix under the stretch's latitude (wording a new player trips on), from the replay of 2026-11-24. Its row on the Running page is `n1124c-needs-every-dust`.

**Why:** with 8 Ice and no Carbon held, the Mech Core Kit (12 Ice, 24 Carbon) said "Needs 4 more Ice." and nothing of the Carbon, which was the bigger want and the farther cloud. The line named the first kind short only, so a player gathers that one and is then told of the next.

**Changed:**
- `replicator/WhyNot`: new `shortOf` (pure) lists every kind the reserve is short of, in the price's order. One kind short reads as before ("Needs 4 more Ice."); two or more read in one line, "Needs more: 4 Ice, 24 Carbon." (lang `replicator.void_reclaimer.why.dusts` and `why.dust_part`).
- The Backup Core's screen says its charge's want through the same rule (`CoreCharging.whyNoCharge`), so with both kinds short it reads "Needs more: 10 Metallic, 10 Silicate.", which fits its 200 pixels (175).
- `docs/design/ui.md` ("Why not") says it.
- `docs/known-issues.md`: the line "Nothing leads to a cloud of the kind one needs" is deleted. `pulse-scarce-kind` (7ad0e4e4e) built the answer and did not delete it; the replay has now used it (below).

**The pulse in play (2026-11-24, world `vrfirst6`, a Drone in survival):** holding 0.8 Carbon, one pulse from inside a Metallic cloud gave "~ faint echo" 43 degrees off the nose, its mark in Carbon's grey-violet (#6E6A80 read from the shot). Flown at: "~ echo" after 780 blocks, "~ strong echo" and the cloud's outline after 1,400, Carbon rising at 1,480. Three pulses, five minutes, one rest. On 2026-11-23 the same want took thirteen minutes and four pulses that each named a Silicate cloud. Each echo was still up four seconds after its pulse.

**Tests:** `WhyNotTest.everyKindThatIsShortIsNamedInOneLineInThePricesOrder` (two kinds short give the list line with a part for each, in the price's order; a paid kind is left out; the want is rounded up); `CoreChargingTest` (a core short of both kinds says the list line, and "Needs more: 10 Metallic, 10 Silicate." fits the panel's 200 pixels).

Seen to fail: 4 of 4 faults caught (`tools/fault.py`): stopping at the first kind short ("two kinds short: one line names both ==> expected: <...why.dusts> but was: <...why.dust>"); the whole price as the want ("expected: <830> but was: <950>"); one kind short said as a list ("expected: <...why.dust> but was: <...why.dusts>"); the longer words "Needs more dust: %s." in the lang file ("expected: <Needs more: 10 Metallic, 10 Silicate.> but was: <Needs more dust: 10 Metall...", `CoreChargingTest.theReasonsFitInsideTheCorePanel`).

**Not seen in a client yet:** the new line in the Replicator's detail box and on the Backup Core's screen. The replay's next sitting shows it (a design short of two dusts); the look is owed before the stretch ends.

**Known issues:** none new.

- Closes: n1123p-pulse-same-kind, n1123r-labels-clear-every-mark
