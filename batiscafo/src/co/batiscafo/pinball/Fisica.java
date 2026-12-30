package co.batiscafo.pinball;

import java.util.*;

/**
 * Física de la mesa. Paso fijo de 1/1000 s, independiente de los cuadros por segundo:
 * la bola se comporta igual a 60, 120 o 144 Hz. Unidades: cm y segundos.
 */
public final class Fisica {
    public interface Oyente {
        void golpe(String tipo, int i, double fuerza, double x);
        void sensor(String id, Bola b);
        void capturada(int escotilla, Bola b);
        void drenada(Bola b);
        void enRampa(boolean completa, Bola b);
    }
    public static final class Bola {
        public double x, y, vx, vy, h, giro;
        public int estado;                      // LIBRE, RIEL, QUIETA
        public double s, vs;                    // posición y velocidad en el riel
        public int escotillaBloqueada = -1;     // evita recaptura inmediata
        public double quieta;                   // tiempo casi inmóvil
        double sx, sy;                          // posición anterior (sensores)
        public boolean enCarril(Mesa m) { return estado == LIBRE && x > 48.6 && y > 27; }
    }
    public static final int LIBRE = 0, RIEL = 1, QUIETA = 2;
    public static final double DT = 0.001;

    // Inclinación efectiva algo mayor que la de una mesa real (6,5° -> ~79 cm/s²), para un ritmo más ágil
    static final double G = 118, G_ALTURA = 440, ROCE = 0.06, V_MAX = 330;
    static final double W_SUBE = 23, W_BAJA = 13;      // rad/s de las paletas
    static final double E_PARED = 0.42, E_GOMA = 0.62, E_PALETA = 0.52;

    public final Mesa m;
    public final List<Bola> bolas = new ArrayList<>();
    public final boolean[] abatido;
    public final boolean[] chorro = new boolean[2];     // salvavidas de los carriles exteriores
    public boolean falta;                               // TILT: paletas muertas
    public double empujeX, empujeY;                     // desplazamiento visual del mueble
    private double eVx, eVy;
    private final Oyente o;
    private final double[] rebote = new double[16];     // tiempo de recarga de medusas y slings
    private final double[] recBlanco = new double[8];
    public double tiempo;
    private double resto;
    private final int[][][] rejilla;                    // segmentos por celda
    private static final int CEL = 4;

    public Fisica(Mesa m, Oyente o) {
        this.m = m; this.o = o; abatido = new boolean[m.abatibles.size()];
        int nx = 54 / CEL + 2, ny = 97 / CEL + 2;
        rejilla = new int[nx][ny][];
        for (int i = 0; i < nx; i++) for (int j = 0; j < ny; j++) {
            double cx = (i + .5) * CEL, cy = (j + .5) * CEL; int n = 0; int[] t = new int[m.segs.size()];
            for (int k = 0; k < m.segs.size(); k++) {
                Mesa.Seg s = m.segs.get(k); cerca(s, cx, cy);
                if (Math.hypot(cx - px, cy - py) < CEL * .7072 + s.r + m.radio + 0.5) t[n++] = k;
            }
            rejilla[i][j] = Arrays.copyOf(t, n);
        }
    }

    public Bola nueva(double x, double y) {
        Bola b = new Bola(); b.x = b.sx = x; b.y = b.sy = y; bolas.add(b); return b;
    }

    /** Empuje del jugador al mueble: la bola recibe un impulso corto y la mesa se sacude. */
    public void empujar(double dx, double dy) {
        eVx += dx * 26; eVy += dy * 26;
        for (Bola b : bolas) if (b.estado == LIBRE && !b.enCarril(m)) { b.vx += dx * 24; b.vy += dy * 30; }
    }

    /** Avanza tiempo real; devuelve la fracción de paso sobrante para dibujar sin saltos. */
    public double avanzar(double dt) {
        resto += Math.min(dt, 0.05);
        while (resto >= DT) { paso(); resto -= DT; }
        return resto;
    }

    private double px, py;                              // salida de cerca()
    private void cerca(Mesa.Seg s, double x, double y) {
        double dx = s.x2 - s.x1, dy = s.y2 - s.y1, l = dx * dx + dy * dy;
        double t = l == 0 ? 0 : ((x - s.x1) * dx + (y - s.y1) * dy) / l;
        t = t < 0 ? 0 : t > 1 ? 1 : t;
        px = s.x1 + dx * t; py = s.y1 + dy * t;
    }

    void paso() {
        tiempo += DT;
        for (Mesa.Paleta p : m.paletas) {
            boolean arriba = p.pulsada && !falta;
            double meta = arriba ? p.arriba : p.reposo, d = meta - p.ang, v = (arriba ? W_SUBE : W_BAJA) * DT;
            if (Math.abs(d) <= v) { p.ang = meta; p.vel = 0; }
            else { p.ang += Math.signum(d) * v; p.vel = Math.signum(d) * v / DT; }
        }
        // mueble: resorte amortiguado (solo visual)
        eVx += (-900 * empujeX - 22 * eVx) * DT; eVy += (-900 * empujeY - 22 * eVy) * DT;
        empujeX += eVx * DT; empujeY += eVy * DT;
        for (int i = bolas.size() - 1; i >= 0; i--) {
            Bola b = bolas.get(i);
            if (b.estado == LIBRE) mover(b); else if (b.estado == RIEL) riel(b);
        }
        for (int i = 0; i < bolas.size(); i++) for (int j = i + 1; j < bolas.size(); j++) entreBolas(bolas.get(i), bolas.get(j));
    }

    private void mover(Bola b) {
        b.vy += G * DT;
        double f = 1 - ROCE * DT; b.vx *= f; b.vy *= f;
        double v = Math.hypot(b.vx, b.vy);
        if (v > V_MAX) { b.vx *= V_MAX / v; b.vy *= V_MAX / v; v = V_MAX; }
        b.sx = b.x; b.sy = b.y;
        b.x += b.vx * DT; b.y += b.vy * DT;
        b.giro += v * DT / m.radio;
        if (b.y > 96.5) {
            if (b.x > 48.6) { b.y = m.lanzY; b.vy = 0; } else { bolas.remove(b); o.drenada(b); return; }
        }
        // reposo sobre el lanzador
        if (b.x > 48.6 && b.y > m.lanzY && b.vy > 0) { b.y = m.lanzY; b.vy = b.vy > 25 ? -b.vy * 0.25 : 0; b.vx *= 0.9; }

        if (b.y > 88 && b.vy > 0 && !falta) for (int i = 0; i < 2; i++)
            if (chorro[i] && (i == 0 ? b.x < 4.7 : b.x > 44.3 && b.x < 48)) {
                b.vy = -205; b.vx = 0; b.x = i == 0 ? 2.7 : 46.1; o.golpe("chorro", i, 200, b.x);
            }

        int ci = (int) (b.x / CEL), cj = (int) (b.y / CEL);
        if (ci < 0 || cj < 0 || ci >= rejilla.length || cj >= rejilla[0].length || Double.isNaN(b.x)) {
            b.x = m.lanzX; b.y = m.lanzY; b.vx = b.vy = 0; return;        // nunca debería pasar; no perder la bola
        }
        for (int k : rejilla[ci][cj]) {
            Mesa.Seg s = m.segs.get(k); cerca(s, b.x, b.y);
            double im = chocar(b, px, py, s.r, s.goma ? E_GOMA : E_PARED, 0, 0);
            if (im > 14) o.golpe(s.goma ? "goma" : "pared", 0, im, b.x);
        }
        for (Mesa.Circ c : m.postes) { double im = chocar(b, c.x, c.y, c.r, E_GOMA, 0, 0); if (im > 14) o.golpe("goma", 0, im, b.x); }

        // compuerta de un solo sentido
        Mesa.Seg g = m.compuerta; cerca(g, b.x, b.y);
        double nx = g.y2 - g.y1, ny = -(g.x2 - g.x1), l = Math.hypot(nx, ny); nx /= l; ny /= l;   // hacia arriba-izquierda
        if ((b.x - g.x1) * nx + (b.y - g.y1) * ny > 0 && b.vx * nx + b.vy * ny < 0) chocar(b, px, py, 0.1, 0.3, 0, 0);

        for (int i = 0; i < m.medusas.size(); i++) {
            Mesa.Circ c = m.medusas.get(i);
            double dx = b.x - c.x, dy = b.y - c.y, d = Math.hypot(dx, dy), mn = c.r + m.radio;
            if (d < mn && d > 0) {
                dx /= d; dy /= d; b.x = c.x + dx * mn; b.y = c.y + dy * mn;
                double vn = b.vx * dx + b.vy * dy;
                if (vn < 0) {
                    if (vn < -4 && tiempo > rebote[i]) {
                        double sale = Math.max(105, -vn * 0.75); impulso(b, dx, dy, sale - vn);
                        rebote[i] = tiempo + 0.06; o.golpe("medusa", i, sale, b.x);
                    } else impulso(b, dx, dy, -vn * 1.5);
                }
            }
        }
        for (int i = 0; i < m.slings.size(); i++) {
            Mesa.Seg s = m.slings.get(i); cerca(s, b.x, b.y);
            double vn = chocar(b, px, py, s.r, E_GOMA, 0, 0);
            if (vn > 22 && tiempo > rebote[8 + i]) {
                double dx = b.x - px, dy = b.y - py, d = Math.hypot(dx, dy);
                impulso(b, dx / d, dy / d, 78); rebote[8 + i] = tiempo + 0.08; o.golpe("sling", i, vn, b.x);
            } else if (vn > 14) o.golpe("goma", 0, vn, b.x);
        }
        for (int i = 0; i < m.abatibles.size(); i++) if (!abatido[i]) {
            Mesa.Seg s = m.abatibles.get(i); cerca(s, b.x, b.y);
            double vn = chocar(b, px, py, s.r, 0.45, 0, 0);
            if (vn > 10) { abatido[i] = true; o.golpe("abatible", i, vn, b.x); }
        }
        for (int i = 0; i < m.blancos.size(); i++) {
            Mesa.Seg s = m.blancos.get(i); cerca(s, b.x, b.y);
            double vn = chocar(b, px, py, s.r, 0.55, 0, 0);
            if (vn > 10 && tiempo > recBlanco[i]) { recBlanco[i] = tiempo + 0.1; o.golpe("blanco", i, vn, b.x); }
        }
        for (int i = 0; i < 2; i++) paleta(b, m.paletas.get(i), i);

        // sensores
        for (Mesa.Sensor s : m.sensores)
            if (cruza(b.sx, b.sy, b.x, b.y, s.x1, s.y1, s.x2, s.y2)) o.sensor(s.id, b);
        // boca de la rampa: solo si sube
        Mesa.Seg r = m.boca;
        if (cruza(b.sx, b.sy, b.x, b.y, r.x1, r.y1, r.x2, r.y2)) {
            double[] a = m.riel[0], c = m.riel[2]; double tx = c[0] - a[0], ty = c[1] - a[1], tl = Math.hypot(tx, ty);
            double vs = (b.vx * tx + b.vy * ty) / tl;
            if (vs > 0) { b.estado = RIEL; b.s = 0; b.vs = vs; o.golpe("boca", 0, vs, b.x); return; }
        }
        for (int i = 0; i < m.escotillas.size(); i++) {
            Mesa.Escotilla e = m.escotillas.get(i); double d = Math.hypot(b.x - e.x, b.y - e.y);
            if (b.escotillaBloqueada == i) { if (d > e.r + 2) b.escotillaBloqueada = -1; }
            else if (d < e.r) {
                if (v < 95) { b.estado = QUIETA; b.x = e.x; b.y = e.y; b.vx = b.vy = 0; b.h = -1.4; o.capturada(i, b); return; }
                b.vx += (e.x - b.x) * 60 * DT * 10; b.vy += (e.y - b.y) * 60 * DT * 10;    // el borde la desvía
            }
        }
        // bola atascada: un toque para soltarla
        if (v < 2.5 && !(b.x > 48.6) && !apoyada(b)) {
            b.quieta += DT;
            if (b.quieta > 2.5) { b.vx += (Math.sin(tiempo * 97) > 0 ? 1 : -1) * 28; b.vy -= 30; b.quieta = 0; }
        } else if (v > 6) b.quieta = 0;
    }

    /** Sostenida por una paleta levantada: es una jugada válida, no un atasco. */
    private boolean apoyada(Bola b) {
        for (Mesa.Paleta p : m.paletas) if (p.pulsada && Math.hypot(b.x - p.x, b.y - p.y) < p.largo + 3) return true;
        return false;
    }

    public void soltar(Bola b, int escotilla) {
        Mesa.Escotilla e = m.escotillas.get(escotilla);
        b.estado = LIBRE; b.h = 0; b.x = b.sx = e.x; b.y = b.sy = e.y; b.escotillaBloqueada = escotilla;
        b.vx = e.vx * (1 + 0.12 * Math.sin(tiempo * 131)); b.vy = e.vy * (1 + 0.12 * Math.cos(tiempo * 77));
    }

    private void impulso(Bola b, double nx, double ny, double j) { b.vx += nx * j; b.vy += ny * j; }

    /** Choque con un punto de radio r que se mueve a (ux, uy). Devuelve la velocidad de impacto (0 si no hay). */
    private double chocar(Bola b, double cx, double cy, double r, double e, double ux, double uy) {
        double dx = b.x - cx, dy = b.y - cy, d2 = dx * dx + dy * dy, mn = r + m.radio;
        if (d2 >= mn * mn || d2 == 0) return 0;
        double d = Math.sqrt(d2); dx /= d; dy /= d;
        b.x = cx + dx * mn; b.y = cy + dy * mn;
        double rx = b.vx - ux, ry = b.vy - uy, vn = rx * dx + ry * dy;
        if (vn >= 0) return 0;
        // los golpes fuertes rebotan proporcionalmente menos; los muy suaves no rebotan (rueda)
        double ef = -vn < 6 ? 0 : e / (1 + 0.0016 * -vn);
        double tx = -dy, ty = dx, vt = rx * tx + ry * ty, roce = Math.min(Math.abs(vt) * 2 / 7, 0.10 * -vn * (1 + ef));
        impulso(b, dx, dy, -vn * (1 + ef)); impulso(b, tx, ty, -Math.signum(vt) * (-vn > 6 ? roce : 0));
        return -vn;
    }

    private void paleta(Bola b, Mesa.Paleta p, int i) {
        double dx = b.x - p.x, dy = b.y - p.y;
        if (dx * dx + dy * dy > 130) return;
        double c = Math.cos(p.ang), s = Math.sin(p.ang);
        // cápsula cónica: el contacto sobre el eje se corre por la diferencia de radios
        double t = dx * c + dy * s, n = Math.abs(-dx * s + dy * c), k = (p.r1 - p.r2) / p.largo;
        t += n * k / Math.sqrt(1 - k * k); t = t < 0 ? 0 : t > p.largo ? p.largo : t;
        double r = p.r1 + (p.r2 - p.r1) * t / p.largo, cx = p.x + c * t, cy = p.y + s * t;
        double nx = b.x - cx, ny = b.y - cy, d = Math.hypot(nx, ny); if (d >= r + m.radio || d == 0) return;
        double qx = cx + nx / d * r - p.x, qy = cy + ny / d * r - p.y;       // punto de contacto
        double im = chocar(b, cx, cy, r, E_PALETA, -p.vel * qy, p.vel * qx);
        if (im > 14) o.golpe("paleta", i, im, b.x);
    }

    private void riel(Bola b) {
        double[][] r = m.riel; int i = tramo(b.s);
        double[] a = r[i], c = r[i + 1]; double l = c[3] - a[3], t = (b.s - a[3]) / l;
        b.vs += (G * (c[1] - a[1]) - G_ALTURA * (c[2] - a[2])) / l * DT; b.vs *= 1 - 0.25 * DT;
        b.s += b.vs * DT; b.giro += Math.abs(b.vs) * DT / m.radio;
        b.x = a[0] + (c[0] - a[0]) * t; b.y = a[1] + (c[1] - a[1]) * t; b.h = Math.max(0, a[2] + (c[2] - a[2]) * t);
        b.vx = (c[0] - a[0]) / l * b.vs; b.vy = (c[1] - a[1]) / l * b.vs;
        if (b.s <= 0) { // no llegó: se devuelve
            b.estado = LIBRE; b.h = 0; b.x = r[0][0] - 0.4 * (r[2][0] - r[0][0]); b.y = r[0][1] + 0.8;
            b.sx = b.x; b.sy = b.y; o.enRampa(false, b);
        } else if (b.s >= r[r.length - 1][3]) {
            b.estado = LIBRE; b.h = 0; b.sx = b.x; b.sy = b.y; b.vx = 0; b.vy = Math.min(b.vy, 55); o.enRampa(true, b);
        }
    }
    private int tramo(double s) {
        int a = 0, z = m.riel.length - 2;
        while (a < z) { int c = (a + z + 1) / 2; if (m.riel[c][3] <= s) a = c; else z = c - 1; }
        return a;
    }

    private void entreBolas(Bola a, Bola b) {
        if (a.estado != LIBRE || b.estado != LIBRE) return;
        double dx = b.x - a.x, dy = b.y - a.y, d = Math.hypot(dx, dy), mn = 2 * m.radio;
        if (d >= mn) return;
        if (d == 0) { dx = 1; d = 1; }
        dx /= d; dy /= d; double s = (mn - d) / 2; a.x -= dx * s; a.y -= dy * s; b.x += dx * s; b.y += dy * s;
        double vn = (b.vx - a.vx) * dx + (b.vy - a.vy) * dy;
        if (vn < 0) { double j = -vn * 0.96; impulso(a, dx, dy, -j); impulso(b, dx, dy, j); if (-vn > 14) o.golpe("bolas", 0, -vn, a.x); }
    }

    static boolean cruza(double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy) {
        double p = (dx - cx) * (ay - cy) - (dy - cy) * (ax - cx), q = (dx - cx) * (by - cy) - (dy - cy) * (bx - cx);
        if ((p > 0) == (q > 0)) return false;
        double r = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax), s = (bx - ax) * (dy - ay) - (by - ay) * (dx - ax);
        return (r > 0) != (s > 0);
    }
}
