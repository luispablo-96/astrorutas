"""Convierte los renders en los recursos del juego: assets/*.webp + atlas.txt. Uso: empacar.py <carpeta de renders>"""
import os, sys, numpy as np
from PIL import Image, ImageFilter, ImageDraw
import mesa as M
S = sys.argv[1]; A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets')
ab = lambda n, m='RGB': Image.open(os.path.join(S, n + '.png')).convert(m)
W, H = M.IMG_W, M.IMG_H; F = W / 1728
base = ab('base'); ImageDraw.Draw(base).rectangle((int(38 * W / 2160), int(3317 * W / 2160), int(1990 * W / 2160), H), fill=(4, 11, 18))
def esquinas(im):
    """Baja el reflejo de las luces de estudio en el mueble, sin tocar el arco ni los ojos de buey."""
    k = Image.new('L', im.size, 0); d = ImageDraw.Draw(k); h = 3.3; t = np.linspace(np.pi, 2 * np.pi, 120)
    d.rectangle((0, 0, W, H), fill=255); d.polygon([tuple(M.proy(27 + 26.75 * np.cos(v), 27 + 26.75 * np.sin(v), h)[:2]) for v in t] + [tuple(M.proy(x, 99, h)[:2]) for x in (53.75, .25)], fill=0)
    for x in (3.6, 50.4): d.polygon([tuple(M.proy(x + 2.15 * np.cos(v), 3.4 + 2.15 * np.sin(v), h + .4)[:2]) for v in np.linspace(0, 6.283, 60)], fill=0)
    k = np.asarray(k.filter(ImageFilter.GaussianBlur(1.5))).astype(np.float32)[..., None] / 255; p = np.asarray(im).astype(np.float32); l = p.max(2, keepdims=True); n = np.where(l > 26, 26 + 34 * (1 - np.exp(-(l - 26) / 110)), l)
    return Image.fromarray(np.clip(p * (1 - k) + k * p * n / np.maximum(l, 1) * np.array([.8, .97, 1.12]), 0, 255).astype(np.uint8))
base = esquinas(base); base.save(os.path.join(A, 'mesa.webp'), quality=88, method=6)
ab('cartel').save(os.path.join(A, 'cartel.webp'), quality=88, method=6)
from tablero import causticas
Image.fromarray(np.dstack([(np.clip(causticas(768), 0, 1) * 255).astype(np.uint8)] * 3)).resize((512, 512), Image.LANCZOS).save(os.path.join(A, 'agua.webp'), quality=85, method=6)
piezas = {'parches': [], 'luces': []}                    # nombre, imagen, dx, dy
reg = lambda n: [int(v) for v in open(os.path.join(S, n + '.txt')).read().split()]

def pluma(im, m=8):
    """Bordes desvanecidos para que el parche no deje costura."""
    a = np.ones((im.height, im.width), np.float32); r = np.linspace(0, 1, m + 1)[1:]
    a[:m] *= r[:, None]; a[-m:] *= r[::-1][:, None]; a[:, :m] *= r; a[:, -m:] *= r[::-1]
    im = im.convert('RGBA'); im.putalpha(Image.fromarray((a * 255).astype(np.uint8))); return im
def dif(im, x, y):
    """Solo lo que cambia frente a la base, con máscara suave."""
    b = np.asarray(base.crop((x, y, x + im.width, y + im.height))).astype(np.int16); d = np.abs(np.asarray(im).astype(np.int16) - b).max(2)
    m = Image.fromarray(((d > 14) * 255).astype(np.uint8)).filter(ImageFilter.MedianFilter(5)).filter(ImageFilter.MaxFilter(11)).filter(ImageFilter.GaussianBlur(2.5))
    im = im.convert('RGBA'); im.putalpha(m); return im
def recorta(im, x, y):
    b = im.getchannel('A').getbbox(); return im.crop(b), x + b[0], y + b[1]
x, y, *_ = reg('coral')
for i in range(3): piezas['parches'].append(('CORAL%d' % i, *recorta(dif(ab('coral%d' % i), x, y), x, y)))
x, y, *_ = reg('helice')
for i in range(8): piezas['parches'].append(('HELICE%d' % i, pluma(ab('helice%d' % i)), x, y))
x, y, *_ = reg('embolo')
for i in range(6): piezas['parches'].append(('EMBOLO%d' % i, pluma(ab('embolo%d' % i), 3), x, y))
x, y, *_ = reg('paletas'); cx = int(M.proy(M.EJE, 84)[0]) - x
for i in range(8):
    p = ab('paletas%d' % i); piezas['parches'].append(('PALETA0_%d' % i, pluma(p.crop((0, 0, cx, p.height))), x, y)); piezas['parches'].append(('PALETA1_%d' % i, pluma(p.crop((cx, 0, p.width, p.height))), x + cx, y))
# sombra de la bola y destello
def radial(n, f):
    v = (np.arange(n) + .5) / n * 2 - 1; r = np.hypot(*np.meshgrid(v, v)); return f(np.clip(r, 0, 1))
s = Image.new('RGBA', (96, 96), (0, 5, 14, 255)); s.putalpha(Image.fromarray((radial(96, lambda r: (1 - r ** 2) ** 1.5) * 190).astype(np.uint8))); piezas['parches'].append(('SOMBRA', s, 0, 0))
g = (radial(192, lambda r: (1 - r) ** 2.2) * 255).astype(np.uint8); piezas['luces'].append(('HALO', Image.fromarray(np.dstack([g] * 3)), 0, 0))
# onda, chispa y burbuja
def gris(n, f): v = np.clip(radial(n, f), 0, 1); return Image.fromarray(np.dstack([(v * 255).astype(np.uint8)] * 3))
piezas['luces'].append(('ONDA', gris(192, lambda r: np.exp(-((r - .82) / .055) ** 2) + .35 * np.exp(-((r - .72) / .12) ** 2) * (r < .84)), 0, 0))
piezas['luces'].append(('CHISPA', gris(48, lambda r: np.clip(1.5 * (1 - r) ** 2.6 + (r < .22), 0, 1) * (r < 1)), 0, 0))
q = np.asarray(gris(96, lambda r: .55 * np.exp(-((r - .8) / .07) ** 2) + .12 * (r < .8))).astype(np.float32); v = (np.arange(96) + .5) / 48 - 1; X, Y = np.meshgrid(v, v); q += (255 * np.exp(-(((X + .32) / .15) ** 2 + ((Y + .36) / .11) ** 2)))[..., None]; piezas['luces'].append(('BURBUJA', Image.fromarray((np.clip(q, 0, 255) * np.array([.7, .95, 1])).astype(np.uint8)), 0, 0))
# luces: cada una con su resplandor, recortada con máscara radial para no llevarse a la vecina
L = ab('luces')
def recorte_luz(nom, x, y, h, r, resplandor, todo=False):
    u, v, w = M.proy(x, y, h); e = M.camara()['foc'] / w; R = int(r * e * resplandor)
    c = (int(u) - R, int(v) - R, int(u) + R, int(v) + R); im = np.asarray(L.crop(c)).astype(np.float32); q = (np.arange(2 * R) + .5) / R - 1; d = np.hypot(*np.meshgrid(q, q)) * resplandor
    nuc = im * np.clip((1.28 - d) / .1, 0, 1)[..., None] if not todo else im * np.clip((resplandor - d) / .3, 0, 1)[..., None]
    halo = np.asarray(Image.fromarray(np.clip(nuc, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r * e * .55))).astype(np.float32) * np.clip((resplandor - d) / 1.0, 0, 1)[..., None]
    if not todo: nuc = nuc * (np.clip(1.12 - .5 * d ** 2, .55, 1.1) * (1 + .07 * np.sin(np.arctan2(*np.meshgrid(q, q)) * 28)))[..., None] + np.clip(nuc.max(2) / 255, 0, 1)[..., None] * (70 * np.exp(-(d / .42) ** 2))[..., None]      # lente con facetas y centro caliente
    if nom.startswith('LETRA'):      # la letra queda oscura: sin brillo encima
        g = im.max(2) / 255; k = (.12 + .88 * np.clip((g - .35) / .3, 0, 1))[..., None]; k = np.where((d < .8)[..., None], k, 1); nuc = nuc * k; halo = halo * k
    out = np.clip(nuc * (.8 if not todo else .6) + halo * (.75 if not todo else .3), 0, 255).astype(np.uint8)
    piezas['luces'].append((nom, Image.fromarray(out), c[0], c[1]))
for n, x, y, r, c, f, _ in M.LUCES: recorte_luz(n, x, y, 2.4 if f == 'b' else 0, r * (1.35 if f == 'f' else 1.05), 3.4 if f != 'b' else 1.9, f == 'b')
for i, f in enumerate((lambda x: x, M.esp)):
    cx = sum(f(p[0]) for p in M.SLING) / 3; cy = sum(p[1] for p in M.SLING) / 3; recorte_luz('SLING%d' % i, cx, cy, 2, 4.2, 1.9, True)
for i, x in enumerate((3.6, 50.4)): recorte_luz('OJO%d' % i, x, 3.4, 3.3, 2.2, 2.0, True)
# riel
r = ab('riel', 'RGBA'); b = r.getchannel('A').getbbox(); piezas['riel'] = [('RIEL', r.crop(b), b[0], b[1])]
lin = []
for at, ps in piezas.items():
    ps = sorted(ps, key=lambda p: -p[1].height); AN = int(2048 * F) if at == 'parches' else 2048 if at == 'luces' else ps[0][1].width; x = y = alto = 0; pos = []
    for n, im, dx, dy in ps:
        if x + im.width > AN: x = 0; y += alto + 2; alto = 0
        pos.append((x, y)); x += im.width + 2; alto = max(alto, im.height)
    hoja = Image.new('RGBA' if at != 'luces' else 'RGB', (AN, y + alto)); 
    for (n, im, dx, dy), (x, y) in zip(ps, pos): hoja.paste(im, (x, y)); lin.append('%s %s %d %d %d %d %d %d' % (n, at, x, y, im.width, im.height, dx, dy))
    hoja.save(os.path.join(A, at + '.webp'), quality=88, method=6); print(at, hoja.size)
open(os.path.join(A, 'atlas.txt'), 'w').write('\n'.join(lin) + '\n')
# alturas (para tapar la bola detrás de los objetos), a la mitad de resolución; sin las piezas móviles
z = np.asarray(ab('fondo_z', 'L')).copy()
def borra(x0, y0, x1, y1):
    q = [M.proy(x, y, h) for x in (x0, x1) for y in (y0, y1) for h in (0, 2.4)]; z[int(min(v[1] for v in q)):int(max(v[1] for v in q)), int(min(v[0] for v in q)):int(max(v[0] for v in q))] = 0
borra(15.6, 84.2, 33.4, 90.5); borra(1.4, 33.2, 5.0, 36.8); borra(49.5, 90, 52.7, 97)
Image.fromarray(z[::2, ::2]).save(os.path.join(A, 'alturas.png'), optimize=True)
