#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""ChinGlish icon generator.

Same style as ssyPromax/2048-n-m-game's make_icons.py:
  supplied photo (blurred) + white translucent wash + dark-brown bold two-line text
  on a rounded transparent square.

The game uses "20" / "48"; ChinGlish uses "CH" / "EN".
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(BASE, "tools", "assets")
RES = os.path.join(BASE, "app", "res")
PREVIEW = os.path.join(ASSETS, "icon_preview_512.png")

TEXT_COLOR = (46, 38, 32)      # 深棕文字 #2E2620（比 2048n_m 原版更深）
MASK_ALPHA = 13                # 白色蒙版 5% 不透明度 (0~255)
LINES = ("CH", "EN")

DENSITIES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}


def load_font(size):
    candidates = [
        os.path.join(ASSETS, "DejaVuSans-Bold.ttf"),
        "DejaVuSans-Bold.ttf",
        r"C:\Windows\Fonts\arialbd.ttf",
        r"C:\Windows\Fonts\msyhbd.ttc",
    ]
    for name in candidates:
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            continue
    return ImageFont.load_default()


def load_background():
    path = os.path.join(ASSETS, "background.jpg")
    if not os.path.exists(path):
        raise SystemExit("缺少 tools/assets/background.jpg（图标背景图）")
    return Image.open(path).convert("RGB")


def cover_square(img, size):
    w, h = img.size
    s = min(w, h)
    img = img.crop(((w - s) // 2, (h - s) // 2, (w + s) // 2, (h + s) // 2))
    return img.resize((size, size), Image.LANCZOS)


def render(size, background):
    # 重虚化：从原来的 1/48 微调到 1/128
    bg = cover_square(background, size).filter(ImageFilter.GaussianBlur(size / 128.0))

    # 白色半透明蒙版，让文字更清楚
    mask = Image.new("RGBA", (size, size), (255, 255, 255, MASK_ALPHA))
    bg = Image.alpha_composite(bg.convert("RGBA"), mask)

    # 圆角裁剪
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    corner = Image.new("L", (size, size), 0)
    cd = ImageDraw.Draw(corner)
    radius = int(size * 0.18)
    cd.rounded_rectangle((0, 0, size - 1, size - 1), radius=radius, fill=255)
    out.paste(bg, (0, 0), corner)
    d = ImageDraw.Draw(out)

    # 两行字母 CH / EN，排版规则与 2048n_m 相同
    f = load_font(int(size * 0.36))
    bboxes = [d.textbbox((0, 0), t, font=f) for t in LINES]
    line_height = max(b[3] - b[1] for b in bboxes)
    gap = size * 0.02
    total = line_height * len(LINES) + gap * (len(LINES) - 1)
    y = (size - total) / 2
    for text, bbox in zip(LINES, bboxes):
        text_width = bbox[2] - bbox[0]
        d.text(((size - text_width) / 2 - bbox[0], y - bbox[1]),
               text, font=f, fill=TEXT_COLOR + (255,))
        y += line_height + gap
    return out


def main():
    background = load_background()
    for name, px in DENSITIES.items():
        folder = os.path.join(RES, "mipmap-" + name)
        os.makedirs(folder, exist_ok=True)
        render(px, background).save(os.path.join(folder, "ic_launcher.png"), optimize=True)
        print("mipmap-%s/ic_launcher.png (%dpx)" % (name, px))
    preview = render(512, background)
    preview.save(PREVIEW)
    print("preview:", PREVIEW)


if __name__ == "__main__":
    main()
