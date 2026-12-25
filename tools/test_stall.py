"""tools/client-test/stall.py: a process frozen for a while goes on again, whatever ends the stall."""
import pathlib
import signal
import subprocess
import sys
import time
import unittest

TOOL = pathlib.Path(__file__).parent / "client-test" / "stall.py"


def state(pid):
    """The process's state letter: T while it is stopped."""
    return pathlib.Path(f"/proc/{pid}/stat").read_text().rsplit(")", 1)[1].split()[0]


def until(what, seconds=5):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if what():
            return True
        time.sleep(0.01)
    return False


class StallTest(unittest.TestCase):
    def setUp(self):
        self.victim = subprocess.Popen(["sleep", "60"])
        self.addCleanup(self.victim.wait)
        self.addCleanup(self.victim.kill)

    def start(self, ms):
        return subprocess.Popen([sys.executable, str(TOOL), str(self.victim.pid), str(ms)], stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)

    def test_it_stops_and_goes_on(self):
        tool = self.start(400)
        self.assertTrue(until(lambda: state(self.victim.pid) == "T"), "never stopped")
        out, _ = tool.communicate(timeout=10)
        self.assertEqual(0, tool.returncode)
        self.assertGreaterEqual(int(out.split()[2]), 400)
        self.assertTrue(until(lambda: state(self.victim.pid) != "T"), "still stopped")

    def test_told_to_stop_it_lets_go(self):
        tool = self.start(20000)
        self.assertTrue(until(lambda: state(self.victim.pid) == "T"), "never stopped")
        tool.send_signal(signal.SIGTERM)
        tool.communicate(timeout=10)
        self.assertTrue(until(lambda: state(self.victim.pid) != "T"), "left stopped")

    def test_a_stall_that_would_be_a_kick_is_refused(self):
        for wrong in ("0", "20001", "-5", "1.5", "soon", ""):
            tool = self.start(wrong)
            _, err = tool.communicate(timeout=10)
            self.assertEqual(2, tool.returncode, wrong)
            self.assertIn("1 to 20000 ms", err)
            self.assertNotEqual("T", state(self.victim.pid))


if __name__ == "__main__":
    unittest.main()
