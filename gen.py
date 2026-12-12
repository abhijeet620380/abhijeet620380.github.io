# Makes the small shape files and widget size files. The build runs this by itself (see build.yml).
import os
R = "app/src/main/res"
os.makedirs(R + "/xml", exist_ok=True)
os.makedirs(R + "/drawable", exist_ok=True)
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'

# widget name: (width dp, height dp, layout)   1 cell=40dp, 2=110, 3=180, 4=250, 5=320
SIZES = {"full": (250, 320, "w_list"), "med": (250, 110, "w_card"), "small": (110, 110, "w_small"),
         "bar1": (250, 40, "w_pill"), "bar2": (250, 40, "w_pill"), "bar3": (180, 40, "w_pill"), "bar4": (110, 40, "w_pill"),
         "chips": (250, 110, "w_card"), "ring": (110, 110, "w_ring"), "rem": (250, 180, "w_list"), "grad": (250, 110, "w_card")}
for n, (w, h, lay) in SIZES.items():
    open(f"{R}/xml/wi_{n}.xml", "w").write(
        f'<appwidget-provider {NS} android:minWidth="{w}dp" android:minHeight="{h}dp" android:updatePeriodMillis="1800000" '
        f'android:initialLayout="@layout/{lay}" android:resizeMode="horizontal|vertical" android:widgetCategory="home_screen"/>')

def shape(name, color, r, stroke=None, grad=None):
    fill = f'<gradient android:angle="315" android:startColor="{grad[0]}" android:endColor="{grad[1]}"/>' if grad else f'<solid android:color="{color}"/>'
    st = f'<stroke android:width="1dp" android:color="{stroke}"/>' if stroke else ""
    open(f"{R}/drawable/{name}.xml", "w").write(f'<shape {NS} android:shape="rectangle"><corners android:radius="{r}dp"/>{fill}{st}</shape>')

for n, c in [("dark", "#0F172A"), ("slate", "#1E293B"), ("blue", "#1E3A8A"), ("orange", "#C2410C"), ("green", "#047857")]: shape("bg_" + n, c, 28)
shape("bg_light", "#FFFFFF", 28, stroke="#94A3B8")
shape("bg_grad", None, 28, grad=("#7C3AED", "#2563EB"))
shape("card", "#1E293B", 16)
shape("hl", "#334155", 8)
for i, c in enumerate(["#2563EB", "#7C3AED", "#C2410C", "#047857", "#BE185D", "#64748B"]): shape(f"p{i}", c, 10)
for n, c in [("yellow", "#FDE047"), ("orange", "#C2410C"), ("white", "#FFFFFF"), ("glass", "#33FFFFFF")]: shape("chip_" + n, c, 20)

open(R + "/drawable/bar.xml", "w").write(
    f'<layer-list {NS}><item android:id="@android:id/background"><shape><corners android:radius="3dp"/><solid android:color="#40FFFFFF"/></shape></item>'
    '<item android:id="@android:id/progress"><clip><shape><corners android:radius="3dp"/><solid android:color="#FDE047"/></shape></clip></item></layer-list>')
ring = '<shape android:shape="ring" android:innerRadiusRatio="2.6" android:thicknessRatio="10" android:useLevel="%s"><solid android:color="%s"/></shape>'
open(R + "/drawable/ring.xml", "w").write(
    f'<layer-list {NS}><item android:id="@android:id/background">{ring % ("false", "#475569")}</item>'
    f'<item android:id="@android:id/progress"><rotate android:fromDegrees="270" android:toDegrees="270" android:pivotX="50%" android:pivotY="50%">{ring % ("true", "#FDE047")}</rotate></item></layer-list>')
