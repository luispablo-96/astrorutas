"""Renderiza la mesa en 3D con Blender (módulo bpy). Uso: python3 render.py <salida> <pase> [escala] [muestras]
pases: base, luces, fondo_z, riel, coral0..2, paletas0..7, helice0..7, embolo0..5"""
import bpy, math, os, sys
import mesa as M
from taller import *
sal, pase = sys.argv[1], sys.argv[2]
esc = float(sys.argv[3]) if len(sys.argv) > 3 else 1.0
muestras = int(sys.argv[4]) if len(sys.argv) > 4 else 96
n = lambda pre: int(pase[len(pre):]) if pase.startswith(pre) and pase != pre else None
SOLO_LUZ = pase == 'luces'

def riel():
    R = catmull(M.RIEL); iz, de, base = [], [], []
    for i, p in enumerate(R):
        a, b = R[max(0, i - 1)], R[min(len(R) - 1, i + 1)]; tx, ty = b[0] - a[0], b[1] - a[1]; l = math.hypot(tx, ty); nx, ny = -ty / l, tx / l
        iz.append((p[0] + nx * 1.35, p[1] + ny * 1.35, p[2] + 1.5)); de.append((p[0] - nx * 1.35, p[1] - ny * 1.35, p[2] + 1.5)); base.append((p[0], p[1], p[2] - .15))
    c = 14                                      # antes de esto la rampa es maciza
    tubo(iz[c:], .17, LATON); tubo(de[c:], .17, LATON)
    for i in range(c + 2, len(R), 6):
        q = [iz[i], tuple((iz[i][k] * 3 + base[i][k]) / 4 - (.5 if k == 2 else 0) for k in range(3)), base[i], tuple((de[i][k] * 3 + base[i][k]) / 4 - (.5 if k == 2 else 0) for k in range(3)), de[i]]
        tubo(q, .11, LATON)
    return R

def paleta(x, y, ang, lado):
    P = M.PALETA; a = math.radians(ang); b = (x + P['largo'] * math.cos(a), y + P['largo'] * math.sin(a))
    extruir('pal', capsula((x, y), b, P['r1'], P['r2']), .35, 1.9, GOMA, .15); extruir('pal2', capsula((x, y), b, P['r1'] - .22, P['r2'] - .2), .3, 2.35, CREMA, .16)
    cilindro(x, y, .5, 2.3, 2.6, LATON, 24, .08)

def escena():
    # tablero
    t = bpy.data.materials.new('tablero'); t.use_nodes = True; nt = t.node_tree; b = nt.nodes['Principled BSDF']; b.inputs['Roughness'].default_value = .5; b.inputs['Specular IOR Level'].default_value = .15; b.inputs['Coat Weight'].default_value = .55; b.inputs['Coat Roughness'].default_value = .045
    im = nt.nodes.new('ShaderNodeTexImage'); im.image = bpy.data.images.load(os.path.join(sal, 'tablero.png')); nt.links.new(im.outputs[0], b.inputs['Base Color']); nt.links.new(im.outputs[1], b.inputs['Alpha'])
    A, B = M.ANCHO, M.ALTO; o = malla('piso', [(0, -B, 0), (A, -B, 0), (A, 0, 0), (0, 0, 0)], [(0, 1, 2, 3)], t)
    uv = o.data.uv_layers.new(); [setattr(uv.data[i], 'uv', c) for i, c in enumerate(((0, 0), (1, 0), (1, 1), (0, 1)))]
    if not SOLO_LUZ: vitrina()
    # mueble y contorno
    borde = [(53, 97)] + [(53, 27)] + M.ARCO[1:] + [(1, 97)]
    extruir('mueble', [(54, 97)] + borde + [(0, 97), (0, 0), (54, 0)], -.5, 3.2, OSCURO, 0)
    franja([(53.22, 97)] + [(27 + (x - 27) * 26.22 / 26, 27 + (y - 27) * 26.22 / 26) if y < 27.01 else (53.22 if x > 27 else .78, y) for x, y in borde[1:-1]] + [(.78, 97)], .22, 0, 3.6, LATON)
    if not SOLO_LUZ:                                 # pared interior de acero azul y tira de luz
        franja([(27 + (x - 27) * 25.93 / 26, 27 + (y - 27) * 25.93 / 26) for x, y in M.ARCO], .05, 0, 3.4, PARED, w=0); tubo([(27 + (x - 27) * 25.72 / 26, 27 + (y - 27) * 25.72 / 26, 2.75) for x, y in M.ARCO[4:-4:2]], .1, NEON)
        for y in range(40, 92, 9): foco(1.6, -y, 2.6, 26, '35cfff', .2)
    for x, y in ((3.6, 3.4), (50.4, 3.4)):           # ojos de buey en las esquinas
        aro(x, y, 3.3, 2.0, .42, LATON); cilindro(x, y, 1.8, 3.1, 3.35, mat('vidrio', '0a4a66', .1, .08, '2ad4ff', 2.2 if SOLO_LUZ else .6, capa=1))
        for i in range(8): tornillo(x + 2.0 * math.cos(i * math.pi / 4), y + 2.0 * math.sin(i * math.pi / 4), 3.7, .18)
    franja(M.CARRIL, .6, 0, 3.0, OSCURO); franja(M.CARRIL, .28, 2.9, 3.15, LATON); 
    g = M.COMPUERTA; tubo([(*g[0], .6), (*g[0], 2.8), (*g[1], 2.8), (*g[1], .6)], .1, ACERO)
    for x in M.GUIAS: franja([(x, 9), (x, 14)], .45, .2, 1.9, GOMA); franja([(x, 9), (x, 14)], .27, 1.7, 2.4, CREMA); tornillo(x, 9.1, 2.4, .22); tornillo(x, 13.9, 2.4, .22)
    franja(M.ORBITA, .4, 0, 2.9, TEAL); franja(M.ORBITA, .16, 2.8, 3.05, LATON)
    for d in M.DESV: extruir('desv', d, 0, 2.2, GOMA, .15)
    # islas
    extruir('islaA', M.ISLA_A, 0, 2.5, ROCA, .25); franja(M.ISLA_A + [M.ISLA_A[0]], .3, .5, 1.7, GOMA)
    import numpy as np
    rn = np.random.default_rng(8); CR = [mat('cr%d' % i, c, 0, .35, c, 0 if SOLO_LUZ else .12, capa=.5) for i, c in enumerate(('ff4f86', 'ff8a2a', 'c86bff', 'ffd9a8'))]
    for x, y, g, L, k in ((9.0, 43.8, -.15, .95, 0), (11.9, 43.6, .25, .75, 1), (14.6, 42.9, .1, .6, 2), (7.2, 41.4, -.3, .6, 3)): rama(rn, x, y, 2.4, g, L, .19 * L / .8, CR[k], 3, .55)
    for i in range(16): x, y = 6.8 + i * .62, 40.0 + i * .16 + rn.uniform(0, 2.6); bola3(x, -y, 2.45, rn.uniform(.12, .28), CR[int(rn.integers(4))], k=12)
    B5 = M.ISLA_B; extruir('islaB', [B5[1], B5[2], B5[3], (42.6, 45.4), (37.0, 43.3)], 0, 2.4, ROCA, .2)
    franja(B5, .3, 0, 2.9, LATON)
    R = catmull(M.RIEL)[:20]; V, F = [], []              # plano inclinado
    for i, p in enumerate(R):
        a, b2 = R[max(0, i - 1)], R[min(19, i + 1)]; tx, ty = b2[0] - a[0], b2[1] - a[1]; l = math.hypot(tx, ty); nx, ny = -ty / l, tx / l; w = 2.45 - i * .055
        V += [(p[0] + nx * w, -(p[1] + ny * w), p[2] + .03), (p[0] - nx * w, -(p[1] - ny * w), p[2] + .03)]
        if i: F.append((2 * i - 2, 2 * i - 1, 2 * i + 1, 2 * i))
    malla('rampa', V, F, ROJO, True)
    for i in range(2, 18, 4): malla('raya', [(V[2 * i + q][0], V[2 * i + q][1], V[2 * i + q][2] + .05) for q in (0, 1)] + [(V[2 * i + 2 + q][0], V[2 * i + 2 + q][1], V[2 * i + 2 + q][2] + .05) for q in (1, 0)], [(0, 1, 2, 3)], CREMA)
    # medusas
    for x, y, r in M.BUMPERS:
        cilindro(x, y, r - .35, 0, .35, LATON)
        if not SOLO_LUZ:
            torno(x, y, [(.9, .3), (.8, 1.5), (0, 1.7)], NUCLEO, 32); bola3(x, -y, 2.45, .85, NUCLEO, k=24); foco(x, -y, 1.3, 60, 'ff74c4', .6)
            for i in range(18):                      # tentáculos cortos bajo la campana
                a = i * math.pi / 9; q = r - .72; tubo([(x + (q + .12 * math.sin(i * 2 + t)) * math.cos(a + .06 * t), y + (q + .12 * math.sin(i * 2 + t)) * math.sin(a + .06 * t), 2.3 - t * .5) for t in range(5)], .1, VELO)
        else: torno(x, y, [(r - .9, .3), (r - .75, 1.6), (r - .6, 2.2)], CREMA)
        aro(x, y, .95, r - .28, .28, GOMA)
        emi = mat('emi', 'ffd9ea', 0, .12, 'ffffff', .75) if SOLO_LUZ else MEDUSA
        dom = [(r - .1 + .16 * math.sin(0), 2.0)] + [(r * math.cos(t * math.pi / 24), 2.25 + 1.75 * math.sin(t * math.pi / 24)) for t in range(0, 13)]
        torno(x, y, dom, emi)
        if not SOLO_LUZ: torno(x, y, [(r + .1 + .13 * (i % 2), 2.02 + .02 * i) for i in range(4)] , VELO)
        for i in range(12):                          # radios de la campana
            a = i * math.pi / 6; tubo([(x + r * 1.005 * math.cos(t * math.pi / 24) * math.cos(a), y + r * 1.005 * math.cos(t * math.pi / 24) * math.sin(a), 2.28 + 1.75 * math.sin(t * math.pi / 24)) for t in range(0, 11)], .07, CORAL)
        torno(x, y, [(.75, 3.95), (.6, 4.12), (0, 4.2)], CORAL)
    # slings e interiores
    esp = M.esp
    for f in (lambda x: x, esp):
        s = [(f(x), y) for x, y in M.SLING]; c = (sum(p[0] for p in s) / 3, sum(p[1] for p in s) / 3)
        franja(s + [s[0]], .5, .5, 1.6, GOMA)
        extruir('sl', [(c[0] + (x - c[0]) * 1.02, c[1] + (y - c[1]) * 1.02) for x, y in s], 1.9, 2.3, TEAL, .1)
        extruir('sl2', [(c[0] + (x - c[0]) * .62, c[1] + (y - c[1]) * .62) for x, y in s], 2.25, 2.42, mat('emis', 'ff9a40', 0, .3, 'ff8a2a', .9) if SOLO_LUZ else mat('lamina', 'ff7a2a', 0, .25, 'ff5a14', .55, capa=1), .05)
        if not SOLO_LUZ:
            for t in (.2, .5, .8): bx, by = [s[0][k] + (s[2][k] - s[0][k]) * t + (c[k] - (s[0][k] + s[2][k]) / 2) * .42 for k in (0, 1)]; cilindro(bx, by, .36, 2.35, 2.5, LATON, 20, .03); bola3(bx, -by, 2.62, .27, BOMBILLO, k=18)
            foco(c[0], -c[1], 1.2, 70, 'ff8a30', .5)
        for p in s: cilindro(*p, .42, 0, 2.5, LATON, 20, .05); tornillo(*p, 2.6, .3)
        franja([(f(x), y) for x, y in M.GUIA_BAJA], .35, 0, 2.6, TEAL); franja([(f(x), y) for x, y in M.GUIA_BAJA], .14, 2.5, 2.75, LATON)
        torno(f(4.9), 66, [(.6, .2), (.6, 1.8), (.45, 2.1), (.45, 2.8), (0, 3.0)], GOMA, 24)
    # escotillas
    if not SOLO_LUZ: foco(12, -40.5, 6.5, 45, 'ff5a9a', .5); foco(39.6, -46, 5.2, 40, 'ffb060', .4)
    for x, y, r, *_ in M.ESCOTILLAS:
        cilindro(x, y, r - .1, .005, .02, NEGRO, 48, 0); aro(x, y, .03, r + .12, .24, LATON)
        for i in range(8): torno(x + (r + .12) * math.cos(i * math.pi / 4), y + (r + .12) * math.sin(i * math.pi / 4), [(.13, .2), (.1, .34), (0, .36)], ACERO, 10)
    # boyas
    for x1, y1, x2, y2 in M.BLANCOS:
        extruir('bl', [(x1 - .35, y1), (x1 + .5, y1), (x1 + .5, y2), (x1 - .35, y2)], .3, 2.6, BOYA, .18); extruir('bl2', [(x1 - .42, y1 + .9), (x1, y1 + .9), (x1, y2 - .9), (x1 - .42, y2 - .9)], .7, 2.2, CREMA, .1)
    # corales abatibles
    ct = n('coral')
    if ct is not None:
        x1, y1, x2, y2 = M.ABATIBLES[ct]; L = math.hypot(x2 - x1, y2 - y1); ux, uy = (x2 - x1) / L * .1, (y2 - y1) / L * .1
        franja([(x1 + ux, y1 + uy), (x2 - ux, y2 - uy)], .33, .1, 2.7, CORAL, w=.2); mx, my = (x1 + x2) / 2, (y1 + y2) / 2; franja([(mx - ux * 6, my - uy * 6), (mx + ux * 6, my + uy * 6)], .4, .8, 2.0, CREMA, w=.12)
    for x1, y1, x2, y2 in M.ABATIBLES: franja([(x1, y1), (x2, y2)], .3, .004, .012, NEGRO, w=0)
    # delantal inferior
    extruir('del', [(1.2, 92.6), (17, 94.4), (32, 94.4), (47.8, 92.6), (47.8, 97.2), (1.2, 97.2)], 2.6, 3.0, OSCURO, .12); franja([(1.2, 92.6), (17, 94.4), (32, 94.4), (47.8, 92.6)], .14, 2.9, 3.15, LATON)
    f = bpy.data.fonts.load(os.path.abspath(os.path.join(os.path.dirname(__file__), '..', 'assets', 'titulo.ttf'))); c = bpy.data.curves.new('t', 'FONT'); c.font = f; c.body = 'PINBALL'; c.size = 2.9; c.align_x = 'CENTER'; c.extrude = .1; c.bevel_depth = .03; c.space_character = 1.25; c.materials.append(LATON)
    o = bpy.data.objects.new('t', c); o.location = (24.5, -96.6, 3.05); COL.objects.link(o)
    # hélice de la órbita
    k = n('helice') or 0; a = k * math.pi / 8; ca, sa = math.cos(a), math.sin(a); y0 = 35.0
    tubo([(1, y0, 1.9), (5.2, y0, 1.9)], .09, ACERO)
    e = .09; Q = [(1.5, -1.25), (4.7, -1.25), (4.7, 1.25), (1.5, 1.25)]
    V = [(x, -y0 + v * sa - s * e * ca, 1.9 + v * ca + s * e * sa) for s in (-1, 1) for x, v in Q]
    malla('hel', V, [(0, 1, 2, 3), (7, 6, 5, 4), (0, 4, 5, 1), (1, 5, 6, 2), (2, 6, 7, 3), (3, 7, 4, 0)], GOMA)
    Q = [(2.4, -.7), (3.8, -.7), (3.8, .7), (2.4, .7)]; V = [(x, -y0 + v * sa - s * (e + .03) * ca, 1.9 + v * ca + s * (e + .03) * sa) for s in (-1, 1) for x, v in Q]
    malla('hel2', V, [(0, 1, 2, 3), (7, 6, 5, 4)], CREMA)
    # émbolo
    k = (n('embolo') or 0) * .8; y = M.LANZADOR[1] + M.R + .1 + k
    cilindro_y(51.1, y, y + .7, 1.0, GOMA); cilindro_y(51.1, y + .6, 99, .38, ACERO)
    hz = [(51.1 + .85 * math.cos(t * .5), y + .8 + (97.5 - y) * t / 110, 1.3 + .85 * math.sin(t * .5)) for t in range(111)]; tubo(hz, .11, LATON)
    # paletas
    k = n('paletas') or 0; P = M.PALETA; ang = P['reposo'] + (P['arriba'] - P['reposo']) * k / 7
    if not SOLO_LUZ: paleta(P['x'], P['y'], ang, 0); paleta(esp(P['x']), P['y'], 180 - ang, 1)
    if SOLO_LUZ: luces()
def vitrina():
    """Hueco bajo el tablero, con vidrio, donde navega el batiscafo."""
    from tablero import VENTANA as v
    x0, y0, x1, y1, r = v; cx, cy = (x0 + x1) / 2, (y0 + y1) / 2; HON = 5.2
    borde = [(a + r * math.cos(g), b + r * math.sin(g)) for a, b, g0 in ((x1 - r, y1 - r, 0), (x0 + r, y1 - r, 90), (x0 + r, y0 + r, 180), (x1 - r, y0 + r, 270)) for g in (math.radians(g0 + i * 9) for i in range(11))]
    franja(borde + [borde[0]], .17, -.3, .1, LATON, w=.05)
    ag = mat('agua', '06283e', 0, .6); k = len(borde); V = [(x, -y, h) for h in (0, -HON) for x, y in borde]; malla('pozo', V, [(i, (i + 1) % k, (i + 1) % k + k, i + k) for i in range(k)], ag)
    f = bpy.data.materials.new('agua2'); f.use_nodes = True; nt = f.node_tree; b = nt.nodes['Principled BSDF']; b.inputs['Base Color'].default_value = rgb('0b5f8a'); b.inputs['Roughness'].default_value = .8
    g = nt.nodes.new('ShaderNodeNewGeometry'); s = nt.nodes.new('ShaderNodeSeparateXYZ'); mr = nt.nodes.new('ShaderNodeMapRange'); cr = nt.nodes.new('ShaderNodeValToRGB'); nt.links.new(g.outputs['Position'], s.inputs[0]); nt.links.new(s.outputs['Y'], mr.inputs['Value'])
    mr.inputs['From Min'].default_value = -y1 - 1; mr.inputs['From Max'].default_value = -y0 + 3; nt.links.new(mr.outputs[0], cr.inputs[0]); e = cr.color_ramp.elements; e[0].color = rgb('02102c'); e[1].color = rgb('1fb4cf'); q = e.new(.5); q.color = rgb('07477c')
    nt.links.new(cr.outputs[0], b.inputs['Emission Color']); b.inputs['Emission Strength'].default_value = .55; malla('fondo', [(x0 - 1, -y1 - 1, -HON), (x1 + 1, -y1 - 1, -HON), (x1 + 1, -y0 + 3, -HON), (x0 - 1, -y0 + 3, -HON)], [(0, 1, 2, 3)], f)
    faros = submarino(cx + .2, -cy + .95, -2.3, 1.1)
    for p in faros: haz(*p, (p[0] + 6, p[1] - 2.0, -4.6), 700, 'fff0c0', 50)
    foco(cx - 3, -y0 - .8, -.4, 190, 'c8f4ff', .6); foco(cx + 3, -cy - 1.5, -.35, 120, 'ffe8c0', .5); foco(x0 + 1, -y1 + 1, -3.5, 22, '3060ff', .6)
    import random; R = random.Random(2)
    for i in range(16): a = x0 + 1 + i * (x1 - x0 - 2) / 15; bola3(a, -y1 + .1 + R.random() * .4, -4.4 + R.random(), .55 + R.random() * .6, ROCA, 1.2, .8, .8, 12)
    for i in range(13): t = i / 12; bola3(cx - 6.0 - .4 * math.sin(i * 1.9), -cy + .5 + t * 2.9, -2.6 + R.random(), .09 + .1 * R.random(), mat('burb', 'd8fbff', 0, .05, '9feaff', .5, capa=1), k=12)
def cilindro_y(x, y0, y1, r, m):
    k = 32; V = [(x + r * math.cos(i * 2 * math.pi / k), -y, 1.3 + r * math.sin(i * 2 * math.pi / k)) for y in (y0, y1) for i in range(k)]
    bisel(malla('cy', V, [tuple(range(k)), tuple(reversed(range(k, 2 * k)))] + [(i, i + k, (i + 1) % k + k, (i + 1) % k) for i in range(k)], m), .12)
def luces():
    from tablero import flecha
    for nm, x, y, r, c, f, g in M.LUCES:
        if f == 'b': continue
        m = mat('L' + nm, c, 0, .5, c, 1.25)
        if f == 'c': cilindro(x, y, r, .012, .03, m, 40, 0)
        else: extruir('fl', flecha(x, y, r, g), .012, .03, m, 0)
    from tablero import LETRAS                        # las letras quedan oscuras al encender
    f = bpy.data.fonts.load(os.path.abspath(os.path.join(os.path.dirname(__file__), '..', 'assets', 'titulo.ttf')))
    for x, y, t, tam in LETRAS:
        c = bpy.data.curves.new('l', 'FONT'); c.font = f; c.body = t; c.size = tam * 1.4; c.align_x = 'CENTER'; c.align_y = 'CENTER'; c.materials.append(mat('neg', '000000', 0, 1)); o = bpy.data.objects.new('l', c); o.location = (x, -y, .04); COL.objects.link(o)

# ------------------------------------------------------------------ escena, luz y cámara
if pase == 'riel': riel()
else: escena()
if pase not in ('riel', 'luces', 'fondo_z'):
    antes = set(COL.objects); riel()
    for o in set(COL.objects) - antes: o.visible_camera = False     # el riel va en su propia capa, pero deja sombra y reflejo
w = bpy.data.worlds.new('w'); E.world = w; w.use_nodes = True; bg = w.node_tree.nodes['Background']
if SOLO_LUZ: bg.inputs[1].default_value = 0
else:
    nt = w.node_tree; tc = nt.nodes.new('ShaderNodeTexCoord'); sp = nt.nodes.new('ShaderNodeSeparateXYZ'); cr = nt.nodes.new('ShaderNodeValToRGB')
    nt.links.new(tc.outputs['Generated'], sp.inputs[0]); nt.links.new(sp.outputs['Y'], cr.inputs[0]); nt.links.new(cr.outputs[0], bg.inputs[0])
    e = cr.color_ramp.elements; e[0].position = 0; e[0].color = (.02, .06, .1, 1); e[1].position = 1; e[1].color = (.35, .62, .75, 1); q = e.new(.55); q.color = (.05, .13, .2, 1); q = e.new(.75); q.color = (.9, .7, .45, 1); bg.inputs[1].default_value = .42
    lp = nt.nodes.new('ShaderNodeLightPath'); b2 = nt.nodes.new('ShaderNodeBackground'); b2.inputs[0].default_value = rgb('020c14'); mx = nt.nodes.new('ShaderNodeMixShader'); nt.links.new(lp.outputs['Is Camera Ray'], mx.inputs[0]); nt.links.new(bg.outputs[0], mx.inputs[1]); nt.links.new(b2.outputs[0], mx.inputs[2]); nt.links.new(mx.outputs[0], nt.nodes['World Output'].inputs[0])      # fuera de la mesa: el mismo fondo de la pantalla
    def area(x, y, h, tx, ty, sx, sy, p, c):
        l = bpy.data.lights.new('a', 'AREA'); l.shape = 'RECTANGLE'; l.size = sx; l.size_y = sy; l.energy = p; l.color = c; o = bpy.data.objects.new('a', l); o.location = (x, -y, h); COL.objects.link(o)
        from mathutils import Vector; o.rotation_euler = (Vector((tx, -ty, 0)) - o.location).to_track_quat('-Z', 'Y').to_euler()
    area(-22, -66, 86, 24, 50, 24, 24, 270000, (1, .93, .82)); area(100, 30, 70, 26, 55, 30, 30, 60000, (.5, .8, 1)); area(24, 122, 60, 25, 76, 44, 14, 30000, (.85, .95, 1))      # fuera del ángulo de espejo de la cámara
K = M.camara(); cd = bpy.data.cameras.new('c'); co = bpy.data.objects.new('c', cd); COL.objects.link(co); E.camera = co
co.location = K['pos']; co.rotation_euler = (math.pi / 2 - K['elev'], 0, 0)
cd.sensor_fit = 'HORIZONTAL'; cd.sensor_width = 36; cd.lens = K['foc'] / M.IMG_W * 36; cd.shift_y = (K['cy'] - M.IMG_H / 2) / M.IMG_W; cd.clip_end = 1000
R = E.render; R.engine = 'CYCLES'; R.resolution_x, R.resolution_y = M.IMG_W, M.IMG_H; R.resolution_percentage = int(100 * esc)
E.cycles.samples = muestras; E.cycles.use_denoising = True; E.cycles.denoiser = 'OPENIMAGEDENOISE'; E.cycles.max_bounces = 7; E.cycles.seed = 5; E.cycles.sample_clamp_indirect = 4
E.view_settings.view_transform = 'Standard'; E.view_settings.look = 'None'; E.view_settings.exposure = -.15 if not SOLO_LUZ else 0
R.image_settings.file_format = 'PNG'; R.film_transparent = pase == 'riel'; R.image_settings.color_mode = 'RGBA' if pase == 'riel' else 'RGB'
REG = {'coral': (4, 40, 21, 52), 'paletas': (11, 75, 38, 91.5), 'helice': (.2, 30.5, 6, 37.6), 'embolo': (48.8, 89.5, 53.6, 97), 'delantal': (.5, 92, 48, 97), 'prueba': (.5, 36, 48, 60)}
for p, (x0, y0, x1, y1) in REG.items():
    if n(p) is not None or pase == p:
        q = [M.proy(x, y, h) for x in (x0, x1) for y in (y0, y1) for h in (0, 3)]
        R.use_border = True; R.use_crop_to_border = True
        a, b2 = max(0, min(v[0] for v in q)), min(M.IMG_W, max(v[0] for v in q)); c, d = max(0, min(v[1] for v in q)), min(M.IMG_H, max(v[1] for v in q))
        a, b2, c, d = [int(round(v / 8) * 8) for v in (a, b2, c, d)]
        R.border_min_x, R.border_max_x, R.border_min_y, R.border_max_y = a / M.IMG_W, b2 / M.IMG_W, 1 - d / M.IMG_H, 1 - c / M.IMG_H
        open(os.path.join(sal, p + '.txt'), 'w').write('%d %d %d %d' % (a, c, b2, d))
if pase == 'fondo_z':
    # altura sobre el tablero (en cm, a lo largo del rayo): 0..6 -> gris 0..1
    m = bpy.data.materials.new('z'); m.use_nodes = True; nt = m.node_tree; nt.nodes.clear(); g = nt.nodes.new('ShaderNodeNewGeometry'); s = nt.nodes.new('ShaderNodeSeparateXYZ'); d = nt.nodes.new('ShaderNodeMath'); d.operation = 'DIVIDE'; d.inputs[1].default_value = 6
    em = nt.nodes.new('ShaderNodeEmission'); ou = nt.nodes.new('ShaderNodeOutputMaterial'); nt.links.new(g.outputs['Position'], s.inputs[0]); nt.links.new(s.outputs['Z'], d.inputs[0]); nt.links.new(d.outputs[0], em.inputs[0]); nt.links.new(em.outputs[0], ou.inputs[0])
    E.view_layers[0].material_override = m; E.view_settings.view_transform = 'Raw'; E.cycles.use_denoising = False; E.cycles.samples = 1; E.cycles.pixel_filter_type = 'BLACKMAN_HARRIS'; E.cycles.filter_width = .01
R.filepath = os.path.join(sal, pase + '.png'); bpy.ops.render.render(write_still=True)
