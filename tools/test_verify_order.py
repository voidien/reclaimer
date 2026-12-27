#!/usr/bin/env python3
"""Tests the order of tools/verify.sh's checks: the datagen check (runData against src/generated) comes before the GameTest suites, so a stale
generated file fails a ship in minutes, not after the build and both suites (t1126b-datagen-first, 2026-11-26), and so does every other
check: the suites run last, and not at all once a check has failed (the owner, 2026-12-26). A reader of the script, not a
run of it, but for the part that runs the tool tests side by side and the GameTests' part: verify.sh itself needs a checkout, Gradle and the heavy lock."""
import os
import re
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
SCRIPT = open(os.path.join(HERE, 'verify.sh')).read()


def position(pattern):
    match = re.search(pattern, SCRIPT, re.M)
    if match is None:
        sys.exit('FAIL: verify.sh has no line matching %r (the test needs to be updated with the script)' % pattern)
    return match.start()


def pool(calls, before=''):
    """What the tool tests' own part of verify.sh makes of these calls, with a run that only runs its command: the value of failed."""
    start = position(r'^mode=\$\{1:-\}')
    end = position(r"^# The end of the tool tests' own part")
    script = 'set -u\nfailed=0\nmkdir -p build\nrun() { shift; "$@"; }\nset -- all\n%s\n%s\n%s\nsettle\necho "failed $failed"\n' % (before, SCRIPT[start:end], calls)
    with tempfile.TemporaryDirectory() as folder:
        return subprocess.run(['bash', '-c', script], cwd=folder, capture_output=True, text=True, timeout=60).stdout.strip()


def pool_problems():
    """A tool test that fails or dies is never lost among those beside it, wherever in the row it stands."""
    passing = '\n'.join('side ok%d true' % i for i in range(9))
    many = "VERIFY_JOBS=3; "
    for name, calls, expected in [
        ('nine that pass', passing, 'failed 0'),
        ('one that fails first', 'side bad false\n' + passing, 'failed 1'),
        ('one that fails last', passing + '\nside bad false', 'failed 1'),
        ('one that is killed', passing + "\nside dead bash -c 'kill -9 $PPID'\n" + passing, 'failed 1'),
        ('a second part after one that failed', 'side bad false\nsettle\n' + passing, 'failed 1'),
    ]:
        got = pool(calls, many)
        if got != expected:
            yield 'the tool tests side by side, %s: %r, not %r' % (name, got, expected)
    counted = """bash -c 'touch run.$$; [ $(ls run.* | wc -l) -le 3 ] || exit 1; sleep 0.1; rm run.$$'"""
    if pool(passing.replace('true', counted), many) != 'failed 0':
        yield 'more than VERIFY_JOBS tool tests ran at once'
    slow = "side slow%d bash -c 'touch run.$$; sleep 0.2; rm run.$$'"
    beside = '\n'.join(slow % i for i in range(2))
    by_itself = "alone one bash -c 'for i in 1 2 3 4 5 6; do ! ls run.* 2>/dev/null || exit 1; sleep 0.05; done'"
    if pool(beside + '\n' + by_itself + '\n' + beside, many) != 'failed 0':
        yield 'a check that runs alone had another beside it'
    if pool(beside + '\nalone bad false\n' + beside, many) != 'failed 1':
        yield 'a check that runs alone failed and was lost'


def suites(mode, server, failed, slots, broken=''):
    """The suites the GameTests' part of verify.sh starts, sorted, and the value of failed after it."""
    part = SCRIPT[position(r'^# The GameTests last'):position(r"^# The end of the GameTests' part")].replace('tools/test-slots.sh', 'echo %d' % slots)
    script = ('set -u\nmode=%s server=%s failed=%d\nrun() { echo "ran $1"; [ "$1" != "%s" ] || { failed=1; return 1; }; }\n%s\necho "failed $failed"\n'
              % (mode or "''", server or "''", failed, broken, part))
    said = subprocess.run(['bash', '-c', script], capture_output=True, text=True, timeout=60).stdout.splitlines()
    return sorted(line[4:] for line in said if line.startswith('ran ')), said[-1] if said else 'nothing'


def suite_problems():
    """The GameTests run when everything before them passed, never after a failure, and a suite that fails still fails the run."""
    both = ['aero', 'main']
    for slots in (1, 4):
        for name, args, expected in [
            ('a branch that reaches the server', ('', 'x', 0, slots), (both, 'failed 0')),
            ('a whole run', ('all', '', 0, slots), (both, 'failed 0')),
            ('a branch with a failed check', ('', 'x', 1, slots), ([], 'failed 1')),
            ('a whole run with a failed check', ('all', 'x', 1, slots), ([], 'failed 1')),
            ('a branch that does not reach the server', ('', '', 0, slots), ([], 'failed 0')),
            ('quick', ('quick', 'x', 0, slots), ([], 'failed 0')),
            ('tools', ('tools', 'x', 0, slots), ([], 'failed 0')),
            ('a main suite that fails', ('', 'x', 0, slots, 'main'), (both, 'failed 1')),
            ('an Aeronautics suite that fails', ('', 'x', 0, slots, 'aero'), (both, 'failed 1')),
        ]:
            got = suites(*args)
            if got != expected:
                yield 'the GameTests, %s, %d at a time: %r, not %r' % (name, slots, got, expected)


def main():
    build = position(r'^\s*run build \./gradlew build')
    data = position(r'^\s*run data timeout \d+ \./gradlew runData')
    check = position(r'git diff --quiet -- src/generated')
    main_suite = position(r'run main tools/gametest\.sh main')
    aero_suite = position(r'run aero tools/gametest\.sh aero')
    problems = []
    if not build < data:
        problems.append('the datagen check must come after the build')
    if not data < check < main_suite:
        problems.append('the datagen check and its diff of src/generated must come before the main GameTest suite')
    if not check < aero_suite:
        problems.append('the datagen check and its diff of src/generated must come before the Aeronautics GameTest suite')
    # Every check stands before the last settle, which reads their results, and the suites after it.
    last_settle = SCRIPT.rindex('\nsettle\n')
    late = re.findall(r'^ *(?:side|alone|run) (?!main |aero )\S+', SCRIPT[last_settle:], re.M)
    if late or not last_settle < min(main_suite, aero_suite):
        problems.append('the GameTests must come after every other check has ended: %s' % (', '.join(late) or 'no settle before them'))
    only_tools = position(r'^if \[ "\$mode" = tools \] \|\| \[ "\$mode" = quick \]; then\n    echo.*\n    exit \$failed')
    if not only_tools < position(r'>> "\$\(git rev-parse --git-common-dir\)/void-reclaimer-verified"'):
        problems.append('a run of the tool tests alone or without the GameTests must end before the commit is marked as checked')
    position(r'^    alone mods-tests ')
    problems.extend(pool_problems())
    problems.extend(suite_problems())
    for problem in problems:
        print('FAIL: ' + problem)
    if problems:
        sys.exit(1)
    print('ok verify.sh runs the GameTests last and only after passing checks, and loses no tool test that fails')


if __name__ == '__main__':
    main()
