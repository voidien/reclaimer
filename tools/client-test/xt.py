# Drives the headless test client on Xvfb display :99 through XTest (see the client-test skill, .claude/skills/client-test/SKILL.md).
# Usage: xt.py click X Y | sclick X Y | rclick | hover X Y | scroll N | type "text" | key KEYSYM [hold_seconds] | key shift+Down (= chord) | chord ctrl+f | mdrag DX DY [steps [shot.png]] | drag X Y DX DY [steps] | move DX DY
import ctypes, sys, time
X = ctypes.cdll.LoadLibrary('libX11.so.6'); T = ctypes.cdll.LoadLibrary('libXtst.so.6')
X.XOpenDisplay.restype = ctypes.c_void_p; X.XStringToKeysym.restype = ctypes.c_ulong
X.XKeysymToKeycode.argtypes = [ctypes.c_void_p, ctypes.c_ulong]
T.XTestFakeKeyEvent.argtypes = [ctypes.c_void_p, ctypes.c_uint, ctypes.c_int, ctypes.c_ulong]
T.XTestFakeButtonEvent.argtypes = [ctypes.c_void_p, ctypes.c_uint, ctypes.c_int, ctypes.c_ulong]
T.XTestFakeMotionEvent.argtypes = [ctypes.c_void_p, ctypes.c_int, ctypes.c_int, ctypes.c_int, ctypes.c_ulong]
T.XTestFakeRelativeMotionEvent.argtypes = [ctypes.c_void_p, ctypes.c_int, ctypes.c_int, ctypes.c_ulong]
X.XFlush.argtypes = [ctypes.c_void_p]
d = X.XOpenDisplay(b':99')
def keysym(sym):
    # An unknown name used to send nothing and say nothing ("shift+Down" did, 2026-11-07): stop instead.
    ks = X.XStringToKeysym(sym.encode())
    if ks == 0: sys.exit(f'xt.py: no key named {sym!r}; X keysym names, e.g. Down, Return, Shift_L; modifiers with a key: shift+Down')
    return ks
def key(sym, down):
    kc = X.XKeysymToKeycode(d, keysym(sym)); T.XTestFakeKeyEvent(d, kc, down, 0); X.XFlush(d)
def tap(sym, hold=0.09, after=0.08):
    key(sym, 1); time.sleep(hold); key(sym, 0); time.sleep(after)
X.XKeycodeToKeysym.restype = ctypes.c_ulong
X.XKeycodeToKeysym.argtypes = [ctypes.c_void_p, ctypes.c_ubyte, ctypes.c_int]
def shift_of(ks):
    # Whether a keysym needs Shift on this keyboard: the plain key's symbol, the shifted one, or no key at all (xt_keys.plan).
    kc = X.XKeysymToKeycode(d, ks)
    if kc == 0: return None
    if X.XKeycodeToKeysym(d, kc, 0) == ks: return False
    if X.XKeycodeToKeysym(d, kc, 1) == ks: return True
    return None
def key_code(kc, down):
    T.XTestFakeKeyEvent(d, kc, down, 0); X.XFlush(d)
a = sys.argv
if a[1] == 'click':
    T.XTestFakeMotionEvent(d, 0, int(a[2]), int(a[3]), 0); X.XFlush(d); time.sleep(0.2)
    T.XTestFakeButtonEvent(d, 1, 1, 0); X.XFlush(d); time.sleep(0.1); T.XTestFakeButtonEvent(d, 1, 0, 0); X.XFlush(d)
elif a[1] == 'sclick':  # sclick X Y: a click with shift held
    T.XTestFakeMotionEvent(d, 0, int(a[2]), int(a[3]), 0); X.XFlush(d); time.sleep(0.2)
    key('Shift_L', 1); time.sleep(0.1)
    T.XTestFakeButtonEvent(d, 1, 1, 0); X.XFlush(d); time.sleep(0.1); T.XTestFakeButtonEvent(d, 1, 0, 0); X.XFlush(d)
    time.sleep(0.1); key('Shift_L', 0)
elif a[1] == 'lhold':  # lhold SECONDS: hold the left button where the pointer is, to mine
    T.XTestFakeButtonEvent(d, 1, 1, 0); X.XFlush(d); time.sleep(float(a[2])); T.XTestFakeButtonEvent(d, 1, 0, 0); X.XFlush(d)
elif a[1] == 'rhold':  # rhold SECONDS: hold the right button where the pointer is, to use a tool over and over
    T.XTestFakeButtonEvent(d, 3, 1, 0); X.XFlush(d); time.sleep(float(a[2])); T.XTestFakeButtonEvent(d, 3, 0, 0); X.XFlush(d)
elif a[1] == 'rclick':
    T.XTestFakeButtonEvent(d, 3, 1, 0); X.XFlush(d); time.sleep(0.15); T.XTestFakeButtonEvent(d, 3, 0, 0); X.XFlush(d)
elif a[1] == 'scroll':
    b = 4 if int(a[2]) > 0 else 5
    for _ in range(abs(int(a[2]))):
        T.XTestFakeButtonEvent(d, b, 1, 0); X.XFlush(d); time.sleep(0.05); T.XTestFakeButtonEvent(d, b, 0, 0); X.XFlush(d); time.sleep(0.15)
elif a[1] == 'type':  # type "text" [seconds_between_keys]: flat out by default, slow it down for boxes that refilter on every key (JEI search)
    import os
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import xt_keys
    gap = float(a[3]) if len(a) > 3 else 0.0
    try:
        steps = xt_keys.plan(a[2], shift_of)  # every character checked before the first key goes down
    except ValueError as e:
        sys.exit(str(e))
    shift_kc = X.XKeysymToKeycode(d, keysym('Shift_L'))
    for ks, shift in steps:
        kc = X.XKeysymToKeycode(d, ks)
        if shift: key_code(shift_kc, 1)
        hold, after = (0.015, 0.015) if gap == 0 else (0.09, 0.08)
        key_code(kc, 1); time.sleep(hold); key_code(kc, 0); time.sleep(after)
        if shift: key_code(shift_kc, 0)
        time.sleep(gap)
elif a[1] == 'chord' or (a[1] == 'key' and '+' in a[2][:-1]):  # chord ctrl+f, or key shift+Down: hold the modifiers, tap the last key
    parts = [{'ctrl': 'Control_L', 'shift': 'Shift_L', 'alt': 'Alt_L'}.get(x, x) for x in a[2].split('+')]
    for m in parts: keysym(m)  # every name checked before any is pressed, so a bad last key leaves no modifier held
    for m in parts[:-1]: key(m, 1)
    tap(parts[-1])
    for m in reversed(parts[:-1]): key(m, 0)
elif a[1] == 'key':
    tap(a[2], float(a[3]) if len(a) > 3 else 0.05)
elif a[1] == 'look':  # look YAW PITCH SENSITIVITY: turn the view by real mouse motion, in degrees. SENSITIVITY is mouseSensitivity from options.txt.
    speed = float(a[4]) * 0.6 + 0.2
    degrees = speed * speed * speed * 8 * 0.15  # Degrees a pixel, as the game works it out.
    dx, dy = round(float(a[2]) / degrees), round(float(a[3]) / degrees)
    steps = max(1, min(30, max(abs(dx), abs(dy)) // 8))
    for i in range(steps):  # Even steps, so the rounding adds up to the whole turn.
        T.XTestFakeRelativeMotionEvent(d, dx * (i + 1) // steps - dx * i // steps, dy * (i + 1) // steps - dy * i // steps, 0); X.XFlush(d); time.sleep(0.02)
    time.sleep(1.5)  # A headless client renders slowly, and the server hears of a turn a moment after that.
elif a[1] == 'mdrag':  # mdrag DX DY [steps]: hold the middle mouse button and move the pointer by DX, DY (relative) in steps
    steps = int(a[4]) if len(a) > 4 else 20
    T.XTestFakeButtonEvent(d, 2, 1, 0); X.XFlush(d); time.sleep(0.3)
    for _ in range(steps):
        T.XTestFakeRelativeMotionEvent(d, int(a[2]) // steps, int(a[3]) // steps, 0); X.XFlush(d); time.sleep(0.05)
    time.sleep(0.3)
    if len(a) > 5:  # a screenshot path: take it while the button is still held
        import subprocess, os
        subprocess.run(['import', '-window', 'root', a[5]], env=dict(os.environ, DISPLAY=':99'))
    T.XTestFakeButtonEvent(d, 2, 0, 0); X.XFlush(d)
elif a[1] == 'drag':  # drag X Y DX DY [steps]: press the left button at X, Y and move it by DX, DY in steps
    steps = int(a[6]) if len(a) > 6 else 12
    T.XTestFakeMotionEvent(d, 0, int(a[2]), int(a[3]), 0); X.XFlush(d); time.sleep(0.2)
    T.XTestFakeButtonEvent(d, 1, 1, 0); X.XFlush(d); time.sleep(0.15)
    for _ in range(steps):
        T.XTestFakeRelativeMotionEvent(d, int(a[4]) // steps, int(a[5]) // steps, 0); X.XFlush(d); time.sleep(0.04)
    time.sleep(0.15); T.XTestFakeButtonEvent(d, 1, 0, 0); X.XFlush(d)
elif a[1] == 'hover':
    T.XTestFakeMotionEvent(d, 0, int(a[2]), int(a[3]), 0); X.XFlush(d)
elif a[1] == 'move':
    T.XTestFakeRelativeMotionEvent(d, int(a[2]), int(a[3]), 0); X.XFlush(d)
