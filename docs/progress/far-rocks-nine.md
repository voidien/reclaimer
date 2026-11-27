## far-rocks-nine: docs only: nine far rock vessels, not six, and one look below the floor (2026-11-26)

A check in a copy of `vrfirst6` after `far-rocks-cause` (row `n1126i-far-rocks-pile-up`):

- `debug shipcost` from y 20,203 lists nine small rock vessels: a second `rock_fragment` (21 blocks) at 1742 30955 -3736 with parts of 10, 7 and 5 blocks within 10 blocks of it, which fits "a part cut off a piece keeps its speed". Sable physics there: 0.58 ms a tick mean.
- A 4-block vessel jumped to y -2600 (`debug shipjump`) was not among the loaded vessels from 10 blocks off; Sable's stored list still gave its old place. Removed or only not loaded: not determined.

The known-issues line is corrected. No game code changed; the rule still waits on the owner.
