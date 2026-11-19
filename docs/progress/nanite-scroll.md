## 2026-11-19: the Nanite Swarm's distance gets a key of its own
**What:** the Known Issue Calls page's row `n1118g-nanite-scroll`, taken as recommended by the briefing of 2026-11-19 (https://claude.ai/artifact/Wr9yGgiGqx4TZduyFwVy5f): Sneak + scroll set the Swarm's build distance, and in flight Shift is the down key, so the body sank while you set it.
- Closes the known issue "Sneak + scroll for the Nanite range also thrusts down".

**Built:**
- A binding, Nanite Range (`key.void_reclaimer.nanite_range`), Left Alt at first, in-game context. Held with the Swarm the active tool, the scroll wheel sets the distance; Sneak no longer does.
- Left Alt is also the body's Free Look and, behind the body, the orbit camera's zoom on the wheel. The Swarm's scroll listener now runs first (high priority) and takes the scroll, so the distance wins. Moving the mouse while Alt is held still swings the view, as Free Look does: a row on the Running page asks the owner whether to keep Left Alt.
- The Nanite Swarm's tooltip says "Hold [key] and scroll: distance." with the key as bound, in place of "Sneak + scroll: distance.".
- Docs: `docs/design/replicator-and-tools.md` (Nanite Swarm), `docs/design/ui.md` "Nanite Range".

**Tests:** `BoundKeysInTextTest` holds the new tooltip to a bound key; the scroll itself is client input.
`KeyDefaultsTest` lists Nanite Range's share of Left Alt with Free Look and the Helm's Free Look, each with its reason.

Seen to fail: `tools/fault.py`, 1 of 1 caught: the tooltip naming Alt in place of the bound key (`BoundKeysInTextTest`: "texts naming a fixed key instead of the bound one: [tooltip.void_reclaimer.nanite_swarm.range ("Hold Alt")]").

Client look (2026-11-19, the stretch's client pass): a Drone with the Swarm fitted as its only tool and an empty hand (hotbar slot 3): Left Alt held and three notches up showed "Nanite build distance: 6" over the hotbar, and the hotbar stayed at slot 3 (the Swarm took the scroll). Free Look's share of Left Alt was not tried. The test world's saved options had the Module Wheel on Left Alt too, an old default (a known issue now, under "UI and HUD").
