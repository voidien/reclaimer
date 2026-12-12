## Client looks: the 12-12c batch (2026-12-12, look-1212c)
The looks this stretch's merges owed, in one test-client session on main (two passes, `~/Projects/reclaimer-audit/solo-1212c/look-1212c.sh` and `look-1212c-b.sh`; shots kept in `~/Projects/reclaimer-audit/solo-1212c/look/`).

- Client look: `crystal-tints`: the four crystal clusters side by side on the arena floor; Silicate tan-orange and Metallic white-grey, as their kinds' HUD meters, beside Ice and Carbon.
- Client look: `vrphoto-markers-top`: `/vrphoto markers top` at 1280 x 720: the four marks pinned to the top edge sit in a row with their labels stacked just under the edge, none clipped; the four in view stack their labels under them with no overlap.
- Client look: `station-reach`: a Station Core set in the world with no Range Module, a chest 2 blocks off it, the player 4 blocks away in survival: the Control tab shows "STATION: TARAZED STATION" with "Tarazed Station, 4 blocks: 100%" and "Chest, 5 blocks: 100%" (before, every row of such a station read "out of reach"). The `station` scene builds its station as a ship, so it does not show this; a look at a world station is built by hand as above.
- `tools/owed_looks.py`: a batch look (an entry whose "Client look" names another entry's slug) is read after the other entries of its date, so it pays what they owe whichever comes first in the file: this note sorted before `station-reach` and left it listed. Tests: `tools/test_owed_looks.py`, a test of a same-date batch look that comes first; fault (the old order) caught.

## Decisions pending (for the owner)
- `n1212c-da-owed-looks-batch-order` (decided alone, a tool): on one date, a batch look counts after the entries it names.

Known issues: none.
