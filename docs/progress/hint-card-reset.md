## The hint card is emptied on leaving a world (i102, one more piece, 2026-11-12)

- `client/hud/HintCardLayer` registers "hint card" with `client/ClientResets`: leaving a world drops the card on show, its split lines and the connection it came on. The card never showed in the next world (render checks the connection), but until the next hint it held the old connection, and with it the old level. The card also lets go of the connection when it ends by itself or the server ends it.
- `/vrclient statics` lists "hint card: 0" or "hint card: 1".
- No new test: the class needs the game client; `ClientResetsTest` covers the reset point. Seen in the headless client: "hint card: 0", then "hint card: 1" after `hint show Dev flight`. Not seen: the count going to 0 on leaving a world (the headless client has one world and a restart reads 0 anyway), nor at a card's own end (`hint reset` made the hint due again, so a new card came within the second).
