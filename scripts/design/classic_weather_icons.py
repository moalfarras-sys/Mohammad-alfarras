"""MoPlayer Classic Living weather icons: one definition -> SVG preview + Android VectorDrawable.

Usage: python3 scripts/design/classic_weather_icons.py <svg-preview-dir> apps/moplayer-android/app/src/main/res/drawable
"""
import math, os, sys

OUT_SVG = sys.argv[1]
OUT_XML = sys.argv[2]
os.makedirs(OUT_SVG, exist_ok=True)

CLOUD = "M12,36 L36,36 A6,6 0 0 0 36,24 A10.5,10.5 0 0 0 16.5,22.5 A7.2,7.2 0 0 0 12,36 Z"

def crescent():
    # Outer disc (22,25) r15 minus disc (30,18) r12.5 -> crescent opening to the upper right.
    x1, y1, r1 = 22.0, 25.0, 15.0
    x2, y2, r2 = 30.0, 18.0, 12.5
    d = math.hypot(x2 - x1, y2 - y1)
    a = (r1 * r1 - r2 * r2 + d * d) / (2 * d)
    h = math.sqrt(r1 * r1 - a * a)
    xm = x1 + a * (x2 - x1) / d
    ym = y1 + a * (y2 - y1) / d
    p1 = (xm + h * (y2 - y1) / d, ym - h * (x2 - x1) / d)
    p2 = (xm - h * (y2 - y1) / d, ym + h * (x2 - x1) / d)
    f = lambda v: f"{v:.2f}"
    return (f"M{f(p1[0])},{f(p1[1])} A15,15 0 1 0 {f(p2[0])},{f(p2[1])} "
            f"A12.5,12.5 0 0 1 {f(p1[0])},{f(p1[1])} Z")

def drop(x, y):
    return (f"M{x},{y} C{x+2.4},{y+3.4} {x+3.1},{y+5.1} {x},{y+6.8} "
            f"C{x-3.1},{y+5.1} {x-2.4},{y+3.4} {x},{y} Z")

def flake(cx, cy, r=2.6):
    parts = []
    for k in range(3):
        a = math.radians(90 + k * 60)
        dx, dy = r * math.cos(a), r * math.sin(a)
        parts.append(f"M{cx-dx:.2f},{cy-dy:.2f} L{cx+dx:.2f},{cy+dy:.2f}")
    return " ".join(parts)

SUN_RAYS = " ".join(
    f"M{24+12.2*math.cos(math.radians(a)):.2f},{24+12.2*math.sin(math.radians(a)):.2f} "
    f"L{24+16.4*math.cos(math.radians(a)):.2f},{24+16.4*math.sin(math.radians(a)):.2f}"
    for a in range(0, 360, 45))
SUN_DISC = "M24,15.2 A8.8,8.8 0 1 1 23.99,15.2 Z"

def lin(x1, y1, x2, y2, *stops):
    return ("lin", x1, y1, x2, y2, stops)

SUN_FILL = lin(17, 16, 31, 32, (0, "#FFFFE48A"), (1, "#FFFF9E3D"))
CLOUD_DAY = lin(24, 14, 24, 36, (0, "#FFFFFFFF"), (1, "#FFCBD9EC"))
CLOUD_GREY = lin(24, 14, 24, 36, (0, "#FFE9EFF7"), (1, "#FF93A6C1"))
CLOUD_STORM = lin(24, 14, 24, 36, (0, "#FFB3BED1"), (1, "#FF55627C"))
def DROPG(y): return lin(0, y, 0, y + 7, (0, "#FF9DDCFF"), (1, "#FF3B86EE"))
BOLT = lin(24, 26, 26, 44, (0, "#FFFFEA80"), (1, "#FFFFA61E"))
MOON = lin(12, 12, 32, 38, (0, "#FFFFF5CF"), (1, "#FFE0BD5E"))
GLOW = "#24FFC24D"

# element: (kind, d, paint, extra) ; kind fill|stroke ; group transforms via ("group", tx, ty, s, rot, [elements])
def fill(d, paint, alpha=1.0): return ("fill", d, paint, alpha)
def stroke(d, color, width, alpha=1.0): return ("stroke", d, color, width, alpha)
def group(tx, ty, s, items, rot=0, px=0, py=0): return ("group", tx, ty, s, rot, px, py, items)

ICONS = {
    "ic_weather_sunny": [
        fill("M24,9 A15,15 0 1 1 23.99,9 Z", GLOW),
        stroke(SUN_RAYS, "#FFFFC452", 2.6),
        fill(SUN_DISC, SUN_FILL),
    ],
    "ic_weather_clear_night": [
        fill(crescent(), MOON),
        fill("M37,9 L38,11.6 L40.6,12.6 L38,13.6 L37,16.2 L36,13.6 L33.4,12.6 L36,11.6 Z", "#FFFFF1C2"),
        fill("M41.5,20 L42.1,21.5 L43.6,22.1 L42.1,22.7 L41.5,24.2 L40.9,22.7 L39.4,22.1 L40.9,21.5 Z", "#CCFFF1C2"),
    ],
    "ic_weather_partly_cloudy": [
        group(-6, -7, 0.78, [stroke(SUN_RAYS, "#FFFFC452", 2.8), fill(SUN_DISC, SUN_FILL)]),
        group(3, 4, 0.9, [fill(CLOUD, CLOUD_DAY)]),
    ],
    "ic_weather_cloudy": [
        group(5, -5, 0.72, [fill(CLOUD, CLOUD_GREY, 0.85)]),
        group(-1, 3, 0.98, [fill(CLOUD, CLOUD_DAY)]),
    ],
    "ic_weather_foggy": [
        group(0, -9, 0.92, [fill(CLOUD, CLOUD_GREY)]),
        stroke("M9,31 L39,31", "#FFDCE6F3", 3.0, 0.95),
        stroke("M13,36.5 L35,36.5", "#FFDCE6F3", 3.0, 0.72),
        stroke("M17,42 L31,42", "#FFDCE6F3", 3.0, 0.5),
    ],
    "ic_weather_rainy": [
        group(0, -8, 1.0, [fill(CLOUD, CLOUD_GREY)]),
        group(0, 0, 1.0, [fill(drop(16, 31), DROPG(31)), fill(drop(24, 34), DROPG(34)), fill(drop(32, 31), DROPG(31))], rot=14, px=24, py=36),
    ],
    "ic_weather_thunderstorm": [
        group(0, -9, 1.0, [fill(CLOUD, CLOUD_STORM)]),
        fill("M25.5,25 L19,35.2 L23.6,35.2 L20.8,44 L29.8,31.6 L25.2,31.6 L28.6,25 Z", BOLT),
        group(0, 0, 1.0, [fill(drop(14, 31), DROPG(31), 0.9), fill(drop(34, 31), DROPG(31), 0.9)], rot=14, px=24, py=36),
    ],
    "ic_weather_snow": [
        group(0, -8, 1.0, [fill(CLOUD, CLOUD_GREY)]),
        stroke(flake(16, 35) + " " + flake(24, 40) + " " + flake(32, 35), "#FFEAF5FF", 1.7),
    ],
}

def svg_paint(paint, defs, uid):
    if isinstance(paint, str):
        argb = paint.lstrip("#")
        if len(argb) == 8:
            a, rgb = int(argb[:2], 16) / 255, argb[2:]
            return f'#{rgb}" fill-opacity="{a:.3f}'
        return paint
    _, x1, y1, x2, y2, stops = paint
    gid = f"g{uid}"
    st = "".join(f'<stop offset="{o}" stop-color="#{c[3:]}" stop-opacity="{int(c[1:3],16)/255:.3f}"/>' for o, c in stops)
    defs.append(f'<linearGradient id="{gid}" gradientUnits="userSpaceOnUse" x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}">{st}</linearGradient>')
    return f"url(#{gid})"

def to_svg(items, defs, counter):
    out = []
    for it in items:
        if it[0] == "group":
            _, tx, ty, s, rot, px, py, sub = it
            tr = f"translate({tx},{ty}) translate(24,24) scale({s}) translate(-24,-24)"
            if rot:
                tr += f" rotate({rot},{px},{py})"
            out.append(f'<g transform="{tr}">{to_svg(sub, defs, counter)}</g>')
        elif it[0] == "fill":
            counter[0] += 1
            p = svg_paint(it[2], defs, counter[0])
            out.append(f'<path d="{it[1]}" fill="{p}" opacity="{it[3]}"/>')
        else:
            out.append(f'<path d="{it[1]}" fill="none" stroke="#{it[2][3:]}" stroke-width="{it[3]}" '
                       f'stroke-linecap="round" stroke-linejoin="round" opacity="{it[4]}"/>')
    return "".join(out)

def vd_paint_attr(paint, attr):
    if isinstance(paint, str):
        return f' android:{attr}="{paint}"', ""
    _, x1, y1, x2, y2, stops = paint
    items = "".join(f'\n                <item android:offset="{o}" android:color="{c}" />' for o, c in stops)
    inner = (f'\n        <aapt:attr name="android:{attr}">\n            <gradient android:type="linear" '
             f'android:startX="{x1}" android:startY="{y1}" android:endX="{x2}" android:endY="{y2}">{items}\n'
             f'            </gradient>\n        </aapt:attr>\n    ')
    return "", inner

def to_vd(items, indent="    "):
    out = []
    for it in items:
        if it[0] == "group":
            _, tx, ty, s, rot, px, py, sub = it
            # Scale about the canvas centre, then translate; optional rotation in an inner group.
            body = to_vd(sub, indent + "        ") if not rot else (
                f'{indent}    <group android:pivotX="{px}" android:pivotY="{py}" android:rotation="{rot}">\n'
                + to_vd(sub, indent + "        ") + f'{indent}    </group>\n')
            out.append(f'{indent}<group android:pivotX="24" android:pivotY="24" android:scaleX="{s}" android:scaleY="{s}"\n'
                       f'{indent}    android:translateX="{tx}" android:translateY="{ty}">\n{body}{indent}</group>\n')
        elif it[0] == "fill":
            attr, inner = vd_paint_attr(it[2], "fillColor")
            alpha = f' android:fillAlpha="{it[3]}"' if it[3] != 1.0 else ""
            if inner:
                out.append(f'{indent}<path android:pathData="{it[1]}"{alpha}>{inner.replace(chr(10), chr(10) + indent[4:])}</path>\n')
            else:
                out.append(f'{indent}<path android:pathData="{it[1]}"{attr}{alpha} />\n')
        else:
            alpha = f' android:strokeAlpha="{it[4]}"' if it[4] != 1.0 else ""
            out.append(f'{indent}<path android:pathData="{it[1]}" android:strokeColor="{it[2]}" android:strokeWidth="{it[3]}"'
                       f' android:strokeLineCap="round" android:strokeLineJoin="round"{alpha} />\n')
    return "".join(out)

for name, items in ICONS.items():
    defs, counter = [], [0]
    body = to_svg(items, defs, counter)
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="192" height="192" viewBox="0 0 48 48">'
           f'<defs>{"".join(defs)}</defs>{body}</svg>')
    open(os.path.join(OUT_SVG, name + ".svg"), "w").write(svg)
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
           '<!-- MoPlayer Living weather icon. Original artwork generated by scripts/design/classic_weather_icons.py. -->\n'
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
           '    xmlns:aapt="http://schemas.android.com/aapt"\n'
           '    android:width="48dp"\n    android:height="48dp"\n'
           '    android:viewportWidth="48"\n    android:viewportHeight="48">\n'
           + to_vd(items) + '</vector>\n')
    open(os.path.join(OUT_XML, name + ".xml"), "w").write(xml)
print("generated", len(ICONS))
