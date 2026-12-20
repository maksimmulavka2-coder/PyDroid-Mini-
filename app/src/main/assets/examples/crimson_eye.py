import math
import time
import android_window as win

WIDTH, HEIGHT = 38, 15
window = win.Window("Eye - Crimson", width=340, height=300, x=20, y=100)
window.label("INITIALIZING...", id="eye")
window.label("CRIMSON // LIVE ASCII RENDER", id="caption")
try:
    win.WindowBridge.setLabelStyle(window._id, "eye", 0xFFFF5268, 8.0)
except Exception:
    pass

CHARS = " .,:;irsXA253hMHGS#9B&@"

def render(frame):
    rows = []
    gaze = math.sin(frame * 0.11) * 0.22
    blink = 0.18 if frame % 95 < 5 else 1.0
    for y in range(HEIGHT):
        row = []
        for x in range(WIDTH):
            nx = (x - (WIDTH - 1) / 2) / 15.0
            ny = (y - (HEIGHT - 1) / 2) / 6.0
            eye = nx * nx + (ny * ny) / (0.52 * blink + 0.001)
            ix = nx - gaze
            iris = ix * ix / 0.30 + ny * ny / 0.48
            pupil = ix * ix / 0.075 + ny * ny / 0.19
            if eye > 1.22 or pupil < 1:
                ch = " "
            elif iris < 1:
                ring = abs(iris - 0.58)
                ch = "@" if ring < 0.09 else ("#" if ring < 0.22 else "9")
            else:
                edge = abs(eye - 0.94)
                ch = "@" if edge < 0.08 else ("#" if edge < 0.2 else CHARS[(x * 7 + y * 3 + frame) % len(CHARS)])
            row.append(ch)
        rows.append("".join(row))
    rows.append(" [ CRIMSON EYE ]  TRACKING: ACTIVE")
    return "\n".join(rows)

frame = 0
while True:
    window.set_text("eye", render(frame))
    frame += 1
    time.sleep(0.16)
