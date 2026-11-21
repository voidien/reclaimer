## A walker rams with its trunk, tested (2026-11-20, `colossus-trunk-ram`)
A follow-up the reviewer left on Colossus PR 3a (`colossus-boxes`, finding 5): no test failed if a walker's trunk stopped ramming, only its arms (row `n1119m-colossus-ram`, "with trunk and arms"). Tests only.
- `CrashGameTests.aWalkerRamsWithItsTrunk`: glass stands only in front of the test pack's strider's trunk, three columns wide, with none where its arm goes; a crash at 40 blocks a second breaks some of it.
- Still not tested: the yaw-only placing at a pitch (the reviewer's other test follow-up).

Seen to fail (`tools/fault.py`, 2026-11-20): 1 of 1 caught. With the trunk taken out of the crash's reach (`BoxCollision.blocksAhead` without `withTrunk`), the strider broke none of the glass.
