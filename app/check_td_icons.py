#!/usr/bin/env python3
"""待办小猫图标透明度校验。

2026-12-26 一批量化把 td_* 调色板 PNG 的透明背景与黑色主体合并成
同一色（alpha≈254），白色细节 alpha=0，手机上全是黑方块/白眼睛变洞；
爪子/星星/音符的黑色主体则 alpha=0 变透明。原图在待办空间 assets，
重新生成后必须是真 RGBA、四角透明、主体不透明。发版前跑一遍。
"""
import os, sys
from PIL import Image

base = os.path.dirname(os.path.abspath(__file__))
res = os.path.join(base, 'res/drawable-nodpi')
errors = []
files = sorted(f for f in os.listdir(res) if f.startswith('td_') and f.endswith('.png'))
for f in files:
    im = Image.open(os.path.join(res, f))
    if im.mode != 'RGBA':
        errors.append(f'{f}: mode={im.mode} 不是 RGBA（调色板量化会毁透明度）')
        continue
    corners = [im.getpixel(p)[3] for p in
               [(0, 0), (im.width - 1, 0), (0, im.height - 1), (im.width - 1, im.height - 1)]]
    if max(corners) > 10:
        errors.append(f'{f}: 四角 alpha={corners} 背景不透明（黑方块）')
    opaque = sum(1 for p in im.getdata() if p[3] > 200)
    if opaque < im.width * im.height * 0.02:
        errors.append(f'{f}: 不透明像素只有 {opaque}，主体可能变透明了')
print('td icons:', len(files))
if errors:
    print('\n'.join(errors)); sys.exit(1)
print('TD_ICONS_OK')
