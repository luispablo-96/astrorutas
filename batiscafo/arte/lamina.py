"""Arte impreso del tablero: cañón submarino en capas de relieve, con vida marina. Uso: lamina.py <salida.png> [px por cm] [muestras]"""
import bpy, math, sys, numpy as np
import mesa as M
from taller import *
sal = sys.argv[1]; K = float(sys.argv[2]) if len(sys.argv) > 2 else 40; mu = int(sys.argv[3]) if len(sys.argv) > 3 else 64
A, B = M.ANCHO, M.ALTO

# ---- relieve por capas: alto en los bordes y arriba, abismo en el centro y abajo
def suave(sem, celdas, X, Y):
    r = np.random.default_rng(sem); o = np.zeros_like(X)
    for c, p in celdas:
        g = r.random((int(c * B / A) + 4, c + 4)); u, v = X / A * c + 1, Y / A * c + 1; i, j = np.clip(u.astype(int), 0, g.shape[1] - 2), np.clip(v.astype(int), 0, g.shape[0] - 2); f, h = u - i, v - j; f = f * f * (3 - 2 * f); h = h * h * (3 - 2 * h)
        o += p * ((g[j, i] * (1 - f) + g[j, i + 1] * f) * (1 - h) + (g[j + 1, i] * (1 - f) + g[j + 1, i + 1] * f) * h)
    return o / sum(p for _, p in celdas)
PASO = .075; nx, ny = int((A + 4) / PASO), int((B + 4) / PASO); X, Y = np.meshgrid(np.linspace(-2, A + 2, nx), np.linspace(-2, B + 2, ny))
w1, w2 = suave(11, [(5, 1), (9, .5)], X + 3, Y + 3) - .5, suave(12, [(5, 1), (9, .5)], X + 3, Y + 3) - .5
xx, yy = X + w1 * 11, Y + w2 * 11
rui = suave(5, [(4, 1), (8, .45), (15, .16)], xx + 6, yy + 6)
eje = 25 + 5 * np.sin(yy / 15); borde = np.abs(xx - eje) / 25
h = .30 + .46 * borde ** 1.6 + .42 * np.clip(1 - yy / 40, 0, 1) + (rui - .5) * .95 - .16 * np.clip((yy - 60) / 35, 0, 1)
N = 9; q = np.clip(h, .02, .999) * N; niv = np.floor(q); fr = q - niv; e = np.clip(fr / .05, 0, 1); alto = (niv - 1 + e * e * (3 - 2 * e)) * 1.15 - N * 1.15
V = np.stack([X, -Y, alto], -1).reshape(-1, 3); idx = np.arange(nx * ny).reshape(ny, nx); F = np.stack([idx[1:, :-1], idx[1:, 1:], idx[:-1, 1:], idx[:-1, :-1]], -1).reshape(-1, 4)
me = bpy.data.meshes.new('t'); me.vertices.add(len(V)); me.vertices.foreach_set('co', V.astype(np.float32).ravel()); me.loops.add(F.size); me.loops.foreach_set('vertex_index', F.astype(np.int32).ravel()); me.polygons.add(len(F)); me.polygons.foreach_set('loop_start', np.arange(0, F.size, 4, dtype=np.int32)); me.update(calc_edges=True); o = bpy.data.objects.new('t', me); COL.objects.link(o)
CAPAS = ['04061c', '060d30', '081a47', '09295c', '0a3c70', '0b5380', '0d6d8c', '138894', '25a29c']
pal = np.array([rgb(c) for c in CAPAS]); col = pal[np.clip(niv, 0, N - 1).astype(int)].reshape(-1, 4)
at = me.color_attributes.new('c', 'FLOAT_COLOR', 'POINT'); at.data.foreach_set('color', col.astype(np.float32).ravel())
m = mat('capas', 'ffffff', 0, .55); nt = m.node_tree; a = nt.nodes.new('ShaderNodeAttribute'); a.attribute_name = 'c'; nt.links.new(a.outputs['Color'], nt.nodes['Principled BSDF'].inputs['Base Color']); me.materials.append(m)
def suelo(x, y): return float(alto[min(ny - 1, max(0, int((y + 2) / PASO))), min(nx - 1, max(0, int((x + 2) / PASO)))])

# ---- tentáculos del abismo
PULPO = mat('pulpo', '5c1a63', 0, .34, capa=.6); VENT = mat('ventosa', 'd8709e', 0, .4)
def T(P, r, lado=1): tentaculo([(x, -y, z) for x, y, z in P], r, PULPO, VENT, lado)
T([(23, 101, -8), (21.5, 94, -5), (17.2, 88.5, -3.5), (15.8, 81.5, -3), (19.6, 77.2, -2.6), (23.4, 79.2, -2.3), (22.4, 82.6, -2), (19.8, 81.6, -1.8), (20.6, 79.9, -1.6)], 2.3, -1)
T([(27, 101, -8), (28.5, 94, -5), (32.8, 89, -3.5), (35, 83, -3), (32.6, 76.6, -2.6), (28.2, 76.4, -2.3), (27.6, 80, -2), (30.4, 80.8, -1.8), (30.6, 78.9, -1.6)], 2.2, 1)
T([(17, 101, -7), (12, 95, -5), (6.6, 92, -4), (3.4, 86, -3.4), (5.2, 80.6, -3), (8.6, 81.4, -2.6), (8, 84.4, -2.4), (6.2, 83.6, -2.2)], 1.8, -1)
T([(33, 101, -7), (38, 95, -5), (43, 91.6, -4), (45.6, 86, -3.4), (43.4, 80.6, -3), (40, 81.6, -2.6), (40.8, 84.6, -2.4), (42.6, 83.6, -2.2)], 1.8, 1)

# ---- corales y algas sobre las repisas
rn = np.random.default_rng(4)
C1, C2, C3, ALGA = mat('c1', 'ff5f7e', 0, .5), mat('c2', 'ff8f3f', 0, .5), mat('c3', 'b45cd6', 0, .5), mat('alga', '1f9a72', 0, .5)
for x, y, g, L, m in ((12.2, 26.5, .25, 1.9, C1), (15.2, 28.0, .5, 1.3, C2), (43.6, 24.5, -.35, 1.9, C3), (41.2, 17.5, -.5, 1.6, C1), (13.4, 17.2, .3, 1.5, C2), (45.6, 46.5, -.3, 1.4, C2), (38.8, 70.5, -.6, 1.2, C1), (12.2, 62.6, .5, 1.3, C3), (20.8, 40.2, .2, 1.1, C1)):
    rama(rn, x, y, suelo(x, y), g, L, .3 * L / 1.6, m, 4)
for x, y, L in ((3.2, 48, 6), (4.6, 49, 4.4), (45.0, 70, 5), (43.4, 71, 6.4), (6.5, 60.5, 5), (31.8, 43.5, 3.6), (33.0, 44.2, 4.6)):
    f = rn.random() * 6; z = suelo(x, y); P = [(x + .55 * math.sin(f + t * .9) * min(1, t / 2), -(y - L * t / 8), z + .5 + .12 * t) for t in range(9)]; cano(catmull(P, 5), lambda t: .16 * (1 - t) + .05, ALGA, 8)
    for t in range(1, 8): px, py, pz = P[t]; s = 1 if t % 2 else -1; bola3(px + s * .42, py + .15, pz, .42, ALGA, 1, .42, .25, 14)

# ---- cardumen y mantarraya
PEZ = mat('pez', 'ffd27a', .3, .3); PEZ2 = mat('pez2', '9ff2ee', .3, .3)
def pez(x, y, z, g, s, m):
    c, n = math.cos(g), math.sin(g); P = [(-1, 0), (-.7, .1), (0, .36), (.55, .26), (.95, 0), (.55, -.26), (0, -.36), (-.7, -.1), (-1.45, -.42), (-1.25, 0), (-1.45, .42)]; P = P[1:8] + P[8:]
    extruir('pez', [(x + s * (a * c - b * n), y - s * (a * n + b * c)) for a, b in P], z, z + .28 * s, m, .06 * s)
for i in range(15): x, y = 17.5 + rn.normal(0, 2.3) + i * .12, 35.2 + rn.normal(0, 1.3); pez(x, y, -1.8, .35 + rn.normal(0, .12), rn.uniform(.5, .8), PEZ)
for i in range(11): x, y = 33.0 + rn.normal(0, 1.9), 70.4 + rn.normal(0, 1.2); pez(x, y, -2.2, 2.75 + rn.normal(0, .14), rn.uniform(.4, .65), PEZ2)
MANTA = mat('manta', '2a5f94', 0, .4, capa=.4)
def manta(x, y, z, g, s):
    V, F = [], []; n = 24; c, q = math.cos(g), math.sin(g)
    for i in range(n + 1):
        u = -1 + 2 * i / n; a = abs(u); fr, tr = .95 * (1 - a) ** .7 - .55 * a ** 2 * 0 - .25 * a, -.75 * (1 - a) ** 1.25 - .3 * a; gr = .32 * (1 - a) ** 1.6 + .02
        for j in range(9): v = j / 8; px, py = u * 2.1, tr + (fr - tr) * v; V.append((x + s * (px * c - py * q), -(y - s * (px * q + py * c)), z + s * (gr * math.sin(math.pi * v) + .55 * a ** 2)))
    for i in range(n):
        for j in range(8): F.append((i * 9 + j, (i + 1) * 9 + j, (i + 1) * 9 + j + 1, i * 9 + j + 1))
    malla('manta', V, F, MANTA, True); cano([(x + s * (0 * c - t * q), -(y - s * (0 * q + t * c)), z + .1) for t in (-.7, -1.6, -2.6, -3.4)], lambda t: .09 * s * (1 - t * .8), MANTA, 8)
manta(28.4, 38.8, -1.4, -.55, 2.0)

# ---- luz y cámara cenital
w = bpy.data.worlds.new('w'); E.world = w; w.use_nodes = True; w.node_tree.nodes['Background'].inputs[0].default_value = (.2, .42, .8, 1); w.node_tree.nodes['Background'].inputs[1].default_value = .42
s = bpy.data.lights.new('s', 'SUN'); s.energy = 3.3; s.angle = .12; s.color = (.9, .97, 1); so = bpy.data.objects.new('s', s); so.rotation_euler = (math.radians(-38), math.radians(-34), 0); COL.objects.link(so)
foco(24.5, -80, 1.5, 900, '4fd6ff', 3); foco(24.5, -94, 1, 700, 'c060ff', 3); foco(6, -88, 1, 300, 'a050ff', 2); foco(43, -88, 1, 300, 'a050ff', 2)
cd = bpy.data.cameras.new('c'); co = bpy.data.objects.new('c', cd); COL.objects.link(co); E.camera = co; cd.type = 'ORTHO'; cd.ortho_scale = B; co.location = (A / 2, -B / 2, 60)
R = E.render; R.engine = 'CYCLES'; R.resolution_x, R.resolution_y = int(A * K), int(B * K); E.cycles.samples = mu; E.cycles.use_denoising = True; E.cycles.max_bounces = 4
E.view_settings.view_transform = 'Standard'; R.image_settings.file_format = 'PNG'; R.image_settings.color_mode = 'RGB'; R.filepath = sal; bpy.ops.render.render(write_still=True)
