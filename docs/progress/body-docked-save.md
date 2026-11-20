## Modular body PR 1b: a docked body is saved whole inside its frame (2026-11-19)

Build order step 8, the Modular Body page (rows `n1119k-body-*`, all 16 answered as recommended on 2026-11-19). The plan is in `docs/design/body.md`, "Modular body: docking". This PR adds the saved data only: nothing docks yet. PR 2 docks and undocks on the server.

- `BodyData.docked()` is the body docked in a frame as its core, or none. It may hold one of its own: a Drone in a Mech in a Frigate. `bodies()` lists the body and every body docked inside it, outermost first. `withDocked` sets it.
- **Saved** whole inside the frame's body, under a `docked` list, written only when something is docked. The save format is 2 (`BodyData.FORMAT`). A body saved before reads with nothing docked, as it did. The format asserts in `BodyGameTests` now say 2.
- **Kept as saved:** a docked body that can't be read is kept and written back, in the new `BodyData.Unread.docked` (extensibility rule 9). So is a second readable one, which only a hand edit makes (`ModCodecs.keepingFirst`: the first entry that reads is the value). A single body saved where the list goes (the natural hand edit of one body) is read as one entry, as `ModCodecs.entriesOf` reads such a tag, and written back in a list. `BodyData.savedItems` reads the items out of such a tag as they were saved: each section's and module's item, each waiting item, and those of the bodies docked in it.
- **Passed on** by everything that makes a body from another body:
  - the withers;
  - `BodyRules` (fit, take off, normalize);
  - `withCoresFilled`;
  - `BodySplit`: the body the player stays in keeps it; a join keeps the rest's, or else the half's.

  The 7-argument constructor is gone, so every site had to choose; a new body uses the 6-argument one, with nothing docked. `BodySplit.canJoin` refuses two halves that each hold a docked body, as a frame holds one.
- **The client** is sent the docked bodies with the body attachment's sync, for the Assembly marker of PR 3, but never the entries kept unread. `STREAM_CODEC` is now `StreamCodec.recursive` over the old 6-field composite, which is full.
- **A wreck** (`link/Wrecks.make`) takes every docked body's parts, and the items of one kept as saved, into its loot. Its body, only a look, then keeps nothing docked, or they would be two. PR 2 changes a death: the docked body is thrown out alive first (the escape pod), so a wreck holds a docked body only when a parked shell with one is scrapped or destroyed.
  The wreck's cleared body is synced to the client (`syncData`), which is sent the docked body.
- `debug/ItemCensus` counts the docked bodies' items. An item of a docked body kept as saved that can be read is counted as that item, as the wreck's loot counts it, so a census across a wreck shows no false change.
- `link/DroneBodies.back`: a drone body that goes home (a wake, or its death) hands back every body docked in it. A readable docked body's parts and waiting items go home as items, with its own kept-unread parts as saved. Of a docked body kept as saved, the items that can be read go home as items and the rest as saved. `back` and `Back` are public for their GameTest.
- `body get` counts kept docked bodies on its "Unread parts kept" line, and then prints a line for each docked body: how deep it is docked, its core socket, what it holds and its own unread parts (`UnreadReadout.docked`). `debug issued` counts the issued parts of the docked bodies too (`IssuedParts.countLines`).
- `equals` and `hashCode` include the docked body.

Defaults taken alone, on the Running page:
- `n1119r-dock-second`: a second readable docked body (a hand edit) is kept as saved, not handed back.
- `n1119r-dock-join`: two halves that each hold a docked body don't join.
- `n1119r-dock-wreck`: until PR 2, a wreck takes the docked bodies' parts into its loot.

Tests:
- Unit test `body/BodyDockedTest`, which needs the bootstrap, so it is left out of `fastTest` like `WithersKeepUnreadTest`:
  - a Frigate holding a Mech holding a Drone is saved, format 2, and read back the same;
  - a format 1 body reads with nothing docked;
  - an unreadable docked body is kept and written back the same, and a second docked body is kept;
  - `savedItems` reads them, nested ones too;
  - the client's copy has the docked bodies and not what is kept unread;
  - a docked body saved alone, not in a list, is read, and a docked value that is no body is kept;
  - a readable docked body wearing a gone mod's arm keeps the arm as saved and writes it back; `body get`'s lines for it and for a body docked two deep.
- `WithersKeepUnreadTest.everyMethodThatMakesABodyFromABodyKeepsItsDockedBody`: every public method of `BodyData` that returns a body keeps its docked body, found by reflection. `docked()` is left out of both reflection tests, as it hands out the body inside rather than making one.
- `UnreadReadoutTest`: the docked count.
- GameTest `BodyGameTests.aDockedBodyGoesWhereverItsFrameGoes`, with real parts: a Titan holding a Mech holding a Drone through a save, a core fitted again, a section taken off, a normalize, a split and a join (both ways), and a link's move. Two halves with a docked body each don't join.
- GameTest `LinkWreckGameTests.aWreckHoldsTheBodiesDockedInIt`: a shell holding a Mech holding a Drone, and one more docked body kept as saved with two emeralds. The census counts them all, the readable emeralds as emeralds, and its wreck's loot holds them all; its look holds nothing docked.
- GameTest `LinkWreckGameTests.aDroneBodyHandsBackTheBodiesDockedInIt`: a drone body holding a Mech holding a Drone, and a docked body kept as saved with two emeralds and a gone mod's item, goes home: every docked part and the emeralds as items, the gone mod's item as saved.

Review (the reviewer agent, saved data): nothing blocking, seven findings. Fixed here: a readable docked body was lost when a drone body went home; a docked body saved as one value, not a list, was dropped; the wreck's cleared body was not synced; the census counted readable items of a kept docked body as unread; `body get` and `debug issued` did not look inside docked bodies; three test gaps. Not changed: `BodyData.hashCode` builds maps on each call and the client's body bounds hash the body each frame, now once more per docked body. The reviewer's traps for PR 2 are in `docs/design/body.md`.

Seen to fail (`tools/fault.py`, 13 of 13, then 6 of 6 after the review's fixes):
- the frame writing no docked body: "the Mech is not saved inside the Frigate"; reading none back: "the frame read back is another";
- the docked body's own kept-unread entries dropped on read: "the second is not kept as saved";
- `keepingFirst` reading every entry: "the second is not kept as saved"; reading only a list: "a docked body saved on its own, not in a list (a hand edit), was not read";
- the client sent no docked body: "the client's body is another";
- `withActiveTool` dropping the docked body: `everyMethodThatMakesABodyFromABodyKeepsItsDockedBody` names `BodyData.withActiveTool`;
- the unread line not counting docked bodies: "... 1 docked body ..." expected; `body get`'s docked line saying "in it" at every depth: "body get's line for a Drone docked in the Mech";
- `BodyRules` dropping it: "taking off the neck lost the docked Mech"; a join keeping only the rest's: "a docked body on the half that came back was lost in the join"; `canJoin` not refusing two: "two halves that each hold a docked body may join, and one would be lost";
- a wreck taking only the frame's parts: "the wreck holds 22 items of the 59 carried"; not the kept docked body's: "57 items of the 59 carried";
- the census not walking the docked bodies: "the census counts 2 of the docked bodies' 37 parts and 2 emeralds"; counting a kept docked body's readable items as unread: "the census counts the readable emeralds as {...}";
- a drone body handing back only its own body: "home went 2 items, 2 emeralds, of the docked bodies' 37 parts and 2 emeralds"; a kept docked body's readable items going home as saved: "home went 37 items, 0 emeralds".

Not seen in a client: saved data, read by the unit tests and GameTests. The wreck's sync (`syncData`) and `debug issued`'s docked parts have no test of their own.
