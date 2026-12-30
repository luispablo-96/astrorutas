"""Compone la textura del piso: arte de lamina.py, luces apagadas y rótulos. Uso: tablero.py <lamina.png> <tablero.png>"""
import math, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import mesa as M
K = 40                                    # px por cm
W, H = int(M.ANCHO * K), int(M.ALTO * K)
AQ = os.path.dirname(os.path.abspath(__file__))
fuente = lambda t, tit=True: ImageFont.truetype(os.path.join(AQ, '..', 'assets', 'titulo.ttf' if tit else 'letra.ttf'), int(t * K))

VENTANA = (17.75, 47.75, 31.25, 55.75, 1.6)            # x0 y0 x1 y1 radio: vitrina del batiscafo, bajo el tablero

def causticas(n, sem=9, m=6):
    """Red de luz del agua, periódica (Worley F2-F1 sobre una rejilla desordenada y ondulada)."""
    r = np.random.default_rng(sem); p = [((i + .5 + .42 * (r.random() * 2 - 1)) / m, (j + .5 + .42 * (r.random() * 2 - 1)) / m) for i in range(m) for j in range(m)]
    g = (np.arange(n) + .5) / n; X, Y = np.meshgrid(g, g); w = 2 * np.pi; X, Y = X + .022 * np.sin(w * (Y * 3 + .2)) + .012 * np.sin(w * (Y * 5 + X * 2)), Y + .022 * np.sin(w * (X * 2 + .7)) + .012 * np.sin(w * (X * 5 - Y * 3))
    a = np.full((n, n), 9.0); b = a.copy()
    for x, y in p: d = np.hypot(np.abs((X - x + .5) % 1 - .5), np.abs((Y - y + .5) % 1 - .5)); b = np.minimum(b, np.maximum(a, d)); a = np.minimum(a, d)
    v = np.clip(1 - (b - a) * m * 1.25, 0, 1); return np.clip(v ** 4 * .55 + v ** 14 * .55, 0, 1)

def pintar(lamina, salida):
    im = Image.open(lamina).convert('RGB').resize((W, H), Image.LANCZOS); a = np.asarray(im).astype(np.float32) / 255
    y, x = np.mgrid[0:H, 0:W].astype(np.float32); y /= K; x /= K
    c = causticas(1200); c = np.tile(c, (H // 1200 + 1, W // 1200 + 1))[:H, :W]; f = np.clip(1 - y / 46, 0, 1) ** 1.2      # luz del sol, solo cerca de la superficie
    a += (c * f * .20)[..., None] * np.array([.55, .95, .85])
    luz = np.exp(-(((x - 24.5) / 14) ** 2 + ((y - 65) / 9) ** 2)); a *= (1 - .38 * luz)[..., None]                             # calma detrás del profundímetro
    im = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8))
    comp = lambda capa, q=(0, 0): im.paste(capa.convert('RGB'), q, capa)      # im es RGB para que ImageDraw mezcle las transparencias
    r = np.random.default_rng(3); br = Image.new('RGBA', im.size); d = ImageDraw.Draw(br)
    for _ in range(260):                                # plancton luminoso
        px, py, s = r.random() * W, r.random() * H, r.random() ** 3 * 7 + 1.5; d.ellipse((px - s, py - s, px + s, py + s), fill=(120, 255, 230, int(50 + 110 * r.random())))
    comp(br.filter(ImageFilter.GaussianBlur(6))); comp(br.filter(ImageFilter.GaussianBlur(1)))
    P = lambda *v: [q * K for q in v]
    def elip(x, y, a, b, **k): d.ellipse(P(x - a, y - b, x + a, y + b), **k)
    def texto(x, y, t, tam, col, giro=0, tit=True, borde=(2, 10, 26, 255), g=.13):
        f = fuente(tam, tit); c = Image.new('RGBA', (int(K * (tam * len(t) + 2)), int(K * tam * 2.4))); e = ImageDraw.Draw(c)
        e.text((c.width / 2, c.height / 2), t, font=f, fill=col, anchor='mm', stroke_width=int(K * tam * g), stroke_fill=borde)
        c = c.rotate(giro, Image.BICUBIC, expand=True); q = (int(x * K - c.width / 2), int(y * K - c.height / 2))
        if g: so = Image.new('RGBA', c.size, (1, 6, 18, 0)); so.putalpha(c.getchannel('A').filter(ImageFilter.GaussianBlur(10)).point(lambda v: int(v * .8))); comp(so, q)
        comp(c, q)
    LATON, OSC, CREMA = (240, 184, 92, 255), (3, 13, 30, 255), (250, 240, 214, 255)
    # profundímetro (rangos)
    arco = lambda R, a0=-6, a1=226: [((24.5 + (9.2 + R) * math.cos(math.radians(200 - i))) * K, (65 - (7.2 + R) * math.sin(math.radians(200 - i))) * K) for i in range(a0, a1 + 1)]
    so = Image.new('RGBA', im.size); ImageDraw.Draw(so).line(arco(0), fill=(0, 4, 14, 210), width=int(3.4 * K), joint='curve'); comp(so.filter(ImageFilter.GaussianBlur(22)))
    d = ImageDraw.Draw(im, 'RGBA'); d.line(arco(0), fill=LATON, width=int(2.86 * K), joint='curve'); d.line(arco(0), fill=(5, 20, 42, 255), width=int(2.62 * K), joint='curve'); d.line(arco(0), fill=(60, 200, 220, 120), width=5)
    for i in range(0, 221, 5):
        g = math.radians(200 - i); l = .52 if i % 55 else .8; q = [(24.5 + (9.2 + o) * math.cos(g), 65 - (7.2 + o) * math.sin(g)) for o in (1.27, 1.27 - l)]; d.line(P(*q[0], *q[1]), fill=(250, 214, 150, 255 if i % 55 == 0 else 150), width=5)
    # luces: aro de latón y lente con facetas, apagadas
    for n, x, y, rr, c, f, g in M.LUCES:
        if f == 'b': continue
        col = np.array([int(c[i:i + 2], 16) for i in (0, 2, 4)]); t = lambda k, s=0: tuple(int(min(255, v * k + s)) for v in col) + (255,)
        if f == 'c':
            elip(x, y + .12, rr + .42, rr + .42, fill=(0, 4, 14, 150)); elip(x, y, rr + .3, rr + .3, fill=OSC); elip(x, y, rr + .2, rr + .2, fill=LATON); elip(x, y, rr + .04, rr + .04, fill=OSC); elip(x, y, rr, rr, fill=t(.42 if n[:5] != 'LETRA' else .62, 12)); k = 28
            for i in range(k): d.pieslice(P(x - rr, y - rr, x + rr, y + rr), i * 360 / k, (i + .5) * 360 / k, fill=t(.52 if n[:5] != 'LETRA' else .72, 16))
            elip(x, y, rr * .66, rr * .66, fill=t(.47 if n[:5] != 'LETRA' else .68, 18)); elip(x - rr * .22, y - rr * .3, rr * .34, rr * .22, fill=(255, 255, 255, 46))
        else:
            for ex, cc in ((.5, OSC), (.34, LATON), (.08, OSC), (0, t(.32, 12))): d.polygon([(p * K, q * K) for p, q in flecha(x, y, rr + ex, g)], fill=cc)
            d.polygon([(p * K, q * K) for p, q in flecha(x, y, rr * .62, g)], fill=t(.45, 18))
    for x, y, t, tam in LETRAS: texto(x, y, t, tam, (24, 10, 2) if t in 'MAR' else CREMA[:3], g=0)
    texto(24.5, 61.5, 'PROFUNDIDAD', 1.05, LATON[:3]); texto(24.5, 67.2, 'CORRIENTE', .9, (255, 160, 215)); texto(24.5, 73.4, 'CAMPO', .9, (255, 130, 105))
    texto(6.7, 51.8, 'ÓRBITA', .95, CREMA[:3], 84); texto(14.4, 55.2, 'CORAL', .95, CREMA[:3], -18); texto(37.0, 57.2, 'RAMPA', .95, CREMA[:3], 25)
    texto(36.4, 62.8, 'SUMERGIR', .82, LATON[:3]); texto(43.4, 63.4, 'BOYAS', .9, CREMA[:3], 40)
    texto(2.95, 79.2, 'CHORRO', .88, (130, 255, 180), 90); texto(M.esp(2.95), 79.2, 'CHORRO', .88, (130, 255, 180), -90); texto(24.5, 91.1, 'SIGUE A FLOTE', .88, LATON[:3])
    d = ImageDraw.Draw(im, 'RGBA')
    for x, y, rr in M.BUMPERS:                          # zócalo de las medusas
        so = Image.new('RGBA', im.size); ImageDraw.Draw(so).ellipse(P(x - rr - 1.7, y - rr - 1.7, x + rr + 1.7, y + rr + 1.7), fill=(2, 12, 34, 215)); comp(so.filter(ImageFilter.GaussianBlur(5))); d = ImageDraw.Draw(im, 'RGBA')
        for R, c, g in ((1.6, LATON, 7), (1.12, (255, 120, 170, 255), 12), (.62, (90, 235, 240, 190), 5)): elip(x, y, rr + R, rr + R, outline=c, width=g)
        for i in range(24): g = i * math.pi / 12; elip(x + (rr + 1.36) * math.cos(g), y + (rr + 1.36) * math.sin(g), .09, .09, fill=(255, 225, 170, 255))
    # carril del lanzador
    d.rectangle(P(49.2, 28, 53, 97), fill=(4, 16, 34, 225))
    for y in range(34, 88, 4): d.polygon(P(50.0, y + 1.35, 51.1, y, 52.2, y + 1.35, 51.1, y + .75), fill=(255, 176, 76, 235))
    # la vitrina es un hueco real
    v = VENTANA; q = Image.new('L', im.size, 255); ImageDraw.Draw(q).rounded_rectangle(P(*v[:4]), int(v[4] * K), fill=0); im = im.convert('RGBA'); im.putalpha(q); im.save(salida, compress_level=2)

LETRAS = [((22, 27, 32)[i], 16.2, 'MAR'[i], 1.55) for i in range(3)] + [((19.4, 22.8, 26.2, 29.6)[i], 71.2, '×%d' % (2, 3, 5, 10)[i], (1.12, 1.12, 1.12, .95)[i]) for i in range(4)]
def flecha(x, y, r, g):
    a = math.radians(g); o = []
    for px, py in ((0, -1.35), (1.05, .15), (.48, .15), (.48, 1.2), (-.48, 1.2), (-.48, .15), (-1.05, .15)):
        px *= r; py *= r; o.append((x + px * math.cos(a) - py * math.sin(a), y + px * math.sin(a) + py * math.cos(a)))
    return o
if __name__ == '__main__': pintar(sys.argv[1], sys.argv[2])
