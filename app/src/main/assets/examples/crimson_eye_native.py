# -*- coding: utf-8 -*-
"""CRIMSON EYE — native PyDroid Mini floating-window demo. No Tkinter."""
import math
import time
import android_window as win

WIDTH, HEIGHT = 38, 15
FRAME_DELAY = 0.12
window = win.Window("CRIMSON EYE // LIVE", width=380, height=350, x=18, y=90)
window.label("CONNECTING TO EYE CORE...", id="header")
window.label(" ", id="eye")
window.label("TRACKING: ACTIVE  |  SIGNAL: STABLE", id="footer")
try:
    win.WindowBridge.setLabelStyle(window._id, "header", 0xFFFF6478, 10.0)
    win.WindowBridge.setLabelStyle(window._id, "eye", 0xFFFFA0A8, 8.0)
    win.WindowBridge.setLabelStyle(window._id, "footer", 0xFFDB4658, 9.0)
except Exception:
    pass

SHADES = " .,:;irsXA253hMHGS#9B&@"

def render(frame):
    rows = []
    gaze_x = math.sin(frame * 0.055) * 0.18
    gaze_y = math.sin(frame * 0.037) * 0.045
    phase = frame % 105
    if phase < 5:
        opening = 0.16 + phase * 0.16
    elif phase > 99:
        opening = 0.80 - (phase - 99) * 0.16
    else:
        opening = 1.0

    for y in range(HEIGHT):
        line = []
        for x in range(WIDTH):
            nx = (x - (WIDTH - 1) / 2.0) / 17.0
            ny = (y - (HEIGHT - 1) / 2.0) / 6.4
            eye = nx * nx + (ny * ny) / max(0.08, 0.43 * opening)
            if eye > 1.0:
                line.append(" ")
                continue
            ix, iy = nx - gaze_x, ny - gaze_y
            radius = math.sqrt((ix / 0.57) ** 2 + (iy / 0.77) ** 2)
            if radius < 0.29:
                ch = " "
            elif radius < 0.66:
                fibre = abs(math.sin(math.atan2(iy, ix) * 23 + frame * 0.025))
                ch = "@" if radius > 0.57 and fibre > 0.45 else ("#" if radius > 0.57 else ("9" if fibre > 0.65 else "S"))
            elif radius < 0.82:
                ch = "X" if (x + y + frame // 3) % 3 else "A"
            else:
                edge = abs(eye - 0.91)
                ch = "@" if edge < 0.055 else ("#" if edge < 0.13 else SHADES[(x * 5 + y * 11 + frame // 2) % len(SHADES)])
            if (ix + 0.19) ** 2 + (iy + 0.19) ** 2 < 0.012:
                ch = "o"
            if (ix - 0.20) ** 2 + (iy - 0.17) ** 2 < 0.004:
                ch = "."
            line.append(ch)
        rows.append("".join(line))
    return "\n".join(rows)

frame = 0
while True:
    window.set_text("eye", render(frame))
    window.set_text("footer", "TRACKING: ACTIVE  |  FRAME: {:05d}".format(frame))
    frame += 1
    time.sleep(FRAME_DELAY)
