"""Pictures for the first-run guide's steps, in the style of the Play Store graphics.

    python tools/make_guide_art.py          (from android/; needs Pillow and Edge or Chrome)

Writes ob_img_*.webp (1280x720) to res/drawable-nodpi (Hungarian, the default) and, where there is
text in them, res/drawable-en-nodpi (English). ob_how_*.webp (400x400) are the small pictures of the
widget step's how-to; they have no words in them, so one set does for both languages.
"""
from make_store_art import GRADIENT, ICON, ROOT, ROW_CSS, draw, glyph, paths, row, widgets

RES = ROOT / "app/src/main/res"
YELLOW, RED, BLUE, GREEN, INK = "#FFD800", "#E41F18", "#009EE3", "#4CA22F", "#1E1E1E"
LIVE = "#98C421"

BASE = f"""<style>
  body{{width:1280px;height:720px;background:{GRADIENT};color:#fff;font-family:"Segoe UI",sans-serif;position:relative;display:grid;place-items:center}}
  {ROW_CSS}
  .rows{{margin:0}}
  .chip{{display:grid;place-items:center;font-weight:700;position:relative}}
  .tick{{position:absolute;right:-20px;top:-20px;width:56px;height:56px;border-radius:50%;background:{LIVE};display:grid;place-items:center;border:6px solid #54156a}}
  .card{{background:{INK};border-radius:40px;box-shadow:0 14px 40px #0006}}
</style>"""


def chip(text, bg, fg="#fff", w=190, h=130, size=72, round_=False, on=False):
    tick = f'<span class="tick">{glyph("ic_check", INK, 38)}</span>' if on else ""
    return (f'<div class="chip" style="width:{w}px;height:{h}px;font-size:{size}px;background:{bg};color:{fg};'
            f'border-radius:{h if round_ else 22}px">{text}{tick}</div>')


def welcome(unit):
    return BASE + f'<div class="rows" style="zoom:1.7">{widgets(unit)}</div>'


def lines(every):
    """Adding a stop: a line's stops one way, one ticked, and another line from there"""
    def stop(name, on=False, more=""):
        box = (f'<span style="width:60px;height:60px;border-radius:14px;flex:none;display:grid;place-items:center;'
               + (f'background:{LIVE}">{glyph("ic_check", INK, 48)}' if on else 'box-sizing:border-box;border:6px solid #8b8e94">') + "</span>")
        return (f'<div style="display:flex;align-items:center;gap:32px;font-size:50px;height:104px;{"font-weight:700" if on else "color:#c6c6c6"}">'
                f'{box}<span style="flex:1">{name}</span>{more}</div>')
    return BASE + (f'<div class="card" style="width:1080px;padding:44px 56px 40px;box-sizing:border-box;display:grid;gap:14px">'
                   f'<div style="display:flex;align-items:center;gap:36px;font-size:50px;font-weight:600;margin-bottom:12px">{chip("6", YELLOW, INK, 140, 104, 64)}→ Móricz Zsigmond körtér</div>'
                   + stop(every) + stop("Oktogon")
                   + stop("Blaha Lujza tér", True, f'<b style="font-size:60px;color:{LIVE}">+</b>' + chip("4", YELLOW, INK, 140, 104, 64, on=True)) + f"</div><style>.tick{{border-color:{INK}}}</style>")


def stops(unit):
    """The walk to each stop, on its card"""
    def card(chips, name, mins):
        return (f'<div class="card" style="width:1080px;padding:40px 52px;box-sizing:border-box;display:flex;align-items:center;gap:20px">{chips}'
                f'<span style="flex:1;font-size:52px;font-weight:600;padding-left:20px">{name}</span>'
                f'<span style="display:flex;align-items:center;font-weight:700;font-size:58px;color:{LIVE}">{glyph("ic_walk", LIVE, 72)}{mins} {unit}</span></div>')
    small = lambda t, bg, fg="#fff": chip(t, bg, fg, 120, 96, 56)
    return BASE + ('<div style="display:grid;gap:40px">'
                   + card(small("4", YELLOW, INK) + small("6", YELLOW, INK), "Blaha Lujza tér", 7)
                   + card(small("75", RED), "Hősök tere", 4) + "</div>")


def location(unit):
    pin = (f'<svg viewBox="0 0 24 24" width="190" height="190"><path fill="#fff" d="M12,2C8.13,2 5,5.13 5,9c0,5.25 7,13 7,13s7,-7.75 7,-13C19,5.13 15.87,2 12,2z"/>'
           f'<circle cx="12" cy="9" r="3" fill="#54156a"/></svg>')
    def stop(x, y, name, near):
        color = LIVE if near else "#a58bb0"
        return (f'<div style="position:absolute;left:{x}px;top:{y}px;transform:translate(-50%,0);display:flex;flex-direction:column;align-items:center;font-size:44px;'
                f'font-weight:{700 if near else 400};color:{"#fff" if near else "#cdb9d6"};white-space:nowrap">'
                f'<div style="width:{76 if near else 56}px;height:{76 if near else 56}px;margin:{"0 auto 10px" if near else "10px auto 0"};border-radius:50%;background:#54156a;border:14px solid {color};box-sizing:border-box;order:{0 if near else 1}"></div><span>{name}</span></div>')
    return BASE + (f'''<svg style="position:absolute;inset:0" width="1280" height="720" fill="none" stroke-linecap="round">
        <circle cx="560" cy="420" r="150" fill="#fff" fill-opacity=".08"/><circle cx="560" cy="420" r="80" fill="#fff" fill-opacity=".12"/>
        <path d="M590 410 L880 262" stroke="{LIVE}" stroke-width="12" stroke-dasharray="2 28"/>
        <path d="M530 410 L240 208" stroke="#a58bb0" stroke-width="8" stroke-dasharray="2 24"/></svg>
      <div style="position:absolute;left:465px;top:246px">{pin}</div>'''
                   + stop(925, 205, "Oktogon", True) + stop(215, 82, "Blaha Lujza tér", False)
                   + f'<div class="card" style="position:absolute;left:790px;top:400px;padding:16px 36px 16px 24px;font-size:52px;font-weight:700;color:{LIVE};display:flex;align-items:center">{glyph("ic_walk", LIVE, 64)}~4 {unit}</div>')


def widget(unit):
    icons = "".join(f'<span style="height:96px;width:96px;border-radius:28px;background:#fff;opacity:{o}"></span>' for o in (.32, .22, .32, .22))
    return BASE + (f'''<div style="position:absolute;left:270px;top:56px;width:740px;height:800px;box-sizing:border-box;border:16px solid #17051d;border-radius:84px;background:linear-gradient(160deg,#8d5aa3,#4d2a86);padding:76px 36px">
      <div style="position:absolute;left:50%;top:22px;width:26px;height:26px;margin-left:-13px;border-radius:50%;background:#17051d"></div>
      <div style="display:flex;justify-content:space-around;margin-bottom:44px">{icons}</div>
      <div class="rows" style="zoom:1.2;width:auto">{row("75", RED, "#fff", "8px", "Jászai Mari tér", 9, 5, unit, True)}
        <div style="height:110px;border:4px dashed #ffffffb0;border-radius:26px;display:grid;place-items:center">{glyph("ic_add", "#fff", 64)}</div></div>
      <div style="display:flex;justify-content:space-around;margin-top:44px">{icons}</div></div>''')


# --- the widget how-to: small square pictures of a home screen, no words

TOUCH = ("M9,11.24V7.5C9,6.12 10.12,5 11.5,5S14,6.12 14,7.5v3.74c1.21,-0.81 2,-2.18 2,-3.74C16,5.01 13.99,3 11.5,3S7,5.01 7,7.5"
         "C7,9.06 7.79,10.43 9,11.24zM18.84,15.87l-4.54,-2.26c-0.17,-0.07 -0.35,-0.11 -0.54,-0.11H13v-6C13,6.67 12.33,6 11.5,6"
         "S10,6.67 10,7.5v10.74l-3.43,-0.72c-0.08,-0.01 -0.15,-0.03 -0.24,-0.03c-0.31,0 -0.59,0.13 -0.79,0.33l-0.79,0.8l4.94,4.94"
         "C9.96,23.83 10.34,24 10.75,24h6.79c0.75,0 1.33,-0.55 1.44,-1.28l0.75,-5.27c0.01,-0.07 0.02,-0.14 0.02,-0.2"
         "C19.75,16.63 19.37,16.09 18.84,15.87z")


def box(x, y, w, h, rad, fill, extra=""):
    return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rad}" fill="{fill}" {extra}/>'


def at(x, y, size, inner):
    """A 24x24 icon at x, y"""
    return f'<g transform="translate({x} {y}) scale({size / 24})">{inner}</g>'


def finger(x, y, size=150):
    """A pressing finger whose tip is at x, y"""
    k = size / 24
    return at(x - 11.5 * k, y - 7.5 * k, size, f'<path d="{TOUCH}" fill="#fff" stroke="#2b0737" stroke-width=".7" paint-order="stroke"/>')


def mini(x, y, badge, bg, fg="#fff", w=320):
    """A one-row widget without words: badge, the time to leave and the destination as bars, and the reminder button"""
    return (box(x, y, w, 84, 24, "#3B0A4B", 'stroke="#ffffff50" stroke-width="2"') + box(x + 16, y + 18, 66, 48, 24 if badge.startswith("M") else 9, bg)
            + f'<text x="{x + 49}" y="{y + 53}" text-anchor="middle" font-size="30" font-weight="700" fill="{fg}">{badge}</text>'
            + box(x + 100, y + 22, 128, 18, 9, "#fff") + box(x + 100, y + 51, 84, 11, 5, "#e9d3f1") + box(x + 192, y + 51, 36, 11, 5, LIVE)
            + f'<circle cx="{x + w - 41}" cy="{y + 42}" r="23" fill="none" stroke="{LIVE}" stroke-width="3"/>' + at(x + w - 54, y + 29, 26, paths("ic_bell_outline", "#fff")))


def apps(y):
    return "".join(box(40 + i * 88, y, 56, 56, 17, "#fff", f'fill-opacity="{o}"') for i, o in enumerate((.34, .22, .34, .22)))


def square(inner):
    return (f'<svg width="400" height="400" viewBox="0 0 400 400" font-family="Segoe UI"><defs><linearGradient id="g" x2="1" y2="1">'
            f'<stop stop-color="#7d4a94"/><stop offset="1" stop-color="#48267c"/></linearGradient></defs>{box(0, 0, 400, 400, 0, "url(#g)")}{inner}</svg>')


def how_tos():
    rings = lambda x, y: "".join(f'<circle cx="{x}" cy="{y}" r="{q}" fill="#fff" fill-opacity=".16"/>' for q in (88, 56))
    squares = lambda x, y, c: "".join(box(x + a, y + b, 26, 26, 6, c) for a, b in ((0, 0), (34, 0), (0, 34), (34, 34)))
    menu = "".join(box(30 + i * 118, 130, 104, 128, 24, LIVE if i == 1 else "#ffffff2e") for i in range(3))
    dots = '<path d="M205 176V258" stroke="#fff" stroke-width="9" stroke-dasharray="1 20" stroke-linecap="round"/><path d="M183 246l22 24 22-24" stroke="#fff" stroke-width="9" fill="none" stroke-linecap="round" stroke-linejoin="round"/>'
    # a stop to a row, the last one "always the nearest"
    def stop_row(y, badges, w):
        return (box(38, y, 324, 78, 20, "#ffffff1f")
                + "".join(box(52 + k * 62, y + 17, 54, 44, 9, bg) + f'<text x="{79 + k * 62}" y="{y + 49}" text-anchor="middle" font-size="28" font-weight="700" fill="{fg}">{n}</text>'
                          for k, (n, bg, fg) in enumerate(badges)) + box(66 + max(1, len(badges)) * 62, y + 32, w, 14, 7, "#c6c6c6"))
    pin = f'<path fill="{LIVE}" d="M12,2C8.13,2 5,5.13 5,9c0,5.25 7,13 7,13s7,-7.75 7,-13C19,5.13 15.87,2 12,2z"/><circle cx="12" cy="9" r="3" fill="{INK}"/>'
    pick = (stop_row(62, (), 170) + at(55, 77, 48, pin) + stop_row(152, (("4", YELLOW, INK), ("6", YELLOW, INK)), 130)
            + stop_row(242, (("75", RED, "#fff"),), 150))
    icon = ICON.replace('width="100%" height="100%"', 'x="58" y="58" width="92" height="92"')
    return {
        # 1 long-press an empty spot, 2 "Widgets" in the menu, 3 drag OnTime's widget out, 4 choose a stop (or the nearest)
        "press": apps(36) + rings(200, 205) + finger(200, 205),
        "menu": menu + box(56, 168, 52, 52, 12, "none", 'stroke="#fff" stroke-width="8"') + squares(170, 164, INK)
                + '<circle cx="318" cy="194" r="24" fill="none" stroke="#fff" stroke-width="8"/>' + finger(210, 250, 130),
        "drag": box(30, 34, 340, 138, 30, "#ffffff2e") + f'<clipPath id="c"><rect x="58" y="58" width="92" height="92" rx="24"/></clipPath><g clip-path="url(#c)">{icon}</g>' + box(172, 82, 150, 16, 8, "#fff") + box(172, 114, 96, 12, 6, "#ffffff90")
                + dots + mini(40, 284, "75", RED),
        "line": box(20, 40, 360, 302, 34, INK) + pick
                + f'<rect x="38" y="152" width="324" height="78" rx="20" fill="none" stroke="{LIVE}" stroke-width="7"/>' + finger(290, 212, 120),
        # the two highlights: several widgets, and changing one's stop
        "many": mini(40, 48, "6", YELLOW, INK) + mini(40, 158, "75", RED) + mini(40, 268, "M4", GREEN),
        "change": f'<rect x="32" y="182" width="336" height="100" rx="29" fill="none" stroke="#fff" stroke-width="5"/>' + mini(40, 190, "75", RED)
                  + f'<circle cx="318" cy="118" r="44" fill="{LIVE}"/>' + at(292, 92, 52, paths("ic_edit", INK)) + finger(190, 250, 140),
    }


def job(name, html, english=False):
    folder = RES / ("drawable-en-nodpi" if english else "drawable-nodpi")
    folder.mkdir(exist_ok=True)
    return html, 1280, 720, folder / f"ob_img_{name}.webp", "RGB"


if __name__ == "__main__":
    jobs = [job("lines", lines("Az összes megálló")), job("lines", lines("Every stop"), english=True)]
    jobs += [(square(h), 400, 400, RES / f"drawable-nodpi/ob_how_{n}.webp", "RGB") for n, h in how_tos().items()]
    for name, f in dict(welcome=welcome, stops=stops, location=location, widget=widget).items():
        jobs += [job(name, f("perc")), job(name, f("min"), english=True)]
    draw(jobs)
