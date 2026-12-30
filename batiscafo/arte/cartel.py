"""Cartel del marcador y del título: el batiscafo entre tentáculos. Uso: cartel.py <salida.png> [ancho] [muestras]"""
import bpy, math, sys, numpy as np
from taller import *
sal = sys.argv[1]; W = int(sys.argv[2]) if len(sys.argv) > 2 else 1536; mu = int(sys.argv[3]) if len(sys.argv) > 3 else 64; H = W * 3 // 4
# vista de frente: x a la derecha, y arriba, z hacia la cámara
ag = bpy.data.materials.new('agua'); ag.use_nodes = True; nt = ag.node_tree; nt.nodes.clear(); g = nt.nodes.new('ShaderNodeNewGeometry'); s = nt.nodes.new('ShaderNodeSeparateXYZ'); mr = nt.nodes.new('ShaderNodeMapRange'); cr = nt.nodes.new('ShaderNodeValToRGB'); em = nt.nodes.new('ShaderNodeEmission'); ou = nt.nodes.new('ShaderNodeOutputMaterial')
nt.links.new(g.outputs['Position'], s.inputs[0]); nt.links.new(s.outputs['Y'], mr.inputs['Value']); mr.inputs['From Min'].default_value = -17; mr.inputs['From Max'].default_value = 17; nt.links.new(mr.outputs[0], cr.inputs[0]); nt.links.new(cr.outputs[0], em.inputs[0]); nt.links.new(em.outputs[0], ou.inputs[0])
e = cr.color_ramp.elements; e[0].color = rgb('02061c'); e[1].color = rgb('35c4cf'); q = e.new(.45); q.color = rgb('052d5c'); q = e.new(.72); q.color = rgb('0a6f9c'); malla('fondo', [(-60, -40, -22), (60, -40, -22), (60, 40, -22), (-60, 40, -22)], [(0, 1, 2, 3)], ag)
r = np.random.default_rng(6)
for z, y0, c, am in ((-18, -4.5, '0a4470', 5), (-13, -7.5, '07305a', 4.4), (-7, -10, '051d40', 3.2)):           # sierras del fondo
    X = np.linspace(-34, 34, 160); f = r.random(6) * 6; Y = y0 + sum(am / (k + 1) * np.sin(X * .11 * (k + 1) ** 1.25 + f[k]) for k in range(6)) * .6 + .05 * np.abs(X) ** 1.45
    P = [(x, -y) for x, y in zip(X, Y)] + [(34, 40), (-34, 40)]; extruir('sierra', P, z, z + 1.5, mat('s' + c, c, 0, .8, c, .35), .25)
PULPO, VENT = mat('pulpo', '7a1f7c', 0, .3, capa=.7), mat('ventosa', 'ff8fb8', 0, .4)
for P, rr, l in (([(-15, -17, -2), (-15.8, -9, 0), (-13.6, -2, 1), (-15.2, 4.6, 0), (-19, 6.2, -1), (-20, 2.6, -1), (-17.6, 1.6, 0)], 2.5, -1), ([(-9, -17, -3), (-10.6, -11, -1), (-8.6, -6.6, 0), (-11.2, -3.6, 1), (-13, -6, 1.4), (-11.4, -7.4, 1.6)], 1.5, 1),
                 ([(15, -17, -2), (16.6, -9, 0), (14.6, -2.5, 1), (16.8, 3.2, 0), (20, 4, -1), (20.4, .4, -1), (18, -.2, 0)], 2.4, 1), ([(8, -17, -3), (10.4, -11.4, -1), (8.8, -7.4, 0), (11, -4.6, 1), (13, -6.6, 1.4), (11.6, -8.2, 1.6)], 1.4, -1)): tentaculo(P, rr, PULPO, VENT, l)
F = submarino(9.2, 5.6, -5, .92)
for p in F: haz(*p, (p[0] + 6, p[1] - 3.4, p[2] + 1), 900, 'fff0c0', 40)
PEZ = mat('pez', 'ffd27a', .2, .3, 'ffb04a', .25)
for i in range(16):
    x, y, t = -9 + r.normal(0, 2.6), 5.4 + r.normal(0, 1.4), r.uniform(.34, .6); P = [(-.7, .1), (0, .36), (.55, .26), (.95, 0), (.55, -.26), (0, -.36), (-.7, -.1), (-1.45, -.42), (-1.25, 0), (-1.45, .42)]; extruir('pez', [(x + t * a, -(y + t * b)) for a, b in P], -6, -5.8, PEZ, .04)
for i in range(46): bola3(r.uniform(-19, 19), r.uniform(-12, 13), r.uniform(-8, 3), .06 + .2 * r.random() ** 3, mat('b', 'd8fbff', 0, .05, '8feaff', .5, capa=1), k=12)
w = bpy.data.worlds.new('w'); E.world = w; w.use_nodes = True; w.node_tree.nodes['Background'].inputs[0].default_value = (.1, .35, .6, 1); w.node_tree.nodes['Background'].inputs[1].default_value = .5
s = bpy.data.lights.new('s', 'SUN'); s.energy = 2.6; s.angle = .2; s.color = (.75, .95, 1); so = bpy.data.objects.new('s', s); so.rotation_euler = (math.radians(-62), math.radians(-14), 0); COL.objects.link(so)
foco(0, -13, 5, 2600, 'b040ff', 3); foco(0, 2, 12, 900, '40c8ff', 4)
cd = bpy.data.cameras.new('c'); co = bpy.data.objects.new('c', cd); COL.objects.link(co); E.camera = co; co.location = (0, 0, 40); cd.lens = 36; cd.clip_end = 300
R = E.render; R.engine = 'CYCLES'; R.resolution_x, R.resolution_y = W, H; E.cycles.samples = mu; E.cycles.use_denoising = True; E.cycles.max_bounces = 4; E.view_settings.view_transform = 'Standard'; R.image_settings.file_format = 'PNG'; R.image_settings.color_mode = 'RGB'; R.filepath = sal; bpy.ops.render.render(write_still=True)
# rayos de sol desde la superficie y haces de los faros
from PIL import Image, ImageFilter
im = np.asarray(Image.open(sal).convert('RGB')).astype(np.float32) / 255; y, x = np.mgrid[0:H, 0:W].astype(np.float32); y /= H; x /= W
a = np.arctan2(x - .42, y + .55); v = sum(np.sin(a * k + f) for k, f in ((31, 0), (53, 2), (87, 4), (23, 1))) / 4; ray = np.clip(v, 0, 1) ** 1.3 * np.clip(1 - y / .85, 0, 1) ** 1.4; ray = np.asarray(Image.fromarray((ray * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(W / 300))) / 255
im += ray[..., None] * np.array([.30, .62, .62]) * .8
Image.fromarray((np.clip(im, 0, 1) * 255).astype(np.uint8)).save(sal)
