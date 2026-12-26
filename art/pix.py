"""Pixel tools for Freeform's own textures. Everything is drawn here from scratch, 1 pixel = 1/16 block.
Colours run in short ramps, dark to light, tuned to sit beside Create's andesite, brass, wood and dark metal."""
import zlib
import numpy as np
from PIL import Image

def _h(s): return [tuple(int(c[i:i+2], 16) for i in (0, 2, 4)) for c in s.split()]
RAMP = {
    "andesite": _h("343a38 414644 505351 5f625e 6d716c 7d827e 8c928d 9aa39c a7b1a9"),
    "wood":     _h("4a3018 563b1f 604929 6f522f 795a33 83623a 8a693b"),
    "darkwood": _h("241709 2e1d0e 39240f 462d15 4e3118 563a1c 60411f"),
    "brass":    _h("5a2f22 72482a 85593a 9d6a47 b5854f cda05a e3b562 f5ca6b ffe98b"),
    "metal":    _h("232324 2a2a2b 323233 3a3a3b 444445 505052 606062 757577 8c8c8c"),
    "iron":     _h("4a4743 5e5a55 757069 8c867d a39d93 bcb6ab d6d1c6 ebe8df"),
    "red":      _h("2c0000 3a0101 480303 560909 640f0f 7a1212"),
    "redlit":   _h("6a0000 8e0000 b20404 d61610 f2382a ff7a5c"),
    "rose":     _h("3f1024 5b1231 7a1c43 962953 b32f5b"),
    "roselit":  _h("a02850 cf3c66 f45a78 ff8488 ffb39c ffe7cf"),
    "amber":    _h("8a5420 bb7528 d99a32 f2bb25 fbd63a ffee6a fffbb8"),
    "cream":    _h("8c7e62 ab9d7d c8bb99 dfd5b6 f0e9d0"),
    "copper":   _h("6d3426 8d4a31 a55a40 c06b4a d67b5b e4896c"),
    "green":    _h("1f4a2c 2b683e 388440 58a04a 86c46a"),
    "blue":     _h("1d2b4d 2b3f73 4059a4 5b7bd0 8fb0f2"),
    "black":    _h("000000 060606 101010 1c1b1b"),
}
def col(ramp, i):
    r = RAMP[ramp]; return r[int(np.clip(round(i if i >= 0 else len(r) + i), 0, len(r) - 1))]

class Cv:
    """a small picture with an RGBA array"""
    def __init__(s, w, h, seed=""):
        s.w, s.h = int(w), int(h); s.a = np.zeros((s.h, s.w, 4), np.uint8)
        s.r = np.random.default_rng(zlib.crc32(f"{w}x{h}{seed}".encode()))
    def px(s, x, y, ramp, i=None):
        if 0 <= x < s.w and 0 <= y < s.h: s.a[y, x] = (*(col(ramp, i) if i is not None else _h(ramp)[0]), 255)
    def rect(s, x, y, w, h, ramp, i):
        for yy in range(y, y + h):
            for xx in range(x, x + w): s.px(xx, yy, ramp, i)
        return s
    def clear(s, x, y, w, h): s.a[y:y+h, x:x+w] = 0
    def _run(s, n, amp=1):
        """slow wobble in runs of 1-3 pixels, the way hand-shaded edges vary"""
        o = []
        while len(o) < n: o += [int(s.r.integers(-amp, 1))] * int(s.r.integers(1, 4))
        return o[:n]
    def frame(s, x=0, y=0, w=None, h=None, ramp="andesite", t=2):
        """raised border: dark rim outside, bright inside, light from the top left"""
        w, h = w or s.w, h or s.h; top = len(RAMP[ramp]) - 1
        lo = {"andesite": 3, "brass": 3, "metal": 2, "iron": 2, "wood": 1, "darkwood": 0, "copper": 1}.get(ramp, 1)
        W, H, W2, H2 = s._run(w), s._run(h), s._run(w), s._run(h)
        for i in range(w): s.px(x+i, y, ramp, lo + (W[i] > -1)*.51); s.px(x+i, y+h-1, ramp, lo - 1 + (W2[i] > -1)*.51)
        for i in range(h): s.px(x, y+i, ramp, lo + (H[i] > -1)*.51); s.px(x+w-1, y+i, ramp, lo - 1 + (H2[i] > -1)*.51)
        s.px(x+w-1, y+h-1, ramp, lo - 2); s.px(x+w-1, y, ramp, lo - 1); s.px(x, y+h-1, ramp, lo - 1)
        if t >= 2:
            W, H, W2, H2 = s._run(w), s._run(h), s._run(w), s._run(h)
            for i in range(1, w-1): s.px(x+i, y+1, ramp, top + W[i]); s.px(x+i, y+h-2, ramp, top - 2 + W2[i])
            for i in range(1, h-1): s.px(x+1, y+i, ramp, top + H[i]); s.px(x+w-2, y+i, ramp, top - 2 + H2[i])
            s.px(x+w-2, y+h-2, ramp, top - 3); s.px(x+1, y+1, ramp, top - 1); s.px(x+w-2, y+1, ramp, top - 2); s.px(x+1, y+h-2, ramp, top - 2)
        return s
    def bevel(s, x=0, y=0, w=None, h=None, ramp="metal", mid=3, d=2):
        """a small solid part: light top and left edge, dark bottom and right edge, quiet middle"""
        w, h = w or s.w, h or s.h
        s.fill(x, y, w, h, ramp, mid)
        W, H = s._run(w), s._run(h)
        if h > 2 or h == 2 and w > 2:
            for i in range(w): s.px(x+i, y, ramp, mid + d + W[i]); s.px(x+i, y+h-1, ramp, mid - d + (W[i] < 0))
        if w > 2 or w == 2 and h > 2:
            for i in range(h): s.px(x, y+i, ramp, mid + d + H[i]); s.px(x+w-1, y+i, ramp, mid - d + (H[i] < 0))
        if w > 2 and h > 2: s.px(x+w-1, y, ramp, mid); s.px(x, y+h-1, ramp, mid)
        return s
    def fill(s, x, y, w, h, ramp, mid=3, streak=True):
        """brushed surface: soft diagonal streaks one step up or down"""
        k = int(s.r.integers(0, 7))
        for yy in range(h):
            for xx in range(w):
                q = (xx + yy + k) % 7
                s.px(x+xx, y+yy, ramp, mid + ((q in (0, 1)) - (q == 4) if streak else 0))
        return s
    def planks(s, x=0, y=0, w=None, h=None, ramp="wood", across=False, rim=True):
        """boards running up and down (or across), dark joints, dark rim against the frame"""
        w, h = w or s.w, h or s.h; n, m = (h, w) if across else (w, h); i = 0; top = len(RAMP[ramp]) - 1
        joints = []
        while i < n: i += int(s.r.integers(2, 4)) + 1; joints.append(i - 1)
        base = [top - 1 - int(s.r.integers(0, 2)) for _ in joints]
        for a in range(n):
            b = next(j for j, q in enumerate(joints) if a <= q); wob = s._run(m, 2)
            for c in range(m):
                v = 1 if a == joints[b] else base[b] + (wob[c] < -1) * -1 + (wob[c] == 0)
                if rim and (a in (0, n-1) or c in (0, m-1)): v = 0 if v < top - 1 else 1
                elif rim and (a in (1, n-2) or c in (1, m-2)) and v > 1: v = max(v - 1, 2)
                s.px(*((x+c, y+a) if across else (x+a, y+c)), ramp, v)
        return s
    def checker(s, x, y, w, h, ramp="red", lo=1, hi=2):
        for yy in range(h):
            for xx in range(w): s.px(x+xx, y+yy, ramp, hi if (xx//2 + yy//2) % 2 else lo)
        return s
    def art(s, x, y, rows, key):
        """rows of letters; key maps a letter to (ramp, step). '.' leaves the pixel alone, '_' clears it"""
        for j, r in enumerate(rows.strip("\n").split("\n")):
            for i, c in enumerate(r.strip()):
                if c == "_": s.a[y+j, x+i] = 0
                elif c in key: s.px(x+i, y+j, *key[c])
        return s
    def disc(s, cx, cy, r, ramp, mid, d=2, r0=0):
        """round plate (or ring if r0), shaded like a coin lit from the top left; cx, cy may be on a half pixel"""
        for yy in range(s.h):
            for xx in range(s.w):
                dx, dy = xx + .5 - cx, yy + .5 - cy; q = (dx*dx + dy*dy) ** .5
                if r0 <= q <= r:
                    e = (-(dx + dy) / max(q, .1) / 1.42) * d if q > r - 1.05 else 0
                    s.px(xx, yy, ramp, mid + e)
        return s
    def blit(s, o, x, y):
        m = o.a[..., 3] > 0; s.a[y:y+o.h, x:x+o.w][m] = o.a[m]; return s
    def img(s): return Image.fromarray(s.a, "RGBA")
    def save(s, path): s.img().save(path, optimize=True)
