"""Ícono de Batiscafo (clásico y adaptable)."""
import math, os
from PIL import Image, ImageDraw, ImageFilter
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'res'); N = 864      # 108 dp a 8x
def fondo():
    im = Image.new('RGB', (N, N)); d = ImageDraw.Draw(im)
    for y in range(N): t = y / N; d.line((0, y, N, y), fill=(int(18 - 14 * t), int(128 - 98 * t), int(158 - 92 * t)))
    for i in range(7):
        p = [(x, 120 + i * 118 + 34 * math.sin(x / 95 + i * 1.3) + 16 * math.sin(x / 41 + i)) for x in range(-10, N + 11, 6)]; d.line(p, fill=(44, 170 - i * 12, 184 - i * 10), width=7, joint='curve')
    return im
def frente():
    im = Image.new('RGBA', (N, N)); haz = Image.new('RGBA', (N, N)); ImageDraw.Draw(haz).polygon((392, 560, 472, 560, 640, 864, 224, 864), fill=(170, 245, 255, 120)); im.alpha_composite(haz.filter(ImageFilter.GaussianBlur(14)))
    d = ImageDraw.Draw(im); L, O = (240, 172, 70, 255), (3, 20, 36, 255)
    d.polygon((262, 372, 176, 312, 176, 500, 262, 440), fill=(255, 98, 62, 255), outline=O, width=14); d.rounded_rectangle((388, 246, 494, 340), 18, fill=L, outline=O, width=14)
    d.rounded_rectangle((232, 316, 676, 484), 84, fill=L, outline=O, width=16); d.rounded_rectangle((276, 334, 634, 372), 19, fill=(255, 220, 146, 255))
    for x in (350, 432, 516, 598): d.line((x, 326, x, 474), fill=(158, 98, 30, 255), width=9)
    d.ellipse((332, 448, 532, 648), fill=(214, 224, 230, 255), outline=O, width=16); d.ellipse((356, 470, 440, 520), fill=(255, 255, 255, 220)); d.ellipse((376, 496, 488, 608), fill=(10, 58, 84, 255), outline=L, width=14); d.ellipse((402, 518, 438, 548), fill=(170, 250, 255, 255))
    return im
f, a = fondo(), frente()
for n, k in (('mdpi', 1), ('hdpi', 1.5), ('xhdpi', 2), ('xxhdpi', 3), ('xxxhdpi', 4)):
    c = os.path.join(R, 'mipmap-' + n); os.makedirs(c, exist_ok=True); t = int(108 * k)
    f.resize((t, t), Image.LANCZOS).save(os.path.join(c, 'fondo.png')); a.resize((t, t), Image.LANCZOS).save(os.path.join(c, 'frente.png'))
    q = f.convert('RGBA'); q.alpha_composite(a); q = q.crop((108, 108, 756, 756)); m = Image.new('L', q.size); ImageDraw.Draw(m).rounded_rectangle((0, 0, 647, 647), 130, fill=255); q.putalpha(m); q.resize((int(48 * k),) * 2, Image.LANCZOS).save(os.path.join(c, 'icono.png'))
c = os.path.join(R, 'mipmap-anydpi-v26'); os.makedirs(c, exist_ok=True)
open(os.path.join(c, 'icono.xml'), 'w').write('<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n    <background android:drawable="@mipmap/fondo" />\n    <foreground android:drawable="@mipmap/frente" />\n</adaptive-icon>\n')
