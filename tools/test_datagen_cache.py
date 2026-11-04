#!/usr/bin/env python3
"""Tests tools/datagen_cache.py on a throwaway generated folder: a matching line stays, a changed or missing file's goes."""
import hashlib
import os
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import datagen_cache  # noqa: E402

with tempfile.TemporaryDirectory() as root:
    os.makedirs(os.path.join(root, '.cache'))
    os.makedirs(os.path.join(root, 'assets'))
    def write(name, body):
        with open(os.path.join(root, 'assets', name), 'w') as f:
            f.write(body)
        return hashlib.sha1(body.encode()).hexdigest()
    same = write('same.json', '{"a": 1}')
    write('changed.json', '{"b": 2}')
    old = hashlib.sha1(b'{"b": 1}').hexdigest()
    gone = hashlib.sha1(b'{"c": 3}').hexdigest()
    with open(os.path.join(root, '.cache', 'x'), 'w') as f:
        f.write('// 1.21.1\theader\n%s assets/same.json\n%s assets/changed.json\n%s assets/gone.json\n' % (same, old, gone))
    assert datagen_cache.fresh(root) == 2, 'should drop the changed and the missing file'
    with open(os.path.join(root, '.cache', 'x')) as f:
        lines = f.read().splitlines()
    assert lines == ['// 1.21.1\theader', '%s assets/same.json' % same], lines
    assert datagen_cache.fresh(root) == 0, 'a second run drops nothing'
print('ok datagen_cache.py')
