"""Herramientas comunes de Blender: materiales, geometría y submarino. La escena empieza vacía al importarlo."""
import bpy, math
from mathutils import Vector
bpy.ops.wm.read_factory_settings(use_empty=True)
E = bpy.context.scene; COL = E.collection

# ------------------------------------------------------------------ materiales
def rgb(h): 
    v = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return tuple(c / 12.92 if c <= .04045 else ((c + .055) / 1.055) ** 2.4 for c in v) + (1,)
def mat(nom, color, metal=0, rug=.4, emi=None, fuerza=0, trans=0, capa=0, alfa=1):
    m = bpy.data.materials.new(nom); m.use_nodes = True; b = m.node_tree.nodes['Principled BSDF']
    I = b.inputs; I['Base Color'].default_value = rgb(color); I['Metallic'].default_value = metal; I['Roughness'].default_value = rug
    I['Transmission Weight'].default_value = trans; I['Coat Weight'].default_value = capa; I['Alpha'].default_value = alfa
    if emi: I['Emission Color'].default_value = rgb(emi); I['Emission Strength'].default_value = fuerza
    return m
LATON = mat('laton', 'd9983f', 1, .27); ACERO = mat('acero', 'aeb9c2', 1, .22); OSCURO = mat('oscuro', '081c2e', .5, .34, capa=.7)
GOMA = mat('goma', 'ff4a1e', 0, .38); CREMA = mat('crema', 'f4ead2', 0, .25, capa=.8); CORAL = mat('coral', 'ff4f86', 0, .3, capa=.7)
BOYA = mat('boya', '37d67a', 0, .3, capa=.7); NEGRO = mat('negro', '010406', 0, .9); TEAL = mat('teal', '0f6f7d', .2, .3, capa=.8)
ROCA = mat('roca', '123a5c', 0, .7)
MEDUSA = mat('medusa', 'ff9fd0', 0, .16, 'ff5fb4', .32, trans=.55, capa=1.0); NUCLEO = mat('nucleo', 'fff0d8', 0, .4, 'ffd0f0', 2.4); VELO = mat('velo', 'ffc4e4', 0, .3, 'ff7ac8', .25, trans=.4)
NEON = mat('neon', 'bff8ff', 0, .4, '38e0ff', 5.5); BOMBILLO = mat('bombillo', 'fff1d0', 0, .3, 'ffc873', 9); PARED = mat('pared', '1c4a66', .75, .3, capa=.6)
ROJO = mat('rojo', 'c8321e', .1, .3, capa=.8)

# ------------------------------------------------------------------ geometría
def malla(nom, V, F, m, suave=False):
    me = bpy.data.meshes.new(nom); me.from_pydata(V, [], F); me.validate(); o = bpy.data.objects.new(nom, me); COL.objects.link(o); me.materials.append(m)
    if suave: 
        for p in me.polygons: p.use_smooth = True
    return o
def bisel(o, w=.12, s=3):
    b = o.modifiers.new('b', 'BEVEL'); b.width = w; b.segments = s; b.limit_method = 'ANGLE'; b.angle_limit = math.radians(40); return o
def extruir(nom, P, h0, h1, m, w=.12):
    P = [(x, -y) for x, y in P]
    if sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(P, P[1:] + P[:1])) < 0: P.reverse()
    k = len(P); V = [(x, y, h0) for x, y in P] + [(x, y, h1) for x, y in P]
    F = [tuple(reversed(range(k))), tuple(range(k, 2 * k))] + [(i, (i + 1) % k, (i + 1) % k + k, i + k) for i in range(k)]
    o = malla(nom, V, F, m); return bisel(o, w) if w else o
def capsula(a, b, r1, r2, k=14):
    dx, dy = b[0] - a[0], b[1] - a[1]; L = math.hypot(dx, dy); g = math.atan2(dy, dx); al = math.acos(max(-1, min(1, (r1 - r2) / L))) if L else 1.57
    P = [(b[0] + r2 * math.cos(g - al + 2 * al * i / k), b[1] + r2 * math.sin(g - al + 2 * al * i / k)) for i in range(k + 1)]
    return P + [(a[0] + r1 * math.cos(g + al + (2 * math.pi - 2 * al) * i / k), a[1] + r1 * math.sin(g + al + (2 * math.pi - 2 * al) * i / k)) for i in range(k + 1)]
def franja(P, r, h0, h1, m, nom='franja', w=.1):
    """Pared de grosor 2r a lo largo de una línea."""
    I, D = [], []
    for i, p in enumerate(P):
        a = P[max(0, i - 1)]; b = P[min(len(P) - 1, i + 1)]; t1 = (p[0] - a[0], p[1] - a[1]); t2 = (b[0] - p[0], b[1] - p[1])
        u = [(q[0] / math.hypot(*q), q[1] / math.hypot(*q)) for q in (t1, t2) if math.hypot(*q) > 1e-9]
        tx, ty = sum(q[0] for q in u), sum(q[1] for q in u); l = math.hypot(tx, ty); tx /= l; ty /= l; c = max(.4, tx * u[0][0] + ty * u[0][1])
        I.append((p[0] - ty * r / c, p[1] + tx * r / c)); D.append((p[0] + ty * r / c, p[1] - tx * r / c))
    cap = lambda p, q, s: [(p[0] + r * math.cos(math.atan2(p[1] - q[1], p[0] - q[0]) + s * a), p[1] + r * math.sin(math.atan2(p[1] - q[1], p[0] - q[0]) + s * a)) for a in (.9, .45, 0, -.45, -.9)]
    return extruir(nom, I + cap(P[-1], P[-2], 1) + D[::-1] + cap(P[0], P[1], 1), h0, h1, m, w)
def cilindro(x, y, r, h0, h1, m, k=48, w=.1):
    return extruir('cil', [(x + r * math.cos(i * 2 * math.pi / k), y + r * math.sin(i * 2 * math.pi / k)) for i in range(k)], h0, h1, m, w)
def torno(x, y, perfil, m, k=64):
    V, F = [], []; q = len(perfil)
    for i in range(k):
        a = i * 2 * math.pi / k; V += [(x + r * math.cos(a), -y + r * math.sin(a), h) for r, h in perfil]
    for i in range(k):
        for j in range(q - 1): F.append((i * q + j, ((i + 1) % k) * q + j, ((i + 1) % k) * q + j + 1, i * q + j + 1))
    return malla('torno', V, F, m, True)
def aro(x, y, h, R, r, m):
    return torno(x, y, [(R + r * math.cos(i * math.pi / 6), h + r * math.sin(i * math.pi / 6)) for i in range(13)], m)
def tubo(P, r, m):
    c = bpy.data.curves.new('tubo', 'CURVE'); c.dimensions = '3D'; c.bevel_depth = r; c.bevel_resolution = 4; s = c.splines.new('NURBS'); s.points.add(len(P) - 1)
    for p, q in zip(s.points, P): p.co = (q[0], -q[1], q[2], 1)
    s.use_endpoint_u = True; s.order_u = 4; s.resolution_u = 8; c.materials.append(m); o = bpy.data.objects.new('tubo', c); COL.objects.link(o); return o
def tornillo(x, y, h, r=.32): torno(x, y, [(r, h - .1), (r, h + .08), (r * .7, h + .2), (0, h + .22)], ACERO, 16)

def catmull(P, k=8):
    o = []; N = len(P)
    for i in range(N - 1):
        a, b, c, d = P[max(0, i - 1)], P[i], P[i + 1], P[min(N - 1, i + 2)]
        for j in range(k):
            t = j / k; o.append(tuple(.5 * (2 * b[q] + (c[q] - a[q]) * t + (2 * a[q] - 5 * b[q] + 4 * c[q] - d[q]) * t * t + (3 * b[q] - a[q] - 3 * c[q] + d[q]) * t ** 3) for q in range(3)))
    return o + [P[-1]]


def malla_xyz(nom, V, F, m, suave=True):
    return malla(nom, V, F, m, suave)
def bola3(x, y, z, r, m, sx=1, sy=1, sz=1, k=40):
    """Esfera en coordenadas de Blender (y hacia arriba de la mesa)."""
    V = [(x, y, z + r * sz)]; F = []
    for i in range(1, k // 2):
        a = math.pi * i / (k // 2)
        V += [(x + r * sx * math.sin(a) * math.cos(b), y + r * sy * math.sin(a) * math.sin(b), z + r * sz * math.cos(a)) for b in (2 * math.pi * j / k for j in range(k))]
    V.append((x, y, z - r * sz)); f = k // 2 - 1
    for j in range(k):
        q = (j + 1) % k; F.append((0, 1 + j, 1 + q)); F.append((len(V) - 1, 1 + (f - 1) * k + q, 1 + (f - 1) * k + j))
        for i in range(f - 1): F.append((1 + i * k + j, 1 + (i + 1) * k + j, 1 + (i + 1) * k + q, 1 + i * k + q))
    return malla('bola3', V, F, m, True)
def revol(P, eje, perfil, m, k=48):
    """Sólido de revolución alrededor de un eje cualquiera. perfil: (distancia sobre el eje, radio)."""
    P, e = Vector(P), Vector(eje).normalized(); u = e.orthogonal().normalized(); v = e.cross(u); V, F = [], []; q = len(perfil)
    for i in range(k):
        a = i * 2 * math.pi / k; d = u * math.cos(a) + v * math.sin(a); V += [tuple(P + e * s + d * r) for s, r in perfil]
    for i in range(k):
        for j in range(q - 1): F.append((i * q + j, i * q + j + 1, ((i + 1) % k) * q + j + 1, ((i + 1) % k) * q + j))
    return malla('revol', V, F, m, True)
def anillo(P, eje, R, r, m, k=48):
    return revol(P, eje, [(r * math.sin(i * math.pi / 6), R + r * math.cos(i * math.pi / 6)) for i in range(13)], m, k)
def cano(P, rad, m, k=14):
    """Tubo de radio variable por puntos 3D (tentáculos, ramas). rad: función 0..1."""
    P = [Vector(p) for p in P]; V, F = [], []; n = len(P); u = None
    for i, p in enumerate(P):
        t = (P[min(n - 1, i + 1)] - P[max(0, i - 1)]).normalized(); u = t.orthogonal() if u is None else (u - t * u.dot(t)); u.normalize(); w = t.cross(u); r = rad(i / (n - 1))
        V += [tuple(p + (u * math.cos(a) + w * math.sin(a)) * r) for a in (2 * math.pi * j / k for j in range(k))]
    for i in range(n - 1):
        for j in range(k): F.append((i * k + j, i * k + (j + 1) % k, (i + 1) * k + (j + 1) % k, (i + 1) * k + j))
    F.append(tuple(reversed(range(k)))); F.append(tuple(range((n - 1) * k, n * k))); return malla('cano', V, F, m, True)
def foco(x, y, z, p, c, r=.4):
    l = bpy.data.lights.new('f', 'POINT'); l.energy = p; l.color = rgb(c)[:3]; l.shadow_soft_size = r; o = bpy.data.objects.new('f', l); o.location = (x, y, z); COL.objects.link(o); return o
def haz(x, y, z, hacia, p, c, ang=38, r=.2):
    l = bpy.data.lights.new('h', 'SPOT'); l.energy = p; l.color = rgb(c)[:3]; l.spot_size = math.radians(ang); l.spot_blend = .6; l.shadow_soft_size = r; o = bpy.data.objects.new('h', l); o.location = (x, y, z)
    o.rotation_euler = (Vector(hacia) - o.location).to_track_quat('-Z', 'Y').to_euler(); COL.objects.link(o); return o

def submarino(x, y, z, k=1.0):
    """Batiscafo de perfil, mirando a la derecha: flotador, torreta, esfera de observación, faros y hélice. k: escala."""
    AM = mat('sub_amarillo', 'f7ab1e', .1, .24, capa=1); AM2 = mat('sub_naranja', 'e2541e', .1, .28, capa=1); VID = mat('sub_vidrio', '7fe9ff', 0, .06, 'fff0b8', 2.6, capa=1); BL = mat('sub_faro', 'ffffff', 0, .2, 'fff4d0', 14); AC = mat('sub_acero', 'c6ced4', 1, .26)
    p = lambda a, b, c: (x + a * k, y + b * k, z + c * k)
    per = [(-4.6, 0), (-4.5, .3), (-4.1, .78), (-3.3, 1.22), (-2.2, 1.45), (-.6, 1.52), (1.6, 1.5), (3.0, 1.32), (3.9, .95), (4.35, .5), (4.5, 0)]
    fino = []
    for (a, b), (c, d) in zip(per, per[1:]): fino += [(a + (c - a) * t / 4, b + (d - b) * t / 4) for t in range(4)]
    o = revol(p(0, 0, 0), (1, 0, 0), [(a * k, b * k) for a, b in fino + [per[-1]]], AM, 64)
    for a, r in ((-2.6, 1.4), (-.9, 1.53), (.9, 1.53), (2.4, 1.44)): anillo(p(a, 0, 0), (1, 0, 0), r * k, .085 * k, AC)
    anillo(p(-3.3, 0, 0), (1, 0, 0), 1.2 * k, .2 * k, AM2); anillo(p(3.4, 0, 0), (1, 0, 0), 1.16 * k, .16 * k, AM2)
    for i in range(3):                                    # ventanas del flotador
        q = p(-1.75 + i * 1.75, .25, 1.45); e = (0, .17, 1); anillo(q, e, .42 * k, .11 * k, AC, 32); revol(q, e, [(0, 0), (.02 * k, .4 * k), (-.1 * k, .42 * k)], VID, 32)
    # torreta y escotilla
    revol(p(.4, 1.2, 0), (0, 1, 0), [(0, .95 * k), (.75 * k, .85 * k), (.95 * k, .7 * k), (1.0 * k, 0)], AM2); anillo(p(.4, 2.1, 0), (0, 1, 0), .6 * k, .09 * k, AC); revol(p(.4, 2.15, 0), (0, 1, 0), [(0, .5 * k), (.18 * k, .42 * k), (.25 * k, 0)], AC)
    cano([p(-.6, 1.4, 0), p(-.6, 2.7, 0), p(-.35, 2.9, .1), p(-.05, 2.9, .2)], lambda t: .09 * k, AC)
    # aletas y hélice
    for s in (1, -1): malla('aleta', [p(-3.2, .7 * s, .12), p(-4.7, 1.75 * s, .12), p(-5.2, 1.7 * s, .12), p(-4.5, .15 * s, .12), p(-3.2, .7 * s, -.12), p(-4.7, 1.75 * s, -.12), p(-5.2, 1.7 * s, -.12), p(-4.5, .15 * s, -.12)], [(0, 1, 2, 3), (7, 6, 5, 4), (0, 4, 5, 1), (1, 5, 6, 2), (2, 6, 7, 3), (3, 7, 4, 0)], AM2)
    revol(p(-5.3, 0, 0), (1, 0, 0), [(0, 0), (.1 * k, .22 * k), (.8 * k, .28 * k)], AC, 24)
    anillo(p(-5.1, 0, 0), (1, 0, 0), .98 * k, .1 * k, AC)
    for i in range(5):
        a = i * 2 * math.pi / 5 + .4; c, s = math.cos(a), math.sin(a); malla('pala', [p(-5.05, .2 * c, .2 * s), p(-5.25, .9 * math.cos(a - .28), .9 * math.sin(a - .28)), p(-4.95, .9 * math.cos(a + .28), .9 * math.sin(a + .28))], [(0, 1, 2)], LATON)
    # esfera de observación
    bola3(*p(1.3, -2.15, .25), 1.12 * k, AC); anillo(p(1.3, -2.15, .25), (0, 1, 0), 1.13 * k, .07 * k, LATON); cano([p(1.3, -1.0, .1), p(1.3, -1.7, .2)], lambda t: .6 * k, AM2, 24)
    e = Vector((.55, -.05, .83)).normalized(); q = Vector(p(1.3, -2.15, .25)) + e * 1.02 * k; anillo(q, e, .56 * k, .15 * k, LATON, 40); revol(q, e, [(.16 * k, 0), (.1 * k, .3 * k), (0, .52 * k), (-.2 * k, .54 * k)], VID, 40)
    for a in range(8): w = e.orthogonal().normalized(); u = e.cross(w); t = a * math.pi / 4; bola3(*(q + (w * math.cos(t) + u * math.sin(t)) * .56 * k + e * .13 * k), .055 * k, AC, k=10)
    # patín, faros y brazo
    for a in (-1.6, .2): cano([p(a, -1.3, .5), p(a - .1, -2.7, .6)], lambda t: .08 * k, AC)
    cano([p(-2.6, -2.55, .6), p(-2.3, -2.8, .6), p(.3, -2.8, .6), p(.6, -2.6, .6)], lambda t: .11 * k, AC)
    for a, b in ((3.1, -1.35), (2.75, -2.75)):
        revol(p(a, b, .5), (1, -.18, .1), [(-.35 * k, 0), (-.3 * k, .2 * k), (.1 * k, .34 * k), (.14 * k, .34 * k)], AC, 28); revol(p(a, b, .5), (1, -.18, .1), [(.1 * k, .3 * k), (.13 * k, 0)], BL, 28)
    cano([p(2.2, -1.2, .4), p(3.0, -1.35, .5)], lambda t: .09 * k, AC); cano([p(2.1, -2.6, .5), p(2.6, -2.72, .5)], lambda t: .09 * k, AC)
    return [p(3.3, -1.4, .5), p(2.95, -2.8, .5)]

def tentaculo(P, r0, m, mv, lado=1, k=20):
    """P: puntos de control (x, y, z) en Blender; ventosas a un costado."""
    C = catmull(P, 14); n = len(C); rad = lambda t: r0 * ((1 - t) ** .8 * .94 + .06); cano(C, rad, m, k)
    s = 0; i = 2
    while i < n - 6:
        t = i / (n - 1); r = rad(t); a, b = Vector(C[i - 1]), Vector(C[i + 1]); d = (b - a).normalized(); w = Vector((0, 0, 1)).cross(d).normalized() * lado
        for g in (.35, -.3):
            e = (w * math.cos(g) + Vector((0, 0, 1)) * math.sin(g + .75)).normalized(); q = Vector(C[i]) + e * r * .93; anillo(q, e, r * .27, r * .11, mv, 16)
        falta = r * .72
        while i < n - 6 and falta > 0: falta -= (Vector(C[i + 1]) - Vector(C[i])).length; i += 1

def rama(rn, x, y, z, g, L, r, m, n, sube=.25):
    """Coral ramificado. (x, y) en coordenadas de mesa; sube: cuánto gana de altura cada tramo."""
    x2, y2 = x + L * math.sin(g), y - L * math.cos(g); z2 = z + L * sube; cano([(x, -y, z), ((x + x2) / 2 + .1 * L * math.cos(g), -(y + y2) / 2, (z + z2) / 2), (x2, -y2, z2)], lambda t: r * (1 - .3 * t), m, 10)
    if n: [rama(rn, x2, y2, z2, g + d + rn.normal(0, .12), L * rn.uniform(.68, .85), r * .7, m, n - 1, sube) for d in ((-.5, .42) if rn.random() < .6 else (-.65, 0, .6))]
    else: bola3(x2, -y2, z2, r * 1.05, m, k=12)
