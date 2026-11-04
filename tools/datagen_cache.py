#!/usr/bin/env python3
"""Drops each line of datagen's cache whose file on disk no longer matches it, so the next runData writes that file again.

    python3 tools/datagen_cache.py [GENERATED_DIR]     default src/generated/resources

Datagen skips a file when what it would write has the hash its cache remembers. After a checkout, stash or merge puts an
older file on disk, the cache still remembers the newer one, so runData writes nothing and the old file stays: a stale
en_us.json passed tools/verify.sh's data check that way on 2026-11-04. Lines whose file matches stay, so datagen still
removes files no provider writes any more. Prints how many lines it dropped. Test: python3 tools/test_datagen_cache.py.
"""
import hashlib
import os
import sys


def fresh(generated):
    cache = os.path.join(generated, '.cache')
    if not os.path.isdir(cache):
        return 0
    dropped = 0
    for name in sorted(os.listdir(cache)):
        path = os.path.join(cache, name)
        with open(path, encoding='utf-8') as f:
            lines = f.read().splitlines()
        kept = []
        for line in lines:
            parts = line.split(' ', 1)
            if line.startswith('//') or len(parts) != 2:
                kept.append(line)
                continue
            target = os.path.join(generated, parts[1])
            if os.path.isfile(target):
                with open(target, 'rb') as f:
                    if hashlib.sha1(f.read()).hexdigest() == parts[0]:
                        kept.append(line)
                        continue
            dropped += 1
        if len(kept) != len(lines):
            with open(path, 'w', encoding='utf-8') as f:
                f.write('\n'.join(kept) + '\n')
    return dropped


if __name__ == '__main__':
    root = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'generated', 'resources')
    print('%d stale cache lines dropped' % fresh(root))
