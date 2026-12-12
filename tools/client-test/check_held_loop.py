"""check-held N times over, counting each run's pull backs of both players (tools/client-test/mp.sh check-held-loop).

    tools/client-test/mp.sh check-held-loop N [--out DIR] [--min-free GB] [check-held's options]

How often does a pull back come in check-held, and to whom (docs/known-issues/mp-sable-carried-pullback.md: once, Dev, the client not let
go)? Each run is a whole `mp.sh check-held` (its own options passed on). Its output goes to DIR/run-NN/check-held.txt; the server's
recording (the folder check-held names), build/mp-server.log, and the two clients' recordings written during the run
(run/ and run-2/void_reclaimer/playtest) are copied to DIR/run-NN/{server,server.log,dev,tester2}. Each run is scored from the server's
recording, per player: `pullback` lines (vanilla's, "moved too quickly" and "moved wrongly") and `teleport` lines from
ServerFlightHandler.pullBack (the mod's own speed check), with the server log's "moved too quickly" lines as a cross-check. One line per
run, then a total; a run with a pull back of the watcher (Dev) also prints each one's tick and what the recording says carried Dev
before it (its last sable_track, hold and teleport lines). Before each run it waits while the machine has under --min-free GB available
(6), as a client pair needs it.

DIR defaults to build/check-held-loop/<stamp>. Run it as a whole-machine heavy job:
    VR_HEAVY_WHOLE=1 tools/heavy.sh tools/client-test/mp.sh check-held-loop 10 --out ~/somewhere
The scoring is pure (tools/test_check_held_loop.py).
"""
import json
import os
import re
import shutil
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
PLAYERS = ('Dev', 'Tester2')
WATCHER = 'Dev'
SPEED_CHECK_SITE = 'ServerFlightHandler.pullBack'
CLIENT_DIRS = {'dev': 'run', 'tester2': 'run-2'}


# ---- scoring (pure) ----

def read_events(text):
    """The lines of an events.jsonl as dicts; a line that is not JSON is skipped."""
    out = []
    for line in text.splitlines():
        line = line.strip()
        if not line:
            continue
        try:
            out.append(json.loads(line))
        except ValueError:
            continue
    return out


def is_speed_check(event):
    return event.get('type') == 'teleport' and SPEED_CHECK_SITE in str(event.get('data', {}).get('site', ''))


def score(events, log_text, players=PLAYERS):
    """Per player: quick (vanilla's "moved too quickly" lines in the recording), wrongly ("moved wrongly"), mod (the mod's own speed
    check's teleports), log (the server log's "moved too quickly" lines) and pullbacks (quick + mod: the ones counted)."""
    out = {}
    for name in players:
        mine = [e for e in events if e.get('player') == name]
        quick = sum(1 for e in mine if e.get('type') == 'pullback' and e.get('data', {}).get('kind') == 'moved_too_quickly')
        wrongly = sum(1 for e in mine if e.get('type') == 'pullback' and e.get('data', {}).get('kind') == 'moved_wrongly')
        mod = sum(1 for e in mine if is_speed_check(e))
        log = len(re.findall(r'\b%s moved too quickly!' % re.escape(name), log_text))
        out[name] = {'quick': quick, 'wrongly': wrongly, 'mod': mod, 'log': log, 'pullbacks': quick + mod}
    return out


def carried_before(events, player=WATCHER):
    """For each pull back of PLAYER (vanilla's too quick, or the mod's speed check): a line with its tick, what it was, and the last
    sable_track, hold, release and teleport lines of PLAYER before it (what carried it, as far as the recording shows)."""
    out = []
    mine = [e for e in events if e.get('player') == player]
    for i, e in enumerate(mine):
        data = e.get('data', {})
        if e.get('type') == 'pullback' and data.get('kind') == 'moved_too_quickly':
            what = 'vanilla too quick, gap %.1f, held %s' % (data.get('gap', 0.0), data.get('held'))
        elif is_speed_check(e):
            what = 'speed check, %.1f blocks' % data.get('distance', 0.0)
        else:
            continue
        last = {}
        for prior in mine[:i]:
            kind = prior.get('type')
            if kind in ('sable_track', 'hold', 'release') or (kind == 'teleport' and not is_speed_check(prior)):
                last[kind] = prior.get('tick')
        before = ', '.join('last %s at %s' % (k, last[k]) for k in ('sable_track', 'hold', 'release', 'teleport') if k in last)
        out.append('tick %s: %s; %s' % (e.get('tick'), what, before or 'no sable_track, hold or teleport before it'))
    return out


def run_line(n, scores, verdict, folder):
    """One run's summary line."""
    parts = []
    for name, s in scores.items():
        extra = '' if s['log'] == s['quick'] else ' (log %d)' % s['log']
        parts.append('%s %d (%d too quick%s, %d speed check, %d wrongly)' % (name, s['pullbacks'], s['quick'], extra, s['mod'], s['wrongly']))
    return 'run %d: %s; %s; %s' % (n, '; '.join(parts), verdict or 'no verdict', folder)


def total_line(runs, players=PLAYERS):
    """The total over all runs: per player, pull backs and the runs with any."""
    parts = []
    for name in players:
        count = sum(r[name]['pullbacks'] for r in runs)
        hit = sum(1 for r in runs if r[name]['pullbacks'] > 0)
        parts.append('%s %d pull backs in %d of %d runs' % (name, count, hit, len(runs)))
    return 'total: ' + '; '.join(parts)


def server_folder(output):
    match = re.search(r'^Server recording: (\S+)', output, re.M)
    return match.group(1) if match else None


def verdict_of(output):
    match = re.search(r'^((?:PASS|WARN):.*)$', output, re.M)
    return match.group(1) if match else None


# ---- the runs (not pure) ----

def available_gb():
    try:
        with open('/proc/meminfo') as f:
            for line in f:
                if line.startswith('MemAvailable:'):
                    return int(line.split()[1]) / 1048576.0
    except OSError:
        pass
    return None


def wait_memory(min_gb):
    for _ in range(20):
        free = available_gb()
        if free is None or free >= min_gb:
            return
        print('  %.1f GB available, under %g: waiting 30 s' % (free, min_gb), flush=True)
        time.sleep(30)


def copy_new(src, dst, since):
    if not os.path.isdir(src):
        return 0
    n = 0
    for name in os.listdir(src):
        path = os.path.join(src, name)
        if os.path.getmtime(path) >= since:
            os.makedirs(dst, exist_ok=True)
            (shutil.copytree if os.path.isdir(path) else shutil.copy2)(path, os.path.join(dst, name))
            n += 1
    return n


def one_run(n, out, passed):
    folder = os.path.join(out, 'run-%02d' % n)
    os.makedirs(folder, exist_ok=True)
    start = time.time() - 1
    result = subprocess.run([sys.executable, '-I', os.path.join(HERE, 'check_held.py'), *passed], cwd=ROOT, text=True,
                            stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    with open(os.path.join(folder, 'check-held.txt'), 'w') as f:
        f.write(result.stdout)
    server = server_folder(result.stdout)
    events = []
    if server and os.path.isdir(server):
        shutil.copytree(server, os.path.join(folder, 'server'))
        with open(os.path.join(server, 'events.jsonl'), errors='replace') as f:
            events = read_events(f.read())
    log_text = ''
    log = os.path.join(ROOT, 'build', 'mp-server.log')
    if os.path.isfile(log):
        shutil.copy2(log, os.path.join(folder, 'server.log'))
        with open(log, errors='replace') as f:
            log_text = f.read()
    for name, game_dir in CLIENT_DIRS.items():
        copy_new(os.path.join(ROOT, game_dir, 'void_reclaimer', 'playtest'), os.path.join(folder, name), start)
    scores = score(events, log_text)
    lines = [run_line(n, scores, verdict_of(result.stdout), folder if events else folder + ' (no server recording)')]
    lines += ['  %s %s' % (WATCHER, line) for line in carried_before(events)]
    print('\n'.join(lines), flush=True)
    with open(os.path.join(out, 'summary.txt'), 'a') as f:
        f.write('\n'.join(lines) + '\n')
    return scores


def main(argv=None):
    argv = list(sys.argv[1:] if argv is None else argv)
    if not argv or not argv[0].isdigit():
        print(__doc__.split('\n\n')[1].strip(), file=sys.stderr)
        return 2
    count = int(argv.pop(0))
    out = os.path.join(ROOT, 'build', 'check-held-loop', time.strftime('%Y%m%d-%H%M%S'))
    min_gb = 6.0
    passed = []
    while argv:
        arg = argv.pop(0)
        if arg == '--out' and argv:
            out = os.path.abspath(os.path.expanduser(argv.pop(0)))
        elif arg == '--min-free' and argv:
            min_gb = float(argv.pop(0))
        else:
            passed.append(arg)
    os.makedirs(out, exist_ok=True)
    print('check-held-loop: %d runs into %s%s' % (count, out, ' (check-held %s)' % ' '.join(passed) if passed else ''), flush=True)
    runs = []
    for n in range(1, count + 1):
        wait_memory(min_gb)
        runs.append(one_run(n, out, passed))
    line = total_line(runs)
    print(line)
    with open(os.path.join(out, 'summary.txt'), 'a') as f:
        f.write(line + '\n')
    return 0


if __name__ == '__main__':
    sys.exit(main())
