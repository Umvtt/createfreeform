"""Turns block descriptions into model JSON + one texture sheet per block. Run `python3 art/make.py` to write them all.

A face is one of
  "andesite", "metal", "brass", ...  a material: drawn here for exactly that face, with its own light and dark edges
  R("create:block/andesite_casing", (u0, v0, u1, v1), rot)   points at a texture that is loaded in the game anyway
  a function (w, h) -> Cv            own drawing for that face
  None                               no face
"""
import json, os, math
from pix import Cv, RAMP
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/resources/assets/freeform")
FACES = ("north", "east", "south", "west", "up", "down")

class R:
    def __init__(s, ref, uv=None, rot=0): s.ref, s.uv, s.rot = ref, uv, rot

def size(face, f, t):
    d = [t[i] - f[i] for i in range(3)]
    return {"north": (d[0], d[1]), "south": (d[0], d[1]), "east": (d[2], d[1]), "west": (d[2], d[1]), "up": (d[0], d[2]), "down": (d[0], d[2])}[face]

MID = {"andesite": 5, "brass": 5, "metal": 3, "iron": 4, "wood": 3, "darkwood": 3, "red": 2, "copper": 3, "rose": 2, "amber": 3, "cream": 3, "redlit": 2, "roselit": 2, "black": 1}
def material(name, w, h, face):
    m = name.split(":"); c = Cv(w, h, name + face); ramp = m[0]
    if len(m) > 1 and m[1] == "frame":      # framed panel: andesite:frame:wood
        c.fill(0, 0, w, h, ramp, MID[ramp])
        if m[2] in ("wood", "darkwood"): c.planks(2, 2, w-4, h-4, m[2], across=len(m) > 3)
        else: c.fill(2, 2, w-4, h-4, m[2], MID[m[2]])
        return c.frame(0, 0, w, h, ramp)
    if ramp in ("wood", "darkwood"): return c.planks(ramp=ramp, across=len(m) > 1)
    if ramp in ("black",): return c.fill(0, 0, w, h, ramp, 0, False)
    if ramp in ("red", "redlit") : return c.checker(0, 0, w, h, ramp, MID[ramp]-1, MID[ramp])
    return c.bevel(0, 0, w, h, ramp, MID[ramp] + (int(m[1]) if len(m) > 1 else 0), 2)

class Sheet:
    """packs drawn faces into one square texture (16, 32 or 64)"""
    def __init__(s, name): s.name, s.items, s.keys = name, [], {}
    def add(s, key, cv):
        if key not in s.keys: s.keys[key] = len(s.items); s.items.append(cv)
        return s.keys[key]
    def pack(s):
        order = sorted(range(len(s.items)), key=lambda i: (-s.items[i].h, -s.items[i].w))
        for n in (16, 32, 64, 128):
            pos, used, ok = {}, [[False]*n for _ in range(n)], True
            for i in order:
                c = s.items[i]
                spot = next(((x, y) for y in range(n - c.h + 1) for x in range(n - c.w + 1)
                             if not any(used[yy][x+dx] for yy in (y, y + c.h - 1, y + c.h//2) for dx in range(c.w))), None)
                if not spot: ok = False; break
                pos[i] = spot
                for yy in range(c.h):
                    for xx in range(c.w): used[spot[1]+yy][spot[0]+xx] = True
            if ok: break
        s.n, s.pos = n, pos
        out = Cv(n, n)
        for i, (x, y) in pos.items(): out.blit(s.items[i], x, y)
        return out

class Model:
    def __init__(s, path, sheet, parent="minecraft:block/block", particle="create:block/andesite_casing"):
        s.path, s.sheet, s.parent, s.els, s.particle, s.over = path, sheet, parent, [], particle, {}
        s.display = None; s.ao = True
    def box(s, f, t, side=None, up="=", down="=", rot=None, shade=True, light=0, **faces):
        """side: all faces; up / down / north / ... override. rot = (axis, angle, origin[, rescale])"""
        spec = {k: side for k in FACES}
        if up != "=": spec["up"] = up
        if down != "=": spec["down"] = down
        spec.update(faces); el = dict(f=list(f), t=list(t), rot=rot, shade=shade, light=light, faces={})
        for face, v in spec.items():
            if v is None: continue
            w, h = size(face, f, t); pw, ph = max(1, math.ceil(w - 1e-6)), max(1, math.ceil(h - 1e-6))
            if isinstance(v, R): el["faces"][face] = v; continue
            if callable(v): cv = v(pw, ph); key = ("art", cv.a.tobytes(), pw, ph)
            else:
                shape = "h" if face in ("up", "down") else "v"
                cv = material(v, pw, ph, shape); key = (v, pw, ph, shape)
            el["faces"][face] = (s.sheet.add(key, cv), w, h)
        s.els.append(el); return s
    def json(s):
        tex, names = {}, {}
        def slot(ref):
            if ref not in names: names[ref] = str(len(names)); tex[names[ref]] = ref
            return "#" + names[ref]
        els = []
        n = lambda v: int(v) if abs(v - round(v)) < 1e-6 else round(v, 4)
        for e in s.els:
            o = {"from": [n(v) for v in e["f"]], "to": [n(v) for v in e["t"]]}
            if e["rot"]:
                o["rotation"] = {"angle": e["rot"][1], "axis": e["rot"][0], "origin": list(e["rot"][2])}
                if len(e["rot"]) > 3: o["rotation"]["rescale"] = True
            if not e["shade"]: o["shade"] = False
            if e["light"]: o["neoforge_data"] = {"block_light": e["light"], "sky_light": e["light"], "ambient_occlusion": False}
            fs = {}
            for face, v in e["faces"].items():
                if isinstance(v, R):
                    uv = v.uv
                    if uv is None:
                        from mcrender import _auto_uv
                        uv = _auto_uv(face, e["f"], e["t"])
                    fd = {"uv": [n(q) for q in uv], "texture": slot(v.ref)}
                    if v.rot: fd["rotation"] = v.rot
                else:
                    i, w, h = v; x, y = s.sheet.pos[i]; k = 16 / s.sheet.n
                    fd = {"uv": [n(x*k), n(y*k), n((x+w)*k), n((y+h)*k)], "texture": slot("freeform:block/" + s.sheet.name)}
                fs[face] = fd
            o["faces"] = fs; els.append(o)
        m = {"parent": s.parent, "textures": {**tex, "particle": s.particle}}
        if not s.ao: m["ambientocclusion"] = False
        m["elements"] = els
        if s.display: m["display"] = s.display
        return m

GUI = {"gui": {"rotation": [30, 45, 0], "translation": [0, 0, 0], "scale": [.625, .625, .625]}}

def write(models, sheet):
    cv = sheet.pack()
    p = f"{OUT}/textures/block/{sheet.name}.png"; os.makedirs(os.path.dirname(p), exist_ok=True); cv.save(p)
    for m in models:
        p = f"{OUT}/models/{m.path}.json"; os.makedirs(os.path.dirname(p), exist_ok=True)
        s = json.dumps(m.json(), indent=1)
        import re
        s = re.sub(r"\[\s+([^\[\]{}]*?)\s+\]", lambda q: "[" + re.sub(r"\s+", " ", q.group(1)) + "]", s)
        s = re.sub(r"\{\s+(\"uv\"[^{}]*?)\s+\}", lambda q: "{" + re.sub(r"\s+", " ", q.group(1)) + "}", s)
        open(p, "w").write(s + "\n")
    from mcrender import raw_model, texture
    raw_model.cache_clear(); texture.cache_clear()

def blockstate(name, variants):
    p = f"{OUT}/blockstates/{name}.json"; os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump({"variants": variants}, open(p, "w"), indent=1); open(p, "a").write("\n")

# On walls the model's north edge points up. PartialRender.facingFromUp turns moving parts the same way.
SIX = {"up": {}, "down": {"x": 180}, "south": {"x": 270}, "west": {"x": 270, "y": 90}, "north": {"x": 270, "y": 180}, "east": {"x": 270, "y": 270}}
FOUR = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}}

def item(name, parent):
    p = f"{OUT}/models/item/{name}.json"; os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump({"parent": parent}, open(p, "w"), indent=1); open(p, "a").write("\n")
