---
name: client-test
description: Run and drive Void Reclaimer's headless test client to see a change in the game (tools/client-test/quick.sh, photo mode, xt.py, JEI recipe screenshots). Use for anything a player sees: visuals, HUD, screens, input, models.
---

Find your tool first with `python3 tools/debug_lookup.py <what you want to do>` (it searches `docs/debug-commands.md` and prints the rows to read): the tool you want may already exist. Tests see the server; some faults only show in a client.

## In-game client checks (headless)
**Use `tools/client-test/quick.sh`: start the client once and swap code into it.** Measured: 40 to 50 s from nothing to a settled world, 3 s from a saved edit to seeing it in the running game.
```
tools/client-test/quick.sh start        # Xvfb, client, world vrtest; returns when the world is on screen (pressing Respawn if the world was saved with its player dead); refuses while a heavy job (a verify, GameTests, the CI) holds the lock, which `quick.sh idle` says
tools/client-test/quick.sh safe         # creative, at the arena: when the world's state must not decide the check
tools/client-test/quick.sh window       # your own game in a real window: a method-body edit reaches it with `swap`, no restart
tools/client-test/quick.sh swap         # compile and replace the changed classes in the running game
tools/client-test/quick.sh reload       # copy changed assets and lang in and reload them; GeckoLib models included
tools/client-test/quick.sh shot NAME    # build/client-shots/NAME.png
tools/client-test/quick.sh crop NAME 400x200+880+520   # just the part you check (NAME-crop.png): read that, not the whole shot (~1,200 tokens each read)
tools/client-test/quick.sh cmd "/gamemode survival"
tools/client-test/quick.sh photo NAME   # four views joined into build/client-shots/NAME.png, with the facts
tools/client-test/quick.sh compare A B  # what changed between two shots: pixels, where, and a marked picture
tools/client-test/quick.sh gui          # with a screen open: its buttons, click regions and overlaps as text; F6 outlines them on screen; says "no screen open" (exit 1) when none is
tools/client-test/quick.sh test NAME    # run a GameTest in the live client, to watch it; only when a log is not enough, it is the slow way
tools/client-test/quick.sh gclick 160 12   # GUI coordinates as `quick.sh gui` prints them (window 1280x720; counted by the run directory's GUI scale, 3 when options.txt has none); also ghover, gdrag, key, scroll
tools/client-test/quick.sh stop
```
- **Run it in the branch's own worktree, before the merge** (owner, 2026-11-11): `start` copies the world and `options.txt` from a checkout that has them when the worktree has none, and refuses while another checkout's test client is up (they share display :99 and port 5005).
- `swap` changes what methods do. A new, removed or renamed method or field, or a mixin change, needs `stop` and `start`: it says so. Classes the game has not loaded yet need nothing. Assets and lang need a restart.
- So while tuning, keep helper methods and fields added in the first version, and iterate on method bodies.
- The Gradle properties behind it replace editing `build.gradle`: `-PquickPlay=<world>`, `-PclientSize=<w>x<h>`, `-PhotSwap` (debug port 5005). Do not edit `build.gradle` for a client run any more.

Helpers underneath are in `tools/client-test/` (`client.sh`, `xt.py`). When a value in the client is wrong and no debug line says who sets it, `tools/client-test/probe.sh` reads fields in the running client and prints the main thread's stack as a value changes (`docs/debug-commands.md`, "Scripts"). With a real display, `./gradlew runClient` opens the game with the four performance mods and the playtest checklist (`docs/PLAYTEST.md`) can be played directly.
- **Where the client's time goes, by line:** `tools/client-test/jfr.sh SECONDS [TOP] [THREAD]` records the running test client with JFR and prints our hottest methods, self and total, each with its three most common callers and their lines (`"Render thread"` or `"Server thread"` as THREAD keeps one thread); the `.jfr` stays in `build/client-jfr/` for JDK Mission Control. Read-only; use it after `/vrclient framecost` or `debug tickcost` names the slow path.
1. **Launch:** see above.
2. **First load:** `quick.sh start` copies the `vrtest` world from another checkout; with none anywhere, quick play fails: run `tools/client-test/bootstrap_world.sh` once to create it through the menus (creative, commands on).
3. **Set up the player** with `run "/command"`: `/void_reclaimer dust set @s void_reclaimer:metallic 200`, `/void_reclaimer milestone grant @s void_reclaimer:expansion`, `/void_reclaimer body reset @s`, `/gamemode survival`.
4. **Screen coordinates** (1280 x 720, GUI scale 2 in every test world here, 640 x 360 GUI pixels): read them from the open screen, never from memory: `quick.sh gui` (or F6) prints every button and click region with its place. Screens move as they change: the Replicator's old numbers (panel (160, 61) to (1120, 661), tabs at y 137, rows 66 px apart) date from before its tab strip (Inventory, Replicator, Body, Logs) and its registry categories. Scroll with `xt scroll -N` while hovering the list. `quick.sh scale 4` does nothing in this window (vanilla allows GUI scale 3 at most at 720 high); `quick.sh hud NAME` shows the smallest GUI, 320 x 240.
5. **JEI:** open the inventory (E), hover an item with `xt hover X Y`, then press R for its recipes. Close a Ponder scene with `quick.sh key Escape`, never `key e`: E is Ponder's close key and also the inventory key, so one press closes the scene and opens the inventory (`quick.sh ponder` closes its own scene with Escape).
6. **Screenshots:** `shot file.png`, then view the PNG. **Stopping:** `kill $(clientpid)`. There is no sound in the headless client.
- **Seeing a body:** `/void_reclaimer scene arena`, then `/void_reclaimer body preset @s mech full` (or `drone`, `ship`, `shuttle`, `titan`) and `quick.sh photo NAME`. Wait about 45 s after "joined the game" before typing commands. Zoom screenshots with ImageMagick `convert shot.png -crop WxH+X+Y -filter point -resize 300% out.png`.

- **Some faults only show in a client:** a seat's position, a block entity's animation and anything else drawn from what a client was sent. A GameTest sees the server, where those were right all along. Fly it.
- `/void_reclaimer scene ship`, then `debug sit`, gives a flying ship in two commands. A shot's text file has `Client:` lines for where the client has the player and each ship, to set against the server's.
- **A vessel on Create Propulsion's thrusters** (no scene builds one yet; checked 2026-11-16): with the player at 20000.5 204 20000.5, each under `/execute in void_reclaimer:deep_space run`: `fill 20004 204 20002 20004 204 20006 minecraft:stone`, `setblock 20004 205 20004 void_reclaimer:helm[facing=north]`, `setblock 20004 204 20001 createpropulsion:creative_thruster[facing=north]`, `setblock 20004 204 20007 createpropulsion:ion_thruster[facing=south]{EnergyStored:2000}` (an ion thruster holds 4,000 FE), `sable assemble connected 20004 204 20004`; then `/void_reclaimer debug sit`. The pilot HUD shows `ENERGY 2.0k/4.0k FE` and `THR 2`. **`vrtest` can load with the player dead**, on the death screen: then a block one chunk away says "That position is not loaded" and `debug sit` finds no Helm. Look with a `shot` first, and respawn with `gclick 213 114`.
- `gclick` takes GUI pixels: a real pixel divided by the GUI scale, which it reads from `run/options.txt` (2 in `vrtest` and every worktree's copy, checked 2026-12-02: a 640 x 360 GUI; clicks counted at 3 there missed without a word until 2026-11-27).
- `tp ... facing` aims from the feet. To aim from the eyes: `/execute anchored eyes run tp @s X Y Z facing A B C`.
- `/data merge` on a creative motor changes its number and not its speed. Place it with the NBT: `/setblock ... create:creative_motor[facing=south]{ScrollValue:64}`.
- `/sable remove @e` removes every ship in the level, which is fine in a test world.
- Don't drive a body at a ship you mean to sit in: a body pushes ships now.
- **A moving entity in a sheet** (a helper drone in flight): vanilla's `/tick freeze` stops it where it is, facing the way it flew; `/vrphoto focus X Y Z` on it, `quick.sh photo NAME 3`, then `/tick unfreeze`. A `/tp` beside a flying drone misses it by the time of the shot.
- **`debug still` stops a body settling:** it skips the player's travel, a held or parked body's too, so a Shuttle parked over a deck with it on hangs where it was put. Turn it off for any look at a body landing, parking or walking.
- **Assembling a station:** a heart's sneak-use only shows its preview the first time; `debug use <pos> sneak` twice assembles.
- **Every `/vrphoto` subcommand but `exit` enters photo mode** (`PhotoScript.later`): send `/vrphoto overlay false` and the like before `/vrphoto exit`, not after, or the game is back in photo mode with the HUD hidden, and a `quick.sh key w` moves the photo camera, not the body (two ceiling walks on 2026-11-19 "moved nothing" this way).

## Test client helper commands
`tools/client-test/xt.py` has `chord ctrl+f` (modifiers plus a key; `quick.sh key shift+Down` does the same, and a key name X doesn't know stops with an error rather than sending nothing), `type "text" 0.3` (a gap between keys, for boxes that refilter on every key) and `mdrag DX DY [steps [shot.png]]` (hold the middle mouse button and move; the optional PNG is taken while the button is held) and `move DX DY` (move the pointer). The orbit camera is a toggle on O since UI 5.4: `quick.sh key F5`, `quick.sh key o`, then `xt.py move 60 0` a few times swings it round the body. A run directory from before 5.4 keeps middle mouse in `run/options.txt` (`key_key.void_reclaimer.orbit_camera`).

## Photo mode as a diagnostic
F8 (photo mode), then G: exact facts about whatever the camera looks at, read from the server. Enter saves `run/screenshots/photo_<time>.png` and a `.txt` beside it with the full facts: read the text file instead of guessing from pixels.
`tools/client-test/quick.sh photo NAME [distance]` shoots four views of the body in about 5 s and prints the facts; `/vrphoto focus x y z` first to look at something else. `/vrphoto labels true` names every socket and mount and lists their positions in the text file. `/vrphoto debug true` shows the hit box, which is the fastest way to compare a model with its real size. For a clean background and a scale to read, build the arena first: `/void_reclaimer scene arena`. Other scenes: `launch`, `drones`, `station`. Give the world a few seconds after joining before the first command: commands typed straight away can be lost.

## JEI recipe screenshots
`python3 tools/client-test/jei_shots.py [--out build/jei-shots] [--only item,item]` screenshots JEI's recipe view for every item our machine recipes make and writes `index.html` beside the PNGs. It needs the headless client at **1920x1080 on a 1920x1080 Xvfb** (at 1280 wide JEI shrinks its list): `quick.sh stop`, kill `quick.sh`'s Xvfb (`:99` at 1280x720; `pgrep -af '[X]vfb :99'`), start `Xvfb :99 -screen 0 1920x1080x24` (`xt.py` and the script use `:99`), run `DISPLAY=:99 tools/heavy.sh ./gradlew runClient -PquickPlay=vrtest -PclientSize=1920x1080` (Quick Play joins a world that exists: "New World" fails with "Could not find world with the provided identifier"; `quick.sh start` copies `vrtest` into a worktree), wait for "joined the game", then run the script. Afterwards stop the client and kill that Xvfb, so `quick.sh` starts its own again. Each item is opened by `/vrphoto jei void_reclaimer:<item>` (since 2026-11-15), so each shot is that exact item's recipe: a name search took JEI's first match, which on 2026-11-15 showed the Hull Plating Mk I module for Hull Plate, a Create lightning rod for Pylon Stone and the RCS Jets module for RCS Thruster. An item JEI shows no recipe for gets no shot, and `index.html` says why. A recipe with several pages shows only its first. By hand, `/vrphoto jei <id>` (or `<id> uses`) opens any item's recipes without the mouse.
