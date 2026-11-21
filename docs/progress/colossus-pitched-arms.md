## A walker's arm boxes stay upright when it looks down, tested (2026-11-20, `colossus-pitched-arms`)
The reviewer's other test follow-up on Colossus PR 3a (`colossus-boxes`, finding 5): no test failed if a walker's extra boxes were placed by its whole heading, pitch and all, rather than by its yaw only. Tests only.
- `CrashGameTests.aWalkersArmBoxStaysUprightWhenItLooksDown`: the test pack's strider, looking straight down, flies at a single row of rock at its arm's height beside its trunk's path, and its arm stops it.

Seen to fail (`tools/fault.py`, 2026-11-20): 1 of 1 caught. With the boxes placed by the whole heading (`BodyTurning.place` without the yaw-only turn), the strider's arm swung below the row and it flew through to z 1300.5, past the wall at 1220.
