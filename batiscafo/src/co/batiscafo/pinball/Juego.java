package co.batiscafo.pinball;

import java.util.*;

/** Pantallas, controles, luces y dibujo. No depende de Android. */
public final class Juego implements Reglas.Salida {
    public enum Pantalla { MENU, JUEGO, PAUSA, FIN, AYUDA, AJUSTES, RECORDS }
    private static final int NARANJA = 0xffffa838, CREMA = 0xfff6ecd0, CIAN = 0xff5ce9f2, GRIS = 0xff8fb0bd, LATON = 0xffc98f3c, ROJO = 0xffff5a3c;

    public final Mesa m; public final Reglas r; private final Atlas atlas; private final BolaCromada bola; private final Plataforma p;
    public Pantalla pantalla = Pantalla.MENU; private Pantalla volver = Pantalla.MENU;
    private double t, tMensaje, carga = -1, tPantalla, fps = 60; private String msjA = "", msjB = ""; private String limite; private int nLimite;
    private final double[] brillo; private final Map<String, Double> destellos = new HashMap<>();
    private double puntosVista; private int puesto = -1;
    private double resto;
    private boolean vibra, efectos, musica, empujones, verFps, altos;

    private static final class Boton { float x, y, w, h; String id; }
    private final List<Boton> botones = new ArrayList<>();
    private final Map<Integer, String> dedos = new HashMap<>();      // dedo -> P0, P1, L o B:id

    // geometría de pantalla
    private float W, H, esc, mx, my, mw, mh; private boolean ancha; private float panX, panY, panW, panH;
    private float margenArriba, margenAbajo;

    public Juego(Mesa m, Atlas a, BolaCromada b, Plataforma p, long semilla) {
        this.m = m; atlas = a; bola = b; this.p = p; r = new Reglas(m, this, semilla); brillo = new double[m.luces.size()];
        vibra = p.lee("vibra", 1) == 1; efectos = p.lee("efectos", 1) == 1; musica = p.lee("musica", 1) == 1; empujones = p.lee("empujones", 1) == 1; verFps = p.lee("fps", 0) == 1; altos = p.lee("graficos", 1) == 1;
        ponMusica();
    }
    public void margenes(float arriba, float abajo) { margenArriba = arriba; margenAbajo = abajo; W = 0; }

    // ------------------------------------------------------------------ salida de las reglas
    @Override public void sonido(String id, double v, double x) { if (efectos) p.toca(id, (float) v, (float) Math.max(-1, Math.min(1, (x - 27) / 34))); }
    @Override public void mensaje(String a, String b, double s) { msjA = a; msjB = b; tMensaje = s; }
    @Override public void destello(String l) { destellos.put(l, 1.0); chispazo(l); }
    @Override public void vibrar(int ms) { if (vibra) p.vibrar(ms); }
    @Override public void finDeJuego() {
        puesto = guardaRecord(r.puntos, r.rango); ir(Pantalla.FIN); soltarTodo(); sonido("ascenso", .7, 27);
    }
    private void ponMusica() { p.musica(pantalla == Pantalla.JUEGO && (r.elegida >= 0 || r.multibola()) ? "tension" : "musica", musica && pantalla != Pantalla.PAUSA); }
    private void ir(Pantalla q) { pantalla = q; tPantalla = 0; ponMusica(); }

    // ------------------------------------------------------------------ récords
    public List<long[]> records() {
        List<long[]> l = new ArrayList<>(); String s = p.leeTexto("records");
        if (s != null) for (String x : s.split(";")) { String[] q = x.split(":"); if (q.length == 2) try { l.add(new long[]{Long.parseLong(q[0]), Math.min(8, Math.max(0, Integer.parseInt(q[1])))}); } catch (NumberFormatException e) { /* dato dañado: se omite */ } }
        return l;
    }
    private int guardaRecord(long pts, int rango) {
        if (pts <= 0) return -1;
        List<long[]> l = records(); int i = 0; while (i < l.size() && l.get(i)[0] >= pts) i++;
        if (i >= 5) return -1;
        l.add(i, new long[]{pts, rango}); StringBuilder b = new StringBuilder();
        for (int k = 0; k < Math.min(5, l.size()); k++) b.append(k > 0 ? ";" : "").append(l.get(k)[0]).append(':').append(l.get(k)[1]);
        p.guardaTexto("records", b.toString()); return i;
    }

    // ------------------------------------------------------------------ controles
    public void abajo(int dedo, float x, float y) {
        for (Boton b : botones) if (x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h) { dedos.put(dedo, "B:" + b.id); return; }
        if (pantalla != Pantalla.JUEGO) return;
        if (y < my + mh * .33f && x > mx && x < mx + mw) {
            if (empujones) { float u = (x - mx) / mw; if (u < .36) r.empujar(-1, -.35); else if (u > .64) r.empujar(1, -.35); else r.empujar(0, -1); }
            return;
        }
        boolean der = x > (ancha ? mx + mw / 2 : W / 2);
        if (der && r.esperandoLanzar()) { dedos.put(dedo, "L"); carga = 0; }
        else { dedos.put(dedo, der ? "P1" : "P0"); r.paleta(der ? 1 : 0, true); }
    }
    public void arriba(int dedo, float x, float y) {
        String q = dedos.remove(dedo); if (q == null) return;
        if (q.equals("L")) { if (!dedos.containsValue("L")) soltarLanzador(); }
        else if (q.charAt(0) == 'P') { if (!dedos.containsValue(q)) r.paleta(q.charAt(1) - '0', false); }
        else for (Boton b : new ArrayList<>(botones)) if (q.equals("B:" + b.id) && x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h) { pulsa(b.id); return; }
    }
    public void soltarTodo() { dedos.clear(); carga = -1; r.paleta(0, false); r.paleta(1, false); }
    private void soltarLanzador() { if (carga >= 0) r.lanzar(carga); carga = -1; }
    /** Teclado o mando: IZQ, DER, LANZAR, EMPUJA_I, EMPUJA_D, EMPUJA_A. */
    public void tecla(String k, boolean abajo) {
        if (pantalla != Pantalla.JUEGO) { if (abajo && k.equals("LANZAR")) { if (pantalla == Pantalla.PAUSA) pulsa("seguir"); else if (pantalla == Pantalla.MENU || pantalla == Pantalla.FIN && tPantalla > 1) pulsa("jugar"); } return; }
        switch (k) {
            case "IZQ": r.paleta(0, abajo); break;
            case "DER": r.paleta(1, abajo); break;
            case "LANZAR": if (abajo) { if (carga < 0 && r.esperandoLanzar()) carga = 0; } else soltarLanzador(); break;
            case "EMPUJA_I": if (abajo) r.empujar(-1, -.35); break;
            case "EMPUJA_D": if (abajo) r.empujar(1, -.35); break;
            case "EMPUJA_A": if (abajo) r.empujar(0, -1); break;
            default: throw new IllegalArgumentException(k);
        }
    }
    /** Botón atrás. Devuelve false si hay que salir de la aplicación. */
    public boolean atras() {
        switch (pantalla) {
            case JUEGO: pausar(); return true;
            case PAUSA: pulsa("seguir"); return true;
            case MENU: return false;
            case FIN: pulsa("menu"); return true;
            default: pulsa("volver"); return true;
        }
    }
    public void pausar() { if (pantalla == Pantalla.JUEGO) { soltarTodo(); ir(Pantalla.PAUSA); } }
    private void pulsa(String id) {
        sonido("boton", .6, 27);
        switch (id) {
            case "jugar": puntosVista = 0; tMensaje = 0; r.empezar(); ir(Pantalla.JUEGO); break;
            case "pausa": pausar(); break;
            case "seguir": ir(Pantalla.JUEGO); break;
            case "menu": r.activa = false; r.f.bolas.clear(); ir(Pantalla.MENU); break;
            case "ayuda": case "ajustes": case "records": if (pantalla == Pantalla.MENU || pantalla == Pantalla.PAUSA) volver = pantalla; ir(id.equals("ayuda") ? Pantalla.AYUDA : id.equals("ajustes") ? Pantalla.AJUSTES : Pantalla.RECORDS); break;
            case "volver": ir(volver); break;
            case "actualizar": p.pulsaActualizar(); break;
            case "a_musica": musica = !musica; p.guarda("musica", musica ? 1 : 0); ponMusica(); break;
            case "a_efectos": efectos = !efectos; p.guarda("efectos", efectos ? 1 : 0); break;
            case "a_vibra": vibra = !vibra; p.guarda("vibra", vibra ? 1 : 0); vibrar(40); break;
            case "a_empujones": empujones = !empujones; p.guarda("empujones", empujones ? 1 : 0); break;
            case "a_graf": altos = !altos; p.guarda("graficos", altos ? 1 : 0); efectosV.clear(); break;
            case "a_res": p.cambiaResolucion(); break;
            case "a_hz": p.cambiaFps(); break;
            case "a_fps": verFps = !verFps; p.guarda("fps", verFps ? 1 : 0); break;
            default: throw new IllegalArgumentException(id);
        }
    }

    // ------------------------------------------------------------------ tiempo
    private boolean tensionAntes; private int cuadros; private double tCuadros; private String info = "";
    public void avanzar(double dt) {
        t += dt; tPantalla += dt; cuadros++; tCuadros += dt; if (tCuadros >= .5) { fps = cuadros / tCuadros; cuadros = 0; tCuadros = 0; if (verFps) { info = p.infoPantalla(); String q = p.motivoLimite(); nLimite = q == null ? 0 : nLimite + 1; limite = nLimite > 5 ? q : null; } }
        dt = Math.min(dt, .05);
        if (pantalla == Pantalla.JUEGO) {
            if (carga >= 0) carga = Math.min(1, carga + dt / 1.25);
            long antes = r.puntos; resto = r.avanzar(dt); estelas(); if (r.puntos - antes >= 500 && r.activa) flota(r.puntos - antes); r.vigilarLanzamiento(); r.girar(dt); if (tMensaje > 0) tMensaje -= dt;
            boolean ten = r.elegida >= 0 || r.multibola(); if (ten != tensionAntes) { tensionAntes = ten; ponMusica(); }
        }
        for (int i = efectosV.size() - 1; i >= 0; i--) { Efecto e = efectosV.get(i); if (pantalla == Pantalla.PAUSA) break; e.edad += dt; if (e.edad >= e.vida) { efectosV.remove(i); continue; } e.x += e.vx * dt; e.y += e.vy * dt; e.vx *= Math.max(0, 1 - dt * 3); e.vy *= Math.max(0, 1 - dt * 3); }
        double falta = r.puntos - puntosVista; puntosVista = Math.abs(falta) < 10 ? r.puntos : puntosVista + falta * Math.min(1, dt * 9);
        for (Map.Entry<String, Double> e : destellos.entrySet()) e.setValue(Math.max(0, e.getValue() - dt * 3.2));
        for (int i = 0; i < brillo.length; i++) { double q = meta(m.luces.get(i)); brillo[i] += (q - brillo[i]) * Math.min(1, dt * (q > brillo[i] ? 30 : 11)); }
    }
    private double des(String id) { Double d = destellos.get(id); return d == null ? 0 : d; }
    private boolean parpadea(double hz) { return (t * hz) % 1 < .55; }
    private double meta(Mesa.Luz l) {
        String id = l.id; double d = des(id);
        if (pantalla != Pantalla.JUEGO && pantalla != Pantalla.PAUSA) { double a = .5 + .5 * Math.sin(t * 3.1 - l.y * .13 + Math.sin(t * .4) * l.x * .12); return id.startsWith("MEDUSA") ? a * .7 : a * a; }
        if (r.f.falta) return 0;
        int i = id.charAt(id.length() - 1) - '0'; String pide = r.pide(); double si = 0;
        if (id.startsWith("LETRA")) si = r.letra[i] ? 1 : r.tiroVivo && r.tiro == i && parpadea(3) ? 1 : "LETRA".equals(pide) && parpadea(2) ? .6 : 0;
        else if (id.startsWith("MEDUSA")) si = r.nivelMedusas > 0 ? .28 : "MEDUSA".equals(pide) && parpadea(1.6) ? .3 : 0;
        else if (id.startsWith("ABATIBLE")) si = r.f.abatido[i] ? 1 : ("ABATIBLE".equals(pide) || "BANCO".equals(pide)) && parpadea(2.4) ? 1 : 0;
        else if (id.startsWith("BLANCO")) si = r.blanco[i] ? 1 : "BLANCO".equals(pide) && parpadea(2.4) ? 1 : 0;
        else if (id.startsWith("RANGO")) si = i <= r.rango ? 1 : i == r.rango + 1 && r.hechas > 0 && parpadea(1.2) ? .8 : 0;
        else if (id.startsWith("MULTI")) si = r.multi > i ? (r.multi == i + 1 && r.tMulti < 8 && !parpadea(3) ? 0 : 1) : 0;
        else if (id.startsWith("TRIO")) si = r.trio > i ? 1 : 0;
        else if (id.startsWith("CORRIENTE")) si = "ESCOTILLA".equals(pide) ? (parpadea(2.4) ? 1 : 0) : r.multibola() ? 0 : .45;
        else if (id.startsWith("CHORRO")) si = r.f.chorro[id.endsWith("I") ? 0 : 1] ? 1 : 0;
        else switch (id) {
            case "F_ORBITA": si = "ORBITA".equals(pide) || "MOLINETE".equals(pide) ? 1 : 0; break;
            case "F_ABATIBLES": si = "ABATIBLE".equals(pide) || "BANCO".equals(pide) ? 1 : 0; break;
            case "F_CENTRO": si = "MEDUSA".equals(pide) || "LETRA".equals(pide) ? 1 : 0; break;
            case "F_RAMPA": si = "RAMPA".equals(pide) || r.elegida < 0 || r.multibola() ? 1 : 0; break;
            case "F_BLANCOS": si = "BLANCO".equals(pide) ? 1 : 0; break;
            case "INMERSION": si = r.elegida < 0 ? (parpadea(1.5) ? 1 : 0) : 1; break;
            case "OTRA": si = r.tSalva > 0 ? (r.tSalva < 4 && !parpadea(4) ? 0 : 1) : r.extra > 0 && parpadea(1) ? 1 : 0; break;
            default: break;
        }
        if (id.startsWith("F_") && si > 0) si = parpadea(r.multibola() ? 4 : 2.2) ? 1 : .12;
        return Math.max(si, d);
    }

    // ------------------------------------------------------------------ chispas, ondas, estela y puntos flotantes (coordenadas de mesa, cm)
    private static final class Efecto { String pieza, texto; double x, y, vx, vy, edad, vida, tam, crece; float alfa; int color; }
    private final List<Efecto> efectosV = new ArrayList<>(); private final Random azar = new Random(1); private double ultX = 27, ultY = 40; private final double[] estX = new double[4], estY = new double[4];
    private Efecto efecto(String pieza, double x, double y, double vida, double tam, double crece, double alfa, int color) {
        Efecto e = new Efecto(); e.pieza = pieza; e.x = x; e.y = y; e.vida = vida; e.tam = tam; e.crece = crece; e.alfa = (float) alfa; e.color = color; if (efectosV.size() < 140) efectosV.add(e); return e;
    }
    private void chispazo(String l) {
        double x = 27, y = 40, d = 1e9; for (Mesa.Luz q : m.luces) if (q.id.equals(l)) { x = q.x; y = q.y; }
        boolean golpe = l.startsWith("MEDUSA") || l.startsWith("SLING") || l.startsWith("ABATIBLE") || l.startsWith("BLANCO");
        if (golpe) for (Fisica.Bola b : r.f.bolas) { double q = l.startsWith("SLING") ? (l.endsWith("0") == b.x < 24.5 ? 0 : 1e6) + Math.abs(b.y - 72) : Math.hypot(b.x - x, b.y - y); if (q < d) { d = q; ultX = b.x; ultY = b.y; } }
        else { ultX = x; ultY = y; }
        if (!altos) return;
        int c = l.startsWith("MEDUSA") ? 0xffff86cf : l.startsWith("SLING") ? 0xffffa040 : l.startsWith("ABATIBLE") ? 0xffff62b0 : l.startsWith("BLANCO") ? 0xff5cffa0 : 0xff62e6ff;
        efecto("ONDA", golpe && l.startsWith("MEDUSA") ? x : ultX, golpe && l.startsWith("MEDUSA") ? y : ultY, .42, golpe ? 5 : 3, 34, .8, c);
        if (golpe) for (int i = 0; i < 12; i++) { double a = azar.nextDouble() * 6.283, v = 16 + 46 * azar.nextDouble(); Efecto e = efecto("CHISPA", ultX, ultY, .28 + .35 * azar.nextDouble(), .9 + azar.nextDouble(), -1, 1, i % 3 == 0 ? 0xffffffff : c); e.vx = Math.cos(a) * v; e.vy = Math.sin(a) * v; }
    }
    private void flota(long pts) {
        int n = 0; for (Efecto e : efectosV) if (e.texto != null) { n++; if (e.edad < .12 && Math.abs(e.y - ultY) < 3) e.y -= 2.4; }
        if (n > 6) return; Efecto e = efecto(null, ultX, ultY - 3, pts >= 5000 ? 1.3 : .8, pts >= 5000 ? 3.1 : pts >= 2000 ? 2.4 : 1.9, 0, 1, pts >= 5000 ? NARANJA : CREMA); e.texto = "+" + Reglas.miles(pts); e.vy = -14;
    }
    private void estelas() {
        if (!altos) return;
        for (int k = 0; k < Math.min(4, r.f.bolas.size()); k++) {
            Fisica.Bola b = r.f.bolas.get(k); double v = Math.hypot(b.vx, b.vy), dx = b.x - estX[k], dy = b.y - estY[k], d = Math.hypot(dx, dy); if (b.estado != Fisica.LIBRE || v < 70 || d > 14) { estX[k] = b.x; estY[k] = b.y; continue; }
            for (; d >= 1.1; d -= 1.1) { double q = 1.1 / d; estX[k] += (b.x - estX[k]) * q; estY[k] += (b.y - estY[k]) * q; efecto("HALO", estX[k], estY[k], .2, 4.6, -10, Math.min(.42, (v - 70) / 400), 0xff7fdcff); }
        }
    }
    private void dibujaEfectos(Pincel c, boolean encima) {
        for (int i = 0; i < efectosV.size(); i++) {
            Efecto e = efectosV.get(i); if (encima == "HALO".equals(e.pieza)) continue;
            m.proyectar(e.x, e.y, encima ? 2.4 : R0, o); double k = m.cam[0] / o[2] * esc, f = 1 - e.edad / e.vida; float x = ox + (float) o[0] * esc, y = oy + (float) o[1] * esc;
            if (e.texto != null) { float s = (float) (e.tam * k * Math.min(1, .5 + e.edad * 6)); int al = (int) (255 * Math.min(1, f * 2.2)) << 24; c.texto(e.texto, x + s * .06f, y + s * .07f, s, al >>> 25 << 24 | 0x00040e, 0, true); c.texto(e.texto, x, y, s, al | e.color & 0xffffff, 0, true); continue; }
            float s = (float) (Math.max(.1, e.tam + e.crece * e.edad) * k); Atlas.Pieza q = atlas.de(e.pieza); c.imagen(q.img, q.sx, q.sy, q.w, q.h, x - s / 2, y - s / 2, s, s, (float) (e.alfa * f), true, e.color);
        }
    }
    private static final double R0 = 1.3;
    private float[] charco; private float charcoX, charcoY, charcoE;
    /** Contorno del piso en pantalla: paredes, arco y borde del delantal. Se rehace solo si cambia el tamaño. */
    private float[] charco() {
        if (charco != null && charcoX == ox && charcoY == oy && charcoE == esc) return charco;
        int n = 48; float[] b = new float[(n + 1) * 2 + 10]; int k = 0; double[][] abajo = {{53, 92}, {47.8, 92.6}, {32, 94.4}, {17, 94.4}, {1, 92.6}};
        for (int i = 0; i <= n; i++) { double a = Math.PI * (1 + (double) i / n); m.proyectar(27 + 26 * Math.cos(a), 27 + 26 * Math.sin(a), 0, o); b[k++] = ox + (float) o[0] * esc; b[k++] = oy + (float) o[1] * esc; }
        for (double[] p : abajo) { m.proyectar(p[0], p[1], 3.1, o); double y = o[1]; m.proyectar(p[0], p[1], p[0] > 52 || p[0] < 2 ? 0 : 3.1, o); b[k++] = ox + (float) o[0] * esc; b[k++] = oy + (float) y * esc; }
        charcoX = ox; charcoY = oy; charcoE = esc; return charco = b;
    }
    /** Luz del agua: dos capas de cáusticas que se cruzan sobre la mesa. */
    private void agua(Pincel c) {
        if (!altos) return;
        for (int i = 0; i < 2; i++) {
            float a = (float) (.085 + .02 * Math.sin(t * .7 + i * 2)), v = mw / (i == 0 ? 1.15f : 1.6f);
            c.repetir(Pincel.AGUA, charco(), v, (float) (t * (i == 0 ? .021 : -.017)) * v, (float) (t * (i == 0 ? .012 : .019)) * v, a, i == 0 ? 0xff9ff4ff : 0xff6fd0ff);
        }
    }
    private void burbujas(Pincel c, float x, float y, float w, float h, int n, float alfa) {
        if (!altos || h < u()) return;
        Atlas.Pieza q = atlas.de("BURBUJA");
        for (int i = 0; i < n; i++) { double f = i * .618034 % 1, v = .035 + .05 * (i * .37 % 1), k = (t * v + f * 7.3) % 1; float s = u() * (float) (.22 + .75 * Math.pow(i * .73 % 1, 2)), px = x + w * (float) ((i * .7548 + .02 * Math.sin(t * 1.3 + i * 2)) % 1), py = y + h * (float) (1 - k); c.imagen(q.img, q.sx, q.sy, q.w, q.h, px - s / 2, py - s / 2, s, s, alfa * (float) Math.min(1, Math.min(k, 1 - k) * 6), true, -1); }
    }

    // ------------------------------------------------------------------ dibujo
    private void medidas(Pincel c) {
        if (W == c.ancho() && H == c.alto()) return;
        W = c.ancho(); H = c.alto(); float util = H - margenArriba - margenAbajo, rel = (float) m.imgH / m.imgW; ancha = W > H * .82f;
        if (ancha) {
            mh = util; mw = mh / rel; float lado = Math.min(W * .34f, util * .62f);
            if (mw + lado > W) { mw = W - lado; mh = mw * rel; }
            mx = (W - mw - lado) / 2; my = margenArriba + (util - mh) / 2; panX = mx + mw + lado * .06f; panW = lado * .88f; panH = Math.min(util * .7f, panW * 1.25f); panY = margenArriba + util * .04f;
        } else {
            float pan = Math.max(util * .135f, W * .24f); mw = Math.min(W, (util - pan) / rel); mh = mw * rel; mx = (W - mw) / 2;
            float libre = util - pan - mh, m0 = W * .02f; panH = pan + Math.min(libre * .35f, W * .1f) - m0; panX = m0; panW = W - 2 * m0; panY = margenArriba + m0 + Math.min(libre * .12f, W * .04f); my = panY + panH + m0;
        }
        esc = mw / m.imgW;
    }
    private void pieza(Pincel c, String n, float a, boolean suma, int tinte) {
        Atlas.Pieza q = atlas.de(n); c.imagen(q.img, q.sx, q.sy, q.w, q.h, ox + q.dx * esc, oy + q.dy * esc, q.w * esc, q.h * esc, a, suma, tinte);
    }
    private float ox, oy; private final double[] o = new double[3];
    private static final int[] TINTES = {0xffff9ad0, 0xff58e6ff, 0xffffb43c, 0xffff5040};

    public void dibujar(Pincel c) {
        medidas(c); botones.clear();
        c.rect(0, 0, W, H, 0, 0xff020c14); if (my + mh < H) c.degradado(0, my + mh * .9f, W, H - my - mh * .9f, 0, 0xff020c14, 0xff06324a);
        burbujas(c, 0, 0, W, H, 34, .5f);
        ox = mx + (float) (r.f.empujeX * esc * 22); oy = my + (float) (r.f.empujeY * esc * 22);
        c.imagen(Pincel.MESA, 0, 0, m.imgW, m.imgH, ox, oy, mw, mh, 1, false, -1);
        pieza(c, "EMBOLO" + (int) Math.round(Math.max(0, carga) * 5), 1, false, -1);
        pieza(c, "HELICE" + (((int) Math.round(r.anguloHelice * 8)) % 8 + 8) % 8, 1, false, -1);
        for (int i = 0; i < 3; i++) if (!r.f.abatido[i]) pieza(c, "CORAL" + i, 1, false, -1);
        for (int i = 0; i < 2; i++) { Mesa.Paleta q = m.paletas.get(i); pieza(c, "PALETA" + i + "_" + (int) Math.round(7 * (q.ang - q.reposo) / (q.arriba - q.reposo)), 1, false, -1); }
        for (int i = 0; i < brillo.length; i++) if (brillo[i] > .02) { Mesa.Luz l = m.luces.get(i); pieza(c, l.id, (float) Math.min(1, brillo[i]), true, l.forma == 'b' ? TINTES[r.nivelMedusas] : -1); }
        for (int i = 0; i < 2; i++) {
            double d = des("SLING" + i); if (d > .02) pieza(c, "SLING" + i, (float) d, true, -1);
            pieza(c, "OJO" + i, (float) (.35 + .3 * Math.sin(t * 1.3 + i * 2)), true, -1);
        }
        // bolas: primero las del piso, luego el riel y las que van encima
        dibujaEfectos(c, false);
        for (int k = 0; k < r.f.bolas.size(); k++) if (r.f.bolas.get(k).estado == Fisica.LIBRE) bola(c, k);
        for (Fisica.Bola b : r.f.bolas) if (b.estado == Fisica.RIEL) sombra(c, b);
        pieza(c, "RIEL", 1, false, -1);
        for (int k = 0; k < r.f.bolas.size(); k++) if (r.f.bolas.get(k).estado == Fisica.RIEL) bola(c, k);
        for (int i = 0; i < m.medusas.size(); i++) {          // onda de luz al golpear una medusa
            double d = des("MEDUSA" + i); if (d < .05) continue;
            Mesa.Circ q = m.medusas.get(i); m.proyectar(q.x, q.y, 2, o); float s = (float) ((9 + (1 - d) * 12) * m.cam[0] / o[2] * esc); Atlas.Pieza h = atlas.de("HALO");
            c.imagen(h.img, h.sx, h.sy, h.w, h.h, ox + (float) o[0] * esc - s / 2, oy + (float) o[1] * esc - s / 2, s, s, (float) d * .6f, true, TINTES[r.nivelMedusas]);
        }
        agua(c); dibujaEfectos(c, true);
        panel(c);
        switch (pantalla) {
            case MENU: menu(c); break;
            case PAUSA: pausa(c); break;
            case FIN: fin(c); break;
            case AYUDA: ayuda(c); break;
            case AJUSTES: ajustes(c); break;
            case RECORDS: tabla(c); break;
            default: guias(c);
        }
        if (verFps) c.texto(Math.round(fps) + " fps  ·  pantalla " + info + "  ·  " + (int) W + "×" + (int) H, W - W * .02f, H - margenAbajo - u() * .4f, u() * .62f, CIAN, 1, false);
        if (verFps && limite != null) ajusta(c, limite, W - W * .02f, H - margenAbajo - u() * 1.3f, u() * .62f, W * .94f, NARANJA, 1, false);
    }
    private float u() { return Math.min(Math.min(W, H) * .045f, mh / 27.6f); }          // unidad de texto; el cuadro más alto (26.5 u) cabe siempre en la mesa

    private void sombra(Pincel c, Fisica.Bola b) {
        m.proyectar(b.x + .5 + b.h * .25, b.y + .35 + b.h * .15, 0, o); float s = (float) ((3.7 + b.h * .35) * m.cam[0] / o[2] * esc); Atlas.Pieza q = atlas.de("SOMBRA");
        c.imagen(q.img, q.sx, q.sy, q.w, q.h, ox + (float) o[0] * esc - s / 2, oy + (float) o[1] * esc - s / 2, s, s, (float) Math.max(.35, 1 - b.h * .12), false, -1);
    }
    private void bola(Pincel c, int k) {
        Fisica.Bola b = r.f.bolas.get(k); double e = pantalla == Pantalla.JUEGO ? resto : 0;
        int[] px = bola.pintar(b.x + b.vx * e, b.y + b.vy * e, b.h, esc, ox, oy, b.estado == Fisica.LIBRE); c.bola(k, px, bola.n, bola.x0, bola.y0);
    }

    private void ajusta(Pincel c, String s, float x, float y, float tam, float max, int color, int al, boolean tit) {
        float w = c.medir(s, tam, tit); if (w > max) tam *= max / w; c.texto(s, x + tam * .035f, y + tam * .06f, tam, 0xd0000812, al, tit); c.texto(s, x, y, tam, color, al, tit);
    }
    private void panel(Pincel c) {
        float x = panX, y = panY, w = panW, h = panH, g = Math.max(2, u() * .1f);
        boolean juega = pantalla == Pantalla.JUEGO || pantalla == Pantalla.PAUSA;
        c.cartel(Pincel.CARTEL, x, y, w, h, u() * .5f); boolean titulo = !juega && pantalla != Pantalla.FIN;
        if (titulo) c.degradado(x, y, w, h, u() * .5f, 0x00020c1c, 0xe0020c1c); else c.degradado(x, y, w, h, u() * .5f, 0xb0031426, 0xd8020c1c);
        c.marco(x - g, y - g, w + 2 * g, h + 2 * g, u() * .5f + g, g * 2.4f, 0xff3a2408); c.marco(x - g * .6f, y - g * .6f, w + 1.2f * g, h + 1.2f * g, u() * .5f + g * .6f, g * 1.4f, LATON); c.marco(x + g, y + g, w - 2 * g, h - 2 * g, u() * .5f - g, Math.max(1, g * .35f), 0x66ffe2a8);
        if (titulo) {
            ajusta(c, "PINBALL", x + w / 2, y + h * (ancha ? .42f : .58f), h * (ancha ? .2f : .44f), w * .88f, NARANJA, 0, true);
            ajusta(c, "DE LAS PROFUNDIDADES", x + w / 2, y + h * (ancha ? .56f : .82f), h * (ancha ? .06f : .14f), w * .84f, CIAN, 0, false); return;
        }
        String pts = Reglas.miles(Math.round(puntosVista)), bolaTxt = "BOLA " + Math.max(1, Math.min(r.bola, r.bolasTotales)) + "/" + r.bolasTotales + (r.extra > 0 ? " +" + r.extra : ""), prof = Reglas.miles(Math.round(r.profundidad())) + " m";
        boolean aviso = tMensaje > 0; String a, b; int ca = NARANJA;
        if (aviso) { a = msjA; b = msjB; }
        else if (r.f.falta) { a = "FALTA"; b = "PALETAS APAGADAS"; ca = ROJO; }
        else if (r.elegida >= 0) { a = Reglas.INMERSIONES[r.elegida].nombre; b = r.objetivo(); ca = CIAN; }
        else { a = Reglas.INMERSIONES[Math.min(r.candidata, Reglas.INMERSIONES.length - 1)].nombre; b = r.esperandoLanzar() ? "MANTÉN A LA DERECHA Y SUELTA" : "SUBE LA RAMPA PARA INICIAR"; ca = CIAN; }
        float pad = w * .035f, bt = Math.min(h * .3f, u() * 2.1f);
        if (ancha) {
            float f = h / 10;
            ajusta(c, pts, x + w / 2, y + f * 2.1f, f * 1.45f, w * .9f, CREMA, 0, true);
            c.texto(bolaTxt, x + pad * 2, y + f * 3.3f, f * .62f, GRIS, -1, false); c.texto("×" + Reglas.MULTI[r.multi], x + w - pad * 2, y + f * 3.3f, f * .8f, r.multi > 0 ? ROJO : GRIS, 1, true);
            c.degradado(x + pad, y + f * 3.8f, w - 2 * pad, f * 2.9f, f * .3f, 0xe0000610, 0xe0031a2c); c.marco(x + pad, y + f * 3.8f, w - 2 * pad, f * 2.9f, f * .3f, Math.max(1, g * .4f), 0x663fa6bc);
            ajusta(c, a, x + w / 2, y + f * 5.05f, f * .82f, w * .86f, ca, 0, true); ajusta(c, b, x + w / 2, y + f * 6.1f, f * .62f, w * .86f, CREMA, 0, false);
            oxigeno(c, x + pad, y + f * 7.0f, w - 2 * pad, f * .4f);
            ajusta(c, Reglas.RANGOS[r.rango], x + w / 2, y + f * 8.5f, f * .7f, w * .86f, NARANJA, 0, true); c.texto(prof, x + w / 2, y + f * 9.45f, f * .62f, CIAN, 0, false);
            if (pantalla == Pantalla.JUEGO) boton(c, "pausa", "PAUSA", x, y + h + u() * .5f, w, u() * 1.9f, false);
        } else {
            float izq = x + pad, der = x + w - pad - (pantalla == Pantalla.JUEGO ? bt + pad * .7f : 0);
            ajusta(c, pts, izq, y + h * .33f, h * .29f, (der - izq) * .66f, CREMA, -1, true);
            c.texto(bolaTxt, der, y + h * .2f, h * .125f, GRIS, 1, false); c.texto("CAMPO ×" + Reglas.MULTI[r.multi], der, y + h * .36f, h * .125f, r.multi > 0 ? ROJO : GRIS, 1, true);
            c.degradado(x + pad * .6f, y + h * .42f, w - pad * 1.2f, h * .37f, h * .06f, 0xe0000610, 0xe0031a2c); c.marco(x + pad * .6f, y + h * .42f, w - pad * 1.2f, h * .37f, h * .06f, Math.max(1, g * .4f), 0x663fa6bc);
            ajusta(c, a, x + w / 2, y + h * .585f, h * .15f, w * .9f, ca, 0, true); ajusta(c, b, x + w / 2, y + h * .735f, h * .115f, w * .9f, CREMA, 0, false);
            ajusta(c, Reglas.RANGOS[r.rango], izq, y + h * .93f, h * .11f, w * .4f, NARANJA, -1, true); c.texto(prof, x + w - pad, y + h * .93f, h * .11f, CIAN, 1, false);
            oxigeno(c, x + w * .42f, y + h * .855f, w * .3f, h * .07f);
            if (pantalla == Pantalla.JUEGO) {
                float bx = x + w - pad * .7f - bt, by = y + h * .06f; c.rect(bx, by, bt, bt, bt * .25f, 0xff0c3a4c); c.rect(bx + bt * .3f, by + bt * .27f, bt * .13f, bt * .46f, 0, CREMA); c.rect(bx + bt * .57f, by + bt * .27f, bt * .13f, bt * .46f, 0, CREMA); zona("pausa", bx - pad, y - margenArriba, bt + pad * 2, bt + h * .12f + margenArriba);
            }
        }
    }
    private void oxigeno(Pincel c, float x, float y, float w, float h) {
        if (r.elegida < 0) return;
        double f = Math.max(0, r.oxigeno / Reglas.INMERSIONES[r.elegida].oxigeno); c.rect(x, y, w, h, h / 2, 0xff0c2c3c); c.rect(x, y, Math.max(h, (float) (w * f)), h, h / 2, r.oxigeno < 10 && !parpadea(3) ? 0xff5a2018 : r.oxigeno < 20 ? ROJO : 0xff37d8e8);
        c.texto("O2 " + (int) Math.ceil(r.oxigeno) + " s", x + w / 2, y + h * .5f + h * .42f, h * 1.05f, CREMA, 0, false);
    }
    private void zona(String id, float x, float y, float w, float h) { Boton b = new Boton(); b.id = id; b.x = x; b.y = y; b.w = w; b.h = h; botones.add(b); }
    private void boton(Pincel c, String id, String txt, float x, float y, float w, float h, boolean fuerte) {
        boolean pres = dedos.containsValue("B:" + id);
        c.rect(x, y + h * .07f, w, h, h * .28f, 0x88000610);
        if (fuerte) c.degradado(x, y, w, h, h * .28f, pres ? 0xffd98a2a : 0xffffbe52, pres ? 0xffb8560c : 0xffe9761a); else c.degradado(x, y, w, h, h * .28f, pres ? 0xff2a86a0 : 0xf41a5a74, pres ? 0xff124a60 : 0xf4082a42);
        c.degradado(x + h * .12f, y + h * .07f, w - h * .24f, h * .34f, h * .17f, fuerte ? 0x70ffffff : 0x30bff4ff, 0x00ffffff); c.marco(x, y, w, h, h * .28f, Math.max(2, h * .035f), fuerte ? 0xffffe2a0 : 0xff3fa6bc);
        float tam = h * .42f, a = c.medir(txt, tam, true); if (a > w * .9f) tam *= w * .9f / a; c.texto(txt, x + w / 2, y + h * .5f + tam * .35f, tam, fuerte ? 0xff10222c : CREMA, 0, true); zona(id, x, y, w, h);
    }
    private float cx() { return mx + mw / 2; }
    private float anchoCaja() { return Math.min(mw * .86f, u() * 19); }
    private void velo(Pincel c) { c.rect(0, ancha ? 0 : my, W, ancha ? H : H - my, 0, 0x99010a14); }

    private void menu(Pincel c) {
        c.rect(0, ancha ? 0 : my, W, ancha ? H : H - my, 0, 0x40010a14);
        float w = anchoCaja() * .8f, h = u() * 2.5f, x = cx() - w / 2, s = h * 1.2f; String act = p.textoActualizacion(); int n = act == null ? 4 : 5; float y = my + mh * .56f - n * s / 2;
        boton(c, "jugar", "JUGAR", x, y, w, h, true); y += s; boton(c, "records", "RÉCORDS", x, y, w, h, false); y += s; boton(c, "ayuda", "CÓMO SE JUEGA", x, y, w, h, false); y += s; boton(c, "ajustes", "AJUSTES", x, y, w, h, false); y += s;
        if (act != null) boton(c, "actualizar", act, x, y, w, h, false);
        ajusta(c, "versión " + p.version(), cx(), y + (act != null ? s : 0) + u() * .7f, u() * .66f, W, CREMA, 0, false);
    }
    private float caja(Pincel c, String tit, float alto) {
        velo(c); float w = anchoCaja(), x = cx() - w / 2, y = my + Math.max(u() * .4f, (mh - alto) * .42f);
        c.degradado(x, y, w, alto, u() * .6f, 0xf40a3048, 0xf6020e20); c.marco(x, y, w, alto, u() * .6f, Math.max(2, u() * .1f), LATON); ajusta(c, tit, cx(), y + u() * 1.75f, u() * 1.35f, w * .88f, NARANJA, 0, true); return y;
    }
    private void pausa(Pincel c) {
        float h = u() * 2.4f, y = caja(c, "PAUSA", u() * 16.2f) + u() * 2.9f, w = anchoCaja() * .8f, x = cx() - w / 2;
        String[][] b = {{"seguir", "SEGUIR"}, {"ayuda", "CÓMO SE JUEGA"}, {"ajustes", "AJUSTES"}, {"menu", "SALIR AL MENÚ"}}; for (String[] q : b) { boton(c, q[0], q[1], x, y, w, h, q[0].equals("seguir")); y += h * 1.3f; }
    }
    private void fin(Pincel c) {
        float y = caja(c, puesto == 0 ? "¡NUEVO RÉCORD!" : "FIN DEL DESCENSO", u() * 19f), w = anchoCaja(), x = cx() - w / 2;
        ajusta(c, Reglas.miles(r.puntos), cx(), y + u() * 4.3f, u() * 2.2f, w * .86f, CREMA, 0, true); ajusta(c, Reglas.RANGOS[r.rango] + "  ·  " + Reglas.miles(Math.round(r.profundidad())) + " m", cx(), y + u() * 5.7f, u() * .9f, w * .86f, CIAN, 0, false);
        filas(c, x, y + u() * 7.5f, w);
        if (tPantalla > .8) { float h = u() * 2.3f; boton(c, "menu", "MENÚ", x + w * .06f, y + u() * 15.6f, w * .36f, h, false); boton(c, "jugar", "OTRA VEZ", x + w * .46f, y + u() * 15.6f, w * .48f, h, true); }
    }
    private void filas(Pincel c, float x, float y, float w) {
        List<long[]> l = records(); if (l.isEmpty()) { c.texto("Todavía no hay marcas", cx(), y + u() * 2, u() * .9f, GRIS, 0, false); return; }
        for (int i = 0; i < l.size(); i++) { boolean yo = pantalla == Pantalla.FIN && i == puesto; int col = yo ? NARANJA : CREMA; float q = y + i * u() * 1.5f; c.texto((i + 1) + ".", x + w * .07f, q, u() * .9f, GRIS, -1, false); c.texto(Reglas.miles(l.get(i)[0]), x + w * .16f, q, u() * .95f, col, -1, true); ajusta(c, Reglas.RANGOS[(int) l.get(i)[1]], x + w * .94f, q, u() * .68f, w * .34f, CIAN, 1, false); }
    }
    private void tabla(Pincel c) {
        float y = caja(c, "RÉCORDS", u() * 15f), w = anchoCaja(), x = cx() - w / 2; filas(c, x, y + u() * 4, w); boton(c, "volver", "VOLVER", cx() - w * .3f, y + u() * 11.9f, w * .6f, u() * 2.3f, true);
    }
    private void ajustes(Pincel c) {
        float y = caja(c, "AJUSTES", u() * 26.2f) + u() * 2.8f, w = anchoCaja() * .88f, x = cx() - w / 2, h = u() * 2.1f;
        String[][] b = {{"a_musica", "MÚSICA: " + sn(musica)}, {"a_efectos", "EFECTOS: " + sn(efectos)}, {"a_vibra", "VIBRACIÓN: " + sn(vibra)}, {"a_empujones", "EMPUJAR LA MESA: " + sn(empujones)}, {"a_graf", "GRÁFICOS: " + (altos ? "ALTOS" : "BÁSICOS")}, {"a_res", "RESOLUCIÓN: " + p.textoResolucion()}, {"a_hz", "FPS: " + p.textoFps()}, {"a_fps", "MOSTRAR FPS: " + sn(verFps)}, {"volver", "VOLVER"}};
        for (String[] q : b) { boton(c, q[0], q[1], x, y, w, h, q[0].equals("volver")); y += h * 1.2f; }
    }
    private static String sn(boolean b) { return b ? "SÍ" : "NO"; }
    private static final String[] AYUDA = {
        "*PALETAS", "Toca la mitad izquierda o derecha.", "*LANZAR", "Con la bola en el carril, mantén a la derecha", "y suelta. A media fuerza cae en las letras.",
        "*EMPUJAR", "Toca la parte alta de la mesa: izquierda,", "centro o derecha. Si abusas, es falta.", "*INMERSIONES", "Sube la rampa para iniciar una. Las boyas", "cambian cuál te toca. Mira las flechas y", "termina antes de quedarte sin oxígeno.",
        "*TRUCOS", "M-A-R: medusas más valiosas.", "3 boyas: sube el multiplicador del campo.", "3 corales: chorro que salva la bola.", "3 escotillas: multibola con tesoro."};
    private void ayuda(Pincel c) {
        float y0 = caja(c, "CÓMO SE JUEGA", u() * 26.5f), y = y0 + u() * 3.1f, w = anchoCaja(), x = cx() - w * .44f;
        for (String s : AYUDA) { boolean k = s.charAt(0) == '*'; if (k) y += u() * .3f; ajusta(c, k ? s.substring(1) : s, x, y, u() * (k ? .85f : .8f), w * .88f, k ? CIAN : CREMA, -1, k); y += u() * 1.12f; }
        boton(c, "volver", "VOLVER", cx() - w * .3f, y0 + u() * 23.5f, w * .6f, u() * 2.2f, true);
    }
    private void guias(Pincel c) {
        if (!r.esperandoLanzar() || r.multibola()) return;
        float w = mw * .05f, h = mh * .2f, x = ox + mw * .885f, y = oy + mh * .66f;      // medidor de fuerza, junto al carril
        c.rect(x, y, w, h, w / 2, 0xd0041a28); float f = (float) Math.max(0, carga); if (f > 0) c.rect(x, y + h * (1 - f), w, h * f, w / 2, f > .42 && f < .54 ? 0xff48f090 : NARANJA);
        c.rect(x - w * .3f, y + h * .46f, w * 1.6f, h * .012f, 0, 0xff48f090); c.rect(x - w * .3f, y + h * .58f, w * 1.6f, h * .012f, 0, 0xff48f090); c.marco(x, y, w, h, w / 2, Math.max(2, w * .1f), LATON);
    }
}
