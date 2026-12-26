"""Call Button, Stop Panel, Route Sequencer.
The button is modelled on the floor, facing north, as vanilla's; the other two have their front to the north."""
from build import *
from blocks_core import pad
BC = "create:block/brass_casing"; AC = "create:block/andesite_casing"

def part(W, H, x, y, draw):
    """a piece of a bigger drawing, so that one frame can run over several boxes"""
    def f(w, h):
        big = Cv(W, H, draw.__name__); draw(big); c = Cv(w, h); c.a[:] = big.a[y:y+h, x:x+w]; return c
    return f

# ---------------------------------------------------------------- call button
def turned(draw):
    """half a turn: on a wall the model's south edge is up, and most buttons hang on a wall, so light the drawing from there"""
    def f(w, h): c = draw(w, h); c.a = c.a[::-1, ::-1].copy(); return c
    return f

def button_plate(w, h):
    c = Cv(w, h, "plate"); c.frame(ramp="andesite"); c.fill(2, 2, w-4, h-4, "metal", 3)
    return c

def cap(w, h):
    """a brass bell push: round, with a bright dome"""
    c = Cv(w, h, "cap"); c.bevel(ramp="brass", mid=6, d=1)
    for x, y, i in ((0,0,4), (w-1,0,3), (0,h-1,3), (w-1,h-1,2)): c.px(x, y, "brass", i)
    c.px(1, 1, "brass", 8); return c

def call_button():
    out = []; sh = Sheet("call_button")
    for lit in (False, True):
        for down in (False, True):
            b = Model("block/call_button/block" + ("_lit" if lit else "") + ("_pressed" if down else ""), sh)
            def ring(w, h, lit=lit):
                """lamp round the push: dark red, or warm when the carriage is on its way"""
                c = Cv(w, h, "ring"); r = "amber" if lit else "red"
                c.rect(0, 0, w, h, r, 4 if lit else 3)
                if h > 1:
                    c.rect(0, 0, w, 1, r, 5); c.rect(0, h-1, w, 1, r, 3 if lit else 2)
                    for x in (0, w-1):
                        for y in (0, h-1): c.px(x, y, "metal", 5 if y == 0 else 2)
                return c
            b.box((4,0,3), (12,2,13), "andesite", up=turned(button_plate))
            b.box((5,2,5), (11,3,11), ring, up=turned(ring), down=None, light=12 if lit else 0, shade=not lit)
            b.box((6,3,6), (10,3.5 if down else 5,10), "brass", up=turned(cap), down=None)
            out.append(b)
            if not lit and not down: idle = ring
    i = Model("block/call_button/item", sh)                                                        # upright, for the inventory and the hand
    i.box((4,3,7), (12,13,9), "andesite", north=button_plate)
    i.box((5,5,6), (11,11,7), idle, south=None); i.box((6,6,4), (10,10,6), "brass", north=cap, south=None)
    i.display = {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [.9, .9, .9]}}
    return sh, out + [i]

# ---------------------------------------------------------------- stop panel
def glass(w, h):
    """dark screen the code writes on: quiet, one soft diagonal glint"""
    c = Cv(w, h, "glass"); c.rect(0, 0, w, h, "metal", 1); c.rect(0, 0, w, 1, "metal", 0)
    for y in range(1, h):
        for x in (w - 2 - y, w - 3 - y): c.px(x, y, "metal", 2)
    return c

def head(c):
    """14 x 12: andesite frame, screen above, dark strip with the buttons below"""
    c.fill(2, 2, 10, 8, "metal", 3); c.rect(2, 7, 10, 1, "metal", 5); c.frame(ramp="andesite")

def strapped(w, h):
    """boards held by a dark metal strap"""
    c = Cv(w, h, "strap"); c.planks(ramp="wood"); c.rect(0, h//2-1, w, 1, "metal", 5); c.rect(0, h//2, w, 1, "metal", 3); return c

def knob(ramp):
    return lambda w, h: Cv(w, h, "knob").bevel(ramp=ramp, mid=1 if ramp == "redlit" else 5, d=1 if ramp == "redlit" else 2)

def stop_panel():
    sh = Sheet("stop_panel"); b = Model("block/stop_panel/block", sh)
    tilt = ("x", 22.5, (8, 9, 8)); P = lambda x, y: part(14, 12, x, y, head)
    b.box((2,0,4), (14,2,14), "andesite", down=R(AC, (2,3,14,13)))                                  # foot
    b.box((4,2,7), (12,8,11), "wood", up=None, down=None)                                          # post
    b.box((2,5,9), (14,15,12), strapped, up="wood:across", down="wood:across", north=None, rot=tilt)  # cabinet
    b.box((3,9,8), (13,14,9), None, north=glass, rot=tilt)                                         # screen, one pixel deep
    for f, t, x, y, no in (((1,14,7),(15,16,9),0,0,dict(down="metal")), ((1,4,7),(15,9,9),0,7,dict(up="metal")), ((1,9,7),(3,14,9),12,2,dict(up=None,down=None)), ((13,9,7),(15,14,9),0,2,dict(up=None,down=None))):
        b.box(f, t, "andesite", north=P(x, y), rot=tilt, **no)                                     # front frame
    for x, m in ((3,"brass"), (7,"redlit"), (11,"brass")):
        b.box((x,6,6), (x+2,8,7), knob(m), south=None, rot=tilt)
    return sh, [b]

# ---------------------------------------------------------------- route sequencer
def side(lit):
    def draw(c):
        c.planks(2, 2, c.w-4, c.h-4, "darkwood"); c.frame(ramp="brass")
        c.checker(5, 4, c.w-10, 8, "redlit" if lit else "red", 2, 3)
    return lambda w, h: (lambda c: (draw(c), c)[1])(Cv(w, h, "side"))

def drum_face(k):
    pins = ("..o....o....", "....o....o..", ".o....o.....", "...o....o..o", "......o...o.", ".o..o.......", "..o....o..o.", ".....o...o..")
    def f(w, h):
        c = Cv(w, h, f"drum{k}"); c.rect(0, 0, w, h, "metal", 4)
        c.rect(0, 0, w, 1, "metal", 5); c.rect(0, h-1, w, 1, "metal", 2)
        for x, p in enumerate(pins[k]):
            if p == "o": c.px(x, 1, "brass", 7)
        for x in (0, w-1): c.rect(x, 0, 1, h, "brass", 5); c.px(x, h-1, "brass", 3)
        return c
    return f

def comb(w, h):
    c = Cv(w, h, "comb"); c.rect(0, 0, w, h, "iron", 4)
    if h > 1:
        c.rect(0, 0, w, 1, "iron", 2)
        for x in range(1, w, 2): c.rect(x, 1, 1, h-1, "metal", 3)
    return c

def route_sequencer():
    sh = Sheet("route_sequencer"); out = []
    for lit in (False, True):
        b = Model("block/route_sequencer/block" + ("_powered" if lit else ""), sh, particle=BC)
        def red(c, x, y, w, h): c.checker(x, y, w, h, "redlit" if lit else "red", 2, 3)
        def front(c): c.planks(2, 2, 12, 12, "darkwood", True); c.frame(ramp="brass"); c.rect(2, 9, 12, 1, "brass", 6); red(c, 2, 11, 2, 3); red(c, 12, 11, 2, 3)
        def top(c): c.frame(ramp="brass"); c.rect(2, 9, 12, 1, "brass", 5); red(c, 2, 10, 12, 2)
        def under(c): c.planks(2, 2, 12, 10, "darkwood", True); c.frame(ramp="brass")
        for x, f, g in ((0, "west", "east"), (14, "east", "west")):                                 # cheeks
            b.box((x,0,0), (x+2,16,14), R(BC), north=part(16,16,14-x,0,front), up=part(16,14,x,0,top), down=part(16,14,x,0,under), **{f: side(lit), g: "darkwood"})
        b.box((2,0,0), (14,7,9), None, north=part(16,16,2,9,front), up="metal", down=part(16,14,2,5,under))
        b.box((2,0,9), (14,16,14), R(BC), north="darkwood:across", up=part(16,14,2,9,top), down=part(16,14,2,0,under), east=None, west=None)
        b.box((4,1,-.5), (12,6,0), "brass", north=pad, south=None)
        b.box((4,3,14), (12,11,15), "metal", north=None); b.box((6.5,5.5,15), (9.5,8.5,16.2), "brass", north=None)   # plug
        b.box((2,15,5), (14,15.5,9), comb, south=None, east=None, west=None)
        if lit:                                                                                        # glowing panes over the windows
            def pane(w, h): return Cv(w, h, "pane").checker(0, 0, w, h, "redlit", 3, 4)
            glow = dict(shade=False, light=12)
            b.box((-.1,4,5), (0,12,9), None, west=pane, **glow); b.box((16,4,5), (16.1,12,9), None, east=pane, **glow)
            b.box((2,16,10), (14,16.1,12), None, up=pane, **glow)
            for x in (2, 12): b.box((x,2,-.1), (x+2,5,0), None, north=pane, **glow)
        out.append(b)
    d = Model("block/route_sequencer/drum", sh, particle=BC); r, a, cy, cz = 3.62, 1.5, 11, 5        # eight sides, 3 pixels each
    F8 = [drum_face(i) for i in range(8)]
    for k, ang in enumerate((0, 45, -45)):
        d.box((2,cy-r,cz-a), (14,cy+r,cz+a), None, up=F8[2*k], down=F8[2*k+1], rot=("x", ang, (8,cy,cz)) if ang else None)
    d.box((2,cy-a,cz-r), (14,cy+a,cz+r), None, north=F8[6], south=F8[7])
    i = Model("block/route_sequencer/item", sh, particle=BC); i.els = out[0].els + d.els
    return sh, out + [d, i]

ALL = [call_button, stop_panel, route_sequencer]
def states():
    v = {}
    for face, x, dy in (("floor", 0, 0), ("wall", 90, 0), ("ceiling", 180, 180)):
        for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            for lit in (False, True):
                for down in (False, True):
                    r = {k: q for k, q in (("x", x), ("y", (y + dy) % 360)) if q}
                    v[f"face={face},facing={d},lit={str(lit).lower()},powered={str(down).lower()}"] = {
                        "model": "freeform:block/call_button/block" + ("_lit" if lit else "") + ("_pressed" if down else ""), **r}
    blockstate("call_button", v)
    blockstate("stop_panel", {f"facing={d}": {"model": "freeform:block/stop_panel/block", **r} for d, r in FOUR.items()})
    blockstate("route_sequencer", {f"facing={d},powered={str(p).lower()}": {"model": "freeform:block/route_sequencer/block" + ("_powered" if p else ""), **r}
                                   for d, r in FOUR.items() for p in (False, True)})
    item("call_button", "freeform:block/call_button/item"); item("stop_panel", "freeform:block/stop_panel/block"); item("route_sequencer", "freeform:block/route_sequencer/item")
