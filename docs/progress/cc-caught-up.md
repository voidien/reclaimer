## A ship's computers hear of its orbit catch-up (2026-12-03, `cc-caught-up`)
- From row(s): n1129j-catchup-event (the owner's "Yes, after the wake" on the Running page): its computer half. `ShipCaughtUpEvent` (bh5-catchup-event) was the addon half.
- **What changed:** `compat/cc/CCEventBridge` queues `vr_ship_caught_up` at every Helm of a vessel the orbit catch-up moved: where it woke (x, y, z), where it was moved to (x, y, z) and the seconds of its orbit it was moved on by, as `ShipCaughtUpEvent` has them. That event is fired before the move, where an addon may still cancel it, or spare a vessel whose path crossed the edge, so the bridge hears it last and tells in a task after the catch-up's step, only when the step's outcome says the vessel was moved and not taken (`ShipCatchUp.last`). The vessel has just woken and its computers are only starting, so each Helm keeps the event 10 seconds for the first computer to call `listen()`, as it does for a docked vessel (`ListeningComputers.hold`).
- **Docs:** `docs/CC_PERIPHERALS.md` (the event's row), `docs/design/ships-and-stations.md` (the catch-up).
- **Tests** (`BlackHoleCatchUpGameTests`, main suite): `aMovedDecksComputerHearsFromWhereToWhereEvenIfItListensAfter` (new: a deck on a 13 r circle with two Helms, one listened to before the wake and one only after the move: nothing at the wake, then each computer hears it once, from where the deck woke, to where it is, 10 s) and `aDeckAnAddonSparesFromTheEdgeStaysWhereItWoke` (extended: its Helm's computer hears and keeps nothing). The class's run passed, 18 of 18.
- **Seen to fail** (`tools/fault.py`, 4 of 4 caught): the event queued and not kept (the computer that listened after was not told); told whatever the step's outcome (the spared deck's computer was told); from and to swapped ("told from (9764...), it woke at (9672...)"); half the seconds ("told 5.0 s, away 10.0"). The task's own test of a taken vessel (its fate LOST) is caught by no test: a taken vessel is gone by then as well.
- Reviewer: not run (one new computer event; no gameplay rule, saved data or payload).
- Not seen in a client: no player text, nothing drawn.

## The T14's look at the Omen's work in its lane (2026-12-03)
- `share` and `stock` (CC item 11, ef393d776 and 7a8fcfd29), seen on a real computer beside a chest in the test client: each prints what its note says ("share 5": the four kinds, then "Nothing left over."; "stock": "1 store, 2 of 27 slots full." and "In all: 76 items in 2 stacks.").
- The portal's refusal line for a held or holding vessel (portal-kept-rock), shown with `/title` and not by a real refusal: three centred red rows at 427 x 240 GUI pixels, whole. A hint card up at the same time was drawn over parts of the first two rows; that is the Omen's to fix, in the UI redo.
- A flyer's roll through a crossing: not managed; its known issue says how it was tried.
- reheld-crew-look: not tried, as its note says a client cannot be made to show it.

## Decisions pending (for the owner)
- (t1203a-caught-up-told) Built so that only a ship the catch-up moved is told, with where it woke, where it was moved to and the seconds; one that stayed where it woke, or was taken, hears nothing. The row offers to tell a ship that stayed too, or to add its speed; Keep is recommended.

## Ideas for the owner
- (t1203a-found-script-wrap) **Wrap the found scripts' comments to a computer's screen.** All 24 found scripts' comment lines run to between 105 and 182 columns. A computer's editor shows 51 and does not wrap, so a player reading a script, the hint that says how to mend a broken one included, scrolls right on almost every line. Wrapped at 51, they would read as written.
