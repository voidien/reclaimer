area: Held bodies, gravity and Mag Boots (`space/hold`, gravity fields)

A body held in the world's frame while it rides a moving deck (`held-rides-deck`: a field on world blocks over the deck) is not stood on the deck when its player takes it over (`Links.HeldOn` passes the world's frame by, which does not move): it is taken over at rest in the world while the deck goes on, so it may slide or be left behind. Found by reading the code, not tested and not seen in a client; rare. (`shell-takeover-on-deck`, 2026-12-01) (`shell-takeover-on-deck`, 2026-12-01)
