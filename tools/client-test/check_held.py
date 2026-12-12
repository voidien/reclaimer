"""One multiplayer check of a held player let go from a fast deck under real lag (tools/client-test/mp.sh check-held).

    tools/client-test/mp.sh check-held [--lag MS] [--letgos N] [--speed BPS] [--spin DEG] [--how thrusters|release] [--lan] [--keep]

It starts the lag proxy (mp.sh lag MS), the dedicated server, the usual test client (Dev) and the second (Tester2) through it, then N
times: builds `scene orbit aboard` round Tester2 (held on the 30-block deck), sets that deck going at BPS blocks a second (debug shipspeed,
straight up; 0 keeps the orbit's own ~16 b/s), lets Tester2 go (`debug thrusters on`, as X on foot; `release`: `debug hold Tester2
release`), and reads `debug speedcheck Tester2` before and 2 s after, and the server's log over the same span (its "moved too quickly"
lines for Tester2, a check on the counter: a disagreement is printed and the line counts against a PASS). It prints each let-go's pull backs, the totals, the last vanilla pull
back, a PASS or WARN line (WARN on any pull back within 2 s of a let-go: vanilla's, held or not, or the mod's own speed check), and where the
recorders wrote (mp.sh starts every game recording; the server's `debug record start` and Tester2's `/vrclient record start` are
sent too, for VR_MP_RECORD=0). It stops all it started unless --keep. --lan plays it in a LAN game: Dev hosts its world (mp.sh lan) and
Tester2 joins it through the lag, the host's chat standing in for the server's console.

Run it as a whole-machine heavy job: VR_HEAVY_WHOLE=1 tools/heavy.sh tools/client-test/mp.sh check-held
The parsing and the PASS/WARN rule are pure (tools/test_check_held.py).
"""
import argparse
import os
import re
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
MP = os.path.join(HERE, 'mp.sh')
QUICK = os.path.join(HERE, 'quick.sh')
RCON_PORT, RCON_PASSWORD = 25575, 'vrtest'
DECK_PLAYER, WATCHER = 'Tester2', 'Dev'
# How long after a let-go its pull backs are read: 2 s, SpeedCheckStats.NEAR_LET_GO_TICKS.
WINDOW_S = 2.0

_HEAD = re.compile(r'Speed check for (\S+) \(since login or respawn\): (\d+) checks?, (\d+) pulled back')
_VANILLA = re.compile(r'vanilla pull backs: (\d+) \((\d+) moved too quickly, (\d+) moved wrongly; (\d+) held, (\d+) within \d+ ticks of a let-go\)')
_LAST_VANILLA = re.compile(r'last vanilla pull back: (.*)')
# The server's log: the dedicated server's (mp.sh's SERVER_LOG), or the LAN host's (quick.sh's LOG).
SERVER_LOG, LAN_LOG = 'build/mp-server.log', 'build/client-test.log'


def log_pullbacks(text, player):
    """Vanilla's own warnings for PLAYER in a stretch of the server's log: too_quick (each is a pull back) and wrongly ("moved wrongly" is
    also written for a move it then lets stand, so it is shown, never judged)."""
    name = re.escape(player)
    return {'too_quick': len(re.findall(r'\b%s moved too quickly!' % name, text)),
            'wrongly': len(re.findall(r'\b%s moved wrongly!' % name, text))}


def log_size():
    try:
        return os.path.getsize(os.path.join(ROOT, LAN_LOG if LAN['on'] else SERVER_LOG))
    except OSError:
        return 0


def log_since(offset):
    """The server's log from OFFSET on (all of it when the file is now shorter: a new one)."""
    try:
        with open(os.path.join(ROOT, LAN_LOG if LAN['on'] else SERVER_LOG), 'rb') as f:
            f.seek(offset if offset <= os.fstat(f.fileno()).st_size else 0)
            return f.read().decode('utf-8', 'replace')
    except OSError:
        return ''


def parse_speedcheck(text):
    """`debug speedcheck PLAYER`'s reply as numbers: checks, pulled (the mod's own pull backs), vanilla, too_quick, wrongly, held,
    near (within 40 ticks of a let-go), last_vanilla (its line, or None). None when the reply is not a speed check's (an error)."""
    head = _HEAD.search(text)
    if not head:
        return None
    out = {'player': head.group(1), 'checks': int(head.group(2)), 'pulled': int(head.group(3)),
           'vanilla': 0, 'too_quick': 0, 'wrongly': 0, 'held': 0, 'near': 0, 'last_vanilla': None}
    vanilla = _VANILLA.search(text)
    if vanilla:
        for key, value in zip(('vanilla', 'too_quick', 'wrongly', 'held', 'near'), vanilla.groups()):
            out[key] = int(value)
    last = _LAST_VANILLA.search(text)
    if last:
        out['last_vanilla'] = last.group(1).strip()
    return out


def window(before, after):
    """The pull backs between two readings round one let-go: vanilla's (all, held, near a let-go) and the mod's own."""
    return {key: after[key] - before[key] for key in ('vanilla', 'held', 'near', 'pulled')}


def verdict(windows):
    """PASS when no let-go's window had a pull back of any kind, else WARN naming how many let-gos had one. A window missing (a reading
    failed) is a WARN too: no number is no pass."""
    if not windows:
        return 'WARN: no let-go was read'
    bad = [i + 1 for i, w in enumerate(windows) if w is None or w['vanilla'] > 0 or w['pulled'] > 0 or w.get('log', 0) > 0]
    if not bad:
        return 'PASS: no pull back within 2 s of any of the %d let-gos' % len(windows)
    return 'WARN: a pull back within 2 s of let-go %s (of %d)' % (', '.join(map(str, bad)), len(windows))


def held_by(text):
    """The frame named by `debug held`'s first line ("NAME: held by SHIP, face ..."), or None when not held."""
    match = re.search(r': held by (.+?), face ', text)
    return match.group(1) if match else None


def record_dir(text):
    """The folder `debug record start` or `status` names (a path ending in playtest/<stamp>), or None."""
    match = re.search(r'(\S*playtest[/\\][\w.-]+)', text)
    return match.group(1).rstrip('.,;:)') if match else None


# ---- the run (not pure) ----

DIGEST_LEADS = ('- let-go grace:', '- left:')


def report_digest(report):
    """The lines of a playtest_report.py report that a lag check reads first: each player's heading with its let-go grace line and its
    leaves line, each with the indented lines under it (the refused ones beside their pull backs; each kick with its text). A player
    with neither is left out; no player with either gives an empty list."""
    out, name, lead = [], None, False
    for line in report.splitlines():
        if line.startswith('### '):
            name, lead = line, False
        elif line.startswith('#'):
            name, lead = None, False
        elif name is not None and line.startswith(DIGEST_LEADS):
            if name:
                out.append(name)
                name = ''
            out.append(line)
            lead = True
        elif lead and line.startswith('  '):
            out.append(line)
        else:
            lead = False
    return out


# --lan: the usual test client (Dev) hosts its world opened to LAN (mp.sh lan), and its chat stands in for the server's console.
LAN = {'on': False}


def rcon(command):
    if LAN['on']:
        result = subprocess.run([QUICK, 'cmd', command], cwd=ROOT, text=True, capture_output=True)
        return result.stdout + result.stderr
    sys.path.insert(0, HERE)
    import rcon as client  # noqa: E402 (rcon.py beside this file)
    try:
        return client.run(RCON_PORT, RCON_PASSWORD, command)
    except (OSError, PermissionError) as e:
        return 'rcon failed: %s' % e


def as_deck(command):
    return rcon('/execute as %s at %s run void_reclaimer %s' % (DECK_PLAYER, DECK_PLAYER, command))


def mp(*args, check=True):
    result = subprocess.run([MP, *args], cwd=ROOT, text=True, capture_output=True)
    out = (result.stdout + result.stderr).strip()
    print('  mp.sh %s: %s' % (' '.join(args), out.splitlines()[-1] if out else '(no output)'), flush=True)
    if check and result.returncode != 0:
        raise SystemExit('mp.sh %s failed:\n%s' % (' '.join(args), out))
    return out


def wait_held(seconds):
    end = time.time() + seconds
    while time.time() < end:
        frame = held_by(rcon('/void_reclaimer debug held %s' % DECK_PLAYER))
        if frame:
            return frame
        time.sleep(1.0)
    return None


def speedcheck():
    return parse_speedcheck(rcon('/void_reclaimer debug speedcheck %s' % DECK_PLAYER))


def one_letgo(i, args):
    print('Let-go %d:' % i, flush=True)
    as_deck('scene orbit aboard 30')
    frame = wait_held(45)
    if not frame:
        print('  %s is not held on the deck after 45 s: %s' % (DECK_PLAYER, rcon('/void_reclaimer debug held %s' % DECK_PLAYER).splitlines()[:2]))
        return None
    if i == 1:
        rcon('/execute in void_reclaimer:deep_space run teleport %s %s' % (WATCHER, DECK_PLAYER))
    if args.speed > 0:
        print('  ' + as_deck('debug shipspeed 0 %g 0' % args.speed).strip().splitlines()[0])
    if args.spin:
        # A turning deck: its carry runs along an arc, not the straight line the let-go grace reads (held-release-grace-tight's review).
        print('  ' + as_deck('debug shipspin 0 %g 0' % args.spin).strip().splitlines()[0])
    time.sleep(3.0)  # the client rides the deck at its speed a while, as a player would
    offset = log_size()
    before = speedcheck()
    rcon('/void_reclaimer debug record mark check-held let-go %d' % i)
    if args.how == 'release':
        rcon('/void_reclaimer debug hold %s release' % DECK_PLAYER)
    else:
        as_deck('debug thrusters on')
    time.sleep(WINDOW_S)
    after = speedcheck()
    still = held_by(rcon('/void_reclaimer debug held %s' % DECK_PLAYER))
    if before is None or after is None:
        print('  no speed check reading')
        return None
    w = window(before, after)
    logged = log_pullbacks(log_since(offset), DECK_PLAYER)
    w['log'] = logged['too_quick']
    print('  held by %s, let go (%s)%s; in 2 s: %d vanilla pull backs (%d held, %d near the let-go), %d by the mod\'s speed check'
          % (frame, args.how, '' if not still else ', but held again by ' + still, w['vanilla'], w['held'], w['near'], w['pulled']), flush=True)
    if w['vanilla'] > 0 and after['last_vanilla']:
        print('  last vanilla pull back: ' + after['last_vanilla'])
    if logged['too_quick'] != after['too_quick'] - before['too_quick'] or logged['wrongly']:
        print('  the server\'s log in that span: %d "moved too quickly", %d "moved wrongly" for %s; the counter: %d too quick, %d wrongly'
              % (logged['too_quick'], logged['wrongly'], DECK_PLAYER, after['too_quick'] - before['too_quick'], after['wrongly'] - before['wrongly']),
              flush=True)
    as_deck('debug thrusters off')
    return w


def build_parser():
    parser = argparse.ArgumentParser(prog='mp.sh check-held', description=__doc__.split('\n')[0])
    parser.add_argument('--lag', type=int, default=150, help='ms each way (mp.sh lag), default 150')
    parser.add_argument('--letgos', type=int, default=3, help='how many let-gos, default 3')
    parser.add_argument('--speed', type=float, default=60.0, help='the deck\'s speed in b/s, straight up (debug shipspeed); 0 keeps its orbit')
    parser.add_argument('--spin', type=float, default=0.0, help='also turn the deck at DEG a second about the world\'s up (debug shipspin); 0, the default, does not')
    parser.add_argument('--how', choices=('thrusters', 'release'), default='thrusters', help='let go by the thruster switch (X), or debug hold release')
    parser.add_argument('--lan', action='store_true', help='a LAN game instead of the dedicated server: Dev hosts its world (mp.sh lan), Tester2 joins it through the lag')
    parser.add_argument('--keep', action='store_true', help='leave the server, clients and lag running')
    return parser


def main(argv=None):
    args = build_parser().parse_args(argv)

    print('check-held%s: lag %d ms, %d let-gos, deck at %s%s, let go by %s' % (' (LAN)' if args.lan else '', args.lag, args.letgos,
          '%g b/s' % args.speed if args.speed > 0 else 'its orbit', ', turning %g°/s' % args.spin if args.spin else '', args.how), flush=True)
    LAN['on'] = args.lan
    if not args.lan:
        mp('lag', str(args.lag))
    windows = []
    server_dir = None
    try:
        if args.lan:
            # The host plays its own world with no lag; the lag proxy stands between it and Tester2 only.
            subprocess.run([QUICK, 'start'], cwd=ROOT, env=dict(os.environ, VR_RECORD='1'), check=True)
            mp('lan')
            mp('lag', str(args.lag))
        else:
            mp('server', 'start')
            mp('join')
        mp('second', 'start', DECK_PLAYER)
        rec = rcon('/void_reclaimer debug record start')
        mp('second', 'cmd', '/vrclient record start', check=False)
        time.sleep(3.0)
        for i in range(1, args.letgos + 1):
            windows.append(one_letgo(i, args))
        final = rcon('/void_reclaimer debug speedcheck %s' % DECK_PLAYER)
        status = rcon('/void_reclaimer debug record status')
        print('debug speedcheck %s at the end:' % DECK_PLAYER)
        print('\n'.join('  ' + line for line in final.strip().splitlines()))
        folder = record_dir(status) or record_dir(rec)
        server_dir = os.path.normpath(os.path.join(ROOT, 'run' if args.lan else 'run-server', folder)) if folder and not os.path.isabs(folder) else folder
        print('Server recording: %s' % (server_dir or rec.strip()))
        print('Clients\' recordings: %s (Dev), %s (Tester2)' % (os.path.join(ROOT, 'run', 'void_reclaimer', 'playtest'),
                                                               os.path.join(ROOT, 'run-2', 'void_reclaimer', 'playtest')))
        if server_dir:
            print('Sum them up: python3 tools/playtest_report.py %s run/void_reclaimer/playtest run-2/void_reclaimer/playtest' % os.path.relpath(server_dir, ROOT))
        print(verdict(windows))
    finally:
        if not args.keep:
            rcon('/void_reclaimer debug record stop')
            mp('second', 'cmd', '/vrclient record stop', check=False)
            mp('second', 'stop', check=False)
            subprocess.run([QUICK, 'stop'], cwd=ROOT, capture_output=True)
            mp('server', 'stop', check=False)
            mp('lag', 'off', check=False)
    if server_dir and os.path.isdir(server_dir):
        report = subprocess.run([sys.executable, os.path.join(ROOT, 'tools', 'playtest_report.py'), server_dir],
                                cwd=ROOT, capture_output=True, text=True)
        digest = report_digest(report.stdout)
        print('The recording\'s let-go grace and leaves (playtest_report.py):')
        print('\n'.join('  ' + line for line in digest) if digest else '  no grace line and no leave in it')
    return 0 if windows and all(w is not None for w in windows) else 1


if __name__ == '__main__':
    sys.exit(main())
