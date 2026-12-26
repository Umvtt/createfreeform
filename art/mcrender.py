"""Draws Minecraft block models (JSON) to a picture without the game. For checking looks only.

  from mcrender import *
  img = scene([Obj("freeform:block/route_drive/block", (0,0,0)), Obj("create:block/shaft", (1,0,0), x=90)], yaw=45, pitch=30, scale=8)

Asset roots: this repo's src/main/resources, plus a checkout of Create named by the env var CREATE_SRC
(its art is all rights reserved: read it to compare, never copy it in here).
"""
import json, math, os
from functools import lru_cache
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
CREATE = os.environ.get("CREATE_SRC", "/home/user/src/create")
ROOTS = [os.path.join(HERE, "../src/main/resources/assets"),
         os.path.join(CREATE, "src/main/resources/assets"),
         os.path.join(CREATE, "src/generated/resources/assets"),
         os.path.join(HERE, "vanilla_standins")]
missing = set()

def _find(kind, ref, ext):
    ns, path = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
    for r in ROOTS:
        p = f"{r}/{ns}/{kind}/{path}{ext}"
        if os.path.exists(p):
            return p
    missing.add(f"{kind} {ref}")
    return None

@lru_cache(None)
def raw_model(ref):
    p = _find("models", ref, ".json")
    return json.load(open(p)) if p else {}

def model(ref):
    """resolves parents: returns dict(elements, textures, display)"""
    chain, r = [], ref
    while r:
        m = raw_model(r); chain.append(m); r = m.get("parent")
        if r and r.startswith(("builtin/", "minecraft:builtin/")): break
    tex, disp, els = {}, {}, None
    for m in reversed(chain):
        tex.update(m.get("textures", {})); disp.update(m.get("display", {}))
        if "elements" in m: els = m["elements"]
    for m in chain:            # NeoForge composite / obj loaders are not drawn
        if "loader" in m: missing.add(f"loader {m['loader']} in {ref}")
    return dict(elements=els or [], textures=tex, display=disp)

@lru_cache(None)
def texture(ref):
    p = _find("textures", ref, ".png")
    if not p:
        a = np.zeros((16, 16, 4)); a[..., 0] = a[..., 2] = 1; a[..., 3] = 1
        a[:8, :8, :3] = 0; a[8:, 8:, :3] = 0
        return a
    im = Image.open(p).convert("RGBA")
    if os.path.exists(p + ".mcmeta"):
        im = im.crop((0, 0, im.width, im.width))
    return np.asarray(im, float) / 255

def _tex(tex, key):
    seen = 0
    while key and key.startswith("#") and seen < 20:
        key = tex.get(key[1:]); seen += 1
        if isinstance(key, dict): key = key.get("sprite")
    return key

def rotm(axis, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return np.array({"x": [[1,0,0],[0,c,-s],[0,s,c]], "y": [[c,0,s],[0,1,0],[-s,0,c]], "z": [[c,-s,0],[s,c,0],[0,0,1]]}[axis], float)

# corners in the order: uv (u0,v0) (u0,v1) (u1,v1) (u1,v0)
def _corners(face, f, t):
    x0, y0, z0 = f; x1, y1, z1 = t
    return np.array({
        "north": [(x1,y1,z0),(x1,y0,z0),(x0,y0,z0),(x0,y1,z0)],
        "south": [(x0,y1,z1),(x0,y0,z1),(x1,y0,z1),(x1,y1,z1)],
        "west":  [(x0,y1,z0),(x0,y0,z0),(x0,y0,z1),(x0,y1,z1)],
        "east":  [(x1,y1,z1),(x1,y0,z1),(x1,y0,z0),(x1,y1,z0)],
        "up":    [(x0,y1,z0),(x0,y1,z1),(x1,y1,z1),(x1,y1,z0)],
        "down":  [(x0,y0,z1),(x0,y0,z0),(x1,y0,z0),(x1,y0,z1)]}[face], float)

def _auto_uv(face, f, t):
    x0, y0, z0 = f; x1, y1, z1 = t
    return {"north": [16-x1,16-y1,16-x0,16-y0], "south": [x0,16-y1,x1,16-y0], "west": [z0,16-y1,z1,16-y0],
            "east": [16-z1,16-y1,16-z0,16-y0], "up": [x0,z0,x1,z1], "down": [x0,16-z1,x1,16-z0]}[face]

class Obj:
    """a model in a scene. x, y: blockstate rotation; mats: extra transforms (functions on Nx3 points in 0..16 space)"""
    def __init__(self, ref, pos=(0,0,0), x=0, y=0, z=0, spin=None, glow=False, tint=None, tex=None, light=1.0):
        self.ref, self.pos, self.x, self.y, self.z = ref, np.array(pos, float), x, y, z
        self.spin = spin        # (axis, degrees) applied before the blockstate rotation, about the block centre
        self.glow, self.tint, self.tex, self.light = glow, tint, tex or {}, light

def quads(o):
    m = model(o.ref); tex = dict(m["textures"]); tex.update(o.tex)
    R = rotm("y", -o.y) @ rotm("x", -o.x) @ rotm("z", o.z)
    if o.spin: R = R @ rotm(*o.spin)
    for e in m["elements"]:
        f, t = np.array(e["from"], float), np.array(e["to"], float)
        er = e.get("rotation"); ER = None
        if er and er.get("angle"):
            ER = rotm(er["axis"], er["angle"]); org = np.array(er["origin"], float)
            sc = np.ones(3)
            if er.get("rescale"):
                k = 1 / math.cos(math.radians(er["angle"])); sc[:] = k; sc["xyz".index(er["axis"])] = 1
        for face, fd in e.get("faces", {}).items():
            c = _corners(face, f, t)
            if ER is not None: c = ((c - org) * sc) @ ER.T + org
            uv = list(fd.get("uv", _auto_uv(face, f, t)))
            u0, v0, u1, v1 = uv
            uvs = [(u0,v0),(u0,v1),(u1,v1),(u1,v0)]
            k = (fd.get("rotation", 0) // 90) % 4
            uvs = uvs[k:] + uvs[:k]
            ref = _tex(tex, fd["texture"]) or "missingno"
            w = (c - 8) @ R.T + 8 + o.pos * 16
            n = np.cross(w[1] - w[0], w[3] - w[0]); ln = np.linalg.norm(n)
            if ln < 1e-9: continue
            n = n / ln
            nn = n * n
            shade = nn[0] * .6 + nn[2] * .8 + nn[1] * (1.0 if n[1] > 0 else .5)
            if o.glow or not e.get("shade", True): shade = 1.0
            yield w, np.array(uvs, float), ref, n, shade * o.light, o.tint if fd.get("tintindex", -1) >= 0 else None

def scene(objs, yaw=45, pitch=30, scale=8, pad=12, bg=None, ss=2, persp=0):
    """yaw: which way the camera looks from (45 = sees south and east... turn to taste). Returns an RGBA picture."""
    V = rotm("x", pitch) @ rotm("y", -yaw)
    qs = [q for o in objs for q in quads(o)]
    P = [(q[0] @ V.T) * [1, -1, 1] for q in qs]
    if not P: return Image.new("RGBA", (16, 16))
    allp = np.concatenate(P)
    lo, hi = allp[:, :2].min(0), allp[:, :2].max(0)
    s = scale * ss
    W, H = (np.ceil((hi - lo) * s) + 2 * pad * ss).astype(int)
    zb = np.full((H, W), -1e9); im = np.zeros((H, W, 4))
    late = []
    def draw(p, uvs, ref, shade, tint, blend=False):
        a = (p[:, :2] - lo) * s + pad * ss
        e1, e2 = a[1] - a[0], a[3] - a[0]                 # +v and +u directions
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 1e-6: return
        x0, y0 = np.maximum(np.floor(a.min(0)).astype(int), 0); x1, y1 = np.minimum(np.ceil(a.max(0)).astype(int) + 1, [W, H])
        yy, xx = np.mgrid[y0:y1, x0:x1]; dx, dy = xx + .5 - a[0, 0], yy + .5 - a[0, 1]
        al = (dx * e2[1] - dy * e2[0]) / det; be = (e1[0] * dy - e1[1] * dx) / det
        ins = (al >= 0) & (al <= 1) & (be >= 0) & (be <= 1)
        if not ins.any(): return
        z = p[0, 2] + al * (p[1, 2] - p[0, 2]) + be * (p[3, 2] - p[0, 2])
        uv = uvs[0] + al[..., None] * (uvs[1] - uvs[0]) + be[..., None] * (uvs[3] - uvs[0])
        T = texture(ref); th, tw = T.shape[:2]
        # keep samples just inside the face's own uv box, as the game's texture atlas does
        ulo, uhi = uvs.min(0), uvs.max(0)
        uv = np.clip(uv, ulo + 1e-4, uhi - 1e-4)
        c = T[np.clip((uv[..., 1] / 16 * th).astype(int), 0, th - 1), np.clip((uv[..., 0] / 16 * tw).astype(int), 0, tw - 1)]
        ok = ins & (c[..., 3] > .1) & (z > zb[y0:y1, x0:x1] + 1e-4)
        rgb = c[..., :3] * shade
        if tint is not None: rgb = rgb * np.array(tint)
        sub = im[y0:y1, x0:x1]; alp = c[..., 3:4]
        if (c[ok][:, 3] < .95).any() and not blend:
            late.append((p, uvs, ref, shade, tint)); ok &= c[..., 3] >= .95
        new = np.concatenate([rgb * alp + sub[..., :3] * (1 - alp), np.maximum(alp, sub[..., 3:4])], -1)
        sub[ok] = new[ok]
        if not blend or True: zb[y0:y1, x0:x1][ok & (c[..., 3] >= .95)] = z[ok & (c[..., 3] >= .95)]
    for q, p in zip(qs, P):
        nz = (q[3] @ V.T)[2]
        if nz <= 1e-6: continue
        draw(p, q[1], q[2], q[4], q[5])
    for l in list(late): draw(*l, blend=True)
    out = Image.fromarray((np.clip(im, 0, 1) * 255).astype(np.uint8), "RGBA").resize((W // ss, H // ss), Image.BOX)
    if bg:
        b = Image.new("RGBA", out.size, bg); b.alpha_composite(out); out = b
    return out

def row(imgs, gap=16, bg="#8fa3b5", labels=None, cols=None):
    from PIL import ImageDraw, ImageFont
    cols = cols or len(imgs); lab = 18 if labels else 0
    rows = [imgs[i:i + cols] for i in range(0, len(imgs), cols)]
    cw = [max((r[c].width for r in rows if c < len(r)), default=0) for c in range(cols)]
    rh = [max(i.height for i in r) + lab for r in rows]
    W = sum(cw) + gap * (cols + 1); H = sum(rh) + gap * (len(rows) + 1)
    out = Image.new("RGBA", (W, H), bg); d = ImageDraw.Draw(out); y = gap; k = 0
    for r, h in zip(rows, rh):
        x = gap
        for c, i in enumerate(r):
            out.alpha_composite(i, (x + (cw[c] - i.width) // 2, y + (h - lab - i.height)))
            if labels: d.text((x + cw[c] / 2, y + h - 4), labels[k], fill="white", anchor="ms", font=ImageFont.load_default(13))
            x += cw[c] + gap; k += 1
        y += h + gap
    return out

def atlas(refs, scale=10, cols=8, bg="#404652"):
    ims = []
    for r in refs:
        a = Image.fromarray((texture(r) * 255).astype(np.uint8), "RGBA"); k = scale if a.width <= 16 else max(1, scale * 16 // a.width)
        ims.append(a.resize((a.width * k, a.height * k), Image.NEAREST))
    return row(ims, 10, bg, [r.split("/", 1)[-1] for r in refs], cols)
