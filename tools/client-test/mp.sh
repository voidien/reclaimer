#!/usr/bin/env bash
# Multiplayer checks: a dedicated server of this checkout, the usual test client joining it, and a second player beside it.
#
#   tools/client-test/mp.sh server start     start the dedicated server (./gradlew runServer, folder run-server/, port 25570, offline, RCON on 25575);
#                                             returns once it is up; refuses while a heavy job runs, as quick.sh start does
#   tools/client-test/mp.sh server cmd "/x"  run a command on the server's console (RCON) and print its reply
#   tools/client-test/mp.sh server tp NAME X Y Z [YAW PITCH] | NAME OTHER   teleport a player in deep space (the console's
#                                             Overworld named away), to a place or to another player there
#   tools/client-test/mp.sh server log [N]   the server log's last N lines (40)
#   tools/client-test/mp.sh server stop      stop it, saving the world
#   tools/client-test/mp.sh join             the usual test client (display :99, run/, every quick.sh command) joins the server instead of a world
#   tools/client-test/mp.sh second start [NAME]  a second client as NAME (Tester2) on display :98, folder run-2/, joins the server
#   tools/client-test/mp.sh second cmd "/x"  a command or chat line from the second player (its debug/commands.txt)
#   tools/client-test/mp.sh second shot NAME its screen, to build/client-shots/NAME.png
#   tools/client-test/mp.sh second stall MS  freeze the second client for MS ms (20000 at most), then let it go on: a machine that hangs
#   tools/client-test/mp.sh second stop      close the second client
#   tools/client-test/mp.sh lag MS [JITTER]  real lag: a proxy on port 25571 holds every byte MS ms back each way (+ up to JITTER ms);
#                                             join and second start go through it while it runs (a player already in rejoins)
#   tools/client-test/mp.sh lag off | lag    stop the proxy | say whether it runs and at what delay
#   tools/client-test/mp.sh lan [PORT]       Open to LAN instead of a dedicated server: the usual test client (quick.sh start, a world) hosts
#                                             its world on PORT (25580) by /publish; second start and lag then aim at it, until that client stops
#   tools/client-test/mp.sh check-held [--lag MS] [--letgos N] [--speed BPS] [--spin DEG] [--how thrusters|release] [--lan] [--keep]   lag, server (or LAN), both
#                                             clients, Tester2 let go N times from a fast deck; prints debug speedcheck's pull backs and
#                                             PASS or WARN (check_held.py; run it as VR_HEAVY_WHOLE=1 tools/heavy.sh ...)
#   tools/client-test/mp.sh check-held-loop N [--out DIR] [--min-free GB] [check-held's options]   check-held N times; each run's
#                                             output and recordings kept in DIR/run-NN, a line of both players' pull backs per run, a total
#                                             (check_held_loop.py; as VR_HEAVY_WHOLE=1 tools/heavy.sh ...)
#   tools/client-test/mp.sh check-pick [--lag MS] [--speed BPS] [--presses N] [--keep]   lag, server, Dev let go from a moving deck
#                                             presses the dampener key at its frame's edge, reach and past it; pull backs, PASS or WARN (check_pick.py)
#
# A console command runs in the Overworld, where our dimension lock refuses a teleport ("Navigation error"): name the dimension,
#   mp.sh server cmd "/execute in void_reclaimer:deep_space run teleport Tester2 1.5 71 38.5 180 0" (or "... run teleport Tester2 Dev").
# Both players start without op: `server cmd "/op Dev"` (the test client's name) and `server cmd "/op Tester2"` give them commands.
# Each run records unless VR_MP_RECORD=0 (below); sum one up with tools/playtest_report.py run-server/void_reclaimer/playtest/STAMP run/void_reclaimer/playtest run-2/void_reclaimer/playtest.
# The server keeps vanilla's defaults a player's server would have (allow-flight false among them), so what a play test meets is met here.
set -u
cd "$(dirname "$0")/../.."
ROOT=$PWD
PORT=25570
RCON_PORT=25575
RCON_PASSWORD=vrtest
SERVER_LOG=build/mp-server.log
SECOND_LOG=build/mp-second.log
SECOND_DISPLAY=:98
QUICK=tools/client-test/quick.sh
LAG_PORT=25571
LAG_LOG=build/mp-lag.log
LAN_FILE=build/mp-lan
# Every run records (playtest-report): the server and both clients start with -Dvoid_reclaimer.record=true, so a rehearsal leaves
# run-server/void_reclaimer/playtest/<stamp>/ and each client's <game dir>/void_reclaimer/playtest/<stamp>-client*.{csv,jsonl} for
# tools/playtest_report.py. VR_MP_RECORD=0 starts them without.
if [ "${VR_MP_RECORD:-1}" = 0 ]; then RECORD=; else RECORD=-PplaytestRecord; fi

# This checkout's dedicated server.
server_pid() { ps -eo pid,args | grep "java -Dfml.modFolders" | grep -F "$ROOT/build/" | grep -E "serverRunVmArgs" | grep -v grep | awk '{print $1}'; }
# This checkout's client on the second display (the usual one runs on :99).
second_pid() {
    local p
    for p in $(ps -eo pid,args | grep "java -Dfml.modFolders" | grep -F "$ROOT/build/" | grep -E "clientRunVmArgs" | grep -v grep | awk '{print $1}'); do
        tr '\0' '\n' < "/proc/$p/environ" 2>/dev/null | grep -qx "DISPLAY=$SECOND_DISPLAY" && echo "$p"
    done
}

# This checkout's lag proxy (lagproxy.py), and the port a client joins: the proxy's while it runs, else the server's.
# A LAN game (mp.sh lan): the port the test client hosts on, while something listens there; empty otherwise.
lan_port() { local p; p=$(cat "$LAN_FILE" 2>/dev/null) || return 0; ss -ltn "sport = :$p" 2>/dev/null | grep -q LISTEN && echo "$p"; return 0; }
# The game players join: the LAN game while one is open, else this checkout's server.
game_port() { local p; p=$(lan_port); echo "${p:-$PORT}"; }
lag_pid() { pgrep -f "lagproxy.py $LAG_PORT " || true; }
join_port() { if [ -n "$(lag_pid)" ]; then echo "$LAG_PORT"; else game_port; fi; }

rcon() { python3 -I tools/client-test/rcon.py "$RCON_PORT" "$RCON_PASSWORD" "$1"; }

# Waits for a line in a log, giving up when the process is gone or the time is out.
# Waits for LINE in LOG, read past its first FROM lines (0: the whole log), so a line an earlier run left there does not count.
await() {
    local log=$1 line=$2 seconds=$3 pidf=$4 from=${5:-0}
    SECONDS=0
    until tail -n +$((from + 1)) "$log" 2>/dev/null | grep -aq "$line"; do
        if grep -aq "BUILD FAILED\|Crash report saved to\|Failed to start the minecraft server" "$log" 2>/dev/null; then
            grep -aE "Exception|Caused by|FAILED|Failed to start" "$log" | head -6 >&2; return 1
        fi
        if [ $SECONDS -gt 60 ] && [ -z "$($pidf)" ]; then echo "it did not start, see $log" >&2; return 1; fi
        [ $SECONDS -lt "$seconds" ] || { echo "no '$line' after $seconds s, see $log" >&2; return 1; }
        sleep 0.5
    done
}

server_files() {
    mkdir -p run-server
    [ -e run-server/eula.txt ] || echo "eula=true" > run-server/eula.txt
    [ -e run-server/server.properties ] && return 0
    cat > run-server/server.properties <<PROPS
server-port=$PORT
online-mode=false
enable-rcon=true
rcon.port=$RCON_PORT
rcon.password=$RCON_PASSWORD
level-name=mp
spawn-protection=0
motd=Void Reclaimer multiplayer check
PROPS
}

case "${1:-} ${2:-}" in
"server start")
    [ -z "$(server_pid)" ] && { $QUICK idle || exit 1; }
    [ -z "$(server_pid)" ] || { echo "already running: $(server_pid)"; exit 0; }
    server_files
    mkdir -p build
    : > "$SERVER_LOG"
    nohup ./gradlew runServer $RECORD >> "$SERVER_LOG" 2>&1 &
    await "$SERVER_LOG" 'Done (' 300 server_pid && echo "server up on localhost:$PORT after ${SECONDS}s"
    ;;
"server cmd")
    rcon "${3:?a command}"
    ;;
"server tp")
    name=${3:?a player}
    shift 3
    case $# in
    1|3|5) rcon "/execute in void_reclaimer:deep_space run teleport $name $*" ;;
    *) echo "server tp NAME X Y Z [YAW PITCH], or server tp NAME OTHER" >&2; exit 2 ;;
    esac
    ;;
"server log")
    tail -n "${3:-40}" "$SERVER_LOG"
    ;;
"server stop")
    p=$(server_pid)
    [ -n "$p" ] || { echo "not running"; exit 0; }
    rcon stop >/dev/null || kill "$p"
    for _ in $(seq 1 120); do kill -0 "$p" 2>/dev/null || { echo "stopped"; exit 0; }; sleep 0.5; done
    echo "still running after 60 s: kill $p" >&2; exit 1
    ;;
"join "*)
    # A worktree's first client has no options.txt, and the first-launch screens (accessibility, the first server's warning) would
    # stop it short of the server: take the main checkout's, which has met them.
    main_run="$(dirname "$(git rev-parse --path-format=absolute --git-common-dir)")/run"
    mkdir -p run
    [ -e run/options.txt ] || cp "$main_run/options.txt" run/options.txt 2>/dev/null || true
    VR_JOIN="127.0.0.1:$(join_port)" VR_JOIN_LOG="$SERVER_LOG" VR_RECORD=${RECORD:+1} exec $QUICK start
    ;;
"second start")
    name=${3:-Tester2}
    [ -z "$(second_pid)" ] || { echo "already running: $(second_pid)"; exit 0; }
    lan=$(lan_port)
    [ -n "$(server_pid)" ] || [ -n "$lan" ] || { echo "no server: mp.sh server start (or mp.sh lan) first" >&2; exit 1; }
    # In a LAN game the join line is in the host's client log, not the dedicated server's.
    joinlog=$SERVER_LOG; [ -z "$lan" ] || joinlog=build/client-test.log
    pgrep -f "Xvfb $SECOND_DISPLAY" >/dev/null || { Xvfb $SECOND_DISPLAY -screen 0 1280x720x24 >/dev/null 2>&1 & sleep 1; }
    mkdir -p run-2 build
    [ -e run-2/options.txt ] || cp run/options.txt run-2/options.txt 2>/dev/null
    [ -d run-2/config ] || cp -r run/config run-2/config 2>/dev/null
    : > "$SECOND_LOG"
    # The server's log keeps the last join's line: a rejoin waits for a new one (n1211w-idea from join-on-moving-deck).
    joins_before=$(wc -l < "$joinlog" 2>/dev/null || echo 0)
    DISPLAY=$SECOND_DISPLAY nohup ./gradlew runClient -PjoinServer="127.0.0.1:$(join_port)" -PclientUser="$name" -PclientDir=run-2 -PclientSize=1280x720 $RECORD >> "$SECOND_LOG" 2>&1 &
    await "$joinlog" "$name joined the game" 200 second_pid "$joins_before" && echo "$name in the ${lan:+LAN }game after ${SECONDS}s"
    ;;
"second cmd")
    mkdir -p run-2/debug
    printf '%s\n' "${3:?a command}" >> run-2/debug/commands.txt
    for _ in $(seq 1 50); do [ -e run-2/debug/commands.txt ] || exit 0; sleep 0.1; done
    echo "the second client took no command: is it running, and in the server?" >&2; exit 1
    ;;
"second shot")
    mkdir -p build/client-shots
    DISPLAY=$SECOND_DISPLAY import -window root "build/client-shots/${3:?a name}.png" && echo "build/client-shots/$3.png"
    ;;
"second stall")
    p=$(second_pid)
    [ -n "$p" ] || { echo "no second client: mp.sh second start first" >&2; exit 1; }
    exec python3 tools/client-test/stall.py "$p" "${3:?how many ms}"
    ;;
"second stop")
    p=$(second_pid)
    [ -n "$p" ] || { echo "not running"; exit 0; }
    kill "$p"
    for _ in $(seq 1 60); do kill -0 "$p" 2>/dev/null || { echo "stopped"; exit 0; }; sleep 0.5; done
    kill -9 "$p"; echo "killed"
    ;;
"lag "*)
    case "${2:-}" in
    "")
        p=$(lag_pid)
        if [ -n "$p" ]; then echo "lag on: $(tail -n 1 "$LAG_LOG" 2>/dev/null) (pid $p)"; else echo "lag off"; fi
        ;;
    off)
        p=$(lag_pid)
        [ -n "$p" ] || { echo "lag off"; exit 0; }
        kill $p && echo "lag off (a player joined through it is cut off: rejoin)"
        ;;
    *[!0-9]*) echo "lag MS [JITTER], lag off, or lag" >&2; exit 2 ;;
    *)
        p=$(lag_pid)
        [ -z "$p" ] || kill $p
        mkdir -p build
        : > "$LAG_LOG"
        nohup python3 -I tools/client-test/lagproxy.py "$LAG_PORT" "$(game_port)" "$2" "${3:-0}" >> "$LAG_LOG" 2>&1 &
        for _ in $(seq 1 20); do grep -q '^lagproxy: localhost' "$LAG_LOG" && break; sleep 0.1; done
        tail -n 1 "$LAG_LOG"
        echo "join and second start go through it; a player already in must rejoin"
        ;;
    esac
    ;;
lan|"lan "*)
    port=${2:-25580}
    case "$port" in *[!0-9]*|"") echo "lan [PORT]" >&2; exit 2 ;; esac
    [ -z "$(server_pid)" ] || { echo "this checkout's dedicated server runs: mp.sh server stop first" >&2; exit 1; }
    out=$($QUICK cmd "/publish true survival $port") || { echo "$out" >&2; echo "is the test client in a world (quick.sh start)?" >&2; exit 1; }
    echo "$out" | grep -a "hosted on port\|already" | head -2
    grep -aq 'void_reclaimer.lanOffline: this world' build/client-test.log ||
        echo "warning: the host did not start with -PlanOffline (debug/LanOffline): a test client joining meets \"Invalid session\"" >&2
    mkdir -p build && echo "$port" > "$LAN_FILE"
    [ -n "$(lan_port)" ] && echo "LAN game open on localhost:$port: second start and lag aim at it" || { echo "nothing listens on $port" >&2; exit 1; }
    ;;
check-pick*)
    shift
    exec python3 -I tools/client-test/check_pick.py "$@"
    ;;
check-held-loop*)
    shift
    exec python3 -I tools/client-test/check_held_loop.py "$@"
    ;;
check-held*)
    shift
    exec python3 -I tools/client-test/check_held.py "$@"
    ;;
*)
    sed -n '2,29p' "$0" | sed 's/^# \{0,1\}//'
    exit 2
    ;;
esac
