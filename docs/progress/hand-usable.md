## A tool no longer gets in the way of a wreck or a crate
- With a tool module active, an empty-hand right-click always fired the tool, and only blocks were spared. So a Cargo Crate could never be opened, and a wreck couldn't be salvaged, or a shell scrapped, without something in the hand. Seen in a real client: the Nanite Swarm said "No material" with the crosshair on a crate.
- An entity now says it wants a hand with `api.body.HandUsable`. A crate always does, a wreck too, and a shell only with sneak held. Tools still fire at everything else.
