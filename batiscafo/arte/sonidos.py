"""Sintetiza todos los efectos y la música de Batiscafo (composición propia). Uso: sonidos.py <temporal>"""
import numpy as np, os, subprocess, sys, wave
F = 44100; T = sys.argv[1]; A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets', 'son'); os.makedirs(A, exist_ok=True); os.makedirs(T, exist_ok=True)
az = np.random.default_rng(11)
t_ = lambda d: np.arange(int(d * F)) / F
def filtro(x, fc, tipo='b'):
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1 / F); g = 1 / np.sqrt(1 + (f / fc) ** 4); return np.fft.irfft(X * (g if tipo == 'b' else 1 - g), len(x))
def banda(x, a, b): return filtro(filtro(x, b), a, 'a')
ruido = lambda d: az.standard_normal(int(d * F))
env = lambda t, k, at=.001: np.minimum(t / at, 1) * np.exp(-t * k)
def barrido(t, f0, f1, k): f = f1 + (f0 - f1) * np.exp(-t * k); return np.sin(2 * np.pi * np.cumsum(f) / F)
def fm(t, f, r, i, k): return np.sin(2 * np.pi * f * t + i * np.exp(-t * k) * np.sin(2 * np.pi * f * r * t))
def golpe(d, modos, k, r=.3, fr=(300, 4000)):
    """Impacto mecánico: modos resonantes + chasquido."""
    t = t_(d); y = sum(a * np.sin(2 * np.pi * f * t + i) * np.exp(-t * k * (1 + i * .5)) for i, (f, a) in enumerate(modos)); return y + r * banda(ruido(d), *fr) * env(t, k * 3) * 2
def sala(x, d=.5, m=.25):
    n = int(d * F); ir = az.standard_normal(n) * np.exp(-np.arange(n) / F * 6 / d); ir = filtro(ir, 5000); ir /= np.sqrt((ir ** 2).sum())
    L = len(x) + n; y = np.fft.irfft(np.fft.rfft(x, 2 * L) * np.fft.rfft(ir, 2 * L))[:L]; o = np.zeros(L); o[:len(x)] = x; return o + m * y
def notas(ns, paso, voz, cola=.4):
    y = np.zeros(int((len(ns) * paso + cola + .1) * F))
    for i, n in enumerate(ns):
        for m in (n if isinstance(n, tuple) else (n,)):
            if m: v = voz(440 * 2 ** ((m - 69) / 12), paso + cola); j = int(i * paso * F); y[j:j + len(v)] += v[:len(y) - j]
    return y
campana = lambda f, d: fm(t_(d), f, 3.01, 2.2, 7) * env(t_(d), 7, .002)
pulso = lambda f, d: filtro(np.sign(np.sin(2 * np.pi * f * t_(d)) + .35), 4200) * env(t_(d), 6, .003) * .55
bronce = lambda f, d: filtro(sum(np.sin(2 * np.pi * f * k * t_(d) * (1 + .0015 * (k % 2))) / k for k in range(1, 9)), 3400) * env(t_(d), 3.2, .012) * .6
E = {}
t = t_(.3); burb = lambda f0, f1, d: barrido(t_(d), f0, f1, -9 / d * .35) * env(t_(d), 9 / d * .8, .004)
for i, f in enumerate((210, 236, 280, 315)):              # medusas: bobina + campana gomosa
    u = t_(.34); E['medusa%d' % i] = golpe(.34, [(f, 1), (f * 2.3, .5)], 26, .35, (600, 6000)) + .8 * barrido(u, f * 5.2, f * 2.2, 22) * env(u, 13) + .3 * fm(u, f * 4, 1.41, 3, 18) * env(u, 11)
u = t_(.2); E['sling'] = golpe(.2, [(165, 1), (410, .5), (980, .25)], 38, .7, (800, 7000)) + .4 * barrido(u, 900, 260, 40) * env(u, 24)
E['paleta'] = golpe(.14, [(118, 1), (240, .7), (690, .22)], 48, .5, (500, 5200)); E['paleta_baja'] = golpe(.1, [(95, .7), (310, .4)], 60, .3, (400, 3000))
E['toque'] = golpe(.09, [(420, .6), (1150, .3)], 75, .2, (900, 5000)); E['goma'] = golpe(.12, [(185, .8), (330, .4)], 48, .12, (200, 1500))
E['pared'] = golpe(.12, [(1450, .35), (2730, .25), (560, .4)], 60, .2, (1500, 8000)); E['bolas'] = golpe(.12, [(3300, .6), (5400, .45), (7900, .2)], 55, .1, (3000, 9000))
u = t_(.5); E['coral'] = golpe(.3, [(640, .7), (1330, .5), (2100, .3)], 32, .7, (900, 7000)); E['banco_sube'] = np.concatenate([golpe(.09, [(260 + 60 * k, .8), (900, .3)], 60, .5) for k in range(3)])
E['boya'] = sala(fm(u, 880, 2.76, 2.6, 9) * env(u, 9) + golpe(.5, [(300, .5)], 40, .3), .3, .2)
E['letra'] = notas([81, 88], .05, campana, .3); E['carril'] = notas([76], .05, campana, .22); E['orbita'] = notas([69, 73, 76, 81], .05, pulso, .2)
E['molinete'] = golpe(.07, [(1750, .5), (820, .5)], 90, .5, (1500, 7000)); E['multi'] = notas([72, 76, 79, 84, 88], .06, pulso, .3)
E['paso'] = notas([(74, 78), (81, 86)], .1, bronce, .35); E['logro'] = sala(notas([(69, 73, 76), 0, (69, 73, 76), (74, 78, 81), 0, (76, 81, 85)], .11, bronce, .7), .7, .25)
E['ascenso'] = sala(notas([(62, 66, 69), (62, 66, 69), (67, 71, 74), 0, (69, 73, 76), (71, 74, 78), (74, 78, 81), (74, 81, 86)], .15, bronce, 1.2), .9, .3)
E['inmersion'] = sala(np.concatenate([fm(t_(.42), 311, 1.5, 3, 2) * env(t_(.42), 3, .02) * .8] * 2) + .4 * notas([50, 50, 57, 62], .2, bronce, .04)[:int(.42 * F) * 2], .8, .35)
E['sonar'] = sala(np.sin(2 * np.pi * 1180 * t_(.5)) * env(t_(.5), 9, .004), 1.0, .6); E['pierde'] = notas([64, 60, 57, 52], .16, bronce, .5)
E['atrapa'] = sala(barrido(t_(.6), 900, 90, 6) * env(t_(.6), 5, .01) + .3 * banda(ruido(.6), 200, 1200) * env(t_(.6), 6), .4, .2)
E['expulsa'] = golpe(.4, [(130, 1), (270, .5)], 26, .8, (400, 5000)) + .6 * barrido(t_(.4), 160, 720, 9) * env(t_(.4), 9)
E['riel'] = banda(ruido(.9), 700, 3200) * np.sin(np.pi * np.clip(t_(.9) / .9, 0, 1)) ** .7 * (.6 + .4 * np.sin(2 * np.pi * 41 * t_(.9))) * .8 + .15 * np.sin(2 * np.pi * 1320 * t_(.9)) * np.exp(-t_(.9) * 4)
E['cae'] = golpe(.2, [(240, .8), (1600, .3), (2900, .2)], 34, .35); E['tesoro'] = sala(notas([86, 88, 91, 93, 96, 98, 100, (91, 96, 100)], .065, campana, .9), .8, .35)
E['multibola'] = sala(notas([(57, 64), (57, 64), (60, 67), (62, 69), (57, 64), (64, 71), (69, 76)], .12, bronce, .9) , .7, .3)
q = ruido(.8); E['chorro'] = banda(q, 500, 5500) * env(t_(.8), 4.5, .02) * .9 + .5 * barrido(t_(.8), 180, 900, 4) * env(t_(.8), 6)
E['lanza'] = golpe(.5, [(88, 1), (176, .5)], 17, .3) + .5 * banda(ruido(.5), 900, 6000) * env(t_(.5), 9, .03) + .3 * np.sin(2 * np.pi * (260 + 30 * np.sin(2 * np.pi * 26 * t_(.5))) * t_(.5)) * env(t_(.5), 9)
E['drena'] = sala(barrido(t_(1.1), 420, 52, 2.6) * env(t_(1.1), 2.4, .01) + .35 * filtro(ruido(1.1), 500) * env(t_(1.1), 3, .05), .8, .3)
E['salvada'] = notas([67, 72, 76, 79], .08, bronce, .4); E['falta'] = filtro(np.sign(np.sin(2 * np.pi * 74 * t_(1.1))) + np.sign(np.sin(2 * np.pi * 78.5 * t_(1.1))), 1500) * env(t_(1.1), 1.6, .01) * .5
E['aviso'] = np.concatenate([pulso(196, .13), pulso(196, .2)]); E['empuje'] = golpe(.3, [(58, 1), (92, .6), (210, .2)], 17, .2, (80, 900)); E['boton'] = notas([79, 84], .035, campana, .12)

def guarda(n, y, pico, q):
    y = np.asarray(y, float); y = np.atleast_2d(y); y = y / np.abs(y).max() * pico; r = os.path.join(T, n + '.wav')
    if n not in ('musica', 'tension'): k = min(400, y.shape[1] // 4); y[:, -k:] *= np.linspace(1, 0, k)
    with wave.open(r, 'wb') as w: w.setnchannels(y.shape[0]); w.setsampwidth(2); w.setframerate(F); w.writeframes((y.T * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', r, '-c:a', 'libvorbis', '-q:a', str(q), os.path.join(A, n + '.ogg')], check=True)
P = {'toque': .5, 'goma': .55, 'pared': .5, 'molinete': .5, 'carril': .55, 'paleta': .8, 'paleta_baja': .5, 'riel': .55}
for n, y in E.items(): guarda(n, y, P.get(n, .85), 4)

# ---------------------------------------------------------------- música: rock sintético, tema propio
def musica(nom, bpm, acordes, melodia, dens, saw_arp):
    p = 60 / bpm / 4; tot = int(len(acordes) * 16 * p * F); L, R_ = np.zeros(tot), np.zeros(tot)
    def pon(y, paso, vol, pan=0):
        i = int(paso * p * F) % tot; k = np.arange(len(y)); idx = (i + k) % tot                      # la cola da la vuelta: bucle sin corte
        np.add.at(L, idx, y * vol * (1 - max(0, pan))); np.add.at(R_, idx, y * vol * (1 + min(0, pan)))
    hz = lambda m: 440 * 2 ** ((m - 69) / 12)
    sierra = lambda f, d: 2 * ((f * t_(d)) % 1) - 1
    bombo = barrido(t_(.28), 170, 46, 30) * env(t_(.28), 11); caja = banda(ruido(.24), 900, 7500) * env(t_(.24), 17) * .5 + np.sin(2 * np.pi * 186 * t_(.24)) * env(t_(.24), 24) * .7
    plato = filtro(ruido(.07), 7500, 'a') * env(t_(.07), 60) * .5; abierto = filtro(ruido(.25), 7000, 'a') * env(t_(.25), 13) * .4; choque = filtro(ruido(1.6), 4500, 'a') * env(t_(1.6), 2.6) * .5
    bajo = {}; arp = {}
    for c, (raiz, tr) in enumerate(acordes):
        b = c * 16
        if c % 8 == 0: pon(choque, b, .3)
        for s in range(16):
            if s in ((0, 6, 8, 14) if dens else (0, 8, 10)): pon(bombo, b + s, .8)
            if s in (4, 12) or (c % 8 == 7 and s in (13, 14, 15)): pon(caja, b + s, .5)
            pon(abierto if s % 8 == 6 else plato, b + s, .26 if s % 2 == 0 else .14, .25)
            if s in ((0, 2, 3, 6, 8, 10, 11, 14) if dens else (0, 3, 6, 8, 11, 14)):
                m = raiz - 12 + (12 if s in (6, 14) else 0)
                if m not in bajo: f = hz(m); d = p * 1.9; u = t_(d); bajo[m] = np.tanh(1.8 * filtro(sierra(f, d) + .7 * np.sin(2 * np.pi * f * u), 850)) * np.minimum(1, (d - u) / .02) * env(u, 3.5, .003)
                pon(bajo[m], b + s, .34)
            n = [raiz + 12 + tr[k % len(tr)] + 12 * (k // len(tr)) for k in (0, 1, 2, 3, 2, 1, 4, 2)][s % 8]
            if n not in arp: arp[n] = (filtro(sierra(hz(n), .22), 2600) if saw_arp else pulso(hz(n), .22)) * env(t_(.22), 13, .002)
            pon(arp[n], b + s, .11, -.4 if s % 2 else .4); pon(arp[n], b + s + 3, .045, .5 if s % 2 else -.5)
        d = 16 * p; u = t_(d); col = sum(filtro(sierra(hz(raiz + 12 + q) * dt, d), 1100) for q in tr[:3] for dt in (.997, 1.003)); pon(col * np.minimum(1, u / .25) * np.minimum(1, (d - u) / .15), b, .042)
    for paso, dur, m in melodia:
        d = dur * p + .12; u = t_(d); f = hz(m); vib = np.cumsum(f * (1 + .006 * np.sin(2 * np.pi * 5.4 * u) * np.clip((u - .15) / .2, 0, 1))) / F
        y = filtro(np.sign(np.sin(2 * np.pi * vib)) * .5 + (2 * (vib * 1.004 % 1) - 1) * .5, 3000) * np.minimum(1, u / .008) * np.minimum(1, (d - u) / .1) * (.55 + .45 * np.exp(-u * 3))
        pon(y, paso, .2); pon(y, paso + 3, .06, .6); pon(y, paso + 6, .04, -.6)
    guarda(nom, np.tanh(np.stack([L, R_]) * .9), .8, 3); print(nom, round(tot / F, 1), 's')
MEN, MAY, SUS = (0, 3, 7, 10), (0, 4, 7, 11), (0, 5, 7, 12)
ac = [(38, MEN), (38, MEN), (34, MAY), (36, MAY), (38, MEN), (41, MAY), (43, MEN), (36, SUS)]
def frase(c, xs): return [(c * 16 + s, d, n) for s, d, n in xs]
mel = frase(8, [(0, 6, 69), (6, 2, 72), (8, 4, 74), (12, 4, 72)]) + frase(9, [(0, 3, 69), (3, 3, 67), (6, 10, 65)]) + frase(10, [(0, 6, 65), (6, 2, 69), (8, 6, 70), (14, 2, 69)]) + frase(11, [(0, 4, 67), (4, 4, 64), (8, 8, 67)]) + \
      frase(12, [(0, 6, 69), (6, 2, 72), (8, 4, 77), (12, 4, 74)]) + frase(13, [(0, 3, 72), (3, 3, 69), (6, 10, 72)]) + frase(14, [(0, 4, 74), (4, 4, 70), (8, 4, 67), (12, 4, 70)]) + frase(15, [(0, 8, 69), (8, 8, 67)]) + \
      [(p + 16 * 16, d, n) for p, d, n in frase(0, [(0, 2, 74), (4, 2, 74), (7, 5, 77), (12, 4, 74)]) + frase(1, [(0, 2, 72), (4, 2, 72), (7, 9, 69)]) + frase(2, [(0, 2, 70), (4, 2, 70), (7, 5, 74), (12, 4, 77)]) + frase(3, [(0, 6, 76), (6, 10, 72)]) +
       frase(4, [(0, 2, 74), (4, 2, 77), (7, 5, 81), (12, 4, 79)]) + frase(5, [(0, 6, 77), (6, 10, 72)]) + frase(6, [(0, 4, 74), (4, 4, 77), (8, 4, 79), (12, 4, 77)]) + frase(7, [(0, 16, 74)])]
musica('musica', 126, ac * 4, mel, False, False)
ac2 = [(40, MEN), (40, MEN), (43, MAY), (38, SUS), (40, MEN), (36, MAY), (45, MEN), (35, SUS)]
mel2 = [(p + 8 * 16, d, n) for p, d, n in frase(0, [(0, 3, 76), (3, 3, 79), (6, 2, 78), (8, 8, 71)]) + frase(1, [(0, 3, 76), (3, 3, 79), (6, 2, 83), (8, 8, 81)]) + frase(2, [(0, 6, 79), (6, 6, 74), (12, 4, 71)]) + frase(3, [(0, 8, 74), (8, 8, 69)]) +
        frase(4, [(0, 3, 76), (3, 3, 79), (6, 2, 78), (8, 8, 83)]) + frase(5, [(0, 6, 84), (6, 6, 79), (12, 4, 76)]) + frase(6, [(0, 4, 81), (4, 4, 79), (8, 4, 76), (12, 4, 72)]) + frase(7, [(0, 16, 71)])]
musica('tension', 148, ac2 * 2, mel2, True, True)
