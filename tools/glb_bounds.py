"""Reads every .glb under a folder and prints its size (metres, as authored) as JSON.
Used to fit each model to the height the web build gave it, since the PICO app has no Box3 helper.
Usage: python3 tools/glb_bounds.py source-webxr/assets/models > app/src/main/assets-gen/model_bounds.json"""
import json, os, struct, sys
import math

def mmul(a, b):  # column-major 4x4
    out = [0.0] * 16
    for c in range(4):
        for r in range(4):
            out[c * 4 + r] = sum(a[k * 4 + r] * b[c * 4 + k] for k in range(4))
    return out

def trs(n):
    if 'matrix' in n: return [float(x) for x in n['matrix']]
    t = n.get('translation', [0, 0, 0]); q = n.get('rotation', [0, 0, 0, 1]); s = n.get('scale', [1, 1, 1])
    x, y, z, w = q
    r = [1 - 2 * (y * y + z * z), 2 * (x * y + z * w), 2 * (x * z - y * w), 0,
         2 * (x * y - z * w), 1 - 2 * (x * x + z * z), 2 * (y * z + x * w), 0,
         2 * (x * z + y * w), 2 * (y * z - x * w), 1 - 2 * (x * x + y * y), 0,
         0, 0, 0, 1]
    for c in range(3):
        for k in range(3): r[c * 4 + k] *= s[c]
    r[12], r[13], r[14] = t
    return r

def apply(m, p):
    return [m[0] * p[0] + m[4] * p[1] + m[8] * p[2] + m[12], m[1] * p[0] + m[5] * p[1] + m[9] * p[2] + m[13], m[2] * p[0] + m[6] * p[1] + m[10] * p[2] + m[14]]

def bounds(path):
    with open(path, 'rb') as f: data = f.read()
    magic, ver, length = struct.unpack_from('<III', data, 0)
    if magic != 0x46546C67: return None
    clen, ctype = struct.unpack_from('<II', data, 12)
    g = json.loads(data[20:20 + clen])
    lo = [math.inf] * 3; hi = [-math.inf] * 3
    I = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]
    def walk(ni, parent):
        n = g['nodes'][ni]; m = mmul(parent, trs(n))
        if 'mesh' in n:
            for prim in g['meshes'][n['mesh']]['primitives']:
                acc = g['accessors'][prim['attributes']['POSITION']]
                mn, mx = acc.get('min'), acc.get('max')
                if not mn: continue
                for cx in (mn[0], mx[0]):
                    for cy in (mn[1], mx[1]):
                        for cz in (mn[2], mx[2]):
                            p = apply(m, [cx, cy, cz])
                            for i in range(3): lo[i] = min(lo[i], p[i]); hi[i] = max(hi[i], p[i])
        for c in n.get('children', []): walk(c, m)
    scene = g['scenes'][g.get('scene', 0)]
    for ni in scene['nodes']: walk(ni, I)
    if lo[0] == math.inf: return None
    return {'min': [round(v, 5) for v in lo], 'max': [round(v, 5) for v in hi]}

root = sys.argv[1]; out = {}
for d, _, files in os.walk(root):
    for fn in sorted(files):
        if fn.endswith('.glb'):
            p = os.path.join(d, fn); b = bounds(p)
            if b: out[os.path.relpath(p, root).replace(os.sep, '/')] = b
print(json.dumps(out, indent=0, sort_keys=True))
