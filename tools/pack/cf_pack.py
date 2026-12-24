#!/usr/bin/env python3
"""Builds the play-test pack in CurseForge's format (the owner's ask of 2026-12-12, after "Can we use CurseForge's format?").

    python3 tools/pack/cf_pack.py resolve            looks up each mod of tools/pack/mods.json on CurseForge (through the keyless
                                                     api.cfwidget.com) and writes tools/pack/cf-lock.json: the file id and name of the
                                                     version gradle.properties pins, checked to be a NeoForge 1.21.1 file
    python3 tools/pack/cf_pack.py verify             downloads each locked file from CurseForge's CDN and compares its SHA-1 with the jar
                                                     Gradle tested (~/.gradle/caches): the dev runs and GameTests use Modrinth's and
                                                     cursemaven's copies, the pack hands testers CurseForge's
    python3 tools/pack/cf_pack.py build [--minimal] [--no-cc] [--jar JAR] [--out ZIP]
                                                     writes the pack (default build/pack/void-reclaimer-<version>.zip): manifest.json
                                                     (each mod by project and file id, so the launcher downloads it from CurseForge: the
                                                     two All Rights Reserved addons are links, never files), modlist.html, and our jar
                                                     under overrides/mods (build/libs/void_reclaimer-<version>.jar unless --jar);
                                                     --minimal leaves out the recommended mods (JEI, Jade, the performance mods);
                                                     CC: Tweaked's jar from Modrinth rides under overrides/mods (CurseForge lacks the
                                                     build we need), checked by SHA-1 against the lock; --no-cc leaves it out
    python3 tools/pack/cf_pack.py server [--minimal] [--no-cc] [--jar JAR] [--dir DIR] [--docker]
                                                     a dedicated server folder (default build/pack/server): the server-side mods from
                                                     CurseForge's CDN and our jar in mods/, and NeoForge installed there by its own
                                                     installer; the EULA is left for whoever runs it to accept; --docker also writes
                                                     docker-compose.yml there, running the folder's own run.sh's java in a Java 21 container
    python3 tools/pack/cf_pack.py check              offline: every required dependency of our neoforge.mods.toml is in mods.json, and
                                                     the lock matches mods.json and gradle.properties (tools/test_cf_pack.py runs it)

Sable: when ~/.gradle/gradle.properties names a Sable build of this machine's own (sable_jar=/path, the owner's patched 2.0.7,
2026-12-17; build.gradle's runs load it too), build and server carry that jar in place of CurseForge's Sable, so testers run the
Sable the local runs tested; --sable-jar JAR names another, --stock-sable keeps CurseForge's.

The lock is committed; build and check need no network (CC: Tweaked's jar comes from the Gradle cache when it is there, else Modrinth). Run resolve after changing a dependency's version, then verify.
"""
import argparse, hashlib, html, json, os, re, shutil, subprocess, sys, tempfile, tomllib, urllib.parse, urllib.request, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
MODS = os.path.join(ROOT, 'tools', 'pack', 'mods.json')
LOCK = os.path.join(ROOT, 'tools', 'pack', 'cf-lock.json')
TOML = os.path.join(ROOT, 'src', 'main', 'templates', 'META-INF', 'neoforge.mods.toml')
GRADLE = os.path.join(ROOT, 'gradle.properties')
CACHE = os.path.expanduser('~/.gradle/caches/modules-2/files-2.1')
AGENT = 'void-reclaimer-pack-builder/1.0'
LOADER_MODS = {'neoforge', 'minecraft'}


def props(path=GRADLE):
    out = {}
    for line in open(path, encoding='utf-8'):
        line = line.strip()
        if line and not line.startswith('#') and '=' in line:
            k, v = line.split('=', 1)
            out[k.strip()] = v.strip()
    return out


def expand(template, p):
    """A file name template: {key} is a gradle.properties value, {key.base} that value before any '+'."""
    def one(m):
        key, base = m.group(1), m.group(2)
        if key not in p:
            raise SystemExit(f'cf_pack: gradle.properties has no {key} (template {template})')
        return p[key].split('+')[0] if base else p[key]
    return re.sub(r'\{([a-z0-9_]+)(\.base)?\}', one, template)


def load_mods(path=MODS):
    return json.load(open(path, encoding='utf-8'))['mods']


def required_deps(toml=TOML, gradle=GRADLE):
    """Our required dependencies' mod ids, from the template neoforge.mods.toml, its ${...} filled from gradle.properties as the build does."""
    p = props(gradle)
    d = tomllib.loads(re.sub(r'\$\{([A-Za-z0-9_]+)\}', lambda m: p.get(m.group(1), m.group(0)), open(toml, encoding='utf-8').read()))
    deps = next(iter(d.get('dependencies', {}).values()), [])
    return [x['modId'] for x in deps if x.get('type') == 'required' and x['modId'] not in LOADER_MODS]


def fetch_json(url):
    req = urllib.request.Request(url, headers={'User-Agent': AGENT})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.load(r)


def cdn_url(file_id, name):
    """CurseForge's CDN path for a file: its id's first digits, then its last three as a number."""
    return f'https://mediafilez.forgecdn.net/files/{file_id // 1000}/{file_id % 1000}/{urllib.parse.quote(name)}'


def check(mods, lock, p, deps):
    """What is wrong between mods.json, the lock, gradle.properties and our required dependencies: a list of lines, empty when right."""
    wrong = []
    listed = {m['mod']: m for m in mods}
    for dep in deps:
        m = listed.get(dep)
        if m is None:
            wrong.append(f'{dep}: a required dependency of neoforge.mods.toml with no entry in tools/pack/mods.json')
        elif m.get('skip') or m.get('group') != 'required':
            wrong.append(f'{dep}: required by neoforge.mods.toml but not in the pack\'s required group')
    locked = {e['mod']: e for e in lock.get('files', [])}
    for m in mods:
        if m.get('skip'):
            if m['mod'] in locked:
                wrong.append(f'{m["mod"]}: skipped in mods.json but still in the lock')
            continue
        if 'modrinth' in m:
            b = next((x for x in lock.get('bundled', []) if x['mod'] == m['mod']), None)
            if m['mod'] in locked:
                wrong.append(f'{m["mod"]}: bundled from Modrinth in mods.json but locked as a CurseForge file')
            if b is None:
                wrong.append(f'{m["mod"]}: not in the lock\'s bundled files (run python3 tools/pack/cf_pack.py resolve)')
            elif b['fileName'] != expand(m['file'], p):
                wrong.append(f'{m["mod"]}: locked {b["fileName"]}, gradle.properties asks for {expand(m["file"], p)} (run resolve)')
            elif not b.get('source'):
                wrong.append(f'{m["mod"]}: bundled with no "source" link (its licence asks for a free way to its source)')
            continue
        e = locked.get(m['mod'])
        if e is None:
            wrong.append(f'{m["mod"]}: not in the lock (run python3 tools/pack/cf_pack.py resolve)')
            continue
        if e['projectID'] != m['cf']:
            wrong.append(f'{m["mod"]}: locked project {e["projectID"]}, mods.json says {m["cf"]}')
        if 'file_id' in m and e['fileID'] != m['file_id']:
            wrong.append(f'{m["mod"]}: locked file {e["fileID"]}, mods.json pins {m["file_id"]}')
        if 'file' in m and e['fileName'] != expand(m['file'], p):
            wrong.append(f'{m["mod"]}: locked {e["fileName"]}, gradle.properties asks for {expand(m["file"], p)} (run resolve)')
    for mod in locked:
        if mod not in listed:
            wrong.append(f'{mod}: in the lock but not in mods.json')
    for b in lock.get('bundled', []):
        if 'modrinth' not in listed.get(b['mod'], {}):
            wrong.append(f'{b["mod"]}: bundled in the lock but not a Modrinth entry of mods.json')
    return wrong


def resolve(args):
    p = props()
    files, bundled = [], []
    for m in load_mods():
        if m.get('skip'):
            print(f'  skip {m["mod"]}: {m["skip"]}')
            continue
        if 'modrinth' in m:
            bundled.append(modrinth_file(m, p))
            print(f'  {m["mod"]}: {bundled[-1]["fileName"]} (Modrinth, bundled)')
            continue
        d = fetch_json(f'https://api.cfwidget.com/{m["cf"]}')
        want = expand(m['file'], p) if 'file' in m else None
        hit = [f for f in d.get('files', []) if (f['id'] == m['file_id'] if want is None else f['name'] == want)]
        if not hit:
            raise SystemExit(f'cf_pack: {m["name"]} (project {m["cf"]}) has no file {want or m["file_id"]} on CurseForge')
        f = hit[0]
        tags = set(f.get('versions', []))
        if '1.21.1' not in tags or 'NeoForge' not in tags:
            raise SystemExit(f'cf_pack: {f["name"]} is not tagged NeoForge 1.21.1 on CurseForge: {sorted(tags)}')
        files.append(dict(mod=m['mod'], name=m['name'], projectID=m['cf'], fileID=f['id'], fileName=f['name'],
                          side=m['side'], group=m['group'], url=d.get('urls', {}).get('curseforge', '')))
        print(f'  {m["mod"]}: {f["name"]} ({f["id"]})')
    lock = dict(about='Written by python3 tools/pack/cf_pack.py resolve; build reads it.', files=files, bundled=bundled)
    with open(LOCK, 'w', encoding='utf-8') as out:
        json.dump(lock, out, indent=1, ensure_ascii=False)
        out.write('\n')
    print(f'wrote {os.path.relpath(LOCK, ROOT)}: {len(files)} files')


def modrinth_file(m, p):
    """A bundled mod's file on Modrinth: the NeoForge 1.21.1 version whose file is named as mods.json says, with its URL and SHA-1."""
    want = expand(m['file'], p)
    q = urllib.parse.urlencode({'loaders': '["neoforge"]', 'game_versions': '["1.21.1"]'})
    for v in fetch_json(f'https://api.modrinth.com/v2/project/{m["modrinth"]}/version?{q}'):
        for f in v.get('files', []):
            if f['filename'] == want:
                return dict(mod=m['mod'], name=m['name'], fileName=want, url=f['url'], sha1=f['hashes']['sha1'], side=m['side'],
                            license=m.get('license', ''), source=m.get('source', ''), page=f'https://modrinth.com/mod/{m["modrinth"]}')
    raise SystemExit(f'cf_pack: {m["name"]} has no NeoForge 1.21.1 file {want} on Modrinth')


def read_lock():
    if not os.path.exists(LOCK):
        raise SystemExit('cf_pack: no tools/pack/cf-lock.json: run python3 tools/pack/cf_pack.py resolve')
    return json.load(open(LOCK, encoding='utf-8'))


def tested_jar(entry, p):
    """The jar Gradle tested for this mod (its "tested" Maven directory in the cache), or None when the cache does not hold it."""
    if 'tested' not in entry:
        return None
    root = os.path.join(CACHE, expand(entry['tested'], p))
    for dirpath, _, names in os.walk(root):
        for n in sorted(names):
            if n.endswith('.jar') and not n.endswith('-sources.jar'):
                return os.path.join(dirpath, n)
    return None


def sha1(path):
    h = hashlib.sha1()
    with open(path, 'rb') as f:
        for block in iter(lambda: f.read(1 << 20), b''):
            h.update(block)
    return h.hexdigest()


def download(url, to):
    req = urllib.request.Request(url, headers={'User-Agent': AGENT})
    with urllib.request.urlopen(req, timeout=300) as r, open(to, 'wb') as out:
        shutil.copyfileobj(r, out)


def verify(args):
    p, bad = props(), 0
    listed = {m['mod']: m for m in load_mods()}
    with tempfile.TemporaryDirectory() as tmp:
        for e in read_lock()['files']:
            got = os.path.join(tmp, e['fileName'])
            download(cdn_url(e['fileID'], e['fileName']), got)
            ours = tested_jar(listed.get(e["mod"], {}), p)
            if ours is None:
                print(f'  ?  {e["mod"]}: {e["fileName"]} downloaded, no tested jar in the Gradle cache to compare (run ./gradlew build, or fix its "tested" in mods.json)')
            elif sha1(got) == sha1(ours):
                print(f'  ok {e["mod"]}: {e["fileName"]} is the jar Gradle tested')
            else:
                bad += 1
                print(f'  DIFFERENT {e["mod"]}: CurseForge\'s {e["fileName"]} is not {os.path.relpath(ours, CACHE)}')
        for b in read_lock().get('bundled', []):
            got = os.path.join(tmp, b['fileName'])
            download(b['url'], got)
            ours = tested_jar(listed.get(b['mod'], {}), p)
            if sha1(got) != b['sha1']:
                bad += 1
                print(f'  DIFFERENT {b["mod"]}: Modrinth\'s {b["fileName"]} is not the SHA-1 the lock holds')
            elif ours is None:
                print(f'  ?  {b["mod"]}: {b["fileName"]} matches the lock, no tested jar in the Gradle cache to compare')
            elif sha1(ours) == b['sha1']:
                print(f'  ok {b["mod"]}: {b["fileName"]} (Modrinth, bundled) is the jar Gradle tested')
            else:
                bad += 1
                print(f'  DIFFERENT {b["mod"]}: Modrinth\'s {b["fileName"]} is not {os.path.relpath(ours, CACHE)}')
    if bad:
        raise SystemExit(f'cf_pack: {bad} file(s) differ from what was tested: look before handing the pack out')


def our_jar(args, p):
    jar = args.jar or os.path.join(ROOT, 'build', 'libs', f'{p["mod_id"]}-{p["mod_version"]}.jar')
    if not os.path.isfile(jar):
        raise SystemExit(f'cf_pack: no {jar}: run ./gradlew build first, or give --jar')
    return jar


def bundled_jar(entry, mod, p, cache=None):
    """A bundled mod's jar, its SHA-1 the lock's: the one Gradle tested when that matches, else a copy under build/pack/cache,
    downloaded once."""
    ours = tested_jar(mod, p)
    if ours and sha1(ours) == entry['sha1']:
        return ours
    cache = cache or os.path.join(ROOT, 'build', 'pack', 'cache')
    os.makedirs(cache, exist_ok=True)
    got = os.path.join(cache, entry['fileName'])
    if not (os.path.exists(got) and sha1(got) == entry['sha1']):
        download(entry['url'], got)
    if sha1(got) != entry['sha1']:
        os.remove(got)
        raise SystemExit(f'cf_pack: {entry["fileName"]} from {entry["url"]} is not the SHA-1 the lock holds ({entry["sha1"]})')
    return got


def extras(lock, with_cc, side=None):
    """The bundled files the flags ask for: CC: Tweaked, unless --no-cc."""
    want = {'computercraft'} if with_cc else set()
    return [b for b in lock.get('bundled', []) if b['mod'] in want and (side is None or b['side'] in ('both', side))]


def chosen(lock, minimal, side=None):
    return [e for e in lock['files'] if (not minimal or e['group'] == 'required') and (side is None or e['side'] in ('both', side))]


def manifest(p, files):
    return {
        'minecraft': {'version': p['minecraft_version'], 'modLoaders': [{'id': f'neoforge-{p["neo_version"]}', 'primary': True}]},
        'manifestType': 'minecraftModpack',
        'manifestVersion': 1,
        'name': 'Void Reclaimer play test',
        'version': p['mod_version'],
        'author': 'Void Reclaimer',
        'files': [{'projectID': e['projectID'], 'fileID': e['fileID'], 'required': True} for e in files],
        'overrides': 'overrides',
    }


def modlist(files, jar_name, bundled=()):
    rows = ''.join(f'<li><a href="{html.escape(e["url"])}">{html.escape(e["name"])}</a> ({html.escape(e["fileName"])})</li>\n' for e in files)
    rows += ''.join(f'<li><a href="{html.escape(b["page"])}">{html.escape(b["name"])}</a> ({html.escape(b["fileName"])}, inside the pack, under the '
                    f'{html.escape(b["license"])}; its source: <a href="{html.escape(b["source"])}">{html.escape(b["source"])}</a>)</li>\n' for b in bundled)
    return f'<ul>\n{rows}<li>Void Reclaimer ({html.escape(jar_name)}, inside the pack)</li>\n</ul>\n'


def stale(jar):
    """A warning when the jar is older than the newest commit touching src/ (a pack would hand testers old code), else None."""
    try:
        out = subprocess.run(['git', '-C', ROOT, 'log', '-1', '--format=%ct', '--', 'src/'], capture_output=True, text=True, timeout=30).stdout.strip()
    except (OSError, subprocess.SubprocessError):
        return None
    if not out or os.path.getmtime(jar) >= int(out):
        return None
    return f'cf_pack: warning: {os.path.relpath(jar, ROOT)} is older than the last commit touching src/: run ./gradlew jar first'


USER_GRADLE = os.path.join(os.environ.get('GRADLE_USER_HOME') or os.path.expanduser('~/.gradle'), 'gradle.properties')


def own_sable(args, user=None):
    """The Sable jar to carry in place of CurseForge's, or None: --stock-sable, else --sable-jar, else sable_jar in the user's
    gradle.properties (what build.gradle's runs load). The jar must be a Sable mod and carry its licence (PolyForm Shield asks that
    a copy goes with it)."""
    if getattr(args, 'stock_sable', False):
        return None
    jar = getattr(args, 'sable_jar', None)
    if not jar:
        user = user or USER_GRADLE
        jar = props(user).get('sable_jar') if os.path.isfile(user) else None
    if not jar:
        return None
    jar = os.path.expanduser(jar)
    if not os.path.isfile(jar):
        raise SystemExit(f'cf_pack: the Sable jar {jar} is not a file (sable_jar in {USER_GRADLE}, or --sable-jar); --stock-sable for CurseForge\'s')
    with zipfile.ZipFile(jar) as z:
        names = set(z.namelist())
        toml = z.read('META-INF/neoforge.mods.toml').decode('utf-8', 'replace') if 'META-INF/neoforge.mods.toml' in names else ''
    if not re.search(r'modId\s*=\s*"sable"', toml):
        raise SystemExit(f'cf_pack: {jar} is not a Sable jar (no modId "sable" in its neoforge.mods.toml)')
    if not any(n.split('/')[-1].upper().startswith('LICENSE') for n in names):
        raise SystemExit(f'cf_pack: {jar} carries no LICENSE file: its licence must go with a copy')
    return jar


def own_sable_row(jar):
    return (f'<li>Sable ({html.escape(os.path.basename(jar))}, inside the pack: a patched build, under the PolyForm Shield License 1.0.0, '
            f'whose text is in the jar; the original: <a href="https://github.com/ryanhcode/sable">https://github.com/ryanhcode/sable</a>)</li>\n')


def build(args):
    p, lock = props(), read_lock()
    wrong = check(load_mods(), lock, p, required_deps())
    if wrong:
        raise SystemExit('cf_pack: the lock is out of step:\n  ' + '\n  '.join(wrong))
    jar = our_jar(args, p)
    warn = stale(jar)
    if warn:
        print(warn, file=sys.stderr)
    files = chosen(lock, args.minimal)
    sable = own_sable(args)
    if sable:
        files = [e for e in files if e['mod'] != 'sable']
    listed = {m['mod']: m for m in load_mods()}
    extra = [(b, bundled_jar(b, listed[b['mod']], p)) for b in extras(lock, args.with_cc)]
    tag = ('-minimal' if args.minimal else '') + ('' if args.with_cc else '-no-cc')
    out = args.out or os.path.join(ROOT, 'build', 'pack', f'void-reclaimer-{p["mod_version"]}{tag}.zip')
    os.makedirs(os.path.dirname(out), exist_ok=True)
    name = os.path.basename(jar)
    with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr('manifest.json', json.dumps(manifest(p, files), indent=2) + '\n')
        listing = modlist(files, name, [b for b, _ in extra])
        if sable:
            listing = listing.replace('</ul>\n', own_sable_row(sable) + '</ul>\n')
        z.writestr('modlist.html', listing)
        z.write(jar, f'overrides/mods/{name}')
        if sable:
            z.write(sable, f'overrides/mods/{os.path.basename(sable)}')
        for b, path in extra:
            z.write(path, f'overrides/mods/{b["fileName"]}')
    inside = ', '.join([name] + [b['fileName'] for b, _ in extra] + ([os.path.basename(sable)] if sable else []))
    print(f'wrote {os.path.relpath(out, ROOT)}: {len(files)} mods from CurseForge, and {inside} inside')


def server(args):
    p, lock = props(), read_lock()
    jar = our_jar(args, p)
    d = args.dir or os.path.join(ROOT, 'build', 'pack', 'server')
    mods = os.path.join(d, 'mods')
    os.makedirs(mods, exist_ok=True)
    sable = own_sable(args)
    for e in chosen(lock, args.minimal, 'server'):
        if sable and e['mod'] == 'sable':
            stock = os.path.join(mods, e['fileName'])
            if os.path.exists(stock):
                os.remove(stock)
            shutil.copy(sable, os.path.join(mods, os.path.basename(sable)))
            print(f'  {os.path.basename(sable)} (this machine\'s Sable, in place of {e["fileName"]})')
            continue
        to = os.path.join(mods, e['fileName'])
        if not os.path.exists(to):
            download(cdn_url(e['fileID'], e['fileName']), to)
        print(f'  {e["fileName"]}')
    shutil.copy(jar, os.path.join(mods, os.path.basename(jar)))
    listed = {m['mod']: m for m in load_mods()}
    for b in extras(lock, args.with_cc, 'server'):
        shutil.copy(bundled_jar(b, listed[b['mod']], p), os.path.join(mods, b['fileName']))
        print(f'  {b["fileName"]} (bundled)')
    neo = p['neo_version']
    installer = os.path.join(d, f'neoforge-{neo}-installer.jar')
    if not os.path.exists(installer):
        download(f'https://maven.neoforged.net/releases/net/neoforged/neoforge/{neo}/neoforge-{neo}-installer.jar', installer)
    subprocess.run(['java', '-jar', installer, '--install-server', d], check=True, stdout=subprocess.DEVNULL)
    print(f'server in {os.path.relpath(d, ROOT)}: start it with run.sh (run.bat on Windows); the first start asks you to accept the EULA in eula.txt')
    if args.docker:
        with open(os.path.join(d, 'docker-compose.yml'), 'w', encoding='utf-8') as f:
            f.write(compose(os.getuid(), os.getgid()))
        print(f'  and {os.path.relpath(os.path.join(d, "docker-compose.yml"), ROOT)}: docker compose up -d in that folder, once the EULA is accepted')


JAVA_IMAGE = 'eclipse-temurin:21-jre'


def compose(uid, gid, image=JAVA_IMAGE):
    """docker-compose.yml for a server folder: the folder mounted as it is (so logs, crash reports and debug record bundles stay in
    it), its own run.sh started as the folder's owner, port 25565, and the JVM let use 75% of the container's memory (Java's default
    is 25%, too little for this pack). The EULA stays as eula.txt says; a crash restarts it up to 3 times, a clean stop does not.
    Java runs as the container's first process (run.sh's own java line, made an exec in .run-docker.sh), so `docker compose stop`
    or `down` reaches it and the world saves: run as `bash run.sh`, bash took the stop, never passed it on, and Docker killed the
    server unsaved after 10 s (the end-to-end look of 2026-12-13: exit 137, a base built a minute before gone at the restart).
    Two minutes to stop, for a big world's save."""
    return f"""# Written by python3 tools/pack/cf_pack.py server --docker. Start: docker compose up -d; console: docker attach void-reclaimer
# (detach with Ctrl+P, Ctrl+Q); stop: docker compose down. Accept the EULA in eula.txt first, and see docs/PLAYTEST.md, section 9e.
services:
  server:
    image: {image}
    container_name: void-reclaimer
    working_dir: /server
    volumes:
      - ./:/server
    user: "{uid}:{gid}"
    environment:
      HOME: /server
      JAVA_TOOL_OPTIONS: -XX:MaxRAMPercentage=75
    command: ["bash", "-c", "sed 's/^java /exec java /' run.sh > .run-docker.sh && exec bash .run-docker.sh nogui"]
    stop_grace_period: 2m
    ports:
      - "25565:25565"
    mem_limit: 8g
    stdin_open: true
    tty: true
    restart: on-failure:3
"""


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest='cmd', required=True)
    sub.add_parser('resolve')
    sub.add_parser('verify')
    sub.add_parser('check')
    for name in ('build', 'server'):
        s = sub.add_parser(name)
        s.add_argument('--minimal', action='store_true')
        s.add_argument('--with-cc', action='store_true', default=True, help="carry CC: Tweaked's jar from Modrinth (the default)")
        s.add_argument('--no-cc', dest='with_cc', action='store_false', help='leave CC: Tweaked out')
        s.add_argument('--jar')
        s.add_argument('--sable-jar', help="carry this Sable jar in place of CurseForge's (default: sable_jar in ~/.gradle/gradle.properties)")
        s.add_argument('--stock-sable', action='store_true', help="carry CurseForge's Sable even when this machine names its own")
        if name == 'build':
            s.add_argument('--out')
        else:
            s.add_argument('--dir')
            s.add_argument('--docker', action='store_true', help='also write docker-compose.yml (off by default)')
    args = ap.parse_args(argv)
    if args.cmd == 'check':
        wrong = check(load_mods(), read_lock(), props(), required_deps())
        print('\n'.join(wrong) or 'cf_pack: mods.json, the lock and gradle.properties agree')
        return 1 if wrong else 0
    {'resolve': resolve, 'verify': verify, 'build': build, 'server': server}[args.cmd](args)
    return 0


if __name__ == '__main__':
    sys.exit(main())
