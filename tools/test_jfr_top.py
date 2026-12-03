#!/usr/bin/env python3
"""tools/client-test/jfr_top.py: our hottest methods in a `jfr print` of a test client recording, with callers (n1202b-client-jfr-tool).

The sample text copies the real format of `jfr print --events jdk.ExecutionSample --stack-depth 64` (JDK 21) from a recording of the test
client; the frames are cut down by hand so the counts can be read off.

    python3 tools/test_jfr_top.py
"""
import os
import subprocess
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, 'client-test'))
import jfr_top  # noqa: E402

JFR_SH = os.path.join(HERE, 'client-test', 'jfr.sh')


def sample(thread, *frames, truncated=False):
    body = ''.join('    %s\n' % f for f in frames) + ('    ...\n' if truncated else '')
    return ('jdk.ExecutionSample {\n'
            '  startTime = 18:12:28.845 (2026-12-02)\n'
            '  sampledThread = "%s" (javaThreadId = 1)\n'
            '  state = "STATE_RUNNABLE"\n'
            '  stackTrace = [\n%s  ]\n'
            '}\n\n') % (thread, body)


SWEEP = 'com.voidreclaimer.space.hold.HeldBodyTicker.sweep(Level, AABB) line: 140'
SWEEP_OTHER_LINE = 'com.voidreclaimer.space.hold.HeldBodyTicker.sweep(Level, AABB) line: 152'
TICK = 'com.voidreclaimer.space.hold.HeldBodyTicker.tick(Player) line: 88'
TICK_LATE = 'com.voidreclaimer.space.hold.HeldBodyTicker.tick(Player) line: 95'
HUD = 'com.voidreclaimer.client.hud.DustHud.render(GuiGraphics, DeltaTracker) line: 61'
MIXIN = 'net.minecraft.client.Minecraft.handler$zbc000$void_reclaimer$onTick(CallbackInfo) line: 40'
GET_CHUNK = 'net.minecraft.world.level.Level.getChunk(int, int) line: 211'
VANILLA_TICK = 'net.minecraft.client.Minecraft.tick() line: 1830'
GUI = 'net.minecraft.client.gui.Gui.render(GuiGraphics, DeltaTracker) line: 190'
RENDER = 'net.minecraft.client.renderer.GameRenderer.render(DeltaTracker, boolean) line: 1001'

TEXT = (
    # Three samples in vanilla code called from sweep: self time for sweep (our topmost frame), total for sweep and tick.
    sample('Render thread', GET_CHUNK, SWEEP, TICK, MIXIN, VANILLA_TICK)
    + sample('Render thread', GET_CHUNK, SWEEP, TICK, MIXIN, VANILLA_TICK)
    + sample('Render thread', SWEEP_OTHER_LINE, TICK_LATE, MIXIN, VANILLA_TICK)
    # tick itself on top once: self for tick.
    + sample('Render thread', TICK, MIXIN, VANILLA_TICK)
    # The HUD, from vanilla's Gui twice, from the renderer once, with a recursive frame counted once for total.
    + sample('Render thread', HUD, GUI, RENDER)
    + sample('Render thread', HUD, GUI, RENDER, truncated=True)
    + sample('Render thread', HUD, HUD, RENDER)
    # No frame of ours, on two threads.
    + sample('Render thread', GET_CHUNK, VANILLA_TICK)
    + sample('Server thread', 'net.minecraft.server.MinecraftServer.tickServer(BooleanSupplier) line: 900')
    + sample('Server thread', 'java.lang.Object.wait(long) line: -1', 'java.lang.Thread.run() line: 1583')
)


class ParseTest(unittest.TestCase):
    def test_every_sample_and_frame(self):
        samples = jfr_top.parse(TEXT)
        self.assertEqual(10, len(samples))
        self.assertEqual(('Render thread', [GET_CHUNK, SWEEP, TICK, MIXIN, VANILLA_TICK]), samples[0])
        self.assertEqual([HUD, GUI, RENDER], samples[5][1], 'a truncated stack\'s "..." is not a frame')
        self.assertEqual('Server thread', samples[9][0])

    def test_ours(self):
        self.assertTrue(jfr_top.is_ours(SWEEP))
        self.assertTrue(jfr_top.is_ours(MIXIN), 'a mixin handler of ours inside a vanilla class')
        self.assertFalse(jfr_top.is_ours(GET_CHUNK))
        self.assertEqual('com.voidreclaimer.space.hold.HeldBodyTicker.sweep(Level, AABB)', jfr_top.method_of(SWEEP))
        self.assertEqual('java.lang.Object.wait(long)', jfr_top.method_of('java.lang.Object.wait(long) line: -1'))


class RankTest(unittest.TestCase):
    def setUp(self):
        self.total, self.none_ours, rows = jfr_top.rank(jfr_top.parse(TEXT))
        self.rows = {m: (own, whole, callers) for m, own, whole, callers in rows}
        self.order = [r[0] for r in rows]

    def test_self_and_total(self):
        sweep = jfr_top.method_of(SWEEP)
        tick = jfr_top.method_of(TICK)
        hud = jfr_top.method_of(HUD)
        mixin = jfr_top.method_of(MIXIN)
        self.assertEqual((3, 3), self.rows[sweep][:2], 'vanilla code above our topmost frame is its self time')
        self.assertEqual((1, 4), self.rows[tick][:2])
        self.assertEqual((3, 3), self.rows[hud][:2], 'a recursive frame counts once a sample')
        self.assertEqual((0, 4), self.rows[mixin][:2], 'a method only ever below another of ours has total time and no self time')

    def test_order_by_self_then_total(self):
        sweep, tick, hud, mixin = (jfr_top.method_of(f) for f in (SWEEP, TICK, HUD, MIXIN))
        self.assertEqual([hud, sweep, tick, mixin], self.order, 'self first, then total, then the name')

    def test_callers_ranked_with_lines(self):
        sweep_callers = self.rows[jfr_top.method_of(SWEEP)][2]
        self.assertEqual([(TICK, 2), (TICK_LATE, 1)], sweep_callers, 'callers keep their line numbers')
        hud_callers = self.rows[jfr_top.method_of(HUD)][2]
        self.assertEqual([(GUI, 2), (RENDER, 1)], hud_callers, 'the caller of the topmost appearance, vanilla or not, past a call to itself')
        mixin_callers = self.rows[jfr_top.method_of(MIXIN)][2]
        self.assertEqual([(VANILLA_TICK, 4)], mixin_callers)

    def test_three_callers_at_most(self):
        text = ''.join(sample('Render thread', HUD, 'a.B.c%d() line: 1' % i) for i in range(5))
        rows = jfr_top.rank(jfr_top.parse(text))[2]
        self.assertEqual(3, len(rows[0][3]))

    def test_no_frame_of_ours(self):
        self.assertEqual(10, self.total)
        self.assertEqual(3, self.none_ours)

    def test_top_cuts_the_list(self):
        self.assertEqual(2, len(jfr_top.rank(jfr_top.parse(TEXT), top=2)[2]))

    def test_thread_filter(self):
        total, none_ours, rows = jfr_top.rank(jfr_top.parse(TEXT), thread='Server thread')
        self.assertEqual((2, 2, []), (total, none_ours, rows))


class ReportTest(unittest.TestCase):
    def test_lines(self):
        lines = jfr_top.report(TEXT).splitlines()
        self.assertEqual('samples 10 (ours on the stack 7, 70.0%)', lines[0])
        self.assertEqual('  self%  total%  method', lines[1])
        self.assertEqual('  30.0%   30.0%  com.voidreclaimer.client.hud.DustHud.render(GuiGraphics, DeltaTracker)', lines[2])
        self.assertEqual('                     67%  ' + GUI, lines[3])
        self.assertEqual('no frame of ours: 3 of 10 samples (30.0%)', lines[-1])

    def test_empty(self):
        self.assertEqual('no execution samples in the recording', jfr_top.report(''))
        self.assertEqual('no execution samples on thread "Nobody" in the recording', jfr_top.report(TEXT, thread='Nobody'))

    def test_command_line(self):
        run = subprocess.run([sys.executable, os.path.join(HERE, 'client-test', 'jfr_top.py'), '1', '--thread', 'Render thread'],
                             input=TEXT, capture_output=True, text=True, timeout=30)
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertIn('samples 8 on thread "Render thread" (ours on the stack 7', run.stdout)
        methods = [line for line in run.stdout.splitlines() if line.startswith('  ') and not line.startswith('      ') and '%  com.' in line]
        self.assertEqual(1, len(methods), 'TOP 1 prints one method')
        bad = subprocess.run([sys.executable, os.path.join(HERE, 'client-test', 'jfr_top.py'), 'many'], input='', capture_output=True,
                             text=True, timeout=30)
        self.assertEqual(2, bad.returncode)


class ScriptTest(unittest.TestCase):
    def test_refuses_bad_arguments(self):
        for args in ([], ['0'], ['601'], ['ten'], ['10', 'x']):
            run = subprocess.run(['bash', JFR_SH] + args, capture_output=True, text=True, timeout=30)
            self.assertEqual(2, run.returncode, args)
            self.assertIn('usage:', run.stderr)


if __name__ == '__main__':
    unittest.main()
