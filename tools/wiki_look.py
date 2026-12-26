#!/usr/bin/env python3
"""The look the Handbook (tools/mod_wiki.py) and the CC wiki (tools/cc_wiki.py) share: the game's own screens as a web page.

The colours are Kit's (client/screen/Kit.java, the table under "Style guide" in docs/design/ui.md): panels with an andesite rim and brass corner
studs, inset wells, cyan for what can be used, dust colours for dust alone. The pictures are drawn here, so a page stays one file with no fonts or images from elsewhere.
Nothing here is random: the same input gives the same page."""
import html
import re

# Kit's colours by their names there, and the dust kinds' own (data/void_reclaimer/void_reclaimer/dust_kind). tools/test_wiki_look.py holds both to the game's.
KIT = {'OUTLINE': '#1E182F', 'INSET': '#2A2332', 'ROW': '#2B2E40', 'ROW_SELECTED': '#2C5D86', 'CYAN': '#43D5EA', 'CAUTION': '#F2A33A',
       'HUD_GROUND': '#101820', 'ANDESITE': '#5B6166', 'TEXT': '#F4F6F7', 'DIM': '#959A9C', 'ACCENT': '#8BE8F7', 'OK': '#5BD16A'}
PANEL, BRASS = '#332934', '#BF8B3A'  # in the kit's art, not in Kit.java
DUST = {'metallic': '#B8C2CC', 'silicate': '#D9B38C', 'ice': '#9FE3FF', 'carbon': '#6E6A80'}

# Capitals five wide and seven high, for the pages' names. A row is five bits, the leftmost the highest.
GLYPHS = {'A': (14, 17, 17, 31, 17, 17, 17), 'B': (30, 17, 17, 30, 17, 17, 30), 'C': (14, 17, 16, 16, 16, 17, 14), 'D': (30, 17, 17, 17, 17, 17, 30),
          'E': (31, 16, 16, 30, 16, 16, 31), 'H': (17, 17, 17, 31, 17, 17, 17), 'I': (14, 4, 4, 4, 4, 4, 14), 'K': (17, 18, 20, 24, 20, 18, 17),
          'L': (16, 16, 16, 16, 16, 16, 31), 'M': (17, 27, 21, 21, 17, 17, 17), 'N': (17, 25, 21, 19, 17, 17, 17), 'O': (14, 17, 17, 17, 17, 17, 14),
          'R': (30, 17, 17, 30, 20, 18, 17), 'S': (15, 16, 16, 14, 1, 1, 30), 'V': (17, 17, 17, 17, 17, 10, 4), 'W': (17, 17, 17, 21, 21, 27, 17),
          "'": (4, 4, 0, 0, 0, 0, 0)}


def wordmark(lines, label):
    """The page's name in pixel capitals, lit from above, as its <h1>. A letter with no glyph is a KeyError."""
    face, shade, y = [], [], 0
    for line in lines:
        x = 0
        for letter in line:
            if letter == ' ':
                x += 4
                continue
            for r, bits in enumerate(GLYPHS[letter]):
                for c in range(5):
                    if bits >> (4 - c) & 1:
                        (face if r < 4 else shade).append(f'M{x + c} {y + r}h1v1h-1z')
            x += 6
        y += 9
    width = max(sum(4 if c == ' ' else 6 for c in line) for line in lines)
    ink = ''.join(face + shade)
    return (f'<h1 aria-label="{html.escape(label)}"><svg viewBox="0 0 {width} {y - 1}" aria-hidden="true" shape-rendering="crispEdges">'
            f'<path fill="{KIT["OUTLINE"]}" transform="translate(.6 .8)" d="{ink}"/><path fill="{KIT["TEXT"]}" d="{"".join(face)}"/>'
            f'<path fill="#B9C3C9" d="{"".join(shade)}"/></svg></h1>')


# Top, left and right face of each block: rock, darker rock, ice and ore, lit from the upper left.
BLOCKS = {'rock': ('#8A8590', '#635E6B', '#3F3A48'), 'dark': ('#6F6A78', '#4F4A58', '#322E3B'),
          'ice': ('#D8F5FF', '#93D3EC', '#5590B4'), 'ore': ('#D9A95A', '#A8742F', '#6E4A20')}


def asteroid(rx=7, ry=5, rz=6, size=12):
    """A voxel asteroid as an <svg>: the blocks of a lumpy ball, drawn back to front, only the faces that show."""
    def noise(x, y, z):
        return ((x * 73856093 ^ y * 19349663 ^ z * 83492791) & 0xffff) % 100 / 100

    def solid(x, y, z):
        return (x / rx) ** 2 + (y / ry) ** 2 + (z / rz) ** 2 <= 0.45 + 0.6 * noise(x // 2 + 1, y // 2 + 3, z // 2)

    def kind(x, y, z):
        if noise(x // 2 + 9, y // 2, z // 2 + 4) > 0.8:
            return 'ice'
        return 'ore' if noise(x + 3, y + 5, z) > 0.94 else 'dark' if noise(x, y + 7, z // 2) > 0.6 else 'rock'

    cells = {(x, y, z) for x in range(-rx - 1, rx + 2) for y in range(-ry - 1, ry + 2) for z in range(-rz - 1, rz + 2) if solid(x, y, z)}
    faces, s, h, spots = [], size, size // 2, []
    for x, y, z in sorted(cells, key=lambda c: (c[0] + c[1] + c[2], c)):
        px, py = (x - z) * s, (x + z) * h - y * s
        spots.append((px, py))
        top, left, right = BLOCKS[kind(x, y, z)]
        if (x, y + 1, z) not in cells:
            faces.append((top, f'M{px} {py - h}l{s} {h}l{-s} {h}l{-s} {-h}z'))
        if (x, y, z + 1) not in cells:
            faces.append((left, f'M{px - s} {py}l{s} {h}v{s}l{-s} {-h}z'))
        if (x + 1, y, z) not in cells:
            faces.append((right, f'M{px} {py + h}l{s} {-h}v{s}l{-s} {h}z'))
    paths = []
    for fill, d in faces:
        if paths and paths[-1][0] == fill:
            paths[-1][1] += d
        else:
            paths.append([fill, d])
    left, top = min(x for x, _y in spots) - s, min(y for _x, y in spots) - h
    width, height = max(x for x, _y in spots) + s - left, max(y for _x, y in spots) + h + s - top
    return (f'<svg class="rock" viewBox="{left} {top} {width} {height}" aria-hidden="true">'
            + ''.join(f'<path fill="{fill}" d="{d}"/>' for fill, d in paths) + '</svg>')


def stars(count=170, width=1600, height=520):
    """Open space: small square stars, three sizes and three colours of them."""
    paths, seed = {'#ffffff': '', '#a9bdd0': '', KIT['ACCENT']: ''}, 7
    for n in range(count):
        seed = (seed * 1103515245 + 12345) % 2 ** 31
        x, y, size = (seed >> 8) % width, (seed >> 4) % 7919 * height // 7919, 3 if n % 23 == 0 else 2 if n % 5 == 0 else 1
        colour = KIT['ACCENT'] if n % 11 == 0 else '#ffffff' if n % 3 == 0 else '#a9bdd0'
        paths[colour] += f'M{x} {y}h{size}v{size}h-{size}z'
    return (f'<svg class="stars" viewBox="0 0 {width} {height}" preserveAspectRatio="xMidYMid slice" aria-hidden="true">'
            + ''.join(f'<path fill="{colour}" d="{d}"/>' for colour, d in paths.items()) + '</svg>')


def hero(name, says, picture):
    """The first screen: the page's name and what it is for, over open space, and the picture beside them."""
    return f'<header class="hero">{stars()}{picture}<div class="says">{name}<p>{says}</p></div></header>'


LUA_WORDS = 'and break do else elseif end false for function if in local nil not or repeat return then true until while'.split()
LUA = re.compile(r'(?P<c>--[^\n]*)|(?P<t>"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\')|(?P<w>\b(?:' + '|'.join(LUA_WORDS) + r')\b)')


def lua(code):
    """Lua as CC's own editor colours it: words of the language, texts and comments."""
    out, at = [], 0
    for found in LUA.finditer(code):
        out += [html.escape(code[at:found.start()]), f'<span class="l{found.lastgroup}">{html.escape(found.group())}</span>']
        at = found.end()
    return ''.join(out) + html.escape(code[at:])


def studs(inset=3, size=4):
    """Brass studs in the four corners of a panel, as background layers."""
    return ','.join(f'linear-gradient({BRASS},{BRASS}) {x} {inset}px {y} {inset}px/{size}px {size}px no-repeat' for x in ('left', 'right') for y in ('top', 'bottom'))


STYLE = ''.join(f'--{name.lower().replace("_", "-")}:{value};' for name, value in {**KIT, 'PANEL': PANEL, 'BRASS': BRASS}.items())
STYLE = ':root{color-scheme:dark;--gut:clamp(16px,3vw,40px);' + STYLE + '}' + """
*{box-sizing:border-box;min-width:0}html{scroll-padding-top:16px}
body{margin:0;font:16px/1.55 "Segoe UI",system-ui,sans-serif;color:var(--text);background:var(--hud-ground);-webkit-text-size-adjust:100%;overflow-x:clip}
[hidden]{display:none!important}
a{color:var(--accent);text-decoration-color:#8be8f766;text-underline-offset:3px}a:hover{text-decoration-color:currentColor}
:focus-visible{outline:2px solid var(--cyan);outline-offset:2px}
nav{position:fixed;inset:0 auto 0 0;width:260px;overflow:auto;background:var(--outline);border-right:1px solid var(--andesite);padding:16px 12px;scrollbar-color:var(--andesite) transparent}
nav a{color:var(--text);text-decoration:none;display:flex;align-items:center;gap:8px;padding:5px 8px;border:1px solid transparent}
nav a:hover{background:var(--row)}nav a.on{background:var(--row-selected);border-color:var(--cyan)}
nav a.sub{padding:3px 8px 3px 20px;font-size:14px;color:#b9c0c4}
nav input{width:100%;padding:9px 10px;margin-bottom:12px;border:1px solid var(--andesite);background:#0b1016;color:var(--text);font:inherit}
nav input::placeholder{color:var(--dim)}
#menu{display:none}.bar{display:flex;flex-wrap:wrap;gap:0 8px;align-items:center}.bar b{flex:1 0 100%;margin-bottom:10px;padding-left:8px;font-size:17px}
main{margin-left:260px;padding:0 var(--gut) 64px}main>.part{max-width:1240px}
.part>p,.part>ul,.intro>p,.intro>ul,.s>p,.s>ul{max-width:76ch}
.hero{position:relative;overflow:hidden;display:flex;align-items:center;min-height:400px;margin:0 calc(-1*var(--gut)) 8px;padding:32px var(--gut);border-bottom:1px solid var(--andesite);background:linear-gradient(#0a0f16,#17132a)}
.hero .stars{position:absolute;inset:0;width:100%;height:100%}
.hero .rock{position:absolute;right:2%;top:50%;width:auto;height:88%;max-width:46%;translate:0 -50%}
.hero .says{position:relative;max-width:520px}.hero h1{margin:0 0 16px}.hero h1 svg{display:block;width:min(100%,480px);height:auto}
.hero p{margin:0;max-width:44ch;font-size:18px;text-shadow:0 1px 3px #000}
h2{margin:48px 0 16px;padding:12px 18px;display:flex;align-items:center;gap:12px;font-size:24px;line-height:1.2;border:1px solid var(--andesite);box-shadow:0 0 0 1px var(--outline);background:STUDS,var(--panel)}
h3{margin:28px 0 8px;font-size:19px;line-height:1.3}h4{margin:20px 0 6px;font-size:16px}
.muted{color:var(--dim)}
code{background:var(--inset);color:var(--accent);padding:1px 4px;font:.9em/1.5 ui-monospace,Consolas,monospace;overflow-wrap:anywhere}
pre{background:#0b0b0d;color:#f0f0f0;padding:14px 16px;overflow:auto;border:1px solid var(--andesite);box-shadow:0 0 0 1px var(--outline);font:14px/1.5 ui-monospace,Consolas,monospace}
pre code{background:none;color:inherit;padding:0;font:inherit;overflow-wrap:normal}.lw{color:#dede6c}.lt{color:#f08a8a}.lc{color:#7fcc19}
.scroll{overflow-x:auto;margin:12px 0}table{border-collapse:collapse;width:100%;background:var(--inset)}
td,th{border:1px solid #44414f;padding:6px 10px;vertical-align:top;text-align:left;font-size:15px}th{background:var(--row);color:var(--dim);font-weight:600}
tr:hover>td{background:var(--row)}
td code{overflow-wrap:break-word}
.none{margin:40px 0;color:var(--dim)}
@media(max-width:800px){
html{scroll-padding-top:76px}
nav{position:sticky;inset:0 auto auto 0;width:auto;z-index:2;padding:8px 12px;overflow:visible;border-right:0;border-bottom:1px solid var(--andesite)}
.bar{flex-wrap:nowrap}.bar b{display:none}nav input{flex:1;width:auto;margin:0}
#menu{display:block;flex:none;min-height:44px;padding:0 14px;border:1px solid var(--andesite);background:var(--row);color:var(--text);font:inherit}
#links{display:none;max-height:70vh;overflow:auto;margin-top:8px}nav.open #links{display:block}
nav a{padding:10px 8px}nav a.sub{padding:9px 8px 9px 22px}
main{margin-left:0;padding-bottom:32px}.hero{min-height:430px;align-items:flex-start}.hero .rock{top:auto;bottom:-90px;right:-20px;width:min(80%,360px);height:auto;max-width:none;translate:none}
h2{margin-top:36px;font-size:21px}
.stack tr.h{display:none}.stack tr{display:grid;padding:8px 10px;border-bottom:1px solid #44414f}
.stack td{display:flow-root;border:0;padding:2px 0 2px 6.5em}
.stack td::before{content:attr(data-l);float:left;width:6em;margin-left:-6.5em;color:var(--dim);font-size:13px}.stack td:empty{display:none}
.stack td code{overflow-wrap:anywhere}pre{font-size:13px}
}
@media(prefers-reduced-motion:reduce){*{animation:none!important}}
""".replace('STUDS', studs(5))
SCRIPT = """
var q=document.getElementById('q'),nav=document.querySelector('nav'),menu=document.getElementById('menu'),none=document.querySelector('.none');
var parts=[].slice.call(document.querySelectorAll('.part')),hero=document.querySelector('.hero');
q.addEventListener('input',function(){var t=q.value.trim().toLowerCase(),any=false;
document.querySelectorAll('.s').forEach(function(e){e.hidden=t!==''&&e.textContent.toLowerCase().indexOf(t)<0;});
parts.forEach(function(p){p.hidden=t!==''&&!p.querySelector('.s:not([hidden])');any=any||!p.hidden;});
hero.hidden=t!=='';none.hidden=any;
document.querySelectorAll('nav a.sub').forEach(function(a){var s=document.getElementById(a.getAttribute('href').slice(1));
a.hidden=!!(s&&s.hidden);});if(t!=='')scrollTo(0,0);});
menu.addEventListener('click',function(){var o=nav.classList.toggle('open');menu.setAttribute('aria-expanded',o);});
document.addEventListener('click',function(e){var a=e.target.closest('a[href^="#"]');if(!a)return;
if(q.value){q.value='';q.dispatchEvent(new Event('input'));}
nav.classList.remove('open');menu.setAttribute('aria-expanded','false');});
var seen=new IntersectionObserver(function(es){es.forEach(function(e){if(!e.isIntersecting)return;
document.querySelectorAll('nav a.on').forEach(function(a){a.classList.remove('on');});
var a=document.querySelector('nav a[href="#'+e.target.querySelector('h2').id+'"]');if(a)a.classList.add('on');});},{rootMargin:'-20% 0px -75% 0px'});
parts.forEach(function(p){seen.observe(p);});
document.querySelectorAll('table.stack').forEach(function(t){var h=t.rows[0].cells;
for(var r=1;r<t.rows.length;r++)for(var i=0;i<t.rows[r].cells.length;i++)if(h[i])t.rows[r].cells[i].dataset.l=h[i].textContent;});
"""


def page(title, bar, search, style, nav, first, parts):
    """The whole document: head, contents menu, the first screen and the parts, each (id, heading's html, body)."""
    body = ''.join(f'<div class="part"><h2 id="{pid}">{heading}</h2>\n{text}</div>\n' for pid, heading, text in parts)
    return ('<!DOCTYPE html>\n<html lang="en"><head><meta charset="utf-8">' f'<title>{html.escape(title, quote=False)}</title>'
            f'<meta name="claude:search" content="{html.escape(search)}">'
            '<meta name="viewport" content="width=device-width, initial-scale=1">'
            f'<style>{STYLE}{style}</style></head><body><nav><div class="bar"><b>{html.escape(bar, quote=False)}</b>'
            '<input id="q" placeholder="Search" type="search" aria-label="Search">'
            '<button id="menu" type="button" aria-expanded="false" aria-controls="links">Contents</button></div><div id="links">'
            + '\n'.join(nav) + f'</div></nav><main>{first}<p class="none" hidden>Nothing here matches.</p>\n{body}</main><script>{SCRIPT}</script></body></html>\n')
