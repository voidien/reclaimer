"""The LAN check of the dampener's frame pick under real lag, in one command (tools/client-test/mp.sh check-pick).

    tools/client-test/mp.sh check-pick [--lag MS] [--speed BPS] [--presses N] [--keep]

It starts the lag proxy (mp.sh lag MS), the dedicated server and the usual test client (Dev) through it, builds `scene orbit aboard 30`
round Dev (held on the 30-block deck), keeps that deck on its orbit (or sets it going at BPS blocks a second straight up, debug shipspeed), lets Dev go (`debug
thrusters on`, as X on foot) and backs it away looking down at the deck. At three spots, just past the frame's range edge (48 blocks),
2 s of S further out and past 64 aimed away (deep space), it presses the dampener key (Ctrl+Z) N times, and reads `debug
speedcheck Dev` before each press and 3 s after it, with `debug flight`'s frame line. It prints each press's pull backs (vanilla's and the
mod's own speed check), a PASS or WARN line (WARN on any pull back within 3 s of a press, or a press that could not be read) and a screenshot
per press (build/client-shots/pick-*.png). It stops all it started unless --keep.

Built from dampener-frame-pick's LAN check (pick_lan.py, 2026-12-12), for any later change to flight frames (n1212c-idea-mp-check-pick).
Run it as a whole-machine heavy job: VR_HEAVY_WHOLE=1 tools/heavy.sh tools/client-test/mp.sh check-pick
The parsing and the PASS/WARN rule are pure (tools/test_check_pick.py).
"""
import argparse
import os
import re
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import check_held  # noqa: E402 (beside this file: its speed check parser, rcon and mp.sh runner)

ROOT, MP, QUICK = check_held.ROOT, check_held.MP, check_held.QUICK
PLAYER = 'Dev'
# How long after a press its pull backs are read: the key's frame change reaches the server within a lagged round trip.
WINDOW_S = 3.0
# Where the presses are made, after pick_lan.py: the server drops the frame at 48 blocks while the lagging client may still hold it; then a
# little further out (pick_lan.py's 56, the key's reach on dampener-frame-pick, is timed here: no readout gives the distance to a vessel once
# its frame has dropped); past 64 there is no vessel to pick.
SPOTS = (('just past 48, aimed at the deck', 48.0, 'edge'),
         ('2 s of S past the edge, aimed at the deck', 2.0, 'further'),
         ('past 64, aimed away (deep space)', 64.0, 'away'))
# ShipFrame.describe: "no ship's frame; Sable counts ..." (a framed line ends "... as on no ship" too, so the whole phrase).
NO_FRAME = "no ship's frame"


def distance(text):
    """The distance `debug flight` gives to the frame's vessel ("N blocks away"), or None when it names none."""
    match = re.search(r'([\d.]+) blocks away', text)
    return float(match.group(1)) if match else None


def frame_line(text):
    """`debug flight`'s lines on the frame (the ship's frame or the frame of a vessel), joined; its first line when it has none."""
    lines = [line.strip() for line in text.splitlines() if "ship's frame" in line or 'the frame of' in line]
    if lines:
        return ' | '.join(lines)
    first = text.strip().splitlines()
    return first[0] if first else '(no reply)'


def verdict(windows):
    """PASS when no press had a pull back of any kind within its window, else WARN naming the presses that had one. A press that could
    not be read (None) is a WARN too: no number is no pass."""
    if not windows:
        return 'WARN: no press was read'
    bad = [i + 1 for i, w in enumerate(windows) if w is None or w['vanilla'] > 0 or w['pulled'] > 0]
    if not bad:
        return 'PASS: no pull back within %g s of any of the %d presses' % (WINDOW_S, len(windows))
    return 'WARN: a pull back (or no reading) within %g s of press %s (of %d)' % (WINDOW_S, ', '.join(map(str, bad)), len(windows))


# ---- the run (not pure) ----

def rcon(command):
    return check_held.rcon(command)


def flight():
    return rcon('/void_reclaimer debug flight %s' % PLAYER)


def speedcheck():
    return check_held.parse_speedcheck(rcon('/void_reclaimer debug speedcheck %s' % PLAYER))


def quick(*args):
    result = subprocess.run([QUICK, *args], cwd=ROOT, text=True, capture_output=True)
    return (result.stdout + result.stderr).strip()


def back_to(target, step):
    """Hold S in STEP-second bursts until the frame's vessel is TARGET blocks off, or the frame is gone; the distance then (None: gone)."""
    last = None
    for _ in range(60):
        d = distance(flight())
        if d is None:
            print('  no frame (%s), short of %g blocks' % ('it dropped %.1f blocks off' % last if last is not None else 'none to back off from', target), flush=True)
            return None
        if d >= target:
            print('  %.1f blocks off' % d, flush=True)
            return d
        last = d
        quick('key', 's', str(step))
        time.sleep(0.6)
    return distance(flight())


def press(n, label):
    before = speedcheck()
    rcon('/void_reclaimer debug record mark check-pick press %d' % n)
    quick('key', 'ctrl+z')
    time.sleep(WINDOW_S)
    after = speedcheck()
    shot = quick('shot', 'pick-%d-%s' % (n, re.sub(r'\W+', '-', label)[:20]))
    if before is None or after is None:
        print('  press %d (%s): no speed check reading' % (n, label), flush=True)
        return None
    w = check_held.window(before, after)
    print('  press %d (%s): in %g s %d vanilla pull backs, %d by the mod\'s speed check; frame now: %s%s'
          % (n, label, WINDOW_S, w['vanilla'], w['pulled'], frame_line(flight()), '; shot ' + shot.splitlines()[-1] if shot else ''),
          flush=True)
    if w['vanilla'] > 0 and after['last_vanilla']:
        print('    last vanilla pull back: ' + after['last_vanilla'])
    return w


def build_parser():
    parser = argparse.ArgumentParser(prog='mp.sh check-pick', description=__doc__.split('\n')[0])
    parser.add_argument('--lag', type=int, default=150, help='ms each way (mp.sh lag), default 150')
    parser.add_argument('--speed', type=float, default=0.0, help='also set the deck going at BPS straight up (debug shipspeed); 0, the default, keeps its orbit, so a let-go body backs off it at its own pace')
    parser.add_argument('--presses', type=int, default=2, help='presses of the dampener key at each of the 3 spots, default 2')
    parser.add_argument('--keep', action='store_true', help='leave the server, client and lag running')
    return parser


def main(argv=None):
    args = build_parser().parse_args(argv)
    windows = []
    try:
        check_held.mp('lag', str(args.lag))
        check_held.mp('server', 'start')
        check_held.mp('join')
        rcon('/op %s' % PLAYER)
        time.sleep(5.0)
        rcon('/execute as %s at %s run void_reclaimer scene orbit aboard 30' % (PLAYER, PLAYER))
        held = None
        for _ in range(45):
            held = check_held.held_by(rcon('/void_reclaimer debug held %s' % PLAYER))
            if held:
                break
            time.sleep(1.0)
        if not held:
            print('%s is not held on the deck after 45 s' % PLAYER)
            print(verdict([]))
            return 1
        print('held by %s' % held, flush=True)
        if args.speed > 0:
            print(rcon('/execute as %s at %s run void_reclaimer debug shipspeed 0 %g 0' % (PLAYER, PLAYER, args.speed)).strip().splitlines()[:1])
        quick('look', '0', '180')
        time.sleep(3.0)
        rcon('/execute as %s at %s run void_reclaimer debug thrusters on' % (PLAYER, PLAYER))
        time.sleep(2.0)
        print('let go: %s' % frame_line(flight()), flush=True)
        n = 0
        for label, target, kind in SPOTS:
            if kind == 'edge':
                back_to(target - 4.0, 0.4)
                # creep to the edge: the server drops the frame at 48 while the lagging client may still hold it
                for _ in range(20):
                    if NO_FRAME in frame_line(flight()):
                        break
                    quick('key', 's', '0.2')
                    time.sleep(0.5)
            elif kind == 'further':
                # No readout gives the distance to a vessel once its frame has dropped, so this spot is timed, not measured.
                quick('key', 's', str(target))
                time.sleep(0.5)
            else:
                for _ in range(40):
                    if NO_FRAME in frame_line(flight()):
                        break
                    quick('key', 's', '0.4')
                    time.sleep(0.6)
                quick('look', '0', '-180')
                time.sleep(1.0)
            print('%s: %s' % (label, frame_line(flight())), flush=True)
            for _ in range(args.presses):
                n += 1
                windows.append(press(n, label))
                time.sleep(2.0)
        print(rcon('/void_reclaimer debug speedcheck %s' % PLAYER).strip())
        print(verdict(windows))
        return 0 if windows and all(w is not None for w in windows) else 1
    finally:
        if not args.keep:
            subprocess.run([QUICK, 'stop'], cwd=ROOT, capture_output=True)
            subprocess.run([MP, 'server', 'stop'], cwd=ROOT, capture_output=True)
            subprocess.run([MP, 'lag', 'off'], cwd=ROOT, capture_output=True)


if __name__ == '__main__':
    sys.exit(main())
