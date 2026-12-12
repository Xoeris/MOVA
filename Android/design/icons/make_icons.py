"""Draws MOVA's navigation and task icons as SVG (256 x 256, rounded strokes, no fills).

Run: python3 make_icons.py   (writes the .svg files next to this script)
Then: python3 ../../tools/svg_to_vector.py design/icons app/src/main/res/drawable
"""
import os

def circle(cx, cy, r):
    return "M%g %g a%g %g 0 1 0 %g 0 a%g %g 0 1 0 %g 0Z" % (cx - r, cy, r, r, 2 * r, r, r, -2 * r)

def rrect(l, t, r, b, rad):
    return ("M%g %g H%g a%g %g 0 0 1 %g %g V%g a%g %g 0 0 1 %g %g H%g a%g %g 0 0 1 %g %g V%g a%g %g 0 0 1 %g %gZ"
            % (l + rad, t, r - rad, rad, rad, rad, rad, b - rad, rad, rad, -rad, rad, l + rad, rad, rad, -rad, -rad, t + rad, rad, rad, rad, -rad))

def smile(cx, cy, r):
    """Two eyes and a smile for a face of radius r."""
    k = r / 88.0
    eyes = "M%g %g v%g M%g %g v%g" % (cx - 30 * k, cy - 22 * k, 1, cx + 30 * k, cy - 22 * k, 1)
    mouth = "M%g %g q%g %g %g 0" % (cx - 34 * k, cy + 22 * k, 34 * k, 40 * k, 68 * k)
    return [eyes, mouth]

def clipboard(l, t, r, b, tab=True):
    body = rrect(l, t + 22, r, b, 16)
    out = [body]
    if tab:
        mid = (l + r) / 2
        out.append(rrect(mid - 28, t, mid + 28, t + 34, 10))
    return out

def badge_clipboard(extra):
    """Clipboard on the left, round badge bottom-right; strokes stop short of the badge."""
    body = "M158 104 V78 a16 16 0 0 0 -16 -16 H66 a16 16 0 0 0 -16 16 V196 a16 16 0 0 0 16 16 H108"
    tab = rrect(74, 36, 134, 70, 10)
    return [body, tab, circle(180, 176, 50)] + extra + ["M76 114 h58 M76 156 h24"]

ICONS = {
 # house with a doorway slot
 "ic_mova_home": ["M56 118 L128 44 L200 118 V196 a16 16 0 0 1 -16 16 H72 a16 16 0 0 1 -16 -16Z", "M104 180 h48"],
 # nut: hexagon with a round hole
 "ic_mova_settings": ["M40 128 L84 52 H172 L216 128 L172 204 H84Z", circle(128, 128, 30)],
 # next / open: bold chevron
 "ic_mova_chevron": ["M70 44 H128 L204 128 L128 212 H70 L146 128Z"],
 # checklist clipboard
 "ic_mova_tasks": clipboard(56, 36, 200, 220) + ["M96 124 h1 M120 124 h56 M96 168 h1 M120 168 h56"],
 "ic_mova_mood": [circle(128, 128, 92)] + smile(128, 128, 92),
 # face with an upward trend line
 "ic_mova_trends": [circle(92, 86, 56)] + smile(92, 86, 56) + ["M28 218 L72 182 L106 206 L172 134 L228 70", "M190 66 H228 V104"],
 # person: head and shoulders
 "ic_mova_profile": [circle(128, 82, 40), "M40 218 C40 168 80 140 128 140 C176 140 216 168 216 218Z"],
 # clipboard + clock
 "ic_mova_task_clock": badge_clipboard(["M180 148 V178 L198 190"]),
 # clipboard + 1
 "ic_mova_task_one": badge_clipboard(["M166 160 L182 148 V204"]),
 # empty clipboard with a page inside
 "ic_mova_task_blank": [rrect(56, 58, 200, 222, 16), rrect(104, 30, 152, 68, 12), rrect(90, 104, 166, 196, 10)],
}

for name, parts in ICONS.items():
    paths = "\n".join('  <path d="%s"/>' % p for p in parts)
    svg = ('<svg xmlns="http://www.w3.org/2000/svg" width="256" height="256" viewBox="0 0 256 256" fill="none" '
           'stroke="#000" stroke-width="16" stroke-linecap="round" stroke-linejoin="round">\n%s\n</svg>\n' % paths)
    open(os.path.join(os.path.dirname(os.path.abspath(__file__)), name + ".svg"), "w").write(svg)
print(len(ICONS), "icons")
