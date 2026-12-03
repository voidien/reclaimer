#!/usr/bin/env bash
# Record the running test client with Java Flight Recorder and print our hottest methods with their callers (n1202b-client-jfr-tool).
#
#   tools/client-test/jfr.sh SECONDS [TOP] [THREAD]
#
# SECONDS (1 to 600) of the `profile` settings on this checkout's test client (tools/client-test/quick.sh start), then the TOP (20) methods of
# com.voidreclaimer by samples, each with its three most common callers (tools/client-test/jfr_top.py says how they are counted). THREAD keeps
# one thread's samples: "Render thread" for the client's frames, "Server thread" for the integrated server's ticks. The recording stays in
# build/client-jfr/ and its path is printed, to open in JDK Mission Control for what this summary leaves out.
#
# It reads only: jcmd attaches to the client JVM and starts a recording that stops by itself; the game's state, saves and timing are not
# touched (the profile settings cost the JVM a percent or two while they record, nothing before or after). No heavy-job lock is taken.
set -u
cd "$(dirname "$0")/../.."
ROOT=$PWD

usage() { echo "usage: tools/client-test/jfr.sh SECONDS [TOP] [THREAD]   (SECONDS 1 to 600, TOP 1 or more)" >&2; exit 2; }
SECS=${1:-}
TOP=${2:-20}
THREAD=${3:-}
[[ "$SECS" =~ ^[0-9]+$ ]] && [ "$SECS" -ge 1 ] && [ "$SECS" -le 600 ] || usage
[[ "$TOP" =~ ^[0-9]+$ ]] && [ "$TOP" -ge 1 ] || usage

# The same match as quick.sh's pid() and other(): this checkout's test client, and any other checkout's.
pid() { ps -eo pid,args | grep "java -Dfml.modFolders" | grep -F "$ROOT/build/" | grep -E "clientRunVmArgs" | grep -v grep | awk '{print $1}'; }
other() { ps -eo pid,args | grep "java -Dfml.modFolders" | grep -E "clientRunVmArgs" | grep -v grep | grep -vF "$ROOT/build/" | sed -E 's/^ *([0-9]+) .*@(.*)\/build\/moddev\/clientRunVmArgs.*/\1 in \2/' | head -1; }

PID=$(pid | head -1)
if [ -z "$PID" ]; then
    elsewhere=$(other)
    if [ -n "$elsewhere" ]; then
        echo "no test client runs from this checkout; one runs as pid $elsewhere: run this script from that checkout" >&2
    else
        echo "no test client runs: start one with tools/client-test/quick.sh start" >&2
    fi
    exit 1
fi

# jcmd and jfr from the client JVM's own home, so the tools match its version; then the PATH. jfr is not on the PATH on the Omen.
tool() {
    local home
    home=$(dirname "$(readlink "/proc/$PID/exe" 2>/dev/null)" 2>/dev/null)
    if [ -n "$home" ] && [ -x "$home/$1" ]; then echo "$home/$1"; return; fi
    command -v "$1" 2>/dev/null
}
JCMD=$(tool jcmd)
JFR=$(tool jfr)
[ -n "$JCMD" ] || { echo "jcmd not found beside the client's java ($(readlink "/proc/$PID/exe" 2>/dev/null)) or on the PATH" >&2; exit 1; }
[ -n "$JFR" ] || { echo "jfr not found beside the client's java ($(readlink "/proc/$PID/exe" 2>/dev/null)) or on the PATH" >&2; exit 1; }

mkdir -p build/client-jfr
OUT="$ROOT/build/client-jfr/$(date +%Y%m%d-%H%M%S).jfr"
NAME="vrjfr$$"
"$JCMD" "$PID" JFR.start name="$NAME" settings=profile duration="${SECS}s" filename="$OUT" >/dev/null || {
    echo "jcmd could not start a recording in pid $PID" >&2; exit 1; }
echo "recording $SECS s of pid $PID into $OUT" >&2

# The file appears when the recording stops; then wait for its size to hold still.
sleep "$SECS"
size=-1
for _ in $(seq 1 120); do
    if [ -s "$OUT" ]; then
        now=$(stat -c %s "$OUT")
        [ "$now" = "$size" ] && break
        size=$now
    fi
    sleep 0.5
done
if [ ! -s "$OUT" ]; then
    "$JCMD" "$PID" JFR.stop name="$NAME" >/dev/null 2>&1
    echo "no recording appeared at $OUT within a minute of its end" >&2
    exit 1
fi

if [ -n "$THREAD" ]; then
    "$JFR" print --events jdk.ExecutionSample --stack-depth 64 "$OUT" | python3 tools/client-test/jfr_top.py "$TOP" --thread "$THREAD"
else
    "$JFR" print --events jdk.ExecutionSample --stack-depth 64 "$OUT" | python3 tools/client-test/jfr_top.py "$TOP"
fi
echo "recording: $OUT (open it in JDK Mission Control for the whole picture)"
