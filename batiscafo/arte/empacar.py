"""Convierte los renders en los recursos del juego: assets/*.webp + atlas.txt. Uso: empacar.py <carpeta de renders>"""
import os, sys, numpy as np
from PIL import Image, ImageFilter, ImageDraw
import mesa as M
S = sys.argv[1]; A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets')
ab = lambda n, m='RGB': Image.open(os.path.join(S, n + '.png')).convert(m)
W, H = M.IMG_W, M.IMG_H; esc = W / 1536
base = ab('base'); base.save(os.path.join(A, 'mesa.webp'), quality=91, method=6)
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
    m = Image.fromarray(((d > 14) * 255).astype(np.uint8)).filter(ImageFilter.MedianFilter(5)).filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(2))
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
# luces: cada una con su resplandor, recortada con máscara radial para no llevarse a la vecina
L = ab('luces')
def recorte_luz(nom, x, y, h, r, resplandor, todo=False):
    u, v, w = M.proy(x, y, h); e = M.camara()['foc'] / w; R = int(r * e * resplandor)
    c = (int(u) - R, int(v) - R, int(u) + R, int(v) + R); im = np.asarray(L.crop(c)).astype(np.float32); q = (np.arange(2 * R) + .5) / R - 1; d = np.hypot(*np.meshgrid(q, q)) * resplandor
    nuc = im * np.clip((1.28 - d) / .1, 0, 1)[..., None] if not todo else im * np.clip((resplandor - d) / .3, 0, 1)[..., None]
    halo = np.asarray(Image.fromarray(np.clip(nuc, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r * e * .55))).astype(np.float32) * np.clip((resplandor - d) / 1.0, 0, 1)[..., None]
    out = np.clip(nuc * (.8 if not todo else .6) + halo * (.75 if not todo else .3), 0, 255).astype(np.uint8)
    piezas['luces'].append((nom, Image.fromarray(out), c[0], c[1]))
for n, x, y, r, c, f, _ in M.LUCES: recorte_luz(n, x, y, 2.4 if f == 'b' else 0, r * (1.35 if f == 'f' else 1.05), 2.5 if f != 'b' else 1.9, f == 'b')
for i, f in enumerate((lambda x: x, M.esp)):
    cx = sum(f(p[0]) for p in M.SLING) / 3; cy = sum(p[1] for p in M.SLING) / 3; recorte_luz('SLING%d' % i, cx, cy, 2, 4.2, 1.9, True)
for i, x in enumerate((3.6, 50.4)): recorte_luz('OJO%d' % i, x, 3.4, 3.3, 2.2, 2.0, True)
# riel
r = ab('riel', 'RGBA'); b = r.getchannel('A').getbbox(); piezas['riel'] = [('RIEL', r.crop(b), b[0], b[1])]
lin = []
for at, ps in piezas.items():
    ps = sorted(ps, key=lambda p: -p[1].height); AN = 2048 if at == 'parches' else 1536 if at == 'luces' else ps[0][1].width; x = y = alto = 0; pos = []
    for n, im, dx, dy in ps:
        if x + im.width > AN: x = 0; y += alto + 2; alto = 0
        pos.append((x, y)); x += im.width + 2; alto = max(alto, im.height)
    hoja = Image.new('RGBA' if at != 'luces' else 'RGB', (AN, y + alto)); 
    for (n, im, dx, dy), (x, y) in zip(ps, pos): hoja.paste(im, (x, y)); lin.append('%s %s %d %d %d %d %d %d' % (n, at, x, y, im.width, im.height, dx, dy))
    hoja.save(os.path.join(A, at + '.webp'), quality=90, method=6); print(at, hoja.size)
open(os.path.join(A, 'atlas.txt'), 'w').write('\n'.join(lin) + '\n')
# alturas (para tapar la bola detrás de los objetos), a la mitad de resolución; sin las piezas móviles
z = np.asarray(ab('fondo_z', 'L')).copy()
def borra(x0, y0, x1, y1):
    q = [M.proy(x, y, h) for x in (x0, x1) for y in (y0, y1) for h in (0, 2.4)]; z[int(min(v[1] for v in q)):int(max(v[1] for v in q)), int(min(v[0] for v in q)):int(max(v[0] for v in q))] = 0
borra(15.6, 84.2, 33.4, 90.5); borra(1.4, 33.2, 5.0, 36.8); borra(49.5, 90, 52.7, 97)
Image.fromarray(z[::2, ::2]).save(os.path.join(A, 'alturas.png'), optimize=True)
