#!/usr/bin/env python3
"""Tests how tools/fault.py reads a unit run (from JUnit's XML, as Gradle's -q prints no test names; old files don't count), and that
its fault never outlives it: a backup goes down first, a SIGTERM puts the code back and stops the run, and --restore mends a SIGKILL."""
import os
import sys
import tempfile
import pathlib
import signal
import subprocess
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import fault  # noqa: E402

PASSED = '<testsuite><testcase classname="a.b.FineTest" name="works()"/></testsuite>'
FAILED = ('<testsuite><testcase classname="a.b.BrokenTest" name="breaks()">'
          '<failure message="org.opentest4j.AssertionFailedError: it broke" type="org.opentest4j.AssertionFailedError"/></testcase>'
          '<testcase classname="a.b.BrokenTest" name="holds()"/></testsuite>')

with tempfile.TemporaryDirectory() as root:
    def write(name, body, age=0):
        path = os.path.join(root, name)
        with open(path, 'w') as f:
            f.write(body)
        if age:
            os.utime(path, (time.time() - age, time.time() - age))
    write('TEST-a.b.OldTest.xml', FAILED.replace('BrokenTest', 'OldTest'), age=600)
    since = time.time() - 60
    write('TEST-a.b.FineTest.xml', PASSED)
    assert fault.unit_results(since, folder=pathlib.Path(root)) == (1, []), 'an old failure counted'
    write('TEST-a.b.BrokenTest.xml', FAILED)
    ran, failures = fault.unit_results(since, folder=pathlib.Path(root))
    assert ran == 3, ran
    assert failures == ['BrokenTest.breaks(): it broke'], failures
    assert fault.unit_results(since, folder=pathlib.Path(root, 'missing')) == (0, []), 'a missing folder is no run'

with tempfile.TemporaryDirectory() as root:
    code = pathlib.Path(root, 'Code.java')
    backup = pathlib.Path(root, 'backup.json')
    code.write_text('a = 1;\nb = 2;\n')
    changes = fault.plan([(code, 'a = 1', 'a = 9'), (code, 'b = 2', 'b = 8')])
    assert changes[code] == ('a = 1;\nb = 2;\n', 'a = 9;\nb = 8;\n'), changes

    # A SIGKILL: the fault stays in, the backup with it, until --restore.
    fault.apply(changes, backup)
    assert code.read_text() == 'a = 9;\nb = 8;\n' and backup.exists()
    try:
        fault.apply(changes, backup)
        raise AssertionError('a second fault went in over the first')
    except SystemExit as refused:
        assert refused.code == 2, refused.code
    assert fault.restore(backup) == []
    assert code.read_text() == 'a = 1;\nb = 2;\n' and not backup.exists(), 'restore put the code back and dropped the backup'
    assert fault.restore(backup) is None, 'nothing to restore'

    # Someone changed the file after the fault went in: it is left alone, and the backup kept.
    fault.apply(changes, backup)
    code.write_text('a = 9;\nb = 8;\nc = 3;\n')
    assert fault.restore(backup) == [str(code)]
    assert code.read_text() == 'a = 9;\nb = 8;\nc = 3;\n' and backup.exists()
    backup.unlink()

    # A SIGTERM mid-run (a Bash timeout): the code goes back, and the run under a shell is stopped too.
    code.write_text('a = 1;\nb = 2;\n')
    mark = f'sleep {time.time() % 1000 + 1000:.3f}'
    child = subprocess.Popen([sys.executable, '-c', (
        'import sys, pathlib; sys.path.insert(0, sys.argv[1]); import fault\n'
        'code = pathlib.Path(sys.argv[2])\n'
        'fault.run_faulted(["bash", "-c", sys.argv[4] + "; true"], fault.plan([(code, "a = 1", "a = 9")]), pathlib.Path(sys.argv[3]))'),
        os.path.dirname(os.path.abspath(__file__)), str(code), str(backup), mark])
    for _ in range(100):
        if code.read_text().startswith('a = 9') and subprocess.run(['pgrep', '-f', '^' + mark], capture_output=True).returncode == 0:
            break
        time.sleep(0.05)
    else:
        raise AssertionError('the fault never went in')
    child.send_signal(signal.SIGTERM)
    assert child.wait(timeout=10) == 128 + signal.SIGTERM, child.returncode
    assert code.read_text() == 'a = 1;\nb = 2;\n', 'a SIGTERM left the fault in'
    assert not backup.exists(), 'a SIGTERM left the backup'
    time.sleep(0.2)
    assert subprocess.run(['pgrep', '-f', '^' + mark], capture_output=True).returncode != 0, 'the run went on after a SIGTERM'

# Several faults: "--" stands between them, and the worst result is the exit status.
assert fault.split(['main a', 'F', 'o', 'n']) == [['main a', 'F', 'o', 'n']], 'one fault'
assert fault.split(['main a', 'F', 'o', 'n', '--', 'unit *T', 'G', 'p', '']) == [['main a', 'F', 'o', 'n'], ['unit *T', 'G', 'p', '']], 'two faults'
target, edits = fault.parse(['unit *T', 'G', 'p', '', 'H', 'q', 'r'])
assert target == ['unit', '*T'] and [(path.name, old, new) for path, old, new in edits] == [('G', 'p', ''), ('H', 'q', 'r')], 'a fault with two edits'
assert fault.worst([0, 0]) == 0, 'all caught'
assert fault.worst([0, 3, 0]) == 3, 'one proved nothing'
assert fault.worst([3, 1, 0]) == 1, 'one not caught outweighs the rest'

# --warm: Game tests go to the warm server; unit and restart faults stay cold.
assert fault.command(['main', 'aTest']) == ['tools/gametest.sh', 'main', 'aTest'], 'a cold run'
assert fault.command(['main', 'aTest'], warm=True) == ['tools/gametest-warm.sh', 'run', 'main', 'aTest'], 'a warm run'
assert fault.command(['aero', 'aTest'], warm=True) == ['tools/gametest-warm.sh', 'run', 'aero', 'aTest'], 'a warm aero run'
assert fault.command(['unit', '*T'], warm=True) == fault.command(['unit', '*T']), 'a unit fault is never warm'
assert '--rerun' in fault.command(['unit', '*T']), 'a unit fault runs its test even when Gradle thinks it up to date'
assert fault.command(['restart', 'main', 'aTest'], warm=True) == ['tools/restart-test.sh', 'main', 'aTest'], 'a restart fault is never warm'
assert fault.warm_suite(['main', 'aTest'], True) == 'main' and fault.warm_suite(['aero', 'aTest'], True) == 'aero'
assert fault.warm_suite(['main', 'aTest'], False) is None and fault.warm_suite(['unit', '*T'], True) is None
# A running server takes only a changed method body: a class under src/main/java that is no mixin.
with tempfile.TemporaryDirectory() as root:
    root = pathlib.Path(root).resolve()
    java = root / 'src' / 'main' / 'java' / 'com' / 'voidreclaimer'
    edit = lambda path: (path, 'old', 'new')
    assert fault.unswappable([edit(java / 'station' / 'MassPull.java')], root) == [], 'a class is swapped in'
    assert fault.unswappable([edit(java / 'mixin' / 'SomeMixin.java')], root) == ['SomeMixin.java'], 'a mixin is not'
    assert fault.unswappable([edit(root / 'src' / 'generated' / 'resources' / 'recipe.json')], root) == ['recipe.json'], 'generated data is not'
    assert fault.unswappable([edit(root / 'src' / 'test' / 'java' / 'ATest.java')], root) == ['ATest.java'], 'a unit test is not'
    assert fault.unswappable([edit(root / 'src' / 'main' / 'java' / 'data.json')], root) == ['data.json'], 'only Java'
print('ok fault.py')
