area: Body (`body/`, rendering, G-force, wear)
checked: 2026-12-22
reachable: unchecked

`debug.ItemCensus` does not look inside a Runner pack: the stack its bot carries (`void_reclaimer:runner_trip`) and the real filter items in its two slots (`void_reclaimer:runner_filters`) are counted as part of the pack and not on their own, so a census taken while the bot is out reads its stack as gone and one after it is back reads it as new. Only the readout is wrong. (`runner-item-census`, 2026-12-22)
