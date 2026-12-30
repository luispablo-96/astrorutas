"""Geometría de la mesa de Batiscafo. Fuente única: la usan la física (assets/mesa.txt)
y el render 3D (arte/render.py). Unidades: centímetros. x a la derecha, y hacia el jugador."""
import math, os, sys

R = 1.3                 # radio de la bola
ANCHO, ALTO = 54.0, 97.0
EJE = 24.5              # eje de simetría de la zona de paletas
esp = lambda x: 2 * EJE - x

segs = []      # x1 y1 x2 y2 radio material
postes = []    # x y r material
def seg(a, b, r=0.0, m='pared'): segs.append((a[0], a[1], b[0], b[1], r, m))
def linea(p, r=0.0, m='pared', cerrada=False):
    q = p + [p[0]] if cerrada else p
    for a, b in zip(q, q[1:]): seg(a, b, r, m)
def arco(cx, cy, r, g0, g1, n):
    return [(cx + r * math.cos(math.radians(g0 + (g1 - g0) * i / n)),
             cy - r * math.sin(math.radians(g0 + (g1 - g0) * i / n))) for i in range(n + 1)]

# --- contorno ---------------------------------------------------------------
ARCO = arco(27, 27, 26, 0, 180, 120)
seg((53, 96), (53, 27)); linea(ARCO); seg((1, 27), (1, 96))
CARRIL = [(48.6, 31.0), (48.6, 96.0)]
linea(CARRIL, 0.6)
COMPUERTA = ((48.6, 30.4), (53.0, 26.2))        # solo deja pasar hacia arriba

# --- parte alta -------------------------------------------------------------
GUIAS = [19.5, 24.5, 29.5, 34.5]
for x in GUIAS: seg((x, 9.0), (x, 14.0), 0.45, 'goma')
ORBITA = arco(27, 27, 21.4, 145, 180, 24) + [(5.6, 44.4)]
linea(ORBITA, 0.4)
BUMPERS = [(21, 22, 3.1), (33, 22, 3.1), (27, 30, 3.1), (39.2, 30, 3.1)]

# --- islas ------------------------------------------------------------------
ISLA_A = [(5.6, 37.0), (16.8, 41.2), (17.4, 42.6), (7.6, 46.9), (6.0, 44.8)]
linea(ISLA_A, 0.3, cerrada=True)
ISLA_B = [(35.2, 48.6), (37.0, 42.5), (39.6, 38.5), (43.6, 43.2), (40.2, 50.6)]
linea(ISLA_B, 0.3)
BOCA = ((35.2, 48.6), (40.2, 50.6))             # entrada de la rampa
RIEL = [(37.7, 49.6, 0), (39.3, 45.6, 1.9), (40.0, 41.2, 3.9), (38.0, 37.4, 5.2), (33.0, 36.2, 5.6),
        (26.0, 38.6, 5.4), (18.0, 45.0, 5.0), (11.2, 52.8, 4.4), (7.6, 59.6, 3.6), (6.9, 65.0, 2.4), (6.9, 68.0, 1.0)]

# desviadores: evitan que la bola pegada a la pared caiga directo al carril exterior
DESV = [[(1.0, 55.5), (3.6, 60.0), (1.0, 63.5)], [(48.0, 61.4), (46.4, 63.4), (48.0, 65.4)]]
for d in DESV: linea(d, 0.0, 'goma')

# --- parte baja -------------------------------------------------------------
GUIA_BAJA = [(4.9, 66.0), (4.9, 76.6), (14.4, 82.6)]
SLING = [(9.0, 64.5), (9.0, 73.3), (14.6, 76.9)]
for f in (lambda x: x, esp):
    linea([(f(x), y) for x, y in GUIA_BAJA], 0.35)
    s = [(f(x), y) for x, y in SLING]
    seg(s[0], s[1], 0.5, 'goma'); seg(s[1], s[2], 0.5, 'goma')
SLINGS = [(SLING[0], SLING[2]), ((esp(SLING[0][0]), SLING[0][1]), (esp(SLING[2][0]), SLING[2][1]))]
PALETA = dict(x=15.1, y=83.95, largo=7.8, r1=1.15, r2=0.65, reposo=30.0, arriba=-30.0)
postes.append((4.9, 66.0, 0.6, 'goma')); postes.append((esp(4.9), 66.0, 0.6, 'goma'))

# --- blancos ----------------------------------------------------------------
def abatibles():
    (x0, y0), (x1, y1) = ISLA_A[3], ISLA_A[2]
    L = math.hypot(x1 - x0, y1 - y0); ux, uy = (x1 - x0) / L, (y1 - y0) / L
    nx, ny = -uy, ux
    out = []
    for t in (0.19, 0.5, 0.81):
        cx, cy = x0 + ux * L * t + nx * 0.75, y0 + uy * L * t + ny * 0.75
        out.append((cx - ux * 1.6, cy - uy * 1.6, cx + ux * 1.6, cy + uy * 1.6))
    return out
ABATIBLES = abatibles()
BLANCOS = [(47.4, y - 1.6, 47.4, y + 1.6) for y in (51.0, 55.2, 59.4)]

# --- sensores: nombre, x1 y1 x2 y2 -------------------------------------------
SENSORES = [('LETRA0', 20.2, 11.5, 23.8, 11.5), ('LETRA1', 25.2, 11.5, 28.8, 11.5), ('LETRA2', 30.2, 11.5, 33.8, 11.5),
            ('MOLINETE', 1, 35.0, 5.2, 35.0),
            ('FUERA_I', 1, 71, 4.5, 71), ('DENTRO_I', 5.3, 71, 8.5, 71),
            ('DENTRO_D', esp(8.5), 71, esp(5.3), 71), ('FUERA_D', esp(4.5), 71, 48, 71),
            ('ORBITA', 9.0, 5.5, 13.0, 12.5)]
ESCOTILLAS = [(8.6, 33.2, 1.5, 62, 20), (46.2, 35.4, 1.4, -40, 48)]     # x y r  vx vy de salida

# --- luces: nombre x y radio color forma(c círculo, f flecha, b medusa) giro ---
CIAN, AMBAR, ROJO, VERDE, ROSA, BLANCO = '22d8ff', 'ffa21a', 'ff3a2a', '35ff7a', 'ff4fb0', 'fff0d0'
LUCES = []
def luz(n, x, y, r, c, f='c', g=0): LUCES.append((n, x, y, r, c, f, g))
for i, x in enumerate((22, 27, 32)): luz('LETRA%d' % i, x, 16.2, 1.1, AMBAR)
for i, (x, y, r) in enumerate(BUMPERS): luz('MEDUSA%d' % i, x, y, r, BLANCO, 'b')
for i, (x1, y1, x2, y2) in enumerate(ABATIBLES): luz('ABATIBLE%d' % i, (x1 + x2) / 2 + 0.95, (y1 + y2) / 2 + 2.1, 0.85, ROSA)
for i, (x1, y1, x2, y2) in enumerate(BLANCOS): luz('BLANCO%d' % i, 45.2, (y1 + y2) / 2, 0.95, VERDE)
luz('F_ORBITA', 4.0, 51.6, 1.5, CIAN, 'f', 6)
luz('F_ABATIBLES', 15.8, 52.0, 1.5, CIAN, 'f', -18)
luz('F_CENTRO', 25.4, 45.5, 1.5, CIAN, 'f', 0)
luz('F_RAMPA', 35.4, 54.6, 1.5, CIAN, 'f', 25)
luz('F_BLANCOS', 41.4, 60.2, 1.5, CIAN, 'f', 52)
luz('INMERSION', 36.4, 60.4, 1.25, AMBAR)
luz('CHORRO_I', 2.95, 75.5, 0.95, VERDE); luz('CHORRO_D', esp(2.95), 75.5, 0.95, VERDE)
luz('DENTRO_I', 6.9, 74.6, 0.85, AMBAR); luz('DENTRO_D', esp(6.9), 74.6, 0.85, AMBAR)
for i in range(9):                                   # rangos: medio anillo de profundímetro
    a = math.radians(200 - 27.5 * i)
    luz('RANGO%d' % i, 24.5 + 9.2 * math.cos(a), 65.0 - 7.2 * math.sin(a), 0.85, CIAN)
for i, x in enumerate((19.4, 22.8, 26.2, 29.6)): luz('MULTI%d' % i, x, 71.2, 1.05, ROJO)
for i, x in enumerate((21.6, 24.5, 27.4)): luz('TRIO%d' % i, x, 64.6, 1.0, ROSA)
luz('OTRA', 24.5, 88.6, 1.3, AMBAR)
luz('CORRIENTE0', 11.8, 34.4, 0.85, VERDE); luz('CORRIENTE1', 43.4, 36.8, 0.8, VERDE)

LANZADOR = (51.1, 90.0)

# --- cámara (perspectiva de jugador) ------------------------------------------
IMG_W, IMG_H = 1728, 2664
def camara():
    """Matriz 3x4: (x, -y, h, 1) -> (u*w, v*w, w) en píxeles del render; w = profundidad en cm."""
    elev = math.radians(66); dist = 205.0
    obj = (27.0, -47.0, 0.0)
    pos = (obj[0], obj[1] - dist * math.cos(elev), dist * math.sin(elev))
    f = tuple((o - p) / dist for o, p in zip(obj, pos))                 # adelante
    r = (1.0, 0.0, 0.0)
    u = (r[1] * f[2] - r[2] * f[1], r[2] * f[0] - r[0] * f[2], r[0] * f[1] - r[1] * f[0])
    u = tuple(-c for c in u) if u[1] < 0 else u
    def cam(p):
        d = [a - b for a, b in zip(p, pos)]
        return sum(a * b for a, b in zip(d, r)), sum(a * b for a, b in zip(d, u)), sum(a * b for a, b in zip(d, f))
    # focal: el borde inferior de la mesa llena el ancho
    x0, _, z0 = cam((0, -ALTO, 0)); x1, _, _ = cam((ANCHO, -ALTO, 0))
    foc = IMG_W / ((x1 - x0) / z0)
    ya = cam((27, 0.0, 3.0)); yb = cam((27, -ALTO, 0))
    va, vb = -foc * ya[1] / ya[2], -foc * yb[1] / yb[2]
    cy = IMG_H - vb                                                     # el borde inferior toca el fondo
    M = []
    t = [-sum(a * b for a, b in zip(e, pos)) for e in (r, u, f)]
    cx = IMG_W / 2
    M.append([foc * r[i] + cx * f[i] for i in range(3)] + [foc * t[0] + cx * t[2]])
    M.append([-foc * u[i] + cy * f[i] for i in range(3)] + [-foc * t[1] + cy * t[2]])
    M.append(list(f) + [t[2]])
    return dict(M=M, foc=foc, cy=cy, pos=pos, elev=elev, arriba=va + cy)
def proy(x, y, h=0.0):
    M = camara()['M']; p = (x, -y, h, 1)
    a, b, w = (sum(m * q for m, q in zip(f, p)) for f in M)
    return a / w, b / w, w

def exportar(ruta):
    L = ['# generado por arte/mesa.py; no editar a mano']
    F = lambda *a: ' '.join(v if isinstance(v, str) else ('%.4f' % v).rstrip('0').rstrip('.') for v in a)
    L.append(F('imagen', IMG_W, IMG_H))
    L.append('camara ' + ' '.join('%.7f' % v for f in camara()['M'] for v in f))
    L.append(F('bola', R)); L.append(F('lanzador', *LANZADOR))
    for s in segs: L.append(F('seg', *s))
    for p in postes: L.append(F('poste', *p))
    L.append(F('compuerta', *COMPUERTA[0], *COMPUERTA[1]))
    for b in BUMPERS: L.append(F('medusa', *b))
    for a, b in SLINGS: L.append(F('sling', *a, *b, 0.5))
    for a in ABATIBLES: L.append(F('abatible', *a))
    for a in BLANCOS: L.append(F('blanco', *a))
    for s in SENSORES: L.append(F('sensor', *s))
    for e in ESCOTILLAS: L.append(F('escotilla', *e))
    L.append(F('boca', *BOCA[0], *BOCA[1]))
    for r in RIEL: L.append(F('riel', *r))
    P = PALETA
    L.append(F('paleta', P['x'], P['y'], P['largo'], P['r1'], P['r2'], P['reposo'], P['arriba']))
    L.append(F('paleta', esp(P['x']), P['y'], P['largo'], P['r1'], P['r2'], 180 - P['reposo'], 180 - P['arriba']))
    for l in LUCES: L.append(F('luz', *l))
    open(ruta, 'w').write('\n'.join(L) + '\n')

def plano(ruta, k=16):
    from PIL import Image, ImageDraw
    im = Image.new('RGB', (int(ANCHO * k), int(ALTO * k)), '#04202c'); d = ImageDraw.Draw(im)
    for x1, y1, x2, y2, r, m in segs:
        d.line((x1 * k, y1 * k, x2 * k, y2 * k), fill='#ff8855' if m == 'goma' else 'white', width=max(2, int(2 * r * k)))
    c = lambda x, y, r, **a: d.ellipse(((x - r) * k, (y - r) * k, (x + r) * k, (y + r) * k), **a)
    for x, y, r, _ in postes: c(x, y, r, fill='#ff8855')
    for x, y, r in BUMPERS: c(x, y, r, outline='magenta', width=4)
    for (a, b) in SLINGS + [COMPUERTA, BOCA]: d.line((a[0] * k, a[1] * k, b[0] * k, b[1] * k), fill='yellow', width=5)
    for s in ABATIBLES + BLANCOS: d.line([v * k for v in s], fill='red', width=8)
    for s in SENSORES: d.line([v * k for v in s[1:]], fill='#00ff88', width=2)
    for e in ESCOTILLAS: c(*e[:3], outline='cyan', width=3)
    d.line([(x * k, y * k) for x, y, _ in RIEL], fill='#888', width=3)
    for n, x, y, r, col, f, g in LUCES: c(x, y, r, outline='#' + col)
    P = PALETA
    for x, s in ((P['x'], 1), (esp(P['x']), -1)):
        for ang in (P['reposo'], P['arriba']):
            a = math.radians(ang); d.line((x * k, P['y'] * k, (x + s * P['largo'] * math.cos(a)) * k, (P['y'] + P['largo'] * math.sin(a)) * k), fill='orange', width=20)
    c(*LANZADOR, R, fill='silver'); im.save(ruta)

if __name__ == '__main__':
    aq = os.path.dirname(os.path.abspath(__file__))
    exportar(os.path.join(aq, '..', 'assets', 'mesa.txt'))
    c = camara(); print('arriba', c['arriba'], 'foc', c['foc'], [proy(*p) for p in ((0, 0), (54, 0), (0, 97), (54, 97))])
    if len(sys.argv) > 1: plano(sys.argv[1])
