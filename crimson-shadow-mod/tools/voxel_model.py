#!/usr/bin/env python3
"""
Crimson Shadow Guardian - voxel sculptor / greedy merger / GeckoLib geo exporter / preview renderer.
(เครื่องมือนี้ใช้ตอนสร้างไฟล์เท่านั้น ไม่ถูกรวมใน jar ของมอด)

  python3 tools/voxel_model.py            -> เขียน geo.json + แสดงจำนวน cube
  python3 tools/voxel_model.py --render   -> เรนเดอร์ภาพ 4 ด้านไปที่ tools/preview/
"""
import json, math, os, random, sys
from collections import Counter

# ---------------------------------------------------------------- palette
# name: (rgb, glow)  glow 0=none 1=full 2=weak
PAL = {
    'skin': ((152, 152, 162), 0), 'skin_d': ((108, 108, 122), 0),
    'black': ((24, 22, 30), 0), 'black_l': ((48, 44, 58), 0),
    'white': ((238, 236, 232), 0), 'white_d': ((188, 186, 194), 0), 'rope': ((226, 218, 198), 0),
    'gold': ((214, 168, 52), 0), 'gold_d': ((146, 104, 26), 0), 'gold_l': ((252, 218, 110), 0),
    'horn': ((240, 196, 70), 1),
    'dred': ((96, 10, 16), 0), 'dred_d': ((54, 6, 12), 0), 'red': ((216, 28, 32), 0),
    'blood': ((130, 12, 18), 2),
    'eye': ((255, 50, 50), 1), 'crack': ((255, 56, 40), 1), 'cuff_red': ((236, 32, 36), 1),
    'hair': ((244, 244, 250), 0), 'hair_d': ((204, 206, 222), 0),
    'claw': ((36, 10, 16), 0),
}
NAMES = list(PAL)
SW = 32  # swatch size (texels)
TEX = 256


def swatch_uv(name):
    i = NAMES.index(name)
    return (SW * (i % 8), SW * (i // 8))


# ---------------------------------------------------------------- bones
class Bone:
    def __init__(self, name, parent, pivot):
        self.name, self.parent, self.pivot = name, parent, pivot
        self.vox = {}


BONES = {}


def bone(name, parent, pivot):
    BONES[name] = Bone(name, parent, pivot)
    return BONES[name]


N6 = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)]
FACE = {'-z': (0, 0, -1), '+z': (0, 0, 1), '-x': (-1, 0, 0), '+x': (1, 0, 0), '+y': (0, 1, 0), '-y': (0, -1, 0)}


def fill(b, x0, x1, y0, y1, z0, z1, c):
    for x in range(x0, x1):
        for y in range(y0, y1):
            for z in range(z0, z1):
                b.vox[(x, y, z)] = c


def sym(b, x0, x1, y0, y1, z0, z1, c):
    fill(b, x0, x1, y0, y1, z0, z1, c)
    fill(b, -x1, -x0, y0, y1, z0, z1, c)


def exposed(b, p, face):
    if face == 'any':
        return any((p[0] + d[0], p[1] + d[1], p[2] + d[2]) not in b.vox for d in N6)
    if face == 'side':
        return any((p[0] + d[0], p[1] + d[1], p[2] + d[2]) not in b.vox for d in N6 if d[1] == 0)
    d = FACE[face]
    return (p[0] + d[0], p[1] + d[1], p[2] + d[2]) not in b.vox


def paint(b, pred, c, face='any', only=None):
    for p in list(b.vox):
        if only and b.vox[p] not in only:
            continue
        if pred(*p) and exposed(b, p, face):
            b.vox[p] = c


def surface_z(b, x, y, front=True):
    zs = [p[2] for p in b.vox if p[0] == x and p[1] == y]
    if not zs:
        return None
    return min(zs) if front else max(zs)


def crack(b, x, y, steps, rng, front=True, col='crack', only=('skin', 'skin_d')):
    """random-walk lightning crack painted on the front/back surface."""
    for _ in range(steps):
        z = surface_z(b, x, y, front)
        if z is not None and b.vox[(x, y, z)] in only:
            b.vox[(x, y, z)] = col
        r = rng.random()
        if r < 0.5:
            y -= 1
        elif r < 0.75:
            x += 1
        else:
            x -= 1
        if rng.random() < 0.18:
            y -= 1


def mirror_into(src, dst):
    for (x, y, z), c in src.vox.items():
        dst.vox[(-x - 1, y, z)] = c


# ---------------------------------------------------------------- sculpt
SKIRT = [(6, 12, 19, 14), (12, 18, 18, 13), (18, 24, 16, 12), (24, 30, 14, 10), (30, 36, 12, 9), (36, 42, 11, 8)]


def skirt_front(y):
    for y0, y1, hx, hz in SKIRT:
        if y0 <= y < y1:
            return hz
    return 8


def build():
    BONES.clear()
    rng = random.Random(7)
    root = bone('root', None, (0, 0, 0))
    body = bone('body', 'root', (0, 40, 0))
    head = bone('head', 'body', (0, 68, 0))
    robe = bone('robe', 'root', (0, 40, 0))
    legs = bone('legs', 'root', (0, 32, 0))
    leg_l = bone('leg_l', 'legs', (5, 32, 0))
    leg_r = bone('leg_r', 'legs', (-5, 32, 0))
    arm_l = bone('arm_l', 'body', (16, 63, 0))
    arm_r = bone('arm_r', 'body', (-16, 63, 0))
    braids = [bone('hair_braid_1', 'head', (9, 78, -5)), bone('hair_braid_2', 'head', (-9, 78, -5)),
              bone('hair_braid_3', 'head', (4, 80, 9)), bone('hair_braid_4', 'head', (-4, 80, 9))]
    tips = [bone('hair_braid_%d_tip' % (i + 1), 'hair_braid_%d' % (i + 1), (0, 0, 0)) for i in range(4)]
    sarms = [bone('shadow_arm_1', 'body', (11, 62, 15)), bone('shadow_arm_2', 'body', (-11, 62, 15)),
             bone('shadow_arm_3', 'body', (8, 50, 15)), bone('shadow_arm_4', 'body', (-8, 50, 15))]

    # ---- legs / boots
    for L, sx in ((leg_l, 1), (leg_r, -1)):
        x0, x1 = (2, 9) if sx > 0 else (-9, -2)
        fill(L, x0, x1, 0, 34, -4, 4, 'black')
        fill(L, x0, x1, 0, 10, -8, 5, 'black_l')
        fill(L, x0, x1, 8, 10, -8, 5, 'gold')
        fill(L, x0, x1, 0, 1, -8, 5, 'gold_d')
        fill(L, x0 + 2, x1 - 2, 4, 6, -9, -8, 'gold')

    # ---- robe / long white skirt
    for y0, y1, hx, hz in SKIRT:
        fill(robe, -hx, hx, y0, y1, -hz, hz, 'white')
    paint(robe, lambda x, y, z: y < 8, 'gold')
    paint(robe, lambda x, y, z: 8 <= y < 11, 'black', 'side')
    paint(robe, lambda x, y, z: y == 11, 'gold_d', 'side')
    paint(robe, lambda x, y, z: y == 9 and x % 4 == 0, 'gold_l', 'side', only=('black',))
    paint(robe, lambda x, y, z: y >= 12 and x % 5 == 0, 'white_d', '-z', only=('white',))
    paint(robe, lambda x, y, z: y >= 12 and x % 5 == 2, 'white_d', '+z', only=('white',))
    paint(robe, lambda x, y, z: y >= 12 and abs(x) in (9, 10) and False, 'white_d', '-x')
    paint(robe, lambda x, y, z: y >= 12 and z % 4 == 0, 'white_d', '+x', only=('white',))
    paint(robe, lambda x, y, z: y >= 12 and z % 4 == 0, 'white_d', '-x', only=('white',))
    paint(robe, lambda x, y, z: y >= 8 and -4 <= x < 4, 'black', '-z')
    paint(robe, lambda x, y, z: y >= 8 and x in (-5, 4), 'gold', '-z', only=('white',))
    paint(robe, lambda x, y, z: y >= 8 and -6 <= x < 6, 'black', '+z')
    paint(robe, lambda x, y, z: y >= 8 and x in (-7, 6), 'gold', '+z', only=('white',))
    paint(robe, lambda x, y, z: y >= 12 and -1 <= x < 1, 'white', '+z')
    # glowing red emblem on the back panel (diamond)
    for dy in range(-4, 5):
        for dx in range(-4, 5):
            if abs(dx) + abs(dy) in (3, 4) and -6 <= dx < 6:
                zz = surface_z(robe, dx, 26 + dy, False)
                if zz is not None:
                    robe.vox[(dx, 26 + dy, zz)] = 'cuff_red'

    # ---- body
    fill(body, -8, 8, 38, 46, -5, 5, 'skin')
    fill(body, -9, 9, 46, 54, -5, 5, 'skin')
    fill(body, -12, 12, 54, 64, -6, 6, 'skin')
    fill(body, -14, 14, 60, 66, -6, 6, 'skin')
    fill(body, -3, 3, 66, 69, -3, 3, 'skin_d')
    # abs / pecs shading
    paint(body, lambda x, y, z: y in (49, 52) and abs(x) < 8, 'skin_d', '-z', only=('skin',))
    paint(body, lambda x, y, z: x in (-1, 0) and 44 <= y < 62, 'skin_d', '-z', only=('skin',))
    paint(body, lambda x, y, z: y == 57 and abs(x) < 11, 'skin_d', '-z', only=('skin',))
    for sx0, y0 in ((-7, 61), (6, 60), (-2, 50), (9, 55), (-10, 57)):
        crack(body, sx0, y0, 16, rng, True)
    for sx0, y0 in ((-6, 63), (5, 62), (0, 56), (8, 50), (-9, 52)):
        crack(body, sx0, y0, 15, rng, False)
    # coat panels (front) black / white lining / gold trim
    for sx in (1, -1):
        def X(a, b_):
            return (a, b_) if sx > 0 else (-b_, -a)
        x0, x1 = X(7, 12)
        fill(body, x0, x1, 44, 62, -8, -6, 'black')
        gx0, gx1 = X(7, 8)
        fill(body, gx0, gx1, 44, 62, -8, -6, 'gold')
        wx0, wx1 = X(8, 9)
        fill(body, wx0, wx1, 44, 62, -8, -6, 'white')
        fill(body, x0, x1, 44, 46, -8, -6, 'gold')
        # pauldron
        px0, px1 = X(12, 21)
        fill(body, px0, px1, 58, 66, -7, 7, 'black')
        fill(body, px0, px1, 58, 60, -7, 7, 'gold')
        fill(body, px0, px1, 65, 66, -7, 7, 'gold_d')
        tx0, tx1 = X(13, 20)
        fill(body, tx0, tx1, 66, 68, -5, 5, 'white')
        sx0_, sx1_ = X(18, 20)
        fill(body, sx0_, sx1_, 68, 72, -1, 1, 'horn')
        paint(body, lambda x, y, z, a=px0, b_=px1: a <= x < b_ and 61 <= y < 65 and z in (-7, 6) and (x % 3 == 0), 'gold_l', 'any', only=('black',))
    # back cape
    fill(body, -11, 11, 38, 64, 6, 8, 'black')
    fill(body, -2, 2, 38, 64, 8, 9, 'white')
    paint(body, lambda x, y, z: z >= 6 and (y == 38 or abs(x) in (10,)), 'gold', 'any', only=('black',))
    # collar
    fill(body, -8, 8, 63, 66, -7, 7, 'white')
    paint(body, lambda x, y, z: y == 63, 'gold', 'any', only=('white',))
    fill(body, -4, 4, 63, 69, -4, 4, 'skin_d')
    # belt
    fill(body, -10, 10, 40, 44, -7, 7, 'rope')
    paint(body, lambda x, y, z: (x + y) % 2 == 0, 'white_d', 'side', only=('rope',))
    fill(body, -3, 3, 38, 46, -9, -7, 'rope')
    fill(body, -1, 1, 40, 44, -10, -9, 'gold_d')
    # rope tails + bells
    for tx0, tx1 in ((-3, -1), (1, 3)):
        for y in range(24, 38):
            hz = skirt_front(y)
            fill(body, tx0, tx1, y, y + 1, -hz - 2, -hz, 'rope')
    for bx0 in (-3, 1):
        hz = skirt_front(24)
        fill(body, bx0 - 1, bx0 + 3, 20, 25, -hz - 3, -hz + 1, 'gold')
        fill(body, bx0, bx0 + 2, 20, 21, -hz - 3, -hz - 2, 'gold_d')
        fill(body, bx0 - 1, bx0, 23, 24, -hz - 3, -hz - 2, 'gold_l')
    for sx in (1, -1):
        hz = skirt_front(34)
        x0 = 7 if sx > 0 else -10
        fill(body, x0, x0 + 3, 33, 40, -hz - 1, -hz + 1, 'rope')
        fill(body, x0 - 1 if sx > 0 else x0, x0 + 4 if sx > 0 else x0 + 4, 29, 34, -hz - 2, -hz + 1, 'gold')
        fill(body, x0 + 1, x0 + 2, 29, 30, -hz - 2, -hz - 1, 'gold_d')

    # ---- head
    fill(head, -7, 7, 68, 84, -7, 7, 'skin')
    # mask
    for (y0, y1, hw) in ((69, 71, 3), (71, 74, 4), (74, 81, 6)):
        fill(head, -hw, hw, y0, y1, -8, -7, 'black')
    plate = {p for p, c in head.vox.items() if p[2] == -8}
    for p in plate:
        x, y, z = p
        if any((x + dx, y + dy, z) not in plate for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            head.vox[p] = 'gold_d'
    fill(head, -1, 1, 71, 79, -9, -8, 'black_l')
    for ex in ((2, 75), (3, 75), (4, 75), (3, 76), (4, 76), (5, 76)):
        for s in (1, -1):
            x = ex[0] if s > 0 else -ex[0] - 1
            head.vox[(x, ex[1], -8)] = 'eye'
            head.vox[(x, ex[1], -9)] = 'eye'
    for yy in (70, 72):
        for s in (-1, 1):
            head.vox[(s * 2 if s > 0 else -3, yy, -9)] = 'black_l'
    # crown ring
    fill(head, -8, 8, 81, 83, -8, 8, 'gold')
    fill(head, -1, 1, 81, 83, -9, -8, 'crack')
    fill(head, -3, 3, 83, 85, -8, -7, 'gold_l')
    fill(head, -1, 1, 83, 85, -9, -8, 'gold')
    paint(head, lambda x, y, z: y == 81, 'gold_d', 'any', only=('gold',))
    # horns (staircase curve)
    for sx in (1, -1):
        steps = [((7, 11), (83, 87), (-3, 3), 'horn'), ((9, 13), (86, 90), (-3, 3), 'horn'),
                 ((11, 14), (89, 93), (-2, 2), 'horn'), ((12, 14), (92, 95), (-2, 2), 'horn'),
                 ((11, 13), (94, 96), (-1, 1), 'horn')]
        for (xa, xb), (ya, yb), (za, zb), c in steps:
            if sx > 0:
                fill(head, xa, xb, ya, yb, za, zb, c)
            else:
                fill(head, -xb, -xa, ya, yb, za, zb, c)
        x0 = 7 if sx > 0 else -11
        fill(head, x0, x0 + 4, 83, 85, -3, 3, 'gold_d')
    fill(head, -1, 1, 85, 93, -2, 2, 'horn')
    fill(head, -1, 1, 93, 95, -1, 1, 'gold_l')
    # hair: cap, back mass, side locks
    for y0, hw in ((83, 7), (84, 6), (85, 5)):
        fill(head, -hw, hw, y0, y0 + 1, -hw, hw, 'hair')
    for y in range(56, 84):
        hw = 8 if y > 70 else 7 - (70 - y) // 6
        th = 4 if y > 66 else 3
        fill(head, -hw, hw, y, y + 1, 7, 7 + th, 'hair')
    paint(head, lambda x, y, z: z >= 7 and x % 3 == 0, 'hair_d', '+z', only=('hair',))
    sym(head, 7, 9, 64, 84, -3, 7, 'hair')
    sym(head, 7, 10, 60, 82, -7, -3, 'hair')
    paint(head, lambda x, y, z: abs(x) >= 7 and (y + z) % 4 == 0, 'hair_d', 'side', only=('hair',))
    paint(head, lambda x, y, z: y >= 83 and (x + z) % 3 == 0, 'hair_d', '+y', only=('hair',))
    # gold hair ring on side locks
    sym(head, 7, 10, 66, 68, -7, -3, 'gold')

    # ---- braids (two bone segments: upper + tip)
    def braid(b, tip, sx, front, y_top, y_mid, y_bot):
        for i, y in enumerate(range(y_top, y_bot, -1)):
            t = (y_top - y) / max(1, (y_top - y_bot))
            if front:
                cx = 9 + int(round(0.0 * t)) if sx > 0 else -10
                x0 = (9 if sx > 0 else -12)
                zc = -5 - int(3 * t)
                z0 = zc - 1
            else:
                x0 = (3 if sx > 0 else -6)
                z0 = 9 + int(2 * t)
            tgt = b if y >= y_mid else tip
            col = 'hair' if (i // 2) % 2 == 0 else 'hair_d'
            if (y_top - y) % 11 == 6:
                col = 'gold'
            fill(tgt, x0, x0 + 3, y, y + 1, z0, z0 + 3, col)
            if col == 'gold':
                fill(tgt, x0 - 1, x0 + 4, y, y + 1, z0 - 1, z0 + 4, 'gold')
        # tassel + bell at the end
        xb = (x0 + 0) if True else 0
        fill(tip, x0, x0 + 3, y_bot - 3, y_bot, z0, z0 + 3, 'gold')
        fill(tip, x0 + 1, x0 + 2, y_bot - 4, y_bot - 3, z0 + 1, z0 + 2, 'gold_d')
        tip.pivot = (x0 + 1, y_mid, z0 + 1)

    braid(braids[0], tips[0], 1, True, 78, 58, 36)
    braid(braids[1], tips[1], -1, True, 78, 58, 36)
    braid(braids[2], tips[2], 1, False, 80, 56, 24)
    braid(braids[3], tips[3], -1, False, 80, 56, 24)

    # ---- real arms (+X built, mirrored)
    fill(arm_l, 14, 19, 50, 60, -3, 3, 'skin')
    fill(arm_l, 14, 19, 48, 50, -3, 3, 'skin_d')
    crack(arm_l, 16, 59, 9, random.Random(3), True)
    crack(arm_l, 17, 58, 8, random.Random(4), False)
    fill(arm_l, 13, 20, 38, 48, -4, 4, 'gold')
    paint(arm_l, lambda x, y, z: y in (39, 40), 'gold_d', 'any', only=('gold',))
    paint(arm_l, lambda x, y, z: y == 47, 'gold_l', 'any', only=('gold',))
    for yy in (42, 45):
        paint(arm_l, lambda x, y, z, yy=yy: y == yy, 'cuff_red', 'side', only=('gold',))
    paint(arm_l, lambda x, y, z: y in (43, 44) and (x + z) % 3 == 0, 'cuff_red', 'side', only=('gold',))
    fill(arm_l, 14, 19, 31, 38, -3, 4, 'skin')
    fill(arm_l, 14, 19, 33, 35, -4, -3, 'gold_d')
    for fx in (14, 16, 18):
        fill(arm_l, fx, fx + 1, 28, 31, -2, -1, 'claw')
        fill(arm_l, fx, fx + 1, 28, 29, -2, -1, 'red')
    mirror_into(arm_l, arm_r)

    # ---- shadow arms
    def shadow_arm(b, sgn, seed):
        r = random.Random(seed)
        px, py, pz = b.pivot

        def col(x, y, z):
            h = hash((x // 4, y // 4, z // 4, seed)) % 100
            return 'dred' if h < 14 else ('red' if h < 20 else ('dred_d' if h < 24 else 'blood'))

        def box(x0, x1, y0, y1, z0, z1, c=None):
            for x in range(x0, x1):
                for y in range(y0, y1):
                    for z in range(z0, z1):
                        b.vox[(px + x, py + y, pz + z)] = c or col(px + x, py + y, pz + z)
        box(-4, 4, -8, 4, -4, 4)
        box(-4, 4, -16, -8, -4, 4)
        box(-5, 5, -20, -16, -5, 5, 'white')
        box(-5, 5, -20, -19, -5, 5, 'gold_d')
        box(-5, 5, -17, -16, -5, 5, 'gold')
        box(-3, 3, -34, -20, -3, 3)
        box(-4, 4, -37, -34, -4, 4, 'white')
        box(-4, 4, -37, -36, -4, 4, 'gold_d')
        box(-4, 4, -35, -34, -4, 4, 'gold')
        box(-4, 4, -43, -37, -3, 3, 'dred')
        box(-4, 4, -43, -38, -3, 3)
        for cx in (-4, -1, 2):
            box(cx, cx + 2, -50, -43, -1, 1, 'claw')
            box(cx, cx + 2, -50, -48, -1, 1, 'red')
        box(4, 7, -43, -40, -1, 1, 'claw')
        box(-1, 1, -27, -22, 3, 6, 'dred_d')
        box(-3, -1, -12, -8, -7, -4, 'dred')
        # carve dents for an irregular, blocky silhouette
        for _ in range(3):
            x, y, z = px + r.choice((-4, 3)), py + r.randint(-31, 2), pz + r.randint(-4, 3)
            b.vox.pop((x, y, z), None)
        # floating fragments
        for k, (fx, fy, fz, s) in enumerate(((8, -5, 2, 2), (-9, -12, -3, 2), (7, -24, 4, 3), (-8, -30, 0, 2), (7, -42, 5, 2), (-6, -47, -4, 2), (9, -34, -3, 2))):
            c = ('red', 'dred', 'blood')[k % 3]
            box(fx * sgn, fx * sgn + s, fy, fy + s, fz, fz + s, c)
    for i, b in enumerate(sarms):
        shadow_arm(b, 1 if i % 2 == 0 else -1, 100 + i * 17)

    # drop empty bones' cubes later (kept as empty groups)
    return BONES


# ---------------------------------------------------------------- merge + export
def merge(vox):
    S = set(vox)
    interior = {p for p in vox if all((p[0] + d[0], p[1] + d[1], p[2] + d[2]) in S for d in N6)}
    done, cubes = set(), []

    def ok(p, c):
        return p in vox and p not in done and (vox[p] == c or p in interior)
    for p in sorted(vox, key=lambda q: (q[1], q[2], q[0])):
        if p in done or p in interior:
            continue
        c = vox[p]
        x, y, z = p
        w = 1
        while w < 32 and ok((x + w, y, z), c):
            w += 1
        h = 1
        while h < 32 and all(ok((x + i, y + h, z), c) for i in range(w)):
            h += 1
        d = 1
        while d < 32 and all(ok((x + i, y + j, z + d), c) for i in range(w) for j in range(h)):
            d += 1
        for i in range(w):
            for j in range(h):
                for k in range(d):
                    done.add((x + i, y + j, z + k))
        cubes.append((x, y, z, w, h, d, c))
    return cubes


def cube_json(cu):
    x, y, z, w, h, d, c = cu
    u, v = swatch_uv(c)

    def f(sw, sh):
        return {"uv": [u, v], "uv_size": [sw, sh]}
    return {"origin": [x, y, z], "size": [w, h, d],
            "uv": {"north": f(w, h), "south": f(w, h), "east": f(d, h), "west": f(d, h), "up": f(w, d), "down": f(w, d)}}


def build_all():
    bones = build()
    merged = {n: merge(b.vox) for n, b in bones.items()}
    return bones, merged


def export_geo(path):
    bones, merged = build_all()
    out = []
    for n, b in bones.items():
        e = {"name": n}
        if b.parent:
            e["parent"] = b.parent
        e["pivot"] = list(b.pivot)
        if merged[n]:
            e["cubes"] = [cube_json(c) for c in merged[n]]
        out.append(e)
    geo = {"format_version": "1.12.0",
           "minecraft:geometry": [{"description": {"identifier": "geometry.crimson_shadow", "texture_width": TEX, "texture_height": TEX,
                                                    "visible_bounds_width": 8, "visible_bounds_height": 8, "visible_bounds_offset": [0, 3, 0]},
                                   "bones": out}]}
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as fh:
        json.dump(geo, fh, separators=(',', ':'))
    total = sum(len(v) for v in merged.values())
    return total, {n: len(v) for n, v in merged.items()}


# ---------------------------------------------------------------- preview renderer
def rot_matrix(fx, fy, fz):
    import numpy as np
    ax, ay, az = math.radians(-fx), math.radians(fy), math.radians(-fz)
    Rx = np.array([[1, 0, 0], [0, math.cos(ax), -math.sin(ax)], [0, math.sin(ax), math.cos(ax)]])
    Ry = np.array([[math.cos(ay), 0, math.sin(ay)], [0, 1, 0], [-math.sin(ay), 0, math.cos(ay)]])
    Rz = np.array([[math.cos(az), -math.sin(az), 0], [math.sin(az), math.cos(az), 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def bone_transforms(pose):
    import numpy as np
    mats = {}
    for n, b in BONES.items():
        rx, ry, rz = pose.get(n, (0, 0, 0))[:3]
        pos = pose.get(n, (0, 0, 0, 0, 0, 0))[3:6] if len(pose.get(n, ())) >= 6 else (0, 0, 0)
        R = rot_matrix(rx, ry, rz)
        p = np.array(b.pivot, float)
        M = np.eye(4)
        M[:3, :3] = R
        M[:3, 3] = p - R @ p + np.array(pos, float)
        mats[n] = (mats[b.parent] @ M) if b.parent else M
    return mats


def render(merged, pose, yaw, scale=6, size=(520, 640), tilt=0.0):
    import numpy as np
    from PIL import Image, ImageDraw
    mats = bone_transforms(pose)
    img = Image.new('RGB', size, (22, 18, 28))
    dr = ImageDraw.Draw(img)
    cy, ca = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    faces = []
    for n, cubes in merged.items():
        M = mats[n]
        for (x, y, z, w, h, d, c) in cubes:
            corners = np.array([[x + i * w, y + j * h, z + k * d, 1] for i in (0, 1) for j in (0, 1) for k in (0, 1)], float)
            wp = (M @ corners.T).T[:, :3]
            ctr = wp.mean(axis=0)
            # face definitions (corner index quads), outward normal in local space
            quads = {'-z': ([0, 2, 6, 4], (0, 0, -1)), '+z': ([1, 3, 7, 5], (0, 0, 1)), '-x': ([0, 1, 3, 2], (-1, 0, 0)),
                     '+x': ([4, 5, 7, 6], (1, 0, 0)), '-y': ([0, 1, 5, 4], (0, -1, 0)), '+y': ([2, 3, 7, 6], (0, 1, 0))}
            for fk, (idx, nrm) in quads.items():
                nw = M[:3, :3] @ np.array(nrm, float)
                # rotate about Y for view
                nx, nz = nw[0] * cy + nw[2] * ca, -nw[0] * ca + nw[2] * cy
                if nz >= -1e-6:
                    continue  # facing away (camera looks +z' ; visible if normal points to -z')
                pts = wp[idx]
                px_ = pts[:, 0] * cy + pts[:, 2] * ca
                pz_ = -pts[:, 0] * ca + pts[:, 2] * cy
                sx = -px_
                sy = pts[:, 1]
                depth = pz_.mean()
                light = {'-z': 0.9, '+z': 0.9, '-x': 0.72, '+x': 0.72, '+y': 1.05, '-y': 0.5}[fk]
                shade = min(1.15, max(0.35, light * (0.75 + 0.25 * (-nz))))
                faces.append((depth, sx, sy, c, shade))
    faces.sort(key=lambda f: -f[0])
    for depth, sx, sy, c, shade in faces:
        rgb = PAL[c][0]
        col = tuple(min(255, int(v * shade)) for v in rgb)
        if PAL[c][1] == 1:
            col = tuple(min(255, int(v * 1.1)) for v in rgb)
        poly = [(size[0] / 2 + sx[i] * scale, size[1] - 30 - sy[i] * scale) for i in range(4)]
        dr.polygon(poly, fill=col)
    return img


POSE_P2 = {
    'shadow_arm_1': (0, 0, -70), 'shadow_arm_2': (0, 0, 70), 'shadow_arm_3': (-20, 0, -50), 'shadow_arm_4': (-20, 0, 50),
}


def render_sheet(merged, path, pose=None, yaws=(0, 90, 180, 270), scale=5):
    from PIL import Image
    pose = pose or {}
    imgs = [render(merged, pose, y, scale=scale, size=(440, 560)) for y in yaws]
    sheet = Image.new('RGB', (440 * len(imgs), 560))
    for i, im in enumerate(imgs):
        sheet.paste(im, (440 * i, 0))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    sheet.save(path)


ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GEO_PATH = os.path.join(ROOT, 'src/main/resources/assets/crimsonshadow/geo/entity/crimson_shadow.geo.json')

if __name__ == '__main__':
    total, per = export_geo(GEO_PATH)
    print('cubes total:', total)
    print({k: v for k, v in per.items() if v})
    if '--render' in sys.argv:
        bones, merged = build_all()
        prev = os.path.join(ROOT, 'tools/preview')
        render_sheet(merged, os.path.join(prev, 'sheet_phase1.png'))
        render_sheet(merged, os.path.join(prev, 'sheet_phase2.png'), POSE_P2)
        print('rendered')
