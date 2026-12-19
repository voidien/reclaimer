#!/usr/bin/env python3
"""tools/debug_lookup.py: how it reads docs/debug-commands.md into entries, its --names, --section and --line, the backlog heading only
with a backlog file, and a QUALITY table of real questions from past work, each with the tool that must come in the top 3.
Run: python3 tools/test_debug_lookup.py"""
import io
import os
import subprocess
import sys
import tempfile
import unittest
from contextlib import redirect_stdout

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
# The tests' misses go to a throwaway file, never the shared build/lookup-misses.txt (the scripts run here inherit it too).
_MISSES_DIR = tempfile.TemporaryDirectory()
os.environ['VR_LOOKUP_MISSES'] = os.path.join(_MISSES_DIR.name, 'misses.txt')
import debug_lookup as lookup  # noqa: E402

LIST = os.path.join(os.path.dirname(HERE), 'docs', 'debug-commands.md')

# Questions agents have asked, from the notes (things done by hand, throwaway checks, "had to") and the work of 2026-12-02, with the
# tool that must come in the top 3: a command as the index names it (the same, or the start of it), or the lead of a paragraph.
QUALITY = [
    ('move a ship', 'sable physics impulse'),
    ('push a ship without thrusters', 'sable physics impulse'),
    ('why is a body not held', 'debug held'),
    ('why does a parked body creep along the deck', 'debug held'),
    ('time the server tick', 'debug tickcost'),
    ('time the held tick', 'debug tickcost'),
    ('freeze time', 'vrphoto time'),
    ('look at a screen in the client', 'vrphoto screen'),
    ('see an action-bar line', 'quick.sh shot'),
    ('make a GameTest fail on purpose', 'tools/fault.py'),
    ('see which chunks are loaded', 'debug chunks'),
    ("read a chunk's sections", 'debug section'),
    ('replay a shuffled CI order', 'tools/gametest.sh --shuffle'),
    ('run a restart test pair', 'tools/restart-test.sh'),
    ('check the heavy queue', 'tools/heavy.sh'),
    ('how long did jobs wait for the heavy lock', 'tools/heavy.sh --log'),
    ('idle time waiting on background jobs in a stretch', 'tools/heavy.sh --log'),
    ('count attachment syncs', 'debug syncs'),
    ('list the buttons of an open screen', 'quick.sh gui'),
    ('time the client frame', 'vrclient framecost'),
    ('set up a mech with every module', 'body preset'),
    ('find the nearest dust cloud', 'dust locate'),
    ('find a black hole', 'debug blackhole'),
    ('sit at the helm of a ship', 'debug sit'),
    ('why is my thrust so low', 'debug flight'),
    ('remove every ship', 'sable remove'),
    ('search the minecraft source', 'tools/mcsrc.sh'),
    ('show a recipe in jei', 'vrphoto jei'),
    ('grant a milestone', 'milestone grant'),
    ('click a button in the client', 'quick.sh gclick'),
    ('read every block in a box', 'debug blocks'),
    ('is the full ci due', 'python3 tools/ci_due.py'),
    ('iterate on a gametest quickly', 'tools/gametest-warm.sh'),
    ('why did the ship not cross the portal', 'debug portal why'),
    ('does a block random tick on a ship', 'debug randomtick'),
    ('assemble blocks into a ship', 'sable assemble connected'),
    ('hold the player still', 'debug still'),
    ('fill energy', 'energy get'),
    ('spin a ship', 'debug shipspin'),
    ('build a ship scene', 'scene'),
    ('take a photo of a body with facts', 'quick.sh photo'),
    ('run a command in the test client', 'quick.sh cmd'),
    ("set a ship's speed", 'debug shipspeed'),
    ('stop a ship', 'debug shipspeed'),
    ('take a screenshot in the client', 'quick.sh shot'),
    ('time the frame without flywheel', 'flywheel backend'),
    ('why does the helm not fly the ship', 'debug helm'),
    ('what does a test leave behind after its batch', 'VR_LEFT_CHUNKS'),
    ('watch a GameTest in the live client', 'quick.sh test'),
    ('crash the client on purpose', 'quick.sh crash'),
    ('see the hit boxes and chunk borders', 'Debug layer'),
    # An independent judge's 34 fresh questions (2026-12-02), from the notes and every part of the list; its six misses and two
    # eighth places were fixed by synonyms, task index rows and keeping a command's own stop words (debug use).
    ('hot swap my java change into the running client', 'quick.sh swap'),
    ('diff two screenshots to see what changed', 'quick.sh compare'),
    ('which tutorial hints has the player already seen', 'hint list'),
    ('make the hint card come back again', 'hint reset'),
    ('delay replicator packets to reproduce a race on the screen', 'vrphoto synclag'),
    ('put an item from an uninstalled mod into a fabricator', 'fabricator unreadable'),
    ('damage every module on the body to test repair', 'wear'),
    ('start an ion storm', 'weather start'),
    ('call down a lightning bolt', 'weather lightning'),
    # The misses log's first real miss (n1207a-lookup-feedback, 2026-12-18): a flare is the solar flare's space weather.
    ('start a solar flare', 'weather start'),
    ('fill the forge energy of machines around me', 'debug charge'),
    ('make railgun cargo land instantly', 'debug railguns'),
    ('which gravity fields did the client receive', 'vrphoto fields'),
    ('teleport a ship to coordinates', 'sable teleport'),
    ('give me all milestones and full dust for a quick look', 'showcase kit'),
    ('right click a block from far away with a command', 'debug use'),
    ('debug use', 'debug use'),
    ('turn thrusters on without the X key', 'debug thrusters'),
    ('change the gui scale of the test client', 'quick.sh scale'),
    ('check that long translated strings still fit', 'quick.sh pseudo'),
    ('show debug level logging in a gametest run', '-PdebugLog'),
    ('gametest server hangs, get a thread dump', './gradlew runGameTestServer -PgametestMaxSeconds=N'),
    ('run the game without cc tweaked installed', './gradlew runGameTestServer -PwithoutCC'),
    ('runData did not rewrite en_us.json', 'python3 tools/datagen_cache.py'),
    ("regenerate a ponder scene's structure after editing its layout", 'python3 tools/ponder_structures.py'),
    ('can a survival player actually get this item', 'python3 tools/reachability.py'),
    ('make chunk loading slow to reproduce a flaky test', 'Slow chunks'),
    ('read a field of the running client jvm', 'probe.sh read'),
    ('who is calling getChunk on the server', 'debug lookups'),
    ('what g-force do the blocks of a ship feel', 'debug gforce'),
    ('spawn a wreck to look at its design', 'relic build'),
    ('put the body back to the starter drone', 'body reset'),
    ('show every kind of hud marker at once', 'vrphoto markers'),
    ('step one tick while frozen in photo mode', 'Time ('),
    ('list the crash-safe copies of a shell', 'link outboxes'),
    ('which computers are listening to this block', 'debug listeners'),
]

SAMPLE = """# Debug commands

Intro, which is no entry at all because it stands before the first section of the list.

## Find a tool by task

| Task | Tools | Where |
|---|---|---|
| Hold a body in its frame | `debug hold` | Things |
| Take a picture of it | `quick.sh snap NAME` | Scripts |

## Server commands

All start with `/void_reclaimer`.

### Things
| Command | What it does |
|---|---|
| `debug hold <targets>`, `debug hold <targets> release` | Grips the targets in a frame \\| or lets them go |
| `weather status` | What weather is coming |

A paragraph of more than sixty characters under the table is an entry of its own too.

## Scripts

### In the running game: `tools/client-test/quick.sh`
| Command | What it does |
|---|---|
| `snap NAME` | A screenshot |

- **Fast thing:** `tools/thing.sh`: a bullet entry with its bold lead as its command, long enough.
"""


def run(*args):
    return subprocess.run([sys.executable, os.path.join(HERE, 'debug_lookup.py'), *args], capture_output=True, text=True, cwd=HERE)


def wanted(entry, want):
    codes = [lookup.canonical(code) for code in entry.codes]
    if any(code == want or code.startswith(want + ' ') for code in codes):
        return True
    return entry.kind != 'row' and want in entry.shown()


class ParseTest(unittest.TestCase):
    def test_a_sample_reads_into_rows_paragraphs_and_bullets_with_their_lines_sections_and_prefixes(self):
        entries, index = lookup.parse(SAMPLE)
        self.assertEqual(5, len(entries), [entry.command for entry in entries])
        hold = entries[0]
        self.assertEqual(19, hold.line)
        self.assertEqual('Server commands > Things', hold.path)
        self.assertEqual(['/void_reclaimer debug hold <targets>', '/void_reclaimer debug hold <targets> release'], hold.codes)
        self.assertIn('| or lets them go', hold.text)
        self.assertEqual('text', entries[2].kind)
        self.assertEqual(22, entries[2].line)
        snap = entries[3]
        self.assertEqual('Scripts > In the running game: `tools/client-test/quick.sh`', snap.path)
        self.assertEqual(['quick.sh snap NAME'], snap.codes)
        self.assertEqual('Fast thing `tools/thing.sh`', entries[4].command)
        self.assertEqual(2, len(index))

    def test_the_task_index_gives_its_words_to_the_rows_its_commands_name(self):
        entries, index = lookup.parse(SAMPLE)
        self.assertEqual([], lookup.tag(entries, index))
        self.assertEqual(['Hold a body in its frame'], entries[0].tags)
        self.assertEqual(['Take a picture of it'], entries[3].tags)
        self.assertEqual([], entries[1].tags)

    def test_an_index_command_that_names_no_row_is_reported(self):
        entries, index = lookup.parse(SAMPLE.replace('`debug hold`', '`debug grip`'))
        self.assertEqual([(9, 'debug grip')], lookup.tag(entries, index))

    def test_the_real_list_reads_whole_and_every_index_command_names_a_row(self):
        with open(LIST, encoding='utf-8') as handle:
            entries, index = lookup.parse(handle.read())
        self.assertGreater(len(entries), 300)
        self.assertTrue(25 <= len(index) <= 120, len(index))  # a sanity range for the parse, not a cap on the index (41 rows on 2026-12-02, 61 on 2026-12-13)
        self.assertEqual([], lookup.tag(entries, index), 'task index commands that name no row: rename them to the rows')
        paths = {entry.path for entry in entries}
        for section in ('Server commands > Readouts', "Other mods' commands we use", 'Scripts > Tests and merging', 'How the tools work'):
            self.assertIn(section, paths)
        self.assertFalse(any(entry.path.startswith(lookup.INDEX_HEADING) for entry in entries))

    def test_a_paragraph_whose_command_runs_past_the_cut_keeps_the_command_whole(self):
        command = 'tools/client-test/mp.sh check-held [--lag MS] [--letgos N] [--speed BPS] [--spin DEG] [--how thrusters|release] [--keep]'
        entries, index = lookup.parse('# Debug commands\n\n## Scripts\n\n`%s` (2026-12-12) checks the held fixes: it starts a server.\n' % command)
        self.assertEqual([['mp.sh check-held [--lag MS] [--letgos N] [--speed BPS] [--spin DEG] [--how thrusters|release] [--keep]']],
                         [[lookup.canonical(code) for code in entry.codes] for entry in entries])

    def test_stemming_meets_the_forms_of_a_word_and_keeps_short_stems_whole(self):
        self.assertEqual(lookup.stem('move'), lookup.stem('moves'))
        self.assertEqual(lookup.stem('move'), lookup.stem('moving'))
        self.assertEqual(lookup.stem('move'), lookup.stem('moved'))
        self.assertEqual(lookup.stem('ship'), lookup.stem('ships'))
        self.assertEqual('speed', lookup.stem('speed'))
        self.assertEqual('string', lookup.stem('string'))

    def test_a_commands_own_stop_words_are_kept_and_a_questions_count_in_commands_only(self):
        entries, index = lookup.parse(SAMPLE.replace('`weather status`', '`debug use <pos>`'))
        ranked = lookup.Index(entries)
        concepts = lookup.concepts_of('debug use', {})
        self.assertEqual([('debug', [], False), ('use', [], True)], concepts)
        best = entries[ranked.rank(concepts)[0][1]]
        self.assertEqual(['/void_reclaimer debug use <pos>'], best.codes)
        self.assertEqual(0.0, ranked.term(2, 'the', weak=True), 'a paragraph is prose: its stop words are no command')

    def test_quick_is_only_a_part_of_quick_sh_and_no_word_of_a_question(self):
        self.assertEqual(['look'], [word for word, synonyms, weak in lookup.concepts_of('a quick look', {}) if not weak])
        self.assertIn('quick.sh', [word for word, synonyms, weak in lookup.concepts_of('quick.sh shot', {})])

    def test_the_synonym_file_widens_a_word(self):
        table = lookup.read_synonyms(lookup.WORDS)
        self.assertIn(lookup.stem('impulse'), table[lookup.stem('move')])
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, 'words.txt')
            with open(path, 'w', encoding='utf-8') as handle:
                handle.write('# a comment: not a line\ngrip: hold clamp\nright-click: use\n')
            self.assertEqual({'grip': ['hold', 'clamp'], 'right-click': ['use']}, lookup.read_synonyms(path),
                             'a joined key is that word only, and a synonym keeps a stop word (use, of debug use)')


class CommandLineTest(unittest.TestCase):
    def test_names_lists_every_tool_with_its_line_in_far_less_than_the_list(self):
        result = run('--names')
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn('## Server commands > Readouts', result.stdout)
        with open(LIST, encoding='utf-8') as handle:
            lines = handle.read().split('\n')
        number = next(k for k, line in enumerate(lines, 1) if line.startswith('| `debug tickcost`'))
        self.assertIn('%d debug tickcost' % number, result.stdout)
        self.assertLess(len(result.stdout), 20000)

    def test_section_lists_the_names_in_one_section(self):
        result = run('--section', 'other mods')
        self.assertIn("## Other mods' commands we use", result.stdout)
        self.assertIn('sable remove <selector>', result.stdout)
        self.assertNotIn('debug tickcost', result.stdout)

    def test_line_prints_a_row_whole_under_its_section(self):
        with open(LIST, encoding='utf-8') as handle:
            lines = handle.read().split('\n')
        number = next(k for k, line in enumerate(lines, 1) if line.startswith('| `debug held`, '))
        result = run('--line', str(number))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual('[Server commands > Ready-made setups]\n%d: %s\n' % (number, lines[number - 1]), result.stdout)

    def test_a_lookup_names_line_section_and_command_and_how_to_read_a_row_whole(self):
        result = run('why', 'is', 'a', 'body', 'not', 'held')
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn('Server commands > Ready-made setups', result.stdout)
        self.assertIn('/void_reclaimer debug held', result.stdout)
        self.assertIn('Read a row whole: python3 tools/debug_lookup.py --line N', result.stdout)
        self.assertLessEqual(result.stdout.count('\n\n'), 8 + 2)

    def test_no_good_match_says_so_and_suggests_names(self):
        result = run('frobnicate', 'wibble')
        self.assertIn('No good match', result.stdout)
        self.assertIn('--names', result.stdout)

    def test_the_backlog_heading_shows_only_with_a_backlog_file_that_matches(self):
        with tempfile.TemporaryDirectory() as folder:
            backlog = os.path.join(folder, 'backlog.md')
            missing = os.path.join(folder, 'none.md')
            result = run('--backlog', missing, 'move', 'a', 'ship')
            self.assertNotIn('not built yet', result.stdout)
            self.assertNotIn('backlog', result.stdout)
            with open(backlog, 'w', encoding='utf-8') as handle:
                handle.write('# Debug tools backlog\n\n| Id | Tool | Why |\n|---|---|---|\n'
                             '| n1202z-ship-nudge | `debug shipnudge <dx> <dy> <dz>`: move a ship by a few blocks | asked twice |\n'
                             '| n1202z-cloud-map | A map of dust clouds | for the HUD |\n')
            result = run('--backlog', backlog, 'move', 'a', 'ship')
            self.assertIn('Planned, not built yet:', result.stdout)
            self.assertIn('not built yet: n1202z-ship-nudge debug shipnudge <dx> <dy> <dz>: move a ship by a few blocks (approved, see '
                          + backlog + ')', result.stdout)
            self.assertNotIn('n1202z-cloud-map', result.stdout)
            result = run('--backlog', backlog, 'time', 'the', 'server', 'tick')
            self.assertNotIn('not built yet', result.stdout)


    def test_a_backlog_in_its_real_shape_gives_ids_titles_and_states_and_leaves_out_what_is_built(self):
        with tempfile.TemporaryDirectory() as folder:
            backlog = os.path.join(folder, 'backlog.md')
            with open(backlog, 'w', encoding='utf-8') as handle:
                handle.write('# Debug tools backlog\n\n- **Find a tool first:** no id here, so no entry.\n\n## Being built (2026-12-02)\n\n'
                             '- (n1202b-client-jfr-tool) **tools/client-test/jfr.sh SECONDS: record the running test client with JFR.** '
                             'Branch `client-jfr-tool`.\n\n## Next (the selector\'s order)\n\n'
                             '- n1201g-syncs-initial + n1201g-syncs-holder (lines 1, 2): debug syncs counts first syncs too\n\n'
                             '## Already built, or not a tool (found by the review)\n\n'
                             '- n1201d-heavy-queue-flag (line 400): built, the record of a running client with JFR\n')
            items = [(ids, title, state) for ids, title, text, state in lookup.read_backlog(backlog)]
            self.assertEqual([('n1202b-client-jfr-tool', 'tools/client-test/jfr.sh SECONDS: record the running test client with JFR',
                               'being built'),
                              ('n1201g-syncs-initial + n1201g-syncs-holder', 'debug syncs counts first syncs too', 'not built yet')], items)
            result = run('--backlog', backlog, 'record', 'the', 'client', 'with', 'JFR')
            self.assertIn('  being built: n1202b-client-jfr-tool tools/client-test/jfr.sh SECONDS', result.stdout)
            self.assertNotIn('n1201d-heavy-queue-flag', result.stdout)
            result = run('--backlog', backlog, 'record', 'a', 'sound', 'effect')
            self.assertNotIn('Planned', result.stdout, 'one word of three in common is no match')


class QualityTest(unittest.TestCase):
    def test_each_real_question_finds_its_tool_in_the_top_three(self):
        with open(LIST, encoding='utf-8') as handle:
            entries, index = lookup.parse(handle.read())
        lookup.tag(entries, index)
        synonyms = lookup.read_synonyms(lookup.WORDS)
        ranked_index = lookup.Index(entries)
        misses = []
        for question, want in QUALITY:
            ranked = ranked_index.rank(lookup.concepts_of(question, synonyms))
            top = [entries[i] for score, i in ranked[:3]]
            if not any(wanted(entry, want) for entry in top) or not ranked or ranked[0][0] < lookup.GOOD_SCORE:
                misses.append('%r wants %r, got: %s' % (question, want, ' ;; '.join(entry.shown(60) for entry in top)))
        self.assertGreaterEqual(len(QUALITY), 25)
        self.assertEqual([], misses)

    def test_the_command_line_prints_the_same_first_tool(self):
        out = io.StringIO()
        with redirect_stdout(out):
            lookup.main(['--top', '1', 'count', 'attachment', 'syncs'])
        self.assertIn('/void_reclaimer debug syncs', out.getvalue())

    def test_a_miss_is_logged_and_a_hit_is_not(self):
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, 'build', 'misses.txt')
            with redirect_stdout(io.StringIO()):
                lookup.main(['--misses-file', path, 'count', 'attachment', 'syncs'])
            self.assertFalse(os.path.exists(path))
            with redirect_stdout(io.StringIO()):
                lookup.main(['--misses-file', path, 'frobnicate', '  wibble'])
                lookup.main(['--misses-file', path, 'Frobnicate', 'wibble'])
                lookup.main(['--misses-file', path, 'zorble'])
            with open(path, encoding='utf-8') as handle:
                lines = handle.read().splitlines()
            self.assertEqual(3, len(lines))
            date, score, query = lines[0].split('\t')
            self.assertRegex(date, r'^\d{4}-\d\d-\d\d$')
            float(score)
            self.assertEqual('frobnicate wibble', query)
            out = io.StringIO()
            with redirect_stdout(out):
                lookup.main(['--misses', '--misses-file', path])
            shown = out.getvalue().splitlines()
            self.assertIn('2x', shown[1])
            self.assertIn('frobnicate wibble', shown[1])
            self.assertIn('zorble', shown[2])

    def test_misses_with_no_log_says_so(self):
        out = io.StringIO()
        with redirect_stdout(out):
            lookup.main(['--misses', '--misses-file', os.path.join(_MISSES_DIR.name, 'none', 'x.txt')])
        self.assertIn('No misses logged yet', out.getvalue())

    def test_a_worktrees_misses_go_to_the_main_checkout(self):
        with tempfile.TemporaryDirectory() as folder:
            main_root = os.path.join(folder, 'reclaimer')
            tree = os.path.join(folder, 'reclaimer-w1')
            os.makedirs(os.path.join(main_root, '.git', 'worktrees', 'reclaimer-w1'))
            os.makedirs(tree)
            with open(os.path.join(tree, '.git'), 'w', encoding='utf-8') as handle:
                handle.write('gitdir: %s\n' % os.path.join(main_root, '.git', 'worktrees', 'reclaimer-w1'))
            self.assertEqual(main_root, lookup.shared_root(tree))
            self.assertEqual(main_root, lookup.shared_root(main_root))


if __name__ == '__main__':
    unittest.main()
