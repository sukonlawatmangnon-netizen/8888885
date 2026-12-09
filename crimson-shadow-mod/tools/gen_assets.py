#!/usr/bin/env python3
"""
สร้าง assets ทั้งหมดของมอดด้วยสคริปต์: geo, เท็กซ์เจอร์ (animated + glowmask), พาร์ติเคิล, ไอคอน,
animation.json, sounds.json, lang, สูตรคราฟต์, ไฟล์ shader.   รัน:  python3 tools/gen_assets.py
ต้องมี: pip install pillow numpy   (ใช้ตอนสร้างไฟล์เท่านั้น ไม่รวมใน jar)
"""
import json, math, os, random, sys
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import voxel_model as vm

MODID = 'crimsonshadow'
ROOT = vm.ROOT
RES = os.path.join(ROOT, 'src/main/resources')
AS = os.path.join(RES, 'assets', MODID)
DT = os.path.join(RES, 'data', MODID)


def w(path, data, mode='w'):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, mode) as f:
        f.write(data)


def wj(path, obj):
    w(path, json.dumps(obj, ensure_ascii=False, indent=1))


# ------------------------------------------------------------------ textures
FRAMES = 8


def swatch(name, frame):
    rgb, glow = vm.PAL[name]
    r = random.Random(hash(name) & 0xffff)
    a = np.zeros((32, 32, 3), float)
    base = np.array(rgb, float)
    for y in range(32):
        for x in range(32):
            n = 1 + (r.random() - 0.5) * 0.14
            c = base * n
            if name in ('gold', 'gold_l', 'gold_d', 'horn'):
                if (x + y) % 9 < 2:
                    c = c * 1.18
                if (x - y) % 13 == 0:
                    c = c * 0.82
            elif name in ('skin', 'skin_d'):
                if r.random() < 0.06:
                    c = c * 0.8
                if (x * 7 + y * 3) % 17 == 0:
                    c = c * 1.1
            elif name in ('white', 'white_d', 'rope'):
                if (x // 2 + y) % 6 == 0:
                    c = c * 0.93
            elif name in ('hair', 'hair_d'):
                if x % 3 == 0:
                    c = c * 0.92
                if (x + y // 3) % 7 == 0:
                    c = c * 0.96
            elif name in ('black', 'black_l', 'claw'):
                if (x + y) % 5 == 0:
                    c = c * 1.25 + 4
            elif name in ('eye', 'crack', 'cuff_red', 'red'):
                d = math.hypot(x - 15.5, y - 15.5) / 22
                c = c * (1 - 0.25 * d) + np.array([60, 40, 30]) * (1 - d) * 0.5
            elif name in ('dred', 'dred_d'):
                if r.random() < 0.08:
                    c = c * 1.4
            elif name == 'blood':
                ph = 2 * math.pi * frame / FRAMES
                v1 = math.sin(2 * math.pi * (2 * x + 1 * y) / 32 + ph)
                v2 = math.sin(2 * math.pi * (-1 * x + 3 * y) / 32 - ph * 2 + 1.3)
                v3 = math.sin(2 * math.pi * (3 * x - 2 * y) / 32 + ph + 0.4)
                v = (v1 + v2 + v3) / 3
                t = max(0.0, min(1.0, 0.5 + v * 0.9))
                dark = np.array([62, 4, 10], float)
                bright = np.array([222, 34, 38], float)
                c = dark * (1 - t) + bright * t
                if t > 0.82:
                    c = c + np.array([30, 25, 20])
            a[y, x] = np.clip(c, 0, 255)
    return a.astype(np.uint8)


def make_textures():
    frames = []
    for f in range(FRAMES):
        img = np.zeros((vm.TEX, vm.TEX, 4), np.uint8)
        img[..., 3] = 255
        for n in vm.NAMES:
            u, v = vm.swatch_uv(n)
            img[v:v + 32, u:u + 32, :3] = swatch(n, f)
        frames.append(img)
    sheet = np.concatenate(frames, axis=0)
    p = os.path.join(AS, 'textures/entity/crimson_shadow.png')
    os.makedirs(os.path.dirname(p), exist_ok=True)
    Image.fromarray(sheet, 'RGBA').save(p)
    wj(p + '.mcmeta', {"animation": {"frametime": 3, "interpolate": True}})
    # glowmask (eyes, cracks, bracer pattern, horns, bright red) - single frame
    g = np.zeros((vm.TEX, vm.TEX, 4), np.uint8)
    h = np.zeros((vm.TEX, vm.TEX, 4), np.uint8)
    for n in vm.NAMES:
        u, v = vm.swatch_uv(n)
        if vm.PAL[n][1] == 1 and n != 'blood' or n == 'red':
            g[v:v + 32, u:u + 32, :3] = swatch(n, 0)
            g[v:v + 32, u:u + 32, 3] = 255
        if n in ('hair', 'hair_d'):
            h[v:v + 32, u:u + 32, :3] = swatch(n, 0)
            h[v:v + 32, u:u + 32, 3] = 255
    Image.fromarray(g, 'RGBA').save(os.path.join(AS, 'textures/entity/crimson_shadow_glowmask.png'))
    Image.fromarray(h, 'RGBA').save(os.path.join(AS, 'textures/entity/crimson_shadow_hairglow.png'))
    # claw projectile texture (solid red block look)
    c = np.zeros((16, 16, 4), np.uint8)
    rr = random.Random(5)
    for y in range(16):
        for x in range(16):
            t = rr.random()
            c[y, x] = (int(150 + 80 * t), int(10 + 20 * t), int(16 + 20 * t), 255)
    Image.fromarray(c, 'RGBA').save(os.path.join(AS, 'textures/entity/claw.png'))


# ------------------------------------------------------------------ particles & icons
def px(arr, x, y, col):
    if 0 <= x < arr.shape[1] and 0 <= y < arr.shape[0]:
        arr[y, x] = col


def make_particles():
    d = os.path.join(AS, 'textures/particle')
    os.makedirs(d, exist_ok=True)
    # crimson cube (isometric-ish 12x12)
    a = np.zeros((12, 12, 4), np.uint8)
    for y in range(12):
        for x in range(12):
            if 2 <= x < 10 and 2 <= y < 10:
                col = (220, 30, 36, 255)
                if y < 4 or x < 4:
                    col = (255, 90, 80, 255)
                if y >= 8 or x >= 8:
                    col = (110, 8, 14, 255)
                px(a, x, y, col)
    Image.fromarray(a, 'RGBA').resize((48, 48), Image.NEAREST).save(os.path.join(d, 'crimson_cube.png'))
    # gold spark (4-point star)
    a = np.zeros((9, 9, 4), np.uint8)
    for i in range(9):
        k = 255 - abs(i - 4) * 40
        px(a, i, 4, (255, 220, 100, k))
        px(a, 4, i, (255, 220, 100, k))
    for dx, dy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
        px(a, 4 + dx, 4 + dy, (255, 240, 170, 200))
    px(a, 4, 4, (255, 255, 230, 255))
    Image.fromarray(a, 'RGBA').resize((36, 36), Image.NEAREST).save(os.path.join(d, 'gold_spark.png'))
    # red smoke puff
    a = np.zeros((16, 16, 4), np.uint8)
    r = random.Random(2)
    for y in range(16):
        for x in range(16):
            dd = math.hypot(x - 7.5, y - 7.5) / 8
            if dd < 1:
                al = int(255 * (1 - dd) ** 1.2 * (0.7 + 0.3 * r.random()))
                a[y, x] = (150 + int(60 * (1 - dd)), 12, 20, al)
    Image.fromarray(a, 'RGBA').save(os.path.join(d, 'red_smoke.png'))
    # rubble chunk
    a = np.zeros((8, 8, 4), np.uint8)
    for y in range(1, 7):
        for x in range(1, 7):
            if (x, y) in ((1, 1), (6, 1), (1, 6), (6, 6)):
                continue
            t = r.random()
            v = int(70 + 60 * t)
            a[y, x] = (v + 10, v, v + 6, 255)
    Image.fromarray(a, 'RGBA').resize((32, 32), Image.NEAREST).save(os.path.join(d, 'rubble.png'))
    for n in ('crimson_cube', 'gold_spark', 'red_smoke', 'rubble'):
        wj(os.path.join(AS, 'particles', n + '.json'), {"textures": [MODID + ":" + n]})


def make_icons():
    d = os.path.join(AS, 'textures/item')
    os.makedirs(d, exist_ok=True)
    # shadow crystal 16x16
    a = np.zeros((16, 16, 4), np.uint8)
    pts = [(7, 1), (8, 1), (6, 2), (7, 2), (8, 2), (9, 2), (5, 3), (6, 3), (7, 3), (8, 3), (9, 3), (10, 3), (4, 4), (5, 4), (6, 4), (7, 4), (8, 4), (9, 4), (10, 4), (11, 4)]
    for y in range(5, 11):
        for x in range(4 - (y - 5) // 3, 12 + (y - 5) // 3):
            pts.append((x, y))
    for y in range(11, 15):
        for x in range(5 + (y - 11), 11 - (y - 11)):
            pts.append((x, y))
    for (x, y) in pts:
        t = (x - 4) / 8
        col = (int(120 + 110 * (1 - t)), 8, 20, 255)
        if x in (4, 5) or y == 1:
            col = (255, 90, 90, 255)
        if x >= 10:
            col = (70, 4, 14, 255)
        px(a, x, y, col)
    for (x, y) in ((7, 5), (7, 6), (8, 4), (6, 7)):
        px(a, x, y, (255, 200, 190, 255))
    for (x, y) in [(x, y) for x in range(16) for y in range(16) if a[y, x, 3] and any(
            (0 <= x + dx < 16 and 0 <= y + dy < 16 and a[y + dy, x + dx, 3] == 0) or not (0 <= x + dx < 16 and 0 <= y + dy < 16)
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]:
        a[y, x, :3] = (a[y, x, :3] * 0.55).astype(np.uint8)
    Image.fromarray(a, 'RGBA').save(os.path.join(d, 'shadow_crystal.png'))
    # summoning sigil: gold disc with red fist rune
    a = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            dd = math.hypot(x - 7.5, y - 7.5)
            if dd < 7.6:
                col = (30, 24, 34, 255)
                if dd > 6.2:
                    col = (230, 180, 60, 255) if (x + y) % 3 else (160, 112, 28, 255)
                elif dd > 5.2:
                    col = (110, 8, 16, 255)
                px(a, x, y, col)
    for (x, y) in ((7, 4), (8, 4), (6, 5), (7, 5), (8, 5), (9, 5), (5, 6), (6, 6), (9, 6), (10, 6), (5, 7), (7, 7), (8, 7), (10, 7), (6, 8), (7, 8), (8, 8), (9, 8), (6, 9), (9, 9), (7, 10), (8, 10), (7, 11), (8, 11)):
        px(a, x, y, (240, 40, 40, 255))
    for (x, y) in ((7, 6), (8, 6), (7, 9), (8, 9)):
        px(a, x, y, (255, 200, 90, 255))
    Image.fromarray(a, 'RGBA').save(os.path.join(d, 'shadow_sigil.png'))
    for n in ('shadow_crystal', 'shadow_sigil'):
        wj(os.path.join(AS, 'models/item', n + '.json'), {"parent": "minecraft:item/generated", "textures": {"layer0": MODID + ":item/" + n}})
    wj(os.path.join(AS, 'models/item/crimson_shadow_spawn_egg.json'), {"parent": "minecraft:item/template_spawn_egg"})


# ------------------------------------------------------------------ animations
SA_F = {1: (0, 0, -8), 2: (0, 0, 8), 3: (0, 0, -6), 4: (0, 0, 6)}
SA_O = {1: (8, 0, -92), 2: (8, 0, 92), 3: (-14, 0, -52), 4: (-14, 0, 52)}


def B(i, rx=0, ry=0, rz=0):
    return ('B', i, (rx, ry, rz))


def resolve(v, variant):
    if isinstance(v, tuple) and v and v[0] == 'B':
        base = (SA_O if variant else SA_F)[v[1]]
        return [round(base[k] + v[2][k], 3) for k in range(3)]
    return [round(float(x), 3) for x in v]


def SAall(fn):
    return {'shadow_arm_%d' % i: fn(i) for i in range(1, 5)}


def sgn(i):
    return 1 if i % 2 == 1 else -1  # +X side (arm 1,3) -> fz negative outward


def anims():
    A = {}

    def add(name, length, loop, bones):
        A[name] = (length, loop, bones)

    def braids(t_pairs, amp=1.0):
        out = {}
        for i in range(1, 5):
            s = 1 if i % 2 == 1 else -1
            out['hair_braid_%d' % i] = {'rot': [(t, (a * amp, 0, b * amp * s)) for t, a, b in t_pairs]}
            out['hair_braid_%d_tip' % i] = {'rot': [(t, (a * amp * 1.4, 0, b * amp * s * 1.4)) for t, a, b in t_pairs]}
        return out
    sway = [(0, 0, 0), (1, 6, 3), (2, 0, 0)]
    # idle
    b = {'body': {'pos': [(0, (0, 0, 0)), (2, (0, -0.8, 0)), (4, (0, 0, 0))], 'rot': [(0, (1, 0, 0)), (2, (3, 0, 0)), (4, (1, 0, 0))]},
         'head': {'rot': [(0, (0, -3, 0)), (2, (-2, 3, 0)), (4, (0, -3, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (2, (-5, 0, -8)), (4, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (2, (-5, 0, 8)), (4, (0, 0, 4))]},
         'robe': {'rot': [(0, (0, 0, 0)), (2, (1.5, 0, 0)), (4, (0, 0, 0))]}}
    b.update(braids([(0, 0, 0), (2, 6, 3), (4, 0, 0)]))
    b.update(SAall(lambda i: {'rot': [(0, B(i)), (2, B(i, 5, 0, 4 * sgn(i))), (4, B(i))],
                              'pos': [(0, (0, 0, 0)), (2, (0, 1.5, 0)), (4, (0, 0, 0))]}))
    add('idle', 4.0, True, b)
    # walk
    b = {'legs': {'rot': [(0, (0, 0, 0))]},
         'leg_l': {'rot': [(0, (-28, 0, 0)), (0.5, (28, 0, 0)), (1, (-28, 0, 0))]},
         'leg_r': {'rot': [(0, (28, 0, 0)), (0.5, (-28, 0, 0)), (1, (28, 0, 0))]},
         'body': {'pos': [(0, (0, 0, 0)), (0.25, (0, -1.2, 0)), (0.5, (0, 0, 0)), (0.75, (0, -1.2, 0)), (1, (0, 0, 0))],
                  'rot': [(0, (4, -4, 0)), (0.5, (4, 4, 0)), (1, (4, -4, 0))]},
         'head': {'rot': [(0, (-2, 4, 0)), (0.5, (-2, -4, 0)), (1, (-2, 4, 0))]},
         'arm_l': {'rot': [(0, (22, 0, -5)), (0.5, (-22, 0, -5)), (1, (22, 0, -5))]},
         'arm_r': {'rot': [(0, (-22, 0, 5)), (0.5, (22, 0, 5)), (1, (-22, 0, 5))]},
         'robe': {'rot': [(0, (-4, 0, 0)), (0.5, (5, 0, 0)), (1, (-4, 0, 0))]}}
    b.update(braids([(0, 4, 2), (0.5, 10, 4), (1, 4, 2)]))
    b.update(SAall(lambda i: {'rot': [(0, B(i, 6, 0, 0)), (0.5, B(i, -6, 0, 3 * sgn(i))), (1, B(i, 6, 0, 0))]}))
    add('walk', 1.0, True, b)
    # run
    b = {'leg_l': {'rot': [(0, (-52, 0, 0)), (0.3, (52, 0, 0)), (0.6, (-52, 0, 0))]},
         'leg_r': {'rot': [(0, (52, 0, 0)), (0.3, (-52, 0, 0)), (0.6, (52, 0, 0))]},
         'body': {'rot': [(0, (24, -6, 0)), (0.3, (24, 6, 0)), (0.6, (24, -6, 0))],
                  'pos': [(0, (0, -2, 0)), (0.15, (0, 0, 0)), (0.3, (0, -2, 0)), (0.45, (0, 0, 0)), (0.6, (0, -2, 0))]},
         'head': {'rot': [(0, (-16, 0, 0)), (0.3, (-18, 0, 0)), (0.6, (-16, 0, 0))]},
         'arm_l': {'rot': [(0, (60, 0, -8)), (0.3, (30, 0, -8)), (0.6, (60, 0, -8))]},
         'arm_r': {'rot': [(0, (30, 0, 8)), (0.3, (60, 0, 8)), (0.6, (30, 0, 8))]},
         'robe': {'rot': [(0, (20, 0, 0)), (0.3, (26, 0, 0)), (0.6, (20, 0, 0))]}}
    b.update(braids([(0, 38, 4), (0.3, 48, 8), (0.6, 38, 4)]))
    b.update(SAall(lambda i: {'rot': [(0, B(i, 42, 0, 6 * sgn(i))), (0.3, B(i, 54, 0, 14 * sgn(i))), (0.6, B(i, 42, 0, 6 * sgn(i)))]}))
    add('run', 0.6, True, b)
    # dash (crouch 0.4s -> dash 0.3s -> skid)
    b = {'body': {'rot': [(0, (0, 0, 0)), (0.15, (18, 0, 0)), (0.4, (28, 0, 0)), (0.5, (74, 0, 0)), (0.7, (66, 0, 0)), (0.9, (6, 0, 0))],
                  'pos': [(0, (0, 0, 0)), (0.4, (0, -9, 0)), (0.5, (0, -4, -6)), (0.7, (0, -4, -6)), (0.9, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (0.4, (-16, 0, 0)), (0.5, (-52, 0, 0)), (0.9, (0, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (0.4, (50, 0, -16)), (0.5, (96, 0, -6)), (0.7, (96, 0, -6)), (0.9, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (0.4, (50, 0, 16)), (0.5, (96, 0, 6)), (0.7, (96, 0, 6)), (0.9, (0, 0, 4))]},
         'leg_l': {'rot': [(0, (0, 0, 0)), (0.4, (-30, 0, 0)), (0.5, (40, 0, 0)), (0.9, (0, 0, 0))]},
         'leg_r': {'rot': [(0, (0, 0, 0)), (0.4, (30, 0, 0)), (0.5, (-40, 0, 0)), (0.9, (0, 0, 0))]},
         'robe': {'rot': [(0, (0, 0, 0)), (0.4, (-10, 0, 0)), (0.5, (60, 0, 0)), (0.9, (0, 0, 0))]}}
    b.update(braids([(0, 0, 0), (0.4, -6, 0), (0.5, 64, 6), (0.9, 6, 0)]))
    b.update(SAall(lambda i: {'rot': [(0, B(i)), (0.4, B(i, 30, 0, 0)), (0.5, B(i, 70, 0, 8 * sgn(i))), (0.7, B(i, 60, 0, 8 * sgn(i))), (0.9, B(i))]}))
    add('dash', 0.9, False, b)
    # flurry: 6 punches at 0.5,0.65,0.8,0.95,1.1,1.25 s
    order = ['arm_l', 'shadow_arm_1', 'shadow_arm_3', 'arm_r', 'shadow_arm_2', 'shadow_arm_4']
    b = {'body': {'rot': [(0, (0, 0, 0)), (0.5, (-8, 0, 0)), (0.65, (6, -14, 0)), (0.8, (6, 14, 0)), (0.95, (6, -14, 0)), (1.1, (6, 14, 0)), (1.25, (6, -10, 0)), (1.6, (0, 0, 0))],
                  'pos': [(0, (0, 0, 0)), (0.5, (0, 0, 3)), (1.25, (0, -2, -3)), (1.6, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (0.5, (-12, 0, 0)), (1.25, (8, 0, 0)), (1.6, (0, 0, 0))]}}
    for k, bn in enumerate(order):
        tp = 0.5 + 0.15 * k
        if bn.startswith('arm_'):
            s = -1 if bn == 'arm_l' else 1
            rest = (0, 0, -4 * -s * -1) if False else (0, 0, 4 * s)
            ready = (-40, 0, 24 * s)
            pun = (-98, 0, 6 * s)
            b[bn] = {'rot': [(0, rest), (tp - 0.35, ready), (tp - 0.05, ready), (tp, pun), (tp + 0.14, ready), (1.6, rest)],
                     'pos': [(0, (0, 0, 0)), (tp - 0.05, (0, 0, 0)), (tp, (0, 0, -4)), (tp + 0.14, (0, 0, 0))]}
        else:
            i = int(bn[-1])
            s = sgn(i)
            ready = B(i, -70, 0, 30 * s) if False else B(i, -75, 0, 20 * s)
            pun = B(i, -92, 0, 4 * s)
            # arms start/end from their base pose; ready pose is absolute, so built via explicit lists
            b[bn] = {'rot': [(0, B(i)), (tp - 0.35, ('X', ready)), (tp - 0.05, ('X', ready)), (tp, ('X', pun)), (tp + 0.14, ('X', ready)), (1.6, B(i))],
                     'scale': [(0, (1, 1, 1)), (tp - 0.05, (1, 1, 1)), (tp, (1, 1.45, 1)), (tp + 0.14, (1, 1, 1))]}
    add('flurry', 1.6, False, b)
    # grab: extend 0..0.5, hold, pull to 0.8, slam at 0.9
    b = {'body': {'rot': [(0, (0, 0, 0)), (0.5, (-6, 0, 0)), (0.8, (-10, 0, 0)), (0.9, (36, 0, 0)), (1.0, (30, 0, 0)), (1.4, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (0.5, (-10, 0, 0)), (0.9, (22, 0, 0)), (1.4, (0, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (0.5, (-60, 0, -20)), (0.8, (-30, 0, -10)), (0.9, (-100, 0, -4)), (1.4, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (0.5, (-60, 0, 20)), (0.8, (-30, 0, 10)), (0.9, (-100, 0, 4)), (1.4, (0, 0, 4))]}}
    for i in (1, 2):
        s = sgn(i)
        b['shadow_arm_%d' % i] = {'rot': [(0, B(i)), (0.5, ('X', B(i, -88, 0, 30 * s))), (0.8, ('X', B(i, -70, 0, 14 * s))), (0.9, ('X', B(i, -110, 0, 4 * s))), (1.4, B(i))],
                                  'scale': [(0, (1, 1, 1)), (0.1, (1, 1, 1)), (0.5, (1, 2.1, 1)), (0.8, (1, 1.4, 1)), (1.0, (1, 1, 1))]}
    add('grab', 1.4, False, b)
    # ground slam
    b = {'body': {'rot': [(0, (0, 0, 0)), (0.4, (30, 0, 0)), (0.6, (-14, 0, 0)), (0.78, (-24, 0, 0)), (0.95, (46, 0, 0)), (1.2, (38, 0, 0)), (1.8, (0, 0, 0))],
                  'pos': [(0, (0, 0, 0)), (0.4, (0, -10, 0)), (0.6, (0, 0, 0)), (0.95, (0, -6, -2)), (1.2, (0, -8, 0)), (1.8, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (0.4, (-20, 0, 0)), (0.78, (-30, 0, 0)), (0.95, (26, 0, 0)), (1.8, (0, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (0.4, (40, 0, -10)), (0.6, (-165, 0, -12)), (0.78, (-175, 0, -10)), (0.95, (-50, 0, -4)), (1.8, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (0.4, (40, 0, 10)), (0.6, (-165, 0, 12)), (0.78, (-175, 0, 10)), (0.95, (-50, 0, 4)), (1.8, (0, 0, 4))]},
         'leg_l': {'rot': [(0, (0, 0, 0)), (0.4, (-40, 0, 0)), (0.6, (-60, 0, 0)), (0.95, (10, 0, 0)), (1.8, (0, 0, 0))]},
         'leg_r': {'rot': [(0, (0, 0, 0)), (0.4, (40, 0, 0)), (0.6, (-60, 0, 0)), (0.95, (10, 0, 0)), (1.8, (0, 0, 0))]}}
    b.update(braids([(0, 0, 0), (0.4, -8, 0), (0.7, 40, 14), (0.95, -30, 0), (1.8, 0, 0)]))
    b.update(SAall(lambda i: {'rot': [(0, B(i)), (0.4, B(i, 20, 0, 0)), (0.7, ('X', (-160, 0, -150 * sgn(i)))), (0.78, ('X', (-165, 0, -150 * sgn(i)))), (0.95, ('X', (-40, 0, -30 * sgn(i)))), (1.8, B(i))]}))
    add('ground_slam', 1.8, False, b)
    # whip (white mane lash): windup 0.4s, spin, recover
    b = {'root': {'rot': [(0, (0, 0, 0)), (0.4, (0, 18, 0)), (0.45, (0, 18, 0)), (0.85, (0, -342, 0)), (1.2, (0, -360, 0))]},
         'body': {'rot': [(0, (0, 0, 0)), (0.4, (-10, 0, 0)), (0.5, (14, 0, 0)), (1.2, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (0.4, (-30, 0, 0)), (0.5, (10, 0, 0)), (1.2, (0, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (0.4, (0, 0, -50)), (0.5, (0, 0, -95)), (0.85, (0, 0, -95)), (1.2, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (0.4, (0, 0, 50)), (0.5, (0, 0, 95)), (0.85, (0, 0, 95)), (1.2, (0, 0, 4))]},
         'robe': {'rot': [(0, (0, 0, 0)), (0.5, (0, 0, 0)), (0.7, (0, 0, 18)), (1.2, (0, 0, 0))]}}
    for i in range(1, 5):
        s = 1 if i % 2 == 1 else -1
        b['hair_braid_%d' % i] = {'rot': [(0, (0, 0, 0)), (0.4, (-20, 0, 10 * s)), (0.5, (0, 0, 88 * s)), (0.85, (0, 0, 92 * s)), (1.2, (0, 0, 0))]}
        b['hair_braid_%d_tip' % i] = {'rot': [(0, (0, 0, 0)), (0.5, (0, 0, 10 * s)), (0.7, (0, 0, -14 * s)), (1.2, (0, 0, 0))]}
    b.update(SAall(lambda i: {'rot': [(0, B(i)), (0.45, B(i, 0, 0, 18 * sgn(i)) if False else ('X', (0, 0, -100 * sgn(i)))), (0.85, ('X', (0, 0, -100 * sgn(i)))), (1.2, B(i))]}))
    add('whip', 1.2, False, b)
    # claw throw
    b = {'body': {'rot': [(0, (0, 0, 0)), (0.4, (-10, 28, 0)), (0.55, (14, -24, 0)), (0.8, (10, 0, 0)), (1.4, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (0.4, (-8, 0, 0)), (1.4, (0, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (0.4, (-30, 0, -30)), (0.55, (-90, 0, -10)), (1.4, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (0.4, (-30, 0, 30)), (0.55, (-90, 0, 10)), (1.4, (0, 0, 4))]}}
    for i in (1, 2):
        s = sgn(i)
        b['shadow_arm_%d' % i] = {'rot': [(0, B(i)), (0.4, ('X', (40, 0, -60 * s))), (0.55, ('X', (-95, 0, -10 * s))), (1.4, ('X', (-95, 0, -10 * s)))],
                                  'scale': [(0, (1, 1, 1)), (0.4, (1, 1, 1)), (0.56, (0.001, 0.001, 0.001)), (1.1, (0.001, 0.001, 0.001)), (1.3, (1, 1, 1))]}
    add('claw_throw', 1.4, False, b)
    # summon clones
    b = {'body': {'rot': [(0, (0, 0, 0)), (0.4, (-12, 0, 0)), (0.7, (-12, 0, 0)), (0.85, (16, 0, 0)), (1.6, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.4, (0, 2, 0)), (1.6, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (0.4, (-24, 0, 0)), (0.85, (14, 0, 0)), (1.6, (0, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (0.4, (-120, 0, -40)), (0.7, (-125, 0, -40)), (0.9, (-30, 0, -10)), (1.6, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (0.4, (-120, 0, 40)), (0.7, (-125, 0, 40)), (0.9, (-30, 0, 10)), (1.6, (0, 0, 4))]}}
    b.update(braids([(0, 0, 0), (0.4, -10, 14), (0.9, 8, 0), (1.6, 0, 0)]))
    b.update(SAall(lambda i: {'rot': [(0, B(i)), (0.4, ('X', (-30, 0, -125 * sgn(i)))), (0.7, ('X', (-30, 0, -128 * sgn(i)))), (0.9, ('X', (-10, 0, -40 * sgn(i)))), (1.6, B(i))]}))
    add('summon_clones', 1.6, False, b)
    # sky spears
    b = {'body': {'rot': [(0, (0, 0, 0)), (0.4, (-16, 0, 0)), (1.2, (-18, 0, 0)), (1.4, (20, 0, 0)), (1.8, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.4, (0, 3, 0)), (1.2, (0, 3, 0)), (1.8, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (0.4, (-34, 0, 0)), (1.2, (-34, 0, 0)), (1.4, (24, 0, 0)), (1.8, (0, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (0.4, (0, 0, -150)), (1.2, (0, 0, -152)), (1.4, (-30, 0, -20)), (1.8, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (0.4, (0, 0, 150)), (1.2, (0, 0, 152)), (1.4, (-30, 0, 20)), (1.8, (0, 0, 4))]}}
    b.update(braids([(0, 0, 0), (0.4, 10, 28), (1.2, 12, 30), (1.8, 0, 0)]))
    b.update(SAall(lambda i: {'rot': [(0, B(i)), (0.4, ('X', (0, 0, -(150 if i <= 2 else 120) * sgn(i)))), (1.2, ('X', (0, 0, -(155 if i <= 2 else 125) * sgn(i)))), (1.4, ('X', (-40, 0, -40 * sgn(i)))), (1.8, B(i))]}))
    add('sky_spears', 1.8, False, b)
    # domain cast
    b = {'body': {'rot': [(0, (0, 0, 0)), (0.6, (28, 0, 0)), (1.8, (30, 0, 0)), (2.4, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.6, (0, -14, 0)), (1.8, (0, -14, 0)), (2.4, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (0.6, (-6, 0, 0)), (1.8, (-8, 0, 0)), (2.4, (0, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (0.6, (-20, 0, -30)), (1.8, (-10, 0, -34)), (2.4, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (0.6, (-20, 0, 30)), (1.8, (-10, 0, 34)), (2.4, (0, 0, 4))]},
         'leg_l': {'rot': [(0, (0, 0, 0)), (0.6, (-70, 0, 0)), (1.8, (-70, 0, 0)), (2.4, (0, 0, 0))]},
         'leg_r': {'rot': [(0, (0, 0, 0)), (0.6, (20, 0, 0)), (1.8, (20, 0, 0)), (2.4, (0, 0, 0))]}}
    b.update(SAall(lambda i: {'rot': [(0, B(i)), (0.6, ('X', (-12, 0, -26 * sgn(i)))), (1.0, ('X', (-6, 0, -34 * sgn(i)))), (1.8, ('X', (-6, 0, -34 * sgn(i)))), (2.4, B(i))],
                              'scale': [(0, (1, 1, 1)), (0.6, (1, 1.15, 1)), (1.8, (1, 1.15, 1)), (2.4, (1, 1, 1))]}))
    add('domain_cast', 2.4, False, b)
    # phase 2 transform (3s)
    jit = [(0.5 + 0.05 * k, (1.2 * (1 if k % 2 else -1), 0, 0)) for k in range(0, 21)]
    b = {'body': {'rot': [(0, (0, 0, 0)), (0.5, (22, 0, 0)), (1.5, (26, 0, 0)), (1.7, (-20, 0, 0)), (2.4, (-8, 0, 0)), (3.0, (0, 0, 0))],
                  'pos': [(0, (0, 0, 0)), (0.5, (0, -6, 0))] + [(0.5 + 0.05 * k, (1.2 * (1 if k % 2 else -1), -6, 0)) for k in range(1, 20)] + [(1.5, (0, -6, 0)), (1.7, (0, 3, 0)), (3.0, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (0.5, (24, 0, 0)), (1.5, (30, 0, 0)), (1.7, (-34, 0, 0)), (3.0, (0, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (0.5, (30, 0, -14)), (1.5, (46, 0, -20)), (1.7, (-20, 0, -62)), (3.0, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (0.5, (30, 0, 14)), (1.5, (46, 0, 20)), (1.7, (-20, 0, 62)), (3.0, (0, 0, 4))]}}
    b.update(braids([(0, 0, 0), (1.5, 6, 2), (1.7, 40, 24), (3.0, 0, 0)]))
    b.update(SAall(lambda i: {'rot': [(0, ('X', SA_F[i])), (1.5, ('X', SA_F[i])), (1.62, ('X', tuple(SA_O[i][k] * (1.25 if k == 2 else 1) for k in range(3)))), (2.0, ('X', SA_O[i])), (3.0, ('X', SA_O[i]))]}))
    add('phase2_transform', 3.0, False, b)
    # phase 3 transform
    b = {'body': {'rot': [(0, (0, 0, 0)), (0.8, (-18, 0, 0)), (2.2, (-20, 0, 0)), (3.0, (0, 0, 0))], 'pos': [(0, (0, 0, 0)), (0.8, (0, 3, 0)), (2.2, (0, 3, 0)), (3.0, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (0.8, (-38, 0, 0)), (2.2, (-36, 0, 0)), (3.0, (0, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (0.8, (-10, 0, -74)), (2.2, (-12, 0, -78)), (3.0, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (0.8, (-10, 0, 74)), (2.2, (-12, 0, 78)), (3.0, (0, 0, 4))]}}
    b.update(braids([(0, 0, 0), (0.8, 20, 40), (2.2, 22, 44), (3.0, 0, 0)]))
    b.update(SAall(lambda i: {'rot': [(0, B(i)), (0.8, ('X', (-10, 0, -(120 if i <= 2 else 80) * sgn(i)))), (2.2, ('X', (-10, 0, -(124 if i <= 2 else 84) * sgn(i)))), (3.0, B(i))]}))
    add('phase3_transform', 3.0, False, b)
    # ultimate charge (hold last frame via Java thenPlayAndHold)
    trem = [(0.2 * k, (0.6 * (1 if k % 2 else -1), 0.8, 0)) for k in range(0, 16)]
    b = {'body': {'rot': [(0, (0, 0, 0)), (0.6, (-14, 0, 0)), (3.0, (-14, 0, 0))], 'pos': [(0, (0, 0, 0))] + [(0.6 + 0.1 * k, (0.5 * (1 if k % 2 else -1), 0, 0)) for k in range(0, 24)]},
         'head': {'rot': [(0, (0, 0, 0)), (0.6, (-30, 0, 0)), (3.0, (-30, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (0.6, (-10, 0, -140)), (3.0, (-14, 0, -150))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (0.6, (-10, 0, 140)), (3.0, (-14, 0, 150))]},
         'leg_l': {'rot': [(0, (0, 0, 0)), (0.6, (-12, 0, 0)), (3.0, (-12, 0, 0))]},
         'leg_r': {'rot': [(0, (0, 0, 0)), (0.6, (14, 0, 0)), (3.0, (14, 0, 0))]}}
    b.update(braids([(0, 0, 0), (0.6, 24, 40), (3.0, 28, 46)]))
    b.update(SAall(lambda i: {'rot': [(0, B(i)), (0.6, ('X', (-6, 0, -(140 if i <= 2 else 100) * sgn(i)))), (3.0, ('X', (-6, 0, -(150 if i <= 2 else 110) * sgn(i))))],
                              'scale': [(0, (1, 1, 1)), (0.6, (1, 1.12, 1)), (3.0, (1, 1.2, 1))]}))
    add('ultimate_charge', 3.0, False, b)
    # ultimate strike: 12 rapid punches (0.1667 s apart) then slam at 2.1s
    b = {'body': {'rot': [(0, (0, 0, 0))] + [(0.1667 * k + 0.08, (8, 16 * (1 if k % 2 else -1), 0)) for k in range(12)] + [(1.9, (-20, 0, 0)), (2.1, (50, 0, 0)), (2.5, (0, 0, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (1.9, (-30, 0, 0)), (2.1, (30, 0, 0)), (2.5, (0, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4))] + [(0.1667 * k, (-96 if k % 2 == 0 else -30, 0, -4)) for k in range(12)] + [(1.9, (-170, 0, -20)), (2.1, (-40, 0, -6)), (2.5, (0, 0, -4))]},
         'arm_r': {'rot': [(0, (0, 0, 4))] + [(0.1667 * k, (-30 if k % 2 == 0 else -96, 0, 4)) for k in range(12)] + [(1.9, (-170, 0, 20)), (2.1, (-40, 0, 6)), (2.5, (0, 0, 4))]}}
    b.update(SAall(lambda i: {'rot': [(0, B(i))] + [(0.1667 * k, ('X', (-92 if (k + i) % 2 else -40, 0, -10 * sgn(i)))) for k in range(12)] + [(1.9, ('X', (-160, 0, -40 * sgn(i)))), (2.1, ('X', (-40, 0, -30 * sgn(i)))), (2.5, B(i))],
                              'scale': [(0, (1, 1, 1)), (1.9, (1, 1.2, 1)), (2.1, (1, 1, 1))]}))
    add('ultimate_strike', 2.5, False, b)
    # death (4s, hold last)
    b = {'root': {'rot': [(0, (0, 0, 0)), (2.0, (0, 0, 0)), (3.0, (84, 0, 0)), (4.0, (88, 0, 0))], 'pos': [(0, (0, 0, 0)), (2.0, (0, 0, 0)), (3.0, (0, 0, -4)), (4.0, (0, 0, -4))]},
         'body': {'rot': [(0, (0, 0, 0)), (1.0, (14, 0, 0)), (2.0, (20, 0, 0)), (4.0, (14, 0, 0))],
                  'pos': [(0, (0, 0, 0)), (1.0, (0, -4, 0)), (2.0, (0, -14, 0)), (4.0, (0, -14, 0))]},
         'head': {'rot': [(0, (0, 0, 0)), (1.0, (28, 0, 0)), (2.0, (42, 0, 0)), (4.0, (36, 0, 0))]},
         'arm_l': {'rot': [(0, (0, 0, -4)), (1.0, (10, 0, -20)), (2.0, (-30, 0, -10)), (4.0, (-40, 0, -14))]},
         'arm_r': {'rot': [(0, (0, 0, 4)), (1.0, (10, 0, 20)), (2.0, (-30, 0, 10)), (4.0, (-40, 0, 14))]},
         'leg_l': {'rot': [(0, (0, 0, 0)), (1.0, (0, 0, 0)), (2.0, (-80, 0, 0)), (4.0, (-80, 0, 0))]},
         'leg_r': {'rot': [(0, (0, 0, 0)), (1.0, (0, 0, 0)), (2.0, (30, 0, 0)), (4.0, (30, 0, 0))]},
         'robe': {'rot': [(0, (0, 0, 0)), (2.0, (-8, 0, 0)), (4.0, (-8, 0, 0))], 'pos': [(0, (0, 0, 0)), (2.0, (0, -12, 0)), (4.0, (0, -12, 0))]}}
    b.update(braids([(0, 0, 0), (2.0, -6, 0), (3.0, 20, 10), (4.0, 4, 2)]))
    b.update(SAall(lambda i: {'rot': [(0, B(i)), (0.5, B(i, 0, 0, 8 * sgn(i))), (1.4, ('X', SA_O[i]))],
                              'scale': [(0, (1, 1, 1)), (0.6, (1, 1, 1)), (1.5, (0.001, 0.001, 0.001)), (4.0, (0.001, 0.001, 0.001))]}))
    add('death', 4.0, False, b)
    return A


def export_anims():
    A = anims()
    out = {}
    for variant in (0, 1):
        for name, (length, loop, bones) in A.items():
            bb = {}
            for bn, ch in bones.items():
                e = {}
                for key, jk in (('rot', 'rotation'), ('pos', 'position'), ('scale', 'scale')):
                    if key in ch:
                        kfs = {}
                        for t, v in ch[key]:
                            if isinstance(v, tuple) and v and v[0] == 'X':
                                v = v[1]
                                if isinstance(v, tuple) and v and v[0] == 'B':
                                    vv = [round(float(x), 3) for x in v[2]]  # absolute pose
                                else:
                                    vv = [round(float(x), 3) for x in v]
                                kfs['%.4f' % t] = vv
                            else:
                                kfs['%.4f' % t] = resolve(v, variant)
                        e[jk] = kfs
                bb[bn] = e
            if variant == 1:
                for i in range(1, 5):
                    k = 'shadow_arm_%d' % i
                    if k not in bb or 'rotation' not in bb[k]:
                        bb.setdefault(k, {})['rotation'] = {'0.0': list(SA_O[i])}
            else:
                for i in range(1, 5):
                    k = 'shadow_arm_%d' % i
                    if k not in bb or 'rotation' not in bb[k]:
                        bb.setdefault(k, {})['rotation'] = {'0.0': list(SA_F[i])}
            key = 'animation.crimson_shadow.' + name + ('_p2' if variant else '')
            out[key] = {"loop": bool(loop), "animation_length": length, "bones": bb}
    wj(os.path.join(AS, 'animations/entity/crimson_shadow.animation.json'), {"format_version": "1.8.0", "animations": out})
    return len(out)


# ------------------------------------------------------------------ sounds
V = 'minecraft:'
SND = {
    'spawn': [('entity.wither.spawn', .9, .5), ('entity.ender_dragon.growl', 1.0, .5), ('entity.warden.emerge', .8, .7)],
    'rush_charge': [('entity.warden.attack_impact', .9, .5), ('block.beacon.power_select', .9, .6), ('entity.ender_dragon.growl', .6, .9)],
    'rush_dash': [('entity.ender_dragon.flap', 1.4, .55), ('entity.warden.sonic_boom', .6, 1.5), ('entity.lightning_bolt.thunder', .45, 1.9)],
    'rush_explode': [('entity.generic.explode', 1.0, .55), ('entity.warden.sonic_boom', .6, .8), ('block.respawn_anchor.deplete', .8, .5)],
    'barrage_raise': [('entity.warden.roar', .6, 1.0), ('block.beacon.activate', .8, .8), ('entity.ender_dragon.flap', 1.0, .6)],
    'punch': [('entity.warden.attack_impact', 1.0, .7), ('entity.generic.explode', .5, 1.2), ('entity.player.attack.crit', .9, .6)],
    'grasp_extend': [('entity.evoker.cast_spell', 1.0, .5), ('entity.warden.tendril_clicks', 1.0, .6), ('entity.ender_dragon.growl', .4, 1.0)],
    'grasp_slam': [('entity.generic.explode', 1.1, .5), ('entity.iron_golem.damage', 1.0, .5), ('entity.warden.sonic_boom', .5, .6)],
    'slam_jump': [('entity.ender_dragon.flap', 1.2, .5), ('entity.warden.step', 1.2, .5), ('block.anvil.land', .7, .5)],
    'slam_impact': [('entity.generic.explode', 1.4, .45), ('entity.lightning_bolt.impact', 1.0, .6), ('entity.warden.sonic_boom', .8, .55)],
    'storm_step': [('entity.warden.step', 1.0, .6), ('entity.ravager.step', 1.0, .6), ('block.sculk_shrieker.shriek', .25, 1.4)],
    'claw_throw': [('entity.ender_dragon.flap', 1.0, .9), ('item.trident.throw', 1.0, .5), ('entity.warden.attack_impact', .6, .8)],
    'claw_catch': [('item.trident.return', 1.0, .5), ('entity.iron_golem.attack', 1.0, .6), ('entity.player.attack.sweep', .8, .6)],
    'legion_summon': [('entity.evoker.prepare_summon', 1.0, .5), ('entity.wither.ambient', .8, .5), ('block.portal.trigger', .5, 1.2)],
    'legion_strike': [('entity.vex.charge', 1.0, .6), ('entity.warden.attack_impact', .7, .8), ('entity.player.attack.sweep', .9, .7)],
    'lash': [('entity.player.attack.sweep', 1.2, .5), ('entity.ender_dragon.flap', 1.0, .7), ('entity.warden.attack_impact', .7, .9)],
    'spear_warn': [('block.beacon.deactivate', .8, .6), ('entity.evoker.cast_spell', .7, .6), ('block.sculk_shrieker.shriek', .3, .7)],
    'spear_impact': [('entity.generic.explode', 1.0, .6), ('entity.lightning_bolt.thunder', .8, .7), ('block.respawn_anchor.deplete', .6, .6)],
    'domain_open': [('block.end_portal.spawn', 1.0, .6), ('entity.warden.roar', .9, .6), ('entity.wither.spawn', .6, .6)],
    'ult_charge': [('block.beacon.ambient', 1.4, .5), ('entity.warden.heartbeat', 1.4, .5), ('entity.ender_dragon.growl', 1.0, .4)],
    'ult_teleport': [('entity.enderman.teleport', 1.0, .6), ('entity.warden.sonic_boom', .35, 1.6), ('entity.player.attack.crit', 1.0, .5)],
    'ult_final': [('entity.generic.explode', 1.5, .4), ('entity.lightning_bolt.thunder', 1.4, .5), ('entity.ender_dragon.death', .7, .6)],
    'phase2': [('entity.generic.explode', 1.2, .5), ('entity.warden.roar', 1.0, .7), ('entity.ender_dragon.growl', 1.0, .6)],
    'phase3': [('entity.ender_dragon.death', .8, .5), ('entity.warden.roar', 1.2, .5), ('entity.lightning_bolt.thunder', 1.2, .5)],
    'hurt': [('entity.iron_golem.hurt', 1.0, .55), ('entity.warden.hurt', .8, .7), ('entity.player.attack.knockback', .7, .6)],
    'death': [('entity.ender_dragon.death', 1.0, .55), ('entity.warden.death', 1.0, .6), ('entity.wither.death', .8, .5)],
    'voice_start': [('entity.warden.roar', .8, .65), ('entity.ravager.roar', 1.0, .5), ('entity.wither.ambient', .7, .5)],
    'voice_rush': [('entity.ravager.roar', .8, .7), ('entity.warden.attack_impact', .5, .8), ('entity.wither.ambient', .6, .6)],
    'voice_barrage': [('entity.warden.roar', .7, .8), ('entity.ravager.roar', .8, .65), ('entity.wither.ambient', .6, .6)],
    'voice_p2': [('entity.warden.roar', 1.0, .6), ('entity.ravager.roar', 1.0, .5), ('entity.ender_dragon.growl', .8, .6)],
    'voice_legion': [('entity.wither.ambient', .9, .5), ('entity.ravager.roar', .7, .6), ('entity.warden.roar', .6, .8)],
    'voice_p3': [('entity.ender_dragon.growl', 1.0, .5), ('entity.warden.roar', 1.0, .5), ('entity.ravager.roar', 1.0, .45)],
    'voice_ult': [('entity.warden.roar', 1.0, .5), ('entity.ender_dragon.growl', .9, .45), ('entity.wither.ambient', .8, .4)],
    'voice_death': [('entity.warden.death', 1.0, .6), ('entity.ender_dragon.growl', .7, .5), ('entity.wither.death', .6, .6)],
}


def make_sounds():
    out = {}
    for name, layers in SND.items():
        for k, (ev, vol, pit) in enumerate(layers):
            key = name if k == 0 else name + '_' + 'bc'[k - 1]
            entry = {"sounds": [{"name": V + ev, "type": "event", "volume": vol, "pitch": pit}]}
            if k == 0 and not name.startswith('voice'):
                entry["subtitle"] = "subtitles.%s.%s" % (MODID, name)
            out[key] = entry
    wj(os.path.join(AS, 'sounds.json'), out)
    return list(SND)


# ------------------------------------------------------------------ lang
LINES = {
    'start': "ผู้กล้าหาญสู่ดินแดนของข้าอย่างนั้นหรือ เงาของข้าจะกลืนเจ้า",
    'rush': "ช้าเกินไป",
    'barrage': "หกกรของข้า เจ้าหลบได้กี่หมัด",
    'p2': "เงาแดง จงตื่น",
    'legion': "เจ้าไม่อาจหนีเงาของตัวเอง",
    'p3': "ข้าจะไม่ยอมแพ้ ในนามของผู้พิทักษ์",
    'ult': "จงมืดมิดไปพร้อมกับเงา",
    'death': "โลกบล็อก... ยังต้องการผู้พิทักษ์...",
}
LINES_EN = {
    'start': "You dare enter my land? My shadow shall devour you.",
    'rush': "Too slow.",
    'barrage': "Six arms. How many fists can you dodge?",
    'p2': "Crimson shadows... awaken.",
    'legion': "You cannot flee from your own shadow.",
    'p3': "I will not yield. In the name of the Guardian.",
    'ult': "Be swallowed by darkness, along with the shadow.",
    'death': "Blockworld... still needs a Guardian...",
}


def make_lang(sound_names):
    th = {
        "entity.crimsonshadow.crimson_shadow": "ผู้พิทักษ์เงาแดงแห่งโลกบล็อก",
        "entity.crimsonshadow.shadow_clone": "ร่างเงาแดง",
        "entity.crimsonshadow.afterimage": "ภาพติดตาเงาแดง",
        "entity.crimsonshadow.claw_projectile": "จักรกรงเล็บแดง",
        "item.crimsonshadow.crimson_shadow_spawn_egg": "ไข่เสก ผู้พิทักษ์เงาแดง",
        "item.crimsonshadow.shadow_sigil": "ตราเรียกเงาแดง",
        "item.crimsonshadow.shadow_crystal": "ผลึกเงาแดง",
        "item.crimsonshadow.shadow_sigil.tooltip": "ใช้บนพื้นเพื่อเรียก ราชันหมัดเงา",
        "item.crimsonshadow.shadow_sigil.tooltip2": "ต้องมีพื้นที่โล่งกว้างและท้องฟ้าเหนือหัว",
        "itemGroup.crimsonshadow": "ผู้พิทักษ์เงาแดง",
        "crimsonshadow.title": "ราชันหมัดเงา",
        "crimsonshadow.boss.name": "ผู้พิทักษ์เงาแดงแห่งโลกบล็อก",
        "crimsonshadow.boss.title": "ราชันหมัดเงา",
        "crimsonshadow.phase.1": "ผู้พิทักษ์",
        "crimsonshadow.phase.2": "เงาแดงตื่น",
        "crimsonshadow.phase.3": "ลมหายใจสุดท้ายของผู้พิทักษ์",
        "crimsonshadow.sigil.fail": "ไม่สามารถเรียกบอสที่นี่ได้ (พื้นที่ไม่เพียงพอหรือบอสยังอยู่ในโลกนี้)",
        "crimsonshadow.config.title": "ผู้พิทักษ์เงาแดง",
    }
    en = {
        "entity.crimsonshadow.crimson_shadow": "Crimson Shadow Guardian",
        "entity.crimsonshadow.shadow_clone": "Crimson Shadow Clone",
        "entity.crimsonshadow.afterimage": "Crimson Afterimage",
        "entity.crimsonshadow.claw_projectile": "Crimson Claw Cyclone",
        "item.crimsonshadow.crimson_shadow_spawn_egg": "Crimson Shadow Guardian Spawn Egg",
        "item.crimsonshadow.shadow_sigil": "Crimson Shadow Sigil",
        "item.crimsonshadow.shadow_crystal": "Crimson Shadow Crystal",
        "item.crimsonshadow.shadow_sigil.tooltip": "Use on the ground to summon the King of Shadow Fists",
        "item.crimsonshadow.shadow_sigil.tooltip2": "Needs open space and sky above",
        "itemGroup.crimsonshadow": "Crimson Shadow Guardian",
        "crimsonshadow.title": "King of Shadow Fists",
        "crimsonshadow.boss.name": "Crimson Shadow Guardian",
        "crimsonshadow.boss.title": "King of Shadow Fists",
        "crimsonshadow.phase.1": "The Guardian",
        "crimsonshadow.phase.2": "Crimson Shadow Awakens",
        "crimsonshadow.phase.3": "The Guardian's Last Breath",
        "crimsonshadow.sigil.fail": "Cannot summon the boss here (not enough room, or the boss is already in this world)",
        "crimsonshadow.config.title": "Crimson Shadow Guardian",
    }
    for k, v in LINES.items():
        th['crimsonshadow.line.' + k] = v
    for k, v in LINES_EN.items():
        en['crimsonshadow.line.' + k] = v
    pretty = {"spawn": "Guardian awakens", "rush_charge": "Shadow Rush charges", "rush_dash": "Shadow Rush", "rush_explode": "Afterimage explodes",
              "barrage_raise": "Arms raised", "punch": "Crimson punch", "grasp_extend": "Shadow hands reach", "grasp_slam": "Soul Grasp slam",
              "slam_jump": "Guardian leaps", "slam_impact": "World Shaker", "storm_step": "Shadow step", "claw_throw": "Claws thrown", "claw_catch": "Claws return",
              "legion_summon": "Shadows gather", "legion_strike": "Shadows strike", "lash": "White Mane Lash", "spear_warn": "Spears gather",
              "spear_impact": "Crimson spear lands", "domain_open": "Crimson Domain opens", "ult_charge": "Eclipse gathers", "ult_teleport": "Shadow teleports",
              "ult_final": "Crimson Eclipse", "phase2": "Shadows awaken", "phase3": "Last breath", "hurt": "Guardian hurt", "death": "Guardian falls"}
    pretty_th = {"spawn": "ผู้พิทักษ์ตื่น", "rush_charge": "เงาพุ่งกำลังรวมพลัง", "rush_dash": "เงาพุ่งทะลวงฟ้า", "rush_explode": "ภาพติดตาระเบิด",
                 "barrage_raise": "ยกแขนทั้งหก", "punch": "หมัดเงาแดง", "grasp_extend": "มือเงายื่นออก", "grasp_slam": "มือเงาฉุดวิญญาณกระแทก",
                 "slam_jump": "ผู้พิทักษ์กระโดด", "slam_impact": "ทุบพื้นสะท้านโลก", "storm_step": "ก้าวเงา", "claw_throw": "ปากรงเล็บ", "claw_catch": "กรงเล็บกลับมา",
                 "legion_summon": "เงารวมตัว", "legion_strike": "เงาพุ่งโจมตี", "lash": "แส้เกศาขาวพิฆาต", "spear_warn": "หอกรวมตัว",
                 "spear_impact": "หอกเงาแดงตกลงพื้น", "domain_open": "อาณาเขตเงาแดงเปิด", "ult_charge": "สุริยคราสกำลังรวมตัว", "ult_teleport": "เทเลพอร์ตเงา",
                 "ult_final": "เงาแดงกลืนโลก", "phase2": "เงาแดงตื่น", "phase3": "ลมหายใจสุดท้าย", "hurt": "ผู้พิทักษ์บาดเจ็บ", "death": "ผู้พิทักษ์ล้มลง"}
    for n in sound_names:
        if n in pretty:
            en['subtitles.crimsonshadow.' + n] = pretty[n]
            th['subtitles.crimsonshadow.' + n] = pretty_th[n]
    wj(os.path.join(AS, 'lang/th_th.json'), th)
    wj(os.path.join(AS, 'lang/en_us.json'), en)


# ------------------------------------------------------------------ data + shader
def make_data():
    wj(os.path.join(DT, 'recipes/shadow_sigil.json'), {
        "type": "minecraft:crafting_shaped",
        "category": "misc",
        "pattern": ["ETE", "NSN", "COC"],
        "key": {
            "E": {"item": "minecraft:echo_shard"},
            "T": {"item": "minecraft:totem_of_undying"},
            "N": {"item": "minecraft:netherite_ingot"},
            "S": {"item": "minecraft:nether_star"},
            "C": {"item": "minecraft:crying_obsidian"},
            "O": {"item": "minecraft:dragon_breath"}},
        "result": {"item": MODID + ":shadow_sigil", "count": 1}})


def make_shaders():
    # post effect chain: chromatic aberration + shockwave ripple (vanilla PostChain)
    base = os.path.join(AS, 'shaders')
    # passes are added from code (ShaderFx) so that uniforms can be set every frame
    wj(os.path.join(base, 'post/crimson_shock.json'), {"targets": [], "passes": []})
    wj(os.path.join(base, 'program/crimson_shock.json'), {
        "blend": {"func": "add", "srcrgb": "one", "dstrgb": "zero"},
        "vertex": "sobel", "fragment": MODID + ":crimson_shock",
        "attributes": ["Position"],
        "samplers": [{"name": "DiffuseSampler"}],
        "uniforms": [
            {"name": "ProjMat", "type": "matrix4x4", "count": 16, "values": [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]},
            {"name": "InSize", "type": "float", "count": 2, "values": [1.0, 1.0]},
            {"name": "OutSize", "type": "float", "count": 2, "values": [1.0, 1.0]},
            {"name": "Strength", "type": "float", "count": 1, "values": [0.0]},
            {"name": "Radius", "type": "float", "count": 1, "values": [0.0]},
            {"name": "Aberration", "type": "float", "count": 1, "values": [0.0]}]})
    w(os.path.join(base, 'program/crimson_shock.fsh'), """#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
uniform float Strength;
uniform float Radius;
uniform float Aberration;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 c = vec2(0.5, 0.5);
    vec2 d = texCoord - c;
    float dist = length(d);
    // expanding ripple ring (shockwave)
    float ring = exp(-pow((dist - Radius) * 14.0, 2.0)) * Strength;
    vec2 off = normalize(d + vec2(0.00001)) * ring * 0.035;
    vec2 uv = texCoord - off;
    // slight chromatic aberration towards the edges
    float ab = Aberration * dist * 0.02;
    float r = texture(DiffuseSampler, uv + normalize(d + vec2(0.00001)) * ab).r;
    float g = texture(DiffuseSampler, uv).g;
    float b = texture(DiffuseSampler, uv - normalize(d + vec2(0.00001)) * ab).b;
    fragColor = vec4(r, g, b, 1.0);
}
""")


def make_sound_slot_readme():
    w(os.path.join(AS, 'sounds/README_replace_with_ogg.txt'),
      "Replace vanilla layers with your own .ogg:\n"
      "1) put e.g. rush_dash.ogg in assets/crimsonshadow/sounds/custom/\n"
      "2) edit assets/crimsonshadow/sounds.json, change the entry of \"rush_dash\" to:\n"
      '   {"sounds": [{"name": "crimsonshadow:custom/rush_dash", "volume": 1.0}]}\n'
      "(no 'type':'event' for own files). Each logical sound has up to 3 layers: name, name_b, name_c.\n")


if __name__ == '__main__':
    t, per = vm.export_geo(vm.GEO_PATH)
    print('geo cubes:', t)
    make_textures()
    make_particles()
    make_icons()
    print('animations:', export_anims())
    names = make_sounds()
    make_lang(names)
    make_data()
    make_shaders()
    make_sound_slot_readme()
    print('assets generated')
