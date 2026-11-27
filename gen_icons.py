#!/usr/bin/env python3
"""Generate the launcher icon (mic on rounded square) into res/mipmap-*/icon.png.
Requires Pillow: pip install Pillow"""
import os
from PIL import Image, ImageDraw

size = 432
img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
d.rounded_rectangle([0, 0, size - 1, size - 1], radius=int(size * 0.22), fill=(26, 79, 138, 255))
cx = size // 2
w = int(size * 0.20); top = int(size * 0.22); bot = int(size * 0.52)
d.rounded_rectangle([cx - w // 2, top, cx + w // 2, bot], radius=w // 2, fill=(255, 255, 255, 255))
ar = int(size * 0.26)
d.arc([cx - ar, int(size * 0.30), cx + ar, int(size * 0.66)], start=20, end=160, fill=(255, 255, 255, 255), width=int(size * 0.035))
d.line([cx, int(size * 0.66), cx, int(size * 0.76)], fill=(255, 255, 255, 255), width=int(size * 0.035))
d.line([cx - int(size * 0.11), int(size * 0.76), cx + int(size * 0.11), int(size * 0.76)], fill=(255, 255, 255, 255), width=int(size * 0.035))
for px, folder in [(192, 'mipmap-xxxhdpi'), (144, 'mipmap-xxhdpi'), (96, 'mipmap-xhdpi'), (72, 'mipmap-hdpi'), (48, 'mipmap-mdpi')]:
    os.makedirs(f'res/{folder}', exist_ok=True)
    img.resize((px, px), Image.LANCZOS).save(f'res/{folder}/icon.png')
print('icons written to res/')
