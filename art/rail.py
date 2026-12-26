"""The rail between two nodes. Drawn by RailPath.java and RouteRailRenderer.java, not by a model.

freeform:block/route_rail, 16x16. U runs along the rail, one block of rail is the whole width.
  V 0-4    top and bottom of the beam, light edge first
  V 4-8    its two sides, light edge first
  (0,8)-(6,14)   end of a collar
  (6,8)-(9,14)   outside of a collar, 3 px along the rail
The rest is andesite too: the lower half has one material, so that small mipmaps do not mix it with the beam."""
from build import *

def beam(c, v, steps):
    """dark metal bar with a groove along the middle; the light edge is 1 px of brighter metal"""
    for i, step in enumerate(steps):
        for x, q in enumerate(c._run(16)): c.px(x, v + i, "metal", step + q * (i in (0, 3)))

def rail_sheet():
    c = Cv(16, 16, "rail")
    beam(c, 0, (6, 2, 1, 5)); beam(c, 4, (6, 1, 2, 4))
    c.fill(0, 8, 16, 8, "andesite", 4)
    c.bevel(0, 8, 6, 6, "andesite", 5); c.rect(1, 9, 4, 4, "andesite", 3)
    c.bevel(6, 8, 3, 6, "andesite", 5)
    return c

def rail():
    sh = Sheet("route_rail"); sh.add("rail", rail_sheet())
    return sh, []

ALL = [rail]
def states(): pass
