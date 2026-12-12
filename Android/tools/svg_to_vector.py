"""Converts the stroke-only SVG icons in a folder into Android VectorDrawable XML.

Usage: python3 svg_to_vector.py <svg folder> <drawable folder>
Each <path d="..."/> becomes a <path android:pathData="..."/> using the SVG's stroke settings. The icon
is tinted with ?attr/colorControlNormal, like MOVA's other navigation icons, so it follows the theme.
"""
import os, re, sys
import xml.etree.ElementTree as ET

SVG = "{http://www.w3.org/2000/svg}"
CAPS = {"round": "round", "butt": "butt", "square": "square"}

def convert(svg_file):
    root = ET.parse(svg_file).getroot()
    _, _, w, h = (float(v) for v in root.get("viewBox").split())
    width = root.get("stroke-width", "1")
    cap = CAPS[root.get("stroke-linecap", "butt")]
    join = root.get("stroke-linejoin", "miter")
    lines = ['<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    android:width="48dp"', '    android:height="48dp"',
             '    android:viewportWidth="%g"' % w, '    android:viewportHeight="%g"' % h,
             '    android:tint="?attr/colorControlNormal">']
    for path in root.iter(SVG + "path"):
        d = re.sub(r"\s+", " ", path.get("d")).strip()
        lines += ['    <path', '        android:pathData="%s"' % d,
                  '        android:strokeColor="#FFFFFF"', '        android:strokeWidth="%s"' % width,
                  '        android:strokeLineCap="%s"' % cap, '        android:strokeLineJoin="%s" />' % join]
    lines.append("</vector>")
    return "\n".join(lines) + "\n"

if __name__ == "__main__":
    src, dst = sys.argv[1:3]
    for name in sorted(os.listdir(src)):
        if name.endswith(".svg"):
            open(os.path.join(dst, name[:-4] + ".xml"), "w").write(convert(os.path.join(src, name)))
            print(name[:-4])
