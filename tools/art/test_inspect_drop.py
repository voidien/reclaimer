"""Tests for inspect_drop.py (offline: small made-up models and sheets).

Run: python3 tools/art/test_inspect_drop.py
"""
import base64
import contextlib
import io
import json
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bbgeo  # noqa: E402
import inspect_drop as drop  # noqa: E402
from pngutil import png_read, png_write  # noqa: E402

PINK = (190, 40, 140, 255)
CLEAR = (0, 0, 0, 0)


def bbmodel():
    """Three boxes, one tilted, in a "body" group with a "blade" group under it, and a 32x32 texture."""
    def box(uuid, frm, to, rotation=(0, 0, 0)):
        return {'uuid': uuid, 'name': uuid, 'type': 'cube', 'from': list(frm), 'to': list(to), 'origin': [0, 8, 0],
                'rotation': list(rotation),
                'faces': {f: {'uv': [0, 0, 8, 8], 'texture': 0} for f in ('north', 'east', 'south', 'west', 'up', 'down')}}
    tex = png_write([[((x * 8) % 256, 100, 50, 255) for x in range(32)] for _ in range(32)])
    blade = {'name': 'blade', 'uuid': 'g2', 'origin': [0, 8, 0], 'rotation': [0, 0, 0], 'children': ['fin']}
    body = {'name': 'body', 'uuid': 'g1', 'origin': [0, 0, 0], 'rotation': [0, 0, 0], 'children': ['core', 'base', blade]}
    return json.dumps({
        'meta': {'format_version': '5.0', 'model_format': 'free', 'box_uv': False}, 'name': 'test thing',
        'resolution': {'width': 32, 'height': 32},
        'elements': [box('core', (-4, 0, -4), (4, 8, 4)), box('base', (-6, 0, -6), (6, 1, 6)),
                     box('fin', (-1, 8, -1), (1, 16, 1), rotation=(0, 0, 22.5))],
        'textures': [{'name': 'atlas', 'source': 'data:image/png;base64,' + base64.b64encode(tex).decode()}],
        'outliner': [body],
        'animations': [{'name': 'spin', 'loop': 'loop', 'length': 1,
                        'animators': {'g2': {'name': 'blade', 'type': 'bone', 'keyframes': []}}}],
    })


def sheet():
    """A 64x40 sheet drawn at 4x: two sprites and a 30x30 panel cut by 2 px pink guides into cells of 8, 10 and 8,
    with one pink speck inside a cell."""
    px = [[CLEAR] * 64 for _ in range(40)]
    for y in range(2, 7):
        for x in range(2, 7):
            px[y][x] = (200, 30, 30, 255)
    for y in range(3, 9):
        for x in range(10, 13):
            px[y][x] = (30, 30, 200, 255)
    for y in range(4, 34):
        for x in range(30, 60):
            guide = (x - 30) in (8, 9, 20, 21) or (y - 4) in (8, 9, 20, 21)
            px[y][x] = PINK if guide else (90, 100, 110, 255)
    px[5][31] = PINK  # a stray guide speck inside a corner cell, as real sheets have
    return png_write([[p for p in row for _ in range(4)] for row in px for _ in range(4)])


def run(path, out, assets):
    buf = io.StringIO()
    with contextlib.redirect_stdout(buf):
        code = drop.main([path, '--out', out, '--assets', assets])
    return code, buf.getvalue()


class InspectDropTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = self.tmp.name
        self.out = os.path.join(self.dir, 'out')
        self.assets = os.path.join(self.dir, 'assets')
        os.makedirs(os.path.join(self.assets, 'geo', 'entity'))
        self.model = os.path.join(self.dir, 'thing.bbmodel')
        with open(self.model, 'w') as f:
            f.write(bbmodel())

    def tearDown(self):
        self.tmp.cleanup()

    def test_a_model_reports_its_facts_and_a_preview(self):
        code, text = run(self.model, self.out, self.assets)
        self.assertEqual(0, code, text)
        self.assertIn('Blockbench model "test thing"', text)
        self.assertIn('3 boxes (1 tilted), 12 x 16 x 12 px = 0.8 x 1.0 x 0.8 blocks, texture 32x32', text)
        self.assertIn('2 groups (1 at the top), 1 animations: spin', text)
        self.assertIn('converts: yes', text)
        self.assertIn('already in the mod: no model with the same boxes', text)
        self.assertTrue(os.path.exists(os.path.join(self.out, 'thing_preview.png')), text)

    def test_a_model_the_mod_has_is_found_at_its_scale(self):
        geo, _, _ = bbgeo.convert(bbmodel(), 'thing', None, standalone=True, scale_factor=0.5,
                                  identifier='geometry.void_reclaimer.entity.thing')
        with open(os.path.join(self.assets, 'geo', 'entity', 'thing.geo.json'), 'w') as f:
            json.dump(geo, f)
        code, text = run(self.model, self.out, self.assets)
        self.assertIn('already in the mod: geo/entity/thing.geo.json at scale 0.5, the same boxes and bones; '
                      'the mod has no animation file for it', text)

    def test_a_model_with_most_of_a_rigs_bones_is_rig_checked(self):
        os.makedirs(os.path.join(self.assets, 'body_rigs'))
        spec = {'sockets': {'torso': ['body'], 'arm': ['blade', 'hand']}, 'mounts': {}, 'socket_parts': {}}
        with open(os.path.join(self.assets, 'body_rigs', 'test.json'), 'w') as f:
            json.dump(spec, f)
        code, text = run(self.model, self.out, self.assets)
        self.assertIn('rig test: 1 problems (python3 tools/art/rig_check.py for the Re-rig text)', text)

    def test_a_sheet_is_cut_into_sprites_and_its_panel_without_guides(self):
        path = os.path.join(self.dir, 'kit.png')
        with open(path, 'wb') as f:
            f.write(sheet())
        code, text = run(path, self.out, self.assets)
        self.assertEqual(0, code, text)
        self.assertIn('image 256x160', text)
        self.assertIn('pixel grid 4, true size 64x40', text)
        self.assertIn('pink guide lines: columns 38-39, 50-51, rows 12-13, 24-25 (true size)', text)
        self.assertIn('cells 8 + 10 + 8 wide and 8 + 10 + 8 tall; without the guides it is 26x26, '
                      'border left 8, top 8, right 8, bottom 8', text)
        cut = sorted(os.listdir(os.path.join(self.out, 'kit')))
        self.assertIn('00_2_2_5x5.png', cut)
        self.assertEqual(11, len([n for n in cut if not n.startswith('panel')]), cut)  # two sprites and nine cells
        with open(os.path.join(self.out, 'kit', 'panel_30_4_26x26.png'), 'rb') as f:
            panel = png_read(f.read())
        self.assertEqual((26, 26), (len(panel[0]), len(panel)))
        self.assertFalse(any(drop.is_pink(p) for row in panel for p in row), 'a guide pixel was left in the panel')

    def test_the_pixel_grid_is_the_largest_clean_one(self):
        base = [[(x * 40, y * 40, 0, 255) for x in range(6)] for y in range(4)]
        self.assertEqual(4, drop.pixel_grid([[p for p in row for _ in range(4)] for row in base for _ in range(4)]))
        self.assertEqual(3, drop.pixel_grid([[p for p in row for _ in range(3)] for row in base for _ in range(3)]))
        self.assertEqual(1, drop.pixel_grid(base))
        wide = [[p for p in row for _ in range(8)] for row in base for _ in range(4)]  # 8 across, but only 4 down
        self.assertEqual(4, drop.pixel_grid(wide))

    def test_a_file_that_is_not_a_model_or_image_fails_the_run(self):
        bad = os.path.join(self.dir, 'notes.json')
        with open(bad, 'w') as f:
            f.write('{"elements": []}')
        code, text = run(bad, self.out, self.assets)
        self.assertEqual(1, code)
        self.assertIn('cannot read it', text)

    def test_a_preview_at_zoom_one_has_pixels(self):
        geo, png, _ = bbgeo.convert(bbmodel(), 'thing', None, scale=False, standalone=True,
                                    identifier='geometry.void_reclaimer.entity.thing')
        pixels = png_read(bbgeo.preview_png(geo, png, zoom=1))
        self.assertEqual((480, 96), (len(pixels[0]), len(pixels)))


if __name__ == '__main__':
    unittest.main()
