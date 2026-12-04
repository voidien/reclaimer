#!/usr/bin/env python3
"""Mission Control's access key for --lan (the owner, 2026-12-04: "the phone keeps the access key after the first visit (no long link;
same link across restarts); the --lan link printed as a QR code").

The key's one home is a file outside the repo, ~/.config/void-reclaimer/mission-token (under $XDG_CONFIG_HOME when that is set):
made once with a random key, mode 0600 in a 0700 folder, then read at every start, so the printed link stays the same across restarts.
A file another user could read (any group or other bit), one owned by someone else, or one that is not a plain file is refused with a
clear error rather than used. `--new-token` writes a new key there (atomically, 0600), for when the link leaked. This file is the one
thing Mission Control writes besides its event inbox; nothing here touches the repo.

The QR code: when `qrencode` is on the PATH the link is drawn in the terminal (`qrencode -t ANSIUTF8`, the link on its standard input, so it
is not in the process list; no shell); without it only the link is printed. No Python dependency.
"""
import ipaddress
import json
import os
import secrets
import shutil
import stat
import subprocess
import tempfile
import time

# Where a request comes from (mission-tailscale, 2026-12-04). The coming buttons are for localhost and the tailnet only; the home Wi-Fi
# address stays look-only (the owner reaches Mission Control over his tailnet, which only his own devices can join).
TAILNET_NETWORKS = (ipaddress.ip_network("100.64.0.0/10"), ipaddress.ip_network("fd7a:115c:a1e0::/48"))   # Tailscale's CGNAT range and its IPv6 prefix
LOCAL, TAILNET, LAN, OTHER = "local", "tailnet", "lan", "other"
CONTROL_CLASSES = (LOCAL, TAILNET)   # the classes the buttons will allow; LAN and OTHER only look

KEY_BYTES = 24   # 32 characters of A-Z a-z 0-9 _ -
FOLDER = "void-reclaimer"
NAME = "mission-token"


def default_path(environ=None):
    """Where the key lives by default: $XDG_CONFIG_HOME/void-reclaimer/mission-token, else ~/.config/void-reclaimer/mission-token."""
    environ = os.environ if environ is None else environ
    base = environ.get("XDG_CONFIG_HOME") or os.path.join(environ.get("HOME") or os.path.expanduser("~"), ".config")
    return os.path.join(base, FOLDER, NAME)


def classify(address):
    """The class of a peer address: "local" (loopback), "tailnet" (100.64.0.0/10, fd7a:115c:a1e0::/48), "lan" (a private or link-local address:
    the home network) or "other" (anything else, and anything that is not an address). An IPv4 address inside an IPv6 one (::ffff:a.b.c.d, how a
    dual-stack socket shows it) and a zone ("fe80::1%eth0") are read as the address they hold. The tailnet is looked at before the private
    ranges, since fd7a:115c:a1e0::/48 is also inside fc00::/7."""
    try:
        ip = ipaddress.ip_address(str(address).split("%", 1)[0].strip())
    except ValueError:
        return OTHER
    if getattr(ip, "ipv4_mapped", None) is not None:
        ip = ip.ipv4_mapped
    if ip.is_loopback:
        return LOCAL
    if any(ip in network for network in TAILNET_NETWORKS if network.version == ip.version):
        return TAILNET
    if ip.is_private or ip.is_link_local:
        return LAN
    return OTHER


def allows_controls(address):
    """True for the classes the coming buttons allow (localhost and the tailnet); the home network and everything else is look-only."""
    return classify(address) in CONTROL_CLASSES


def tailnet_address(run=subprocess.run, which=shutil.which):
    """This machine's tailnet IPv4 address when `tailscale` is installed and up, else None. Read only: one `tailscale status --json`, whose
    BackendState must be "Running"; nothing is started, changed or served."""
    program = which("tailscale")
    if not program:
        return None
    try:
        done = run([program, "status", "--json"], capture_output=True, text=True, timeout=5)
        if done.returncode != 0:
            return None
        status = json.loads(done.stdout)
        if status.get("BackendState") != "Running":
            return None
        for address in (status.get("Self") or {}).get("TailscaleIPs") or []:
            if classify(address) == TAILNET and ":" not in str(address):
                return str(address)
    except (OSError, subprocess.SubprocessError, ValueError, AttributeError, TypeError):
        pass
    return None


class KeyFileError(ValueError):
    """The key file cannot be used safely (too open, not ours, not a plain file)."""


def age_text(seconds):
    """How old a key is, for the start line: "under an hour old", "5 hours old", "3 days old" (a negative age, from a clock set back, is "under an hour")."""
    hours = max(0, seconds) // 3600
    if hours < 1:
        return "under an hour old"
    if hours < 48:
        return "%d hour%s old" % (hours, "" if hours == 1 else "s")
    return "%d days old" % (hours // 24)


def key_age(path, now=None):
    """The age of the key file in seconds (from its modification time, which `write_new` sets when it makes the key), or None when it cannot be read."""
    try:
        return int((time.time() if now is None else now) - os.lstat(path).st_mtime)
    except OSError:
        return None


def check(path):
    """Raise KeyFileError unless `path` is a plain file of this user that nobody else may read or write."""
    info = os.lstat(path)
    if not stat.S_ISREG(info.st_mode):
        raise KeyFileError("%s is not a plain file (a link or a folder): remove it, and a new key is made at the next start" % path)
    if hasattr(os, "getuid") and info.st_uid != os.getuid():
        raise KeyFileError("%s belongs to another user: remove it, and a new key is made at the next start" % path)
    if info.st_mode & 0o077:
        raise KeyFileError("%s can be read by others (mode %o): run chmod 600 %s, or remove it and start with --new-token"
                           % (path, stat.S_IMODE(info.st_mode), path))


def write_new(path):
    """A new random key in `path` (its folder made 0700 if missing), written to a 0600 file beside it and moved over the old one."""
    folder = os.path.dirname(path)
    os.makedirs(folder, mode=0o700, exist_ok=True)
    key = secrets.token_urlsafe(KEY_BYTES)
    handle, temporary = tempfile.mkstemp(prefix=".mission-token-", dir=folder)  # mkstemp makes it 0600
    try:
        with os.fdopen(handle, "w", encoding="utf-8") as out:
            out.write(key + "\n")
        os.chmod(temporary, 0o600)
        os.replace(temporary, path)
    except BaseException:
        if os.path.exists(temporary):
            os.unlink(temporary)
        raise
    return key


def read(path):
    """The key in `path` (its first line), after check()."""
    check(path)
    fd = os.open(path, os.O_RDONLY | getattr(os, "O_NOFOLLOW", 0))
    with os.fdopen(fd, encoding="utf-8") as handle:
        return handle.readline().strip()


def load_or_make(path, new=False):
    """(key, made): the key in `path`, made first when the file is missing or `new` is set."""
    if new or not os.path.lexists(path):
        write_new(path)
        return read(path), True
    return read(path), False


def qr_lines(link, which=shutil.which, run=subprocess.run):
    """The link drawn as a QR code for a terminal, or None when qrencode is missing or fails."""
    program = which("qrencode")
    if not program:
        return None
    try:
        done = run([program, "-t", "ANSIUTF8", "-m", "2"], input=link, capture_output=True, text=True, timeout=5)
    except (OSError, subprocess.SubprocessError):
        return None
    if done.returncode != 0 or not done.stdout.strip():
        return None
    return done.stdout.rstrip("\n")
