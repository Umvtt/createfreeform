"""Route Drive, Waypoint, Carriage. All are modelled facing up; `facing` turns them."""
from build import *
AC = "create:block/andesite_casing"; BT = "create:block/bearing_top"; GB = "create:block/gearbox"

back = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "down", "down": "up"}

def socket(w, h, ramp="andesite"):
    """the plate modules clip onto: a small frame, four brass studs, a dark square hole. Shared by the drive and the waypoint."""
    c = Cv(w, h, "socket"); c.bevel(ramp=ramp, mid=5 if ramp == "andesite" else 4)
    c.rect(1, 1, w-2, h-2, "metal", 3); c.rect(1, 1, w-2, 1, "metal", 2); c.rect(1, h-2, w-2, 1, "metal", 5)
    for x, y in ((1,1), (w-2,1), (1,h-2), (w-2,h-2)): c.px(x, y, "brass", 6 if y == 1 else 4)
    c.rect(2, 2, w-4, h-4, "black", 1); c.rect(2, 2, w-4, 1, "black", 0); c.rect(2, h-3, w-4, 1, "black", 3)
    return c

def hazard(w, h):
    """dark red worm stripes, the colour Create gives to parts that push things along"""
    c = Cv(w, h, "hz")
    for y in range(h):
        for x in range(w): c.px(x, y, "red", (1, 1, 2, 4, 4, 3)[(x + y) % 6])
    return c

def band(w, h):
    """two dark pads for the drive's scroll boxes, worm stripes between them"""
    c = Cv(w, h, "band"); c.bevel(ramp="metal", mid=4)
    c.blit(hazard(2, h), 6, 0)
    for x in (5, 8): c.rect(x, 0, 1, h, "metal", 2 if x == 5 else 6)
    return c

def pad(w, h):
    """where a scroll box shows: dark, sunken, brass rim"""
    c = Cv(w, h, "pad"); c.rect(0, 0, w, h, "brass", 4); c.rect(0, 0, w, 1, "brass", 3); c.rect(0, h-1, w, 1, "brass", 6); c.rect(w-1, 0, 1, h, "brass", 5)
    c.rect(1, 1, w-2, h-2, "metal", 1); c.rect(1, 1, w-2, 1, "metal", 0); return c

def floor(w, h):
    c = Cv(w, h, "floor"); c.fill(0, 0, w, h, "metal", 1); c.rect(3, 3, w-6, h-6, "black", 1); return c

def hub(w, h):
    """dark knuckle with a brass band; the ends of the rails sit inside it"""
    c = Cv(w, h, "hub"); c.bevel(ramp="metal", mid=4); c.rect(0, 2, w, 1, "brass", 5); c.rect(0, 3, w, 1, "brass", 3); c.px(0, 2, "brass", 7); c.px(w-1, 2, "brass", 3)
    return c
def hubtop(w, h):
    c = Cv(w, h, "hubt"); c.bevel(ramp="metal", mid=4); m = w // 2
    c.rect(2, 2, w-4, h-4, "andesite", 5); c.rect(2, 2, w-4, 1, "andesite", 7); c.rect(2, h-3, w-4, 1, "andesite", 3); c.px(m, m, "metal", 1); return c

def route_drive():
    sh = Sheet("route_drive")
    b = Model("block/route_drive/block", sh)
    b.box((0,0,0), (16,2,16), "andesite", up=R(AC), down=R(GB))                                  # foot, shaft hole below
    b.box((1,2,1), (15,11,15), R(AC, (1,3,15,12)), up=None, down=None)                             # wooden body
    for x, z in ((0,0), (14,0), (0,14), (14,14)):                                                  # corner posts
        b.box((x,2,z), (x+2,11,z+2), "andesite", up=R(AC, (x,z,x+2,z+2)), down=None)
    for f, t, face in (((4.5,3.5,.25),(11.5,10.5,1),"north"), ((4.5,3.5,15),(11.5,10.5,15.75),"south"), ((.25,3.5,4.5),(1,10.5,11.5),"west"), ((15,3.5,4.5),(15.75,10.5,11.5),"east")):
        b.box(f, t, "andesite", **{face: socket, back[face]: None})
    b.box((1,11,1), (15,15,15), band, up=None, down=R(AC, (1,1,15,15)))                            # control band
    for q in ((1, 7), (9, 15)):                                                                    # centres 4 and 12, height 13
        b.box((q[0],10.5,.5), (q[1],15.5,1), "brass", north=pad, south=None); b.box((q[0],10.5,15), (q[1],15.5,15.5), "brass", south=pad, north=None)
        b.box((.5,10.5,q[0]), (1,15.5,q[1]), "brass", west=pad, east=None); b.box((15,10.5,q[0]), (15.5,15.5,q[1]), "brass", east=pad, west=None)
    for x in (1, 11):                                                                              # four corners; the rail leaves between them
        for z in (1, 11): b.box((x,15,z), (x+4,16,z+4), "metal")
    b.box((1,14.9,1), (15,15,15), None, up=floor)
    w = Model("block/route_drive/wheel", sh)                                                        # turns with the shaft; the rail starts inside it
    w.box((4.5,14,4.5), (11.5,19.5,11.5), hub, up=hubtop, down=None)
    return sh, [b, w]

def waypoint():
    out = []; sh = Sheet("waypoint")
    for name, lit in (("block", False), ("block_linked", True)):
        b = Model(f"block/waypoint/{name}", sh)
        lamp = (lambda w, h: Cv(w, h).fill(0,0,w,h,"amber",4,False).rect(0,0,1,h,"amber",5)) if lit else "red"
        b.box((3,3,3), (13,13,13), "andesite:frame:wood", down="andesite:frame:wood", up="andesite:frame:wood")
        for face, f, t in (("north",(5,5,1),(11,11,3)), ("south",(5,5,13),(11,11,15)), ("west",(1,5,5),(3,11,11)), ("east",(13,5,5),(15,11,11)), ("down",(5,1,5),(11,3,11))):
            b.box(f, t, "metal", **{face: None, back[face]: None})
        for face, f, t in (("north",(4,4,0),(12,12,1)), ("south",(4,4,15),(12,12,16)), ("west",(0,4,4),(1,12,12)), ("east",(15,4,4),(16,12,12)), ("down",(4,0,4),(12,1,12))):
            b.box(f, t, "andesite", **{face: socket, back[face]: "metal"})
        b.box((4.5,13,4.5), (11.5,19.5,11.5), hub, up=hubtop, down=None)                            # knuckle the rails end in
        for x in (3, 10.5):                                                                         # corner posts with lamps, rails pass between
            for z in (3, 10.5):
                b.box((x,13,z), (x+2.5,15,z+2.5), "brass", down=None)
                b.box((x+.5,15,z+.5), (x+2,16,z+2), lamp, down=None, light=12 if lit else 0, shade=not lit)
        out.append(b)
    return sh, out

def roller(w, h):
    c = Cv(w, h, "roll"); c.bevel(ramp="metal", mid=4)
    if w == h: c.rect(1, 1, w-2, h-2, "andesite", 6); c.px(w-2, h-2, "andesite", 4)
    else:
        for x in range(0, w, 2): c.rect(x, 0, 1, h, "metal", 5)
    return c

def carriage():
    sh = Sheet("carriage"); b = Model("block/carriage/block", sh)
    for x in (1, 11.5):                                                                            # corner rollers; the rail and its knuckles pass between them
        for z in (1, 11.5): b.box((x,0,z), (x+3.5,4,z+3.5), roller, up=None, down="metal")
    b.box((1,4,1), (15,6,15), "andesite")                                                          # truck
    b.box((4,6,4), (12,9,12), hazard, up=None, down=None)                                          # swivel
    b.box((3,6.5,3), (13,7.5,13), "brass")
    b.box((1,9,1), (15,13,15), R(AC, (1,6,15,10)), up=None, down=R(AC, (1,1,15,15)))               # body
    for x, z in ((0,0), (14,0), (0,14), (14,14)):
        b.box((x,8.5,z), (x+2,13,z+2), "andesite", up=None)
    b.box((0,13,0), (16,16,16), rim, up=R(BT), down="metal")                                       # glue face
    return sh, [b]

def rim(w, h):
    """dark metal band with a pale clamp at each corner and in the middle"""
    c = Cv(w, h, "rim"); c.bevel(ramp="metal", mid=3)
    for x in (0, 1, w//2 - 1, w//2, w-2, w-1): c.px(x, 0, "iron", 3); c.px(x, 1, "iron", 2); c.px(x, 2, "iron", 0)
    return c

ALL = [route_drive, waypoint, carriage]
def states():
    blockstate("route_drive", {f"facing={d}": {"model": "freeform:block/route_drive/block", **r} for d, r in SIX.items()})
    blockstate("carriage", {f"facing={d}": {"model": "freeform:block/carriage/block", **r} for d, r in SIX.items()})
    blockstate("waypoint", {f"facing={d},linked={str(l).lower()}": {"model": "freeform:block/waypoint/block" + ("_linked" if l else ""), **r} for d, r in SIX.items() for l in (False, True)})
