# The UI: HUD, screens, keys and the first hour

Read before changing `client/hud/`, `client/screen/`, `client/input/`, `ClientConfig`, any text the player reads, a key binding, or the first hour of play. On 2026-11-06 the owner made Claude the owner of the mod's UI and UX: the HUD, screens, onboarding, keys, config and accessibility, in the voice of an AI whose systems come online one by one. The audit is https://claude.ai/artifact/TLEotZ9sZZRyh5oTTBjcXA and the plan https://claude.ai/artifact/Qtxj7RuR6F3T542ad9x7SY; both pages keep the owner's answers in their `answers` collection.

## Decisions (the owner's answers, 2026-11-06)
- **Order of work:** the first hour first (Phase 1), then the HUD framework and comfort (Phase 2), then the body growing (3), the AI's screens (4), piloting (5), tools in the world (6) and the naming pass (7).
- **Hints:** a small kit-styled hint card above the hotbar, in the AI's voice, naming the bound key. It stays until the player does the thing or about 20 seconds pass, and is then kept in the Logs tab (later the Codex). Not the action bar: 76 kinds of message use it and would overwrite a hint. The server (`hint/Hints`) checks about once a second: one card at a time, the first due unseen hint by `order`; a hint whose `until` is already true when it comes up is marked seen and never shown; a hint naming an unknown condition waits, unseen. Seen ids are saved per player, kept on death and when a pack drops a hint. The card (`client/hud/HintCardLayer`) is centred above the hotbar, its bottom 76 px up, clear of the action bar; up to 240 px wide, narrower on a small screen. The server takes it down when the hint is done; otherwise it goes after its `seconds` times the player's Notification Time (Accessibility settings). Each hint seen is listed in the Logs tab as "Hint: <title>", after the milestones' logs.
- **Keys:** a separate Leave Seat key on Backspace, shown while seated, so Shift is always heave-down at the Helm (Phase 5). Only the orbit camera moves off middle mouse, to O, as a toggle. RCS stays on X, and the map-mod keys B, Y, U, M and J stay.
- **Names:** the Ship size class shows as **Frigate** (its id stays `ship`), and ships built from blocks are **vessels**. Display text only; ids, saves and datapacks are untouched.
- **One tab bar:** Inventory, Replicator, Body and Codex on both of the AI's screens, with the recipe categories as chips inside the Replicator.
- **The Codex** grows from the Logs tab, with no new dependency (no Patchouli, Modonomicon or GuideME).
- **Advancements:** our own tab mirrors the milestones; vanilla's tabs stay.
- **JEI:** locked Replicator recipes stay hidden until they unlock.
- **Objectives:** the first one is pinned on the HUD, on by default, with a config switch. It sits at the top left (`client/hud/PinnedObjectiveLayer`, layout in `PinnedObjectiveLayout`): 4 px under the dust meter, never above y 36, and 4 px under the stack at the top centre when the two would meet side by side (a narrow screen). Its title in cyan, the line with the numbers, then a 2 px bar, 150 px wide with longer text cut. Hidden with F1, F3 and while a screen is open; `hud.pinnedObjective` in the client config turns it off.
- **Locked recipes:** every locked row stays visible with its condition, as before ("Show all, as now" on the plan page; the chat briefing said "next milestone only", so this waits on the owner in `PROGRESS.md`).
- **New designs:** a design a milestone unlocks is new until its row has been shown in the Replicator's list, as the vanilla recipe book does: the row and its tab carry a white dot meanwhile (not cyan: the frame's cyan rivets hid it). The server keeps the set (`replicator/NewDesigns`, saved, kept on death, synced): every milestone gained fills it, whatever the way (`Replicator.store` sees them all), and a milestone taken away takes its designs back out. The screen tells the server which new rows it showed (`DesignsSeenPayload`) when the tab changes or the screen closes, so the dots stay while the player is looking. A save from before starts with none.
- **Why not:** an unlocked design that can't be queued says why, in caution amber (the style guide's `#F2A33A`) on up to two lines at the top of the Replicator's detail box, the description taking the lines left. The first that holds: the queue is full; the price is more than the body can hold, with the room needed and what adds it (no gathering pays that); a dust kind short, with how much more; an item short, with how many. The rule is `replicator/WhyNot` (pure). Power is no reason: the Replicate button needs none to queue.
- **Scroll bars:** the Replicator's design list and its log list have a scroll bar in the gap right of the list (`client/screen/ScrollBar`, drawn by `Kit.scrollBar`): the thumb's size shows how much is in view, it can be dragged, and a press on the track brings the thumb's middle there. A list that fits has none. It replaces the "1-5/12" count under the lists. The mouse wheel still scrolls.
- **Respawn cards:** the death screen's "Restore at" cards (`client/screen/DeathScreenCores`) show as many as fit; when some don't, a "+N more" button under them pages on, and on the last page reads "Back to the first". The mouse wheel over the cards moves them one at a time. Cards out of view are hidden, so Tab skips them; Enter or Space chooses the focused card. The window math is `core/RespawnCards` (`shown`, `nextPage`, `scrolled`).
- **Comfort:** a ship-view roll switch (on by default), reduce flashing, and HUD scale with a switch per layer.
- **The HUD grows with the body:** a shared base that grows by module, a layout and frame style per size class from its data file, and a "systems online" moment at each new frame or first sensor.
- **Art:** build on kit 2 now; the brass kit swaps in later at the same sizes.
- **First person:** the body's own claw; until the Drone and Mech pieces exist (`docs/design/body.md`), the Tool claw section model.
- **Lore:** Claude writes the ten placeholder lines.

## Keys in text
Text names a key as the player has it bound, never a fixed one: a rebind or another keyboard layout would make "press R" wrong. `BoundKeysInTextTest` fails any lang line that names a bare key (a letter after "press" or "hold", WASD, Space/Shift, Q/E, Left Alt, arrow keys, middle mouse). "Shift-click" in a screen is the GUI's own modifier and stays; "right-click" and "sneak-use" name actions, as vanilla does.
- **Data texts** (a milestone's `title`, `hint`, `log_title` or `log_text`, a Replicator recipe's `description`) give the key as a keybind component: `{"translate": "log.void_reclaimer.awakening.text", "with": [{"keybind": "key.void_reclaimer.replicator"}]}`. A datapack does the same. The same test fails a built-in text whose lang line has placeholders the data doesn't fill, and a keybind that names no key mapping.
- **Code** passes `Component.keybind(name)`, or the `KeyMapping`'s `getTranslatedKeyMessage()` where the text must be changed (the falling warning shows it in capitals).
- **Ponder** fills its text with `String.format`, so a scene passes the bound keys' names as strings (`MachineScenes.boundKeys`).
- A debug tool's own fixed keys (photo mode) are listed in `docs/debug-commands.md`, not in a key's name.

## Style guide
Built on `docs/art/style.json` (its GUI rules: cyan for active, selected and energy; amber for warnings; red only for empty or broken) and the kit 2 sprites (`client/screen/Kit`, `textures/gui/sprites/kit/`).

| Use | Colour | From |
|---|---|---|
| Panel | `#16181E` | space iron |
| Inset | `#2C3039` | space iron |
| Frame | `#5B6166` | andesite |
| Corners | `#BF8B3A` | brass |
| Accent | `#2FC0E0`, light `#8BE8F7` | AI cyan |
| Text, dim text | `#F4F6F7`, `#959A9C` | andesite |
| Caution ▲ | `#F2A33A` | status |
| Critical ■ | `#C8363B` | status |
| OK ✓ | `#5BD16A` | status |

**Screens**
- Every screen is a kit panel (72 px nine-slice, 24 px border) with 8 px inner margins and its title on a plate at the top left. The AI's screens share the one tab bar.
- The primary action sits at the bottom left and the secondary at the bottom right, as in the Replicator.
- One accent, AI cyan. Dust colours mean dust only, never a state. Purple is retired from the Monolith and Probe: it breaks "cyan is the AI's" and reads as Carbon dust.
- Every icon and bar has a tooltip. Cut text ends in "…" and shows in full on hover.
- Every string is in the lang file with 40% room to grow.
- Every list row is a focusable widget with narration; Tab, Enter and Esc work everywhere.

**HUD**
- **HUD sweep:** `tools/client-test/quick.sh hud NAME [STATE]` shoots the HUD at eight GUI sizes and joins them on one sheet, so a HUD change is checked in one look. A layout depends only on the GUI size (the window over the scale, rounded up), so smaller windows inside the 1280x720 headless screen stand in for big monitors: 960x540 at 2 is 1080p at 4. The game centres its window on the screen when it opens, so a bigger screen would move every shot and click. Not covered: 1920x1080 and 2560x1080 at scale 1. States come from `tools/client-test/hud_setup.txt`.
- Slots, not coordinates: top left (reserves), top centre (one stack: alerts, then sensor, then weather), top right (link and maps), right of the hotbar (one stack), left of the hotbar (attitude), the screen edges (markers), the centre (prograde, docking).
- **HUD slots:** a stacking slot is one GUI layer that asks its parts for pieces (`client/hud/HudPiece`: a height and a drawer) in a fixed order and places each against the one before (`client/hud/HudSlots`), so nothing overlaps however many show, and cuts a line longer than its room with "...". `HudSlotsTest` puts every piece of every slot on screen at once at GUI widths 320, 480 and 960 and fails any overlap or anything off the screen; a slot that moves to `HudSlots` adds its pieces there. Built: right of the hotbar (`RightOfHotbarLayer`, layer `void_reclaimer:right_of_hotbar`), lowest first: the dampener or a flight warning, the speed, the afterburner while warm, the tether, the active tool module, from 5 px right of the hotbar to 2 px from the screen's edge. The top centre (`TopCentreLayer`, layer `void_reclaimer:top_centre`, replacing `weather`), top first: the Dust Sensor's lines, the ore the Ore Prospector follows, the weather; from y 4, or 3 px under the boss bars (noted from `CustomizeGuiOverlayEvent.BossEventProgress` as vanilla draws them), centred, or moved right just enough to clear the dust meter at the top left where its widest line would reach it, and cut to the room left on both sides of its centre. Alerts go at its top when they exist. It notes where it ended and started each frame, and the pinned objective goes under it when they would meet. Known: on the smallest GUI a vanilla boss bar crosses the dust meter; the mod shows no boss bars itself. Over the hotbar: the health bar takes its numbers into vanilla's `Gui.leftHeight` (so vanilla's armour goes over them), and a bar long enough to reach the energy cells (from about 72 max health) puts them over it through `Gui.rightHeight` (`HudSlots.rightHeightOverHealth`). The chat (`ChatClearance`, on `CustomizeGuiOverlayEvent.Chat`) rises a pixel over whatever it reaches at the bottom: the stacks over the hotbar's two halves, the stack right of the hotbar, the pilot's attitude indicator; never lower than vanilla's 40 px. `HudSlotsTest` checks these for bodies of 20 to 2000 health, flying and piloting.
- A state shows in shape and word as well as colour: ✓ ok, ▲ caution, ■ critical. Critical gets a banner, a word and a sound.
- Text has a shadow over space; sprites sit on the pixel grid, never scaled by a fraction.
- F1 hides it and F3 covers it; every layer can be turned off by id; nothing is rebuilt every frame.
- Motion only for meaning (the boot moment, a critical alarm), and both obey reduce flashing.
- Hints name the bound key, never a fixed one.
- Toasts and hints are a kit card (`Kit.card`): what is new, then what to do with the bound key. A toast goes once the player has done it (the milestone toast hides when the Replicator opens) or after its time times Notification Time.

**Sounds:** 9 today, all subtitled. The plan needs a small UI set (tab, confirm, refuse, systems online, critical alarm), each with a subtitle: assets the owner supplies or picks; until then, quiet vanilla sounds.

**Done means:** screenshots at GUI scales 1 to 4 and auto, at 1280x720, 1920x1080 and 2560x1080, with JEI on and off; F6 shows no overlap; the keyboard alone works; a HUD step is also shot in motion. The PR's progress note carries the test checklist.

## The plan
Each step is one small PR. Phase 1, the first hour: 1.1 text names the bound keys (done), 1.2 the milestone toast says what to do (done), 1.3 one-time hints from data (a: the `void_reclaimer:hint` registry and five built-in hints, done; b: the server check, one card at a time, with the `hint` debug commands, done; c: the card and the Logs rows, done), 1.4 objectives in order and one pinned (a: the milestone orders follow the order of play, done; b: the first objective pinned on the HUD, done), 1.5 new-unlock marks (a: the server's set of new designs, done; b: the dots, done), 1.6 the Replicator says why it can't make something, with scroll bars (a: the reason in the detail box, done; b: the scroll bars, done), 1.7 every respawn card reachable (done). Phase 2, HUD framework and comfort: 2.0 a HUD sweep tool (done), 2.1 layout slots with an overlap test (a: right of the hotbar, done; b: over the hotbar and the chat, done; c: the top centre, done), 2.2 HUD and Comfort options, 2.3 a shape per marker kind, 2.4 one set of units and words, 2.5 HUD work done once a tick. Phases 3 to 7 are on the plan page. Out of this plan: build mode (with the Blueprints, `docs/design/plans.md`), the first cloud (the Review Calls card `first-cloud`), and late-game screens in survival (checked by command until the sunlight block exists).
