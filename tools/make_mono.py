# Draws res/drawable/ic_launcher_monochrome.xml (the themed-icon layer).
# Usage, from android/: python -I tools/make_mono.py app/src/main/res/drawable/ic_launcher_monochrome.xml preview.svgpart
import sys
out_xml, out_svg = sys.argv[1], sys.argv[2]
def circ(cx, cy, r): return f"M{cx-r:.2f},{cy:.2f}a{r:.2f},{r:.2f} 0 1,0 {2*r:.2f},0a{r:.2f},{r:.2f} 0 1,0 {-2*r:.2f},0Z"
def rr(x0, y0, x1, y1, r):
    return (f"M{x0+r:.2f},{y0:.2f}H{x1-r:.2f}A{r},{r} 0 0,1 {x1:.2f},{y0+r:.2f}V{y1-r:.2f}A{r},{r} 0 0,1 {x1-r:.2f},{y1:.2f}"
            f"H{x0+r:.2f}A{r},{r} 0 0,1 {x0:.2f},{y1-r:.2f}V{y0+r:.2f}A{r},{r} 0 0,1 {x0+r:.2f},{y0:.2f}Z")
cx, cy = 53.9, 41.18
ring = "".join(circ(cx, cy, r) for r in (13.32, 7.89, 6.12, 4.73))            # even-odd: two bands
cardA = rr(34.5, 58.5, 70.5, 68.5, 2.2)                                      # outlined departure row
barsA = rr(38.5, 62.6, 55.0, 64.4, 0.9) + rr(60.0, 62.6, 66.5, 64.4, 0.9)
cardB = rr(38.0, 70.6, 74.0, 80.6, 2.2) + circ(43.0, 75.6, 2.1) \
      + rr(48.0, 73.5, 62.0, 75.1, 0.8) + rr(48.0, 76.3, 57.0, 77.7, 0.7) + rr(65.0, 74.5, 70.5, 76.7, 0.9)  # solid row, holes
shapes = [  # (path, fill?, stroke width, evenOdd)
    (ring, True, 0, True), (cardA, False, 1.4, False), (barsA, True, 0, False), (cardB, True, 0, True)]
xml = ['<?xml version="1.0" encoding="utf-8"?>',
       '<!-- Themed-icon (monochrome) layer of the app icon: the system tints it, so it is one color.',
       '     The foreground simplified: the ring, an outlined departure row, and a solid row with its',
       '     text cut out. Made with make_mono.py; same 108x108 grid as ic_launcher_foreground. -->',
       '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
       '    android:width="108dp" android:height="108dp"',
       '    android:viewportWidth="108" android:viewportHeight="108">']
svg = []
for d, fill, sw, eo in shapes:
    a = [f'    <path android:pathData="{d}"']
    if fill: a.append('        android:fillColor="#FFFFFFFF"')
    if eo: a.append('        android:fillType="evenOdd"')
    if sw: a += ['        android:strokeColor="#FFFFFFFF"', f'        android:strokeWidth="{sw}"']
    xml.append("\n".join(a) + " />")
    svg.append(f'<path d="{d}" fill="{"currentColor" if fill else "none"}" fill-rule="{"evenodd" if eo else "nonzero"}"'
               + (f' stroke="currentColor" stroke-width="{sw}"' if sw else "") + "/>")
xml.append("</vector>")
open(out_xml, "w", encoding="utf-8", newline="\n").write("\n".join(xml) + "\n")
open(out_svg, "w", encoding="utf-8").write("".join(svg))
