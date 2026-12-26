"""Freeform's screens: python3 art/gui.py (or art/make.py gui) writes textures/gui/*.png. 1 pixel = 1 GUI pixel, 256x256 sheets.
Drawn from scratch. Positions for the code are in docs/SCREENS.md; change them there and in FreeformGuiTextures.java too."""
import os
from pix import Cv

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/assets/freeform/textures/gui")
K, INK = "000000", "1c1c1d"
# header plates: light edge, face, dark edge
BRASS = ("ffe98b", "e3b562", "7a4a2c")
ANDESITE = ("c3ccbf", "8c948b", "4b5450")
# grey of the footer and of the input fields
HI, FACE, LOW, DARK = "f8f8f5", "c5c6c5", "8a8b8c", "57585a"
F_FACE, F_BAND, F_SHADE = "8a8a8b", "a2a2a3", "38383a"
BROWN = ("3a2411", "432b15", "2a190b", "2f1d0d")   # weave a, weave b, line, shadow
STEEL = ("37373a", "3f3f42", "28282a", "2e2e31")
ICON = "e2e2e2"

class Sheet(Cv):
    def __init__(s): super().__init__(256, 256, "gui")
    def box(s, x, y, w, h, c): s.rect(x, y, w, h, c, None); return s
    def edge(s, x, y, w, h, tl, br):
        """one pixel line around a box: tl on the top and left, br on the bottom and right"""
        s.box(x, y, w, 1, tl).box(x, y, 1, h, tl).box(x, y+h-1, w, 1, br).box(x+w-1, y, 1, h, br); return s
    def weave(s, x, y, w, h, m):
        for yy in range(h):
            for xx in range(w): s.px(x+xx, y+yy, m[(xx + yy) % 2])
        return s
    def header(s, w, m, h=15):
        """title plate with a stud at each end"""
        hi, face, lo = m
        s.box(0, 0, w, h, K).box(1, 1, w-2, h-2, face).box(1, 1, w-2, 1, hi).box(1, 1, 2, h-2, hi)
        s.box(1, h-2, w-2, 1, lo).box(w-3, 1, 2, h-2, lo); s.px(1, h-2, face); s.px(2, h-2, lo); s.px(w-3, 1, face); s.px(w-2, 1, lo)
        for x in (6, w-10):
            s.box(x, 5, 4, 4, lo).box(x, 5, 3, 3, hi).box(x+1, 6, 2, 2, face)
        return s
    def body(s, y, w, h, m):
        """dark inset area between header and footer, one pixel narrower than them on each side"""
        s.box(1, y, w-2, h, K).box(2, y, 1, h, "b5b6b6").box(w-3, y, 1, h, "8e8f90")
        s.weave(3, y, w-6, h, m).box(3, y, w-6, 1, m[2]).box(3, y+1, w-6, 1, m[3]).box(3, y+1, 1, h-1, m[3])
        return s
    def footer(s, y, w, h=30, split=26, tip=True):
        """light plate; the part right of the seam holds the confirm button, its tip points at the block drawn beside it"""
        s.box(0, y, w, h, K).box(1, y+1, w-2, h-2, FACE).box(1, y+1, w-2, 1, HI).box(1, y+1, 2, h-2, HI)
        s.box(1, y+h-2, w-2, 1, DARK).box(w-3, y+1, 2, h-2, DARK); s.px(1, y+h-2, LOW); s.px(2, y+h-2, LOW); s.px(w-3, y+1, FACE); s.px(w-2, y+1, LOW)
        s.box(w-split-5, y+1, 1, h-3, DARK).box(w-split-4, y+1, 1, h-3, HI)
        if tip:
            c = y + h//2; n = 8
            for i in range(-n, n+1):
                e = w + n - abs(i) - 1
                s.box(w-3, c+i, e-w+3, 1, FACE); s.px(e, c+i, K)
                for q in (1, 2): s.px(e-q, c+i, HI if i < 0 else DARK if i else FACE)
        return s
    def field(s, x, y, w, h=18, notch=True):
        """input: sunk grey strip with a lighter band along the top and bottom; the notch at the left says it can be scrolled"""
        s.box(x, y, w, h, F_FACE).box(x+1, y+2, w-2, 2, F_BAND).box(x+1, y+h-4, w-2, 2, F_BAND)
        s.edge(x, y, w, h, F_SHADE, HI); s.px(x+w-1, y, F_FACE); s.px(x, y+h-1, F_FACE)
        if notch:
            c = y + h//2 - 1
            for i in range(-2, 4):
                d = 3 - (abs(i) if i <= 0 else i - 1); s.box(x-d+1, c+i, d, 1, F_FACE)
                s.px(x-d, c+i, F_SHADE if i <= 0 else HI)
        return s
    def ghost(s, x, y, w, h, m):
        """place where a field can appear"""
        s.edge(x, y, w, h, m[2], m[2]); return s
    def pad(s, x, y, w=17, h=16, lit=False, chosen=False):
        """Freeform's dark pad with a brass rim; holds a number"""
        if lit:
            s.box(x, y, w, h, "5a2f22").box(x+1, y+1, w-2, h-2, "ffe98b").box(x+2, y+2, w-3, h-3, "e3b562").box(x+2, y+2, w-4, h-4, "fbd63a")
            s.box(x+2, y+2, w-4, 2, "ffee9a"); return s
        s.box(x, y, w, h, "5a2f22").box(x+1, y+1, w-2, h-2, "cda05a").box(x+1, y+1, w-3, 1, "f5ca6b").box(x+1, y+1, 1, h-3, "f5ca6b")
        s.box(x+2, y+2, w-4, h-4, "1d1c1d").box(x+2, y+2, w-4, 1, "0d0d0d")
        if chosen: s.edge(x, y, w, h, INK, INK).edge(x+1, y+1, w-2, h-2, HI, FACE)
        return s
    def rails(s, x, y, h):
        """the route: two brass rails, as on the waypoint"""
        for q in (0, 4): s.box(x+q, y, 1, h, "e3b562").box(x+q+1, y, 1, h, "72482a")
        return s
    def tray(s, x, y, w, h):
        s.box(x, y, w, h, "9fa0a0").edge(x, y, w, h, DARK, HI); s.px(x+w-1, y, LOW); s.px(x, y+h-1, LOW); return s
    def track(s, x, y, h, m):
        s.box(x, y, 7, h, m[2]).box(x+1, y+1, 5, h-2, "19191a"); s.box(x+1, y+h-1, 6, 1, "6b6b6c").box(x+6, y+1, 1, h-1, "6b6b6c"); return s
    def thumb(s, x, y, h=17):
        s.box(x, y, 5, h, "5a2f22").box(x, y, 4, h-1, "cda05a").box(x, y, 4, 1, "ffe98b").box(x, y, 1, h-1, "f5ca6b")
        for i in (-3, 0, 3): s.box(x+1, y+h//2+i, 3, 1, "85593a")
        return s
    def lamp(s, x, y, state):
        """10x10, round glass in a ring: 0 dark, 1 called (lit red ring, dark glass), 2 here (all amber)"""
        rows = """
...oooo...
..obbbbo..
.obgggggo.
obgssggmdo
obgsgggmdo
obggggcmdo
obgggccmdo
.ogmmmmdo.
..oddddo..
...oooo..."""
        k = [dict(o="161617", b="9d6a47", d="5a2f22", g="352023", s="6a4a50", c="432a2e", m="22141a"),
             dict(o="2c0000", b="ff7a5c", d="f2382a", g="7a1212", s="ff7a5c", c="b20404", m="560909"),
             dict(o="5a2f22", b="ffe98b", d="bb7528", g="fbd63a", s="fffbd8", c="ffee6a", m="f2bb25")][state]
        for j, r in enumerate(rows.strip("\n").split("\n")):
            for i, c in enumerate(r):
                if c != ".": s.px(x+i, y+j, k[c])
        return s
    def plate(s, x, y, w, h, hi, face, lo):
        """raised button-like row"""
        s.box(x, y, w, h, face).edge(x, y, w, h, hi, "1c1c1d").box(x+1, y+h-2, w-2, 1, lo).box(x+w-2, y+1, 1, h-2, lo)
        s.px(x+w-1, y, face); s.px(x, y+h-1, face); return s
    def plus(s, x, y, c, n=7):
        k = n//2; s.box(x+k-1+(n % 2), y, 1 if n % 2 else 2, n, c).box(x, y+k, n, 1, c); return s

def sequencer():
    """main plate 220 wide, five rows of 22; row pieces are drawn over the empty rows"""
    s, W, m = Sheet(), 220, BROWN
    s.header(W, BRASS).body(15, W, 116, m).footer(131, W)
    s.box(3, 130, W-6, 1, "77787a").box(3, 15, W-6, 1, "8b8c8d")
    TX, TW, AX, AW = 33, 72, 108, 94
    s.rails(13, 16, 114)
    for i in range(5):
        y = 18 + 22*i; s.ghost(TX, y+2, TW, 18, m).ghost(AX, y+2, AW, 18, m)
    s.track(207, 20, 106, m)
    s.tray(8, 135, 82, 22)
    y = 162; s.pad(7, y+3).field(TX, y+2, TW).field(AX, y+2, AW, notch=False)          # step
    y = 184; s.pad(7, y+3).field(TX, y+2, TW)                                          # step without a value
    y = 206; s.pad(7, y+3).plate(TX, y+2, TW, 18, "6f4a28", "57371c", "3f2612")         # add a step
    for q in (0, 1): s.box(12, y+10+q, 7, 1, "f5ca6b").box(15-q, y+7, 1, 8, "f5ca6b")
    y = 228; s.pad(7, y+3, lit=True).edge(28, y, 177, 22, "5a2f22", "5a2f22")          # lit frame of the running step
    s.edge(29, y+1, 175, 20, "ffe98b", "e3b562")
    s.pad(228, 162, chosen=True); s.thumb(228, 184)
    s.save(os.path.join(OUT, "route_sequencer.png")); return s

def panel():
    """main plate 176 wide, six rows of 20"""
    s, W, m = Sheet(), 176, STEEL
    s.header(W, BRASS).body(15, W, 126, m).footer(141, W)
    s.box(3, 140, W-6, 1, "77787a").box(3, 15, W-6, 1, "8b8c8d")
    for i in range(6): s.ghost(8, 19+20*i, 148, 18, m)
    s.track(161, 19, 118, m)
    s.tray(8, 145, 42, 22).pad(53, 147, 88, 18)
    s.plate(0, 172, 148, 18, "a9aaaa", "7b7c7d", "5c5d5e").plate(0, 191, 148, 18, "c3cdf0", "8794c4", "5f6a96")
    for q in (172, 191): s.box(20, q+1, 1, 15, "5c5d5e" if q == 172 else "5f6a96").box(21, q+1, 1, 15, "a9aaaa" if q == 172 else "c3cdf0")
    for i in range(3): s.lamp(152 + 12*i, 172, i)
    s.thumb(192, 172)
    s.save(os.path.join(OUT, "stop_panel.png")); return s

def name():
    s, W = Sheet(), 190
    s.header(W, ANDESITE).body(15, W, 28, STEEL).footer(43, W)
    s.box(3, 42, W-6, 1, "77787a").box(3, 15, W-6, 1, "8b8c8d")
    s.field(33, 20, 146, notch=True).pad(8, 19, 20, 20)
    s.save(os.path.join(OUT, "stop_name.png")); return s

# every icon is flat, one colour, as on Create's own sheet. Name, then up to 16 rows; drawn from (1, first row)
ICONS = [[
("run_back_and_forth", 3, """
..........#...
..........##..
#############.
##############
..........##..
..........#...
..............
...#..........
..##..........
##############
.#############
..##..........
...#.........."""),
("run_step", 2, """
.......#......
.......##.....
###.######.###
###.######.###
###.######.###
.......##.....
.......#......
..............
....#####.....
....#...#.....
....#...#.....
#####...#####."""),
("run_on_call", 2, """
......##......
....######....
...########...
..##########..
..##########..
..##########..
..##########..
.############.
..............
##############
.....####.....""")
],[
("place_every_stop", 3, """
######..######
######..######
######..######
######..######
######..######
######..######
..............
..##......##..
##############
..##......##.."""),
("place_at_start", 3, """
######..##..##
######..#....#
######........
######........
######..#....#
######..##..##
..............
..##......##..
##############
..##......##.."""),
("place_never", 3, """
##..##..##..##
#....#..#....#
..............
..............
#....#..#....#
##..##..##..##
..............
..##......##..
##############
..##......##..""")
],[
("turn_on_the_way", 2, """
..........#...
.........#.#..
#####...#...#.
#...#..#.....#
#...#...#...#.
#...#....#.#..
#####.....#...
..............
..........#...
..........##..
#############.
#############.
..........##..
..........#..."""),
("turn_on_the_spot", 1, """
......###.#...
....##...##...
...#....###...
..............
..#...#....#..
.#...###....#.
.#..#####...#.
.#...###....#.
..#...#....#..
..............
...###....#...
...##...##....
...#.###......"""),
("redstone_out", 2, """
#....#........
.####...#.....
.####...##....
.####.######..
#....#.######.
..##..#######.
..##..######..
..##....##....
..##....#.....
..##..........
..##.........."""),
("redstone_hold", 2, """
#....#........
.####.........
.####..##..##.
.####..##..##.
#....#.##..##.
..##...##..##.
..##...##..##.
..##...##..##.
..##...##..##.
..##..........
..##..........""")
],[
("go_to_stop", 2, """
........####..
.......######.
......###..###
..#...##....##
..##..##....##
#####.###..###
#####..######.
..##....####..
..#......##...
.........##...
..............
#.#.#.#.####.."""),
("wait", 2, """
....#####.....
..##.....##...
.#....#....#..
.#....#....#..
#.....#.....#.
#.....#.....#.
#.....####..#.
#...........#.
#...........#.
.#.........#..
.#.........#..
..##.....##...
....#####....."""),
("repeat", 2, """
.........#....
.........##...
..##########..
.###########..
##.......##...
##.......#....
##..........##
....#.......##
...##.......##
..###########.
..##########..
...##.........
....#........."""),
("turn_speed", 3, """
....######....
..##......##..
.#..........#.
.#.......#..#.
#.......##...#
#......##....#
#.....##.....#
#.....##.....#
#............#
.#..........#."""),
("halt", 2, """
...#######....
..#########...
.###########..
#############.
#############.
##.........##.
##.........##.
##.........##.
#############.
#############.
.###########..
..#########...
...#######....""")
],[
("clear_calls", 2, """
.....##.......
...######.....
..########....
..########....
..########....
..#####.......
..####.##..##.
.#####..####..
.........##...
######..####..
...##..##..##."""),
("add_step", 3, """
########......
########......
..............
########......
########..##..
..........##..
#####...######
#####...######
..........##..
..........##.."""),
("remove_step", 3, """
########......
########......
..............
########......
########......
..............
#####...######
#####...######"""),
("move_up", 3, """
......##......
.....####.....
....######....
...########...
..##########..
.....####.....
.....####.....
.....####.....
.....####.....
.....####....."""),
("move_down", 3, """
.....####.....
.....####.....
.....####.....
.....####.....
.....####.....
..##########..
...########...
....######....
.....####.....
......##......""")
]]

def icons():
    s = Sheet()
    for j, row in enumerate(ICONS):
        for i, (n, top, art) in enumerate(row):
            for y, r in enumerate(art.strip("\n").split("\n")):
                for x, c in enumerate(r):
                    if c == "#": s.px(16*i + 1 + x, 16*j + top + y, ICON)
    s.save(os.path.join(OUT, "icons.png")); return s

def main():
    os.makedirs(OUT, exist_ok=True)
    for f in (sequencer, panel, name, icons): f()

ALL = []            # so that make.py can run this module too
def states(): main()
if __name__ == "__main__": main()
