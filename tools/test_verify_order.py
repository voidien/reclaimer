#!/usr/bin/env python3
"""Tests the order of tools/verify.sh's checks: the datagen check (runData against src/generated) comes before the GameTest suites, so a stale
generated file fails a ship in minutes, not after the build and both suites (t1126b-datagen-first, 2026-11-26). A reader of the script, not a
run of it, but for the part that runs the tool tests side by side: verify.sh itself needs a checkout, Gradle and the heavy lock."""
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
    only_tools = position(r'^if \[ "\$mode" = tools \]; then\n.*\n    exit \$failed')
    if not only_tools < position(r'>> "\$\(git rev-parse --git-common-dir\)/void-reclaimer-verified"'):
        problems.append('a run of the tool tests alone must end before the commit is marked as checked')
    position(r'^    alone mods-tests ')
    problems.extend(pool_problems())
    for problem in problems:
        print('FAIL: ' + problem)
    if problems:
        sys.exit(1)
    print('ok verify.sh runs the datagen check before the GameTests, and loses no tool test that fails')


if __name__ == '__main__':
    main()
