area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-19

start() removes the let-go mark before judging the hold afresh: if a second vessel came into the bay since the last tick it answers crowded but has already unmarked the first, which is then held as soon as the other leaves. (`bay-cc-start-crowded-unmarks`, 2026-12-19)
