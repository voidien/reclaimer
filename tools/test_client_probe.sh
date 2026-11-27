#!/bin/bash
# tools/client-test/probe.sh against a small stand-in JVM (no game): read a static chain, a missing member, a watch that names the frame
# that changes a value, and the thread list.
set -uo pipefail
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'kill $pid 2>/dev/null; rm -rf "$work"' EXIT
mkdir -p "$work/stand"
cat > "$work/stand/Stand.java" <<'JAVA'
package stand;
public class Stand {
    public static final Stand ONE = new Stand();
    private final Inner inner = new Inner();
    public static volatile int count;
    static class Inner { double x = 1.5; String name() { return "inner"; } }
    static void theChanger() { count++; }
    public static void main(String[] a) throws Exception {
        Thread t = new Thread(() -> { while (true) { theChanger(); try { Thread.sleep(40); } catch (InterruptedException e) { return; } } }, "Render thread");
        t.setDaemon(true);
        t.start();
        System.out.println("up");
        Thread.sleep(60_000);
    }
}
JAVA
javac -d "$work/classes" "$work/stand/Stand.java" || exit 1
java -cp "$work/classes" stand.Stand > "$work/up" &
pid=$!
for i in $(seq 1 50); do grep -q up "$work/up" 2>/dev/null && break; sleep 0.1; done
fail=0
check() { if grep -qF -- "$2" <<< "$3"; then echo "ok    $1"; else echo "FAIL  $1: wanted \"$2\" in:"; echo "$3" | head -20; fail=1; fi; }
r=$(PROBE_PID=$pid tools/client-test/probe.sh read 'stand.Stand#ONE.inner.x' 'stand.Stand#ONE.inner.name' 2>&1)
check "a private field and a method down a chain" "stand.Stand#ONE.inner.x = 1.5" "$r"
check "a no-argument method is called" "stand.Stand#ONE.inner.name = inner" "$r"
r=$(PROBE_PID=$pid tools/client-test/probe.sh read 'stand.Stand#ONE.nothing' 2>&1); s=$?
check "a missing member says so" "has no field or no-argument method nothing" "$r"
[ $s -ne 0 ] && echo "ok    a failed read exits non-zero" || { echo "FAIL  a failed read exited 0"; fail=1; }
r=$(PROBE_PID=$pid tools/client-test/probe.sh watch 'stand.Stand#count' 1.5 2>&1)
check "a watch counts the changes" "stand.Stand#count changed" "$r"
check "a watch prints the thread around a change" "just BEFORE" "$r"
check "a watch names the thread's frames" "stand.Stand" "$r"
r=$(PROBE_PID=$pid tools/client-test/probe.sh threads 2>&1)
check "the thread list has the stand-in's thread" "Render thread:" "$r"
r=$(PROBE_PID=$pid tools/client-test/probe.sh watch 'stand.Stand#count' 0.2 "No such thread" 2>&1); s=$?
check "an unknown thread says so" "no thread named No such thread" "$r"
exit $fail
