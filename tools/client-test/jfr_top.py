#!/usr/bin/env python3
"""Our hottest methods in a JFR recording, with their callers (n1202b-client-jfr-tool).

Reads the text of `jfr print --events jdk.ExecutionSample --stack-depth 64 FILE` on stdin (tools/client-test/jfr.sh pipes it in) and prints:

    samples 4210 (ours on the stack 1312, 31.2%)
     self%  total%  method
      6.1%   12.4%  com.voidreclaimer.space.hold.HeldBodyTicker.sweep(Level, AABB)
                      41%  com.voidreclaimer.space.hold.HeldBodyTicker.tick(Player) line: 88
                      ...
    no frame of ours: 2898 of 4210 samples (68.8%)
    cut at 64 frames: 310 samples (their outer frames are missing: an outer method's total% reads low, and ...)

"self" is a sample whose topmost frame of ours is this method (whatever vanilla or library code runs above it counts as its own cost);
"total" is a sample with this method anywhere on its stack, counted once a sample. Under each method, its three most common callers: the
frame just below its topmost appearance, ours or not, with its line. Frames of the same class and method name as it are passed over, whatever
their parameters: a call to itself, or a generic bridge overload (`renderRecursively(PoseStack, GeoAnimatable, ...)` above
`renderRecursively(PoseStack, BodyAnimatable, ...)`), which would say nothing. A frame is ours when its class is in com.voidreclaimer, or when it is a
mixin handler of ours (a method named ...$void_reclaimer$... inside a vanilla class).

JFR keeps at most 64 frames of a stack (its default stackdepth); a deeper one ends in `...` and its outermost frames are lost for good, so
the report counts those samples on a line of their own when there are any.

    python3 tools/client-test/jfr_top.py [TOP] [--thread NAME] < print.txt
"""
import re
import sys
from collections import Counter

OURS_PACKAGE = 'com.voidreclaimer.'
OURS_MIXIN = '$void_reclaimer$'
LINE = re.compile(r'\s+line:\s*-?\d+.*$')


def is_ours(frame):
    return frame.startswith(OURS_PACKAGE) or OURS_MIXIN in frame


def method_of(frame):
    """A frame without its line: `a.B.m(int) line: 12` is `a.B.m(int)`."""
    return LINE.sub('', frame).strip()


def name_of(frame):
    """A frame's class and method name without its parameters: `a.B.m(int) line: 12` is `a.B.m`."""
    return method_of(frame).split('(', 1)[0]


def parse(text):
    """Every jdk.ExecutionSample in `jfr print` text, as (thread name, frames top first, cut). A truncated stack's `...` line is no frame;
    it marks the sample as cut (its outermost frames were not recorded)."""
    samples = []
    thread, frames, in_stack, cut = '', None, False, False
    for raw in text.splitlines():
        line = raw.strip()
        if line.startswith('jdk.ExecutionSample'):
            thread, frames, in_stack, cut = '', [], False, False
        elif frames is None:
            continue
        elif line.startswith('sampledThread'):
            match = re.match(r'sampledThread\s*=\s*"(.*)"', line)
            thread = match.group(1) if match else line.split('=', 1)[1].strip()
        elif line.startswith('stackTrace'):
            in_stack = not line.endswith('null')
        elif in_stack and line == ']':
            in_stack = False
        elif in_stack and line == '...':
            cut = True
        elif in_stack and line:
            frames.append(line)
        elif line == '}':
            samples.append((thread, frames, cut))
            frames = None
    return samples


def rank(samples, top=20, thread=None):
    """The report's numbers: (total samples, samples with no frame of ours, rows of (method, self, total, [(caller, count)] three at most),
    samples whose stack was cut)."""
    if thread:
        samples = [s for s in samples if s[0] == thread]
    self_count, total_count, callers = Counter(), Counter(), {}
    none_ours = 0
    cut = sum(1 for s in samples if s[2])
    for _, frames, _ in samples:
        first = next((i for i, f in enumerate(frames) if is_ours(f)), None)
        if first is None:
            none_ours += 1
            continue
        method = method_of(frames[first])
        self_count[method] += 1
        for m in {method_of(f) for f in frames if is_ours(f)}:
            total_count[m] += 1
            if m not in callers:
                callers[m] = Counter()
        # The caller of each of our methods at its topmost appearance: the next frame down.
        seen = set()
        for i, f in enumerate(frames):
            if not is_ours(f):
                continue
            m = method_of(f)
            if m in seen:
                continue
            seen.add(m)
            below = i + 1
            name = name_of(f)
            while below < len(frames) and name_of(frames[below]) == name:
                below += 1  # a call to itself or through its bridge overload: its caller is the first frame of another name
            callers[m][frames[below] if below < len(frames) else '(bottom of the recorded stack)'] += 1
    order = sorted(total_count, key=lambda m: (-self_count[m], -total_count[m], m))[:top]
    rows = [(m, self_count[m], total_count[m], callers[m].most_common(3)) for m in order]
    return len(samples), none_ours, rows, cut


def report(text, top=20, thread=None):
    total, none_ours, rows, cut = rank(parse(text), top, thread)
    where = ' on thread "%s"' % thread if thread else ''
    if total == 0:
        return 'no execution samples%s in the recording' % where
    pct = lambda n, of=total: '%.1f%%' % (100.0 * n / of) if of else '0.0%'
    out = ['samples %d%s (ours on the stack %d, %s)' % (total, where, total - none_ours, pct(total - none_ours))]
    if rows:
        out.append('  self%  total%  method')
    for method, own, whole, top_callers in rows:
        out.append('%7s %7s  %s' % (pct(own), pct(whole), method))
        for caller, n in top_callers:
            out.append('                    %3d%%  %s' % (round(100.0 * n / whole), caller))
    out.append('no frame of ours: %d of %d samples (%s)' % (none_ours, total, pct(none_ours)))
    if cut:
        out.append('cut at 64 frames: %d samples (their outer frames are missing: an outer method\'s total%% reads low, and a sample '
                   'counted as no frame of ours may have had one)' % cut)
    return '\n'.join(out)


def main(argv):
    top, thread, args = 20, None, list(argv)
    while args:
        arg = args.pop(0)
        if arg == '--thread' and args:
            thread = args.pop(0)
        elif arg.isdigit() and int(arg) > 0:
            top = int(arg)
        else:
            print('usage: jfr_top.py [TOP] [--thread NAME] < jfr-print.txt', file=sys.stderr)
            return 2
    print(report(sys.stdin.read(), top, thread))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
