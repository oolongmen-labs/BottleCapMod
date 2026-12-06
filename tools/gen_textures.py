#!/usr/bin/env python3
"""重绘 bottlecapmod 全部 16x16 贴图，输出到 assets/bottlecapmod/textures。

风格约束（对齐原版 Minecraft 物品/方块贴图）：
- 只用 4 阶有限调色板，每阶一个纯色，不做平滑渐变（避免"塑料感"）。
- 用简单的球面/平面光照算法决定每个像素落在哪一阶，得到体积感。
- 轮廓靠明暗差区分，不描整圈黑边（原版物品很少满描边）。
- 噪点固定种子，保证每次生成一致。

用法：python3 tools/gen_textures.py
"""
from __future__ import annotations

import math
import pathlib
import random

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[1]
OUT = ROOT / "src/main/resources/assets/bottlecapmod/textures"

S = 16

# 材质调色板：dark, mid, base, light（由暗到亮）
PALETTES = {
    "plastic":   [(0xA8BCCB, 0xC6DAE7, 0xDDEBF5, 0xF6FDFF)],
    "copper":    [(0x7A3B1E, 0xA8552C, 0xC86A35, 0xE89158)],
    "iron":      [(0x5A5D63, 0x7C8086, 0x9BA0A6, 0xC6CACE)],
    "gold":      [(0x7A5A10, 0xB1831A, 0xD9A72A, 0xF5D05A)],
    "emerald":   [(0x0F4D2A, 0x1A7340, 0x2A9D55, 0x6ED492)],
    "lapis":     [(0x12224F, 0x1D3A80, 0x2B56B0, 0x6A92E0)],
    "glorynight":[(0x2A1D4A, 0x3D2B6B, 0x57408F, 0x8F78C9)],
    "diamond":   [(0x1D6B6B, 0x2A9797, 0x45C4C4, 0x9DF0F0)],
    "obsidian":  [(0x14101E, 0x241C33, 0x3A2E52, 0x5A4978)],
    "netherite": [(0x221A18, 0x3A2C28, 0x4E3B36, 0x6B544C)],
    "amethyst":  [(0x4A2470, 0x6B3699, 0x8F57C4, 0xC39AE8)],
    "cork":      [(0x6B4A2A, 0x8F6A3F, 0xB08A58, 0xD4B487)],
    "brass":     [(0x6B4D12, 0x9A7519, 0xC2992A, 0xE8C463)],
    "resin":     [(0x7A3A0A, 0xA85A14, 0xCF7D2A, 0xF0A856)],
    "tin":       [(0x6A7078, 0x8A929A, 0xAAB2BA, 0xD6DDE3)],
    "lead":      [(0x4A4F5E, 0x666C7E, 0x858DA0, 0xADB5C6)],
    "silver":    [(0x7A8088, 0xA0A8B0, 0xC6CED6, 0xEEF4FA)],
    "nickel":    [(0x5F6B52, 0x7D8A6C, 0x9DAB8A, 0xCDD8BC)],
    "zinc":      [(0x55707A, 0x75939E, 0x97B6C1, 0xC6DDE6)],
    "bronze":    [(0x5A3A1A, 0x8A5C28, 0xB0803A, 0xD9A860)],
    "steel":     [(0x424C58, 0x5C6878, 0x7C8A9C, 0xAAB8C8)],
    "uranium":   [(0x2A5A10, 0x448A18, 0x66C22A, 0xA8F060)],
    "aluminum":  [(0x8A929A, 0xB0B8C0, 0xD2D8DE, 0xF2F6FA)],
}

WOOD = (0x5A4028, 0x7A5838, 0x9A7248, 0xC49A64)

CAT_COLS, CAT_ROWS = 7, 2

def hexs(c):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255)


def shade_pick(palette, value, jitter=0.0, rng=None):
    """value∈[0,1] 映射到 4 阶；jitter 为像素级亮度抖动（原版的那种细噪点）。"""
    if rng is not None and jitter:
        value += rng.uniform(-jitter, jitter)
    value = max(0.0, min(1.0, value))
    idx = min(3, int(value * 4.0))
    return hexs(palette[idx])


def new_img(bg=(0, 0, 0, 0)):
    return Image.new("RGBA", (S, S), bg)


def put(px, x, y, rgb, a=255):
    if 0 <= x < S and 0 <= y < S:
        px[x, y] = (rgb[0], rgb[1], rgb[2], a)


# ---------------------------------------------------------------- 瓶盖

def gen_cap(key: str) -> Image.Image:
    """crown cap：锯齿外缘 + 球面盘面 + 内环刻线 + 左上高光。"""
    palette = PALETTES[key][0]
    rng = random.Random("cap:" + key)
    img = new_img()
    px = img.load()

    cx = cy = 7.5
    R_OUT = 7.15       # 齿尖外半径
    R_TOOTH = 5.85     # 齿谷半径（齿更深，轮廓更像马口铁盖）
    R_DISC = 5.75      # 盘面半径
    LIGHT = (-0.45, -0.62, 0.65)

    def norm(v):
        l = math.sqrt(sum(c * c for c in v))
        return tuple(c / l for c in v)

    light = norm(LIGHT)

    for y in range(S):
        for x in range(S):
            dx = x - cx
            dy = y - cy
            r = math.hypot(dx, dy)
            if r > R_OUT:
                continue
            ang = math.atan2(dy, dx)
            teeth = 10
            phase = (ang + math.pi) / (2 * math.pi) * teeth
            frac = abs(phase - round(phase)) * 2.0     # 0 在齿峰, 1 在齿谷
            edge = R_TOOTH + (R_OUT - R_TOOTH) * (1.0 - frac) ** 1.6

            if r <= edge and r > R_DISC:
                # 齿区：齿峰亮、齿谷暗，形成马口铁的锯齿轮廓
                peak = 1.0 - frac
                val = 0.10 + peak * 0.22
                if dx * 0.45 + dy * 0.60 > 2.0:
                    val -= 0.06
                put(px, x, y, shade_pick(palette, val, 0.02, rng))
                continue

            # 盘面：像素画式分层，不做连续球面（16px 下球面会读成球）
            if r <= 2.15:
                val = 0.80                # 中心凸台
            elif r <= 4.30:
                val = 0.58                # 主平面
            else:
                val = 0.30                # 外沿斜边

            if dx * 0.45 + dy * 0.60 > 2.4:
                val -= 0.14               # 右下阴影
            if 1.1 < math.hypot(dx + 2.0, dy + 2.2) < 2.5:
                val += 0.24               # 左上高光
            put(px, x, y, shade_pick(palette, val, 0.03, rng))

    return img


# ---------------------------------------------------------------- 月光宝盒（物品）

def gen_box(key: str) -> Image.Image:
    """等距小箱：顶面菱形最亮、正面中等、右面最暗，顶面中央嵌一枚材质色圆点。"""
    palette = PALETTES[key][0]
    wood = WOOD
    rng = random.Random("box:" + key)
    img = new_img()
    px = img.load()

    # 顶点（顶面菱形 + 正面 + 右面）
    top = [(2.0, 4.5), (8.0, 1.2), (14.0, 4.5), (8.0, 7.6)]
    left = [(2.0, 4.5), (8.0, 7.6), (8.0, 13.6), (2.0, 10.6)]
    right = [(8.0, 7.6), (14.0, 4.5), (14.0, 10.6), (8.0, 13.6)]

    def in_poly(x, y, pts):
        inside = False
        n = len(pts)
        for i in range(n):
            x1, y1 = pts[i]
            x2, y2 = pts[(i + 1) % n]
            if (y1 > y) != (y2 > y):
                xi = x1 + (y - y1) * (x2 - x1) / (y2 - y1)
                if x < xi:
                    inside = not inside
        return inside

    def dist_edge(x, y, pts):
        d = 99.0
        n = len(pts)
        for i in range(n):
            x1, y1 = pts[i]
            x2, y2 = pts[(i + 1) % n]
            dx, dy = x2 - x1, y2 - y1
            t = ((x - x1) * dx + (y - y1) * dy) / (dx * dx + dy * dy)
            t = max(0.0, min(1.0, t))
            d = min(d, math.hypot(x - (x1 + t * dx), y - (y1 + t * dy)))
        return d

    for y in range(S):
        for x in range(S):
            cxp, cyp = x + 0.5, y + 0.5
            if in_poly(cxp, cyp, top):
                e = dist_edge(cxp, cyp, top)
                val = 0.82 if e > 1.0 else 0.46
                col = shade_pick(palette, val, 0.02, rng)
            elif in_poly(cxp, cyp, left):
                e = dist_edge(cxp, cyp, left)
                val = 0.44 if e > 0.9 else 0.18
                col = shade_pick(wood, val + 0.22, 0.02, rng)
            elif in_poly(cxp, cyp, right):
                e = dist_edge(cxp, cyp, right)
                val = 0.26 if e > 0.9 else 0.08
                col = shade_pick(wood, val, 0.02, rng)
            else:
                continue
            put(px, x, y, col)

    # 顶面内嵌盖板（稍缩小的菱形）+ 中央材质圆点
    # 顶盖：只描一圈盖板边线，不整块填充（整块填充会读成"箱子里的宝石"）
    inner = [(3.4, 4.6), (8.0, 2.2), (12.6, 4.6), (8.0, 7.0)]
    for y in range(S):
        for x in range(S):
            cxp, cyp = x + 0.5, y + 0.5
            if in_poly(cxp, cyp, inner):
                e = dist_edge(cxp, cyp, inner)
                if e < 0.75:
                    put(px, x, y, shade_pick(palette, 0.88, 0.02, rng))
                elif e < 1.6:
                    put(px, x, y, shade_pick(palette, 0.34, 0.02, rng))
                else:
                    put(px, x, y, shade_pick(palette, 0.60, 0.02, rng))
    # 中央瓶盖标记
    cx, cy = 8.0, 4.5
    for y in range(S):
        for x in range(S):
            r = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if r < 1.15:
                put(px, x, y, shade_pick(palette, 0.96 if r < 0.55 else 0.70, 0.02, rng))

    # 正面合缝 + 锁扣
    for x in range(3, 14):
        put(px, x, 8, hexs(0x2E2016))
    for y in range(7, 11):
        for x in range(7, 9):
            put(px, x, y, shade_pick(palette, 0.92 if x == 7 else 0.62, 0, rng))
    put(px, 7, 7, shade_pick(palette, 0.98, 0, rng))
    return img


# ---------------------------------------------------------------- 方块：课本 / 练习册

def gen_book(key: str, base_hex, band_hex, grid: bool) -> Image.Image:
    """摊平的课本：布纹底 + 左侧书脊 + 中间书名带 + 纸张边。"""
    base = [base_hex[0], base_hex[1], base_hex[2], base_hex[3]]
    band = [band_hex[0], band_hex[1], band_hex[2], band_hex[3]]
    rng = random.Random("book:" + key)
    img = new_img((0, 0, 0, 255))
    px = img.load()

    for y in range(S):
        for x in range(S):
            # 布纹：细横纹
            val = 0.55 + (0.06 if y % 3 == 0 else 0.0) + (0.04 if x % 5 == 0 else 0.0)
            if x < 2:
                val -= 0.30                     # 书脊
            if x == 2:
                val -= 0.12                     # 书脊与封面接缝
            if y < 1 or y > 14:
                val -= 0.18                     # 上下包边
            if x > 14:
                val -= 0.10
            if grid and 3 <= x <= 13 and 4 <= y <= 12 and (x % 3 == 0 or y % 3 == 0):
                val -= 0.10                     # 练习册格子
            put(px, x, y, shade_pick(base, val, 0.02, rng))

    # 书名带（横向）
    for y in range(5, 8):
        for x in range(4, 13):
            val = 0.90 if y == 6 else 0.62
            put(px, x, y, shade_pick(band, val, 0.02, rng))
    # 纸张侧边
    for y in range(2, 13):
        put(px, 15, y, hexs(0xD9CDB0))
    return img


# ---------------------------------------------------------------- 方块：笔袋

def gen_pencil_case() -> Image.Image:
    palette = [(0x2C3F6B, 0x3F5788, 0x5A75AC, 0x8DA8D8)]
    rng = random.Random("pencil")
    img = new_img((0, 0, 0, 255))
    px = img.load()
    for y in range(S):
        for x in range(S):
            val = 0.55 + (0.05 if (x + y) % 6 == 0 else 0.0)
            if y < 3:
                val += 0.22                      # 翻盖高光
            if y == 3:
                val -= 0.22                      # 拉链槽
            if y == 4:
                val += 0.16
            if x < 2 or x > 13:
                val -= 0.12
            put(px, x, y, shade_pick(palette, val, 0.02, rng))
    # 拉链齿
    for x in range(3, 13):
        put(px, x, 3, hexs(0xD7DAE0))
        put(px, x, 4, hexs(0xEFF1F5) if x % 2 == 0 else hexs(0xB7BCC6))
    # 拉头
    for y in range(2, 5):
        put(px, 12, y, hexs(0xE3E6EC))
    return img


# ---------------------------------------------------------------- 方块：月光宝盒侧面

def gen_box_side() -> Image.Image:
    rng = random.Random("boxside")
    img = new_img((0, 0, 0, 255))
    px = img.load()
    wood = WOOD
    for y in range(S):
        for x in range(S):
            # 木纹：竖向板缝 + 纹理抖动
            val = 0.52
            if x % 5 == 0:
                val -= 0.25                       # 板缝
            elif x % 5 == 1:
                val += 0.10                       # 缝侧高光
            if y < 2:
                val += 0.18                       # 顶沿
            if y == 2:
                val -= 0.16
            if y > 13:
                val -= 0.10
            put(px, x, y, shade_pick(wood, val, 0.04, rng))
    # 铁箍 + 铆钉
    for y in (4, 11):
        for x in range(1, 15):
            put(px, x, y, hexs(0x8A8F98))
            put(px, x, y - 1 if y == 11 else y + 1, hexs(0x5C6169))
    for (x, y) in ((2, 4), (13, 4), (2, 11), (13, 11)):
        put(px, x, y, hexs(0xD2D6DC))
        put(px, x + 1, y, hexs(0x9AA0A8))
    return img


# ---------------------------------------------------------------- 方块：压制台

def gen_press_top() -> Image.Image:
    steel = PALETTES["steel"][0]
    rng = random.Random("presstop")
    img = new_img((0, 0, 0, 255))
    px = img.load()
    for y in range(S):
        for x in range(S):
            val = 0.50
            if x == 0 or y == 0 or x == 15 or y == 15:
                val -= 0.28
            elif 1 <= x <= 2 or 1 <= y <= 2:
                val += 0.16
            if x == 7 or y == 7:
                val -= 0.06
            put(px, x, y, shade_pick(steel, val, 0.02, rng))
    # 中央压模圆孔
    cx = cy = 7.5
    for y in range(S):
        for x in range(S):
            r = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if r < 3.9:
                put(px, x, y, hexs(0x2B2F35) if r > 3.1 else hexs(0x16181C))
            elif r < 4.3:
                put(px, x, y, hexs(0x8E959E))
    # 四角螺丝
    for (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)):
        put(px, x, y, hexs(0xE2E6EC))
        put(px, x + 1, y, hexs(0xA8AEB6))
    return img


def gen_press_side(front: bool) -> Image.Image:
    steel = PALETTES["steel"][0]
    rng = random.Random("pressside")
    img = new_img((0, 0, 0, 255))
    px = img.load()
    for y in range(S):
        for x in range(S):
            val = 0.48
            if y < 2:
                val += 0.20
            elif y == 2:
                val -= 0.20
            if y > 12:
                val -= 0.16
            if x == 0 or x == 15:
                val -= 0.22
            if y % 6 == 0:
                val -= 0.08                     # 横向加强筋
            put(px, x, y, shade_pick(steel, val, 0.02, rng))
    if front:
        # 液压杆：中间一段活塞 + 顶端压头
        for x in range(6, 10):
            for y in range(3, 7):
                put(px, x, y, shade_pick(steel, 0.92 if x in (6, 7) else 0.68, 0.02, rng))
        for y in range(7, 12):
            for x in range(7, 9):
                put(px, x, y, hexs(0x2E3338))
        # 警示斜纹
        for i in range(3):
            for x in range(2 + i * 4, 2 + i * 4 + 3):
                put(px, x, 13, hexs(0xE8C24A))
                put(px, x, 14, hexs(0x3A3326))
    return img


def gen_particle() -> Image.Image:
    rng = random.Random("particle")
    img = new_img()
    px = img.load()
    for (cx, cy, r, v) in ((11, 2, 1.2, 0.95), (9, 6, 1.0, 0.75), (13, 7, 1.0, 0.80),
                           (3, 5, 1.3, 0.90), (5, 10, 1.1, 0.70), (2, 12, 0.9, 0.60)):
        for y in range(S):
            for x in range(S):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if d <= r:
                    put(px, x, y, shade_pick(PALETTES["plastic"][0],
                                             v if d < r * 0.7 else v - 0.35, 0.02, rng))
    return img


# ---------------------------------------------------------------- 模具与塑料

def gen_mold() -> Image.Image:
    """瓶盖模具：双层圆盘 + 中央凹槽，深色钢。"""
    steel = PALETTES["steel"][0]
    rng = random.Random("mold")
    img = new_img()
    px = img.load()
    cx = cy = 7.5
    for y in range(S):
        for x in range(S):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            if r > 7.0:
                continue
            if r > 5.6:
                t = (r - 5.6) / 1.4
                put(px, x, y, shade_pick(steel, 0.30 - t * 0.2, 0.02, rng))
                continue
            z = math.sqrt(max(0.0, 5.6 ** 2 - r * r)) / 5.6
            lam = (dx / 5.6) * -0.45 + (dy / 5.6) * -0.62 + (z + 0.15) * 0.65
            val = 0.20 + lam * 0.75
            if r < 3.2:
                val -= 0.28                    # 中央凹槽
            elif 3.2 <= r < 3.9:
                val += 0.18                    # 槽沿
            put(px, x, y, shade_pick(steel, val, 0.02, rng))
    return img


def gen_plastic() -> Image.Image:
    """塑料原料：三片错位的半透明薄片，带折角高光。"""
    pal = PALETTES["plastic"][0]
    rng = random.Random("plasticraw")
    img = new_img()
    px = img.load()
    for i, (x0, y0, w) in enumerate(((2, 8, 11), (3, 5, 10), (4, 2, 9))):
        # 顶面（亮）
        for y in range(y0, y0 + 2):
            for x in range(x0, x0 + w):
                put(px, x, y, shade_pick(pal, 0.92, 0.02, rng))
        # 侧面（暗）
        for y in range(y0 + 2, y0 + 4):
            for x in range(x0, x0 + w):
                put(px, x, y, shade_pick(pal, 0.40, 0.02, rng))
        # 右折角
        for y in range(y0, y0 + 4):
            put(px, x0 + w, y, shade_pick(pal, 0.66, 0.02, rng))
        # 左上高光
        put(px, x0 + 1, y0, hexs(0xFFFFFF))
        put(px, x0 + 2, y0, shade_pick(pal, 0.99, 0.02, rng))
    return img


# ---------------------------------------------------------------- 地形物品图标（等距方块）

def gen_block_icon(palette, accent=None) -> Image.Image:
    """物品栏里的方块图标：等距三面，顶亮、左中、右暗。"""
    rng = random.Random("icon")
    img = new_img()
    px = img.load()
    top = [(1.5, 5.5), (8.0, 1.5), (14.5, 5.5), (8.0, 9.5)]
    left = [(1.5, 5.5), (8.0, 9.5), (8.0, 15.0), (1.5, 11.0)]
    right = [(8.0, 9.5), (14.5, 5.5), (14.5, 11.0), (8.0, 15.0)]

    def in_poly(x, y, pts):
        inside = False
        n = len(pts)
        for i in range(n):
            x1, y1 = pts[i]
            x2, y2 = pts[(i + 1) % n]
            if (y1 > y) != (y2 > y):
                xi = x1 + (y - y1) * (x2 - x1) / (y2 - y1)
                if x < xi:
                    inside = not inside
        return inside

    for y in range(S):
        for x in range(S):
            cxp, cyp = x + 0.5, y + 0.5
            if in_poly(cxp, cyp, top):
                col = shade_pick(palette, 0.88, 0.03, rng)
                if accent and abs(cxp - 8.0) < 2.4 and abs(cyp - 5.5) < 1.0:
                    col = shade_pick(accent, 0.92, 0.02, rng)
            elif in_poly(cxp, cyp, left):
                col = shade_pick(palette, 0.50, 0.03, rng)
            elif in_poly(cxp, cyp, right):
                col = shade_pick(palette, 0.28, 0.03, rng)
            else:
                continue
            put(px, x, y, col)
    return img


# ---------------------------------------------------------------- 输出

def main():
    made = []

    for key in PALETTES:
        gen_cap(key).save(OUT / "item" / f"{key}_bottle_cap.png")
        made.append(f"item/{key}_bottle_cap.png")
        gen_box(key).save(OUT / "item" / f"moonlight_box_{key}.png")
        made.append(f"item/moonlight_box_{key}.png")

    gen_mold().save(OUT / "item" / "bottle_cap_mold.png")
    gen_plastic().save(OUT / "item" / "plastic.png")

    gen_book("textbook", (0x1E4B32, 0x2C6B48, 0x3F8A5E, 0x6FB98A),
             (0xD9CDB0, 0xE8DCC0, 0xF2E8CE, 0xFFFBF0), False).save(OUT / "block" / "terrain_textbook.png")
    gen_book("workbook", (0x5A2B1E, 0x7C3D2A, 0xA05238, 0xC97B58),
             (0xD9CDB0, 0xE8DCC0, 0xF2E8CE, 0xFFFBF0), True).save(OUT / "block" / "terrain_workbook.png")
    gen_book("pencil_case", (0x2C3F6B, 0x3F5788, 0x5A75AC, 0x8DA8D8),
             (0xD9CDB0, 0xE8DCC0, 0xF2E8CE, 0xFFFBF0), False).save(OUT / "block" / "terrain_pencil_case.png")

    gen_box_side().save(OUT / "block" / "moonlight_box_side.png")
    gen_press_top().save(OUT / "block" / "bottle_cap_press_top.png")
    gen_press_side(True).save(OUT / "block" / "bottle_cap_press_front.png")
    gen_press_side(False).save(OUT / "block" / "bottle_cap_press_side.png")
    gen_block_icon((0x1E4B32, 0x2C6B48, 0x3F8A5E, 0x6FB98A),
                   accent=(0xD9CDB0, 0xE8DCC0, 0xF2E8CE, 0xFFFBF0)).save(OUT / "item" / "textbook.png")
    gen_block_icon((0x5A2B1E, 0x7C3D2A, 0xA05238, 0xC97B58),
                   accent=(0xD9CDB0, 0xE8DCC0, 0xF2E8CE, 0xFFFBF0)).save(OUT / "item" / "workbook.png")
    gen_block_icon((0x2C3F6B, 0x3F5788, 0x5A75AC, 0x8DA8D8),
                   accent=(0xD9CDB0, 0xE8DCC0, 0xF2E8CE, 0xFFFBF0)).save(OUT / "item" / "pencil_case.png")

    print(f"generated {len(made)} items + block textures")


if __name__ == "__main__":
    main()
