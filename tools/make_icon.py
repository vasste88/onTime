"""Draw the departure-board app icon as an Android VectorDrawable (108x108 adaptive foreground)
plus an SVG preview. Coordinates follow the supplied design: its visible square (px 148..878)
maps to the adaptive icon's visible area (18..90 of 108)."""
import sys, os

PURPLE = "#4C0E5F"; WHITE = "#FFFFFF"; YELLOW = "#FFD800"; MUTE = "#9E7FA8"
S = 72 / 730.0
def u(px): return round(18 + (px - 148) * S, 2)

els = []  # (d, fill, fillAlpha, stroke, strokeWidth)
def add(d, fill=None, fa=1.0, stroke=None, sw=0.0): els.append((d, fill, fa, stroke, sw))

def circle(cx, cy, r):
    return f"M{cx - r:.2f},{cy:.2f}a{r:.2f},{r:.2f} 0 1,0 {2*r:.2f},0a{r:.2f},{r:.2f} 0 1,0 {-2*r:.2f},0Z"
def rrect(x0, y0, x1, y1, r):
    return (f"M{x0 + r:.2f},{y0:.2f}H{x1 - r:.2f}A{r},{r} 0 0,1 {x1:.2f},{y0 + r:.2f}V{y1 - r:.2f}"
            f"A{r},{r} 0 0,1 {x1 - r:.2f},{y1:.2f}H{x0 + r:.2f}A{r},{r} 0 0,1 {x0:.2f},{y1 - r:.2f}"
            f"V{y0 + r:.2f}A{r},{r} 0 0,1 {x0 + r:.2f},{y0:.2f}Z")
def bar(x0, x1, y, h, color, fa=1.0):
    add(rrect(x0, y, x1, y + h, h / 2), color, fa)

# --- the ring at the top: white disc, purple ring, white ring, purple centre
cx, cy = u(512), u(383)
add(circle(cx, cy, 135 * S), WHITE)
add(circle(cx, cy, 80 * S), PURPLE)
add(circle(cx, cy, 62 * S), WHITE)
add(circle(cx, cy, 48 * S), PURPLE)

# --- ghost cards behind (light purple, see-through)
add(rrect(u(358), u(563), u(667), u(690), 1.6), WHITE, 0.28)
add(rrect(u(332), u(588), u(692), u(705), 1.6), WHITE, 0.22)

# --- front cards: big lower-right card, then the bus card on top of it
SW = 0.55
add(rrect(u(358), u(622), u(717), u(770), 1.5), PURPLE, 1.0, WHITE, SW)
add(rrect(u(305), u(607), u(530), u(693), 1.5), PURPLE, 1.0, WHITE, SW)

# bus pictogram (white) in the bus card
bx0, by0, bx1, by1 = u(335), u(636), u(373), u(672)
add(rrect(bx0, by0, bx1, by1, 0.6), WHITE)
add(rrect(bx0 + 0.45, by0 + 0.55, bx1 - 0.45, by0 + 1.9, 0.2), PURPLE)          # windscreen
add(circle(bx0 + 0.85, by1 - 0.8, 0.32), PURPLE)                                    # lights
add(circle(bx1 - 0.85, by1 - 0.8, 0.32), PURPLE)
add(rrect(bx0 + 0.35, by1 - 0.1, bx0 + 1.0, by1 + 0.75, 0.2), WHITE)               # wheels
add(rrect(bx1 - 1.0, by1 - 0.1, bx1 - 0.35, by1 + 0.75, 0.2), WHITE)

# bus card text lines
bar(u(392), u(500), u(638), 12 * S, WHITE)
bar(u(392), u(466), u(662), 10 * S, MUTE)

# clock icon + "12:45" (stroked digits)
ccx, ccy, cr = u(582), u(661), 14 * S
add(circle(ccx, ccy, cr), None, 1.0, WHITE, 0.35)
add(f"M{ccx:.2f},{ccy - cr*0.6:.2f}V{ccy:.2f}L{ccx + cr*0.5:.2f},{ccy + cr*0.3:.2f}", None, 1.0, WHITE, 0.32)

def digits(text, x, y, h, color, sw):
    """Very simple stroked glyphs, h = cap height, x/y = top-left. Returns the end x."""
    w = h * 0.55; gap = h * 0.22
    for ch in text:
        p = None; adv = w
        if ch == "1":
            p = f"M{x + w*0.25:.2f},{y + h*0.2:.2f}L{x + w*0.6:.2f},{y:.2f}V{y + h:.2f}"
        elif ch == "2":
            p = (f"M{x:.2f},{y + h*0.25:.2f}Q{x:.2f},{y:.2f} {x + w/2:.2f},{y:.2f}Q{x + w:.2f},{y:.2f} {x + w:.2f},{y + h*0.28:.2f}"
                 f"Q{x + w:.2f},{y + h*0.5:.2f} {x:.2f},{y + h:.2f}H{x + w:.2f}")
        elif ch == "4":
            p = f"M{x + w*0.7:.2f},{y + h:.2f}V{y:.2f}L{x:.2f},{y + h*0.68:.2f}H{x + w:.2f}"
        elif ch == "5":
            p = (f"M{x + w:.2f},{y:.2f}H{x + w*0.08:.2f}L{x:.2f},{y + h*0.45:.2f}Q{x + w*0.35:.2f},{y + h*0.36:.2f} {x + w*0.6:.2f},{y + h*0.38:.2f}"
                 f"Q{x + w:.2f},{y + h*0.45:.2f} {x + w:.2f},{y + h*0.7:.2f}Q{x + w:.2f},{y + h:.2f} {x + w/2:.2f},{y + h:.2f}Q{x + w*0.1:.2f},{y + h:.2f} {x:.2f},{y + h*0.82:.2f}")
        elif ch == ":":
            adv = h * 0.2
            add(circle(x + adv/2, y + h*0.3, sw*0.6), color); add(circle(x + adv/2, y + h*0.8, sw*0.6), color)
        elif ch == "m":
            mh = h * 0.68; adv = w * 1.5
            p = (f"M{x:.2f},{y + h:.2f}V{y + h - mh*0.55:.2f}Q{x:.2f},{y + h - mh:.2f} {x + adv/4:.2f},{y + h - mh:.2f}Q{x + adv/2:.2f},{y + h - mh:.2f} {x + adv/2:.2f},{y + h - mh*0.55:.2f}V{y + h:.2f}"
                 f"M{x + adv/2:.2f},{y + h - mh*0.55:.2f}Q{x + adv/2:.2f},{y + h - mh:.2f} {x + adv*0.75:.2f},{y + h - mh:.2f}Q{x + adv:.2f},{y + h - mh:.2f} {x + adv:.2f},{y + h - mh*0.55:.2f}V{y + h:.2f}"
                 f"M{x:.2f},{y + h - mh*0.55:.2f}V{y + h - mh:.2f}")
        elif ch == "i":
            adv = h * 0.12
            p = f"M{x:.2f},{y + h*0.36:.2f}V{y + h:.2f}"
            add(circle(x, y + h*0.08, sw*0.6), color)
        elif ch == "n":
            mh = h * 0.68; adv = w * 0.9
            p = (f"M{x:.2f},{y + h:.2f}V{y + h - mh:.2f}M{x:.2f},{y + h - mh*0.55:.2f}Q{x:.2f},{y + h - mh:.2f} {x + adv/2:.2f},{y + h - mh:.2f}Q{x + adv:.2f},{y + h - mh:.2f} {x + adv:.2f},{y + h - mh*0.55:.2f}V{y + h:.2f}")
        elif ch == " ":
            adv = h * 0.25
        if p: add(p, None, 1.0, color, sw)
        x += adv + gap
    return x

digits("12:45", u(600), u(649), 25 * S, WHITE, 0.4)

# tram row: yellow disc with a purple tram, yellow + muted bars, "5 min" in yellow
tx, ty, tr = u(410), u(728), 22 * S
add(circle(tx, ty, tr), YELLOW)
add(rrect(tx - 0.8, ty - 0.95, tx + 0.8, ty + 0.9, 0.3), PURPLE)                    # tram body
add(rrect(tx - 0.5, ty - 0.65, tx + 0.5, ty - 0.1, 0.12), YELLOW)                   # window
add(f"M{tx - 0.45:.2f},{ty - 1.45:.2f}H{tx + 0.45:.2f}M{tx:.2f},{ty - 1.45:.2f}V{ty - 0.95:.2f}", None, 1.0, PURPLE, 0.22)  # pantograph
add(f"M{tx - 0.55:.2f},{ty + 0.9:.2f}L{tx - 0.85:.2f},{ty + 1.45:.2f}M{tx + 0.55:.2f},{ty + 0.9:.2f}L{tx + 0.85:.2f},{ty + 1.45:.2f}", None, 1.0, PURPLE, 0.22)
bar(u(455), u(566), u(712), 11 * S, YELLOW)
bar(u(455), u(531), u(737), 9 * S, MUTE)
digits("5 min", u(611), u(714), 24 * S, YELLOW, 0.42)

# --- write VectorDrawable and SVG
def vd():
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<!-- App icon foreground (adaptive icon, 108x108; the background is @color/ic_bg, BKK purple).',
           '     A ring above a stack of departure cards: a bus row with a clock time, a tram row with "5 min".',
           '     Generated by tools/make_icon.py. -->',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           '    android:width="108dp" android:height="108dp"',
           '    android:viewportWidth="108" android:viewportHeight="108">']
    for d, fill, fa, stroke, sw in els:
        a = [f'android:pathData="{d}"']
        if fill: a.append(f'android:fillColor="{fill}"')
        if fill and fa < 1: a.append(f'android:fillAlpha="{fa}"')
        if stroke:
            a += [f'android:strokeColor="{stroke}"', f'android:strokeWidth="{sw}"',
                  'android:strokeLineCap="round"', 'android:strokeLineJoin="round"']
        out.append("    <path " + "\n        ".join(a) + " />")
    out.append("</vector>")
    return "\n".join(out) + "\n"

def svg(size, mask):
    body = []
    for d, fill, fa, stroke, sw in els:
        body.append(f'<path d="{d}" fill="{fill or "none"}" fill-opacity="{fa}" '
                    + (f'stroke="{stroke}" stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round"' if stroke else "") + "/>")
    clip = '<clipPath id="m"><circle cx="54" cy="54" r="36"/></clipPath>' if mask == "circle" else \
           '<clipPath id="m"><rect x="18" y="18" width="72" height="72" rx="16"/></clipPath>'
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="18 18 72 72">'
            f'<defs>{clip}</defs><g clip-path="url(#m)"><rect x="0" y="0" width="108" height="108" fill="{PURPLE}"/>'
            + "".join(body) + "</g></svg>")

outdir = sys.argv[1]
open(os.path.join(outdir, "ic_launcher_foreground.xml"), "w", encoding="utf-8", newline="\n").write(vd())
html = ('<html><body style="margin:0;background:#e6e6e6;display:flex;gap:24px;align-items:center;padding:20px">'
        + svg(512, "square") + svg(192, "circle") + svg(96, "square") + svg(48, "circle") + "</body></html>")
open(os.path.join(outdir, "preview.html"), "w", encoding="utf-8").write(html)
print(len(els), "shapes")
