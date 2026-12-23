#!/usr/bin/env bash
# Fast in-game checks: start the headless client once, then push code changes into the running game instead of restarting it.
#
#   tools/client-test/quick.sh start [--gpu] [world]   start Xvfb and the client (--gpu: on the graphics card, as VR_GPU=1) (default world vrtest), return when the world has loaded; refuses while a heavy job runs; VR_NO_SODIUM=1 starts it without Sodium (an A/B), VR_GPU=1 on the GPU through VirtualGL (the virtualgl package); VR_HOLDACK=N arms /vrclient holdack N at every login (before a rejoin's carry)
#   tools/client-test/quick.sh idle            exit status 0 when no heavy job (tools/heavy.sh) holds the machine's lock, 1 when one does: what `start` and `window` ask first
#   tools/client-test/quick.sh window [world]  your own game in a real window, in this terminal; `swap` works on it from anywhere
#   tools/client-test/quick.sh swap            compile, then replace the changed classes in the running game
#   tools/client-test/quick.sh shot NAME       screenshot to build/client-shots/NAME.png
#   tools/client-test/quick.sh cmd "/command"  run a command or say something, with any screen open, and print what came back in chat
#   tools/client-test/quick.sh leftovers [RADIUS] [list]   say which parked bodies and wrecks of earlier looks stand near the player (48 blocks), then remove
#                                              them for good (`list`: only say); only in the test world vrtest, refused in any other world and on a server
#   tools/client-test/quick.sh framecost [N] [OUT]  /vrclient framecost N (300), wait for its table, print the whole frame, the drawing, ours and the
#                                              costliest paths, and copy the table to OUT if given
#   tools/client-test/quick.sh tickcost [N] [OUT]   /void_reclaimer debug tickcost N (100), wait for its report, print the whole tick, the costliest
#                                              handlers and the rest, and copy the report to OUT if given
#   tools/client-test/quick.sh photo NAME [d]  four views (see PhotoScript) joined into build/client-shots/NAME.png, facts printed; leaves photo mode
#   tools/client-test/quick.sh ponder ITEM[#N] [s] [n]  play an item's Ponder scene (the Nth with #N), a shot every s seconds (3), n of them (12), on one sheet
#   tools/client-test/quick.sh compare A B     how two shots differ: changed pixels, where, and a picture marking them (build/client-shots/compare.png)
#   tools/client-test/quick.sh crop NAME WxH+X+Y [OUT]  a part of a shot, to read at a fraction of the whole one's cost (build/client-shots/OUT.png, NAME-crop by default)
#   tools/client-test/quick.sh gui             with a screen open: print its buttons, click regions and overlaps (F6 outlines them on screen); says "no screen open" and exits 1 when none is
#   tools/client-test/quick.sh test NAME       run a GameTest in the live client and print its result, to watch it: the method name, any case
#   tools/client-test/quick.sh gclick X Y      left click at GUI coordinates (the window is 1280x720; the GUI scale is run/options.txt's, 3 when it has none)
#   tools/client-test/quick.sh gsclick X Y     the same with shift held
#   tools/client-test/quick.sh ghover X Y      move the mouse to GUI coordinates
#   tools/client-test/quick.sh gdrag X Y DX DY left drag at GUI coordinates
#   tools/client-test/quick.sh key KEYSYM [S]  press a key, held for S seconds if given
#   tools/client-test/quick.sh mine SECONDS    hold the left mouse button, to break a block
#   tools/client-test/quick.sh use [SECONDS]   click the right mouse button, or hold it for SECONDS, to use a tool
#   tools/client-test/quick.sh scroll N        scroll the wheel, up when positive
#   tools/client-test/quick.sh look YAW PITCH  turn the view by real mouse motion, in degrees: the way to check Helm and body steering
#   tools/client-test/quick.sh scale N         the GUI scale in the running game, 0 for auto, until it closes (gclick goes on counting by run/options.txt's scale)
#   tools/client-test/quick.sh reload          copy changed assets and lang into the running game, no restart
#   tools/client-test/quick.sh pseudo on|off|status  every line of ours 40% longer (language vr_long, tools/client-test/pseudo_locale.py): stop the game, run `pseudo on`, `start`; `off` puts English back
#   tools/client-test/quick.sh hud NAME [STATE] the HUD at eight GUI sizes on one sheet, build/client-shots/hud-NAME.png; STATE from hud_setup.txt (NAME first: a state as NAME is refused)
#   tools/client-test/quick.sh wait WHAT [T]   return as soon as WHAT happens, exit 1 after T seconds (30; 150 for world): `chat TEXT` (a new chat line
#                                              holding TEXT), `screen [NAME]` (a screen open, its title holding NAME), `still [S]` (the picture unchanged
#                                              for S seconds, 1), `world` (the world on screen, as `start` waits for), `file PATH` (the file there);
#                                              `chat --since-cmd TEXT` also counts a line that came after the last `cmd` sent, before the wait
#                                              began, and `chat --since OFFSET TEXT` one after that byte of the log
#   tools/client-test/quick.sh ccput FILE [NAME] [ID]  put a program on a CC computer in the test world, to run by typing NAME (FILE's name without
#                                              .lua by default): long code typed key by key is slow. With a computer's shell prompt open it finds the
#                                              computer by typing a marker `mkdir`; or give its ID. VR_WORLD names a world other than vrtest
#   tools/client-test/quick.sh ccrun NAME [ARGS...]  with a computer's shell prompt open, run NAME ARGS there and print what it showed; exit 1 when it
#                                              fails or has not ended in VR_CC_WAIT seconds (30). VR_CC_ID names the computer instead of a marker mkdir
#   tools/client-test/quick.sh stop            close the game
#   tools/client-test/quick.sh crash           kill the game at once (kill -9), nothing saved: `start` on the same world loads what reached the disk
#
# `swap` can change what a method does. Adding, removing or renaming a method or field, or changing a mixin, needs
# `stop` and `start`: it says so. Classes the game has not loaded yet need nothing, they load from build/classes.
# Assets and lang need `reload`, which is F3+T after processResources. Data files need `/reload` in chat.
set -u
cd "$(dirname "$0")/../.."
ROOT=$PWD
LOG=build/client-test.log
STAMP=build/client-test.stamp
SHOTS=build/client-shots
# The log's size when `cmd` last sent (quick-wait-since): `wait chat --since-cmd` counts from it. `start` empties the log and removes it.
CMD_MARK=build/client-test.cmd-mark
# The running game's process id and the world (or server) `start` opened it in: what `leftovers` goes by.
WORLD_MARK=build/client-test.world
OWN_DISPLAY=${DISPLAY:-:0}
export DISPLAY=:99
XT="python3 -I $ROOT/tools/client-test/xt.py"

# Leaves a command for the game (client/debug/CommandFile): nothing is typed, so no letter is lost, and any screen can be open.
send() {
    mkdir -p run/debug
    printf '%s\n' "$1" >> run/debug/commands.txt
    for _ in $(seq 1 50); do [ -e run/debug/commands.txt ] || return 0; sleep 0.1; done
    # Taken back: a command left lying is run by the next client the moment it joins (a photo-mode sheet once spoilt a whole play run).
    rm -f run/debug/commands.txt
    echo "the game took no command: is it running, and in a world?" >&2
    return 1
}
# ask COMMAND: sends it and prints what it said, if anything: `data get`, a debug readout or an error comes back as the answer.
ask() {
    local mark
    mark=$(stat -c %s "$LOG")
    echo "$mark" > "$CMD_MARK"
    send "$1" || return 1
    case "$1" in "/void_reclaimer scene "*) await_scene "$mark" ;; esac
    sleep 0.6
    tail -c +"$((mark + 1))" "$LOG" | grep -a '\[CHAT\]' | sed 's/.*\[CHAT\] //' || true
}
# `scene` moves the player first and builds once the chunks round the scene are loaded, a few seconds from far away (idea t1122d-scene-arrive-first):
# wait, for at most ten seconds, for the chat line that says it is built (or built anyway) after the log size $1.
await_scene() {
    for _ in $(seq 1 100); do
        tail -c +"$(($1 + 1))" "$LOG" | grep -aq 'Built test scene\|building it anyway' && return 0
        sleep 0.1
    done
    return 0
}
# The GUI scale gclick and its kin multiply by: the run directory's own (a world played at scale 2 has a 640 x 360 GUI, and clicks counted
# at 3 land a third too far out and say nothing), 3 when the file has none or says auto (0), which is 3 in this window.
SCALE=$(sed -n 's/^guiScale:\([1-9]\)$/\1/p' run/options.txt 2>/dev/null | head -n 1)
SCALE=${SCALE:-3}
PORT=5005

# Only this checkout's game: another worktree may be running its own at the same time.
# Not a second player's client on display :98 (tools/client-test/mp.sh), which runs from the same checkout.
# On one line, as tools/client-test/jfr.sh keeps a copy (tools/test_jfr_top.py compares them).
pid() { local p; for p in $(ps -eo pid,args | grep "java -Dfml.modFolders" | grep -F "$ROOT/build/" | grep -E "clientRunVmArgs" | grep -v grep | awk '{print $1}'); do tr '\0' '\n' < "/proc/$p/environ" 2>/dev/null | grep -qx "DISPLAY=:98" || echo "$p"; done; }

# Any checkout's test client: they share the display :99 and the debug port, so only one runs at a time.
other() { ps -eo pid,args | grep "java -Dfml.modFolders" | grep -E "clientRunVmArgs" | grep -v grep | grep -vF "$ROOT/build/" | sed -E 's/^ *([0-9]+) .*@(.*)\/build\/moddev\/clientRunVmArgs.*/\1 in \2/' | head -1; }

# Whether no heavy job holds the machine's lock (tools/heavy.sh). A client started beside a verify, a GameTest run or the full CI ran the machine
# out of memory (docs/machine.md), so `start` and `window` refuse while one runs. A start inside tools/heavy.sh (VR_HEAVY_HELD) holds the lock
# itself and goes ahead; VR_CLIENT_ANYWAY=1 goes ahead beside a job (the owner's call). VR_HEAVY_LOCK moves the lock, for the tool's own test.
# A job in heavy.sh's second slot (the lock's name with ".2") counts too (heavy-two-slots).
idle() {
    local lock=${VR_HEAVY_LOCK:-/tmp/void-reclaimer-heavy.lock}
    if [ -n "${VR_HEAVY_HELD:-}" ] || [ -n "${VR_CLIENT_ANYWAY:-}" ]; then return 0; fi
    { flock -n "$lock" true && { [ ! -e "$lock.2" ] || flock -n "$lock.2" true; }; } 2>/dev/null || {
        echo "a heavy job (tools/heavy.sh: a verify, GameTests, the full CI or a build) is running: start the client when it ends, or set VR_CLIENT_ANYWAY=1 to start it beside the job" >&2
        return 1
    }
}

# A worktree that never ran the client has no test world and no options (GUI scale 3, which gclick counts on): take them from a
# checkout that has, so a branch's visuals can be checked in its own worktree before it merges.
# A checkout with the world and no options gets the options alone: without them the game stops at the first-launch screen and never joins
# (client-options-seed, 2026-12-21: a look script had copied the world itself, and its run ended after 150 s).
seed() {
    local world=$1 from
    while IFS= read -r from; do
        [ ! -e run/options.txt ] || break
        if [ "$from" != "$ROOT" ] && [ -f "$from/run/options.txt" ]; then
            mkdir -p run
            cp "$from/run/options.txt" run/options.txt && echo "copied options.txt from $from"
        fi
    done < <(git worktree list --porcelain | sed -n 's/^worktree //p')
    [ -d "run/saves/$world" ] && return 0
    while IFS= read -r from; do
        if [ "$from" != "$ROOT" ] && [ -d "$from/run/saves/$world" ]; then
            mkdir -p run/saves
            cp -r "$from/run/saves/$world" run/saves/ && rm -f "run/saves/$world/session.lock"
            echo "copied the world $world from $from"
            return 0
        fi
    done < <(git worktree list --porcelain | sed -n 's/^worktree //p')
    echo "no checkout has the world $world: a first run needs tools/client-test/bootstrap_world.sh" >&2
    return 1
}

# Hashes of the compiled classes: a recompile that changes nothing must not count as a change.
hashes() { find build/classes/java/main -name '*.class' -exec md5sum {} + | LC_ALL=C sort; }

# The white "Loading terrain..." line, as a share of the strip of screen it sits in. The screen is built for a 1280x720 window.
loading_text() { import -window root -crop 260x28+510+207 +repage png:- 2>/dev/null | convert - -threshold 96% -format '%[fx:mean*1000]' info: 2>/dev/null; }

# The game's window at the screen's corner, where every shot and crop expects it: Xvfb 26 (the machine's update of 2026-12-19) maps a new
# window 152 px down where Xvfb 21 mapped it at 0,0, which pushed the bottom of every shot (the hotbar, the body's cluster, the dust meter)
# off the screen. With no window manager the move is granted as asked.
corner_window() { local w; for w in $(xdotool search --onlyvisible --name 'Minecraft' 2>/dev/null); do xdotool windowmove "$w" 0 0 2>/dev/null; done; }

# A picture with many colours and without the loading line: the world is on screen.
# WAIT_WORLD_SECONDS sets the limit (150); WAIT_WORLD_STRICT=1 makes a world that never settles a failure, not "going on".
wait_world() {
    local limit=${WAIT_WORLD_SECONDS:-150} deadline colours text
    deadline=$((SECONDS + limit))
    # Joining a server (VR_JOIN), the line is in the server's log (VR_JOIN_LOG), not the client's. That log keeps the last join's
    # line, so only lines past JOIN_FROM (its length when this start began) count: a rejoin waits for its own (quick-rejoin-wait).
    until tail -n +$((${JOIN_FROM:-0} + 1)) "${VR_JOIN_LOG:-$LOG}" 2>/dev/null | grep -q "joined the game"; do
        if [ -z "$(pid)" ] && [ $SECONDS -gt 60 ]; then echo "the client did not start, see $LOG" >&2; return 1; fi
        if grep -q "BUILD FAILED" "$LOG" 2>/dev/null; then tail -20 "$LOG" >&2; return 1; fi
        if grep -aq "Crash report saved to" "$LOG" 2>/dev/null; then
            grep -aE "Exception message|Failure message|Caused by 0" "run/crash-reports/$(ls -t run/crash-reports | head -1)" | head -4 >&2
            echo "the client crashed while starting, see run/crash-reports; run start again if this is the start-up race in docs/machine.md" >&2
            return 1
        fi
        [ $SECONDS -lt $deadline ] || { echo "no 'joined the game' after $limit s; a first run needs tools/client-test/bootstrap_world.sh" >&2; return 1; }
        corner_window
        sleep 0.5
    done
    corner_window
    until [ $SECONDS -ge $deadline ]; do
        colours=$(import -window root -resize 160x90 png:- 2>/dev/null | identify -format '%k' - 2>/dev/null)
        text=$(loading_text)
        if [ "${colours:-0}" -gt 50 ] && awk "BEGIN { exit !(${text:-999} < 5) }"; then return 0; fi
        sleep 0.5
    done
    if [ -n "${WAIT_WORLD_STRICT:-}" ]; then echo "the world did not settle in $limit s" >&2; return 1; fi
    echo "the world did not settle in $limit s, going on" >&2
}

# The open screen's list in run/debug/gui.txt, rewritten now: F6 twice leaves the outlines as they were and writes the list for the screen open
# now, whichever way round they started. With no screen open neither press writes anything (the file keeps the last screen's list), and the
# two presses stepped the HUD two modes on (hud-mode-key); the modes go round in four (full, no hints, minimal, hidden), so two more put it
# back. Exit status 0 when a screen is open (its list is in the file), 1 when none is.
screen_now() {
    local report=run/debug/gui.txt before after
    before=$(stat -c %y "$report" 2>/dev/null || echo none)
    $XT key F6; sleep 0.15; $XT key F6; sleep 0.3
    after=$(stat -c %y "$report" 2>/dev/null || echo none)
    [ "$after" != "$before" ] && return 0
    $XT key F6; sleep 0.15; $XT key F6; sleep 0.3
    return 1
}

# A small picture of the screen, for `wait still`: a quarter of the window each way is enough to see a thing move, and quick to compare.
grab_small() { import -window root -resize 320x180! "$1" 2>/dev/null; }

# The test world's CC computers' folders, and the open computer's id: it has no folder of its own until it writes something, so a marker
# folder made at its shell prompt names it. $1 names the command, for the message.
CC_COMPUTERS=run/saves/${VR_WORLD:-vrtest}/computercraft/computer
cc_id() {
    local mark=vrput$$ found=""
    $XT type "mkdir $mark" > /dev/null || return 1
    $XT key Return > /dev/null
    for _ in $(seq 1 20); do
        found=$(ls -d "$CC_COMPUTERS"/*/"$mark" 2>/dev/null | head -n 1)
        [ -n "$found" ] && break
        sleep 0.25
    done
    [ -n "$found" ] || { echo "quick.sh $1: no computer made the folder $mark in $CC_COMPUTERS: open a computer's shell prompt (not the lua prompt) first, or give its ID" >&2; return 1; }
    rmdir "$found"
    basename "$(dirname "$found")"
}

# A copied world can have been saved with its player dead (a look on 2026-11-19 lost every shot to the death screen): press Respawn.
# The server says whether the player is dead. The death screen opens seconds after the world shows (after "Loading terrain", then a
# while with no screen at all), so wait for it; F6 twice writes the open screen's buttons to run/debug/gui.txt (GuiDebug).
respawn_if_dead() {
    local report=run/debug/gui.txt mark health head width x y w h
    mark=$(stat -c %s "$LOG")
    send "/data get entity @s Health" || return 0
    sleep 1
    health=$(tail -c +"$((mark + 1))" "$LOG" | grep -a 'has the following entity data: ' | tail -1 | sed -E 's/.*entity data: ([0-9.]+).*/\1/')
    awk "BEGIN { exit !(${health:-1} <= 0) }" || return 0
    for _ in $(seq 1 60); do
        rm -f "$report"
        $XT key F6; sleep 0.15; $XT key F6; sleep 0.3
        head=$(head -1 "$report" 2>/dev/null)
        [[ $head == DeathScreen* ]] && break
        sleep 1
    done
    [[ $head == DeathScreen* ]] || { echo "the player is dead and the death screen never opened" >&2; return 0; }
    width=$(sed -E 's/.* in a ([0-9]+) x .*/\1/' <<< "$head")
    read -r x y w h <<< "$(grep -m1 -E ' Respawn$' "$report" | awk '{print $1, $2, $3, $5}')"
    # A press that fell while no screen was open leaves the outlines on: one press now, and a second if that one turned them on.
    rm -f "$report"; $XT key F6; sleep 0.3
    [ ! -e "$report" ] || { $XT key F6; sleep 0.15; }
    [ -n "$x" ] && [ "${width:-0}" -gt 0 ] || { echo "the player is dead and no Respawn button was found" >&2; return 0; }
    # The window is 1280 wide, so its pixels per GUI unit are 1280 over the GUI's width; the buttons wake a second after the screen opens.
    sleep 1
    $XT click $(((x + w / 2) * 1280 / width)) $(((y + h / 2) * 1280 / width))
    sleep 2
    echo "the world's player was dead: pressed Respawn"
}

case "${1:-}" in
idle)
    idle
    ;;
start)
    # --gpu: draw on the graphics card through VirtualGL (as VR_GPU=1 does; docs/machine.md), for a card's frame cost beside llvmpipe's.
    if [ "${2:-}" = "--gpu" ]; then export VR_GPU=1; shift; fi
    world=${2:-vrtest}
    [ -z "$(pid)" ] || { echo "already running: $(pid)"; exit 0; }
    [ -z "$(other)" ] || { echo "another checkout's test client is running (pid $(other)): stop it there first" >&2; exit 1; }
    idle || exit 1
    # VR_JOIN=HOST:PORT joins that server instead of the world (tools/client-test/mp.sh join).
    [ -n "${VR_JOIN:-}" ] || seed "$world" || exit 1
    pgrep -f "Xvfb :99" >/dev/null || { Xvfb :99 -screen 0 1280x720x24 >/dev/null 2>&1 & sleep 1; }
    mkdir -p build "$SHOTS"
    : > "$LOG"
    rm -f "$CMD_MARK" "$WORLD_MARK" run/debug/commands.txt
    JOIN_FROM=0; [ -z "${VR_JOIN_LOG:-}" ] || JOIN_FROM=$(wc -l < "$VR_JOIN_LOG" 2>/dev/null || echo 0)
    ./gradlew classes -q || exit 1
    hashes > "$STAMP"
    SECONDS=0
    if [ -n "${VR_JOIN:-}" ]; then play=(-PjoinServer="$VR_JOIN"); else play=(-PquickPlay="$world"); fi
    nohup ./gradlew runClient "${play[@]}" -PclientSize=1280x720 -PhotSwap ${VR_NO_SODIUM:+-PnoSodium} ${VR_GPU:+-PvglGpu} ${VR_RECORD:+-PplaytestRecord} ${VR_HOLDACK:+-PholdAck=$VR_HOLDACK} -PlanOffline >> "$LOG" 2>&1 &
    wait_world && { echo "$(pid) ${VR_JOIN:+the server }${VR_JOIN:-$world}" > "$WORLD_MARK"; echo "in the world after ${SECONDS}s"; respawn_if_dead; }
    ;;
window)
    world=${2:-vrtest}
    [ -z "$(pid)" ] || { echo "already running: $(pid)"; exit 0; }
    idle || exit 1
    mkdir -p build
    ./gradlew classes -q || exit 1
    hashes > "$STAMP"
    DISPLAY=$OWN_DISPLAY exec ./gradlew runClient -PquickPlay="$world" -PhotSwap
    ;;
swap)
    SECONDS=0
    ./gradlew classes -q || exit 1
    hashes > "$STAMP.new"
    changed=$(LC_ALL=C comm -13 "$STAMP" "$STAMP.new" | awk '{print $2}')
    [ -n "$changed" ] || { echo "nothing changed"; exit 0; }
    script=$(mktemp)
    while IFS= read -r file; do
        class=${file#build/classes/java/main/}
        class=${class%.class}
        printf 'redefine %s %s\n' "${class//\//.}" "$ROOT/$file" >> "$script"
    done <<< "$changed"
    # A class the game has not loaded yet answers with an error here: harmless, it loads from build/classes when first used.
    out=$( { sleep 0.7; cat "$script"; sleep 0.8; echo quit; } | jdb -attach 127.0.0.1:$PORT 2>&1 )
    rm -f "$script"
    if grep -qiE 'not implemented|hierarchy|verify|format error|unsupported' <<< "$out"; then
        grep -iE 'not implemented|hierarchy|verify|format error|unsupported' <<< "$out" | head -5
        echo "this change cannot be swapped in: use stop and start" >&2
        exit 1
    fi
    if grep -q 'Unable to attach\|Connection refused' <<< "$out"; then echo "no game to attach to: use start" >&2; exit 1; fi
    mv "$STAMP.new" "$STAMP"
    echo "swapped $(wc -l <<< "$changed") classes in ${SECONDS}s"
    ;;
reload)
    SECONDS=0
    ./gradlew processResources -q || exit 1
    lines=$(wc -l < "$LOG")
    send "/vrphoto reload" || exit 1
    for _ in $(seq 1 300); do
        tail -n +"$lines" "$LOG" | grep -aq "TextureAtlas.*Created" && break
        sleep 0.2
    done
    tail -n +"$lines" "$LOG" | grep -aq "TextureAtlas.*Created" || { echo "no reload seen in 60 s" >&2; exit 1; }
    # The atlases come at the end of the reload, and keys are lost until the overlay has gone: wait for the picture to come back.
    for _ in $(seq 1 60); do
        [ "$(import -window root -resize 160x90 png:- 2>/dev/null | identify -format '%k' - 2>/dev/null || echo 0)" -gt 50 ] && break
        sleep 0.5
    done
    # The first screen after a reload opens slowly, and a command typed into it loses its first keys.
    $XT key t; sleep 3; $XT key Escape; sleep 0.5
    echo "reloaded in ${SECONDS}s"
    ;;
shot)
    mkdir -p "$SHOTS"
    import -window root "$SHOTS/$2.png" && echo "$ROOT/$SHOTS/$2.png"
    ;;
crop)
    # A whole 1280x720 shot costs about 1,200 tokens to read, and stays in the conversation; the HUD corner being checked is a tenth of that.
    [[ -f "$SHOTS/$2.png" && "${3:-}" =~ ^[0-9]+x[0-9]+\+[0-9]+\+[0-9]+$ ]] || { echo "usage: quick.sh crop NAME WxH+X+Y [OUT]  (a shot in $SHOTS)"; exit 2; }
    # ImageMagick 7 warns on every `convert`: `magick` where it is installed.
    $(command -v magick || echo convert) "$SHOTS/$2.png" -crop "$3" +repage "$SHOTS/${4:-$2-crop}.png" && echo "$ROOT/$SHOTS/${4:-$2-crop}.png"
    ;;
cmd)
    ask "$2" || exit 1
    ;;
leftovers)
    # The test world is kept between looks, so a body one look parked can stand where the next needs clear floor and take its clicks
    # (n1222z-idea-look-leftovers). Vanilla's own commands do it, so nothing in the mod can clear a world. A mirror is the player's own main
    # body as seen while linked away: never touched.
    radius=48; only_list=""
    for arg in "${@:2}"; do
        if [ "$arg" = list ]; then only_list=1
        elif [[ "$arg" =~ ^[1-9][0-9]{0,2}$ ]]; then radius=$arg
        else echo "usage: quick.sh leftovers [RADIUS] [list]   (RADIUS in blocks, 1 to 999)" >&2; exit 2; fi
    done
    game=$(pid)
    [ -n "$game" ] || { echo "leftovers: the test client is not running" >&2; exit 1; }
    read -r of world 2>/dev/null < "$WORLD_MARK" || of=""
    [ "$of" = "$game" ] || world="a world quick.sh start did not open"
    [ "$world" = vrtest ] || { echo "leftovers: only in the test world vrtest, and this client is in $world: nothing touched" >&2; exit 1; }
    near="@e[type=void_reclaimer:body_host,distance=..$radius,nbt=!{role:\"mirror\"}]"
    standing() { ask "/execute as $near run data get entity @s Pos" | sed -n '/ has the following entity data: \[/{s/ has the following entity data: \[/ at /;s/\]$//;s/\([0-9]\)d/\1/g;p}'; }
    found=$(standing)
    if [ -z "$found" ]; then echo "leftovers: no parked body or wreck within $radius blocks"; exit 0; fi
    echo "leftovers: $(wc -l <<< "$found") within $radius blocks of the player:"
    sed 's/^/  /' <<< "$found"
    [ -z "$only_list" ] || exit 0
    # A parked body that is killed leaves its wreck, and a dying one stands for a second: so again until none is left.
    for _ in 1 2 3 4; do
        ask "/kill $near" > /dev/null || exit 1
        sleep "${LEFTOVERS_WAIT:-1.2}"
        left=$(standing)
        [ -n "$left" ] || { echo "leftovers: cleared"; exit 0; }
    done
    echo "leftovers: still there:" >&2; sed 's/^/  /' <<< "$left" >&2
    exit 1
    ;;
framecost)
    # A frame cost measurement, waited for (quick-measure): the game writes the whole table to run/logs/framecost-<time>.txt when its frames
    # are done. Only a table newer than this call counts, and only once its size holds. VR_MEASURE_WAIT is the limit in seconds (60 and a
    # tenth of a second a frame: llvmpipe draws slowly).
    [[ "${2:-}" =~ ^[0-9]*$ ]] || { echo "usage: quick.sh framecost [FRAMES] [OUT]" >&2; exit 2; }
    frames=${2:-}
    out=${3:-}
    limit=${VR_MEASURE_WAIT:-$((60 + ${frames:-300} / 10))}
    mkdir -p build run/logs
    marker=build/client-framecost.stamp
    touch "$marker"
    sleep 0.05
    mark=$(stat -c %s "$LOG" 2>/dev/null || echo 0)
    send "/vrclient framecost${frames:+ $frames}" || exit 1
    SECONDS=0
    table=
    while [ $SECONDS -lt "$limit" ]; do
        table=$(find run/logs -maxdepth 1 -name 'framecost-*.txt' -newer "$marker" 2>/dev/null | sort | tail -n 1)
        [ -z "$table" ] || break
        # A refusal (one already running) or a command error comes back in chat at once.
        refused=$(tail -c +"$((mark + 1))" "$LOG" 2>/dev/null | grep -a '\[CHAT\]' | grep -aE 'already running|Unknown|Incorrect|Expected' | head -1)
        [ -z "$refused" ] || { echo "framecost: ${refused#*\[CHAT\] }" >&2; exit 1; }
        sleep 0.25
    done
    [ -n "$table" ] || { echo "framecost: no framecost file in run/logs after ${limit}s" >&2; exit 1; }
    size=-1
    until [ "$size" = "$(stat -c %s "$table")" ]; do size=$(stat -c %s "$table"); sleep 0.3; done
    grep -m1 '^Frame cost over' "$table"
    # The paths, largest first as the table lists them: the first ten.
    sed -n '/^Frame cost over/,$p' "$table" | sed -n '2,$p' | grep -m10 '^  '
    # What drew the frames, so a number is read as the card's or the CPU's (n1218i-idea-client-gpu): the game logs its renderer at start.
    renderer=$(grep -m1 -ah 'OpenGL Renderer:' run/logs/latest.log 2>/dev/null | sed 's/.*OpenGL Renderer: //')
    case "$renderer" in
        '') ;;
        *llvmpipe*|*softpipe*) echo "drawn on: $renderer, in software on the CPU (quick.sh start --gpu draws on the graphics card, for its number)" ;;
        *) echo "drawn on: $renderer, the graphics card" ;;
    esac
    if [ -n "$out" ]; then mkdir -p "$(dirname "$out")" && cp "$table" "$out" || exit 1; fi
    echo "table: $ROOT/$table${out:+ (copied to $out)}"
    ;;
tickcost)
    # A tick cost measurement, waited for (quick-measure): the server logs its report from "Tick cost over" to "The rest of the server
    # tick" when its ticks are done. Only what the log gained since this call counts. VR_MEASURE_WAIT is the limit in seconds (30 and three
    # times the ticks' twentieths of a second: a busy server ticks slower).
    [[ "${2:-}" =~ ^[0-9]*$ ]] || { echo "usage: quick.sh tickcost [TICKS] [OUT]" >&2; exit 2; }
    ticks=${2:-}
    out=${3:-}
    limit=${VR_MEASURE_WAIT:-$((30 + ${ticks:-100} * 3 / 20))}
    mark=$(stat -c %s "$LOG" 2>/dev/null || echo 0)
    send "/void_reclaimer debug tickcost${ticks:+ $ticks}" || exit 1
    # The server's own lines (its logger, not the chat copy), the prefix taken off.
    report() {
        tail -c +"$((mark + 1))" "$LOG" 2>/dev/null | grep -a '\[Server thread/INFO\] \[[^]]*VoidReclaimer/\]: ' | sed 's/^.*VoidReclaimer\/\]: //' \
            | sed -n '/^Tick cost over/,/^The rest of the server tick/p'
    }
    SECONDS=0
    until report | grep -q '^The rest of the server tick'; do
        refused=$(tail -c +"$((mark + 1))" "$LOG" 2>/dev/null | grep -a '\[CHAT\]' | grep -aE 'already running|Unknown|Incorrect|Expected' | head -1)
        [ -z "$refused" ] || { echo "tickcost: ${refused#*\[CHAT\] }" >&2; exit 1; }
        [ $SECONDS -lt "$limit" ] || { echo "tickcost: no tick cost report in the log after ${limit}s" >&2; exit 1; }
        sleep 0.25
    done
    whole=$(report)
    head -1 <<< "$whole"
    # The handlers, costliest first as the report lists them: the first five.
    sed -n '2,$p' <<< "$whole" | grep -m5 '^  [^ ]'
    tail -1 <<< "$whole"
    if [ -n "$out" ]; then mkdir -p "$(dirname "$out")" && printf '%s\n' "$whole" > "$out" || exit 1; echo "report: $out"; fi
    ;;
safe)
    # Somewhere nothing kills the player (i133, 2026-11-12): a copied world can hold whatever the last check left.
    send "/gamemode creative" || exit 1
    mark=$(stat -c %s "$LOG")
    send "/void_reclaimer scene arena" || exit 1
    await_scene "$mark"
    sleep 1
    echo "creative, at the arena"
    ;;
photo)
    shots=run/screenshots
    mkdir -p "$SHOTS"
    # A sheet is fresh when its last file is newer than this moment; an older sheet of the same name is overwritten.
    touch build/client-photo.stamp
    sleep 0.05
    send "/vrphoto sheet $2 ${3:-0}" || exit 1
    for _ in $(seq 1 100); do [ "$shots/$2_top.txt" -nt build/client-photo.stamp ] && break; sleep 0.2; done
    [ "$shots/$2_top.txt" -nt build/client-photo.stamp ] || { echo "no sheet appeared" >&2; exit 1; }
    sleep 0.4
    # Out of photo mode again: left on, it dropped a held body through its deck and kept the free camera for the next shot.
    send "/vrphoto exit" || exit 1
    montage "$shots/$2_front.png" "$shots/$2_side.png" "$shots/$2_three_quarter.png" "$shots/$2_top.png" -tile 2x2 -geometry 640x360+1+1 "$SHOTS/$2.png"
    echo "$ROOT/$SHOTS/$2.png"
    cut -c1-400 "$shots/$2_front.txt"
    ;;
ponder)
    # A scene's words come and go on a timer, so a single shot can miss one: this takes a run of them, labelled with the second.
    scene=$2
    # ITEM#N is the Nth scene of the item (2 is the second: the next-scene key is pressed once, and so on); a bare ITEM is the first.
    nth=1
    if [[ "$scene" == *#* ]]; then
        nth=${scene##*#}
        scene=${scene%#*}
        [[ "$nth" =~ ^[1-9][0-9]*$ ]] || { echo "ponder ITEM#N: N is a scene number from 1, not '$nth'" >&2; exit 1; }
    fi
    [[ "$scene" == *:* ]] || scene="void_reclaimer:$scene"
    every=${3:-3}
    count=${4:-12}
    frames="$SHOTS/ponder"
    mkdir -p "$frames"
    rm -f "$frames"/*.png
    mark=$(stat -c %s "$LOG")
    send "/ponder $scene" || exit 1
    start=$SECONDS
    sleep 1
    # /ponder takes an item: one with no scene is only logged, and the sheet would come out empty.
    if tail -c +"$((mark + 1))" "$LOG" | grep -a -q 'Could not find ponder scenes for item'; then
        echo "$scene has no Ponder scene: /ponder takes an item, so name one the scene is for" >&2
        exit 1
    fi
    # Ponder's next-scene key is D (the arrow keys do not reach it here). Past the last scene it stays on the last.
    for _ in $(seq 2 "$nth"); do
        $XT key d
        sleep 1.5
    done
    for _ in $(seq 1 "$count"); do
        import -window root "$frames/$(printf '%03d' $((SECONDS - start)))s.png"
        sleep "$every"
    done
    $XT key Escape
    name=${scene##*:}
    # ImageMagick's own default font may be missing, and its labels then come out as boxes.
    font=$(convert -list font 2>/dev/null | awk '/Font: (DejaVu-Sans|Liberation-Sans|Noto-Sans)$/ {print $2; exit}')
    montage ${font:+-font "$font"} -label '%t' -pointsize 14 "$frames"/*.png -tile 4x -geometry 480x270+2+2 "$SHOTS/ponder-$name.png"
    echo "$ROOT/$SHOTS/ponder-$name.png"
    ;;
compare)
    # Names are shots in build/client-shots or run/screenshots, or paths. A little fuzz ignores dithering and sky specks.
    find_shot() { for f in "$1" "$SHOTS/$1.png" "run/screenshots/$1.png"; do [ -f "$f" ] && { echo "$f"; return; }; done; echo "no shot called $1" >&2; exit 2; }
    a=$(find_shot "$2") || exit 2
    b=$(find_shot "$3") || exit 2
    mkdir -p "$SHOTS"
    pixels=$(magick compare -metric AE -fuzz "${4:-3}%" -highlight-color red -lowlight-color '#00000040' "$a" "$b" "$SHOTS/compare.png" 2>&1 | awk '{printf "%d", $1}')
    if [ "${pixels:-0}" = "0" ]; then echo "identical (within ${4:-3}% colour difference)"; exit 0; fi
    size=$(magick identify -format '%wx%h' "$a")
    area=$(magick "$a" "$b" -compose difference -composite -colorspace gray -threshold "${4:-3}%" -trim -format '%wx%h%O' info: 2>/dev/null)
    echo "$pixels pixels differ, of a $size picture, inside $area"
    echo "$ROOT/$SHOTS/compare.png"
    ;;
gui)
    # With no screen open the file still holds the last screen's list: it is printed only if the presses rewrote it.
    if ! screen_now; then
        echo "no screen open: F6 wrote no list (the file run/debug/gui.txt is from an earlier screen, if there is one); the HUD mode is as it was"
        exit 1
    fi
    cat run/debug/gui.txt
    ;;
wait)
    # Waits for a thing instead of sleeping a guess (quick-wait): a fixed pause is too long on a fast run and too short on a busy machine.
    # The last word is the limit in seconds when it is a number; past it, exit 1 and say what never came.
    what=${2:-}
    shift 2 2>/dev/null || shift $#
    num() { [[ "${1:-}" =~ ^[0-9]+([.][0-9]+)?$ ]]; }
    # Whether the clock (EPOCHREALTIME, to the microsecond, in the C locale's dot) has reached $1: SECONDS counts whole seconds, so a 2 s
    # limit could end after 1.1 s.
    export LC_ALL=C
    past() { awk -v n="$EPOCHREALTIME" -v e="$1" 'BEGIN { exit !(n >= e) }'; }
    limit=30
    case "$what" in
    chat)
        chat_usage() { echo "usage: quick.sh wait chat [--since-cmd | --since OFFSET] TEXT [TIMEOUT]" >&2; exit 2; }
        # Only what the log gained since this call began: the log keeps every earlier line, and one from an earlier check must not count.
        # --since-cmd counts from where the last `cmd` sent (a reply that came before the wait began is not missed), --since from a byte.
        size=$(stat -c %s "$LOG" 2>/dev/null || echo 0)
        mark=$size
        case "${1:-}" in
        --since-cmd)
            shift
            saved=$(cat "$CMD_MARK" 2>/dev/null)
            if [[ "$saved" =~ ^[0-9]+$ ]] && [ "$saved" -le "$size" ]; then
                mark=$saved
            else
                # No `cmd` since the client started (or a log emptied since): nothing sent to count from, so from now, as with no flag.
                echo "wait chat: no cmd sent since the client started; counting from now" >&2
            fi ;;
        --since)
            [[ "${2:-}" =~ ^[0-9]+$ ]] || chat_usage
            [ "$2" -le "$size" ] || { echo "wait chat: --since $2 is past the log's end ($size bytes): was the client restarted?" >&2; exit 2; }
            mark=$2
            shift 2 ;;
        -*) chat_usage ;;
        esac
        text=${1:-}
        [ -n "$text" ] || chat_usage
        num "${2:-}" && limit=$2
        end=$(awk -v n="$EPOCHREALTIME" -v l="$limit" 'BEGIN { printf "%.3f", n + l }')
        while :; do
            line=$(tail -c +"$((mark + 1))" "$LOG" 2>/dev/null | grep -a '\[CHAT\]' | grep -aF -m1 -- "$text")
            [ -z "$line" ] || { echo "${line#*\[CHAT\] }"; exit 0; }
            past "$end" && { echo "wait chat: no chat line with \"$text\" in ${limit}s" >&2; exit 1; }
            sleep 0.2
        done
        ;;
    screen)
        name=${1:-}
        if [ $# -eq 1 ] && num "$name"; then limit=$name; name=; elif num "${2:-}"; then limit=$2; fi
        title=
        end=$(awk -v n="$EPOCHREALTIME" -v l="$limit" 'BEGIN { printf "%.3f", n + l }')
        while :; do
            if screen_now; then
                title=$(head -1 run/debug/gui.txt)
                if [ -z "$name" ] || grep -qiF -- "$name" <<< "$title"; then echo "${title%% in a *}"; exit 0; fi
            fi
            past "$end" && { echo "wait screen: no screen${name:+ with \"$name\" in its title} open in ${limit}s${title:+ (the last open: ${title%% in a *})}" >&2; exit 1; }
            sleep 0.3
        done
        ;;
    still)
        hold=1
        if num "${1:-}"; then hold=$1; num "${2:-}" && limit=$2; fi
        # A few pixels may change for ever (a blinking cursor, a meter's flicker): VR_STILL_PIXELS of the 320x180 picture are allowed (20).
        allow=${VR_STILL_PIXELS:-20}
        dir=$(mktemp -d)
        trap 'rm -rf "$dir"' EXIT
        start=$(date +%s.%N)
        grab_small "$dir/a.png" || { echo "wait still: no picture of display :99: is the client running?" >&2; exit 1; }
        since=$(date +%s.%N)
        while :; do
            sleep 0.25
            grab_small "$dir/b.png" || { echo "wait still: no picture of display :99" >&2; exit 1; }
            now=$(date +%s.%N)
            diff=$(magick compare -metric AE -fuzz 3% "$dir/a.png" "$dir/b.png" null: 2>&1 | awk '{printf "%d", $1}')
            if [ "${diff:-0}" -gt "$allow" ]; then since=$now; mv "$dir/b.png" "$dir/a.png"; fi
            if awk -v n="$now" -v s="$since" -v h="$hold" 'BEGIN { exit !(n - s >= h) }'; then
                echo "still for ${hold}s after $(awk -v n="$now" -v s="$start" 'BEGIN { printf "%.1f", n - s }')s"
                exit 0
            fi
            awk -v n="$now" -v s="$start" -v l="$limit" 'BEGIN { exit !(n - s >= l) }' \
                && { echo "wait still: the picture kept changing (last by $diff pixels of 320x180) for ${limit}s" >&2; exit 1; }
        done
        ;;
    file)
        path=${1:-}
        [ -n "$path" ] || { echo "usage: quick.sh wait file PATH [TIMEOUT]" >&2; exit 2; }
        num "${2:-}" && limit=$2
        # The file there: remove an old one first to wait for a new one (a fast writer can finish before this call begins).
        end=$(awk -v n="$EPOCHREALTIME" -v l="$limit" 'BEGIN { printf "%.3f", n + l }')
        until [ -e "$path" ]; do
            past "$end" && { echo "wait file: no $path in ${limit}s" >&2; exit 1; }
            sleep 0.2
        done
        echo "$path"
        ;;
    world)
        limit=150
        num "${1:-}" && limit=$1
        # What `start` waits for: "joined the game" in this run's log, then a picture with many colours and no "Loading terrain".
        WAIT_WORLD_SECONDS=$limit WAIT_WORLD_STRICT=1 wait_world || exit 1
        echo "in the world"
        ;;
    *)
        echo "usage: quick.sh wait chat [--since-cmd | --since OFFSET] TEXT [T] | screen [NAME] [T] | still [SECONDS] [T] | world [T] | file PATH [T]" >&2
        exit 2
        ;;
    esac
    ;;
test)
    # Slower than tools/gametest.sh and for the odd look only. Tests at far coordinates need the camera there: /vrphoto focus x y z.
    name=$(tr '[:upper:]' '[:lower:]' <<< "$2")
    lines=$(wc -l < "$LOG")
    send "/test run $name" || exit 1
    for _ in $(seq 1 ${3:-150}); do
        tail -n +"$lines" "$LOG" | grep -aqE "CHAT\] .*($name|No such test)|$name failed at" && break
        sleep 0.2
    done
    tail -n +"$lines" "$LOG" | grep -aE "CHAT\] .*(test|Test)|failed at" | sed -E 's/^.*(CHAT\] |LogTestReporter\/\]: )//' | head -6 | cut -c1-200
    ;;
gclick) $XT click $(($2 * SCALE)) $(($3 * SCALE)) ;;
mine) $XT lhold "$2" ;;
use) if [ -n "${2:-}" ]; then $XT rhold "$2"; else $XT rclick; fi ;;
gsclick) $XT sclick $(($2 * SCALE)) $(($3 * SCALE)) ;;
ghover) $XT hover $(($2 * SCALE)) $(($3 * SCALE)) ;;
gdrag) $XT drag $(($2 * SCALE)) $(($3 * SCALE)) $(($4 * SCALE)) $(($5 * SCALE)) ;;
key) $XT key "$2" ${3:-} ;;
scroll) $XT scroll "$2" ;;
scale) send "/vrphoto scale $2" || exit 1 ;;
look) $XT look "$2" "$3" "$(sed -n 's/^mouseSensitivity://p' "$ROOT/run/options.txt")" ;;
hud)
    # The HUD at the GUI sizes players have, on one sheet (docs/design/ui.md, "HUD sweep"). A layout depends only on the GUI size, the
    # window over the GUI scale, so smaller windows inside the 1280x720 screen stand in for big monitors: 960x540 at 2 is 1920x1080 at 4.
    # Each entry: window, scale, and who sees that GUI size. The window goes back to 1280x720 and the scale to 3 after.
    sizes=(
        "1280x720 1 720p at 1"
        "960x540 1 1080p at 2"
        "1280x540 1 2560x1080 at 2"
        "1280x720 2 1080p at 3, 1440p at 4"
        "1280x540 2 2560x1080 at 4"
        "960x540 2 1080p at 4"
        "1280x720 3 720p at 3"
        "640x480 2 the smallest GUI"
    )
    [ -n "${2:-}" ] || { echo "usage: quick.sh hud NAME [STATE] [chat]" >&2; exit 2; }
    # "chat" as the last word says three lines before each size's shot, so every sheet shows where the chat sits: left alone it
    # fades after 10 s, before the small sizes it crowds (i157, 2026-11-12).
    state=${3:-}
    chat=${4:-}
    if [ "$state" = chat ]; then state=; chat=chat; fi
    [ -z "$chat" ] || [ "$chat" = chat ] || { echo "usage: quick.sh hud NAME [STATE] [chat]" >&2; exit 2; }
    # The sheet's name comes first: `hud busy` names a sheet "busy" and lights nothing, a client run that shows nothing lit
    # (t1120e-hud-state-word). Asked before the game is, so it answers with no game running; HUD_NAME_IS_STATE_OK=1 (only 1)
    # means it. is_state matches a heading the way the setup awk below does ($0 == "[NAME]"), so the two cannot drift.
    is_state() { awk -v want="[$1]" '$0 == want { found = 1 } END { exit !found }' tools/client-test/hud_setup.txt; }
    if [ "${HUD_NAME_IS_STATE_OK:-}" != 1 ] && is_state "$2"; then
        if [ -z "$state" ]; then
            echo "quick.sh hud: \"$2\" is a state in hud_setup.txt; did you mean quick.sh hud SHEET $2? Give the sheet a name first (HUD_NAME_IS_STATE_OK=1 names the sheet \"$2\" anyway)" >&2
            exit 2
        fi
        if ! is_state "$state"; then
            echo "quick.sh hud: \"$2\" is a state in hud_setup.txt and \"$state\" is not; did you mean quick.sh hud $state $2? Or, if \"$state\" was meant as the state: no state [$state] in tools/client-test/hud_setup.txt (HUD_NAME_IS_STATE_OK=1 names the sheet \"$2\" anyway)" >&2
            exit 2
        fi
    fi
    [ -n "$(pid)" ] || { echo "no game running: use start" >&2; exit 1; }
    if [ -n "$state" ]; then
        setup=$(awk -v want="[$state]" '/^\[/ { on = ($0 == want); next } on && /^\// { print }' tools/client-test/hud_setup.txt)
        [ -n "$setup" ] || { echo "no state [$state] in tools/client-test/hud_setup.txt" >&2; exit 2; }
        while IFS= read -r line; do send "$line" || exit 1; sleep 0.3; done <<< "$setup"
        sleep 1
    fi
    # The game's window, the only one on the display that maps at the screen's corner. Without a window manager a resize is
    # granted as asked and keeps the corner, so a shot is always the top-left WxH.
    win=$(xdotool search --onlyvisible --name 'Minecraft' 2>/dev/null | head -1)
    [ -n "$win" ] || { echo "no game window on :99" >&2; exit 1; }
    frames="$SHOTS/hud"
    mkdir -p "$frames"
    rm -f "$frames"/*.png
    sheet=()
    n=0
    for entry in "${sizes[@]}"; do
        read -r size s who <<< "$entry"
        w=${size%x*}
        h=${size#*x}
        xdotool windowsize "$win" "$w" "$h"
        send "/vrphoto scale $s" || exit 1
        if [ -n "$chat" ]; then
            # F3+D clears the chat first, so every size shows the same three lines and not the sizes before it.
            $XT key F3+d
            sleep 0.2
            for line in "Signal from the Relay: the deck is clear." "Helper Drone 3 is waiting at the Charging Pad." "Dust reserves low."; do
                send "/tellraw @s \"$line\"" || exit 1
            done
        fi
        # A resize rebuilds the frame buffers, and a headless client draws slowly: give it two seconds to settle.
        sleep 2
        n=$((n + 1))
        file="$frames/$(printf '%02d' $n).png"
        import -window root -crop "${w}x${h}+0+0" +repage "$file"
        sheet+=(-label "${size} at ${s}: GUI $(((w + s - 1) / s))x$(((h + s - 1) / s)) (${who})" "$file")
    done
    xdotool windowsize "$win" 1280 720
    send "/vrphoto scale $SCALE"
    # ImageMagick's own default font may be missing, and its labels then come out as boxes.
    font=$(magick -list font 2>/dev/null | awk '/Font: (DejaVu-Sans|Liberation-Sans|Noto-Sans)$/ {print $2; exit}')
    magick montage ${font:+-font "$font"} -pointsize 14 -background '#1b1b1f' -fill '#e0e0e0' "${sheet[@]}" \
        -tile 4x -geometry '640x360>+4+4' "$SHOTS/hud-$2.png"
    echo "$ROOT/$SHOTS/hud-$2.png"
    ;;
ccput)
    file=${2:-}
    [ -f "$file" ] || { echo "usage: quick.sh ccput FILE [NAME] [ID]: FILE is the program to put on the computer" >&2; exit 1; }
    name=${3:-$(basename "$file" .lua)}
    id=${4:-}
    [ -n "$id" ] || id=$(cc_id ccput) || exit 1
    mkdir -p "$CC_COMPUTERS/$id"
    cp "$file" "$CC_COMPUTERS/$id/$name"
    echo "put $file on computer $id as $name: type $name at its prompt"
    ;;
ccrun)
    # Runs a program at the open computer's shell prompt and prints what it showed (quick-ccrun). CC's shell has no pipes, so a runner,
    # tools/client-test/vrrun.lua, is put on the computer as `vrrun`: it runs the program with the terminal wrapped, every write also
    # going to /vrrun.out, then writes "ok" or "failed" to /vrrun.done. Both are read from the computer's folder on disk.
    [ -n "${2:-}" ] || { echo "usage: quick.sh ccrun NAME [ARGS...]: with a computer's shell prompt open (VR_CC_ID names the computer instead of a marker mkdir)" >&2; exit 2; }
    shift
    id=${VR_CC_ID:-}
    [ -n "$id" ] || id=$(cc_id ccrun) || exit 1
    dir=$CC_COMPUTERS/$id
    mkdir -p "$dir"
    rm -f "$dir/vrrun.out" "$dir/vrrun.done"
    cp "$ROOT/tools/client-test/vrrun.lua" "$dir/vrrun"
    # xt.py type refuses a line it cannot type whole, so nothing half-typed runs.
    $XT type "vrrun $*" || exit 1
    $XT key Return > /dev/null
    limit=${VR_CC_WAIT:-30}
    "$ROOT/tools/client-test/quick.sh" wait file "$dir/vrrun.done" "$limit" > /dev/null 2>&1
    waited=$?
    # CC's own bytes, its drawing characters as Unicode (cc_text.py), so a terminal reads them.
    [ ! -f "$dir/vrrun.out" ] || python3 -I "$ROOT/tools/client-test/cc_text.py" "$dir/vrrun.out"
    [ -z "$(tail -c 1 "$dir/vrrun.out" 2>/dev/null)" ] || echo
    if [ $waited -ne 0 ]; then
        echo "quick.sh ccrun: $1 did not end in ${limit}s (waiting for input or a key? VR_CC_WAIT sets the limit); what it showed so far is above" >&2
        exit 1
    fi
    [ "$(cat "$dir/vrrun.done")" = ok ] || { echo "quick.sh ccrun: $1 failed on computer $id (its error is above)" >&2; exit 1; }
    ;;
crash)
    # A crash, as the world sees it (i029): the game dies at once, with nothing saved since its last save, and `start` with the same world
    # loads only what reached the disk (tools/client-test/crash_link.sh). It waits for Gradle's runClient to end too, so its "BUILD FAILED"
    # can't land in the next start's log.
    p=$(pid)
    [ -n "$p" ] || { echo "the game is not running" >&2; exit 1; }
    kill -9 "$p"
    for _ in $(seq 1 80); do
        if ! kill -0 "$p" 2>/dev/null && ! ps -eo args | grep -F -- "-jar $ROOT/gradle/wrapper/gradle-wrapper.jar runClient" | grep -qv grep; then
            echo "killed (pid $p) with nothing saved since the last save"
            exit 0
        fi
        sleep 0.25
    done
    echo "the game or its Gradle run was still there 20 s after kill -9 (pid $p)" >&2
    exit 1
    ;;
pseudo)
    # The pseudo-language (docs/design/ui.md, "40% room to grow"): the game reads its language and packs at start, so on and off need it stopped.
    action=${2:-status}
    if [ "$action" != status ] && [ -n "$(pid)" ]; then
        echo "the game is running: stop it first, it reads its language when it starts" >&2
        exit 1
    fi
    python3 -I "$ROOT/tools/client-test/pseudo_locale.py" "$action" --root "$ROOT"
    ;;
stop)
    p=$(pid)
    [ -n "$p" ] || exit 0
    kill "$p"
    # Wait for it to go: a ship or a rebase straight after must not find it still there. Once (2026-11-12) a client closed its
    # world, saved, and then never exited; after 20 s it is killed outright, which loses nothing once the world has saved.
    for _ in $(seq 1 40); do kill -0 "$p" 2>/dev/null || exit 0; sleep 0.5; done
    echo "the client did not exit in 20 s after closing: killed (pid $p)" >&2
    kill -9 "$p"
    ;;
*)
    sed -n '2,/^set -u$/p' "$0" | sed '$d' | sed 's/^# \?//'
    exit 2
    ;;
esac
