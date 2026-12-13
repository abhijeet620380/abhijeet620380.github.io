# Makes ALL widget screens, shapes and size files. The build runs this by itself (see build.yml).
# It first deletes the old layout/xml/drawable folders, so old files in the repo cannot cause errors.
import os, shutil
R = "app/src/main/res"
for d in ("layout", "xml", "drawable", "values"):
    shutil.rmtree(f"{R}/{d}", ignore_errors=True)
    os.makedirs(f"{R}/{d}")
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'
YEL, MUT = "#FDE047", "#CBD5E1"

def write(path, text): open(f"{R}/{path}", "w", encoding="utf-8").write(text)

# ---------- small building blocks ----------
def T(i, sp, w="wrap_content", bold=False, col="#FFFFFF", auto=None, x=""):
    s = f'<TextView android:id="@+id/{i}" android:layout_width="{w}" android:layout_height="wrap_content" android:textSize="{sp}sp" android:textColor="{col}" android:maxLines="1" android:ellipsize="end"'
    if bold: s += ' android:textStyle="bold"'
    if auto: s += f' android:autoSizeTextType="uniform" android:autoSizeMinTextSize="{auto}sp" android:autoSizeMaxTextSize="{sp}sp" android:autoSizeStepGranularity="1sp"'
    return s + f' {x}/>'
def C(sp, w="wrap_content", auto=None, x=""):
    s = f'<Chronometer android:id="@+id/timer" android:layout_width="{w}" android:layout_height="wrap_content" android:textSize="{sp}sp" android:textStyle="bold" android:textColor="#4ADE80" android:maxLines="1"'
    if auto: s += f' android:autoSizeTextType="uniform" android:autoSizeMinTextSize="{auto}sp" android:autoSizeMaxTextSize="{sp}sp" android:autoSizeStepGranularity="1sp"'
    return s + f' {x}/>'
def BARS(h, x=""):
    return "".join(f'<ProgressBar android:id="@+id/p{i}" style="?android:attr/progressBarStyleHorizontal" android:layout_width="match_parent" android:layout_height="{h}dp" android:max="100" android:progressDrawable="@drawable/bar{i}" {x}/>' for i in range(3))
def LIN(o, inner, i=None, w="match_parent", h="wrap_content", x=""):
    idp = f'android:id="@+id/{i}" ' if i else ""
    return f'<LinearLayout {idp}android:layout_width="{w}" android:layout_height="{h}" android:orientation="{o}" {x}>{inner}</LinearLayout>'
def ROOT(o, inner, x=""):
    return f'<LinearLayout {NS} android:id="@+id/root" android:layout_width="match_parent" android:layout_height="match_parent" android:orientation="{o}" {x}>{inner}</LinearLayout>'
def layout(name, xml): write(f"layout/{name}.xml", '<?xml version="1.0" encoding="utf-8"?>\n' + xml.replace("><", ">\n<") + "\n")

W1 = 'android:layout_weight="1"'
# ---------- 1x1 Full day: current big, next small ----------
layout("w_one", ROOT("vertical", T("lbl", 7, col=YEL) + T("subj", 12, "match_parent", True, auto=7) + C(15, "match_parent", 9)
       + T("nextl", 8, "match_parent", col=MUT, auto=6) + T("nextt", 8, "match_parent", col=MUT, auto=6), 'android:padding="5dp" android:gravity="center_vertical"'))
# ---------- 1x1 Next three: next big, current small ----------
layout("w_one_n", ROOT("vertical", T("lbl", 7, col=YEL) + T("subj", 18, "match_parent", True, auto=8) + T("time", 12, "match_parent", True, auto=7)
       + LIN("horizontal", T("nowl", 8, col=MUT) + C(8, x='android:layout_marginLeft="3dp"'), x='android:gravity="center_vertical"'), 'android:padding="5dp" android:gravity="center_vertical"'))
# ---------- 2x2 card ----------
layout("w_two", ROOT("vertical", T("lbl", 9, "match_parent", col=YEL, auto=6) + T("subj", 20, "match_parent", True, auto=10) + T("teach", 10, "match_parent")
       + C(28, "match_parent", 12) + T("nextl", 10, "match_parent", col=MUT, auto=7), 'android:padding="10dp" android:gravity="center_vertical"'))
# ---------- one line ----------
layout("w_bar", ROOT("vertical", T("lbl", 9, "match_parent", col=YEL)
       + LIN("horizontal", T("subj", 16, "0dp", True, auto=8, x='android:layout_weight="2"') + T("teach", 10, "0dp", x='android:layout_weight="2" android:layout_marginLeft="6dp"') + C(18, x='android:layout_marginLeft="6dp"'), x='android:gravity="center_vertical"')
       + T("nextl", 10, "match_parent", col=MUT), 'android:paddingLeft="14dp" android:paddingRight="14dp" android:paddingTop="6dp" android:paddingBottom="6dp" android:gravity="center_vertical"'))
# ---------- list: top card + class rows ----------
hero = LIN("vertical", LIN("horizontal", LIN("vertical", T("subj", 18, "match_parent", True, auto=10) + T("teach", 11, "match_parent"), w="0dp", x=W1) + C(24), x='android:gravity="center_vertical"')
           + BARS(5, 'android:layout_marginTop="6dp"') + T("nextl", 11, "match_parent", col=MUT, x='android:layout_marginTop="4dp"'),
           i="hero", x='android:padding="10dp" android:background="@drawable/card"')
layout("w_list", ROOT("vertical", T("title", 12, "match_parent", True, x='android:padding="4dp"') + hero + LIN("vertical", "", i="list", x='android:layout_marginTop="6dp"'), 'android:padding="10dp"'))
# ---------- boxes that fill the height ----------
layout("w_chips", ROOT("vertical", LIN("horizontal", LIN("vertical", T("subj", 16, "match_parent", True, auto=9) + T("teach", 11, "match_parent", col=MUT), w="0dp", x=W1) + C(20), x='android:gravity="center_vertical"')
       + BARS(4, 'android:layout_marginTop="4dp"') + LIN("horizontal", "", i="list", h="0dp", x=W1 + ' android:layout_marginTop="6dp"'), 'android:padding="10dp"'))
# ---------- rows ----------
layout("row_full", f'<LinearLayout {NS} android:id="@+id/rr" android:layout_width="match_parent" android:layout_height="26dp" android:orientation="horizontal" android:gravity="center_vertical" android:paddingLeft="6dp" android:paddingRight="6dp">'
       + T("rt", 11, "84dp") + '<FrameLayout android:id="@+id/rc" android:layout_width="5dp" android:layout_height="18dp" android:layout_marginLeft="2dp" android:layout_marginRight="6dp"/>'
       + T("rs", 12, "62dp", True, auto=8) + T("rp", 11, "0dp", x=W1) + T("rtag", 10, bold=True, x='android:layout_marginLeft="4dp"') + '</LinearLayout>')
layout("row_chip", f'<LinearLayout {NS} android:id="@+id/rr" android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="1" android:layout_margin="3dp" android:orientation="vertical" android:gravity="center_vertical" android:padding="6dp">'
       + T("rs", 14, "match_parent", True, auto=9) + T("rp", 10, "match_parent") + T("rt", 11, "match_parent", True) + '</LinearLayout>')
# ---------- picker preview (Android 12+ shows this when you add the widget) ----------
def P(text, sp=11, bold=False, col="#FFFFFF", x="", w="match_parent"):
    return f'<TextView android:layout_width="{w}" android:layout_height="wrap_content" android:text="{text}" android:textSize="{sp}sp" android:textColor="{col}" android:maxLines="1"' + (' android:textStyle="bold"' if bold else "") + f' {x}/>'
card = LIN("vertical", LIN("horizontal", LIN("vertical", P("EMMI", 18, True) + P("Prof. Nita Vishwakarma"), "", "0dp", x=W1) + P("9:12", 24, True, "#FB923C", w="wrap_content"), x='android:gravity="center_vertical"')
           + P("Next · NA · Sweta Lall · 12:30 PM", 11, col=MUT), x='android:padding="10dp" android:background="@drawable/card"')
rows = "".join(P(r, 11, x='android:layout_marginTop="6dp" android:background="' + b + '"') for r, b in [("12:30 PM   NA   Sweta Lall", "@drawable/hl_next"), ("2:00 PM   EEES   Dr. Shubham", "@drawable/p4"), ("2:40 PM   NA   Sweta Lall", "@drawable/p3")])
layout("prev_full", ROOT("vertical", card + rows, 'android:padding="10dp" android:background="@drawable/bg_dark"'))
chipsrow = LIN("horizontal", "".join(f'<TextView android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="1" android:layout_margin="3dp" android:padding="6dp" android:background="@drawable/{b}" android:text="{t}" android:textSize="12sp" android:textStyle="bold" android:textColor="#FFFFFF"/>' for b, t in [("p3", "NA 12:30 PM"), ("p4", "EEES 2:00 PM"), ("p3", "NA 2:40 PM")]), h="0dp", x=W1 + ' android:layout_marginTop="6dp"')
layout("prev_three", ROOT("vertical", LIN("horizontal", P("EMMI  Nita Vishwakarma", 15, True, w="0dp", x=W1) + P("9:12", 20, True, "#FB923C", w="wrap_content")) + chipsrow, 'android:padding="10dp" android:background="@drawable/bg_dark"'))

# ---------- shapes ----------
def shape(name, color, r, stroke=None):
    st = f'<stroke android:width="1dp" android:color="{stroke}"/>' if stroke else ""
    write(f"drawable/{name}.xml", f'<shape {NS} android:shape="rectangle"><corners android:radius="{r}dp"/><solid android:color="{color}"/>{st}</shape>')
shape("bg_dark", "#0F172A", 22); shape("card", "#1E293B", 14)
shape("hl_now", "#334ADE80", 8, "#8C4ADE80"); shape("hl_next", "#2EFBBF24", 8, "#80FBBF24")     # see-through green / amber glass
for i, c in enumerate(["#2563EB", "#7C3AED", "#C2410C", "#047857", "#BE185D", "#64748B"]): shape(f"p{i}", c, 10)
for i, c in enumerate(["#4ADE80", "#FB923C", "#F87171"]):                                        # progress bar: green, orange, red
    write(f"drawable/bar{i}.xml", f'<layer-list {NS}><item android:id="@android:id/background"><shape><corners android:radius="3dp"/><solid android:color="#40FFFFFF"/></shape></item>'
          f'<item android:id="@android:id/progress"><clip><shape><corners android:radius="3dp"/><solid android:color="{c}"/></shape></clip></item></layer-list>')
def img(name, tail):     # plain picture of the widget, used by phones older than Android 12
    items = '<item><shape android:shape="rectangle"><corners android:radius="22dp"/><solid android:color="#0F172A"/></shape></item>'
    items += '<item android:left="14dp" android:right="14dp" android:top="14dp" android:height="64dp" android:gravity="top"><shape android:shape="rectangle"><corners android:radius="12dp"/><solid android:color="#1E293B"/></shape></item>'
    items += tail
    write(f"drawable/{name}.xml", f'<layer-list {NS}>{items}</layer-list>')
bar = lambda top, col: f'<item android:left="14dp" android:right="14dp" android:top="{top}dp" android:height="20dp" android:gravity="top"><shape android:shape="rectangle"><corners android:radius="8dp"/><solid android:color="{col}"/></shape></item>'
img("prev_full_img", bar(90, "#B45309") + bar(116, "#BE185D") + bar(142, "#047857") + bar(168, "#2563EB"))
img("prev_three_img", bar(90, "#047857") + bar(116, "#BE185D") + bar(142, "#047857"))

# ---------- widget size files ----------
def info(name, lay, cw, ch, pimg, play, desc):
    write(f"xml/{name}.xml", f'<appwidget-provider {NS} android:minWidth="40dp" android:minHeight="40dp" android:minResizeWidth="40dp" android:minResizeHeight="40dp" '
          f'android:targetCellWidth="{cw}" android:targetCellHeight="{ch}" android:updatePeriodMillis="1800000" android:initialLayout="@layout/{lay}" '
          f'android:previewImage="@drawable/{pimg}" android:previewLayout="@layout/{play}" android:description="@string/{desc}" '
          f'android:resizeMode="horizontal|vertical" android:widgetCategory="home_screen"/>')
info("wi_full", "w_list", 4, 5, "prev_full_img", "prev_full", "d_full")
info("wi_three", "w_chips", 4, 2, "prev_three_img", "prev_three", "d_three")
write("values/strings.xml", '<resources><string name="d_full">Whole day timetable with a live countdown. Resize it: 1x1 shows only the class, taller shows more rows.</string>'
      '<string name="d_three">Current class with a live countdown and the next three classes. Resize it from 1x1 to 4x2.</string></resources>')
