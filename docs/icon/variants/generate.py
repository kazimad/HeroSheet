# -*- coding: utf-8 -*-
"""Generates 10 app-icon concepts (108-unit adaptive-icon grid, art inside the central safe zone) and a comparison sheet.

Usage: python3 -I generate.py   -> v01.svg ... v10.svg and sheet.svg next to this script.
Render a PNG on macOS: qlmanage -t -s 1024 -o <dir> <file.svg>
"""
import os

HERE = os.path.dirname(os.path.abspath(__file__))

# d20 outline reused by several concepts: hexagon + inner triangle + connecting edges, centred at (cx, cy), radius r.
def d20(cx, cy, r, stroke, width, fill="none"):
    import math
    pts = [(cx + r * math.cos(math.radians(a)), cy + r * math.sin(math.radians(a))) for a in (-90, -30, 30, 90, 150, 210)]
    hexagon = "M" + " L".join(f"{x:.2f},{y:.2f}" for x, y in pts) + " Z"
    t = [(cx, cy - r * 0.58), (cx + r * 0.72, cy + r * 0.42), (cx - r * 0.72, cy + r * 0.42)]
    tri = "M" + " L".join(f"{x:.2f},{y:.2f}" for x, y in t) + " Z"
    top, ur, lr, bot, ll, ul = pts
    edges = [(top, t[0]), (ur, t[0]), (ur, t[1]), (lr, t[1]), (bot, t[1]), (bot, t[2]), (ll, t[2]), (ul, t[2]), (ul, t[0])]
    e = " ".join(f"M{a[0]:.2f},{a[1]:.2f} L{b[0]:.2f},{b[1]:.2f}" for a, b in edges)
    return (f'<path d="{hexagon}" fill="{fill}" stroke="{stroke}" stroke-width="{width}" stroke-linejoin="round"/>'
            f'<path d="{tri} {e}" fill="none" stroke="{stroke}" stroke-width="{width}" stroke-linejoin="round" stroke-linecap="round"/>')


def radial(id_, stops, cx=54, cy=54, r=60):
    s = "".join(f'<stop offset="{o}" stop-color="{c}"/>' for o, c in stops)
    return f'<radialGradient id="{id_}" cx="{cx}" cy="{cy}" r="{r}" gradientUnits="userSpaceOnUse">{s}</radialGradient>'


def linear(id_, stops, x1=0, y1=0, x2=0, y2=108):
    s = "".join(f'<stop offset="{o}" stop-color="{c}"/>' for o, c in stops)
    return f'<linearGradient id="{id_}" x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" gradientUnits="userSpaceOnUse">{s}</linearGradient>'


V = []

# 1. Lantern with a glowing d20.
V.append(("Lantern", f"""<defs>{radial('a', [(0, '#3A2A17'), (0.45, '#1D1B1D'), (1, '#14161B')], cy=56)}
{radial('b', [(0, '#FFF1CC'), (0.5, '#F8BE6E'), (1, '#D9772A')], cy=55, r=22)}</defs>
<rect width="108" height="108" fill="url(#a)"/>
<path d="M46.5,30.5 A7.5,7.5 0 0 1 61.5,30.5" fill="none" stroke="#F0A35B" stroke-width="3" stroke-linecap="round"/>
<path d="M44,30 L64,30 L71,37.5 L37,37.5 Z" fill="#F0A35B"/>
<rect x="38.5" y="37.5" width="31" height="38" rx="3" fill="url(#b)" stroke="#F0A35B" stroke-width="2.6"/>
{d20(54, 56.5, 11, '#3A1D06', 1.5)}
<path d="M35.5,75.5 L72.5,75.5 L68,82 L40,82 Z" fill="#F0A35B"/>"""))

# 2. Heraldic shield with a d20.
V.append(("Shield", f"""<defs>{linear('a', [(0, '#1E3A6E'), (1, '#0C1A33')])}{linear('b', [(0, '#E9EEF6'), (1, '#9AA8BE')])}</defs>
<rect width="108" height="108" fill="url(#a)"/>
<path d="M54,24 L78,31 L78,52 C78,68 67,79 54,85 C41,79 30,68 30,52 L30,31 Z" fill="url(#b)"/>
<path d="M54,29 L73,34.5 L73,52 C73,65 64.5,74 54,79.5 C43.5,74 35,65 35,52 L35,34.5 Z" fill="#1E3A6E"/>
{d20(54, 53, 13, '#E9EEF6', 1.8)}"""))

# 3. Character sheet with a wax seal d20.
V.append(("Sheet", f"""<defs>{linear('a', [(0, '#7A3E1C'), (1, '#4A2210')])}</defs>
<rect width="108" height="108" fill="url(#a)"/>
<path d="M33,24 L67,24 L77,34 L77,84 L33,84 Z" fill="#F5E9D2"/>
<path d="M67,24 L67,34 L77,34 Z" fill="#D8C6A4"/>
<g stroke="#B49D78" stroke-width="2" stroke-linecap="round"><path d="M39,36 H60 M39,43 H70 M39,50 H70 M39,57 H58"/></g>
<circle cx="64" cy="70" r="12" fill="#B3261E"/>
{d20(64, 70, 7.5, '#FFE3DC', 1.2)}"""))

# 4. Monogram H with a sword as the crossbar.
V.append(("Monogram", f"""<defs>{linear('a', [(0, '#2B2D42'), (1, '#121320')])}{linear('g', [(0, '#F6D365'), (1, '#C9952B')], 0, 26, 0, 84)}</defs>
<rect width="108" height="108" fill="url(#a)"/>
<rect x="32" y="28" width="10" height="52" rx="2" fill="url(#g)"/>
<rect x="66" y="28" width="10" height="52" rx="2" fill="url(#g)"/>
<path d="M37,51.5 L80,51.5 L86,54 L80,56.5 L37,56.5 Z" fill="#E8EDF2"/>
<rect x="33" y="47.5" width="4" height="13" rx="1.4" fill="#C9952B"/>
<rect x="26" y="52" width="7" height="4" rx="1.5" fill="#8A5A2B"/>
<circle cx="24.5" cy="54" r="2.8" fill="#C9952B"/>"""))

# 5. Faceted gem d20.
V.append(("Gem d20", f"""<defs>{radial('a', [(0, '#3D2C6B'), (1, '#160F2B')])}{linear('f1', [(0, '#B59CFF'), (1, '#6A47D6')], 0, 26, 0, 82)}</defs>
<rect width="108" height="108" fill="url(#a)"/>
<path d="M54,24 L80,39 L80,69 L54,84 L28,69 L28,39 Z" fill="url(#f1)"/>
<path d="M54,34 L71,63 L37,63 Z" fill="#D9CCFF"/>
<path d="M54,24 L54,34 L80,39 Z" fill="#9C7FF5"/><path d="M54,24 L54,34 L28,39 Z" fill="#C4B2FF"/>
<path d="M28,39 L37,63 L28,69 Z" fill="#8A6AEF"/><path d="M80,39 L71,63 L80,69 Z" fill="#5A39C4"/>
<path d="M37,63 L54,84 L28,69 Z" fill="#7C5BE6"/><path d="M71,63 L54,84 L80,69 Z" fill="#4B2EA8"/>
<path d="M37,63 L71,63 L54,84 Z" fill="#6A47D6"/>
<path d="M54,34 L80,39 L71,63 Z" fill="#A58BFA"/><path d="M54,34 L28,39 L37,63 Z" fill="#B9A3FF"/>"""))

# 6. Heart (hit points) inside a shield outline.
V.append(("Heart", f"""<defs>{linear('a', [(0, '#2A0E12'), (1, '#120607')])}{linear('h', [(0, '#FF5A5F'), (1, '#B3192A')], 0, 36, 0, 78)}</defs>
<rect width="108" height="108" fill="url(#a)"/>
<path d="M54,24 L78,31 L78,52 C78,68 67,79 54,85 C41,79 30,68 30,52 L30,31 Z" fill="none" stroke="#E7C27A" stroke-width="3.2" stroke-linejoin="round"/>
<path d="M54,73 C44,65 38,59 38,51 C38,45.5 42,42 46.5,42 C50,42 52.5,44 54,46.5 C55.5,44 58,42 61.5,42 C66,42 70,45.5 70,51 C70,59 64,65 54,73 Z" fill="url(#h)"/>
<path d="M44,50 C44,47.5 45.5,46 47.5,46" fill="none" stroke="#FFC2C4" stroke-width="1.8" stroke-linecap="round"/>"""))

# 7. Open spellbook with a glowing star.
V.append(("Spellbook", f"""<defs>{radial('a', [(0, '#16405A'), (1, '#08151F')])}{radial('g', [(0, '#FFFFFF'), (0.4, '#9FF3FF'), (1, '#9FF3FF00')], 54, 44, 18)}</defs>
<rect width="108" height="108" fill="url(#a)"/>
<circle cx="54" cy="44" r="18" fill="url(#g)"/>
<path d="M54,40 L56.5,47.5 L64,47.5 L58,52 L60.5,59.5 L54,55 L47.5,59.5 L50,52 L44,47.5 L51.5,47.5 Z" fill="#FFFFFF" transform="translate(0 -6)"/>
<path d="M24,62 C34,58 46,58 54,64 C62,58 74,58 84,62 L84,82 C74,78 62,78 54,84 C46,78 34,78 24,82 Z" fill="#F2E6CF"/>
<path d="M54,64 L54,84" stroke="#B9A57E" stroke-width="1.6"/>
<path d="M24,82 C34,78 46,78 54,84 C62,78 74,78 84,82 L84,85 C74,81 62,81 54,87 C46,81 34,81 24,85 Z" fill="#7A4B2A"/>"""))

# 8. Sword and quill crossed over a scroll.
V.append(("Sword &amp; quill", f"""<defs>{linear('a', [(0, '#2F4A3A'), (1, '#132219')])}</defs>
<rect width="108" height="108" fill="url(#a)"/>
<g transform="rotate(-38 54 54)"><path d="M50.5,18 L57.5,18 L57.5,66 L54,72 L50.5,66 Z" fill="#E8EDF2"/>
<path d="M54,20 L54,68" stroke="#AEB8C4" stroke-width="1.2"/>
<rect x="41" y="66" width="26" height="5" rx="2" fill="#E3B341"/><rect x="51.5" y="71" width="5" height="11" rx="1" fill="#7A4B2A"/><circle cx="54" cy="85" r="3.5" fill="#E3B341"/></g>
<g transform="rotate(38 54 54)"><path d="M54,17 C64,27 64,52 56,72 L52,72 C48,52 45,29 54,17 Z" fill="#F7F7F2"/>
<path d="M54,22 L54,72" stroke="#C7C7BE" stroke-width="1.2"/><path d="M52,72 L56,72 L54,86 Z" fill="#2B2B2B"/></g>"""))

# 9. Knight's helmet, front view.
V.append(("Helmet", f"""<defs>{linear('a', [(0, '#5B1E1E'), (1, '#250A0A')])}{linear('m', [(0, '#F1F4F7'), (1, '#8F9BA8')], 34, 0, 74, 0)}</defs>
<rect width="108" height="108" fill="url(#a)"/>
<path d="M54,22 C58,26 60,30 60,34 L48,34 C48,30 50,26 54,22 Z" fill="#E0B24C"/>
<path d="M34,52 C34,38 43,32 54,32 C65,32 74,38 74,52 L74,76 C74,80 70,84 66,84 L42,84 C38,84 34,80 34,76 Z" fill="url(#m)"/>
<rect x="38" y="52" width="32" height="4.5" rx="2" fill="#1B1F24"/>
<path d="M54,56.5 L54,80" stroke="#1B1F24" stroke-width="3" stroke-linecap="round"/>
<g fill="#1B1F24"><circle cx="45" cy="66" r="1.6"/><circle cx="45" cy="72" r="1.6"/><circle cx="63" cy="66" r="1.6"/><circle cx="63" cy="72" r="1.6"/></g>"""))

# 10. Laurel wreath around a d20.
leaves = []
import math
for side in (-1, 1):
    for i in range(7):
        a = math.radians(115 + i * 19) if side < 0 else math.radians(65 - i * 19)
        x, y = 54 + 27 * math.cos(a), 56 + 27 * math.sin(a)
        rot = math.degrees(a) - 30 * side
        leaves.append(f'<ellipse cx="{x:.1f}" cy="{y:.1f}" rx="2.6" ry="6.2" transform="rotate({rot:.1f} {x:.1f} {y:.1f})" fill="#E3B341"/>')
leaves.insert(0, '<path d="M48,84 A27,27 0 0 1 32,40 M60,84 A27,27 0 0 0 76,40" fill="none" stroke="#C9952B" stroke-width="1.6" stroke-linecap="round"/>')
V.append(("Laurels", f"""<defs>{radial('a', [(0, '#1F4D3F'), (1, '#0B1D17')])}</defs>
<rect width="108" height="108" fill="url(#a)"/>
{''.join(leaves)}
{d20(54, 53, 15, '#F4E3B0', 2, '#2A6B56')}"""))


def svg(body, size=1024):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="{size}" height="{size}">{body}</svg>\n'


for i, (name, body) in enumerate(V, 1):
    open(os.path.join(HERE, f"v{i:02d}.svg"), "w").write(svg(body))

# Comparison sheet: each icon twice - large (squircle mask like a launcher) and at launcher size (48 px) - with its number.
cell, cols = 260, 4
rows = (len(V) + cols - 1) // cols
side = cols * cell
out = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {side} {side}" width="{side * 2}" height="{side * 2}">',
       f'<rect width="{side}" height="{side}" fill="#E9E7E2"/>']
for i, (name, body) in enumerate(V):
    x, y = (i % cols) * cell, (i // cols) * cell + (side - rows * cell) // 2
    body_ids = body.replace('id="', f'id="i{i}').replace("url(#", f"url(#i{i}")
    out.append(f'<clipPath id="c{i}"><rect x="{x + 30}" y="{y + 16}" width="160" height="160" rx="40"/></clipPath>')
    out.append(f'<g clip-path="url(#c{i})"><svg x="{x + 6}" y="{y - 8}" width="208" height="208" viewBox="0 0 108 108">{body_ids}</svg></g>')
    out.append(f'<clipPath id="s{i}"><circle cx="{x + 214}" cy="{y + 196}" r="24"/></clipPath>')
    small = body.replace('id="', f'id="j{i}').replace("url(#", f"url(#j{i}")
    out.append(f'<g clip-path="url(#s{i})"><svg x="{x + 182}" y="{y + 164}" width="64" height="64" viewBox="0 0 108 108">{small}</svg></g>')
    out.append(f'<text x="{x + 30}" y="{y + 206}" font-family="Helvetica" font-size="20" font-weight="bold" fill="#222">{i + 1}. {name}</text>')
out.append("</svg>")
open(os.path.join(HERE, "sheet.svg"), "w").write("\n".join(out))
print(len(V))
