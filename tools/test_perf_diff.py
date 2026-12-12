#!/usr/bin/env python3
"""The perf sweep (tools/client-test/perf-sweep.sh) and its comparison (tools/client-test/perf_diff.py), ideas n1201e-perf-sweep-tool and
n1201d-framecost-baseline.

perf_diff.py reads two sweeps' framecost tables, made up here in the shape FrameCostClient writes (its file head, then FrameCost.Tally's heading
and rows), and names the paths that grew. The sweep itself runs in a copy of the repository's few files it needs, with a stand-in quick.sh that
writes a framecost file for each `/vrclient framecost` the way the game would, so no game is needed.

    python3 tools/test_perf_diff.py
"""
import os
import shutil
import subprocess
import sys
import tempfile
import unittest

TOOLS = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(TOOLS)
sys.path.insert(0, os.path.join(TOOLS, 'client-test'))
import perf_diff  # noqa: E402

HEAD = """Void Reclaimer frame cost, 2026-12-02T17:14:10, Minecraft 1.21.1
In void_reclaimer:deep_space at 22561 201 20011, 2 entities in the client's world
Window 1280 x 720, render distance 12, frame limit 120, vsync true, graphics fancy
Performance mods loaded: modernfix, ferritecore, immediatelyfast
Flywheel backend: flywheel:off, at the run's start and end
"""


def table(frame_ms, ours, rows, draw_ms=4.97):
    """A framecost file: rows are (path, mean µs, worst µs, calls a frame)."""
    lines = [HEAD + 'Frame cost over 120 frames (118.7 a second): the whole frame %.2f ms mean, %.2f ms worst; the game\'s drawing of it '
             '%.2f ms mean, %.2f ms worst; ours %.1f µs mean (8.35%% of the frame), 1033.9 µs worst, in %d paths' % (
                 frame_ms, frame_ms * 1.3, draw_ms, draw_ms * 1.2, ours, len(rows))]
    for name, mean, worst, calls in rows:
        lines.append('  %s: %.1f µs mean, %.1f µs worst, %.2f calls a frame, %.2f%% of the frame' % (name, mean, worst, calls, mean / frame_ms / 10))
    lines.append('Not run in these frames (2): render/Unused, layer void_reclaimer:idle')
    return '\n'.join(lines) + '\n'


THEN = table(8.43, 703.5, [
    ('render/DeepSpaceEffects sky', 261.2, 341.5, 1.0),
    ('layer void_reclaimer:right_of_hotbar', 81.8, 265.5, 1.0),
    ('render/HelmRenderer', 62.8, 78.6, 1.0),
    ('render/Shrinks', 300.0, 400.0, 2.0),
    ('render/Gone', 120.0, 130.0, 1.0),
    ('render/SmallGrowth', 10.0, 12.0, 1.0),
])
NOW = table(10.05, 1114.9, draw_ms=6.12, rows=[
    ('render/DeepSpaceEffects sky', 324.9, 400.0, 1.0),            # +24%, +63.7 µs: grew
    ('layer void_reclaimer:right_of_hotbar', 120.0, 300.0, 1.0),   # +47%, +38.2 µs: under 50 µs, not grown
    ('render/HelmRenderer', 134.6, 150.0, 2.0),                    # +114%, +71.8 µs: grew, the largest
    ('render/Shrinks', 100.0, 120.0, 2.0),                         # shrank
    ('render/SmallGrowth', 55.0, 60.0, 1.0),                       # +450% but +45 µs: not grown
    ('render/Brand new', 90.0, 95.0, 3.0),                         # new, 90 µs: listed as new
    ('render/Tiny new', 20.0, 25.0, 1.0),                          # new, under 50 µs: not listed
])


def write_run(folder, tables, order=None):
    os.makedirs(folder, exist_ok=True)
    for scene, text in tables.items():
        with open(os.path.join(folder, scene + '.txt'), 'w', encoding='utf-8') as out:
            out.write(text)
    if order:
        with open(os.path.join(folder, 'scenes.txt'), 'w') as out:
            out.write('\n'.join(order) + '\n')


class PerfDiff(unittest.TestCase):
    def test_parse_reads_the_heading_and_every_row(self):
        parsed = perf_diff.parse(THEN)
        self.assertEqual(parsed.frames, 120)
        self.assertAlmostEqual(parsed.frame_mean, 8.43)
        self.assertAlmostEqual(parsed.draw_mean, 4.97)
        self.assertAlmostEqual(perf_diff.parse(NOW).draw_mean, 6.12)
        self.assertAlmostEqual(parsed.ours, 703.5)
        self.assertEqual(len(parsed.paths), 6)
        # A path name with a colon in it is read whole.
        self.assertEqual(parsed.paths['layer void_reclaimer:right_of_hotbar'], (81.8, 265.5, 1.0))
        self.assertIsNone(perf_diff.parse('not a framecost file\n'))

    def test_percent_reads_plain(self):
        self.assertEqual(perf_diff.percent(8.45, 8.42), '+0%')
        self.assertEqual(perf_diff.percent(62.8, 134.6), '+114%')
        self.assertEqual(perf_diff.percent(11.09, 8.45), '-24%')
        self.assertEqual(perf_diff.percent(0.0, 5.0), 'new')

    def test_grew_lists_only_paths_over_both_bars_largest_first(self):
        rows = perf_diff.grew(perf_diff.parse(THEN), perf_diff.parse(NOW))
        self.assertEqual([row[0] for row in rows], ['render/Brand new', 'render/HelmRenderer', 'render/DeepSpaceEffects sky'])
        self.assertEqual(rows[0][1], None)

    def test_the_bars_can_be_moved(self):
        rows = perf_diff.grew(perf_diff.parse(THEN), perf_diff.parse(NOW), min_percent=20, min_micros=30)
        self.assertIn('layer void_reclaimer:right_of_hotbar', [row[0] for row in rows])
        rows = perf_diff.grew(perf_diff.parse(THEN), perf_diff.parse(NOW), min_percent=100, min_micros=50)
        self.assertEqual([row[0] for row in rows], ['render/Brand new', 'render/HelmRenderer'])

    def test_report_per_scene(self):
        with tempfile.TemporaryDirectory() as folder:
            write_run(os.path.join(folder, 'a'), {'arena': THEN, 'perf_holo': THEN, 'launch': THEN}, ['arena', 'perf_holo', 'launch'])
            write_run(os.path.join(folder, 'b'), {'arena': NOW, 'perf_holo': THEN, 'perf_all': NOW}, ['arena', 'perf_holo', 'perf_all'])
            lines = perf_diff.report(perf_diff.read_run(os.path.join(folder, 'a')), perf_diff.read_run(os.path.join(folder, 'b')))
        text = '\n'.join(lines)
        self.assertEqual(lines[0], 'arena: drawing 4.97 ms then, 6.12 ms now (+23%); whole frame 8.43 ms then, 10.05 ms now (+19%, frame limit in it); '
                                   'ours 703.5 µs then, 1114.9 µs now (+58%)')
        self.assertEqual(lines[1], '  new  render/Brand new: 90.0 µs mean (3.00 calls a frame)')
        self.assertEqual(lines[2], '  grew render/HelmRenderer: 62.8 -> 134.6 µs mean (+114%), 1.00 -> 2.00 calls a frame')
        self.assertTrue(lines[3].startswith('  grew render/DeepSpaceEffects sky: 261.2 -> 324.9'), lines[3])
        self.assertEqual(lines[4], '  not run now (1): render/Gone')
        self.assertNotIn('Shrinks', text)
        self.assertNotIn('SmallGrowth', text)
        self.assertNotIn('Tiny new', text)
        self.assertIn('perf_holo: drawing 4.97 ms then, 4.97 ms now (+0%); whole frame 8.43 ms then, 8.43 ms now (+0%, frame limit in it)', text)
        self.assertIn('  no path grew by more than 20% and 50 µs', text)
        self.assertIn('perf_all: drawing 6.12 ms mean, whole frame 10.05 ms mean (frame limit in it), ours 1114.9 µs mean, 7 paths; '
                      'no earlier run of this scene', text)
        self.assertEqual(lines[-1], 'launch: not measured this run')

    def test_no_earlier_run(self):
        with tempfile.TemporaryDirectory() as folder:
            write_run(os.path.join(folder, 'b'), {'arena': NOW})
            result = subprocess.run([sys.executable, '-I', os.path.join(TOOLS, 'client-test', 'perf_diff.py'), os.path.join(folder, 'missing'),
                                     os.path.join(folder, 'b')], capture_output=True, text=True, timeout=60)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout.splitlines(), ['no earlier run: this run alone',
                                                      'arena: drawing 6.12 ms mean, whole frame 10.05 ms mean (frame limit in it), ours 1114.9 µs mean, 7 paths'])

    def test_runs_drawn_by_different_renderers_say_so(self):
        card = 'NVIDIA GeForce RTX 3080/PCIe/SSE2'
        cpu = 'llvmpipe (LLVM 23.1.5, 256 bits)'
        self.assertEqual(perf_diff.renderer_lines(card, card), [])
        self.assertEqual(perf_diff.renderer_lines(None, card), [])
        self.assertEqual(perf_diff.renderer_lines(cpu, card),
                         ['renderers differ: %s then, %s now: the drawing and the paths that wait on it do not compare' % (cpu, card)])
        lines = perf_diff.renderer_lines(card, cpu)
        self.assertEqual(len(lines), 2)
        self.assertIn('drawn on the CPU (%s): start the client with VR_GPU=1' % cpu, lines[1])
        with tempfile.TemporaryDirectory() as folder:
            write_run(os.path.join(folder, 'a'), {'arena': THEN})
            write_run(os.path.join(folder, 'b'), {'arena': NOW})
            self.assertIsNone(perf_diff.renderer(os.path.join(folder, 'a')))
            for name, renderer in (('a', card), ('b', cpu)):
                with open(os.path.join(folder, name, 'renderer.txt'), 'w') as out:
                    out.write(renderer + '\n')
            result = subprocess.run([sys.executable, '-I', os.path.join(TOOLS, 'client-test', 'perf_diff.py'), os.path.join(folder, 'a'),
                                     os.path.join(folder, 'b')], capture_output=True, text=True, timeout=60)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertTrue(result.stdout.startswith('renderers differ: %s then, %s now' % (card, cpu)), result.stdout)

    def test_a_dearer_scene_under_the_frame_limit_shows_in_the_drawing(self):
        # Both frames sit at the limit's 8.4 ms (the test client's 120 a second); only the game's drawing says the scene got dearer.
        then = perf_diff.parse(table(8.40, 300.0, [('render/A', 100.0, 120.0, 1.0)], draw_ms=3.10))
        now = perf_diff.parse(table(8.40, 300.0, [('render/A', 100.0, 120.0, 1.0)], draw_ms=5.60))
        lines = perf_diff.report({'perf_solar': then}, {'perf_solar': now})
        self.assertEqual(lines[0], 'perf_solar: drawing 3.10 ms then, 5.60 ms now (+81%); whole frame 8.40 ms then, 8.40 ms now (+0%, frame limit in it); '
                                   'ours 300.0 µs then, 300.0 µs now (+0%)')


# A stand-in for quick.sh: logs each call, makes a shot's file, and for `/vrclient framecost` writes the table the scene's stand-in file holds,
# named by a rising stamp the way FrameCostClient names it by time (framecost-yyyy-MM-dd_HH.mm.ss.txt).
FAKE_QUICK = r'''#!/usr/bin/env bash
echo "$*" >> calls.log
case "$1" in
    cmd)
        case "$2" in
            "/void_reclaimer scene "*) echo "${2#/void_reclaimer scene }" > .scene ;;
            "/vrclient framecost "*)
                scene=$(cat .scene)
                n=$(( $(cat .stamp 2>/dev/null || echo 0) + 1 )); echo "$n" > .stamp
                [ -f "fake/$scene.txt" ] && cp "fake/$scene.txt" "$(printf 'run/logs/framecost-2026-12-02_10.%02d.%02d.txt' $((n / 60)) $((n % 60)))"
                ;;
        esac
        ;;
    shot) mkdir -p build/client-shots; echo png > "build/client-shots/$2.png" ;;
esac
exit 0
'''


class PerfSweep(unittest.TestCase):
    def setUp(self):
        self.folder = tempfile.mkdtemp()
        os.makedirs(os.path.join(self.folder, 'tools', 'client-test'))
        for name in ('perf-sweep.sh', 'perf_diff.py'):
            shutil.copy(os.path.join(TOOLS, 'client-test', name), os.path.join(self.folder, 'tools', 'client-test', name))
        with open(os.path.join(self.folder, 'tools', 'client-test', 'quick.sh'), 'w') as out:
            out.write(FAKE_QUICK)
        os.chmod(os.path.join(self.folder, 'tools', 'client-test', 'quick.sh'), 0o755)
        enum = os.path.join(self.folder, 'src', 'main', 'java', 'com', 'voidreclaimer', 'debug')
        os.makedirs(enum)
        shutil.copy(os.path.join(REPO, 'src', 'main', 'java', 'com', 'voidreclaimer', 'debug', 'TestScenes.java'), enum)
        os.makedirs(os.path.join(self.folder, 'fake'))

    def tearDown(self):
        shutil.rmtree(self.folder)

    def sweep(self, *args, game=True):
        env = {k: v for k, v in os.environ.items() if k != 'VR_SWEEP_ASSUME_GAME'}
        env.update(PERF_SETTLE='0', PERF_WAIT='3')
        if game:
            env['VR_SWEEP_ASSUME_GAME'] = '1'
        return subprocess.run(['bash', os.path.join(self.folder, 'tools', 'client-test', 'perf-sweep.sh'), *args], env=env, capture_output=True,
                              text=True, timeout=120)

    def fake(self, scene, text):
        with open(os.path.join(self.folder, 'fake', scene + '.txt'), 'w', encoding='utf-8') as out:
            out.write(text)

    def kept(self, link):
        return os.readlink(os.path.join(self.folder, 'build', 'perf-sweep', link))

    def test_the_scenes_follow_the_enum(self):
        with open(os.path.join(REPO, 'src', 'main', 'java', 'com', 'voidreclaimer', 'debug', 'TestScenes.java')) as source:
            text = source.read()
        body = text[text.index('public enum Scene {'):]
        body = body[:body.index(';')]
        perf = [word.strip().lower() for word in body.replace('{', ',').split(',') if word.strip().startswith('PERF_')]
        self.assertGreaterEqual(len(perf), 7)
        result = self.sweep('--list')
        self.assertEqual(result.stdout.split(), ['arena', 'launch'] + perf)

    def test_no_game_is_refused(self):
        result = self.sweep('--scenes', 'arena', game=False)
        self.assertEqual(result.returncode, 1)
        self.assertIn('no game running: use quick.sh start', result.stderr)
        self.assertFalse(os.path.exists(os.path.join(self.folder, 'calls.log')))

    def test_an_unknown_scene_is_refused(self):
        result = self.sweep('--scenes', 'arena,perf_nothing')
        self.assertEqual(result.returncode, 2)
        self.assertIn('no scene perf_nothing', result.stderr)

    def test_two_runs_are_kept_and_compared(self):
        self.fake('arena', THEN)
        self.fake('perf_holo', THEN)
        # A table left from before the sweep, its name sorting after every new one: only a table written after the sweep asked is taken.
        logs = os.path.join(self.folder, 'run', 'logs')
        os.makedirs(logs)
        stale = os.path.join(logs, 'framecost-9999-99-99_99.99.99.txt')
        with open(stale, 'w', encoding='utf-8') as out:
            out.write(table(20.0, 5000.0, [('render/Stale', 4000.0, 4100.0, 1.0)]))
        os.utime(stale, (1_000_000_000, 1_000_000_000))
        first = self.sweep('--scenes', 'arena,perf_holo')
        self.assertEqual(first.returncode, 0, first.stderr)
        self.assertIn('no earlier run: this run alone', first.stdout)
        self.assertIn('arena: 120 frames (118.7 a second), drawing 4.97 ms mean, 5.96 ms worst, whole frame 8.43 ms mean, 10.96 ms worst '
                      '(frame limit in it), ours 703.5 µs mean', first.stdout)
        run_one = self.kept('last')
        self.assertFalse(os.path.lexists(os.path.join(self.folder, 'build', 'perf-sweep', 'prev')))
        folder = os.path.join(self.folder, 'build', 'perf-sweep', run_one)
        self.assertEqual(sorted(os.listdir(folder)), ['arena.png', 'arena.txt', 'perf_holo.png', 'perf_holo.txt', 'scenes.txt'])
        for scene in ('arena', 'perf_holo'):
            with open(os.path.join(folder, scene + '.txt'), encoding='utf-8') as kept:
                self.assertEqual(kept.read(), THEN, scene)
        with open(os.path.join(self.folder, 'calls.log')) as log:
            calls = log.read().splitlines()
        self.assertEqual(calls, ['cmd /void_reclaimer scene arena', 'key F5', 'shot perf-arena', 'cmd /vrclient framecost 120', 'key F5', 'key F5',
                                 'cmd /void_reclaimer scene perf_holo', 'shot perf-perf_holo', 'cmd /vrclient framecost 120'])

        subprocess.run(['sleep', '1.1'])  # a run's folder is named to the second
        self.fake('arena', NOW)
        second = self.sweep('--scenes', 'arena,perf_holo')
        self.assertEqual(second.returncode, 0, second.stderr)
        self.assertEqual(self.kept('prev'), run_one)
        self.assertNotEqual(self.kept('last'), run_one)
        self.assertIn('  grew render/HelmRenderer: 62.8 -> 134.6 µs mean (+114%)', second.stdout)
        self.assertIn('perf_holo: drawing 4.97 ms then, 4.97 ms now (+0%)', second.stdout)
        with open(os.path.join(self.folder, 'build', 'perf-sweep', self.kept('last'), 'arena.txt'), encoding='utf-8') as kept:
            self.assertEqual(kept.read(), NOW)

        again = self.sweep('--diff-only')
        self.assertEqual(again.returncode, 0, again.stderr)
        self.assertEqual(again.stdout, second.stdout[second.stdout.index('arena: drawing'):])

    def test_the_renderer_is_kept_and_a_cpu_one_warned_of(self):
        self.fake('arena', THEN)
        logs = os.path.join(self.folder, 'run', 'logs')
        os.makedirs(logs)
        with open(os.path.join(logs, 'latest.log'), 'w') as out:
            out.write('[Render thread/INFO] [com.mojang.blaze3d.platform.Window/]: OpenGL Renderer: llvmpipe (LLVM 23.1.5, 256 bits)\n')
        result = self.sweep('--scenes', 'arena')
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn('renderer: llvmpipe (LLVM 23.1.5, 256 bits), drawing on the CPU', result.stderr)
        with open(os.path.join(self.folder, 'build', 'perf-sweep', self.kept('last'), 'renderer.txt')) as kept:
            self.assertEqual(kept.read(), 'llvmpipe (LLVM 23.1.5, 256 bits)\n')
        subprocess.run(['sleep', '1.1'])  # a run's folder is named to the second
        with open(os.path.join(logs, 'latest.log'), 'w') as out:
            out.write('[Render thread/INFO] [com.mojang.blaze3d.platform.Window/]: OpenGL Renderer: NVIDIA GeForce RTX 3080/PCIe/SSE2\n')
        second = self.sweep('--scenes', 'arena')
        self.assertEqual(second.returncode, 0, second.stderr)
        self.assertNotIn('drawing on the CPU', second.stderr)
        self.assertIn('renderers differ: llvmpipe (LLVM 23.1.5, 256 bits) then, NVIDIA GeForce RTX 3080/PCIe/SSE2 now', second.stdout)

    def test_a_scene_with_no_table_is_reported_and_a_run_with_none_keeps_nothing(self):
        result = self.sweep('--scenes', 'launch')
        self.assertEqual(result.returncode, 1)
        self.assertIn('launch: no framecost file in run/logs after 3s', result.stderr)
        self.assertIn('nothing measured', result.stderr)
        self.assertFalse(os.path.lexists(os.path.join(self.folder, 'build', 'perf-sweep', 'last')))


if __name__ == '__main__':
    unittest.main()
