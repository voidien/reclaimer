## Station Anchor: its warnings are toasts, not chat (2026-11-12)
The owner's answer to `n1112c-anchor-low`: "A toast or HUD warning instead of chat".
- `network/NoticePayload(title, body, warning)`, server to client, and `client/screen/NoticeToast`: a kit card like the milestone toast, the title in the caution amber when it warns, gone after 10 s times Notification Time. Any block can send one; the Anchor is the first.
- `StationAnchorBlockEntity.tellOwner` sends it in place of a chat line: the station's name as the title, then "Anchor reserve at N%: about T s of holding left. Feed it Forge Energy or the station drifts." or "Anchor reserve empty. The station drifts until the Anchor has charge." (lang keys `toast.void_reclaimer.station_anchor.low` and `.empty`; the two `message.` keys are gone). When and how often it warns is unchanged.
- Test: `AnchorScreenGameTests.theAnchorsScreenShowsItsReserveAndItsOwnerIsWarned` now records the notices; the sequence it asks for is the same (low; low, empty; no more from a trickle; low again).
- Fault check (the notice not sent): caught, with "under the low share the owner heard []".
- Seen in the client, in the showcase world: with the Anchor's reserve set to 24,000 and then 5 FE, two cards came up at the top right, "Showcase station_anchor" in amber over "Anchor reserve at 23%: about 119 s of holding left. Feed it Forge Energy or the station drifts.", and the empty one under it.

## Known issues: the notice toast (2026-11-12)
- A notice sent while Photo Mode's screen is open waits and shows when it closes.
- The time left is in seconds only ("about 119 s"); the Anchor's screen says minutes.
- The owner hears nothing when offline, as before, and no sound plays.

## Ideas for the owner
- Other blocks that could send the same notice: a Relay or a Gravity Generator that goes dark, a Helper Drone out of charge, a full Railgun Catcher. Each is one line on the server now.
- A short sound with a warning notice, so it is noticed while flying.
