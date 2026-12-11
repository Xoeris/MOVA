"""Trace MOVA's onboarding illustrations into layered, animatable SVG (needs potrace, numpy, Pillow)."""
import subprocess, re, io, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

RES = "/home/acelbyte/Projects/Programmings/applications/open-source/MOVA/Android/app/src/main/res/"
OUT = RES + "raw/mova_art_%d.svg"

def box(l, t, r, b):
    return [(l, t), (r, t), (r, b), (l, b)]

def part(name, poly, anim, skip=(), only=None, under=None, kids=(), tol=26):
    return dict(name=name, poly=poly, anim=anim, skip=skip, only=only, under=under, kids=kids, tol=tol)

def eye(name, l, t, r, b, skin):
    # Everything in the box that is not skin: it squashes flat for a blink.
    return part(name, box(l, t, r, b), [("blink", (l + r) / 2, (t + b) / 2)], skip=[skin], under=skin, tol=38)

def sparkle(name, l, t, r, b, bg, phase):
    return part(name, box(l, t, r, b), [("scl", (l + r) / 2, (t + b) / 2, .32, .32, 1.8, phase),
                                        ("rot", (l + r) / 2, (t + b) / 2, 14, 3.6, phase)], skip=[bg], under=bg)

ART = {
1: dict(base=[("scl", 50, 100, .012, .008, 3.6, 0)],
    patches=[(box(40, 47, 56.5, 56), (47, 56))],
    parts=[part("head", [(15,16),(75,16),(75,47),(66,47),(62,52.8),(53,54),(45,54),(37,52),(33,47),(15,47)],
                [("rot", 49, 53, 3.2, 5.2, 0), ("mov", 0, .35, 3.6, 0)],
                kids=[eye("eyeL", 33.8, 38, 42, 42.3, (46, 33)), eye("eyeR", 53.2, 38, 61.4, 42.3, (46, 33))])]),
2: dict(base=[], patches=[(box(56, 36, 63, 45), (58, 45))],
    parts=[sparkle("star1", 25.5, 42, 32, 50, (24, 35), 0), sparkle("star2", 90.5, 60, 97.5, 70, (96, 45), .5),
        part("plant", [(8,46),(22,46),(26,52),(18,55),(21,60),(19,68),(13,68),(8,61)], [("rot", 17, 68, 5, 3.2, 0)],
             skip=[(24, 35)]),
        part("head", [(43,7),(70,7),(70,31),(66,35),(61,40),(56,42.5),(50,39),(47.5,33),(46,24),(43,20)],
             [("rot", 58, 42, 3.5, 2.8, 0), ("mov", 0, .45, 1.4, 0)], skip=[(33, 20)], under=(33, 20),
             kids=[eye("eyeL", 49.7, 27.3, 52.9, 31.6, (55, 23)), eye("eyeR", 56.7, 26.7, 60.4, 31.8, (55, 23))]),
        part("handL", [(43,62),(48.5,62),(50.5,69),(47.5,72.5),(44.5,70)], [("mov", .1, 1.1, .42, 0)]),
        part("handR", [(50.5,72),(53,68),(57,65.5),(63.5,66.5),(64.5,70.5),(59,72),(55.5,76),(51,76)],
             [("mov", -.1, 1.1, .42, .5)])]),
3: dict(base=[("scl", 48, 100, .01, .008, 3.6, 0)], patches=[(box(39.5, 41, 55, 52), (45, 50))],
    parts=[sparkle("s1", 16, 26, 23, 33, (10, 38), 0), sparkle("s2", 17, 43, 24.5, 50, (10, 38), .33),
        sparkle("s3", 15.5, 51, 19, 54.5, (10, 38), .6), sparkle("s4", 65.5, 36.5, 72, 43, (63, 46), .66),
        sparkle("s5", 75.5, 45.8, 80, 50, (63, 46), .15),
        part("bubble", box(66, 9.5, 94, 33.5), [("mov", 0, 2.2, 2.6, .25), ("rot", 70, 31, 4, 3.9, 0)],
             skip=[(63, 46)], under=(63, 46)),
        part("head", [(24,8),(58,8),(58,24),(62,26.5),(62,34),(58,37),(56,41.5),(50,45),(42,45),(36,41),(28,41),(27,33),(24,28)],
             [("rot", 47, 50, 4.5, 4.2, 0)], skip=[(10, 38)], under=(10, 38)),
        part("hand", [(59.5,64),(61,58),(65,51.5),(73,51),(79,54),(83,59),(80,63.5),(73,69),(67,73.5),(63,69)],
             [("rot", 66, 72, 3.5, 1.4, 0), ("mov", -.6, .7, 1.4, 0)])]),
4: dict(base=[], patches=[],
    parts=[part("s1", box(33.5, 22.5, 40, 29.5), [("scl", 36.7, 26, .32, .32, 1.8, 0)], skip=[(12, 45), (39.5, 34), (38.5, 30)], tol=60), sparkle("s2", 32, 28, 36, 32, (12, 45), .3),
        part("s3", box(76.5, 51.5, 81.8, 56.8), [("scl", 79, 54.2, .32, .32, 1.8, .5)], skip=[(90, 45), (80, 49), (73, 56)], tol=60), sparkle("s4", 80, 55.5, 83.5, 59, (90, 45), .8),
        part("dart", [(50,31),(52.5,28),(55.5,29),(56.5,31.8),(60.8,34),(60.5,36),(57.5,35.5),(54,33.3),(51,32.8)],
             [("quiver", 60, 35, 9, 3, 0)]),
        part("head", [(22.5,41),(32.5,41),(33,49),(31,50.5),(26,51),(23,48.5)], [("rot", 28, 52, 5, 3.1, .2)],
             skip=[(12, 45)], under=(12, 45)),
        part("arm", [(33,53.3),(39,52.5),(43.5,47.5),(46,43.5),(50.3,42.4),(50,49),(47.5,52.5),(43.5,58),(37,61.3),(33,61.5)],
             [("rot", 34, 57.5, 4.5, 2.2, 0)], skip=[(12, 45), (50, 52), (47, 37)])]),
5: dict(base=[], patches=[],
    parts=[sparkle("s1", 72, 14, 79, 21, (85, 40), 0), sparkle("s2", 77.8, 19.8, 80.8, 23, (85, 40), .4),
        sparkle("s3", 17.5, 50.5, 22, 55, (12, 40), .5), sparkle("s4", 20.8, 55.5, 25.5, 60.3, (12, 40), .2),
        part("hourHand", [(50.6,33),(61.8,26),(63.4,27.6),(51.4,36.4)], [("rot", 49.5, 35.3, 10, 6, 0)], skip=[(55, 20)], under=(55, 20), tol=60),
        part("minuteHand", [(48.2,19.4),(50.7,19.4),(51.2,33.4),(47.9,33.4)], [("rot", 49.5, 35.3, 24, 4, 0)], skip=[(55, 20)], under=(55, 20), tol=60),
        part("backLeg", [(55.5,70.5),(60,73),(67.5,81),(71,84),(71,93),(61,93.2),(61,88),(52,80),(49.5,73)],
             [("rot", 52, 68, -6, 1.1, 0)], skip=[(15, 70)], under=(15, 70)),
        part("frontLeg", [(43,65),(52.5,67),(48,76),(41,89),(38,94.5),(26,91),(25,85),(32.5,83),(38,73)],
             [("rot", 48, 66, 6, 1.1, 0)], skip=[(15, 70)], under=(15, 70)),
        part("case", [(62,59.3),(68.5,59.3),(70,62),(75,62),(78,72),(63.5,78),(59,68),(62.5,63)],
             [("rot", 65.5, 60, 8, 1.1, .25)], skip=[(15, 70)], under=(15, 70))]),
6: dict(base=[], patches=[(box(23, 45, 31.5, 53), (27, 52)), (box(68, 44, 75, 53), (70, 51.5))],
    parts=[part("cloud1", box(8, 12, 22.7, 23), [("mov", 1.4, 0, 4, 0)], skip=[(7, 15)], under=(7, 15)),
        part("cloud2", box(31, 9.8, 45.3, 18.4), [("mov", -1.4, 0, 4, .2)], skip=[(7, 15)], under=(7, 15)),
        part("cloud3", box(5.4, 33, 15, 40.8), [("mov", 1, 0, 3.4, .5)], skip=[(7, 15)], under=(7, 15)),
        part("rain1", box(10, 23.3, 20, 30), [("fall", 5, 1.3, 0)], skip=[(7, 15)], under=(7, 15)),
        part("rain2", box(7, 41.2, 17, 52), [("fall", 5, 1.5, .4)], skip=[(7, 15)], under=(7, 15)),
        part("rain3", box(38, 31.5, 46, 38), [("fall", 5, 1.2, .7)], skip=[(7, 15)], under=(7, 15)),
        part("rain4", box(40.5, 47, 46.5, 53.5), [("fall", 5, 1.4, .2)], skip=[(7, 15)], under=(7, 15)),
        part("bolt", [(36,17.8),(40.6,17.8),(39,22),(40,22),(36.2,27),(37,22.8),(36,22.5)],
             [("scl", 38, 18, .15, .15, 2.2, 0)], skip=[(7, 15)], under=(7, 15)),
        part("sun", box(76.5, 11, 91.5, 27), [("rot", 84, 19.7, 22, 5, 0), ("scl", 84, 19.7, .1, .1, 2.4, 0)],
             skip=[(70, 12), (93, 25)], under=(70, 12)),
        part("sadHead", [(17,23),(36,23),(36,43),(31,48),(26.5,49.5),(22,47),(17,43)], [("rot", 27, 50, 2.5, 4.5, 0), ("mov", 0, .4, 4.5, 0)],
             skip=[(7, 15)], under=(7, 15),
             kids=[eye("e1", 22.3, 36.4, 25.4, 40, (27, 33.5)), eye("e2", 28.6, 36.4, 31.7, 40, (27, 33.5))]),
        part("happyHead", [(62,23),(80.5,23),(81,43),(77,44.5),(74.5,48),(70,49.5),(65.5,45),(62,43)], [("rot", 71, 50, 4, 2.8, 0)],
             skip=[(58, 30)], under=(58, 30),
             kids=[eye("e3", 67, 36.2, 70.2, 40.2, (71, 33.5)), eye("e4", 73.2, 36, 76.4, 40, (71, 33.5))]),
        part("flowers", [(74.5,50),(80,44),(86,43.5),(88,50),(87.5,57),(83,60),(83.5,71),(79,73),(75,68),(75,58)],
             [("rot", 79, 72, 5, 2.2, 0)], skip=[(58, 30)])]),
}

def kmeans(pixels, k=28):
    rng = np.random.default_rng(1)
    sample = pixels[rng.choice(len(pixels), min(30000, len(pixels)), replace=False)].astype(float)
    centres = [sample[0]]
    for _ in range(k - 1):  # farthest-point start keeps small accents such as sparkles
        d = np.min([((sample - c) ** 2).sum(1) for c in centres], axis=0)
        centres.append(sample[np.argmax(np.minimum(d, np.percentile(d, 99.5)))])
    centres = np.array(centres)
    for _ in range(14):
        label = ((sample[:, None] - centres[None]) ** 2).sum(2).argmin(1)
        for i in range(k):
            if (label == i).any():
                centres[i] = sample[label == i].mean(0)
    return centres

def mask_of(size, poly):
    w, h = size
    im = Image.new("1", size, 0)
    ImageDraw.Draw(im).polygon([(x * w / 100, y * h / 100) for x, y in poly], fill=1)
    return np.array(im)

def grow(mask, n=1):
    for _ in range(n):
        m = mask.copy()
        m[1:] |= mask[:-1]; m[:-1] |= mask[1:]; m[:, 1:] |= mask[:, :-1]; m[:, :-1] |= mask[:, 1:]
        mask = m
    return mask

def fill_from_neighbours(img, hole):
    img, hole = img.copy(), hole.copy()
    while hole.any():
        done = False
        for axis, step in ((0, 1), (0, -1), (1, 1), (1, -1)):
            src = np.roll(img, step, axis)
            ok = hole & ~np.roll(hole, step, axis)
            img[ok] = src[ok]
            hole &= ~ok
            done |= ok.any()
        if not done:
            break
    return img

NUM = re.compile(r"[MmLlCcZz]|-?\d+(?:\.\d+)?")

def potrace_path(mask, scale):
    h = mask.shape[0]
    pbm = io.BytesIO()
    Image.fromarray(~mask).convert("1").save(pbm, "PPM")
    svg = subprocess.run(["potrace", "-b", "svg", "--flat", "-t", "36", "-O", "0.8", "-o", "-"],
                         input=pbm.getvalue(), capture_output=True, check=True).stdout.decode()
    tx, ty = map(float, re.search(r"translate\(([-\d.]+),([-\d.]+)\)", svg).groups())
    sx, sy = map(float, re.search(r"scale\(([-\d.]+),([-\d.]+)\)", svg).groups())
    # potrace reports points, 4/3 of a pixel at its default resolution
    unit = float(re.search(r'viewBox="0 0 ([\d.]+)', svg).group(1)) / mask.shape[1]
    out = []
    for d in re.findall(r' d="([^"]+)"', svg):
        tok = NUM.findall(d)
        i, cmd, x, y, start = 0, None, 0.0, 0.0, (0, 0)
        def pt(px, py):
            return "%.1f %.1f" % ((tx + px * sx) / unit * scale, (ty + py * sy) / unit * scale)
        while i < len(tok):
            if tok[i].isalpha():
                cmd = tok[i]; i += 1
                if cmd in "Zz":
                    out.append("Z"); x, y = start
                    continue
            rel = cmd.islower()
            n = 6 if cmd in "Cc" else 2
            v = [float(t) for t in tok[i:i + n]]; i += n
            if rel:
                v = [v[j] + (x if j % 2 == 0 else y) for j in range(n)]
            x, y = v[-2], v[-1]
            if cmd in "Mm":
                start = (x, y); out.append("M " + pt(x, y)); cmd = "l" if rel else "L"
            elif cmd in "Ll":
                out.append("L " + pt(x, y))
            else:
                out.append("C " + " ".join(pt(v[j], v[j + 1]) for j in (0, 2, 4)))
    return " ".join(out)

def vectorise(rgba, palette):
    """SVG paths, one per colour, for the opaque pixels of a layer."""
    ys, xs = np.nonzero(rgba[..., 3] > 127)
    if len(ys) == 0:
        return []
    opaque = rgba[..., 3] > 127
    label = np.full(opaque.shape, -1)
    px = rgba[..., :3][opaque].astype(float)
    got = np.empty(len(px), int)
    for s in range(0, len(px), 100000):
        got[s:s + 100000] = ((px[s:s + 100000, None] - palette[None]) ** 2).sum(2).argmin(1)
    label[opaque] = got
    # smooth speckles
    smooth = np.array(Image.fromarray((label + 1).astype(np.uint8)).filter(ImageFilter.ModeFilter(5))).astype(int) - 1
    label = np.where(opaque, np.where(smooth >= 0, smooth, label), -1)
    ids = [i for i in range(len(palette)) if (label == i).sum() > 40]
    ids.sort(key=lambda i: -palette[i].sum())      # dark outlines are painted last, on top
    paths = []
    for i in ids:
        mine = label == i
        spread = grow(mine, 2) & opaque             # overlap neighbours so no hairline gaps show
        d = potrace_path(spread, .5)                # traced at 2x
        if d:
            paths.append('<path fill="#%02x%02x%02x" d="%s"/>' % (*palette[i].round().astype(int), d))
    return paths

def anim_text(anim, w, h):
    out = []
    for a in anim:
        kind, v = a[0], list(a[1:])
        if kind in ("rot", "scl", "spin", "quiver", "blink"):
            v[0] *= w / 100; v[1] *= h / 100
        elif kind == "mov":
            v[0] *= w / 100; v[1] *= w / 100
        elif kind == "fall":
            v[0] *= h / 100
        out.append(kind + " " + " ".join("%.4g" % n for n in v))
    return ";".join(out)

for n, spec in ART.items():
    if len(sys.argv) > 1 and str(n) not in sys.argv[1:]:
        continue
    src = Image.open(RES + "drawable-nodpi/mova_page_%d.webp" % n).convert("RGBA")
    w, h = src.size
    big = np.array(src.resize((w * 2, h * 2), Image.LANCZOS))
    size = (w * 2, h * 2)
    original = big.copy()
    palette = kmeans(big[..., :3][big[..., 3] > 200])

    def sample(p):
        x, y = int(p[0] * w * 2 / 100), int(p[1] * h * 2 / 100)
        return np.median(original[y - 3:y + 4, x - 3:x + 4].reshape(-1, 4), axis=0)

    def cut(p):
        """Lift one part out of the working picture and repair the hole behind it."""
        kids = [cut(k) for k in p["kids"]]
        area = mask_of(size, p["poly"]) & (big[..., 3] > 127)
        for s in p["skip"]:
            colour = sample(s)[:3]
            area &= np.sqrt(((big[..., :3].astype(float) - colour) ** 2).sum(2)) > p["tol"]
        # A small margin travels with the part, so at rest there is no seam around it.
        margin = grow(area, 4) & (big[..., 3] > 127) if area.any() else area
        layer = np.zeros_like(big)
        layer[margin] = big[margin]
        hole = grow(area, 3) & (big[..., 3] > 0)
        if p["under"] is not None:
            big[hole] = sample(p["under"]).astype(np.uint8)
        else:
            big[:] = fill_from_neighbours(big, hole)
        return (p, layer, kids)

    # parts listed last sit on top, so lift those first
    lifted = [cut(p) for p in reversed(spec["parts"])][::-1]
    for poly, colour_at in spec["patches"]:
        m = mask_of(size, poly) & (big[..., 3] < 128)
        big[m] = sample(colour_at).astype(np.uint8)

    def group(item):
        p, layer, kids = item
        return '<g id="%s" data-anim="%s">\n%s\n%s</g>' % (
            p["name"], anim_text(p["anim"], w, h), "\n".join(vectorise(layer, palette)),
            "".join(group(k) + "\n" for k in kids))

    body = ['<g id="base" data-anim="%s">\n%s\n</g>' % (anim_text(spec["base"], w, h), "\n".join(vectorise(big, palette)))]
    body += [group(item) for item in lifted]
    svg = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 %d %d">\n%s\n</svg>\n' % (w, h, "\n".join(body))
    import os
    os.makedirs(RES + "raw", exist_ok=True)
    open(OUT % n, "w").write(svg)
    print(n, len(svg) // 1024, "KB")
