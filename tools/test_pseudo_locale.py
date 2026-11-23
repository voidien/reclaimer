#!/usr/bin/env python3
"""The pseudo-language for the test client (t1120e-pseudo-locale): tools/client-test/pseudo_locale.py and `quick.sh pseudo`.

    python3 tools/test_pseudo_locale.py
"""
import importlib.util
import json
import math
import os
import re
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
spec = importlib.util.spec_from_file_location('pseudo_locale', os.path.join(HERE, 'client-test', 'pseudo_locale.py'))
assert spec is not None and spec.loader is not None
pseudo = importlib.util.module_from_spec(spec)
spec.loader.exec_module(pseudo)

LANG = os.path.join(ROOT, 'src', 'generated', 'resources', 'assets', 'void_reclaimer', 'lang', 'en_us.json')
SAMPLES = ['Fuel: %s', '%s of %s', '%1$s / %2$s (%3$s)', '100%% sure, %s', '%-5.2f units', '%s', 'Idle: %s%%', 'No power', ' ', '.', '', 'Line one\nLine two %s']
OPTIONS = 'version:3955\nmouseSensitivity:0.5\nresourcePacks:[]\nincompatibleResourcePacks:[]\nlang:en_us\nguiScale:3\n'


def marks(text):
    return pseudo.FORMAT.findall(text)


def runs(text):
    """The text between the format marks, each run."""
    return pseudo.FORMAT.split(text)


class Lengthen(unittest.TestCase):
    def test_the_format_marks_stay_as_they_were_and_in_order(self):
        for text in SAMPLES:
            self.assertEqual(marks(text), marks(pseudo.lengthen(text)), text)

    def test_every_run_of_words_between_the_marks_grows_by_at_least_forty_percent(self):
        for text in SAMPLES:
            before, after = runs(text), runs(pseudo.lengthen(text))
            self.assertEqual(len(before), len(after), text)
            for old, new in zip(before, after):
                self.assertGreaterEqual(len(new), math.ceil(len(old) * 1.4), '%r became %r' % (old, new))

    def test_the_words_stay_readable(self):
        # The original is still there letter by letter, in order: letters were added, none taken away or changed.
        for text in SAMPLES:
            new = pseudo.lengthen(text)
            at = 0
            for c in text:
                at = new.find(c, at)
                self.assertGreaterEqual(at, 0, '%r lost %r in %r' % (text, c, new))
                at += 1

    def test_a_line_with_no_text_between_its_marks_is_still_a_valid_format(self):
        self.assertEqual('%s%s', pseudo.lengthen('%s%s'))

    def test_a_numbered_mark_is_a_mark_and_no_letter_is_added_to_it(self):
        # %1$s names which argument it takes. The other tests find the marks with the tool's own pattern, so a pattern that missed the `1$`
        # would agree with itself: this one says what the line must be, run by run.
        self.assertEqual('%2$s' + pseudo.stretch(' of ') + '%1$s', pseudo.lengthen('%2$s of %1$s'))
        self.assertEqual('%1$s' + pseudo.stretch(' / ') + '%2$s', pseudo.lengthen('%1$s / %2$s'))

    def test_a_run_with_no_letter_doubles_its_own_marks_and_adds_none(self):
        self.assertEqual('...', pseudo.lengthen('..'))
        # The Replicator's queue counter read "Queue 0/~5" in a client (the Omen, 2026-11-22): a `~` between two numbers said "about".
        self.assertEqual(pseudo.stretch('Queue ') + '%s//%s', pseudo.lengthen('Queue %s/%s'))
        self.assertNotIn('~', pseudo.lengthen('Queue %s/%s'))
        self.assertNotIn('~', pseudo.lengthen('%s: %s'))

    def test_a_run_of_digits_is_never_doubled_into_another_number(self):
        self.assertEqual('%s16~%s', pseudo.lengthen('%s16%s'))
        # A `%` that is no mark is not doubled either: two of them would be one.
        self.assertEqual('50%~~', pseudo.lengthen('50%'))

    def test_the_extra_letters_are_spread_over_the_word(self):
        # Two letters to be 40% longer need one more; ten letters need four, spread over the word and not all on one letter.
        self.assertEqual(3, len(pseudo.lengthen('Go')))
        word = pseudo.lengthen('abcdefghij')
        self.assertEqual(14, len(word))
        self.assertLessEqual(max(len(m.group(0)) for m in re.finditer(r'(.)\1*', word)), 2, word)

    def test_every_line_of_the_real_english_file_keeps_its_marks_and_grows(self):
        with open(LANG, encoding='utf-8') as source:
            lines = json.load(source)
        self.assertGreater(len(lines), 1000, 'the scan found few lines, so it has stopped working')
        wrong = []
        for key, text in lines.items():
            new = pseudo.lengthen(text)
            if marks(text) != marks(new):
                wrong.append(key + ': its format marks changed')
            elif text.strip(' ') and sum(map(len, runs(new))) < sum(math.ceil(len(r) * 1.4) for r in runs(text)):
                wrong.append(key + ': it is not 40% longer')
            elif new.count('~') > text.count('~') and not any(r and all(c.isdigit() or c == '%' for c in r) for r in runs(text)):
                wrong.append(key + ': it gained a "~" and has no run of digits to blame')
        self.assertEqual([], wrong[:10], '%d lines' % len(wrong))


class Options(unittest.TestCase):
    def test_on_sets_the_language_and_the_pack_and_changes_nothing_else(self):
        on = pseudo.switch(OPTIONS, True)
        self.assertEqual(OPTIONS.replace('resourcePacks:[]', 'resourcePacks:["file/vr_pseudo_locale"]').replace('lang:en_us', 'lang:vr_long'), on)
        self.assertTrue(pseudo.is_on(on))

    def test_off_puts_it_back_exactly(self):
        self.assertEqual(OPTIONS, pseudo.switch(pseudo.switch(OPTIONS, True), False))
        self.assertFalse(pseudo.is_on(OPTIONS))

    def test_on_twice_adds_the_pack_once(self):
        twice = pseudo.switch(pseudo.switch(OPTIONS, True), True)
        self.assertEqual(1, twice.count('file/vr_pseudo_locale'))

    def test_the_packs_already_chosen_stay(self):
        text = OPTIONS.replace('resourcePacks:[]', 'resourcePacks:["vanilla","mod_resources"]')
        on = pseudo.switch(text, True)
        self.assertIn('resourcePacks:["vanilla","mod_resources","file/vr_pseudo_locale"]', on)
        self.assertEqual(text, pseudo.switch(on, False))

    def test_an_options_file_with_no_language_or_pack_line_gets_both(self):
        on = pseudo.switch('guiScale:3\n', True)
        self.assertIn('lang:vr_long', on)
        self.assertIn('resourcePacks:["file/vr_pseudo_locale"]', on)
        self.assertEqual('guiScale:3\n', pseudo.switch('guiScale:3\n', False).replace('lang:en_us\n', ''))

    def test_off_leaves_another_language_alone(self):
        text = OPTIONS.replace('lang:en_us', 'lang:de_de')
        self.assertEqual(text, pseudo.switch(text, False))


class Pack(unittest.TestCase):
    def make_root(self, folder, lines=None):
        lang = os.path.join(folder, 'src', 'generated', 'resources', 'assets', 'void_reclaimer', 'lang')
        os.makedirs(lang)
        with open(os.path.join(lang, 'en_us.json'), 'w', encoding='utf-8') as out:
            json.dump(lines or {'a.b': 'Fuel: %s', 'c.d': 'Hello there'}, out)
        os.makedirs(os.path.join(folder, 'run'))
        with open(os.path.join(folder, 'run', 'options.txt'), 'w') as out:
            out.write(OPTIONS)

    def test_on_builds_a_pack_that_defines_the_language_and_off_restores_the_options(self):
        with tempfile.TemporaryDirectory() as folder:
            self.make_root(folder)
            self.assertEqual(0, pseudo.main(['on', '--root', folder]))
            pack = os.path.join(folder, 'run', 'resourcepacks', 'vr_pseudo_locale')
            with open(os.path.join(pack, 'pack.mcmeta')) as meta:
                language = json.load(meta)['language']
            self.assertEqual(['vr_long'], list(language), 'the pack defines no language, so the game would not list it')
            with open(os.path.join(pack, 'assets', 'void_reclaimer', 'lang', 'vr_long.json'), encoding='utf-8') as out:
                made = json.load(out)
            self.assertEqual({'a.b', 'c.d'}, set(made))
            self.assertTrue(made['a.b'].endswith('%s') and len(made['c.d']) >= 15, made)
            with open(os.path.join(folder, 'run', 'options.txt')) as options:
                self.assertTrue(pseudo.is_on(options.read()))
            self.assertEqual(0, pseudo.main(['off', '--root', folder]))
            with open(os.path.join(folder, 'run', 'options.txt')) as options:
                self.assertEqual(OPTIONS, options.read())

    def test_a_checkout_that_never_ran_the_client_is_told_so(self):
        with tempfile.TemporaryDirectory() as folder:
            self.make_root(folder)
            os.remove(os.path.join(folder, 'run', 'options.txt'))
            self.assertEqual(1, pseudo.main(['on', '--root', folder]))
            self.assertFalse(os.path.exists(os.path.join(folder, 'run', 'resourcepacks')))

    def test_the_real_pack_is_valid_json_with_every_key(self):
        with tempfile.TemporaryDirectory() as folder:
            count = pseudo.build(ROOT, folder)
            with open(os.path.join(folder, 'assets', 'void_reclaimer', 'lang', 'vr_long.json'), encoding='utf-8') as out:
                made = json.load(out)
            with open(LANG, encoding='utf-8') as source:
                self.assertEqual(set(json.load(source)), set(made))
            self.assertGreaterEqual(count, len(made))


class QuickSh(unittest.TestCase):
    def body(self):
        with open(os.path.join(HERE, 'client-test', 'quick.sh')) as script:
            source = script.read()
        found = re.search(r'(?m)^pseudo\)\n(.*?)^    ;;', source, re.S)
        assert found is not None, 'pseudo) is not in quick.sh'
        return found.group(1)

    def test_it_refuses_to_switch_while_the_game_runs_and_before_it_touches_anything(self):
        body = self.body()
        self.assertIn('-n "$(pid)"', body, 'the language is read at start, so a switch under a running game does nothing')
        self.assertLess(body.index('-n "$(pid)"'), body.index('pseudo_locale.py'))

    def test_the_usage_lists_it(self):
        with open(os.path.join(HERE, 'client-test', 'quick.sh')) as script:
            usage = script.read().split('set -u')[0]
        self.assertIn('quick.sh pseudo on|off|status', usage)


    def test_the_java_test_reads_the_same_widths(self):
        """src/test/resources/pseudo_locale_widths.txt is shared with PseudoLangFitTest: the width of each line grown by `lengthen`, a format mark two
        characters (`%%` one). The Java rule and this tool's rule are held to the same numbers, so neither can drift alone."""
        path = os.path.join(ROOT, 'src', 'test', 'resources', 'pseudo_locale_widths.txt')
        with open(path, encoding='utf-8') as fixture:
            rows = [line.split('\t', 1) for line in fixture.read().split('\n') if line]
        self.assertGreaterEqual(len(rows), 15)
        for expected, text in rows:
            grown = pseudo.lengthen(text)
            marks_ = list(pseudo.FORMAT.finditer(grown))
            width = len(grown) - sum(len(mark.group(0)) for mark in marks_) + sum(1 if mark.group(0) == '%%' else 2 for mark in marks_)
            self.assertEqual(int(expected), width, repr(text))


if __name__ == '__main__':
    unittest.main()
