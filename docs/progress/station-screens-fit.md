## The Station Anchor's and the Gravity Generator's lines fit (2026-11-12)
- Found with `/vrphoto screen` (i072) at GUI 427x240, all three drawn over something:
  - The Station Anchor's reserve line ran over its "Reserve" label when the capacity has nine digits ("98,765,432 / 100,000,000 FE" needs 139 of the 118 pixels the label leaves; the config allows a buffer of 100,000,000, the default is 100,000). It now says "98.8M / 100M FE" when the full numbers do not fit (`StationAnchorScreen.reserveAmount`, `compact`: whole under a million, then millions with a decimal under a hundred and without over), and the full numbers while they do.
  - The Anchor's "Chest: 128 slots, page 5 of 5" ran under the "<" page button, from any chest of more than one page. The paged line is "128 slots, page 5 of 5" (`screen.void_reclaimer.station_anchor.slots_paged`); a chest of one page still says "Chest: 3 slots".
  - The Generator's "Uses 1644 FE a tick" ran under the "Show field" button at four digits of use. Both block screens now say "Uses 1644 FE/t" (`screen.void_reclaimer.gravity_generator.use`, new); the goggles keep "FE a tick".
- Seen in the game: the Anchor at 98.8M of 100M with 128 slots over 5 pages, the box generator at 64 x 64 x 64 and the Artificial Mass block, each at 427x240; every line clear of its neighbours.
- `StationAnchorScreenTest` covers `compact` (under a million whole, one decimal under a hundred, none over, and 99,999,999 reads "100M", not "100.0M"). Fault-checked, 3 of 3 caught. Which form `reserveAmount` picks depends on the font, so it is judged in the picture.

## Known issues
- The Artificial Mass block's "Energy: 15000 / 20000 FE" line has no room for a buffer of eight or nine digits (the config allows 100,000,000) and would run past the frame as the Anchor's did; its picture uses the default buffer, so the screen tool does not show it. The same `compact` would fix it.
