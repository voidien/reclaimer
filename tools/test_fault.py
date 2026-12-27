#!/usr/bin/env python3
"""Tests how tools/fault.py reads a unit run (from JUnit's XML, as Gradle's -q prints no test names; old files don't count), and that
its fault never outlives it: a backup goes down first, a SIGTERM puts the code back and stops the run, and --restore mends a SIGKILL;
and how it runs and reads a tool's own test (`tool CMD`), with the compiled Python dropped around each fault."""
import contextlib
import io
import os
import sys
import tempfile
import pathlib
import shutil
import signal
import subprocess
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import fault  # noqa: E402

# The functions tested print what they found, a SyntaxError they were made to meet among it, and fault.py reads a tool's run by the
# last exception it names: so a fault check of this very test always "proved nothing". What they print is kept here, and shown only
# when an assertion fails, ahead of its traceback, so the last exception a failing run names is the failure itself.
REAL_OUT, REAL_ERR = sys.stdout, sys.stderr
PRINTED = io.StringIO()
sys.stdout = sys.stderr = PRINTED


def show_then_fail(kind, value, traceback):
    sys.stdout, sys.stderr = REAL_OUT, REAL_ERR
    REAL_ERR.write(PRINTED.getvalue())
    sys.__excepthook__(kind, value, traceback)


sys.excepthook = show_then_fail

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

# n1209m-idea-fault-same-test: `--same-test TARGET` names the test once; each fault after it gives only its edits, and one that still names
# its own test (an argument more than its edits) runs that one.
faults = fault.faults_of(['--same-test', 'main a', 'F', 'o', 'n', '--', 'G', 'p', '', 'H', 'q', 'r', '--', 'unit *T', 'K', 's', 't'])
assert [target for target, _ in faults] == [['main', 'a'], ['main', 'a'], ['unit', '*T']], 'the same test for each fault but one naming its own'
assert [[(path.name, old, new) for path, old, new in edits] for _, edits in faults] == [
    [('F', 'o', 'n')], [('G', 'p', ''), ('H', 'q', 'r')], [('K', 's', 't')]], 'each fault keeps its own edits'
assert [t for t, _ in fault.faults_of(['main a', 'F', 'o', 'n', '--', 'unit *T', 'G', 'p', ''])] == [['main', 'a'], ['unit', '*T']], 'the old form'
assert fault.lane(['--no-baseline', '--same-test', 'unit *T', 'F', 'o', 'n', '--', 'G', 'p', 'q'], excluded=set())[0] == 'light', 'lane reads it'
assert fault.lane(['--same-test', 'main a', 'F', 'o', 'n', '--', 'G', 'p', 'q'], excluded=set())[0] == 'heavy', 'lane reads its target'
# n1212c-idea-fault-reads-faults-file: `--file FAULTS.txt` reads a faults file as tools/ship.sh --faults does (the same two files
# test_ship.sh writes), after any flags, and refuses a missing, empty or half-quoted file.
with tempfile.TemporaryDirectory() as there:
    def faults_file(name, *lines):
        path = os.path.join(there, name)
        open(path, 'w').write('\n'.join(lines) + '\n')
        return path
    two = faults_file('two.txt', '# the two faults of this branch', '"main aTest" A.java \'old text\' \'new\' --', '  "unit *B" B.java \'x y\' \'\'')
    assert fault.expand(['--file', two]) == ['main aTest', 'A.java', 'old text', 'new', '--', 'unit *B', 'B.java', 'x y', ''], 'a faults file'
    same = faults_file('same.txt', '# one test for both', 'same-test: "main aTest"', "A.java 'old text' 'new' --", "B.java 'x' ''")
    assert fault.expand(['--no-baseline', '--file', same]) == ['--no-baseline', '--same-test', 'main aTest', 'A.java', 'old text', 'new', '--',
                                                            'B.java', 'x', ''], 'its same-test line, after a flag'
    assert [t for t, _ in fault.faults_of(fault.expand(['--file', same])[0:])] == [['main', 'aTest']] * 2, 'faults_of reads it'
    assert fault.expand(['main a', 'F', 'o', 'n']) == ['main a', 'F', 'o', 'n'], 'no --file, no change'
    for wrong in (['--file'], ['--file', two, 'extra'], ['--file', os.path.join(there, 'none.txt')],
                  ['--file', faults_file('empty.txt', '# nothing')], ['--file', faults_file('open.txt', "\"main a\" F 'o n")]):
        with contextlib.redirect_stderr(io.StringIO()):
            try:
                fault.expand(wrong)
                raise AssertionError(f'{wrong} was taken')
            except SystemExit as stop:
                assert stop.code == 2, (wrong, stop.code)

for wrong in (['--same-test'], ['--same-test', ' ', 'F', 'o', 'n'], ['--same-test', 'main a', 'F', 'o'], ['--same-test', 'main a', 'F', 'o', 'n', '--']):
    with contextlib.redirect_stderr(io.StringIO()):
        try:
            fault.faults_of(wrong)
            raise AssertionError(f'{wrong} was taken')
        except SystemExit as stop:
            assert stop.code == 2, (wrong, stop.code)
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

# "tool CMD [ARG...]": a tool's own test, run as its command, read from its exit status and traceback (n1119t-fault-tools).
assert fault.command(['tool', sys.executable, 'a.py', '--x']) == [sys.executable, 'a.py', '--x'], 'a tool is run as its words'
assert fault.command(['tool', sys.executable], warm=True) == [sys.executable], 'a tool is never warm'
assert fault.warm_suite(['tool', sys.executable], True) is None, 'a tool is never on the warm server'
try:
    fault.command(['tool', 'no-such-command-anywhere'])
    raise AssertionError('a command that is not there was accepted')
except SystemExit as refused:
    assert refused.code == 2, refused.code
try:
    fault.command(['tool'])
    raise AssertionError('"tool" with no command was accepted')
except SystemExit as refused:
    assert refused.code == 2, refused.code
target, edits = fault.parse([f'tool {sys.executable} check.py', 'mod.py', 'a', 'b'])
assert target == ['tool', sys.executable, 'check.py'] and len(edits) == 1, 'a tool fault parses as the others do'

# A tool's verdict: only a failure that is not a compile error, a missing test or a missing command counts as caught.
assert fault.tool_verdict('', 0) == ('passed', []), 'a pass with the fault in is not caught'
assert fault.tool_verdict('OK\n', 0)[0] == 'passed'
assert fault.tool_verdict('Traceback (most recent call last):\n  File "x.py", line 3\nAssertionError: it broke\n', 1) == (
    'caught', ['AssertionError: it broke']), 'an assertion is a catch'
assert fault.tool_verdict('FAIL: test_a (t.A.test_a)\nAssertionError: 1 != 2\n', 1)[0] == 'caught', 'unittest output is a catch'
assert fault.tool_verdict('boom\nsomething went wrong\n', 1) == ('caught', ['boom', 'something went wrong']), 'a failure with no named error shows its last lines'
for broken in ('  File "m.py", line 2\n    a +\n       ^\nSyntaxError: invalid syntax\n',
               'IndentationError: unexpected indent\n', 'TabError: inconsistent use of tabs and spaces in indentation\n'):
    assert fault.tool_verdict(broken, 1)[0] == 'nothing', 'Python that did not compile proves nothing: ' + broken.splitlines()[-1]
assert fault.tool_verdict('Ran 0 tests in 0.000s\n\nOK\n', 0)[0] == 'nothing', 'no test run proves nothing'
assert fault.tool_verdict('  File "m.py", line 2\n    a +\n       ^\nSyntaxError: invalid syntax\nAssertionError: the test saw it\n', 1)[0] == 'caught', (
    'a SyntaxError a test printed, with its own failure after it, is a catch')
assert fault.tool_verdict('Traceback (most recent call last):\n  File "t.py", line 1, in <module>\n    import m\n  File "m.py", line 2\n    a +\nSyntaxError: invalid syntax\n\nRan 1 test in 0.0s\n\nFAILED (errors=1)\n', 1)[0] == 'nothing', (
    'a module that does not compile, then unittest\'s summary, proves nothing')
assert fault.tool_verdict('', 127)[0] == 'nothing' and fault.tool_verdict('', 126)[0] == 'nothing', 'a command that could not start proves nothing'
assert fault.tool_verdict('', None)[0] == 'nothing', 'a run that ran out of time proves nothing'
assert fault.tool_verdict('AssertionError: x\n', 127)[0] == 'nothing', 'a missing command outweighs any text'
assert fault.tool_verdict("/usr/bin/python3: can't open file '/x/missing.py': [Errno 2] No such file or directory\n", 2)[0] == 'nothing', 'a script that is not there proves nothing, not a catch'
assert fault.tool_verdict("can't open file 'x.py'\nAssertionError: a test printed it\n", 1)[0] == 'caught', 'a test that prints the words and fails is a catch'

with tempfile.TemporaryDirectory() as root:
    root = pathlib.Path(root)
    mod = root / 'mod.py'
    check = root / 'check.py'
    mod.write_text('def add(a, b):\n    return a + b\n')
    check.write_text('import sys, os\nsys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))\nimport mod\nassert mod.add(1, 2) == 3, "add is wrong"\n')
    backup = root / 'backup.json'
    run = [sys.executable, str(check)]

    # drop_pycache takes away the compiled code beside each edited file, and only there.
    (root / '__pycache__').mkdir()
    (root / '__pycache__' / 'mod.cpython-0.pyc').write_bytes(b'x')
    other = root / 'other'
    (other / '__pycache__').mkdir(parents=True)
    fault.drop_pycache({mod: ('a', 'b')})
    assert not (root / '__pycache__').exists(), 'the compiled code beside the edited file stayed'
    assert (other / '__pycache__').exists(), 'a folder no fault touched lost its compiled code'
    fault.drop_pycache({mod: ('a', 'b')})  # none to drop is no error

    # write_apart (n1203u-idea-fault-no-pyc): a fault put in, or the code put back, within the second of the text before it and at the same
    # size must not run as the text before it, whatever kind of run follows and even after a `--restore` of an earlier, killed run.
    # Every write below lands in the second of the text before it on purpose: write_text keeps the file's modification time, as a write
    # within the same second would. Racing the clock for one second instead let a slow machine roll it over, and the test then passed
    # with write_apart's fix taken out.
    real_write_text = pathlib.Path.write_text
    def same_second(self, *args, **kwargs):
        kept = os.stat(self).st_mtime_ns if self.is_file() else None
        written = real_write_text(self, *args, **kwargs)
        if kept is not None:
            os.utime(self, ns=(kept, kept))
        return written
    pathlib.Path.write_text = same_second
    try:
        stale = root / 'stale'
        stale.mkdir()
        smod = stale / 'smod.py'
        smod.write_text('VALUE = 1\n')
        scheck = stale / 'scheck.py'
        scheck.write_text('import sys, os\nsys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))\nimport smod\nprint(smod.VALUE)\n')
        sbackup = stale / 'backup.json'
        def value():  # a plain run: it writes the .pyc the way a by-hand run does
            env = {k: v for k, v in os.environ.items() if k != 'PYTHONDONTWRITEBYTECODE'}
            return subprocess.run([sys.executable, str(scheck)], capture_output=True, text=True, env=env).stdout.strip()
        assert value() == '1' and list((stale / '__pycache__').glob('smod.*.pyc')), 'the good code ran and left its .pyc'
        fault.apply(fault.plan([(smod, '= 1', '= 2')]), sbackup)  # the same size, the same second
        assert value() == '2', 'the fault ran as the good code: its .pyc was trusted'
        assert list((stale / '__pycache__').glob('smod.*.pyc')), 'the fault run left a .pyc'
        assert fault.restore(sbackup) == [] and not sbackup.exists(), 'the restore went wrong'
        assert smod.read_text() == 'VALUE = 1\n'
        assert value() == '1', 'the good code put back ran as the fault: the fault\'s .pyc was trusted'
        before = int(smod.stat().st_mtime)
        fault.write_apart(smod, 'VALUE = 1\n')
        assert int(smod.stat().st_mtime) != before, 'a rewrite within the second kept the modification second'
        (stale / '__pycache__' / 'smod.cpython-0.pyc').write_bytes(b'x')
        (stale / '__pycache__' / 'other.cpython-0.pyc').write_bytes(b'x')
        fault.write_apart(smod, 'VALUE = 1\n')
        assert not (stale / '__pycache__' / 'smod.cpython-0.pyc').exists(), 'the rewritten file kept its compiled code'
        assert (stale / '__pycache__' / 'other.cpython-0.pyc').exists(), 'another file lost its compiled code'
        notpy = stale / 'data.txt'
        notpy.write_text('a')
        fault.write_apart(notpy, 'b')
        assert notpy.read_text() == 'b', 'a file that is not Python is written as it is'
        fault.write_apart(stale / 'new.py', 'X = 1\n')  # a file that is not there yet is no error
        assert (stale / 'new.py').read_text() == 'X = 1\n'
    finally:
        pathlib.Path.write_text = real_write_text

    # run_faulted: the clean call comes once with the fault in, before the run, and once with the code back, and the run gets the env.
    seen = []
    changes = fault.plan([(mod, 'a + b', 'a - b')])
    output, code = fault.run_faulted(run, changes, backup, env=fault.tool_env(), clean=lambda ch: seen.append(mod.read_text()))
    assert seen == ['def add(a, b):\n    return a - b\n', 'def add(a, b):\n    return a + b\n'], seen
    assert code != 0 and 'add is wrong' in output, (code, output)
    assert mod.read_text() == 'def add(a, b):\n    return a + b\n' and not backup.exists(), 'the code went back'
    probe = [sys.executable, '-c', 'import os, sys; sys.exit(0 if os.environ.get("PYTHONDONTWRITEBYTECODE") == "1" else 5)']
    assert fault.run_faulted(probe, fault.plan([(mod, 'a + b', 'a - b')]), backup, env=fault.tool_env())[1] == 0, 'a tool run writes no bytecode'
    assert fault.tool_env()['PATH'] == os.environ['PATH'], 'a tool run keeps the usual environment'

    # End to end through fault.one: 0 caught, 1 not caught, 3 proved nothing; the code is back after each.
    assert fault.one(['tool', *run], [(mod, 'a + b', 'a - b')], backup=backup) == 0, 'a wrong sum is caught'
    assert fault.one(['tool', *run], [(mod, 'a + b', 'b + a')], backup=backup) == 1, 'a fault the check cannot see is not caught'
    assert fault.one(['tool', *run], [(mod, 'a + b', 'a +')], backup=backup) == 3, 'a syntax error proves nothing'
    envcheck = root / 'envcheck.py'
    envcheck.write_text('import os, sys\nsys.exit(0 if os.environ.get("PYTHONDONTWRITEBYTECODE") == "1" else 1)\n')
    # Without the variable in this process, or the check would pass on what an outer fault.py run (this very test, run as a tool) already set.
    inherited = os.environ.pop('PYTHONDONTWRITEBYTECODE', None)
    try:
        assert fault.one(['tool', sys.executable, str(envcheck)], [(mod, 'a + b', 'a - b')], backup=backup) == 1, 'fault.one gave the tool run no PYTHONDONTWRITEBYTECODE'
    finally:
        if inherited is not None:
            os.environ['PYTHONDONTWRITEBYTECODE'] = inherited
    assert fault.one(['tool', sys.executable, str(root / 'missing.py')], [(mod, 'a + b', 'a - b')], backup=backup) == 3, 'a script that is not there proves nothing'
    assert mod.read_text() == 'def add(a, b):\n    return a + b\n' and not backup.exists(), 'every fault was put back'
    assert not (root / '__pycache__').exists(), 'a tool run left compiled code behind'

# The baseline (idea t1122b-fault-baseline): each distinct test runs once with no fault in, and a test that is red to begin with stops the
# run with 3, since it would "catch" every fault.
assert fault.options(['--no-baseline', 'main a', 'F', 'o', 'n']) == (False, True, False, ['main a', 'F', 'o', 'n']), 'the flag comes off'
assert fault.options(['--warm', '--no-baseline', 'x']) == (True, True, False, ['x']), 'both flags'
assert fault.options(['--no-baseline', '--warm', 'x']) == (True, True, False, ['x']), 'in either order'
assert fault.options(['main a']) == (False, False, False, ['main a']) and fault.options([]) == (False, False, False, []), 'no flags'
assert fault.options(['--full', 'main a']) == (False, False, True, ['main a']), '--full comes off'
assert fault.options(['--warm', '--full', '--no-baseline', 'x']) == (True, True, True, ['x']), 'all three, in any order'
assert fault.options(['main a', '--full']) == (False, False, False, ['main a', '--full']), 'a flag only counts at the front'

# n1201d-fault-full-line: a failure line is cut to LINE characters, and `--full` (fault.FULL) prints it whole (every kind of run cuts
# through fault.cut); two faults whose messages differ only past the cut can then be told apart. The verdict does not change. It
# stands before the tests that run fault.py itself: those fail while an outer fault run's backup is in, and would hide these.

LONG = 'the ship moved ' + 'x' * 250 + ' and ended at 7'
assert len(LONG) > fault.LINE
assert fault.cut(LONG) == LONG[:fault.LINE], 'by default a line is cut'
assert fault.tool_verdict(f'AssertionError: {LONG}\n', 1) == ('caught', [f'AssertionError: {LONG}'[:fault.LINE]]), 'a tool line is cut by default'
with tempfile.TemporaryDirectory() as root:
    root = pathlib.Path(root)
    code = root / 'Code.java'
    code.write_text('a = 1;\n')
    red = f'[12:00:00] [Server thread/ERROR] [GameTestServer/]: void_reclaimer:a_test failed at 1,2,3: {LONG}\n'

    def printed():
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            status = fault.one(['main', 'aTest'], [(code, 'a = 1', 'a = 2')], backup=root / 'b.json',
                               faulted=lambda run, changes, backup: (red, 1))
        return status, out.getvalue()
    status, cut_out = printed()
    assert status == 0 and LONG[:150] in cut_out and 'ended at 7' not in cut_out, 'by default the GameTest line is cut: ' + cut_out
    fault.FULL = True
    try:
        assert fault.cut(LONG) == LONG, '--full keeps the whole line'
        assert fault.tool_verdict(f'AssertionError: {LONG}\n', 1) == ('caught', [f'AssertionError: {LONG}']), '--full keeps a tool line whole'
        status, full_out = printed()
        assert status == 0, '--full changes no verdict'
        assert full_out.splitlines()[0].endswith(LONG), '--full prints the GameTest line whole: ' + full_out
        # The runners cut what they print too (their width argument, 300 with the log's prefix): --full widens it.
        assert fault.command(['main', 'aTest']) == ['tools/gametest.sh', 'main', 'aTest', fault.WIDE], '--full widens a cold run'
        assert fault.command(['aero', 'aTest'], warm=True) == ['tools/gametest-warm.sh', 'run', 'aero', 'aTest', fault.WIDE], \
            '--full widens a warm run'
    finally:
        fault.FULL = False

# n1201g-fault-full-on-differ: in a chain, two caught faults whose cut lines are the same are printed whole, both, with no --full rerun;
# faults that differ within the cut, or a fault run alone, are not.
with tempfile.TemporaryDirectory() as root:
    root = pathlib.Path(root)
    code = root / 'Code.java'
    code.write_text('a = 1;\n')

    def chain_of(*saids, kind='main'):
        fault.CAUGHT_CUT.clear()
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            for number, said in enumerate(saids, 1):
                if kind == 'main':
                    red = f'[12:00:00] [Server thread/ERROR] [GameTestServer/]: void_reclaimer:a_test failed at 1,2,3: {said}\n'
                    run_one = (lambda t, e, w=False, keep=None, red=red: fault.one(t, e, w, backup=root / 'b.json', keep=keep,
                                                                                   faulted=lambda run, changes, backup: (red, 1)))
                else:
                    def run_one(t, e, w=False, keep=None, said=said):
                        real = fault.run_faulted
                        fault.run_faulted = lambda *args, **kwargs: (f'AssertionError: {said}\n', 1)
                        try:
                            return fault.one_tool(['true'], [], root / 'b.json', keep)
                        finally:
                            fault.run_faulted = real
                assert fault.chained(number, [kind, 'aTest'], [(code, 'a = 1', 'a = 2')], run_one=run_one, logs=root) == 0
        return out.getvalue()
    EIGHT, NINE = LONG.replace('at 7', 'at 8'), LONG.replace('at 7', 'at 9')
    alike = chain_of(LONG, EIGHT)
    assert 'Same cut lines as fault 1; both whole:' in alike, alike
    assert LONG + '\n  fault 2: ' in alike and alike.endswith(EIGHT + '\n'), 'fault 1 whole, then fault 2 whole: ' + alike
    assert 'ended at' not in alike.split('Same cut lines')[0], 'the cut lines come first, cut: ' + alike
    told = chain_of(LONG, EIGHT, NINE)
    assert told.count('Same cut lines as fault 1') == 2, 'each later alike fault is set beside the first: ' + told
    assert 'Same cut' not in chain_of(LONG, 'the rock ' + LONG), 'faults that differ within the cut are told apart already'
    assert 'Same cut' not in chain_of(LONG), 'one fault has nothing to match'
    assert 'Same cut' not in chain_of('short', 'short'), 'a line not cut is whole already'
    tools = chain_of(LONG, EIGHT, kind='tool')
    assert 'Same cut lines as fault 1; both whole:' in tools and 'fault 2: AssertionError: ' + EIGHT in tools, 'a tool fault too: ' + tools
    assert fault.CHAIN_AT is None, 'a chain leaves no fault number behind'
    out = io.StringIO()
    with contextlib.redirect_stdout(out):
        fault.CAUGHT_CUT.clear()
        for _ in range(2):
            fault.one(['main', 'aTest'], [(code, 'a = 1', 'a = 2')], backup=root / 'b.json', faulted=lambda run, changes, backup: (
                f'[1] [Server thread/ERROR] [GameTestServer/]: void_reclaimer:a_test failed at 1,2,3: {LONG}\n', 1))
    assert 'Same cut' not in out.getvalue() and 'ended at 7' not in out.getvalue(), 'a fault run alone is not a chain'
    fault.FULL = True
    try:
        full = chain_of(LONG, EIGHT)
        assert 'Same cut' not in full and 'ended at 8' in full, '--full prints them whole already'
    finally:
        fault.FULL = False

assert fault.distinct([(['main', 'a'], []), (['unit', 'B'], []), (['main', 'a'], [])]) == [['main', 'a'], ['unit', 'B']], 'a test runs once'


def returns(output, code):
    return lambda run, env=None: (output, code)


assert fault.baseline(['main', 'aTest'], run_it=returns('[x] All 1 required tests passed :)', 0)) == 0, 'a green GameTest'
assert fault.baseline(['main', 'aTest'], run_it=returns('[x] aTest failed at 1, 2, 3! it broke\n1 required tests failed :(', 1)) == 3, 'a red GameTest'
assert fault.baseline(['main', 'aTest'], run_it=returns('error: cannot find symbol\n', 1)) == 3, 'code that does not compile'
assert fault.baseline(['main', 'aTest'], run_it=returns('', None)) == 3, 'a run that ran out of time'
assert fault.baseline(['main', 'aTest'], run_it=returns('server ended with no test summary\n', 1)) == 3, 'a run with no test'
assert fault.baseline(['restart', 'main', 'aTest'], run_it=returns('All 2 required tests passed', 0)) == 0, 'a green restart test'
# n1130l-filter-term-matches-nothing: a term naming the other suite's test ran nothing while the others passed; tools/gametest.sh says so.
assert fault.baseline(['main', 'aTest,anAeroTest'], run_it=returns('[x] All 1 required tests passed :)\nthe filter term(s) anAeroTest: matched no test '
                                                                   'of the main suite (another suite\'s, or misspelled)\n', 3)) == 3, 'a term that picked nothing'
# n1201d-gametest-restart-filter: a term naming a restart pair; the stop says to run it as a restart target.
said = io.StringIO()
real_err, sys.stderr = sys.stderr, said
try:
    code = fault.baseline(['main', 'aTest,aPair'], run_it=returns('[x] All 1 required tests passed :)\nthe filter term(s) aPair: matched no test of '
                                                                  'the main suite (another suite\'s, or misspelled)\nthe term aPair names restart '
                                                                  'test(s), which a plain run leaves out\n  tools/restart-test.sh main aPair\n'
                                                                  '  tools/restart-test.sh aero aPairToo\n', 3))
finally:
    sys.stderr = real_err
assert code == 3, 'a term naming a restart pair stops the baseline'
assert 'run each as "restart main aPair" (and aero aPairToo)' in said.getvalue(), said.getvalue()

with tempfile.TemporaryDirectory() as root:
    root = pathlib.Path(root)
    good, red, none, mod = root / 'good.py', root / 'red.py', root / 'none.py', root / 'mod.py'
    good.write_text('print("OK")\n')
    red.write_text('assert 1 == 2, "it was red"\n')
    none.write_text('print("Ran 0 tests in 0.000s")\n')
    mod.write_text('def add(a, b):\n    return a + b\n')
    assert fault.baseline(['tool', sys.executable, str(good)]) == 0, 'a green tool test'
    assert fault.baseline(['tool', sys.executable, str(red)]) == 3, 'a red tool test'
    assert fault.baseline(['tool', sys.executable, str(none)]) == 3, 'a tool run with no test proves nothing'
    assert fault.baseline(['tool', sys.executable, str(root / 'missing.py')]) == 3, 'a script that is not there proves nothing'
    # The whole command: a red test stops it with 3 before any fault goes in, and says why.
    here = os.path.dirname(os.path.abspath(__file__))
    # Its own backup (n1201g-fault-self-test-backup): under an outer fault check of this test, the repository's backup is in.
    own = {**os.environ, 'VR_FAULT_BACKUP': str(root / 'backup.json')}
    moved = subprocess.run([sys.executable, '-c', 'import fault; print(fault.BACKUP)'], capture_output=True, text=True, env=own, cwd=here)
    assert moved.stdout.strip() == str(root / 'backup.json'), ('VR_FAULT_BACKUP moves the backup', moved.stdout, moved.stderr)
    plain_backup = {k: v for k, v in os.environ.items() if k != 'VR_FAULT_BACKUP'}
    kept = subprocess.run([sys.executable, '-c', 'import fault; print(fault.BACKUP)'], capture_output=True, text=True, env=plain_backup, cwd=here)
    assert kept.stdout.strip() == str(pathlib.Path(here).parent / '.fault-backup.json'), ('the backup is the repository\'s by default', kept.stdout)
    stopped = subprocess.run([sys.executable, os.path.join(here, 'fault.py'), f'tool {sys.executable} {red}', str(mod), 'a + b', 'a - b'],
                             capture_output=True, text=True, env=own)
    assert stopped.returncode == 3, (stopped.returncode, stopped.stdout, stopped.stderr)
    assert 'fails before any fault' in stopped.stderr, stopped.stderr
    assert mod.read_text() == 'def add(a, b):\n    return a + b\n', 'a red baseline left a fault in'
    # Its runs are scratch ones, so tools/gametest.sh keeps the log from before them as .prev (n1201d-gametest-log-prev): a test that
    # is green only with VR_GAMETEST_SCRATCH=1 passes its baseline, and the fault, which it does not read, is not caught (1, not 3).
    scratch = root / 'scratch.py'
    scratch.write_text('import os\nassert os.environ.get("VR_GAMETEST_SCRATCH") == "1", "not a scratch run"\nprint("OK")\n')
    plain = {k: v for k, v in own.items() if k != 'VR_GAMETEST_SCRATCH'}
    marked = subprocess.run([sys.executable, os.path.join(here, 'fault.py'), f'tool {sys.executable} {scratch}', str(mod), 'a + b', 'a - b'],
                            capture_output=True, text=True, env=plain)
    assert marked.returncode == 1, ('fault.py runs its tests as scratch runs', marked.returncode, marked.stdout, marked.stderr)
    assert mod.read_text() == 'def add(a, b):\n    return a + b\n', 'a fault left in'

# The datagen kind (idea t1122b-fault-datagen): runData under the fault, caught when src/generated comes out different, and the tree is
# put back whatever happened. A stand-in "runData" writes out.json from mod.py.
assert fault.command(['datagen']) == ['./gradlew', 'runData', '-q'], 'datagen runs runData'
assert fault.command(['datagen'], warm=True) == fault.command(['datagen']), 'datagen is never warm'
with tempfile.TemporaryDirectory() as root:
    root = pathlib.Path(root)
    generated = root / 'generated'
    saved = root / 'saved'
    (generated / 'resources' / 'deep').mkdir(parents=True)
    (generated / 'resources' / '.cache').mkdir()
    (generated / 'resources' / 'deep' / 'keep.json').write_text('{"keep": 1}')
    (generated / 'resources' / '.cache' / 'cache').write_text('abc')
    (generated / 'resources' / 'out.json').write_text('3')
    mod = root / 'mod.py'
    gen = root / 'gen.py'
    mod.write_text('def add(a, b):\n    return a + b\n')
    gen.write_text('import sys, os\nsys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))\nimport mod\n'
                   'open(os.path.join(sys.argv[1], "resources", "out.json"), "w").write(str(mod.add(1, 2)))\n')
    # -B: no compiled mod.py kept between the faults (a fault of the same size in the same second would run as the one before it)
    run = [sys.executable, '-B', str(gen), str(generated)]
    backup = root / 'backup.json'

    def tree():
        return {str(p.relative_to(generated)): (p.read_bytes() if p.is_file() else None) for p in sorted(generated.rglob('*'))}

    # generated_changes: added, removed, changed (even a same-size one), nested, and nothing.
    before = tree()
    shutil.copytree(generated, root / 'other')
    assert fault.generated_changes(generated, root / 'other') == [], 'the same tree has no changes'
    (root / 'other' / 'resources' / 'new.json').write_text('{}')
    (root / 'other' / 'resources' / 'deep' / 'keep.json').write_text('{"keep": 2}')
    (root / 'other' / 'resources' / '.cache' / 'cache').unlink()
    # datagen's .cache (git ignores it) is no change, gone or different: only the two files are
    assert fault.generated_changes(generated, root / 'other') == ['resources/deep/keep.json', 'resources/new.json'], (
        fault.generated_changes(generated, root / 'other'))
    shutil.rmtree(root / 'other')
    # A file of the same size and time with other bytes (dircmp's quick look calls it the same): read and seen.
    shutil.copytree(generated, root / 'same')
    odd = root / 'same' / 'resources' / 'out.json'
    stat = (generated / 'resources' / 'out.json').stat()
    odd.write_text('9')
    os.utime(odd, ns=(stat.st_atime_ns, stat.st_mtime_ns))
    assert fault.generated_changes(generated, root / 'same') == ['resources/out.json'], fault.generated_changes(generated, root / 'same')
    shutil.rmtree(root / 'same')

    # snapshot and restore: the tree comes back exactly, with what a run added gone and what it removed back.
    fault.snapshot_generated(generated, saved)
    (generated / 'resources' / 'junk.json').write_text('x')
    (generated / 'resources' / 'deep' / 'keep.json').unlink()
    assert fault.restore_generated(generated, saved) is True and tree() == before and not saved.exists(), 'the tree was not put back'
    assert fault.restore_generated(generated, saved) is False, 'nothing to put back'
    fault.snapshot_generated(generated, saved)
    try:
        fault.snapshot_generated(generated, saved)
        raise AssertionError('a second snapshot went over the first')
    except SystemExit as refused:
        assert refused.code == 2, refused.code
    fault.restore_generated(generated, saved)

    # the verdict
    assert fault.datagen_verdict('', 0, ['a.json']) == ('caught', ['src/generated/a.json']), 'a changed file is a catch'
    assert fault.datagen_verdict('', 0, []) == ('passed', []), 'the same files are not'
    assert fault.datagen_verdict('boom\n', 1, ['a.json'])[0] == 'nothing', 'a failed runData proves nothing, whatever changed'
    assert fault.datagen_verdict('', None, [])[0] == 'nothing', 'a run that ran out of time proves nothing'

    # end to end: 0 caught, 1 not caught, 3 proved nothing; the code and the tree are back after each.
    assert fault.one_datagen(run, fault.plan([(mod, 'a + b', 'a - b')]), backup, generated, saved) == 0, 'a wrong sum written to the generated file is caught'
    assert fault.one_datagen(run, fault.plan([(mod, 'a + b', 'b + a')]), backup, generated, saved) == 1, 'a fault that writes the same file is not caught'
    assert fault.one_datagen(run, fault.plan([(mod, 'a + b', 'a +')]), backup, generated, saved) == 3, 'a runData that fails proves nothing'
    assert mod.read_text() == 'def add(a, b):\n    return a + b\n' and not backup.exists(), 'every fault was put back'
    assert tree() == before and not saved.exists(), 'a datagen run left src/generated changed'

    # the baseline: runData with no fault must change nothing.
    (generated / 'resources' / 'out.json').write_text('9')
    stale = tree()
    assert fault.baseline_datagen(run, generated=generated, saved=saved) == 3, 'a tree runData would change is a stale baseline'
    assert tree() == stale, 'the baseline left its output behind'
    (generated / 'resources' / 'out.json').write_text('3')
    assert fault.baseline_datagen(run, generated=generated, saved=saved) == 0, 'a tree runData writes again as it is is green'
    gen.write_text('import sys\nsys.exit(1)\n')
    assert fault.baseline_datagen([sys.executable, '-B', str(gen)], generated=generated, saved=saved) == 3, 'a runData that fails proves nothing'
    assert tree() == before and not saved.exists()


# A fault of a chain that is not caught, or proves nothing, runs again at once, and the second run is its verdict (known issue L211: a
# fault missed in a chain was caught alone); the first run's whole output is kept to read, and dropped when it was caught.
with tempfile.TemporaryDirectory() as root:
    logs = pathlib.Path(root)

    def runs(*codes):
        calls = []

        def run_one(target, edits, warm=False, keep=None):
            calls.append(keep)
            if keep:
                keep.write_text(f'run {len(calls)}')
            return codes[len(calls) - 1]
        return run_one, calls

    run_one, calls = runs(0)
    assert fault.chained(1, ['main', 'a'], [], run_one=run_one, logs=logs) == 0 and len(calls) == 1, 'a caught fault runs once'
    assert not (logs / 'fault-chain-1.log').exists(), "a caught fault's output is not kept"
    run_one, calls = runs(1, 0)
    assert fault.chained(2, ['main', 'a'], [], run_one=run_one, logs=logs) == 0, 'caught when run again'
    assert calls == [logs / 'fault-chain-2.log', None], calls
    assert (logs / 'fault-chain-2.log').read_text() == 'run 1', "the miss's own output is kept, not the second run's"
    run_one, calls = runs(3, 3)
    assert fault.chained(3, ['unit', 'B'], [], run_one=run_one, logs=logs) == 3 and len(calls) == 2, 'proved nothing twice'
    run_one, calls = runs(1, 1)
    assert fault.chained(4, ['main', 'a'], [], run_one=run_one, logs=logs) == 1 and len(calls) == 2, 'a real miss stays a miss'

# `--group`: several faults in one server run, each caught only by a test it names.
assert fault.options(['--group', '--no-baseline', 'main a']) == (False, True, False, ['main a']), '--group comes off with the rest'
assert fault.wants_groups(['--full', '--group', 'main a']) and not fault.wants_groups(['main a', 'F', '--group', 'n']) and not fault.wants_groups([]), \
    'only a flag before the first fault asks for groups'
assert fault.tests_of(['main', 'aTest,bTest']) == ['aTest', 'bTest'] and fault.tests_of(['aero', 'aTest']) == ['aTest'], 'named one by one'
assert [fault.tests_of(t) for t in (['main', 'LinkGameTests'], ['main', 'aTest,Link'], ['main', 'a*'], ['unit', 'aTest'], ['restart', 'main', 'aTest'])] == [None] * 5, \
    'a class, a pattern, and a run that is no plain GameTest run'
with tempfile.TemporaryDirectory() as root:
    code, other = pathlib.Path(root, 'Code.java'), pathlib.Path(root, 'Other.java')
    code.write_text('a = 1; b = 2; c = 3; d = 4;\n')
    other.write_text('b = 2;\n')
    many = [pathlib.Path(root, f'Many{i}.java') for i in range(20)]
    for path in many:
        path.write_text('x;\n')

    def f(tests, *edits, suite='main'):
        return [suite, tests], [(path, old, new) for path, old, new in edits]

    a, b = f('aTest', (code, 'a = 1', 'a = 0')), f('bTest', (other, 'b = 2', 'b = 0'))
    assert fault.groups([a, b]) == [[0, 1]], 'two tests: one group'
    assert fault.groups([a, f('aTest,bTest', (other, 'b = 2', 'b = 0'))]) == [[0], [1]], 'a test that both name could not say which fault it met'
    assert fault.groups([a, f('bTest', (other, 'b = 2', 'b = 0'), suite='aero')]) == [[0], [1]], 'two suites are two servers'
    assert fault.groups([a, f('cTest', (code, 'b = 2', 'b = 0')), b]) == [[0, 1, 2]], 'two places of one file can be in at once'
    assert fault.groups([a, f('cTest', (pathlib.Path(root, '.', 'Code.java'), 'a = 1; b', 'a; b')), b]) == [[0, 2], [1]], \
        'two faults on one text cannot, however the path is written, and the next still shares'
    assert fault.groups([f('LinkGameTests', (code, 'a = 1', 'a = 0')), b, a]) == [[0], [1, 2]], 'a class runs alone, whatever comes after it'
    sizes = [len(g) for g in fault.groups([f(f't{i}', (many[i], 'x;', '')) for i in range(20)])]
    assert sizes == [10, 10], sizes
    sizes = [len(g) for g in fault.groups([f(f't{i},u{i},v{i}', (many[i], 'x;', '')) for i in range(6)])]
    assert sizes == [3, 3], f'more tests than the run prints lines for: {sizes}'
    assert fault.group_baselines([a, b, a, f('LinkGameTests'), f('LinkGameTests'), f('zTest', suite='aero')]) == [
        ['main', 'aTest,bTest'], ['aero', 'zTest'], ['main', 'LinkGameTests']], 'each test once, one run a suite'

    ran = []

    def answers(*lines):
        def faulted(run, changes, backup=None):
            ran.append((run, {path.name: text for path, (_, text) in changes.items()}))
            return '\n'.join(lines), 1
        return faulted

    # Of any two faults of a group, each has a run with it in and the other out; no group takes as many runs as one by one.
    assert [len(fault.shares(list(range(n))) or []) for n in range(1, 11)] == [0, 0, 0, 0, 4, 4, 5, 5, 5, 5], 'the runs a group takes'
    for n in range(5, 11):
        runs = fault.shares(list(range(n)))
        assert all(any(i in run and j not in run for run in runs) for i in range(n) for j in range(n) if i != j), (n, runs)

    line = '[17:04:41] [Server thread/ERROR] [minecraft/LogTestReporter]: %s failed at 1, -60, 2! %s'
    five = [f(f't{i}', (many[i], 'x;', f'y{i};')) for i in range(5)]
    runs = fault.shares(list(range(5)))

    def server(breaks, silent=lambda inside: None):
        """A server whose test t<i> fails when any fault of breaks[i] is in; `silent` gives another output for some runs."""
        def faulted(run, changes, backup=None):
            inside = {i for i in range(5) if many[i] in changes}
            ran.append((run, inside, {path.name: text for path, (_, text) in changes.items()}))
            if silent(inside) is not None:
                return silent(inside), 1
            failed = [line % (f't{i}', f'by {sorted(breaks[i] & inside)}') for i in range(5) if breaks[i] & inside]
            return '\n'.join(failed + [f'{len(failed)} required tests failed' if failed else 'All 5 required tests passed :)']), 1
        return faulted

    def group(*args, faults=five):
        said = io.StringIO()
        with contextlib.redirect_stdout(said):
            caught = fault.grouped(list(range(5)), runs, faults, server(*args))
        return caught, said.getvalue()

    itself = [{i} for i in range(5)]
    caught, said = group(itself)
    assert caught == [0, 1, 2, 3, 4], said
    assert [inside for _, inside, _ in ran] == [set(run) for run in runs] and len(ran) == 4, ran
    assert all(run == ['tools/gametest.sh', 'main', 't0,t1,t2,t3,t4'] for run, _, _ in ran), 'every run has all the tests'
    assert all(texts == {f'Many{i}.java': f'y{i};\n' for i in inside} for _, inside, texts in ran), ran

    # The mistake of 2026-12-25: fault 2 (the first is 1) breaks fault 1's test, which its own fault does not. It is not caught.
    caught, said = group([{1}, {1}, {2}, {3}, {4}])
    assert caught == [1, 2, 3, 4], said
    assert 'fault 1: t0 failed without it too, with ' in said and '2' in said.split('with ')[1], said
    # Broken by both: only a run of its own can say so.
    assert group([{0, 1}, {1}, {2}, {3}, {4}])[0] == [1, 2, 3, 4], 'a test another fault breaks too proves nothing of its own here'
    # One that no fault breaks is not caught, and a hidden one neither.
    assert group([set(), {1}, {2}, {3}, {4}])[0] == [1, 2, 3, 4], 'not caught'
    # A run that did not compile, crashed or stopped short says nothing of the tests it is silent on.
    for output in ('Code.java:1: error: nope', 'the server ended with no test summary:', line % ('t9', 'and then it died')):
        caught, said = group(itself, lambda inside: output if inside == set(runs[0]) else None)
        assert set(caught) < set(range(5)) and 'proves nothing' in said, (output, caught)
        for i in caught:
            assert all(any(i not in run and j in run for run in runs[1:]) for j in range(5) if j != i), f'{i} was not told apart: {output}'

    # A fault that names several tests is caught by one: the others are named, for nothing showed that they need its code (2026-12-22).
    more = [f('t0,dTest', (many[0], 'x;', 'y0;'))] + five[1:]
    caught, said = group(itself, faults=more)
    assert caught == [0, 1, 2, 3, 4] and said.count('NOT SEEN TO FAIL, so not shown to need its code: dTest') == 1, said

    alone = []

    def run_alone(number, target, edits):
        alone.append(number)
        return {2: 1, 6: 0}[number]
    codes = fault.run_groups(five + [f('LinkGameTests', (code, 'c = 3', ''))], run_group=lambda numbers, runs, faults: [0, 2, 3, 4], run_alone=run_alone)
    assert codes == [0, 1, 0, 0, 0, 0] and alone == [2, 6], f'the one its group missed runs alone, and so does the one with no group: {alone}'
    alone.clear()
    assert fault.run_groups([a, b], run_group=None, run_alone=lambda number, target, edits: alone.append(number) or 0) == [0, 0] and alone == [1, 2], \
        'a small group would save nothing: one by one'

# A GameTest fault's whole output is written where `keep` says, as its chain run asks (the run itself stood in for).
with tempfile.TemporaryDirectory() as root:
    root = pathlib.Path(root)
    code = root / 'Code.java'
    code.write_text('a = 1;\n')
    kept = root / 'fault-chain-1.log'
    passed = '[x] All 1 required tests passed :)\nevery line of it\n'
    assert fault.one(['main', 'aTest'], [(code, 'a = 1', 'a = 2')], backup=root / 'b.json', keep=kept,
                     faulted=lambda run, changes, backup: (passed, 0)) == 1, 'a fault every test passed with is not caught'
    assert kept.read_text() == passed, "the run's whole output is kept"
    # One test of two failed: caught, and the other is named. A list longer than the lines a run prints says nothing of the rest.
    red = '[17:04:41] [Server thread/ERROR] [minecraft/LogTestReporter]: atestofours failed at 1, -60, 2! a is 0\n'
    for tests, last in (('aTest,bTest', 'NOT SEEN TO FAIL, so not shown to need its code: bTest'), ('aTest', 'Caught: 1 failed.'),
                        (','.join(f'{c}Test' for c in 'abcdefghijk'), 'Caught: 1 failed.'), ('LinkGameTests', 'Caught: 1 failed.')):
        said = io.StringIO()
        with contextlib.redirect_stdout(said):
            status = fault.one(['main', tests], [(code, 'a = 1', 'a = 2')], backup=root / 'b.json', faulted=lambda run, changes, backup: (red, 1))
        assert status == 0 and said.getvalue().splitlines()[-1] == last, (tests, said.getvalue())

# --lane (n1201c-heavy-light-lane): a chain of unit and tool faults is light, one with a GameTest, restart or datagen fault is heavy,
# each tool target's command is named for tools/light.sh to check, and a command line a run would refuse is refused here too.
here = os.path.dirname(os.path.abspath(__file__))
assert fault.lane(['unit *A', 'A.java', 'o', 'n']) == ('light', []), 'a unit fault is light'
assert fault.lane(['--no-baseline', '--full', 'unit *A', 'A.java', 'o', 'n', '--', f'tool {sys.executable} tools/test_fault.py', 'B.py', 'o', 'n']) \
    == ('light', [[sys.executable, 'tools/test_fault.py']]), 'unit and tool faults are light, and the tool command is named'
for heavy in (['main aTest'], ['aero aTest'], ['restart main aTest'], ['datagen']):
    assert fault.lane(['unit *A', 'A.java', 'o', 'n', '--', *heavy, 'B.java', 'o', 'n'])[0] == 'heavy', f'{heavy[0]} beside a unit fault is heavy'
    assert fault.lane(['--warm', *heavy, 'B.java', 'o', 'n'])[0] == 'heavy', f'{heavy[0]} alone is heavy'
for wrong in (['unit *A', 'A.java', 'o'], ['bogus x', 'A.java', 'o', 'n']):
    try:
        fault.lane(wrong)
        raise AssertionError(f'--lane read {wrong} as a run would refuse it')
    except SystemExit as stop:
        assert stop.code == 2, stop.code
said = subprocess.run([sys.executable, os.path.join(here, 'fault.py'), '--lane', 'unit *A', 'A.java', 'o', 'n', '--', 'main b', 'B.java', 'o', 'n'],
                      capture_output=True, text=True)
assert (said.returncode, said.stdout) == (0, 'heavy\n'), (said.returncode, said.stdout, said.stderr)
said = subprocess.run([sys.executable, os.path.join(here, 'fault.py'), '--lane', f'tool {sys.executable} tools/test_light.sh', 'A.py', 'o', 'n'],
                      capture_output=True, text=True)
assert said.stdout == f'light\ntool {sys.executable} tools/test_light.sh\n', said.stdout

said = subprocess.run([sys.executable, os.path.join(here, 'fault.py'), 'main b', 'B.java', 'o', 'n'], capture_output=True, text=True,
                      env={**os.environ, 'VR_LIGHT_LANE': '1'})
assert said.returncode == 2 and 'tools/heavy.sh' in said.stderr, ('a GameTest fault in the light lane is refused', said.returncode, said.stderr)

# Under the light lane a unit fault runs on fastTest, which boots no game, and reads fastTest's results; one that runs no test there says
# it may be off fastTest's list.
assert fault.command(['unit', '*T'], light=True) == ['./gradlew', 'fastTest', '-q', '--rerun', '--tests', '*T'], 'a light unit fault runs on fastTest'
assert fault.command(['unit', '*T'], light=False)[1] == 'test', 'a heavy unit fault runs the full test task'
assert fault.command(['main', 'aTest'], light=True)[0] == 'tools/gametest.sh', 'the lane changes only a unit fault'
with tempfile.TemporaryDirectory() as root:
    root = pathlib.Path(root)
    code = root / 'Code.java'
    code.write_text('a = 1;\n')
    seen = {}
    real_results = fault.unit_results
    try:
        fault.LIGHT = True
        fault.unit_results = lambda since, folder=None: (0, [])
        assert fault.one(['unit', '*Off'], [(code, 'a = 1', 'a = 2')], backup=root / 'b.json',
                         faulted=lambda run, changes, backup: seen.setdefault('run', run) and ('the last line\n', 1)) == 3, 'a light run of no test proves nothing'
        assert seen['run'][1] == 'fastTest', seen
        said = PRINTED.getvalue().splitlines()[-2:]
        assert "off fastTest's list" in said[0] and said[1] == 'the last line', said
        assert fault.baseline(['unit', '*Off'], run_it=lambda run, env=None: ('', 1)) == 3, 'a light baseline of no test proves nothing'
        assert "off fastTest's list" in PRINTED.getvalue().splitlines()[-1], PRINTED.getvalue().splitlines()[-1]
        assert fault.unit_folder().name == 'fastTest', 'a light unit fault reads fastTest\'s results'
        # After a green baseline the test is on fastTest's list: a run of no test is a JVM that died, and its last lines are shown.
        fault.BASELINE_RAN = True
        start = len(PRINTED.getvalue())
        assert fault.one(['unit', '*On'], [(code, 'a = 1', 'a = 2')], backup=root / 'b.json',
                         faulted=lambda run, changes, backup: ('java.lang.StackOverflowError\nthe JVM died\n', 1)) == 3, 'a dead run proves nothing'
        said = PRINTED.getvalue()[start:]
        assert "off fastTest's list" not in said and 'died' in said and 'the JVM died' in said, said
        # A unit fault the light lane did not catch says fastTest's excluded classes never ran; under the heavy lane it does not.
        fault.unit_results = lambda since, folder=None: (2, [])
        start = len(PRINTED.getvalue())
        assert fault.one(['unit', '*Some*'], [(code, 'a = 1', 'a = 2')], backup=root / 'b.json',
                         faulted=lambda run, changes, backup: ('', 0)) == 1, 'a light fault every test passed with is not caught'
        assert 'tools/heavy.sh' in PRINTED.getvalue()[start:], PRINTED.getvalue()[start:]
        fault.LIGHT = False
        start = len(PRINTED.getvalue())
        assert fault.one(['unit', '*Some*'], [(code, 'a = 1', 'a = 2')], backup=root / 'b.json',
                         faulted=lambda run, changes, backup: ('', 0)) == 1, 'a heavy fault every test passed with is not caught'
        assert 'light lane' not in PRINTED.getvalue()[start:], PRINTED.getvalue()[start:]
    finally:
        fault.LIGHT = False
        fault.BASELINE_RAN = False
        fault.unit_results = real_results

# A unit filter that may match a class fastTest leaves out is heavy: in the light lane that part of the filter would never run.
names = ['com.x.replicator.ReplicatorLogicTest', 'com.x.link.LinkStateTest']
assert fault.off_fast('*Replicator*', names) == names[:1], 'a wildcard over an excluded class matches it'
assert fault.off_fast('LinkStateTest', names) == names[1:], 'a simple name matches'
assert fault.off_fast('com.x.link.LinkStateTest', names) == names[1:], 'a full name matches'
assert fault.off_fast('*ReplicatorLogicTest.someMethod', names) == names[:1], 'a method of an excluded class matches'
assert fault.off_fast('*FlightPhysicsTest', names) == [] and fault.off_fast('*replicator*Flight*', names) == [], 'other classes do not'
assert fault.lane(['unit *Replicator*', 'A.java', 'o', 'n'], excluded=names)[0] == 'heavy', 'a filter matching an excluded class is heavy'
assert fault.lane(['unit *Flight*', 'A.java', 'o', 'n', '--', 'unit *Replicator*', 'B.java', 'o', 'n'], excluded=names)[0] == 'heavy'
assert fault.lane(['unit *Flight*', 'A.java', 'o', 'n'], excluded=names)[0] == 'light', 'a filter matching none is light'
real = fault.fast_excluded()
assert len(real) > 5 and all('.' in name for name in real), ('fastTest\'s exclude list is read from build.gradle, full names', real)
assert fault.lane([f'unit *{real[0].rsplit(".", 1)[1]}', 'A.java', 'o', 'n'])[0] == 'heavy', 'the real exclude list is read'
assert fault.unit_folder().name == 'test', 'a heavy unit fault reads the test task\'s results'

# --check reads a faults file as a run would and runs nothing: an old text not there once, or an unknown target, is exit 2; a fault line
# with no "--" before it is exit 1, naming its line; a file a run would take is exit 0 (n1215m-da-fault-check).
with tempfile.TemporaryDirectory() as root:
    root = pathlib.Path(root)
    a, b = root / 'A.java', root / 'B.java'
    a.write_text('one two\n')
    b.write_text('three\nthree\n')
    good = root / 'good.txt'
    good.write_text(f"# two faults\nsame-test: main aTest\n{a} 'one' 'won' --\n{a} 'two\n' ''\n")
    joined = root / 'joined.txt'
    joined.write_text(f"same-test: main aTest\n{a} 'one' 'x'\n\n# a comment between\n{a} 'two' 'y' --\n{a} 'one' 'z'\n")
    shaped = root / 'shaped.txt'
    shaped.write_text(f"\"main aTest\" {a} 'one' 'x'\n\"main aTest\" {a} 'two' 'y'\n")
    broken = root / 'broken.txt'
    broken.write_text(f"\"main aTest\" {b} 'three' 'x' --\n\"main aTest\" {a} 'gone' 'x' --\n\"bogus\" {a} 'one' 'x'\n")

    def checked(path):
        return subprocess.run([sys.executable, os.path.join(here, 'fault.py'), '--check', '--file', str(path)], capture_output=True, text=True)

    said = checked(good)
    assert (said.returncode, said.stdout) == (0, '2 faults, each can go in.\n'), ('a good file passes', said.returncode, said.stdout, said.stderr)
    assert fault.unseparated(good) == [], 'a fault whose quote runs on to the next line is one fault'
    said = checked(joined)
    assert said.returncode == 1 and f'{joined}:5:' in said.stdout and f'{joined}:6:' not in said.stdout, \
        ('a fault line with no -- before it is named, a comment and blank line between are no --', said.returncode, said.stdout)
    said = checked(shaped)
    assert said.returncode == 2 and f'{shaped}:2:' in said.stdout, ('a missing -- between faults that name their tests is named too', said.stdout)
    said = checked(broken)
    assert said.returncode == 2 and '[1, 2, 3]' in said.stderr and 'there 2 times' in said.stderr and 'there 0 times' in said.stderr \
        and 'Run what?' in said.stderr, ('every fault that cannot go in is named', said.returncode, said.stderr)
    assert a.read_text() == 'one two\n' and b.read_text() == 'three\nthree\n', '--check writes nothing'
    said = subprocess.run([sys.executable, os.path.join(here, 'fault.py'), '--check', 'main aTest', str(a), 'one', 'x'], capture_output=True, text=True)
    assert (said.returncode, said.stdout) == (0, '1 faults, each can go in.\n'), ('a command line is checked too', said.stdout, said.stderr)

CRASH = (
    "[12:00:01] [Server thread/ERROR] [minecraft/MinecraftServer]: Encountered an unexpected exception\n"
    "java.lang.IllegalStateException: ticking the level\n"
    "\tat TRANSFORMER/minecraft@1.21.1/net.minecraft.server.MinecraftServer.tickServer(MinecraftServer.java:900)\n"
    "Caused by: java.lang.NullPointerException: Cannot invoke \"Object.toString()\" because \"held\" is null\n"
    "\tat TRANSFORMER/void_reclaimer@0.1/com.voidreclaimer.space.hold.Holder.tick(Holder.java:42)\n"
    "\tat TRANSFORMER/void_reclaimer@0.1/com.voidreclaimer.space.hold.Holds.tickAll(Holds.java:17)\n")
assert fault.crash_cause(CRASH, ['src/main/java/com/voidreclaimer/space/hold/Holds.java']) == \
    'java.lang.NullPointerException: Cannot invoke "Object.toString()" because "held" is null, at com.voidreclaimer.space.hold.Holds.tickAll(Holds.java:17)', \
    ('the frame in the faulted file wins', fault.crash_cause(CRASH, ['x/Holds.java']))
assert fault.crash_cause(CRASH, ['x/Other.java']).endswith(', at com.voidreclaimer.space.hold.Holder.tick(Holder.java:42)'), \
    'no faulted frame: the first frame of ours'
assert fault.crash_cause(CRASH.replace('com.voidreclaimer.', 'org.other.'), []) == \
    'java.lang.IllegalStateException: ticking the level, at net.minecraft.server.MinecraftServer.tickServer(MinecraftServer.java:900)', \
    'no frame of ours: the first exception and its first frame'
assert fault.crash_cause('Exception in thread "main" java.lang.StackOverflowError\n') == 'java.lang.StackOverflowError', 'a bare one'
assert fault.crash_cause('BUILD FAILED\nno exception here\n') is None, 'no exception, no cause'
with tempfile.TemporaryDirectory() as crashed:
    holds = pathlib.Path(crashed) / 'Holds.java'
    holds.write_text('int a = 1;\n')
    err = io.StringIO()
    with contextlib.redirect_stderr(err), contextlib.redirect_stdout(io.StringIO()):
        verdict = fault.one(['main', 'aTest'], [(holds, 'a = 1', 'a = 2')], backup=pathlib.Path(crashed) / 'b.json',
                            faulted=lambda run, changes, backup: (CRASH, 1))
    assert verdict == 3 and 'It died of java.lang.NullPointerException' in err.getvalue() \
        and '(Holds.java:17)' in err.getvalue(), ('a run that crashed names its exception and line', verdict, err.getvalue())

# A crash the caller named is a caught fault; an unnamed one, another one, an old log's or a word of the log outside the crash is not
# (n1226x-i-fault-named-crash).
target = fault.target_of('aero aTest crash: "held" is null')
assert (list(target), target.crash) == (['aero', 'aTest'], '"held" is null'), ('the crash is split off', list(target), target.crash)
assert fault.target_of('main aTest').crash is None, 'no crash named'
assert list(fault.target_of('tool ./x crash: y')) == ['tool', './x', 'crash:', 'y'], "a tool's own words stay its own"
try:
    fault.target_of('main aTest crash: ')
    raise AssertionError('a crash with no text was taken')
except SystemExit as error:
    assert error.code == 2, error.code
edit = lambda n: [(pathlib.Path('/nowhere'), str(n), 'x')]
real_fit, fault.fit = fault.fit, lambda edits: True
assert fault.groups([(fault.target_of('main aTest'), edit(1)), (fault.target_of('main bTest crash: gone'), edit(2)),
                     (fault.target_of('main cTest'), edit(3))]) == [[0, 2], [1]], 'a named crash shares no server run'
fault.fit = real_fit
with tempfile.TemporaryDirectory() as crashed:
    folder = pathlib.Path(crashed)
    holds, log = folder / 'Holds.java', folder / 'gametest-aero.log'
    holds.write_text('int a = 1;\n')
    full = ('[12:00:00] [Server thread/INFO] [x/]: a line before says left over\n' + CRASH
            + '[12:00:02] [Server thread/ERROR] [minecraft/MinecraftServer]: This crash report has been saved to: x\n'
            + '\tMod List: left over\nBUILD FAILED in 9s\n')

    def crash_run(first, text=full, output='the server ended with no test summary:\n', age=0):
        def faulted(run, changes, backup):
            log.write_text(text)
            if age:
                os.utime(log, (time.time() - age, time.time() - age))
            return output, 1
        err, out = io.StringIO(), io.StringIO()
        with contextlib.redirect_stderr(err), contextlib.redirect_stdout(out):
            code = fault.one(fault.target_of(first), [(holds, 'a = 1', 'a = 2')], backup=folder / 'b.json', faulted=faulted, logs=folder)
        return code, out.getvalue() + err.getvalue()

    said = crash_run('aero aTest crash: "held" is null')
    assert said[0] == 0 and 'Caught: the server crashed as named.' in said[1], ('the named crash', said)
    said = crash_run('restart aero aTest crash: "held" is null')
    assert said[0] == 0, ("a restart test's crash", said)
    said = crash_run('aero aTest crash: another message')
    assert said[0] == 3 and "not with 'another message'" in said[1] and 'NullPointerException' in said[1], ('another crash', said)
    assert crash_run('aero aTest crash: left over')[0] == 3, 'a word outside the crash'
    assert crash_run('aero aTest')[0] == 3, 'a crash nobody named'
    assert crash_run('aero aTest crash: "held" is null', age=600)[0] == 3, "an older run's log"
    assert crash_run('aero aTest crash: "held" is null', output='All 1 required tests passed\n')[0] == 1, 'the tests passed'
    assert crash_run('aero aTest crash: gone', output='[x] [y] aTest failed at 1, 2, 3! no\n1 required tests failed\n')[0] == 0, \
        'a failed test is still a caught fault'

sys.stdout, sys.stderr = REAL_OUT, REAL_ERR
print('ok fault.py')
