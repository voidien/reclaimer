#!/usr/bin/env python3
"""Tests the order of tools/verify.sh's checks: the datagen check (runData against src/generated) comes before the GameTest suites, so a stale
generated file fails a ship in minutes, not after the build and both suites (t1126b-datagen-first, 2026-11-26). A reader of the script, not a
run of it: verify.sh itself needs a checkout, Gradle and the heavy lock."""
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
SCRIPT = open(os.path.join(HERE, 'verify.sh')).read()


def position(pattern):
    match = re.search(pattern, SCRIPT, re.M)
    if match is None:
        sys.exit('FAIL: verify.sh has no line matching %r (the test needs to be updated with the script)' % pattern)
    return match.start()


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
    for problem in problems:
        print('FAIL: ' + problem)
    if problems:
        sys.exit(1)
    print('ok verify.sh runs the datagen check before the GameTests')


if __name__ == '__main__':
    main()
