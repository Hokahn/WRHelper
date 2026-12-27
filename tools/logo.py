"""The launcher icon (docs/DECISIONS.md D-31). Run it from anywhere: python tools/logo.py

One list of shapes becomes drawable/ic_launcher_foreground.xml (Android 8 and newer), the
mipmap-*/ic_launcher(_round).webp files (Android 7) and ic_launcher-playstore.png. Needs Pillow, and Chrome or Edge to draw
the bitmaps: set the environment variable CHROME if the program is somewhere else.
"""
import io, math, os, pathlib, shutil, subprocess, tempfile
import xml.etree.ElementTree as ET
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "app", "src", "main", "res")
DRAWABLE = os.path.join(RES, "drawable")
A = "{http://schemas.android.com/apk/res/android}"
NAVY, SAND, GOLD, SEA, GRID = "#23304F", "#E8DEC0", "#D3AC5C", "#3D6E9E", "#5F8DBA"
# the app's order: Allies first, then Axis; clockwise from the top
NATIONS = ["commonwealth", "soviet", "usa", "china", "germany", "italy", "japan"]
C = 54.0

def n(v): return f"{v:.2f}".rstrip("0").rstrip(".")
def pt(r, deg): a = math.radians(deg - 90); return C + r * math.cos(a), C + r * math.sin(a)
def circle(r, cx=C, cy=C): return f"M{n(cx - r)},{n(cy)}a{n(r)},{n(r)} 0 1,0 {n(2 * r)},0a{n(r)},{n(r)} 0 1,0 {n(-2 * r)},0z"

def sector(r1, r2, a1, a2):
    p, q, s, t = pt(r2, a1), pt(r2, a2), pt(r1, a2), pt(r1, a1)
    return (f"M{n(p[0])},{n(p[1])}A{n(r2)},{n(r2)} 0 0,1 {n(q[0])},{n(q[1])}"
            f"L{n(s[0])},{n(s[1])}A{n(r1)},{n(r1)} 0 0,0 {n(t[0])},{n(t[1])}Z")

# ---- globe: coarse coast lines (lat, lon), orthographic view on Europe and Africa ----
EURASIA = [(36,-6),(37,-9),(43,-9),(43.5,-2),(48,-4.5),(49.5,-1),(51,2),(53,5),(54,9),(57,8),(56,10),(54,10),(54.5,14),(54.5,19),(57.5,21),(59,23),(60,28),(60.5,22),(63,21),(65.5,24),(66,22),(61,17.5),(58,17),(56,16),(55.5,13),(58.5,11),(58,7),(60,5),(63,9),(68,14),(70,19),(71,26),(70,31),(68,35),(66,38),(68,44),(68,60),(73,70),(72,80),(77,104),(73,130),(70,160),(60,165),(60,150),(45,140),(35,128),(38,121),(30,122),(23,117),(21,110),(10,107),(1,104),(7,99),(16,97),(22,91),(16,82),(8,77),(20,73),(24,67),(25,57),(30,49),(29,48),(24,52),(26,56),(22,60),(17,55),(13,45),(21,39),(28,35),(30,33),(31,34),(37,36),(36.5,30),(38,27),(40,26),(41,29),(42,35),(41,41),(44,39),(47,39),(45,36.5),(46,33),(45.5,29.5),(42,28),(40.5,26),(40.5,23),(38,24),(36.5,22.5),(38,21),(40,19.5),(42,19),(45.5,13.5),(44,12),(42,14),(40,18.5),(38,16),(40,15),(42,12),(44,9),(43,3),(41,1),(38,0),(37,-2),(36,-5)]
AFRICA = [(35.5,-5.5),(37,3),(37,10),(33,11),(30,19),(32,20),(33,23),(31,29),(31,32),(30,33),(27,34),(22,37),(18,38.5),(15,40),(12,43.5),(11.5,51),(5,48),(-1,42),(-5,39),(-11,40.5),(-15,40.5),(-20,35),(-26,33),(-34,26),(-35,19.5),(-29,16.5),(-22,14),(-16,12),(-6,12),(0,9.5),(4,9),(6,4),(4,-2),(5,-4),(4.5,-8),(10,-14),(15,-17),(21,-17),(28,-13),(32,-9.5)]
BRITAIN = [(50,-5.5),(51,1.5),(53,0.5),(55,-1.5),(58.5,-3),(58,-6),(55,-5),(53.5,-4.5),(52,-5)]
IRELAND = [(51.5,-10),(52,-6),(55,-6),(54,-10)]
MADAGASCAR = [(-12,49),(-16,50),(-25,47),(-25,44),(-16,44)]

def project(lat, lon, r, lat0=18.0, lon0=17.0):
    la, lo, l0, o0 = map(math.radians, (lat, lon, lat0, lon0))
    x = math.cos(la) * math.sin(lo - o0)
    y = math.cos(l0) * math.sin(la) - math.sin(l0) * math.cos(la) * math.cos(lo - o0)
    front = math.sin(l0) * math.sin(la) + math.cos(l0) * math.cos(la) * math.cos(lo - o0)
    if front < 0:   # behind the globe: keep the point on the rim
        d = math.hypot(x, y) or 1; x, y = x / d, y / d
    return C + r * x, C - r * y, front

def poly(points, r):
    p = [project(la, lo, r) for la, lo in points]
    return "M" + "L".join(f"{n(x)},{n(y)}" for x, y, _ in p) + "Z"

def lines(r):
    out = []
    grid = [[(la, lo) for la in range(-80, 81, 10)] for lo in range(-60, 121, 30)]
    grid += [[(la, lo) for lo in range(-75, 111, 10)] for la in (-30, 0, 30, 60)]
    for line in grid:
        seg = []
        for la, lo in line:
            x, y, front = project(la, lo, r)
            if front > 0: seg.append(f"{n(x)},{n(y)}")
        if len(seg) > 1: out.append("M" + "L".join(seg))
    return out

def globe(r):
    s = [("path", circle(r), {"fill": SEA})] + [("path", d, {"stroke": GRID, "width": r * 0.035}) for d in lines(r)]
    s += [("path", poly(land, r), {"fill": SAND}) for land in (EURASIA, AFRICA, BRITAIN, IRELAND, MADAGASCAR)]
    s += [("path", circle(r), {"stroke": GOLD, "width": r * 0.11})]
    return s

# ---- the app's own nation badges, taken from its drawables ----
def badge(name):
    """Shapes of ic_<name>.xml (48 x 48): ('path', d, style) and ('clip', d, [shapes])."""
    def conv(el):
        if el.tag == "path":
            st = {}
            if el.get(A + "fillColor"): st["fill"] = el.get(A + "fillColor")
            if el.get(A + "strokeColor"): st["stroke"] = el.get(A + "strokeColor"); st["width"] = float(el.get(A + "strokeWidth", "1"))
            for k, a in (("cap", "strokeLineCap"), ("join", "strokeLineJoin")):
                if el.get(A + a): st[k] = el.get(A + a)
            return ("path", el.get(A + "pathData"), st)
        kids = list(el)
        clip = [k for k in kids if k.tag == "clip-path"]
        body = [conv(k) for k in kids if k.tag != "clip-path"]
        return ("clip", clip[0].get(A + "pathData"), body) if clip else ("group", None, body)
    return [conv(e) for e in ET.parse(os.path.join(DRAWABLE, f"ic_{name}.xml")).getroot()]

def placed(shapes, cx, cy, s):
    """shapes drawn around (24,24), moved to (cx,cy) and scaled by s"""
    return ("move", (cx - 24 * s, cy - 24 * s, s), shapes)

def design():
    """a ring of seven nation fields around the globe"""
    out = [("path", circle(33.2), {"fill": GOLD})]
    step = 360 / len(NATIONS)
    for i, name in enumerate(NATIONS):
        shapes = badge(name)
        ring_colour = shapes[1][2]["fill"]
        mid = i * step
        out.append(("path", sector(18.8, 32.2, mid - step / 2 + 0.9, mid + step / 2 - 0.9), {"fill": ring_colour}))
        x, y = pt(25.6, mid)
        inner = [e for e in shapes if e[0] == "clip"]        # the emblem without the badge rim
        out.append(("path", circle(6.1, x, y), {"fill": SAND}))
        out.append(placed(inner, x, y, 5.5 / 17))
    out.append(("path", circle(18.8), {"fill": NAVY}))
    return out + globe(17)

# ---- writers ----
def svg(shapes):
    clips = []
    def draw(shape):
        kind, d, rest = shape
        if kind == "path":
            a = f' d="{d}" fill="{rest.get("fill", "none")}"'
            if "stroke" in rest:
                a += f' stroke="{rest["stroke"]}" stroke-width="{n(rest["width"])}" stroke-linecap="{rest.get("cap", "butt")}" stroke-linejoin="{rest.get("join", "miter")}"'
            return f"<path{a}/>"
        if kind == "move":
            tx, ty, s = d
            return f'<g transform="translate({n(tx)},{n(ty)}) scale({s:.4f})">' + "".join(map(draw, rest)) + "</g>"
        if kind == "clip":
            clips.append(d)
            return f'<g clip-path="url(#c{len(clips)})">' + "".join(map(draw, rest)) + "</g>"
        return "<g>" + "".join(map(draw, rest)) + "</g>"
    body = "".join(map(draw, shapes))
    defs = "".join(f'<clipPath id="c{i + 1}"><path d="{d}"/></clipPath>' for i, d in enumerate(clips))
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="1080" height="1080" viewBox="0 0 108 108">'
            f'<defs>{defs}</defs><rect width="108" height="108" fill="{NAVY}"/>{body}</svg>')

def vector(shapes, note):
    def draw(shape, pad):
        kind, d, rest = shape
        if kind == "path":
            a = []
            if "fill" in rest: a.append(f'android:fillColor="{rest["fill"]}"')
            if "stroke" in rest:
                a += [f'android:strokeColor="{rest["stroke"]}"', f'android:strokeWidth="{n(rest["width"])}"']
                if "cap" in rest: a.append(f'android:strokeLineCap="{rest["cap"]}"')
                if "join" in rest: a.append(f'android:strokeLineJoin="{rest["join"]}"')
            return f'{pad}<path {" ".join(a)} android:pathData="{d}" />\n'
        inner = "".join(draw(k, pad + "    ") for k in rest)
        if kind == "move":
            tx, ty, s = d
            return f'{pad}<group android:translateX="{n(tx)}" android:translateY="{n(ty)}" android:scaleX="{s:.4f}" android:scaleY="{s:.4f}">\n{inner}{pad}</group>\n'
        clip = f'{pad}    <clip-path android:pathData="{d}" />\n' if kind == "clip" else ""
        return f"{pad}<group>\n{clip}{inner}{pad}</group>\n"
    body = "".join(draw(s, "    ") for s in shapes)
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            f"<!-- {note} -->\n"
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
            f"{body}</vector>\n")

def chrome():
    guesses = [os.environ.get("CHROME"), shutil.which("chrome"), shutil.which("google-chrome"), shutil.which("chromium"),
               r"C:\Program Files\Google\Chrome\Application\chrome.exe",
               r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
               "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"]
    return next(g for g in guesses if g and os.path.exists(g))

def render(text):
    """The 108 unit drawing as a 1080 px picture."""
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
        source, shot = pathlib.Path(tmp, "logo.svg"), os.path.join(tmp, "logo.png")
        source.write_text(text, encoding="utf-8")
        subprocess.run([chrome(), "--headless=new", "--disable-gpu", "--no-first-run", f"--user-data-dir={tmp}/profile",
                        "--hide-scrollbars", "--force-device-scale-factor=1", "--window-size=1080,1080",
                        f"--screenshot={shot}", source.as_uri()], check=True, capture_output=True, timeout=60)
        return Image.open(shot).convert("RGB").crop((180, 180, 900, 900))   # the 72 units a launcher shows

def bitmap(art, size, side, radius):
    """Icon of `size` px with a shape of side x side (of 48) and that corner radius."""
    big = 1024
    cut = Image.new("L", (big, big), 0)
    ImageDraw.Draw(cut).rounded_rectangle([0, 0, big - 1, big - 1], radius=radius * big / side, fill=255)
    tile = art.resize((big, big), Image.LANCZOS)
    tile.putalpha(cut)
    px = round(size * side / 48)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(tile.resize((px, px), Image.LANCZOS), ((size - px) // 2,) * 2)
    return out

if __name__ == "__main__":
    shapes = design()
    with io.open(os.path.join(DRAWABLE, "ic_launcher_foreground.xml"), "w", encoding="utf-8", newline="\n") as f:
        f.write(vector(shapes, "Made by tools/logo.py, own drawing, see docs/DECISIONS.md D-31"))
    art = render(svg(shapes))
    for density, size in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        bitmap(art, size, 40, 5).save(os.path.join(RES, f"mipmap-{density}", "ic_launcher.webp"), lossless=True)
        bitmap(art, size, 44, 22).save(os.path.join(RES, f"mipmap-{density}", "ic_launcher_round.webp"), lossless=True)
    art.resize((512, 512), Image.LANCZOS).save(os.path.join(RES, "..", "ic_launcher-playstore.png"))   # full square, the store rounds it
    print("icon written")
