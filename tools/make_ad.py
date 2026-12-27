"""Pictures to post on LinkedIn (1080x1350, the tallest a feed shows in full): a headline picture and
five on how to use the app, which also work together as a carousel.

    python tools/make_ad.py          (from android/; needs Pillow and Edge or Chrome)

Writes docs/store/linkedin-{hu,en}.png and linkedin-{hu,en}-1.png to -5.png, in the style of the
guide's pictures, and overview-en.png: the headline picture and the third one side by side, for the README.
"""
from html import escape

from make_store_art import GRADIENT, ICON, OUT, ROW_CSS, draw, glyph, row

YELLOW, RED, GREEN, INK, LIVE = "#FFD800", "#E41F18", "#4CA22F", "#1E1E1E", "#98C421"


FOOT_CSS = '''.foot{position:absolute;left:0;right:0;bottom:0;height:170px;background:#26052f;display:flex;align-items:center;gap:28px;padding:0 72px}
      .foot .icon{width:112px;height:112px;border-radius:28px;overflow:hidden;flex:none;border:2px solid #ffffff40}
      .foot b{font-size:54px;line-height:1.1;display:block} .foot span{font-size:27px;color:#eadcf0}
      .foot small{margin:0 0 0 auto;font-size:20px;line-height:1.4;color:#c9b3d2;text-align:right;display:block;white-space:nowrap}'''


def foot(t):
    """The strip with the app's name"""
    return f'''<div class="foot"><div class="icon">{ICON}</div><div><b>OnTime</b><span>{t["what"]}</span></div><small>{t["free"]}</small></div>'''


def frame(t, title, sub, body, css="", step=None):
    """The purple page with a headline on top and the app's name at the bottom"""
    badge = f'<div class="step">{step}</div>' if step else ""
    if step:
        css += "\n      .sub{text-wrap:balance}"
    return f'''<style>
      body{{width:1080px;height:1350px;background:{GRADIENT};color:#fff;font-family:"Segoe UI",sans-serif;position:relative}}
      h1{{position:absolute;left:72px;top:58px;margin:0;font-size:104px;line-height:1.02;letter-spacing:-3px;font-weight:700}}
      .sub{{position:absolute;left:76px;top:298px;width:900px;margin:0;font-size:37px;line-height:1.35;color:#eadcf0}}
      {FOOT_CSS}
      .step{{position:absolute;right:72px;top:72px;width:112px;height:112px;border-radius:50%;background:{LIVE};color:{INK};font-size:68px;font-weight:700;display:grid;place-items:center}}
      .card{{position:absolute;left:72px;right:72px;box-sizing:border-box;background:{INK};border-radius:48px;box-shadow:0 24px 80px #0007}}
      {css}
    </style>
    <h1>{title}</h1><p class="sub">{sub}</p>{badge}
    {body}
    {foot(t)}'''


def ad(t):
    rows = (row("75", RED, "#fff", "8px", "Jászai Mari tér", 6, t["now"], t["unit"], True)
            + row("6", YELLOW, INK, "8px", "Móricz Zsigmond körtér", 9, 5, t["unit"], False)
            + row("M4", GREEN, "#fff", "50px", "Kelenföld vasútállomás", 12, 4, t["unit"], False))
    css = f'''
      {ROW_CSS}
      .rows{{width:auto;margin:0;zoom:1.28;gap:14px}}
      .phone{{position:absolute;left:130px;top:430px;width:820px;height:1000px;box-sizing:border-box;border:18px solid #17051d;border-radius:92px;
              background:linear-gradient(160deg,#8d5aa3,#4d2a86);padding:26px 30px;box-shadow:0 24px 80px #0007}}
      .bar{{display:flex;justify-content:space-between;align-items:center;font-size:27px;font-weight:600;padding:0 34px;height:38px}}
      .bar i{{width:28px;height:28px;border-radius:50%;background:#17051d}}
      .note{{position:absolute;left:64px;top:532px;width:952px;box-sizing:border-box;background:#fff;color:{INK};border-radius:38px;padding:24px 32px;
             display:flex;align-items:center;gap:26px;box-shadow:0 18px 50px #0008}}
      .note b{{display:block;font-size:42px;line-height:1.2}} .note span{{font-size:28px;color:#5e6167}}
'''
    return frame(t, t["title"], t["sub"], f'''
    <div class="phone"><div class="bar"><span>17:36</span><i></i><span>5G</span></div>
      <div style="height:178px"></div><div class="rows">{rows}</div></div>
    <div class="note"><div style="width:88px;height:88px;border-radius:50%;background:{LIVE};display:grid;place-items:center;flex:none">{glyph("ic_walk", INK, 62)}</div>
      <div><b>{t["leave"]}</b><span>{t["text"]}</span></div></div>
''', css)


def pick_lines(t):
    """1: the line picker: every line in its color, the chosen ones ticked"""
    def chip(text, bg, fg="#fff", on=False, round_=False):
        ring = f"box-shadow:inset 0 0 0 7px #fff" if on else ("box-shadow:inset 0 0 0 3px #a4a4a4" if bg == "#000" else "")
        tick = f'<span class="tick">{glyph("ic_check", INK, 40)}</span>' if on else ""
        return (f'<div style="position:relative"><div class="chip" style="background:{bg};color:{fg};{ring};opacity:{1 if on else .75}">{text}</div>{tick}</div>')
    B = "#009EE3"
    groups = [(t["g"][0], [chip("M1", YELLOW, INK), chip("M2", RED), chip("M3", "#005CA5"), chip("M4", GREEN, on=True)]),
              (t["g"][1], [chip("4", YELLOW, INK), chip("6", YELLOW, INK, on=True), chip("47", YELLOW, INK), chip("49", YELLOW, INK)]),
              (t["g"][2], [chip("70", RED), chip("75", RED, on=True), chip("7", B), chip("105", B)]),
              (t["g"][3], [chip("907", "#000"), chip("914", "#000"), chip("950", "#000"), chip("979", "#000")])]
    css = f'''.chip{{height:88px;border-radius:20px;display:grid;place-items:center;font-size:46px;font-weight:700}}
      .tick{{position:absolute;right:-14px;top:-14px;width:50px;height:50px;border-radius:50%;background:{LIVE};display:grid;place-items:center}}
      .g{{font-size:29px;font-weight:600;color:#c6c6c6;margin:0 0 12px}} .l{{display:grid;grid-template-columns:repeat(4,1fr);gap:26px;margin-bottom:26px}}'''
    html = "".join(f'<p class="g">{n}</p><div class="l">{"".join(c)}</div>' for n, c in groups)
    return frame(t, t["t1"], t["s1"], f'<div class="card" style="top:458px;padding:36px 48px 12px">{html}</div>', css, 1)


def set_stops(t):
    """2: where you board: the whole line or single stops, the walk there, and other lines that go the same way"""
    def stop(name, mins=None, on=True):
        box = (f'<i style="background:{LIVE}">{glyph("ic_check", INK, 44)}</i>' if on else '<i style="box-shadow:inset 0 0 0 6px #8b8e94"></i>')
        walk = f'<em>{glyph("ic_walk", LIVE, 52)}{mins} {t["unit"]}</em>' if mins else ""
        return f'<div class="s">{box}<span>{name}</span>{walk}</div>'
    css = f'''.s{{display:flex;align-items:center;gap:28px;padding:19px 0;border-top:2px solid #ffffff1f}}
      .s i{{width:56px;height:56px;border-radius:13px;display:grid;place-items:center;flex:none}} .s span{{flex:1;font-size:42px;font-weight:600;line-height:1.2}}
      .s em{{font-style:normal;font-weight:700;font-size:42px;color:{LIVE};display:flex;align-items:center;white-space:nowrap}}
      .n{{background:{YELLOW};color:{INK};border-radius:18px;font-weight:700;display:grid;place-items:center;flex:none;position:relative}}
      .n span{{position:absolute;right:-14px;top:-14px;width:46px;height:46px;border-radius:50%;background:{LIVE};display:grid;place-items:center}}
      .tip{{position:absolute;left:72px;right:72px;top:1064px;display:flex;align-items:center;gap:26px;font-size:31px;line-height:1.35;color:#eadcf0}}'''
    html = (f'<div style="display:flex;align-items:center;gap:28px;padding:30px 0 24px;font-size:40px;font-weight:600"><b class="n" style="width:120px;height:86px;font-size:54px">6</b>'
            f'→ Móricz Zsigmond körtér</div>'
            + stop(t["all"]) + stop("Oktogon", 4) + stop("Blaha Lujza tér", 7)
            + f'<div class="s" style="padding:26px 0 28px;font-size:34px;color:#c6c6c6"><div style="flex:1">{t["too"]}</div>'
              f'<b class="n" style="width:112px;height:80px;font-size:48px;box-shadow:inset 0 0 0 6px #fff">4<span>{glyph("ic_check", INK, 36)}</span></b></div>')
    pin = ('<svg viewBox="0 0 24 24" width="80" height="80" style="flex:none"><path fill="#fff" d="M12,2C8.13,2 5,5.13 5,9c0,5.25 7,13 7,13s7,-7.75 7,-13C19,5.13 15.87,2 12,2z"/>'
           '<circle cx="12" cy="9" r="3" fill="#54156a"/></svg>')
    return frame(t, t["t2"], t["s2"], f'<div class="card" style="top:438px;padding:0 48px">{html}</div><div class="tip">{pin}<div>{t["tip2"]}</div></div>', css, 2)


def read_widget(t, top=396):
    """3: a larger widget with the stops on the line, and what each part means"""
    css = f'''u{{text-decoration:none;width:52px;height:52px;border-radius:50%;background:#fff;color:#4C0E5F;font-size:32px;font-weight:700;display:grid;place-items:center;flex:none;line-height:1}}
      .w{{top:{top}px;height:424px}}
      .r{{position:absolute;left:40px;right:40px;top:26px;height:140px;display:flex;align-items:center;gap:34px}}
      .r b{{width:148px;height:112px;border-radius:18px;background:{RED};font-size:68px;display:grid;place-items:center;flex:none}}
      .t{{display:flex;align-items:center;gap:16px;font-size:68px;font-weight:700;color:{LIVE};line-height:1.2;white-space:nowrap}} .t i{{width:24px;height:24px;border-radius:50%;background:{LIVE}}}
      .t small{{font-size:46px;color:#fff;display:flex;align-items:center;margin:0 0 0 8px}}
      .mark{{position:absolute;transform:translate(-50%,-50%);box-shadow:0 4px 16px #0008}}
      .stops{{position:absolute;left:94px;top:238px}} .stops:before{{content:"";position:absolute;left:17px;top:0;bottom:0;width:7px;background:{RED}}}
      .stops div{{position:relative;height:56px;display:flex;align-items:center;gap:30px;font-size:32px;color:#c6c6c6}} .stops strong{{color:#fff;font-size:38px}}
      .stops i{{width:26px;height:26px;margin:0 7px;box-sizing:border-box;border-radius:50%;background:#fff;border:7px solid {RED}}}
      .stops i.me{{width:40px;height:40px;margin:0;background:{RED};border:0}}
      .list{{position:absolute;left:84px;right:72px;top:{top + 424 + 26}px;display:grid;gap:12px}} .list div{{display:flex;align-items:center;gap:26px;font-size:33px;line-height:1.25}}'''
    mark = lambda k, x, y: f'<u class="mark" style="left:{x}px;top:{y}px">{k}</u>'
    html = (f'<div class="card w"><div class="r"><b>75</b><div style="flex:1"><div style="font-size:38px;color:#c6c6c6">→ Jászai Mari tér</div>'
            f'<div class="t"><i></i>9 {t["unit"]}<small>({glyph("ic_walk", "#fff", 48)}5 {t["unit"]})</small></div></div>{glyph("ic_bell", "#fff", 70)}</div>'
            f'<div class="stops"><div><i></i>Benczúr utca</div><div><i class="me"></i><strong>Hősök tere M</strong></div><div><i></i>Vágány utca / Dózsa György út</div></div></div>'
            + "".join(mark(k + 1, x, top + 200) for k, x in enumerate((306, 430, 680, 933))) + mark(5, 526, top + 322)
            + '<div class="list">' + "".join(f'<div><u>{i + 1}</u><span>{x}</span></div>' for i, x in enumerate(t["parts"])) + "</div>")
    return frame(t, t["t3"], t["s3"], html, css, 3)


def go_home(t):
    """4: the place buttons, and the route after a tap on one"""
    DOTS = "#A4A4A4"
    def place(icon, name, size, tapped=False):
        ring = f"box-shadow:0 0 0 9px {LIVE},0 10px 30px #0006" if tapped else "box-shadow:0 10px 30px #0006"
        return f'<div class="p"><div class="o" style="{ring}"><div>{glyph(icon, "#fff", size)}</div></div><b>{name}</b></div>'
    css = f'''h1{{font-size:96px;line-height:1.1}}
      .ps{{position:absolute;left:72px;right:72px;top:430px;height:206px;border-radius:48px;background:linear-gradient(160deg,#8d5aa3,#4d2a86);display:flex;align-items:center;justify-content:space-around;box-shadow:0 18px 50px #0006}}
      .p{{width:240px;display:flex;flex-direction:column;align-items:center;gap:12px}}
      .p .o{{width:122px;height:122px;border-radius:50%;background:#4C0E5F;display:grid;place-items:center}}
      .p .o div{{width:102px;height:102px;box-sizing:border-box;border-radius:50%;border:9px solid #fff;display:grid;place-items:center}}
      .p b{{font-size:34px;line-height:1.1;font-weight:600;text-shadow:0 2px 6px #0009}}
      .v{{position:relative;display:flex}} .v time{{width:130px;font-size:40px;font-weight:700;line-height:52px}} .v .m{{width:64px;position:relative;flex:none}}
      .v .m svg,.v .m u{{position:absolute;left:0;right:0;margin:auto;z-index:1}} .v .m u{{top:8px;width:36px;height:36px;box-sizing:border-box;border-radius:50%;background:#fff;border:9px solid {RED}}}
      .v .l{{position:absolute;left:0;right:0;margin:auto;width:13px;top:26px;bottom:-26px;background:{RED}}}
      .v .d{{position:absolute;left:0;right:0;margin:auto;width:10px;top:57px;height:51px;background:radial-gradient(circle,{DOTS} 0 4.4px,transparent 5px) 0 0/10px 17px repeat-y}}
      .v .c{{flex:1;padding-left:22px;font-size:40px;font-weight:700;line-height:52px}} .v .c p{{margin:4px 0 0;font-size:31px;line-height:42px;font-weight:400;color:#c6c6c6}}'''
    def point(time, mark, rail, name, more, height):
        return f'<div class="v" style="height:{height}px"><time>{time}</time><div class="m">{rail}{mark}</div><div class="c">{name}{more}</div></div>'
    walk = lambda m: f'<p>{t["walk"].format(m)}</p>'
    ride = (f'<p style="display:flex;align-items:center;gap:18px;color:#fff"><b style="background:{RED};border-radius:12px;padding:2px 16px 5px">M2</b>→ Örs vezér tere</p>'
            f'<p>{t["ride"]}</p>')
    route = (point("17:36", glyph("ic_walk", "#fff", 54), '<i class="d"></i>', t["here"], walk(4), 112)
             + point("17:40", "<u></u>", '<i class="l"></i>', "Blaha Lujza tér", ride, 164)
             + point("17:47", "<u></u>", '<i class="d"></i>', "Örs vezér tere", walk(3), 112)
             + point("17:50", glyph("ic_home", "#fff", 54), "", t["home"], "", 52))
    return frame(t, t["t4"], t["s4"], f'''<div class="ps">{place("ic_home", t["home"], 56, True)}{place("ic_place_work", t["work"], 48)}{place("ic_place_sport", t["gym"], 48)}</div>
    <div class="card" style="top:656px;padding:22px 48px">{route}</div>''', css, 4)


def where_is_it(t):
    """5: the approaching tram on the stops of the line"""
    H, GRAY = 66, "#c6c6c6"
    stops = ["Oktogon", "Király utca", "Wesselényi utca", "Blaha Lujza tér", "Rákóczi tér"]
    here, pos = 3, 1.5
    css = f'''.top{{display:flex;align-items:center;gap:30px}} .top b{{background:{YELLOW};color:{INK};border-radius:18px;width:120px;height:92px;font-size:58px;display:grid;place-items:center;flex:none}}
      .top div div{{font-size:35px;color:{GRAY}}} .top strong{{display:flex;align-items:center;gap:16px;font-size:64px;line-height:1.15;color:{LIVE};white-space:nowrap}}
      .top i{{width:22px;height:22px;border-radius:50%;background:{LIVE}}} .top small{{font-size:42px;color:#fff;display:flex;align-items:center}}
      .in{{background:#303236;border-radius:32px;margin-top:26px;padding:22px 34px 18px}}
      .say{{font-size:36px;color:{GRAY};margin:0 0 10px}} .say b{{color:#fff}}
      .way{{position:relative;height:{H * len(stops)}px}} .way>i{{position:absolute;left:31px;top:0;bottom:0;width:10px;background:{YELLOW}}}
      .way p{{position:absolute;left:0;margin:0;height:{H}px;display:flex;align-items:center;gap:36px;font-size:36px}} .way u{{box-sizing:border-box;width:32px;height:32px;margin:0 20px;border-radius:50%;background:#fff;border:8px solid {YELLOW}}}
      .way u.me{{width:46px;height:46px;margin:0 13px;background:{YELLOW}}}
      .car{{position:absolute;left:0;top:{(pos + .5) * H - 36}px;width:72px;height:72px;box-sizing:border-box;border-radius:50%;background:{YELLOW};border:5px solid {INK};box-shadow:0 0 0 7px {LIVE},0 8px 24px #0009;display:grid;place-items:center}}
      .for{{position:absolute;left:72px;right:72px;top:1098px;display:flex;align-items:center;justify-content:center;gap:20px;font-size:32px;color:#eadcf0}}'''
    way = "".join(f'<p style="top:{i * H}px;color:{"#fff" if i == here else GRAY};font-weight:{700 if i == here else 400}">'
                  f'<u class="{"me" if i == here else ""}"></u><span style="opacity:{.5 if i < pos else 1}">{s}</span></p>' for i, s in enumerate(stops))
    html = (f'<div class="top"><b>6</b><div><div>→ Móricz Zsigmond körtér</div><strong><i></i>5 {t["unit"]}<small>({glyph("ic_walk", "#fff", 44)}1 {t["unit"]})</small></strong></div></div>'
            f'<div class="in"><p class="say">{t["away"]}</p><div class="way"><i></i>{way}<div class="car">{glyph("ic_tram", INK, 46)}</div></div></div>')
    kinds = "".join(glyph(i, "#eadcf0", 44) for i in ("ic_tram", "ic_trolleybus", "ic_bus"))
    return frame(t, t["t5"], t["s5"], f'<div class="card" style="top:430px;padding:28px 36px 32px">{html}</div><div class="for">{kinds}{t["kinds"]}</div>', css, 5)


def overview(t):
    """The headline picture and the widget next to each other on one wide page, for the README"""
    # Each picture stays a page of its own, because their styles use the same names
    head = '<!DOCTYPE html><meta charset="utf-8"><style>html,body{margin:0;overflow:hidden}svg{display:block}</style>'
    plain = "<style>body{background:none!important}.foot,.step{display:none!important}</style>"
    pages = "".join(f'<iframe style="left:{k * 1000}px;z-index:{2 - k}" srcdoc="{escape(head + page(t) + plain)}"></iframe>'
                    for k, page in enumerate((ad, lambda t: read_widget(t, 430))))  # 430: the top of the phone
    return f'''<style>
      body{{width:2080px;height:1390px;background:{GRADIENT};color:#fff;font-family:"Segoe UI",sans-serif;position:relative}}
      iframe{{position:absolute;top:0;width:1080px;height:1220px;border:0}}
      {FOOT_CSS}
      .foot b{{font-size:64px}} .foot span{{font-size:36px}} .foot small{{font-size:32px}}
    </style>{pages}{foot(t)}'''


HU = dict(title="Ne várj többet<br>a megállóban!", sub="Az OnTime a kezdőképernyődön mutatja, mikor jön a járatod, és szól, amikor indulnod kell.",
          unit="perc", now="most", leave="Indulj most!", text="75-ös troli → Jászai Mari tér · 17:42-kor indul",
          what="Metró, villamos, troli, busz", free="Budapest · Android<br>Nem hivatalos, a BKK-tól független alkalmazás",
          t1="Válaszd ki<br>a járataidat!", s1="Koppints azokra, amelyekkel nap mint nap utazol. A többi rejtve marad.",
          g=("Metró", "Villamos", "Troli és busz", "Éjszakai busz"),
          t2="Add meg, hol<br>szállsz fel!", s2="Válaszd ki a megállóidat,<br>és add meg, hány perc sétára vannak!", all="Az összes megálló", too="Ez is erre jár, és szintén jó neked:",
          tip2="Ha engedélyezed a helymeghatározást, mindig a legközelebbit látod.",
          t3="Egy pillantás,<br>és tudod.", s3="Tedd ki a widgetet a kezdőképernyődre!",
          parts=("<b>Zöld pont:</b> élő adat", "<b>Ekkor érkezik</b> a járat a megállóba",
                 "<b>Ekkor indulj,</b> ha nem szeretnél várni", "<b>Koppints a csengőre,</b> ha szeretnél értesítést kapni", "<b>Itt szállsz fel</b>"),
          t4="Egy érintésnyire<br>kedvenc helyeidtől!", s4="Mentsd el a fontos helyeidet, és az OnTime onnan tervez útvonalat, ahol épp vagy.",
          home="Otthon", work="Munkahely", gym="Edzés", here="Jelenlegi helyed", walk="{} perc séta", ride="7 perc · 4 megálló",
          t5="Lásd, hol jár<br>a villamosod!", s5="Az OnTime mutatja, hány megállónyira van még, és mikor kell indulnod.",
          away="<b>2 megállónyira</b> · most: Király utca", kinds="Villamoson, trolin és buszon")
EN = dict(title="Stop waiting<br>at the stop.", sub="OnTime shows your next ride on your home screen, and tells you when it's time to leave.",
          unit="min", now="now", leave="Time to leave!", text="Trolleybus 75 → Jászai Mari tér · departs 17:42",
          what="Metro, tram, trolleybus, bus", free="Budapest · Android<br>Unofficial app, not affiliated with BKK",
          t1="Pick your<br>lines.", s1="Tap the ones you ride every day. You don't need to see the rest.",
          g=("Metro", "Tram", "Trolleybus and bus", "Night bus"),
          t2="Set where<br>you get on.", s2="Tick your stops, and enter how many minutes you walk there.", all="Every stop", too="This one also works for you:",
          tip2="You can set more than one stop. If you allow location, you always see the nearest one.",
          t3="One glance,<br>and you know.", s3="Put the widget on your home screen.",
          parts=("<b>Green dot:</b> the data is fresh", "<b>When it leaves</b> the stop",
                 "<b>When you should leave</b> to catch it", "<b>Tap the bell</b> to be told when it's time to go", "<b>Where you get on</b>"),
          t4="One tap to your<br>favorite places.", s4="Save the places that matter to you, and OnTime plans the way from wherever you are.",
          home="Home", work="Work", gym="Gym", here="Your location", walk="{} min walk", ride="7 min · 4 stops",
          t5="See where<br>your tram is.", s5="OnTime shows how many stops away it is, and when you should leave.",
          away="<b>2 stops away</b> · now: Király utca", kinds="For trams, trolleybuses and buses")

if __name__ == "__main__":
    pages = {"": ad, "-1": pick_lines, "-2": set_stops, "-3": read_widget, "-4": go_home, "-5": where_is_it}
    draw([(page(t), 1080, 1350, OUT / f"linkedin-{lang}{n}.png", "RGB")
          for lang, t in (("hu", HU), ("en", EN)) for n, page in pages.items()]
         + [(overview(EN), 2080, 1390, OUT / "overview-en.png", "RGB")])
