"""Google Play store graphics, drawn from the app's own icon vectors.

    python tools/make_store_art.py          (from android/; needs Pillow and Edge or Chrome)

Writes docs/store/icon-512.png (512x512, square: Play rounds the corners itself) and
docs/store/feature-hu.png and feature-en.png (1024x500).
"""
import os, subprocess, sys, tempfile, time, xml.etree.ElementTree as ET
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
DRAW = ROOT / "app/src/main/res/drawable"
OUT = ROOT / "docs/store"
PURPLE = "#4C0E5F"
A = "{http://schemas.android.com/apk/res/android}"
BROWSERS = [
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
]


def paths(name, color=None):
    """The <path>s of an Android vector drawable as SVG; [color] replaces every fill"""
    out = []
    root = ET.parse(DRAW / f"{name}.xml").getroot()
    moved = {p: f' transform="translate({g.get(A + "translateX", 0)} {g.get(A + "translateY", 0)}) scale({g.get(A + "scaleX", 1)} {g.get(A + "scaleY", 1)})"'
             for g in root.iter("group") for p in g.iter("path")}
    for p in root.iter("path"):
        g = lambda k, d=None: p.get(A + k, d)
        fill = color or g("fillColor", "none")
        out.append(
            f'<path d="{g("pathData")}" fill="{fill}" fill-opacity="{g("fillAlpha", "1")}" '
            f'stroke="{g("strokeColor", "none")}" stroke-width="{g("strokeWidth", "0")}" '
            f'stroke-linecap="{g("strokeLineCap", "butt")}" stroke-linejoin="{g("strokeLineJoin", "miter")}"{moved.get(p, "")}/>')
    return "".join(out)


def glyph(name, color, size):
    r = ET.parse(DRAW / f"{name}.xml").getroot()
    box = f'0 0 {r.get(A + "viewportWidth")} {r.get(A + "viewportHeight")}'
    return f'<svg viewBox="{box}" width="{size}" height="{size}">{paths(name, color)}</svg>'


# The part of the 108x108 adaptive icon that launchers show: 18..90
ICON = f'<svg viewBox="18 18 72 72" width="100%" height="100%"><rect x="18" y="18" width="72" height="72" fill="{PURPLE}"/>{paths("ic_launcher_foreground")}</svg>'


def leave_text(leave, unit):
    """When to leave in the language of [unit]: a label and the time, as in the widgets; [leave] may be a word"""
    if isinstance(leave, str):
        return "", "Indulj most" if unit == "perc" else "Leave now"
    return ("Indulj", f"{leave} perc múlva") if unit == "perc" else ("Leave", f"in {leave} min")


def clock(mins):
    """The time [mins] after 17:36, the time shown on the phones"""
    return f"17:{36 + mins}"


def bell(on, size):
    """The round reminder button: filled if set, otherwise outlined"""
    look = "background:#98C421" if on else "box-shadow:inset 0 0 0 3px #98C421"
    return (f'<span style="width:{size}px;height:{size}px;border-radius:50%;{look};display:grid;place-items:center;flex:none">'
            f'{glyph("ic_bell" if on else "ic_bell_outline", "#1E1E1E" if on else "#fff", size * .54)}</span>')


def row(badge, bg, fg, radius, head, mins, leave, unit, on):
    """The one-row widget: when to leave, the destination and the time"""
    return f'''<div class="row"><b class="badge" style="background:{bg};color:{fg};border-radius:{radius}">{badge}</b>
      <div class="mid"><div class="when">{" ".join(leave_text(leave, unit)).strip()}</div>
      <div class="head">→ {head} · <b>{clock(mins)}</b></div></div>{bell(on, 54)}</div>'''


# The purple panel of the app and the widgets, with an edge that sets it off from the purple page
PANEL = "linear-gradient(135deg,#3B0A4B,#7D2A99)"
EDGE = "box-shadow:0 0 0 2px #ffffff40,0 8px 24px #0005"
ROW_CSS = f"""
      .rows{{width:530px;margin-left:12px;display:grid;gap:18px}}
      .row{{background:{PANEL};{EDGE};border-radius:28px;padding:18px 20px;display:flex;align-items:center;gap:18px}}
      .badge{{width:74px;height:58px;font-size:34px;display:grid;place-items:center;flex:none}}
      .mid{{flex:1;min-width:0;white-space:nowrap}} .head{{font-size:19px;color:#e9d3f1;margin-top:2px}} .head b{{color:#98C421}}
      .when{{font-size:31px;font-weight:700;line-height:1.2;letter-spacing:-.3px}}
"""
GRADIENT = "linear-gradient(120deg,#3b0a4b,#6a1c83)"


def widgets(unit):
    return (row("6", "#FFD800", "#1E1E1E", "8px", "Móricz Zsigmond körtér", 4, 1, unit, False)
            + row("75", "#E41F18", "#fff", "8px", "Jászai Mari tér", 9, 5, unit, True)
            + row("M4", "#4CA22F", "#fff", "50px", "Kelenföld vasútállomás", 12, 6, unit, False))


def feature(tagline, unit):
    return f'''<style>
      body{{width:1024px;height:500px;background:{GRADIENT};color:#fff;font-family:"Segoe UI",sans-serif;display:flex;align-items:center}}
      .left{{width:430px;padding-left:64px;box-sizing:border-box}}
      h1{{font-size:84px;line-height:1;margin:0 0 20px;letter-spacing:-2px;font-weight:700}}
      p{{font-size:33px;line-height:1.3;margin:0;color:#eadcf0}}
      {ROW_CSS}
    </style><div class="left"><h1>OnTime</h1><p>{tagline}</p></div><div class="rows">{widgets(unit)}</div>'''


def shoot(html, w, h, target, mode):
    browser = next((b for b in BROWSERS if os.path.exists(b)), None) or sys.exit("Edge or Chrome not found")
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as t:
        t = Path(t).resolve()
        page, shot = t / "p.html", t / "p.png"
        page.write_text(f'<!DOCTYPE html><meta charset="utf-8"><style>html,body{{margin:0;overflow:hidden}}svg{{display:block}}</style>{html}', encoding="utf-8")
        # A taller window than needed, then cropped: headless browsers can cut the bottom off
        for attempt in range(4):  # Headless browsers hang now and then, more often several at once
            try:
                subprocess.run([browser, "--headless", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                                f"--user-data-dir={t}/profile{attempt}", f"--window-size={w},{h + 200}", f"--screenshot={shot}", page.as_uri()],
                               check=True, stderr=subprocess.DEVNULL, stdout=subprocess.DEVNULL, timeout=20)
                break
            except subprocess.TimeoutExpired:
                if attempt == 3:
                    raise
        # Edge can return before the picture is written: wait until its size settles
        size = -1
        for _ in range(60):
            now = shot.stat().st_size if shot.exists() else 0
            if now and now == size:
                break
            size = now
            time.sleep(0.5)
        img = Image.open(shot).convert(mode).crop((0, 0, w, h))
        img.save(target, optimize=True, quality=90)  # quality: WebP only
    print(target.relative_to(ROOT), img.size, img.mode, f"{target.stat().st_size // 1024} KB")


def draw(jobs):
    """Render (html, width, height, file, mode) jobs, a few at a time"""
    with ThreadPoolExecutor(2) as pool:
        list(pool.map(lambda j: shoot(*j), jobs))


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    jobs = [
        (f'<div style="width:512px;height:512px">{ICON}</div>', 512, 512, OUT / "icon-512.png", "RGBA"),
        (feature("Budapesti indulások<br>a kezdőképernyődön", "perc"), 1024, 500, OUT / "feature-hu.png", "RGB"),
        (feature("Budapest departures<br>on your home screen", "min"), 1024, 500, OUT / "feature-en.png", "RGB"),
    ]
    draw(jobs)
