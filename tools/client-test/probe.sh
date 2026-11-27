#!/bin/bash
# A read-only look inside the running test client, for a fault only a live client shows (n1127a-client-probe-tool; the agent that found
# replay finding 69's storm). It loads tools/client-test/probe/ClientProbe.java into the client's JVM and prints what it read.
#
#   tools/client-test/probe.sh read PATH [PATH...]   the value at each path
#   tools/client-test/probe.sh watch PATH SECONDS [THREAD]
#                                                    waits for the value to change and prints what THREAD ("Render thread", the client's
#                                                    main thread) was doing just before and just after, six times, then a count of frames
#   tools/client-test/probe.sh threads               the JVM's threads and each one's top frame
#   PROBE_PID=1234 tools/client-test/probe.sh ...    another JVM than this checkout's test client
#
# A PATH is a root and steps joined by dots: the root is `mc` (the Minecraft client) or `some.package.Class#member` (a static field, or a
# static method with no arguments); a step is a field or a method with no arguments. A method is CALLED, off the game's thread: use getters.
#   tools/client-test/probe.sh read mc.player.getDeltaMovement mc.player.tickCount
#   tools/client-test/probe.sh watch mc.player.getDeltaMovement.x 3
#   tools/client-test/probe.sh read 'com.voidreclaimer.Config#HOVER_WEIGHT_FACTOR.get'
# A path with a # goes in quotes. Nothing is written into the game; a getter with a side effect is the caller's to avoid.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
[ $# -ge 1 ] || { sed -n '2,17p' "$0" | sed 's/^# \?//'; exit 2; }
case "$1" in
    read) [ $# -ge 2 ] || { echo "read wants a path" >&2; exit 2; } ;;
    watch) [ $# -ge 3 ] || { echo "watch wants a path and seconds" >&2; exit 2; } ;;
    threads) ;;
    *) echo "unknown mode $1: read, watch or threads" >&2; exit 2 ;;
esac
pid=${PROBE_PID:-$(ps -eo pid,args | grep "java -Dfml.modFolders" | grep -F "$ROOT/build/" | grep -E "clientRunVmArgs" | grep -v grep | awk '{print $1}' | head -1)}
[ -n "$pid" ] || { echo "no test client of this checkout is running: tools/client-test/quick.sh start, or PROBE_PID=..." >&2; exit 1; }

# The agent class is named after its source's hash: a JVM keeps an agent class once loaded, so an edited probe needs a new name.
hash=$(sha1sum "$HERE/probe/ClientProbe.java" | cut -c1-10)
work=${TMPDIR:-/tmp}/vr-client-probe-$(id -u)/$hash
jar=$work/probe.jar
if [ ! -f "$jar" ]; then
    mkdir -p "$work/src" "$work/classes"
    sed "s/ClientProbe/ClientProbe_$hash/g" "$HERE/probe/ClientProbe.java" > "$work/src/ClientProbe_$hash.java"
    cp "$HERE/probe/Attach.java" "$work/src/"
    javac -d "$work/classes" "$work/src/ClientProbe_$hash.java"
    javac --add-modules jdk.attach -d "$work/attach" "$work/src/Attach.java"
    printf 'Agent-Class: ClientProbe_%s\n' "$hash" > "$work/manifest"
    jar cfm "$jar.tmp" "$work/manifest" -C "$work/classes" . && mv "$jar.tmp" "$jar"
fi
out=$(mktemp "$work/out.XXXXXX")
trap 'rm -f "$out"' EXIT
args=$out
for word in "$@"; do args+=$'\t'$word; done
java --add-modules jdk.attach -cp "$work/attach" Attach "$pid" "$jar" "$args"
# agentmain returns before loadAgent does, so the file is whole here.
grep -q '^probe: done$' "$out" || { cat "$out"; echo "the probe did not finish" >&2; exit 1; }
grep -v '^probe: done$' "$out"
! grep -q '^probe: \|could not be read' "$out" || exit 1
