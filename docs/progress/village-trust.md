## A debug command sets a Monolith's trust (i092, 2026-11-12)

- `/void_reclaimer debug village trust <0..100>`: the Data Monolith of the sector you're in has then stood as many days as reach that trust with the sectors healed now (`MonolithBlockEntity.debugStandFor`, `Trust.daysFor`), so the showcase can show a full eight-house village; `debug village hurry` then makes each house due. It only moves the saved "raised at" time back: no new saved field, and trust stays worked out as before.
- It can't go under what the healed sectors already give, and fails with a line when the Monolith isn't raised or trust per day is 0 in the config.
- Tests: `TrustTest.theDaysForATrustAreTheFewestThatReachIt`, `noDaysReachATrustWhenADayGivesNothing`; `MonolithGameTests.theVillageReadoutRaisesAndHurries` now asks for 40 more trust and checks it (seen to fail with the time not moved).
- Listed in `docs/debug-commands.md`. Not typed in a client: the command line itself was only compiled; its method is what the GameTest calls.

## Ideas for the owner
- The showcase's village exhibit (`debug/showcase/earth/VillageExhibit`) could call this to show all eight houses; not changed, as the exhibit's look is yours.
