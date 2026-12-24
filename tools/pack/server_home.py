#!/usr/bin/env python3
"""A server that stays up: a permanent home for the folder `cf_pack.py server --docker` makes, with backups (server-home).

    python3 tools/pack/server_home.py setup HOME --from PACK    a new home: the pack's server folder copied in, server.properties with
                                                     the whitelist and online mode on, a remote console only this machine reaches
                                                     (its password made here), and hourly backups as a systemd user timer. It never
                                                     accepts the EULA and never starts the server.
    python3 tools/pack/server_home.py update HOME --from PACK   a newer pack: backs up, then swaps the mods, libraries and start files;
                                                     the world, the configs and the player lists stay. The server must be stopped.
    python3 tools/pack/server_home.py backup HOME    one backup now, with the server running or not
    python3 tools/pack/server_home.py list HOME      the backups, newest last
    python3 tools/pack/server_home.py check HOME [NAME]     reads a whole backup back (the newest unless named): every chunk unpacks
    python3 tools/pack/server_home.py restore HOME NAME     puts a backup's world back; the server must be stopped. The world there now
                                                     is moved to replaced/, never deleted.
    python3 tools/pack/server_home.py console HOME "command"    one command on the running server's console

A backup is the world folder, the configs and the player lists as HOME/backups/world-<date-time>.tar.gz. With the server running it is
told to write everything and hold its saves (save-off, save-all flush), the folder is copied, and saves go on again before the slow
part, the packing. The copy shares its blocks with the world where the disk can (btrfs, xfs), so it takes a moment: that matters, as
the mod writes some chunks at once whether or not saves are held (link/WorldWrites). A backup whose chunks do not all unpack is
kept with "-BAD" in its name, and the command fails.

Kept: the newest 24, then the newest of each of the last 14 days, then of each of the last 8 weeks.
"""
import argparse, datetime, gzip, os, re, secrets, shutil, socket, struct, subprocess, sys, tarfile, zlib

LISTS = ('whitelist.json', 'ops.json', 'banned-players.json', 'banned-ips.json', 'server.properties', 'usercache.json')
PACK_PARTS = ('mods', 'libraries', 'run.sh', 'run.bat')
STAMP = '%Y%m%d-%H%M%S'
NAME = re.compile(r'^world-(\d{8}-\d{6})(-BAD)?\.tar\.gz$')
RCON_PORT = 25575


# --- the server's console

def props(home):
    with open(os.path.join(home, 'server.properties'), encoding='utf-8') as f:
        return dict(l.rstrip('\n').split('=', 1) for l in f if '=' in l and not l.startswith('#'))


def _packet(kind, text):
    body = struct.pack('<ii', 7, kind) + text.encode() + b'\0\0'
    return struct.pack('<i', len(body)) + body


def _exactly(sock, n):
    data = b''
    while len(data) < n:
        part = sock.recv(n - len(data))
        if not part:
            raise ConnectionError('the server closed its console')
        data += part
    return data


def console(home, command, timeout=120):
    """The reply to one command. ConnectionRefusedError when no server listens."""
    p = props(home)
    with socket.create_connection(('127.0.0.1', int(p.get('rcon.port', RCON_PORT))), timeout=timeout) as s:
        for kind, text in ((3, p.get('rcon.password', '')), (2, command)):
            s.sendall(_packet(kind, text))
            body = _exactly(s, struct.unpack('<i', _exactly(s, 4))[0])
            if struct.unpack('<i', body[:4])[0] == -1:
                raise SystemExit('server_home: the console refused the password in server.properties')
        return body[8:-2].decode('utf-8', 'replace')


def world_dir(home):
    return os.path.join(home, props(home).get('level-name') or 'world')


def running(home):
    """Whether a server has this world open: Minecraft holds a lock on session.lock while it runs, in a container too."""
    path = os.path.join(world_dir(home), 'session.lock')
    if not os.path.exists(path):
        return False
    import fcntl
    with open(path, 'r+b') as f:
        try:
            fcntl.lockf(f, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError:
            return True
    return False


# --- a backup

def bad_chunks(region):
    """What is wrong in one .mca file, as lines: a chunk outside the file, or one that does not unpack."""
    with open(region, 'rb') as f:
        data = f.read()
    if not data:
        return []
    if len(data) < 8192:
        return ['shorter than its header']
    wrong = []
    for i in range(1024):
        at = struct.unpack_from('>I', data, i * 4)[0]
        start = (at >> 8) * 4096
        if at == 0:
            continue
        if start < 8192 or start + 5 > len(data):
            wrong.append(f'chunk {i} is outside the file')
            continue
        size, kind = struct.unpack_from('>IB', data, start)
        if kind & 128:
            continue  # kept in a .mcc file of its own
        packed = data[start + 5:start + 4 + size]
        try:
            if size < 1 or len(packed) != size - 1:
                raise ValueError('cut short')
            if kind == 1:
                gzip.decompress(packed)
            elif kind == 2:
                zlib.decompress(packed)
            elif kind not in (3, 4):
                raise ValueError(f'unknown packing {kind}')
        except (OSError, EOFError, ValueError, zlib.error) as e:
            wrong.append(f'chunk {i}: {e}')
    return wrong


def bad_world(world):
    """What does not read back in a world folder: level.dat, the player files and every chunk."""
    wrong = [] if os.path.exists(os.path.join(world, 'level.dat')) else ['level.dat: missing']
    for folder, _, files in os.walk(world):
        for name in files:
            path = os.path.join(folder, name)
            rel = os.path.relpath(path, world)
            if name.endswith('.mca'):
                wrong += [f'{rel}: {w}' for w in bad_chunks(path)]
            elif name == 'level.dat' or (os.path.basename(folder) == 'playerdata' and name.endswith('.dat')):
                try:
                    with gzip.open(path) as f:
                        f.read()
                except (OSError, EOFError, zlib.error) as e:
                    wrong.append(f'{rel}: {e}')
    return wrong


def copy_tree(src, dst):
    """A copy that shares the disk's blocks where it can, so it is done in a moment."""
    subprocess.run(['cp', '-a', '--reflink=auto', src, dst], check=True)


def keep(stamps):
    """Which of the backups' times to keep: the newest 24, the newest of each of 14 days, then of each of 8 weeks."""
    new = sorted(stamps, reverse=True)
    kept = set(new[:24])
    for key, most in ((lambda t: t.date(), 14), (lambda t: t.isocalendar()[:2], 8)):
        seen = {}
        for t in new:
            seen.setdefault(key(t), t)
        kept |= set(list(seen.values())[:most])
    return kept


def backups(home):
    d = os.path.join(home, 'backups')
    return sorted(n for n in os.listdir(d) if NAME.match(n)) if os.path.isdir(d) else []


def prune(home):
    """Deletes the good backups past keep(). One that did not read back is left for a person."""
    good = {datetime.datetime.strptime(NAME.match(n)[1], STAMP): n for n in backups(home) if not NAME.match(n)[2]}
    for t in set(good) - keep(good):
        os.remove(os.path.join(home, 'backups', good[t]))


def backup(home, now=None, say=print):
    world = world_dir(home)
    if not os.path.isdir(world):
        say('no world yet: nothing to back up')
        return None
    stamp = (now or datetime.datetime.now()).strftime(STAMP)
    folder = os.path.join(home, 'backups')
    stage = os.path.join(folder, f'.stage-{stamp}')
    os.makedirs(stage)
    try:
        live = running(home)
        try:
            if live:
                console(home, 'save-off')
                console(home, 'save-all flush')
            copy_tree(world, os.path.join(stage, 'world'))
        finally:
            if live:
                console(home, 'save-on')
        for name in LISTS + ('config',):
            if os.path.exists(os.path.join(home, name)):
                copy_tree(os.path.join(home, name), os.path.join(stage, name))
        wrong = bad_world(os.path.join(stage, 'world'))
        out = os.path.join(folder, f'world-{stamp}{"-BAD" if wrong else ""}.tar.gz')
        with tarfile.open(out + '.part', 'w:gz', compresslevel=3) as tar:
            tar.add(stage, arcname='.')
        os.replace(out + '.part', out)
    finally:
        shutil.rmtree(stage, ignore_errors=True)
    if wrong:
        raise SystemExit(f'server_home: {os.path.basename(out)} does not read back:\n  ' + '\n  '.join(wrong[:20]))
    prune(home)
    say(f'{os.path.basename(out)}: {os.path.getsize(out) / 1e6:.1f} MB, every chunk reads back')
    return os.path.basename(out)


def unpack(home, name, to):
    path = os.path.join(home, 'backups', name)
    if not NAME.match(name) or not os.path.exists(path):
        raise SystemExit(f'server_home: no backup {name}; see `list`')
    with tarfile.open(path) as tar:
        tar.extractall(to, filter='data')


def check(home, name=None, say=print):
    name = name or next((n for n in reversed(backups(home)) if not NAME.match(n)[2]), None)
    if not name:
        raise SystemExit('server_home: no backup yet')
    stage = os.path.join(home, 'backups', '.check')
    shutil.rmtree(stage, ignore_errors=True)
    try:
        unpack(home, name, stage)
        wrong = bad_world(os.path.join(stage, 'world'))
    finally:
        shutil.rmtree(stage, ignore_errors=True)
    if wrong:
        raise SystemExit(f'server_home: {name} does not read back:\n  ' + '\n  '.join(wrong[:20]))
    say(f'{name}: reads back whole')


def stopped(home):
    if running(home):
        raise SystemExit('server_home: the server is running: stop it first (docker compose down in its folder)')


def restore(home, name, say=print):
    stopped(home)
    stage = os.path.join(home, 'backups', '.restore')
    shutil.rmtree(stage, ignore_errors=True)
    unpack(home, name, stage)
    wrong = bad_world(os.path.join(stage, 'world'))
    if wrong:
        shutil.rmtree(stage)
        raise SystemExit(f'server_home: {name} does not read back, nothing was changed:\n  ' + '\n  '.join(wrong[:20]))
    world = world_dir(home)
    if os.path.exists(world):
        aside = os.path.join(home, 'replaced', os.path.basename(world) + '-' + datetime.datetime.now().strftime(STAMP))
        os.makedirs(os.path.dirname(aside), exist_ok=True)
        os.rename(world, aside)
        say(f'the world that was there is in {os.path.relpath(aside, home)}')
    os.rename(os.path.join(stage, 'world'), world)
    shutil.rmtree(stage)
    say(f'{name} is the world now (configs and player lists stay as they are; the backup holds its own)')


# --- the home

PROPERTIES = {
    'motd': 'Void Reclaimer', 'level-name': 'world', 'online-mode': 'true', 'white-list': 'true', 'enforce-whitelist': 'true',
    'spawn-protection': '0', 'allow-flight': 'true', 'max-players': '10', 'enable-rcon': 'true', 'rcon.port': str(RCON_PORT),
    'broadcast-rcon-to-ops': 'false', 'difficulty': 'normal',
}


def compose_for_home(text):
    """The pack's docker-compose.yml, changed for a server that stays: back after a reboot or a crash until it is stopped with
    docker compose, over IPv4 only (a home's IPv6 addresses can be reachable from outside), its console on this machine alone."""
    for old, new in (('restart: on-failure:3', 'restart: unless-stopped'),
                     ('      - "25565:25565"\n', f'      - "0.0.0.0:25565:25565"\n      - "127.0.0.1:{RCON_PORT}:{RCON_PORT}"\n')):
        if text.count(old) != 1:
            raise SystemExit(f'server_home: docker-compose.yml has no single "{old.strip()}": was it made by cf_pack.py server --docker?')
        text = text.replace(old, new)
    return text


def units(home, tool):
    q = lambda s: '"' + s.replace('\\', '\\\\').replace('"', '\\"').replace('%', '%%') + '"'
    return {
        'void-reclaimer-backup.service': f'[Unit]\nDescription=Back up the Void Reclaimer server\'s world\n\n[Service]\nType=oneshot\n'
                                         f'Nice=10\nExecStart=/usr/bin/python3 {q(tool)} backup {q(home)}\n',
        'void-reclaimer-backup.timer': '[Unit]\nDescription=Back up the Void Reclaimer server\'s world every hour\n\n[Timer]\n'
                                       'OnCalendar=hourly\nPersistent=true\n\n[Install]\nWantedBy=timers.target\n',
    }


def pack_ok(pack):
    missing = [n for n in PACK_PARTS + ('docker-compose.yml',) if not os.path.exists(os.path.join(pack, n))]
    if missing:
        raise SystemExit(f'server_home: {pack} lacks {", ".join(missing)}: make it with cf_pack.py server --docker')


def setup(home, pack, unit_dir=None, say=print):
    pack_ok(pack)
    if os.path.exists(home) and os.listdir(home):
        raise SystemExit(f'server_home: {home} is not empty: use update for a server that is there')
    os.makedirs(os.path.join(home, 'backups'), exist_ok=True)
    for n in PACK_PARTS + ('user_jvm_args.txt',):
        if os.path.exists(os.path.join(pack, n)):
            copy_tree(os.path.join(pack, n), os.path.join(home, n))
    with open(os.path.join(pack, 'docker-compose.yml'), encoding='utf-8') as f:
        text = compose_for_home(f.read())
    with open(os.path.join(home, 'docker-compose.yml'), 'w', encoding='utf-8') as f:
        f.write(text)
    path = os.path.join(home, 'server.properties')
    with open(os.open(path, os.O_WRONLY | os.O_CREAT, 0o600), 'w', encoding='utf-8') as f:
        f.write(''.join(f'{k}={v}\n' for k, v in {**PROPERTIES, 'rcon.password': secrets.token_urlsafe(24)}.items()))
    # The tool goes with the home, so the timer does not depend on a checkout that moves.
    tool = os.path.join(home, 'server_home.py')
    shutil.copy(os.path.abspath(__file__), tool)
    unit_dir = unit_dir or os.path.join(home, 'systemd')
    os.makedirs(unit_dir, exist_ok=True)
    for name, body in units(os.path.abspath(home), os.path.abspath(tool)).items():
        with open(os.path.join(unit_dir, name), 'w', encoding='utf-8') as f:
            f.write(body)
    say(f'{home} is ready. Not started, and the EULA is not accepted: that is for whoever runs it (docs/PLAYTEST.md, section 9f).')


def update(home, pack, say=print):
    pack_ok(pack)
    stopped(home)
    backup(home, say=say)
    aside = os.path.join(home, 'replaced', 'pack-' + datetime.datetime.now().strftime(STAMP))
    os.makedirs(aside)
    for n in PACK_PARTS:
        if os.path.exists(os.path.join(home, n)):
            os.rename(os.path.join(home, n), os.path.join(aside, n))
        copy_tree(os.path.join(pack, n), os.path.join(home, n))
    shutil.copy(os.path.abspath(__file__), os.path.join(home, 'server_home.py')) if os.path.dirname(os.path.abspath(__file__)) != os.path.abspath(home) else None
    say(f'updated; the old mods and libraries are in {os.path.relpath(aside, home)}. Give every player the matching pack.')


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest='cmd', required=True)
    for name in ('setup', 'update', 'backup', 'list', 'check', 'restore', 'console'):
        s = sub.add_parser(name)
        s.add_argument('home', type=os.path.abspath)
        if name in ('setup', 'update'):
            s.add_argument('--from', dest='pack', required=True, type=os.path.abspath)
        if name == 'check':
            s.add_argument('name', nargs='?')
        if name == 'restore':
            s.add_argument('name')
        if name == 'console':
            s.add_argument('command')
    a = ap.parse_args(argv)
    if a.cmd in ('setup', 'update'):
        {'setup': setup, 'update': update}[a.cmd](a.home, a.pack)
    elif a.cmd == 'backup':
        backup(a.home)
    elif a.cmd == 'list':
        for n in backups(a.home):
            print(f'{n}  {os.path.getsize(os.path.join(a.home, "backups", n)) / 1e6:.1f} MB')
    elif a.cmd == 'check':
        check(a.home, a.name)
    elif a.cmd == 'restore':
        restore(a.home, a.name)
    else:
        print(console(a.home, a.command))
    return 0


if __name__ == '__main__':
    sys.exit(main())
