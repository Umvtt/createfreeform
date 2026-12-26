"""The six route modules. One shared body, six instruments. Modelled facing up: the bottom clips onto a node, the top looks away."""
import numpy as np
from build import *
from blocks_core import pad, back
import blocks_core
BC = "create:block/brass_casing"
T = 12                                                                                              # top of the body; the instrument stands on it

def cut(cv, x, y, w, h):
    """a piece of a drawing, as a face"""
    def f(fw, fh):
        c = Cv(w, h); c.a[:] = cv.a[y:y+h, x:x+w]; return c
    return f

def laid(b, cv, boxes, x0, z0, y0, y1, side):
    """one drawing laid across several flat boxes; each is (x, z, x2, z2) in pixels of the drawing"""
    for x, z, x2, z2 in boxes: b.box((x0+x, y0, z0+z), (x0+x2, y1, z0+z2), side, up=cut(cv, x, z, x2-x, z2-z), down=None)

ROUND8 = [(0,2,1,6), (1,1,2,7), (2,0,6,8), (6,1,7,7), (7,2,8,6)]
ROUND10 = [(0,3,1,7), (1,1,3,9), (3,0,7,10), (7,1,9,9), (9,3,10,7)]

def plate(field):
    """brass frame around a 10x10 field that `field` draws"""
    c = Cv(14, 14, "plate"); c.frame(ramp="brass"); field(c); return cut(c, 0, 0, 14, 14)

def dark(c, ramp="metal", i=1):
    c.rect(2, 2, 10, 10, ramp, i); c.rect(2, 2, 10, 1, ramp, max(i-1, 0)); return c

def flat(ramp, i):
    """one plain colour, for parts too small to shade"""
    return lambda w, h: Cv(w, h).rect(0, 0, w, h, ramp, i)

def body(b, top):
    b.box((5,-.5,5), (11,1,11), "metal", up=None)                                                   # plug
    b.box((2,1,2), (14,2,14), "brass", down="brass:frame:metal", up=None)
    b.box((2,2,2), (14,10,14), R(BC, (2,4,14,12)), up=None, down=None)                              # waist
    for f, t, face in (((5,3,1.5),(11,9,2),"north"), ((5,3,14),(11,9,14.5),"south"), ((1.5,3,5),(2,9,11),"west"), ((14,3,5),(14.5,9,11),"east")):
        b.box(f, t, "brass", **{face: pad, back[face]: None})                                       # scroll box
    b.box((1,10,1), (15,T,15), "brass", up=top, down="brass")

# ---- turn: a wheel on a blue dial
def knurl(w, h):
    c = Cv(w, h, "knurl")
    for x in range(w): c.rect(x, 0, 1, h, "brass", 5 if x % 2 == 0 else 3)
    return c

def turn(sh):
    def field(c):
        dark(c, "blue", 1)
        for x, y in ((6,2),(7,2),(6,11),(7,11),(2,6),(2,7),(11,6),(11,7),(3,3),(10,3),(3,10),(10,10)): c.px(x, y, "cream", 4)
    b = Model("block/turn_module/block", sh, particle=BC); body(b, plate(field))
    h = Model("block/turn_module/hand", sh, particle=BC)
    top = Cv(8, 8, "wheel"); top.disc(4, 4, 4.3, "brass", 5, 2)
    laid(h, top, ROUND8, 4, 4, T+.02, T+2, knurl)
    h.box((7,T+2,3), (9,T+3,9), flat("cream", 3), up=flat("cream", 4), down=None)
    return b, h

# ---- wait: a stopwatch
def wait(sh):
    b = Model("block/wait_module/block", sh, particle=BC); body(b, plate(lambda c: dark(c, "darkwood", 1)))
    face = Cv(10, 10, "clock"); face.rect(0, 0, 10, 10, "brass", 4); face.disc(5, 5, 5.4, "brass", 5, 2); face.disc(5, 5, 4.3, "cream", 3, 0)
    for x, y in ((4,1),(5,1),(4,8),(5,8),(1,4),(1,5),(8,4),(8,5)): face.px(x, y, "metal", 4)
    laid(b, face, ROUND10, 3, 3, T, T+1, "brass:-1")
    b.box((7,T,1), (9,T+2,3), "brass", down=None)                                                   # button
    h = Model("block/wait_module/hand", sh, particle=BC)
    h.box((7,T+1.04,5), (9,T+1.5,9), flat("metal", 0), down=None)
    return b, h

# ---- speed: a gauge, slow green to fast red
def speed(sh):
    b = Model("block/speed_module/block", sh, particle=BC); body(b, plate(dark))
    for q, ramp, i in (((3,6,5,12),"green",3), ((4,4,6,6),"amber",4), ((6,3,10,5),"amber",3), ((10,4,12,6),"amber",2), ((11,6,13,12),"redlit",3)):
        b.box((q[0],T,q[1]), (q[2],T+1,q[3]), flat(ramp, i), down=None)
    h = Model("block/speed_module/hand", sh, particle=BC)
    h.box((7.5,T+1.05,4), (8.5,T+1.55,7), flat("cream", 4), down=None, south=None); h.box((7,T+.02,7), (9,T+2,9), "brass", down=None)
    return b, h

# ---- curve: a bend of track and a slide rule for its radius
def curve(sh):
    def field(c):
        dark(c, "metal", 2); c.rect(6, 8, 6, 2, "black", 1)
        for x in (6, 8, 10): c.px(x, 11, "cream", 3)
    b = Model("block/curve_module/block", sh, particle=BC); body(b, plate(field))
    boxes = [(0,6,3,10), (1,3,3,6), (3,1,6,3), (3,3,5,5), (6,0,10,3)]
    on = np.zeros((12, 12), bool)
    for x, z, x2, z2 in boxes: on[z+1:z2+1, x+1:x2+1] = True
    on[11, 1:4] = True; on[1:4, 11] = True                                                          # the ends run on
    c = Cv(10, 10)
    for z in range(10):
        for x in range(10):
            if on[z+1, x+1]: c.px(x, z, "copper", 5 if not (on[z, x+1] and on[z+1, x]) else 1 if not (on[z+2, x+1] and on[z+1, x+2]) else 3)
    laid(b, c, boxes, 3, 3, T, T+1, "copper")
    h = Model("block/curve_module/slider", sh, particle=BC)
    h.box((9,T+.02,8), (11,T+1.5,12), "brass", down=None)
    return b, h

# ---- stop: a lamp
def glass(lit):
    ramp = "roselit" if lit else "rose"
    def f(w, h):
        c = Cv(w, h, "glass"); m = 2
        c.rect(0, 0, w, h, ramp, m); c.rect(0, h-1, w, 1, ramp, m-1); c.rect(w-1, 0, 1, h, ramp, m-1)
        if w == h: c.rect(1, 1, 2, 1, ramp, m+2 if not lit else 5); c.px(1, 2, ramp, m+1)
        else: c.rect(0, 0, w-1, 1, ramp, m+1)
        return c
    return f

def stop(sh):
    out = []
    for n, lit in (("block", False), ("block_active", True)):
        b = Model("block/stop_module/" + n, sh, particle=BC); body(b, plate(dark))
        k = dict(shade=False, light=12) if lit else {}
        b.box((4,T,4), (12,T+.5,12), "metal:1", down=None)
        b.box((5,T,5), (11,T+3,11), glass(lit), down=None, **k); b.box((6,T+3,6), (10,T+4,10), glass(lit), down=None, **k)
        out.append(b)
    return out

# ---- signal: redstone windows and an antenna
def signal(sh):
    out = []
    for n, lit in (("block", False), ("block_powered", True)):
        def window(w, h): return Cv(w, h).checker(0, 0, w, h, "redlit", 2, 3) if lit else Cv(w, h).checker(0, 0, w, h, "red", 2, 4)
        def tip(w, h): return Cv(w, h).rect(0, 0, w, h, "redlit", 4 if lit else 0).rect(0, h-1, w, 1, "redlit" if lit else "red", 3)
        k = dict(shade=False, light=12) if lit else {}
        b = Model("block/signal_module/" + n, sh, particle=BC); body(b, plate(dark))
        b.box((3,T,3), (6,T+.5,13), window, down=None, **k); b.box((10,T,3), (13,T+.5,13), window, down=None, **k)
        b.box((7,T,7), (9,T+2,9), "iron:-1", down=None, up=None)
        b.box((7,T+2,7), (9,T+4,9), tip, down=None, **k)
        out.append(b)
    return out

ICON = {"gui": {"rotation": [30, 45, 0], "translation": [0, 0.5, 0], "scale": [0.65, 0.65, 0.65]}}
def icon(name, sh, parts, display=None):
    m = Model("item/" + name, sh, particle=parts[0].particle); m.display = display
    m.els = [e for p in parts for e in p.els]; return m

def modules():
    sh = Sheet("module"); out = []
    for name, fn in (("turn", turn), ("wait", wait), ("speed", speed), ("curve", curve), ("stop", stop), ("signal", signal)):
        parts = list(fn(sh)); out += parts
        out.append(icon(name + "_module", sh, parts if name not in ("stop", "signal") else parts[:1], ICON))
    return sh, out

def drive_item():
    """the drive as an item, with its wheel in place"""
    sh, parts = blocks_core.route_drive(); return sh, [icon("route_drive", sh, parts)]

ALL = [modules, drive_item]
def states():
    for n in ("turn", "wait", "speed", "curve"):
        blockstate(n + "_module", {f"facing={d}": {"model": f"freeform:block/{n}_module/block", **r} for d, r in SIX.items()})
    for n, p in (("stop", "active"), ("signal", "powered")):
        blockstate(n + "_module", {f"facing={d},{p}={str(l).lower()}": {"model": f"freeform:block/{n}_module/block" + (f"_{p}" if l else ""), **r} for d, r in SIX.items() for l in (False, True)})
    item("waypoint", "freeform:block/waypoint/block_linked"); item("carriage", "freeform:block/carriage/block")
