#!/usr/bin/env python3
"""Tests how tools/fault.py reads a unit run: from JUnit's XML, as Gradle's -q prints no test names. Old files don't count."""
import os
import sys
import tempfile
import pathlib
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
print('ok fault.py')
