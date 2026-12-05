#!/usr/bin/env python3
"""tools/mission/look.py (mission-look, 2026-12-04): the pure parts (the shell lookup, shot names, steps, the WebSocket frames, the sheet
command) and, when a headless shell is installed, a real look at a Mission Control page served from a fixture on a free port (the
screenshot's size, a tap that opens a fold and one that fetches, the dark scheme, a crop, a missing element, the command line).

    python3 tools/test_mission_look.py
"""
import contextlib
import io
import json
import os
import re
import shutil
import signal
import socket
import subprocess
import sys
import tempfile
import threading
import time
import unittest
import unittest.mock

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "mission"))
sys.path.insert(0, HERE)
import look  # noqa: E402
import nettest  # noqa: E402
import server  # noqa: E402
import test_mission_server as fixtures  # noqa: E402

try:
    SHELL = look.find_shell()
except look.LookError:
    SHELL = None
TOKEN = "look_test_key_0123456789"


# The child run of the signal test: a class of two tests decorated as the Browser class is; the first one sits in a Look on a probe server.
TWO_TESTS = r'''
import http.server, os, sys, threading, unittest
sys.path.insert(0, sys.argv[1]); sys.path.insert(0, sys.argv[2])
import look
WORK, SHELL = sys.argv[3], sys.argv[4]

@look.stops_the_run_on_signal
class Two(unittest.TestCase):
    def test_a_first(self):
        probe = http.server.ThreadingHTTPServer(("127.0.0.1", 0), http.server.SimpleHTTPRequestHandler)
        threading.Thread(target=probe.serve_forever, daemon=True).start()
        def close():
            probe.shutdown(); probe.server_close()
            open(os.path.join(WORK, "cleaned"), "w").close()
        self.addCleanup(close)
        with look.Look("http://127.0.0.1:%d/" % probe.server_address[1], ready="", shell=SHELL, out=WORK, prefix="two", timeout=30):
            print("up", flush=True)
            print(probe.server_address[1], flush=True)
            import time; time.sleep(60)

    def test_b_second(self):
        open(os.path.join(WORK, "second-ran"), "w").close()

unittest.main(argv=["run_two"])
'''


class Pure(unittest.TestCase):
    def test_the_shell_comes_from_the_variable_else_the_newest_in_the_cache(self):
        home = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, home, True)
        for version in ("1194", "1200", "999"):
            folder = os.path.join(home, ".cache", "ms-playwright", "chromium_headless_shell-" + version, "chrome-linux")
            os.makedirs(folder)
            open(os.path.join(folder, "headless_shell"), "w").close()
        self.assertIn("chromium_headless_shell-1200", look.find_shell({}, home))
        mine = os.path.join(home, "mine")
        open(mine, "w").close()
        os.chmod(mine, 0o755)
        self.assertEqual(look.find_shell({"VR_HEADLESS_SHELL": mine}, home), mine)
        with self.assertRaises(look.LookError) as why:
            look.find_shell({"VR_HEADLESS_SHELL": os.path.join(home, "nope")}, home)
        self.assertIn("VR_HEADLESS_SHELL", str(why.exception))
        with self.assertRaises(look.LookError) as why:
            look.find_shell({}, tempfile.mkdtemp())
        self.assertIn("VR_HEADLESS_SHELL", str(why.exception))

    def test_the_exit_stops_the_browsers_helpers_too_before_the_profile_goes(self):
        # A stand-in browser whose helper outlives it, as chromium's do for a moment (one still writing raced the profile's removal).
        page = look.Look("http://127.0.0.1:1/", shell="/bin/sh", prefix="x")
        page.profile = tempfile.mkdtemp(prefix="mission-look-test-")
        page.process = subprocess.Popen(["/bin/sh", "-c", "sleep 60 & echo $!; wait"], stdout=subprocess.PIPE, text=True)
        helper = int(page.process.stdout.readline())
        page.process.stdout.close()
        tree = [(helper, start_time(helper))]
        self.addCleanup(stop_all, tree)
        profile = page.profile
        page.__exit__(None, None, None)
        self.assertEqual(still_running(tree, wait=0), [], "the helper is stopped and gone when the exit returns")
        self.assertFalse(os.path.exists(profile))

    def test_a_signal_during_a_test_stops_the_run_after_the_tests_own_cleanups(self):
        def walk():
            raise SystemExit(128 + signal.SIGTERM)  # what look.Look's handler raises
        cleaned = []
        with self.assertRaises(KeyboardInterrupt) as stop:
            look.stopped_by_signal(walk, lambda: cleaned.append("done"))
        self.assertIn("143", str(stop.exception))
        self.assertEqual(cleaned, ["done"], "the cleanups unittest skips for a KeyboardInterrupt ran first")
        self.assertEqual(look.stopped_by_signal(lambda: ["a line"], cleaned.clear), ["a line"])
        self.assertEqual(cleaned, ["done"], "a test that ends normally runs nothing extra")
        with self.assertRaises(ValueError):
            look.stopped_by_signal(lambda: int("x"))  # any other error stays the test's own failure
        def ctrl_c():
            raise KeyboardInterrupt
        cleaned.clear()
        with self.assertRaises(KeyboardInterrupt) as stop:
            look.stopped_by_signal(ctrl_c, lambda: cleaned.append("done"))
        self.assertIsNone(stop.exception.__cause__, "a Ctrl-C goes on as it was")
        self.assertEqual(cleaned, ["done"], "a Ctrl-C runs the test's own cleanups too, which unittest skips for it")

    def a_launch(self, then):
        """A Look whose browser is a sleeping python with the browser's own arguments; `then(look)` runs right after it is spawned, still
        inside the launch, where a signal used to leave it running."""
        spawned = []

        class Cut(look.Look):
            def launch(page, command, **options):
                child = subprocess.Popen([sys.executable, "-c", "import time; time.sleep(60)"] + command[1:], **options)
                spawned.append((child, command))
                self.addCleanup(lambda: child.poll() is None and (child.kill(), child.wait()))
                then(page)
                return child
        return Cut("http://127.0.0.1:1/", shell="/bin/sh", prefix="x", timeout=5), spawned

    def assert_stopped(self, spawned):
        child, command = spawned[0]
        try:
            child.wait(timeout=3)
        except subprocess.TimeoutExpired:
            self.fail("the browser started while the signal came is still running")
        profile = [arg for arg in command if arg.startswith("--user-data-dir=")][0][len("--user-data-dir="):]
        self.assertFalse(os.path.exists(os.path.dirname(profile)), "its profile is gone")

    def test_a_signal_while_the_browser_starts_waits_until_the_browser_can_be_stopped(self):
        def term(page):
            os.kill(os.getpid(), signal.SIGTERM)
            time.sleep(0.05)  # the handler runs here, inside the launch
        before = signal.getsignal(signal.SIGTERM)
        page, spawned = self.a_launch(term)
        with self.assertRaises(SystemExit) as stop, unittest.mock.patch.object(look, "profile_browsers", lambda profile: []):
            page.__enter__()  # the backstop off: the held signal alone must leave the browser where the exit can stop it
        self.assertEqual(stop.exception.code, 128 + signal.SIGTERM, "the signal still stops the look, with its own status")
        self.assert_stopped(spawned)
        self.assertIs(signal.getsignal(signal.SIGTERM), before)

    def test_a_ctrl_c_while_the_browser_starts_still_stops_the_browser(self):
        # A KeyboardInterrupt is not held back; the exit finds the browser by the profile on its command line.
        def interrupt(page):
            raise KeyboardInterrupt
        page, spawned = self.a_launch(interrupt)
        with self.assertRaises(KeyboardInterrupt):
            page.__enter__()
        self.assert_stopped(spawned)

    def test_the_look_command_line_keeps_the_signals_exit_status(self):
        # look.py's own handler still raises SystemExit; only the tests turn it into a stop of the run.
        with open(os.path.join(HERE, "mission", "look.py"), encoding="utf-8") as handle:
            self.assertIn("raise SystemExit(128 + signum)", handle.read())

    def test_the_shot_prefix_is_the_look_librarys(self):
        self.assertEqual(look.shot_prefix("Mission_Look/Two"), "mission-look-two")
        self.assertEqual(look.shot_prefix("a b!c"), "abc")
        self.assertEqual(look.shot_prefix(None), "")

    def test_an_address_prints_without_its_key(self):
        shown = look.plain_url("http://192.168.1.2:8765/page?t=SECRET&x=1#frag")
        self.assertEqual(shown, "http://192.168.1.2:8765/page")
        self.assertNotIn("SECRET", shown)

    def test_steps_are_parsed_and_wrong_ones_named(self):
        self.assertEqual(look.parse_step("tap:#a b"), ("tap", "#a b"))
        self.assertEqual(look.parse_step("eval:1+1;x:y"), ("eval", "1+1;x:y"))
        self.assertEqual(look.parse_step("wait:0.5"), ("wait", "0.5"))
        for bad, word in (("click:#a", "unknown step"), ("tap", "needs an argument"), ("tap:", "needs an argument"), ("wait:soon", "number"),
                          ("wait:-1", "number")):
            with self.assertRaises(look.LookError) as why:
                look.parse_step(bad)
            self.assertIn(word, str(why.exception), bad)
        with self.assertRaises(look.LookError):
            look.check_steps(["tap:#a", "shot:bad name"])
        with self.assertRaises(look.LookError):
            look.check_steps(["shot:x@1,2,3"])
        look.check_steps(["tap:#a", "shot:ok@0,10,390,300", "fullshot:all", "text:h1", "until:true"])

    def test_a_shot_has_a_name_and_maybe_a_box(self):
        self.assertEqual(look.parse_shot("tap-open"), ("tap-open", None))
        self.assertEqual(look.parse_shot("part@0,10.5,390,300"), ("part", (0.0, 10.5, 390.0, 300.0)))
        for bad in ("a/b", "x@1,2", "x@1,2,0,5", "x@a,b,c,d", "@1,2,3,4"):
            with self.assertRaises(look.LookError, msg=bad):
                look.parse_shot(bad)

    def test_a_frame_has_the_mask_and_the_length_for_each_size(self):
        for size, head in ((5, 2), (125, 2), (126, 4), (65535, 4), (65536, 10)):
            frame = look.encode_frame("a" * size, mask=b"\x01\x02\x03\x04")
            self.assertEqual(frame[0], 0x81)
            self.assertTrue(frame[1] & 0x80, "a client frame is masked")
            self.assertEqual(len(frame), head + 4 + size)
            self.assertEqual(bytes(byte ^ b"\x01\x02\x03\x04"[i % 4] for i, byte in enumerate(frame[head + 4:])), b"a" * size)

    def test_the_websocket_reads_split_frames_skips_pings_and_events(self):
        # a fake DevTools end: the handshake, an event, a ping, then the answer in two frames
        listener, port = nettest.listener(self)

        def peer():
            connection, _ = listener.accept()
            with connection:
                data = b""
                while b"\r\n\r\n" not in data:
                    data += connection.recv(4096)
                text = lambda payload, first=0x81: bytes([first, len(payload)]) + payload  # noqa: E731
                answer = json.dumps({"id": 1, "result": {"ok": True}}).encode()
                connection.sendall(b"HTTP/1.1 101 Switching Protocols\r\n\r\n" + text(b'{"method":"event"}') + bytes([0x89, 0])
                                   + text(answer[:10], 0x01) + text(answer[10:], 0x80))
                connection.recv(4096)

        thread = threading.Thread(target=peer, daemon=True)
        thread.start()
        ws = look.WebSocket("ws://127.0.0.1:%d/x" % port, timeout=5)
        self.assertEqual(ws.call("Some.method"), {"ok": True})
        ws.close()
        thread.join(5)

    def test_the_sheet_command_labels_each_shot_and_a_missing_magick_is_said(self):
        calls = []

        def run(command, **kwargs):
            calls.append(command)
            return subprocess.CompletedProcess(command, 0, "  Font: Foo\n  Font: Noto-Sans\n  Font: DejaVu-Sans-Bold\n", "")
        path = look.make_sheet([("one", "/s/a.png"), ("two", "/s/b.png")], "/s/sheet.png", which=lambda name: "/bin/magick", run=run)
        self.assertEqual(path, "/s/sheet.png")
        self.assertEqual(calls[0], ["/bin/magick", "-list", "font"])
        command = calls[1]
        self.assertEqual(command[command.index("-font") + 1], "Noto-Sans", "a font with letters, or the labels are boxes")
        self.assertEqual(command[:2], ["/bin/magick", "montage"])
        self.assertEqual([command[i + 1] for i, word in enumerate(command) if word == "-label"], ["one", "two"])
        self.assertIn("/s/a.png", command)
        self.assertEqual(command[-1], "/s/sheet.png")
        with self.assertRaises(look.LookError) as why:
            look.make_sheet([("one", "a")], "s.png", which=lambda name: None)
        self.assertIn("magick", str(why.exception))
        with self.assertRaises(look.LookError):
            look.make_sheet([("one", "a")], "s.png", which=lambda name: "/bin/magick",
                            run=lambda command, **kw: subprocess.CompletedProcess(command, 1, "", "boom"))

    def test_the_locator_quotes_what_it_is_given(self):
        self.assertEqual(look.locate_js('a[href="x"]'), 'document.querySelector("a[href=\\"x\\"]")')
        self.assertIn('"say \\"hi\\""', look.locate_js('text=say "hi"'))

    def test_a_missing_shell_is_a_clear_error_and_the_command_line_says_so(self):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            status = look.main(["http://127.0.0.1:1/?t=SECRET", "--shell", "/no/such/shell", "tap:#a"])
        self.assertEqual(status, 1)
        self.assertNotIn("SECRET", err.getvalue() + out.getvalue())
        with contextlib.redirect_stderr(io.StringIO()) as err:
            self.assertEqual(look.main(["http://127.0.0.1:1/", "nonsense:x"]), 1)
        self.assertIn("unknown step", err.getvalue())

    def test_the_tool_reads_no_file_but_its_shots_and_runs_no_shell(self):
        with open(os.path.join(HERE, "mission", "look.py"), encoding="utf-8") as handle:
            source = handle.read()
        self.assertNotIn("shell=True", source)
        self.assertNotIn("os.system", source)
        self.assertNotIn("import requests", source)


def start_time(pid):
    """A process's start (in clock ticks since boot), so a reused pid is not taken for the one seen; None once it is gone."""
    try:
        with open("/proc/%d/stat" % pid) as stat:
            return int(stat.read().rsplit(")", 1)[1].split()[19])
    except (OSError, IndexError, ValueError):
        return None


def cmdline(pid):
    try:
        with open("/proc/%d/cmdline" % pid, "rb") as line:
            return [arg.decode(errors="replace") for arg in line.read().split(b"\0") if arg]
    except OSError:
        return []


def browser_tree(pid):
    """(pid, start) of a process and all it started, by walking /proc/PID/task/*/children: only this run's browser, never another look's."""
    found, todo = [], [pid]
    while todo:
        one = todo.pop(0)
        started = start_time(one)
        if started is None:
            continue
        found.append((one, started))
        try:
            tasks = os.listdir("/proc/%d/task" % one)
        except OSError:
            continue
        for task in tasks:
            try:
                with open("/proc/%d/task/%s/children" % (one, task)) as children:
                    todo.extend(int(child) for child in children.read().split())
            except OSError:
                pass
    return found


def still_running(tree, wait=5.0):
    """The processes of a tree still alive (not zombies) after up to WAIT seconds. The tests ask with no wait: Look's exit waits for them
    itself, since a helper still writing races the profile's removal."""
    deadline = time.monotonic() + wait
    while True:
        alive = [pid for pid, started in tree if start_time(pid) == started and not zombie(pid)]
        if not alive or time.monotonic() > deadline:
            return alive
        time.sleep(0.1)


def zombie(pid):
    try:
        with open("/proc/%d/stat" % pid) as stat:
            return stat.read().rsplit(")", 1)[1].split()[0] == "Z"
    except OSError:
        return True


def stop_all(tree):
    for pid in still_running(tree, wait=0):
        with contextlib.suppress(OSError):
            os.kill(pid, signal.SIGKILL)


@unittest.skipUnless(SHELL, "no headless shell is installed")
@look.stops_the_run_on_signal
class Browser(unittest.TestCase):
    """A real look at Mission Control's page, served from busy_day on a free port with a key (as --lan does)."""

    def setUp(self):
        self.out = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.out, True)
        inbox_dir = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, inbox_dir, True)
        self.server = server.make_server("127.0.0.1", 0, token=TOKEN, lan=True, collect_fn=fixtures.busy_day,
                                         inbox_file=os.path.join(inbox_dir, "events.jsonl"))
        self.server.RequestHandlerClass.log_message = lambda *args: None
        nettest.start(self, self.server)
        self.url = "http://127.0.0.1:%d/?t=%s" % (self.server.server_address[1], TOKEN)

    def look(self, **options):
        return look.Look(self.url, out=self.out, prefix="test-look", timeout=30, **options)

    def test_a_section_panel_fits_a_phone_with_a_305_character_title(self):
        """The Sections tab at 390 px (mission-section-page): busy_day_sections, whose Ships panel quotes a 305-character title."""
        inbox_dir = tempfile.mkdtemp()  # a second server beside setUp's (its cleanup stops both)
        self.addCleanup(shutil.rmtree, inbox_dir, True)
        self.server = server.make_server("127.0.0.1", 0, token=TOKEN, lan=True, collect_fn=fixtures.busy_day_sections, repo="/nonexistent",
                                         inbox_file=os.path.join(inbox_dir, "events.jsonl"))
        self.server.RequestHandlerClass.log_message = lambda *args: None
        nettest.start(self, self.server)
        self.url = "http://127.0.0.1:%d/?t=%s#sections/ships" % (self.server.server_address[1], TOKEN)
        with self.look() as page:
            page.until('document.getElementById("sec-panel").textContent.indexOf("Planned") >= 0')
            self.assertEqual(page.eval("document.documentElement.scrollWidth"), 390, "nothing runs off the side")
            chip = page.box("#sec-chips a")
            self.assertLess(chip["w"], 195, "two chips to a row")
            self.assertIn("Helm keeps its target", page.eval('document.getElementById("sec-panel").textContent'))
            page.shot("sections-ships", full=True)
            page.tap("text=Tooling")
            page.until('document.getElementById("sec-panel").textContent.indexOf("does not check Tooling") >= 0')

    def test_a_shot_is_a_phone_wide_png_named_after_the_prefix(self):
        with self.look() as page:
            path = page.shot("first")
            self.assertEqual(os.path.basename(path), "test-look-first.png")
            self.assertEqual(look.png_size(path), (390, 844))
            self.assertEqual(page.eval("window.innerWidth"), 390)
            self.assertEqual(page.shots, [("first", path)])

    def test_a_tap_opens_a_fold_and_a_second_tap_fetches_the_older_problems(self):
        with self.look() as page:
            self.assertEqual(page.eval('document.getElementById("problems-box").open'), False)
            page.tap("#problems-box > summary")
            self.assertEqual(page.eval('document.getElementById("problems-box").open'), True)
            before = page.text("#problems-count")
            self.assertIn("Show 4 more", page.text("#problems-older"))
            page.tap("#problems-older")
            page.until('document.getElementById("problems-older").textContent.indexOf("Hide") === 0')
            self.assertEqual((before, page.text("#problems-count")), ("8", "10"))

    def test_a_tap_by_its_words_and_the_key_stays_out_of_the_address(self):
        with self.look() as page:
            page.tap("text=Timeline")
            self.assertEqual(page.eval('document.getElementById("timeline-box").open'), True)
            self.assertNotIn(TOKEN, page.eval("location.href"))  # the page took ?t= out of its address

    def test_the_dark_scheme_is_asked_for_and_light_is_the_default(self):
        with self.look(dark=True) as page:
            self.assertTrue(page.eval('matchMedia("(prefers-color-scheme: dark)").matches'))
            dark = page.eval("getComputedStyle(document.body).backgroundColor")
        with self.look() as page:
            self.assertFalse(page.eval('matchMedia("(prefers-color-scheme: dark)").matches'))
            self.assertNotEqual(page.eval("getComputedStyle(document.body).backgroundColor"), dark)

    def test_a_crop_and_a_full_page_have_their_own_sizes(self):
        with self.look(scale=2) as page:
            self.assertEqual(look.png_size(page.shot("part", clip=(0, 0, 200, 100))), (400, 200))
            full = look.png_size(page.shot("all", full=True))
            self.assertEqual(full[0], 780)
            self.assertGreater(full[1], 2 * 844)

    def test_a_crop_is_of_what_is_on_screen_after_a_scroll(self):
        with self.look() as page:
            top = page.shot("top", clip=(0, 0, 390, 300))
            page.tap("#problems-box > summary")  # scrolls the page down
            self.assertGreater(page.eval("window.pageYOffset"), 200)
            lower = page.shot("lower", clip=(0, 0, 390, 300))
            self.assertEqual(look.png_size(lower), (390, 300))
            with open(top, "rb") as one, open(lower, "rb") as two:
                self.assertNotEqual(one.read(), two.read())
            self.assertGreater(os.path.getsize(lower), 3000, "a blank clip compresses to almost nothing")

    def test_a_missing_or_hidden_element_and_a_throwing_script_are_errors_not_hangs(self):
        with self.look() as page:
            with self.assertRaises(look.LookError) as why:
                page.tap("#no-such-thing")
            self.assertIn("no element", str(why.exception))
            with self.assertRaises(look.LookError) as why:
                page.eval("nonsense.thing")
            self.assertIn("threw", str(why.exception))
            with self.assertRaises(look.LookError):
                page.until("false", timeout=0.5)
            page.eval('document.getElementById("problems-box").style.display = "none"')
            with self.assertRaises(look.LookError) as why:
                page.tap("#problems-box")
            self.assertIn("no size", str(why.exception))

    def test_a_page_that_never_draws_times_out_and_the_browser_stops(self):
        class Recording(look.Look):
            def connect(self, log_path):
                super().connect(log_path)
                self.tree = browser_tree(self.process.pid)
                self.kept = self.profile

        recording = Recording(self.url, out=self.out, prefix="x", timeout=2, ready="false")
        recording.tree = []
        self.addCleanup(lambda: stop_all(recording.tree))
        with self.assertRaises(look.LookError):
            with recording:
                pass
        self.assertGreater(len(recording.tree), 1, "the browser and its helpers were seen")
        self.assertEqual(still_running(recording.tree, wait=0), [], "a failed start leaves no browser behind, not even a helper on its way out")
        self.assertFalse(os.path.exists(recording.kept), "nor its profile")

    def test_a_terminated_look_stops_its_browser_and_removes_its_profile(self):
        run = subprocess.Popen([sys.executable, "-I", "-u", os.path.join(HERE, "mission", "look.py"), self.url, "--out", self.out,
                                "--prefix", "term", "shot:one", "wait:60"], stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
        tree = []
        self.addCleanup(stop_all, tree)
        self.addCleanup(run.kill)
        line = run.stdout.readline()  # the shot is taken: the browser is up and the steps are running
        self.assertIn("term-one.png", line, run.stderr.read() if not line else line)
        tree.extend(browser_tree(run.pid)[1:])
        self.assertGreater(len(tree), 1, "the browser and its helpers were seen")
        profiles = {found for pid, _ in tree for found in re.findall(r"--user-data-dir=(\S+)", " ".join(cmdline(pid)))}  # chromium joins its own
        self.assertEqual(len(profiles), 1, [cmdline(pid) for pid, _ in tree])
        profile = profiles.pop()
        self.assertIn("mission-look-", profile)
        run.send_signal(signal.SIGTERM)
        run.communicate(timeout=30)
        self.assertEqual(run.returncode, 128 + signal.SIGTERM, "the signal became a clean exit, not a kill")
        self.assertEqual(still_running(tree, wait=0), [], "no browser process is left, not even a helper on its way out")
        self.assertFalse(os.path.exists(os.path.dirname(profile)), "nor its profile folder")

    def test_a_signal_stops_a_whole_unittest_run_not_one_test_and_leaves_nothing_behind(self):
        """Two tests, the first inside a Look and a probe server; a SIGTERM must end the run before the second starts, and remove the
        browser, its profile and the server (the old handling failed the first test and went on to the second)."""
        work = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, work, True)
        script = os.path.join(work, "run_two.py")
        with open(script, "w", encoding="utf-8") as handle:
            handle.write(TWO_TESTS)
        run = subprocess.Popen([sys.executable, "-I", "-u", script, os.path.join(HERE, "mission"), HERE, work, SHELL],
                               stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
        tree = []
        self.addCleanup(stop_all, tree)
        self.addCleanup(run.kill)
        line = run.stdout.readline()  # the first test is inside its look
        self.assertEqual(line.strip(), "up", run.stderr.read() if not line else line)
        tree.extend(browser_tree(run.pid)[1:])
        self.assertGreater(len(tree), 1, "the browser and its helpers were seen")
        profiles = {found for pid, _ in tree for found in re.findall(r"--user-data-dir=(\S+)", " ".join(cmdline(pid)))}
        self.assertEqual(len(profiles), 1)
        profile = profiles.pop()
        port = int(run.stdout.readline())
        run.send_signal(signal.SIGTERM)
        out, err = run.communicate(timeout=30)
        self.assertNotEqual(run.returncode, 0)
        self.assertIn("KeyboardInterrupt", err)
        self.assertFalse(os.path.exists(os.path.join(work, "second-ran")), "the second test never started")
        self.assertTrue(os.path.exists(os.path.join(work, "cleaned")), "the first test's own cleanups ran (its probe server was shut down)")
        self.assertEqual(still_running(tree, wait=0), [], "no browser process is left")
        self.assertFalse(os.path.exists(os.path.dirname(profile)), "nor its profile folder")
        with self.assertRaises(OSError, msg="nor the probe server"):
            socket.create_connection(("127.0.0.1", port), timeout=2).close()

    def test_the_command_line_runs_the_steps_prints_the_paths_and_never_the_key(self):
        run = subprocess.run([sys.executable, "-I", os.path.join(HERE, "mission", "look.py"), self.url, "--out", self.out, "--prefix", "cli",
                              "--dark", "tap:#problems-box > summary", "text:#problems-count", "shot:one@0,0,390,300", "eval:1+1"],
                             capture_output=True, text=True, timeout=120)
        self.assertEqual(run.returncode, 0, run.stderr)
        self.assertIn(os.path.join(self.out, "cli-one.png"), run.stdout)
        self.assertIn("#problems-count: 8", run.stdout)
        self.assertEqual(run.stdout.strip().splitlines()[-1], "2")
        self.assertEqual(look.png_size(os.path.join(self.out, "cli-one.png")), (390, 300))
        self.assertNotIn(TOKEN, run.stdout + run.stderr)
        failed = subprocess.run([sys.executable, "-I", os.path.join(HERE, "mission", "look.py"), self.url, "--out", self.out,
                                 "tap:#no-such-thing"], capture_output=True, text=True, timeout=120)
        self.assertEqual(failed.returncode, 1)
        self.assertIn("no element for #no-such-thing", failed.stderr)
        self.assertNotIn(TOKEN, failed.stderr)


if __name__ == "__main__":
    unittest.main()
