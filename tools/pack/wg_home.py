#!/usr/bin/env python3
"""wg_home.py: a private WireGuard link for a server that stays up, one connection per player (server-wireguard).

    python3 tools/pack/wg_home.py setup DIR --endpoint HOST[:PORT]   the server's own config, no player yet
    python3 tools/pack/wg_home.py add DIR NAME                       a player: DIR/players/NAME.conf, to hand to them alone
    python3 tools/pack/wg_home.py remove DIR NAME                    that player's connection stops working
    python3 tools/pack/wg_home.py endpoint DIR HOST[:PORT]           the address changed: every player's file is written again
    python3 tools/pack/wg_home.py list DIR

A player's connection reaches the game's port on this machine and nothing else: not the machine's other ports, not the home network, not the
other players. It only writes files in DIR; putting them in place takes sudo (docs/PLAYTEST.md, section 9g). DIR holds private keys: it is
refused inside a git checkout, and every file is readable by its owner alone.
"""
import argparse, base64, json, os, re, subprocess, sys

NET, IFACE, PORT, GAME = '10.77.0.', 'wg-vr', 51820, 25565
NAME = re.compile(r'[A-Za-z0-9_-]{1,32}')


def b64(raw):
    return base64.b64encode(raw).decode()


def key_pair():
    """A private and a public key as WireGuard writes them. Both of openssl's encodings end in the 32 bytes of the key."""
    der = subprocess.run(['openssl', 'genpkey', '-algorithm', 'X25519', '-outform', 'DER'], check=True, capture_output=True).stdout
    pub = subprocess.run(['openssl', 'pkey', '-inform', 'DER', '-pubout', '-outform', 'DER'], input=der, check=True, capture_output=True).stdout
    return b64(der[-32:]), b64(pub[-32:])


def in_checkout(path):
    path = os.path.abspath(path)
    while path != os.path.dirname(path):
        if os.path.exists(os.path.join(path, '.git')):
            return True
        path = os.path.dirname(path)
    return False


def endpoint_of(text):
    host, _, port = text.partition(':')
    if not re.fullmatch(r'[A-Za-z0-9.-]+', host) or port and not (port.isdigit() and 0 < int(port) < 65536):
        raise SystemExit(f'not an address players can use: {text} (a name or an IPv4 address, then :PORT if it is not {PORT})')
    return f'{host}:{port or PORT}'


def write(path, text):
    """Whole or not at all, and never readable by others, not even for a moment."""
    part = path + '.part'
    if os.path.exists(part):
        os.remove(part)
    with os.fdopen(os.open(part, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), 'w') as f:
        f.write(text)
    os.replace(part, path)


def server_conf(state):
    # Before Docker's own port forwarding (dstnat is -100), so one table covers the game in its container and everything else here,
    # whichever of the two starts first.
    rules = (f'table inet {IFACE} {{ chain pre {{ type filter hook prerouting priority -300; policy accept; '
             f'iifname != "{IFACE}" accept; ip daddr {NET}1 tcp dport {GAME} accept; '
             f'ip daddr {NET}1 icmp type echo-request accept; drop; }}; }}')
    out = [f'# Written by tools/pack/wg_home.py. It goes to /etc/wireguard/{IFACE}.conf (docs/PLAYTEST.md, section 9g).', '[Interface]',
           f'Address = {NET}1/24', f'ListenPort = {state["listen"]}', f'PrivateKey = {state["key"]}',
           f"PreUp = nft '{rules}'", f'PostDown = nft delete table inet {IFACE}']
    for name, p in sorted(state['players'].items()):
        out += ['', f'# {name}', '[Peer]', f'PublicKey = {p["pub"]}', f'PresharedKey = {p["psk"]}', f'AllowedIPs = {NET}{p["ip"]}/32']
    return '\n'.join(out) + '\n'


def player_conf(state, name):
    p = state['players'][name]
    return '\n'.join([f'# {name}: import this file in the WireGuard app, switch it on, and join {NET}1 in Minecraft. For {name} alone.', '[Interface]',
                      f'Address = {NET}{p["ip"]}/32', f'PrivateKey = {p["key"]}', '', '[Peer]', f'PublicKey = {state["pub"]}',
                      f'PresharedKey = {p["psk"]}', f'AllowedIPs = {NET}1/32', f'Endpoint = {state["endpoint"]}', 'PersistentKeepalive = 25']) + '\n'


def load(home):
    try:
        with open(os.path.join(home, 'keys.json')) as f:
            return json.load(f)
    except FileNotFoundError:
        raise SystemExit(f'no link set up in {home}: run setup first')


def save(home, state):
    write(os.path.join(home, 'keys.json'), json.dumps(state, indent=1))
    write(os.path.join(home, IFACE + '.conf'), server_conf(state))
    folder = os.path.join(home, 'players')
    for name in state['players']:
        write(os.path.join(folder, name + '.conf'), player_conf(state, name))
    for file in os.listdir(folder):
        if file.endswith('.conf') and file[:-5] not in state['players']:
            os.remove(os.path.join(folder, file))


def setup(home, endpoint, listen=PORT, say=print):
    endpoint = endpoint_of(endpoint)
    if in_checkout(home):
        raise SystemExit(f'{home} is inside a git checkout, and private keys never go in one: choose another folder')
    if os.path.exists(os.path.join(home, 'keys.json')):
        raise SystemExit(f'{home} already holds a link: use add, remove or endpoint (a new one would lock every player out)')
    os.makedirs(os.path.join(home, 'players'), exist_ok=True)
    os.chmod(home, 0o700)
    key, pub = key_pair()
    save(home, dict(endpoint=endpoint, listen=listen, key=key, pub=pub, players={}))
    say(f'{home}/{IFACE}.conf is the server\'s; add players, then see docs/PLAYTEST.md, section 9g')


def add(home, name, say=print):
    state = load(home)
    if not NAME.fullmatch(name):
        raise SystemExit(f'not a name for a file: {name}')
    if name.lower() in (n.lower() for n in state['players']):
        raise SystemExit(f'{name} has a connection already: remove it first to make a new one')
    used = {p['ip'] for p in state['players'].values()}
    ip = next((i for i in range(2, 255) if i not in used), None)
    if ip is None:
        raise SystemExit('no address left')
    key, pub = key_pair()
    state['players'][name] = dict(ip=ip, key=key, pub=pub, psk=b64(os.urandom(32)))
    save(home, state)
    say(f'{home}/players/{name}.conf is for {name} alone. The server learns of it once {IFACE}.conf is put in place again')


def remove(home, name, say=print):
    state = load(home)
    if state['players'].pop(name, None) is None:
        raise SystemExit(f'no player {name}: {", ".join(sorted(state["players"])) or "none"}')
    save(home, state)
    say(f'{name} can still connect until {IFACE}.conf is put in place again')


def move(home, endpoint, say=print):
    state = load(home)
    state['endpoint'] = endpoint_of(endpoint)
    save(home, state)
    say('hand every player their file again')


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    subs = parser.add_subparsers(dest='what', required=True)
    for what in ('setup', 'add', 'remove', 'endpoint', 'list'):
        s = subs.add_parser(what)
        s.add_argument('dir')
        if what == 'setup':
            s.add_argument('--endpoint', required=True, metavar='HOST[:PORT]')
            s.add_argument('--listen', type=int, default=PORT, help='the UDP port on this machine')
        elif what in ('add', 'remove'):
            s.add_argument('name')
        elif what == 'endpoint':
            s.add_argument('endpoint')
    a = parser.parse_args(argv)
    home = os.path.abspath(os.path.expanduser(a.dir))
    if a.what == 'setup':
        setup(home, a.endpoint, a.listen)
    elif a.what == 'add':
        add(home, a.name)
    elif a.what == 'remove':
        remove(home, a.name)
    elif a.what == 'endpoint':
        move(home, a.endpoint)
    else:
        state = load(home)
        print(f'players connect to {state["endpoint"]} and join {NET}1')
        for name, p in sorted(state['players'].items()):
            print(f'  {name}  {NET}{p["ip"]}')


if __name__ == '__main__':
    sys.exit(main())
