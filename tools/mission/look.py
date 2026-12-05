#!/usr/bin/env python3
"""A look at a Mission Control page in a headless browser (the owner's go, 2026-12-04, mission-look): open the page at a phone's width, tap
elements, screenshot the states, at no model cost. Python standard library only; it drives Chromium's headless shell over the DevTools
protocol (a WebSocket it speaks itself), so nothing is installed. It touches no file but the shots and a temporary browser profile it removes.

    python3 tools/mission/look.py URL [--dark] [--width 390] [--height 844] [--prefix NAME] [--out DIR] [--sheet NAME] STEP...

    URL           the page (a test server on port 8797-8799 with a test key file; never the owner's 8765). A key in its ?t= is used and
                  never printed: every line this tool prints shows the address without its query.
    STEP          done in order after the page has drawn its first snapshot:
                    shot:NAME            a screenshot, saved as OUT/PREFIX-NAME.png; shot:NAME@X,Y,W,H crops it to that box (CSS pixels
                                         of the page as scrolled now: look at a part, not the whole page)
                    fullshot:NAME        the whole page's height in one image
                    tap:SELECTOR         scroll the element to the middle and tap it with a mouse press and release at its centre, as a
                                         finger would; SELECTOR is CSS, or text=WORDS for the smallest element showing those words
                    scroll:SELECTOR      scroll the element to the middle
                    text:SELECTOR        print the element's text (cut at 300 characters)
                    eval:JS              print what the script gives (JavaScript run in the page by DevTools, not Python's eval)
                    until:JS             wait (up to --timeout seconds) until the script gives something true
                    wait:SECONDS         wait
    --dark        the dark colour scheme (prefers-color-scheme), else light
    --width, --height, --scale   the phone: 390 x 844 CSS pixels at scale 1 by default
    --ready JS    when the page counts as drawn (default: Mission Control's refreshed line says "Updated"; "" waits for the load only)
    --prefix      the shots' names start with this (default: the branch name, as tools/client-test/look_lib.sh does, so two PRs never
                  overwrite each other's shots)
    --out         where the shots go (default build/client-shots, the look library's folder)
    --sheet NAME  join this run's shots into OUT/PREFIX-NAME.png under their labels (ImageMagick's `magick montage`, as look_sheet does)
    --shell PATH  the headless shell (default $VR_HEADLESS_SHELL, else the newest ~/.cache/ms-playwright/chromium_headless_shell-*)

Each shot's path is printed as it is taken. A step that cannot be done (no such element, a script that throws) ends the run with exit
status 1 and its reason, after the browser is stopped. In Python: `with Look(url, dark=True) as look: look.tap("#x"); look.shot("name")`.
"""
import argparse
import base64
import functools
import glob
import json
import os
import re
import shutil
import signal
import socket
import struct
import subprocess
import sys
import tempfile
import threading
import time
import urllib.parse
import urllib.request

sys.dont_write_bytecode = True

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SHOT_DIR = os.path.join("build", "client-shots")  # the look library's folder (tools/client-test/look_lib.sh)
MISSION_READY = '/^updated/i.test((document.getElementById("refreshed") || {}).textContent || "")'
SHELL_GLOB = "~/.cache/ms-playwright/chromium_headless_shell-*/chrome-linux/headless_shell"


class LookError(Exception):
    """A step that cannot be done; its text says why and never holds the key."""


def find_shell(environ=None, home=None):
    """The headless shell: $VR_HEADLESS_SHELL, else the newest one under the Playwright cache; a LookError that says what to set when none."""
    environ = os.environ if environ is None else environ
    given = environ.get("VR_HEADLESS_SHELL")
    if given:
        if not os.access(given, os.X_OK):
            raise LookError("VR_HEADLESS_SHELL=%s is not an executable file" % given)
        return given
    pattern = SHELL_GLOB if home is None else SHELL_GLOB.replace("~", home, 1)
    found = sorted(glob.glob(os.path.expanduser(pattern)), key=lambda path: [int(n) for n in re.findall(r"\d+", path)])
    if not found:
        raise LookError("no headless shell under %s: set VR_HEADLESS_SHELL or pass --shell" % SHELL_GLOB)
    return found[-1]


def shot_prefix(name):
    """A shot prefix as look_lib.sh writes it: lower case, `/` and `_` to `-`, nothing but a-z 0-9 and `-`."""
    return re.sub(r"[^a-z0-9-]", "", (name or "").lower().replace("/", "-").replace("_", "-"))


def branch_prefix(root=ROOT):
    try:
        out = subprocess.run(["git", "-C", root, "branch", "--show-current"], capture_output=True, text=True, timeout=10).stdout
    except (OSError, subprocess.SubprocessError):
        out = ""
    return shot_prefix(out.strip())


def plain_url(url):
    """The address without its query (the key rides there) and fragment, for anything printed."""
    parts = urllib.parse.urlsplit(url)
    return urllib.parse.urlunsplit((parts.scheme, parts.netloc, parts.path, "", ""))


STEP_KINDS = ("shot", "fullshot", "tap", "scroll", "text", "eval", "until", "wait")


def parse_step(step):
    """(kind, argument) of "kind:argument"; a LookError for a kind that is not a step or a missing argument."""
    kind, _, arg = step.partition(":")
    if kind not in STEP_KINDS:
        raise LookError("unknown step %r (the steps: %s)" % (step.split(":")[0], ", ".join(STEP_KINDS)))
    if not arg:
        raise LookError("step %s needs an argument: %s:..." % (kind, kind))
    if kind == "wait":
        try:
            if float(arg) < 0:
                raise ValueError
        except ValueError:
            raise LookError("wait:SECONDS needs a number of seconds, not %r" % arg) from None
    return kind, arg


def parse_shot(arg):
    """(name, clip or None) of NAME or NAME@X,Y,W,H; a clip is (x, y, width, height) in CSS pixels."""
    name, at, box = arg.partition("@")
    if not re.fullmatch(r"[A-Za-z0-9._-]+", name):
        raise LookError("a shot's name is letters, digits, dot, dash and underscore, not %r" % name)
    if not at:
        return name, None
    try:
        x, y, w, h = (float(part) for part in box.split(","))
    except ValueError:
        raise LookError("a shot's box is @X,Y,W,H, not %r" % ("@" + box)) from None
    if w <= 0 or h <= 0:
        raise LookError("a shot's box needs a width and a height above 0")
    return name, (x, y, w, h)


# ---- a WebSocket client (RFC 6455) as far as DevTools needs it ----

def encode_frame(text, mask=None):
    """One masked text frame (a client must mask), `mask` four bytes (random by default)."""
    data = text.encode("utf-8")
    head = bytearray([0x81])
    if len(data) < 126:
        head.append(0x80 | len(data))
    elif len(data) < 65536:
        head += bytes([0x80 | 126]) + struct.pack(">H", len(data))
    else:
        head += bytes([0x80 | 127]) + struct.pack(">Q", len(data))
    mask = os.urandom(4) if mask is None else mask
    return bytes(head) + mask + bytes(byte ^ mask[index % 4] for index, byte in enumerate(data))


class WebSocket:
    def __init__(self, url, timeout=30):
        match = re.fullmatch(r"ws://([^/:]+):(\d+)(/.*)", url)
        if not match:
            raise LookError("not a DevTools address: %s" % url)
        host, port, path = match.group(1), int(match.group(2)), match.group(3)
        self.sock = socket.create_connection((host, port), timeout=timeout)
        self.sock.sendall(("GET %s HTTP/1.1\r\nHost: %s:%d\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                           "Sec-WebSocket-Key: %s\r\nSec-WebSocket-Version: 13\r\n\r\n"
                           % (path, host, port, base64.b64encode(os.urandom(16)).decode())).encode())
        buffer = b""
        while b"\r\n\r\n" not in buffer:
            chunk = self.sock.recv(4096)
            if not chunk:
                raise LookError("the browser closed the DevTools connection")
            buffer += chunk
        head, self.buffer = buffer.split(b"\r\n\r\n", 1)
        if b" 101 " not in head.split(b"\r\n")[0]:
            raise LookError("the browser refused the DevTools connection: %s" % head.split(b"\r\n")[0].decode("latin-1"))
        self.next_id = 0

    def need(self, count):
        while len(self.buffer) < count:
            chunk = self.sock.recv(1 << 20)
            if not chunk:
                raise LookError("the browser closed the DevTools connection")
            self.buffer += chunk
        out, self.buffer = self.buffer[:count], self.buffer[count:]
        return out

    def receive(self):
        """The next message as a dict (frames of one message joined; ping and pong skipped)."""
        message = b""
        while True:
            first, second = self.need(2)
            length = second & 0x7F
            if length == 126:
                length = struct.unpack(">H", self.need(2))[0]
            elif length == 127:
                length = struct.unpack(">Q", self.need(8))[0]
            payload = self.need(length)
            opcode = first & 0x0F
            if opcode == 8:
                raise LookError("the browser closed the DevTools connection")
            if opcode in (9, 10):
                continue
            message += payload
            if first & 0x80:
                return json.loads(message)

    def call(self, method, **params):
        """The result of one DevTools command (events that arrive meanwhile are skipped); a LookError when the browser answers an error."""
        self.next_id += 1
        self.sock.sendall(encode_frame(json.dumps({"id": self.next_id, "method": method, "params": params})))
        while True:
            reply = self.receive()
            if reply.get("id") == self.next_id:
                if "error" in reply:
                    raise LookError("%s: %s" % (method, reply["error"].get("message", reply["error"])))
                return reply.get("result", {})

    def close(self):
        try:
            self.sock.close()
        except OSError:
            pass


# ---- the page script for finding an element ----

def locate_js(selector):
    """A script that gives the element a selector names (or null): CSS, or text=WORDS for the smallest element that shows the words."""
    if selector.startswith("text="):
        words = json.dumps(selector[5:])
        return ('(function () { var words = %s, best = null, all = document.querySelectorAll("body *");'
                ' for (var i = 0; i < all.length; i++) { var e = all[i], r = e.getBoundingClientRect();'
                ' if (r.width > 0 && r.height > 0 && e.textContent.indexOf(words) >= 0 && (!best || best.textContent.length >= e.textContent.length)) best = e; }'
                ' return best; })()' % words)
    return "document.querySelector(%s)" % json.dumps(selector)


def process_tree(pid):
    """A process and all it started, as (pid, start time) pairs, from /proc/PID/task/*/children; [] where there is no /proc."""
    found, todo = [], [pid]
    while todo:
        one = todo.pop(0)
        started = process_start(one)
        if started is None:
            continue
        found.append((one, started))
        for children in glob.glob("/proc/%d/task/*/children" % one):
            try:
                with open(children) as kids:
                    todo.extend(int(kid) for kid in kids.read().split())
            except OSError:
                pass
    return found


def process_start(pid):
    """A process's start time in clock ticks since boot (so a reused pid is not taken for it); None once it is gone or a zombie."""
    try:
        with open("/proc/%d/stat" % pid) as stat:
            fields = stat.read().rsplit(")", 1)[1].split()
    except (OSError, IndexError):
        return None
    return None if fields[0] in ("Z", "X") else int(fields[19])


def profile_browsers(profile, proc="/proc"):
    """The pids of the processes started with --user-data-dir=PROFILE/data: a browser whose Popen was cut short, so Look never got it."""
    flag = ("--user-data-dir=" + os.path.join(profile, "data")).encode()
    found = []
    for entry in os.listdir(proc) if os.path.isdir(proc) else []:
        if not entry.isdigit() or int(entry) == os.getpid():
            continue
        try:
            with open(os.path.join(proc, entry, "cmdline"), "rb") as cmdline:
                if flag in cmdline.read().split(b"\0"):
                    found.append(int(entry))
        except OSError:
            pass
    return found


def stop_helpers(helpers, wait=5.0):
    """Kill the browser's helper processes and wait (up to WAIT seconds) until each is gone."""
    for pid, started in helpers:
        if process_start(pid) == started:
            try:
                os.kill(pid, signal.SIGKILL)
            except OSError:
                pass
    deadline = time.monotonic() + wait
    while any(process_start(pid) == started for pid, started in helpers) and time.monotonic() < deadline:
        time.sleep(0.05)


# Signals that stop a look cleanly: no start_new_session either, so a kill of the caller's process group still reaches the browser.
STOP_SIGNALS = (signal.SIGTERM, signal.SIGHUP)


def stopped_by_signal(walk, cleanup=None):
    """Runs `walk` (a test's body) and gives what it gives; a SIGTERM or SIGHUP during it, which Look turns into SystemExit so its browser is
    stopped, is re-raised as a KeyboardInterrupt after `cleanup()` (the test's own cleanups, which unittest skips for a KeyboardInterrupt).
    unittest counts a SystemExit as one test's error and starts the next test's browser; a KeyboardInterrupt stops the whole run
    (mission-look-signal). A Ctrl-C's own KeyboardInterrupt runs `cleanup()` too and goes on as it was. Only for tests: look.py's own command line keeps the SystemExit status."""
    try:
        return walk()
    except SystemExit as stop:
        if cleanup is not None:
            cleanup()
        raise KeyboardInterrupt("stopped by a signal (exit status %s)" % stop.code) from stop
    except KeyboardInterrupt:  # a Ctrl-C already stops the run, but unittest skips the test's cleanups for it too (mission-look-signal-fix)
        if cleanup is not None:
            cleanup()
        raise


def stops_the_run_on_signal(test_class):
    """A unittest class decorator: each test_ method goes through stopped_by_signal, with the test's own cleanups run on a stop."""
    def wrap(method):
        @functools.wraps(method)
        def wrapper(self, *args, **kwargs):
            return stopped_by_signal(lambda: method(self, *args, **kwargs), self.doCleanups)
        return wrapper
    for name, member in list(vars(test_class).items()):
        if name.startswith("test") and callable(member):
            setattr(test_class, name, wrap(member))
    return test_class


class Look:
    """The headless shell on a Mission page. `with Look(url, dark=True) as look:` then look.tap(...), look.shot(...)."""

    def __init__(self, url, dark=False, width=390, height=844, scale=1, ready=MISSION_READY, timeout=20, shell=None, out=None, prefix=None):
        self.url, self.dark, self.width, self.height, self.scale = url, dark, width, height, scale
        self.ready, self.timeout = ready, timeout
        self.shell = shell or find_shell()
        self.out = out or os.path.join(ROOT, SHOT_DIR)
        self.prefix = shot_prefix(prefix) if prefix is not None else branch_prefix()
        self.shots = []
        self.process = self.ws = self.profile = None
        self.old_handlers = {}
        self.cleaning = False
        self.launching = False  # from the handlers' install until self.process is set: a signal then waits in self.pending
        self.pending = None

    def stop_on_signal(self, signum, frame):
        # A SIGTERM or SIGHUP becomes a SystemExit, so __exit__ runs, the browser stops and the profile goes (mission-look-signals).
        # One that comes while the browser starts waits until self.process is set: raised inside Popen, it would leave the browser running
        # with nothing to kill it (mission-look-signal-fix).
        if self.launching:
            self.pending = self.pending or signum
        elif not self.cleaning:  # a second signal while __exit__ runs would cut its cleaning short
            raise SystemExit(128 + signum)

    def __enter__(self):
        self.launching, self.pending = True, None
        try:
            if threading.current_thread() is threading.main_thread():  # signal.signal works only there
                for signum in STOP_SIGNALS:
                    self.old_handlers[signum] = signal.signal(signum, self.stop_on_signal)
            self.profile = tempfile.mkdtemp(prefix="mission-look-")
            log_path = os.path.join(self.profile, "browser.log")
            with open(log_path, "wb") as log:
                self.process = self.launch([self.shell, "--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--remote-debugging-port=0",
                                        "--user-data-dir=" + os.path.join(self.profile, "data"),
                                        "--window-size=%d,%d" % (self.width, self.height), "about:blank"],
                                           stdout=subprocess.DEVNULL, stderr=log)
            self.launching = False
            if self.pending:
                raise SystemExit(128 + self.pending)
            self.connect(log_path)
            self.ws.call("Page.enable")
            self.ws.call("Runtime.enable")
            self.ws.call("Emulation.setDeviceMetricsOverride", width=self.width, height=self.height, deviceScaleFactor=self.scale, mobile=True)
            self.ws.call("Emulation.setEmulatedMedia", features=[{"name": "prefers-color-scheme", "value": "dark" if self.dark else "light"}])
            self.ws.call("Page.navigate", url=self.url)
            self.until('document.readyState === "complete"')
            if self.ready:
                self.until(self.ready)
        except BaseException:
            self.launching = False
            self.__exit__(None, None, None)
            raise
        return self

    def launch(self, command, **options):
        """Starts the browser (a test puts its own in place)."""
        return subprocess.Popen(command, **options)

    def connect(self, log_path):
        deadline = time.monotonic() + self.timeout
        while time.monotonic() < deadline:
            if self.process.poll() is not None:
                raise LookError("the browser stopped at once (status %s)" % self.process.returncode)
            with open(log_path, "rb") as log:
                found = re.search(rb"DevTools listening on ws://127\.0\.0\.1:(\d+)/", log.read())
            if found:
                port = int(found.group(1))
                pages = json.load(urllib.request.urlopen("http://127.0.0.1:%d/json" % port, timeout=10))
                page = [target for target in pages if target.get("type") == "page"]
                if page:
                    self.ws = WebSocket(page[0]["webSocketDebuggerUrl"], timeout=self.timeout + 10)
                    return
            time.sleep(0.1)
        raise LookError("the browser did not say where to connect within %d s" % self.timeout)

    def __exit__(self, *exc):
        self.cleaning = True
        if self.ws:
            self.ws.close()
        if self.process:
            helpers = process_tree(self.process.pid)[1:]
            self.process.kill()
            self.process.wait()
            stop_helpers(helpers)  # they die with the browser, but not at once, and one still writing races the rmtree
        if self.profile:
            # A browser whose Popen a Ctrl-C cut short is not self.process; its command line still names the profile.
            stop_helpers([(pid, started) for pid in profile_browsers(self.profile) for started in [process_start(pid)] if started is not None])
            shutil.rmtree(self.profile, ignore_errors=True)
        self.ws = self.process = self.profile = None
        for signum, handler in self.old_handlers.items():
            signal.signal(signum, handler)
        self.old_handlers = {}
        self.cleaning = False
        return False

    # -- steps --

    def eval(self, js):
        """What the script gives (JSON data); a LookError, with the page's own message, when it throws."""
        reply = self.ws.call("Runtime.evaluate", expression=js, returnByValue=True, awaitPromise=True)
        if reply.get("exceptionDetails"):
            details = reply["exceptionDetails"]
            raise LookError("the script threw: %s" % ((details.get("exception") or {}).get("description") or details.get("text")))
        return reply.get("result", {}).get("value")

    def until(self, js, timeout=None):
        deadline = time.monotonic() + (self.timeout if timeout is None else timeout)
        while True:
            try:
                if self.eval(js):
                    return
            except LookError:
                pass  # the page may not have a document yet
            if time.monotonic() > deadline:
                raise LookError("timed out waiting for: %s" % js[:120])
            time.sleep(0.1)

    def box(self, selector, scroll=True):
        """The element's box in CSS pixels as {x, y, w, h} (scrolled to the middle first); a LookError when there is none or it has no size."""
        found = self.eval('(function () { var e = %s; if (!e) return null; %s var r = e.getBoundingClientRect();'
                          ' return {x: r.left, y: r.top, w: r.width, h: r.height}; })()'
                          % (locate_js(selector), 'e.scrollIntoView({block: "center", inline: "center"});' if scroll else ""))
        if not found:
            raise LookError("no element for %s" % selector)
        if found["w"] <= 0 or found["h"] <= 0:
            raise LookError("%s has no size (it is hidden)" % selector)
        return found

    def tap(self, selector):
        """Scroll to the element and press and release the mouse at its centre, so what a finger would reach is what is tapped (a sticky
        header over it taps the header, and the shot shows it)."""
        box = self.box(selector)
        x, y = box["x"] + box["w"] / 2, box["y"] + box["h"] / 2
        for kind in ("mouseMoved", "mousePressed", "mouseReleased"):
            self.ws.call("Input.dispatchMouseEvent", type=kind, x=x, y=y, button="none" if kind == "mouseMoved" else "left", clickCount=0 if kind == "mouseMoved" else 1)
        time.sleep(0.4)  # the page's own change (a refresh, a fetch) gets a moment

    def scroll(self, selector):
        self.box(selector)

    def text(self, selector):
        found = self.eval("(function () { var e = %s; return e ? e.textContent.replace(/\\s+/g, \" \").trim() : null; })()" % locate_js(selector))
        if found is None:
            raise LookError("no element for %s" % selector)
        return found if len(found) <= 300 else found[:299] + "…"

    def shot(self, name, clip=None, full=False):
        """Save a screenshot as OUT/PREFIX-NAME.png (a crop box in CSS pixels as (x, y, w, h)); the path."""
        params = {"format": "png"}
        if full:
            size = self.ws.call("Page.getLayoutMetrics")["cssContentSize"]
            clip = (0, 0, size["width"], size["height"])
            params["captureBeyondViewport"] = True
        if clip:
            # a box of what is on screen now: DevTools counts a clip from the top of the page, so the scroll is added
            scrolled = full and {"x": 0, "y": 0} or self.eval("({x: window.pageXOffset, y: window.pageYOffset})")
            params["clip"] = {"x": clip[0] + scrolled["x"], "y": clip[1] + scrolled["y"], "width": clip[2], "height": clip[3], "scale": 1}
        data = base64.b64decode(self.ws.call("Page.captureScreenshot", **params)["data"])
        os.makedirs(self.out, exist_ok=True)
        path = os.path.join(self.out, "%s-%s.png" % (self.prefix, name) if self.prefix else "%s.png" % name)
        with open(path, "wb") as handle:
            handle.write(data)
        self.shots.append((name, path))
        return path


def png_size(path):
    """(width, height) of a PNG file, from its header."""
    with open(path, "rb") as handle:
        head = handle.read(24)
    if head[:8] != b"\x89PNG\r\n\x1a\n":
        raise LookError("%s is not a PNG" % path)
    return struct.unpack(">II", head[16:24])


def make_sheet(shots, path, columns=2, which=shutil.which, run=subprocess.run):
    """Join (label, file) shots into one sheet under their labels with `magick montage`, as look_sheet does; the path, or a LookError."""
    magick = which("magick")
    if not magick:
        raise LookError("--sheet needs ImageMagick's `magick` on the PATH")
    args = []
    for label, file in shots:
        args += ["-label", label, file]
    fonts = run([magick, "-list", "font"], capture_output=True, text=True, timeout=60).stdout  # a font with real letters, as look_sheet picks
    font = re.search(r"Font: (DejaVu-Sans|Liberation-Sans|Noto-Sans)$", fonts, re.M)
    done = run([magick, "montage", *(["-font", font.group(1)] if font else []), "-pointsize", "14", "-background", "#1b1b1f", "-fill", "#e0e0e0", *args,
                "-tile", "%dx" % columns, "-geometry", "+6+6", path], capture_output=True, text=True, timeout=120)
    if done.returncode != 0:
        raise LookError("magick montage failed: %s" % (done.stderr or "").strip()[:200])
    return path


def check_steps(steps):
    """Parse every step now (a LookError for the first wrong one), so a typo does not cost a browser start."""
    for step in steps:
        kind, arg = parse_step(step)
        if kind in ("shot", "fullshot"):
            parse_shot(arg)


def run_steps(look, steps, say=print):
    """Do each step in order, saying what it found; a LookError ends the run."""
    for step in steps:
        kind, arg = parse_step(step)
        if kind in ("shot", "fullshot"):
            name, clip = parse_shot(arg)
            say(look.shot(name, clip, full=kind == "fullshot"))
        elif kind == "tap":
            look.tap(arg)
        elif kind == "scroll":
            look.scroll(arg)
        elif kind == "text":
            say("%s: %s" % (arg, look.text(arg)))
        elif kind == "eval":
            say(json.dumps(look.eval(arg), ensure_ascii=False))
        elif kind == "until":
            look.until(arg)
        elif kind == "wait":
            time.sleep(float(arg))


def main(argv=None):
    parser = argparse.ArgumentParser(description="Open a Mission Control page in a headless browser, tap and screenshot (see the file's top).")
    parser.add_argument("url")
    parser.add_argument("steps", nargs="*", help="shot:NAME, fullshot:NAME, tap:SEL, scroll:SEL, text:SEL, eval:JS, until:JS, wait:SECONDS")
    parser.add_argument("--dark", action="store_true")
    parser.add_argument("--width", type=int, default=390)
    parser.add_argument("--height", type=int, default=844)
    parser.add_argument("--scale", type=float, default=1)
    parser.add_argument("--ready", default=MISSION_READY)
    parser.add_argument("--timeout", type=float, default=20)
    parser.add_argument("--prefix")
    parser.add_argument("--out")
    parser.add_argument("--sheet")
    parser.add_argument("--shell")
    args = parser.parse_args(argv)
    if not urllib.parse.urlsplit(args.url).scheme.startswith("http"):
        parser.error("the address must be http://...")
    try:
        check_steps(args.steps)  # a wrong step is found before the browser starts
        with Look(args.url, args.dark, args.width, args.height, args.scale, args.ready, args.timeout, args.shell, args.out, args.prefix) as look:
            try:
                run_steps(look, args.steps)
            finally:
                if args.sheet and look.shots:
                    print(make_sheet([(("%s" % name), path) for name, path in look.shots],
                                     os.path.join(look.out, "%s-%s.png" % (look.prefix, args.sheet) if look.prefix else "%s.png" % args.sheet)))
    except (LookError, OSError) as error:
        print("look: %s (%s)" % (error, plain_url(args.url)), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
