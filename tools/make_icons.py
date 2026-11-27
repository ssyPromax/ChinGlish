#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""ChinGlish launcher icons.

Delegates to the photo-wash-icon skill so the "CH / EN" monogram stays on the skill's
column grid (mono face, 1.15 h-stretch, 4% line gap): every glyph shares its column
(C over E, H over N) instead of the old per-line centring that made the lines stagger.

Run:  python tools/make_icons.py
"""
import os
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
BASE = os.path.dirname(HERE)
SKILL = os.path.join(
    os.path.expanduser("~"), ".dsh", "skills", "photo-wash-icon", "scripts", "make_icons.py"
)

BACKGROUND = os.path.join(HERE, "assets", "background.jpg")
RES = os.path.join(BASE, "app", "res")
PREVIEW = os.path.join(HERE, "assets", "icon_preview_512.png")


def main():
    if not os.path.exists(SKILL):
        raise SystemExit("找不到 photo-wash-icon 技能脚本: " + SKILL)
    if not os.path.exists(BACKGROUND):
        raise SystemExit("缺少 tools/assets/background.jpg（图标背景图）")

    cmd = [
        sys.executable, SKILL,
        "--background", BACKGROUND,
        "--res", RES,
        "--line1", "CH",
        "--line2", "EN",
        "--blur-div", "128",
        "--mask-alpha", "13",
        "--preview", PREVIEW,
    ]
    print(" ".join('"%s"' % c if " " in c else c for c in cmd))
    sys.exit(subprocess.call(cmd))


if __name__ == "__main__":
    main()
