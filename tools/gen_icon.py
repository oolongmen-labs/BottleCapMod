#!/usr/bin/env python3
"""生成模组图标 assets/bottlecapmod/icon.png（128x128）。

和贴图同一套画法：先在 16x16 逻辑网格上画，再整数倍放大，保证像素块清晰，
与游戏内物品风格一致。
"""
from __future__ import annotations

import math
import pathlib
import random

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[1]
OUT = ROOT / "src/main/resources/assets/bottlecapmod/icon.png"

N = 32
SCALE = 4

BG_TOP = (0x16, 0x1D, 0x2B)
BG_BOTTOM = (0x2A, 0x21, 0x18)
COPPER = [(0x7A3B1E, 0xA8552C, 0xC86A35, 0xE89158)]


def build() -> Image.Image:
    rng = random.Random("icon")
    img = Image.new("RGBA", (N, N), (0, 0, 0, 255))
    px = img.load()

    # 背景：竖向渐变 + 中心柔光 + 四角压暗
    for y in range(N):
        for x in range(N):
            t = y / (N - 1)
            base = [int(BG_TOP[i] + (BG_BOTTOM[i] - BG_TOP[i]) * t) for i in range(3)]
            d = math.hypot(x + 0.5 - 15.5, y + 0.5 - 15.5)
            glow = max(0.0, 1.0 - d / 17.0) * 26
            edge = -18 if (x in (0, N - 1) or y in (0, N - 1)) else 0
            jitter = rng.randint(-3, 3)
            px[x, y] = (max(0, min(255, int(base[0] + glow + edge + jitter))),
                        max(0, min(255, int(base[1] + glow + edge + jitter))),
                        max(0, min(255, int(base[2] + glow + edge + jitter))), 255)

    # 瓶盖：20 齿，直径 27
    palette = COPPER[0]
    cx = cy = 15.5
    R_OUT, R_TOOTH, R_DISC = 13.4, 10.6, 10.4
    for y in range(N):
        for x in range(N):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            r = math.hypot(dx, dy)
            if r > R_OUT:
                continue
            ang = math.atan2(dy, dx)
            phase = (ang + math.pi) / (2 * math.pi) * 20
            frac = abs(phase - round(phase)) * 2.0
            edge_r = R_TOOTH + (R_OUT - R_TOOTH) * (1.0 - frac) ** 1.6

            if r > R_DISC:
                peak = 1.0 - frac
                val = 0.10 + peak * 0.26
                if dx * 0.45 + dy * 0.60 > 3.6:
                    val -= 0.06
                idx = min(3, int(max(0.0, min(1.0, val)) * 4))
                px[x, y] = (*[int(v) for v in bytes(palette[idx].to_bytes(3, "big"))], 255)
                continue

            if r <= 3.4:
                val = 0.84
            elif r <= 7.6:
                val = 0.60
            elif r <= 9.9:
                val = 0.42          # 中间一圈刻纹
            else:
                val = 0.30
            if dx * 0.45 + dy * 0.60 > 4.4:
                val -= 0.15
            if math.hypot(dx + 4.4, dy + 4.8) < 2.9:
                val += 0.26          # 左上高光块（实心，不做环）
            if dx * 0.45 + dy * 0.60 > 5.6:
                val -= 0.12          # 右下阴影
            idx = min(3, int(max(0.0, min(1.0, val)) * 4))
            px[x, y] = (*[int(v) for v in bytes(palette[idx].to_bytes(3, "big"))], 255)

    return img.resize((N * SCALE, N * SCALE), Image.NEAREST)


def main():
    build().save(OUT)
    print("icon written:", OUT)


if __name__ == "__main__":
    main()
