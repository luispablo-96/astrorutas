"""Pinta el tablero (textura del piso): fondo marino con curvas batimétricas, batiscafo y rótulos."""
import math, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import mesa as M
K = 40                                    # px por cm
W, H = int(M.ANCHO * K), int(M.ALTO * K)
AQ = os.path.dirname(os.path.abspath(__file__))
fuente = lambda t, tit=True: ImageFont.truetype(os.path.join(AQ, '..', 'assets', 'titulo.ttf' if tit else 'letra.ttf'), int(t * K))

def ruido(sem, celdas):
    r = np.random.default_rng(sem); out = np.zeros((H, W), np.float32)
    for c, p in celdas:
        g = Image.fromarray(r.random((int(c * H / W) + 2, c + 2)).astype(np.float32)); out += p * np.asarray(g.resize((W, H), Image.BICUBIC))
    return (out - out.min()) / (out.max() - out.min())

def fondo():
    y, x = np.mgrid[0:H, 0:W].astype(np.float32); y /= H; x /= W
    alto = ruido(7, [(4, 1.0), (9, .38), (20, .1)])
    d = np.clip(y * .75 + alto * .5 - .1, 0, 1)[..., None]
    a, b, c = np.array([16, 116, 138.]), np.array([7, 52, 92.]), np.array([5, 16, 44.])
    col = np.where(d < .5, a + (b - a) * d * 2, b + (c - b) * (d - .5) * 2)
    z = alto * 17; gy, gx = np.gradient(z); g = np.hypot(gx, gy) + 1e-5
    dist = np.abs(z - np.round(z)) / g; dist5 = np.abs(z / 4 - np.round(z / 4)) / (g / 4)
    col += np.array([20, 92, 98.]) * np.clip(2.0 - dist, 0, 1)[..., None] * .55
    col += np.array([60, 190, 180.]) * np.clip(3.4 - dist5, 0, 1)[..., None] * .5
    luz = np.exp(-(((x - .45) / .3) ** 2 + ((y - .56) / .16) ** 2))[..., None]
    col += np.array([18, 70, 92.]) * luz
    return Image.fromarray(np.clip(col, 0, 255).astype(np.uint8))

def pintar():
    im = fondo().convert('RGBA')
    # plancton luminoso
    r = np.random.default_rng(3); br = Image.new('RGBA', im.size); d = ImageDraw.Draw(br)
    for _ in range(420):
        x, y, s = r.random() * W, r.random() * H, r.random() ** 3 * 9 + 2
        d.ellipse((x - s, y - s, x + s, y + s), fill=(120, 255, 230, int(60 + 120 * r.random())))
    im.alpha_composite(br.filter(ImageFilter.GaussianBlur(5))); im.alpha_composite(br.filter(ImageFilter.GaussianBlur(1)))
    d = ImageDraw.Draw(im, 'RGBA'); P = lambda *v: [q * K for q in v]
    def elip(x, y, a, b, **k): d.ellipse(P(x - a, y - b, x + a, y + b), **k)
    def texto(x, y, t, tam, col, giro=0, tit=True, borde=(3, 18, 34, 255)):
        f = fuente(tam, tit); c = Image.new('RGBA', (int(K * (tam * len(t) + 2)), int(K * tam * 2))); e = ImageDraw.Draw(c)
        e.text((c.width / 2, c.height / 2), t, font=f, fill=col, anchor='mm', stroke_width=int(K * tam * .1), stroke_fill=borde)
        c = c.rotate(giro, Image.BICUBIC, expand=True); im.alpha_composite(c, (int(x * K - c.width / 2), int(y * K - c.height / 2)))
    LATON, OSC, CREMA, CORAL = (232, 170, 74, 255), (4, 22, 40, 255), (246, 236, 208, 255), (255, 112, 74, 255)
    # haz de luz y batiscafo
    haz = Image.new('RGBA', im.size); e = ImageDraw.Draw(haz)
    e.polygon(P(22.6, 54.6, 26.4, 54.6, 33, 82, 16, 82), fill=(140, 240, 255, 60)); im.alpha_composite(haz.filter(ImageFilter.GaussianBlur(30)))
    d = ImageDraw.Draw(im, 'RGBA')
    d.rounded_rectangle(P(17.6, 48.4, 31.4, 52.2), int(1.9 * K), fill=LATON, outline=OSC, width=9)
    d.rounded_rectangle(P(18.2, 48.8, 30.8, 49.9), int(.55 * K), fill=(255, 214, 130, 255))
    for x in (20.4, 22.8, 26.2, 28.6): d.line(P(x, 48.5, x, 52.1), fill=(150, 96, 30, 255), width=6)
    d.polygon(P(17.9, 49.2, 15.6, 47.9, 15.6, 52.6, 17.9, 51.4), fill=CORAL, outline=OSC, width=7)
    d.rectangle(P(23.2, 46.9, 25.8, 48.5), fill=LATON, outline=OSC, width=7); d.rectangle(P(22.8, 52.0, 26.2, 52.9), fill=(120, 76, 26, 255), outline=OSC, width=6)
    elip(24.5, 54.4, 2.0, 2.0, fill=(206, 214, 218, 255), outline=OSC, width=9); elip(24.5, 54.5, 1.05, 1.05, fill=(12, 60, 84, 255), outline=LATON, width=10); elip(24.2, 54.1, .4, .3, fill=(180, 250, 255, 255))
    # profundímetro (rangos)
    pts = []
    for i in range(0, 221, 2):
        a = math.radians(200 - i); pts.append(((24.5 + 9.2 * math.cos(a)) * K, (65 - 7.2 * math.sin(a)) * K))
    d.line(pts, fill=(6, 26, 46, 235), width=int(2.5 * K), joint='curve'); d.line(pts, fill=(70, 220, 220, 150), width=5)
    for i in range(0, 221, 5):
        a = math.radians(200 - i); q = [(24.5 + (9.2 + o) * math.cos(a), 65 - (7.2 + o) * math.sin(a)) for o in (1.35, 1.7)]
        d.line(P(*q[0], *q[1]), fill=LATON, width=5)
    texto(24.5, 61.6, 'PROFUNDIDAD', 1.0, LATON[:3]); texto(24.5, 67.2, 'CORRIENTE', .85, (255, 150, 210))
    # luces: bases
    for n, x, y, rr, c, f, g in M.LUCES:
        if f == 'b': continue
        col = tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)); osc = tuple(int(v * .34 + 14) for v in col)
        if f == 'c':
            elip(x, y, rr + .3, rr + .3, fill=OSC); elip(x, y, rr + .14, rr + .14, fill=LATON); elip(x, y, rr, rr, fill=osc + (255,)); elip(x - rr * .25, y - rr * .3, rr * .4, rr * .3, fill=tuple(min(255, v + 45) for v in osc) + (130,))
        else:
            for ex, cc in ((.42, OSC), (.2, LATON), (0, osc + (255,))): d.polygon([(a * K, b * K) for a, b in flecha(x, y, rr + ex, g)], fill=cc)
    for i, t in enumerate(('M', 'A', 'R')): texto((22, 27, 32)[i], 16.2, t, 1.3, CREMA[:3])
    for i, x in enumerate((19.4, 22.8, 26.2, 29.6)): texto(x, 71.2, '×%d' % (2, 3, 5, 10)[i], .95, CREMA[:3])
    texto(24.5, 73.3, 'CAMPO', .8, (255, 120, 100))
    texto(6.5, 51.6, 'ÓRBITA', .85, CREMA[:3], 84); texto(17.2, 55.0, 'CORAL', .85, CREMA[:3], -18); texto(36.4, 57.0, 'RAMPA', .85, CREMA[:3], 25)
    texto(36.4, 62.5, 'SUMERGIR', .7, LATON[:3]); texto(43.6, 63.2, 'BOYAS', .8, CREMA[:3], 40)
    texto(2.95, 79, 'CHORRO', .8, (120, 255, 170), 90); texto(M.esp(2.95), 79, 'CHORRO', .8, (120, 255, 170), -90)
    texto(24.5, 91.0, 'SIGUE A FLOTE', .75, LATON[:3])
    # zócalo de medusas y escotillas
    for x, y, rr in M.BUMPERS:
        elip(x, y, rr + 1.0, rr + 1.0, outline=(255, 150, 90, 210), width=9); elip(x, y, rr + 1.5, rr + 1.5, outline=(120, 240, 230, 110), width=5)
        for i in range(16):
            a = i * math.pi / 8; d.line(P(x + (rr + 1.05) * math.cos(a), y + (rr + 1.05) * math.sin(a), x + (rr + 1.45) * math.cos(a), y + (rr + 1.45) * math.sin(a)), fill=(255, 190, 120, 200), width=6)
    # carril del lanzador
    d.rectangle(P(49.2, 28, 53, 97), fill=(5, 24, 40, 215))
    for y in range(36, 88, 5): d.polygon(P(50.2, y + 1.2, 51.1, y, 52, y + 1.2, 51.1, y + .7), fill=(255, 170, 70, 210))
    im.convert('RGB').save(sys.argv[1] if len(sys.argv) > 1 else 'tablero.png')

def flecha(x, y, r, g):
    a = math.radians(g); o = []
    for px, py in ((0, -1.35), (1.05, .15), (.48, .15), (.48, 1.2), (-.48, 1.2), (-.48, .15), (-1.05, .15)):
        px *= r; py *= r; o.append((x + px * math.cos(a) - py * math.sin(a), y + px * math.sin(a) + py * math.cos(a)))
    return o
if __name__ == '__main__': pintar()
