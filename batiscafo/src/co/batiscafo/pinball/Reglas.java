package co.batiscafo.pinball;

import java.util.*;

/** Reglas de Batiscafo: puntos, inmersiones (misiones), rangos, multiplicadores y bolas. */
public final class Reglas implements Fisica.Oyente {
    public interface Salida {
        void sonido(String id, double volumen, double x);
        void mensaje(String a, String b, double segundos);
        void destello(String luz);
        void vibrar(int ms);
        void finDeJuego();
    }
    public static final class Inmersion {
        public final String nombre; public final String[] evento; public final int[] meta; public final int oxigeno, puntos;
        Inmersion(String n, int ox, int pts, Object... pasos) {
            nombre = n; oxigeno = ox; puntos = pts; evento = new String[pasos.length / 2]; meta = new int[pasos.length / 2];
            for (int i = 0; i < evento.length; i++) { evento[i] = (String) pasos[2 * i]; meta[i] = (Integer) pasos[2 * i + 1]; }
        }
    }
    public static final Inmersion[] INMERSIONES = {
        new Inmersion("PRIMER DESCENSO", 80, 40000, "MEDUSA", 8),
        new Inmersion("COSECHA DE PLANCTON", 80, 45000, "ABATIBLE", 3),
        new Inmersion("PRUEBA DE HÉLICE", 80, 45000, "MOLINETE", 12),
        new Inmersion("MAPA DEL ARRECIFE", 80, 60000, "BLANCO", 4),
        new Inmersion("CORRIENTE FRÍA", 90, 75000, "ESCOTILLA", 1, "RAMPA", 1),
        new Inmersion("SONAR A LA DERIVA", 90, 80000, "ORBITA", 1, "MEDUSA", 10),
        new Inmersion("RESCATE DEL PECIO", 90, 100000, "BANCO", 1, "RAMPA", 1),
        new Inmersion("JARDÍN DE MEDUSAS", 90, 110000, "MEDUSA", 25),
        new Inmersion("CHIMENEA VOLCÁNICA", 100, 130000, "RAMPA", 2, "BLANCO", 3),
        new Inmersion("EL CALAMAR GIGANTE", 100, 160000, "ORBITA", 1, "ESCOTILLA", 1, "RAMPA", 1),
        new Inmersion("CABLE SUBMARINO", 100, 180000, "LETRA", 4, "MOLINETE", 20),
        new Inmersion("LA FOSA SIN FONDO", 120, 500000, "RAMPA", 2, "ORBITA", 2, "BANCO", 1),
    };
    public static final String[] RANGOS = {"GRUMETE", "MARINERO", "BUZO", "TIMONEL", "MAQUINISTA", "CONTRAMAESTRE", "PILOTO DE FOSA", "COMANDANTE", "LEYENDA ABISAL"};
    static final int[] NECESITA = {1, 2, 2, 2, 3, 3, 3, 3};   // inmersiones para subir desde cada rango
    public static final int[] MULTI = {1, 2, 3, 5, 10};

    public final Mesa m; public final Fisica f; private final Salida s;
    public long puntos, bono, jackpot = 25000;
    public int bola, bolasTotales = 3, extra;
    public int multi, nivelMedusas, rango, hechas, trio, candidata, elegida = -1, paso, cuenta;
    public double oxigeno, tMulti, tMedusas, tSalva;
    public final boolean[] letra = new boolean[3], blanco = new boolean[3];
    public int tiro;                 // letra que parpadea en el lanzamiento
    public boolean tiroVivo, activa; // activa: la partida está en curso
    public int salvadas;
    private double tilt, tMolinete = -9, tBanco, tFin = -1;
    private double tSola; private int porLanzar; private double tLanzar;
    private final List<double[]> capturas = new ArrayList<>();     // hora, escotilla de salida
    private final List<Fisica.Bola> capturadas = new ArrayList<>();
    private final Random az;

    public Reglas(Mesa m, Salida s, long semilla) { this.m = m; this.s = s; az = new Random(semilla); f = new Fisica(m, this); }

    // ------------------------------------------------------------------ partida
    public void empezar() {
        puntos = 0; bola = 0; extra = 0; multi = nivelMedusas = rango = hechas = trio = 0; candidata = 0; elegida = -1; jackpot = 25000;
        Arrays.fill(letra, false); Arrays.fill(blanco, false); Arrays.fill(f.abatido, false);
        f.bolas.clear(); capturas.clear(); capturadas.clear(); porLanzar = 0; tFin = -1; tilt = 0; tBanco = 0; f.falta = false; activa = true;
        siguiente();
    }
    private void siguiente() {
        boolean repetida = extra > 0 && bola > 0;
        if (repetida) extra--; else bola++;
        if (bola > bolasTotales) { activa = false; s.finDeJuego(); return; }
        bono = 0; f.falta = false; tilt = 0; salvadas = 0; tSalva = 0; f.chorro[0] = true; f.chorro[1] = false;
        multi = 0; tMulti = 0; tiro = az.nextInt(3); tiroVivo = true;
        f.nueva(m.lanzX, m.lanzY);
        s.mensaje(repetida ? "BOLA EXTRA" : "BOLA " + bola, "SUELTA EL LANZADOR", 3);
    }
    /** c en 0..1. Devuelve false si no hay bola en el lanzador. */
    public boolean lanzar(double c) {
        boolean ok = false;
        for (Fisica.Bola b : f.bolas) if (enLanzador(b)) { b.vy = -(95 + 120 * Math.max(0.05, Math.min(1, c))); ok = true; }
        if (ok) { s.sonido("lanza", 0.5 + c / 2, 51); s.vibrar(20); }
        return ok;
    }
    public boolean enLanzador(Fisica.Bola b) { return b.enCarril(m) && b.y > m.lanzY - 1.5 && Math.abs(b.vy) < 8; }
    public boolean esperandoLanzar() {
        for (Fisica.Bola b : f.bolas) if (enLanzador(b)) return true;
        return false;
    }
    public int enJuego() { return f.bolas.size() + porLanzar; }
    public boolean multibola() { return enJuego() > 1; }

    /** Botón de paleta: además corre las letras encendidas. */
    public void paleta(int i, boolean abajo) {
        Mesa.Paleta p = m.paletas.get(i);
        if (p.pulsada == abajo) return;
        p.pulsada = abajo;
        if (f.falta || !activa) return;
        s.sonido(abajo ? "paleta" : "paleta_baja", abajo ? 0.8 : 0.4, i == 0 ? 15 : 34);
        if (abajo) {
            boolean[] l = letra; boolean t;
            if (i == 0) { t = l[0]; l[0] = l[1]; l[1] = l[2]; l[2] = t; } else { t = l[2]; l[2] = l[1]; l[1] = l[0]; l[0] = t; }
        }
    }
    public void empujar(double dx, double dy) {
        if (!activa || f.falta) return;
        f.empujar(dx, dy); s.sonido("empuje", 0.7, 24); s.vibrar(25); tilt += 1;
        if (tilt > 3.2) {
            f.falta = true; tSalva = 0; elegida = -1; for (Mesa.Paleta p : m.paletas) p.pulsada = false;
            s.sonido("falta", 1, 24); s.mensaje("¡FALTA!", "SACUDISTE DEMASIADO", 4);
        } else if (tilt > 2.2) { s.sonido("aviso", 0.8, 24); s.mensaje("CUIDADO", "UN EMPUJE MÁS ES FALTA", 2); }
    }

    // ------------------------------------------------------------------ tiempo
    public double avanzar(double dt) {
        double resto = f.avanzar(dt);
        if (!activa) return resto;
        tilt = Math.max(0, tilt - dt * 0.45);
        boolean jugando = false;
        for (Fisica.Bola b : f.bolas) if (!b.enCarril(m) && b.estado != Fisica.QUIETA) jugando = true;
        if (jugando) {
            if (tSalva > 0) tSalva -= dt;
            if (tMulti > 0 && (tMulti -= dt) <= 0 && multi > 0) { multi--; tMulti = multi > 0 ? 30 : 0; s.mensaje("CAMPO ×" + MULTI[multi], "EL MULTIPLICADOR BAJA", 1.6); }
            if (tMedusas > 0 && (tMedusas -= dt) <= 0 && nivelMedusas > 0) { nivelMedusas--; tMedusas = nivelMedusas > 0 ? 40 : 0; }
            if (elegida >= 0) {
                double antes = oxigeno; oxigeno -= dt;
                if (oxigeno <= 10 && Math.ceil(antes) != Math.ceil(oxigeno) && oxigeno > 0) s.sonido("sonar", 0.6, 24);
                if (oxigeno <= 0) { elegida = -1; s.sonido("pierde", 0.7, 24); s.mensaje("SIN OXÍGENO", "INMERSIÓN ABORTADA", 3); }
            }
        }
        if (tBanco > 0 && (tBanco -= dt) <= 0) { Arrays.fill(f.abatido, false); s.sonido("banco_sube", 0.7, 12); }
        for (int i = capturas.size() - 1; i >= 0; i--) if ((capturas.get(i)[0] -= dt) <= 0) {
            int e = (int) capturas.get(i)[1]; f.soltar(capturadas.get(i), e); capturas.remove(i); capturadas.remove(i);
            s.sonido("expulsa", 0.9, m.escotillas.get(e).x); s.destello("CORRIENTE" + e);
        }
        if (porLanzar > 0 && (tLanzar -= dt) <= 0) {
            boolean libre = true; for (Fisica.Bola b : f.bolas) if (b.enCarril(m) && b.y > 40) libre = false;
            if (libre) { Fisica.Bola b = f.nueva(m.lanzX, m.lanzY); b.vy = -(190 + az.nextInt(25)); porLanzar--; tLanzar = 0.9; s.sonido("lanza", 0.9, 51); }
        }
        // si la bola del lanzador espera mientras hay otras en juego, sale sola
        if (jugando && f.bolas.size() > 1 && esperandoLanzar()) { if ((tSola += dt) > .7) { tSola = 0; lanzar(.85); } } else tSola = 0;
        if (tFin > 0 && (tFin -= dt) <= 0) { tFin = -1; siguiente(); }
        return resto;
    }

    // ------------------------------------------------------------------ puntos
    private long suma(long p) { if (f.falta) return 0; long t = p * MULTI[multi]; puntos += t; bono += p / 20; return t; }
    private static String n(long v) { StringBuilder b = new StringBuilder(Long.toString(v)); for (int i = b.length() - 3; i > (v < 0 ? 1 : 0); i -= 3) b.insert(i, '.'); return b.toString(); }
    public static String miles(long v) { return n(v); }

    private void evento(String e) {
        if (f.falta || elegida < 0) return;
        Inmersion q = INMERSIONES[elegida];
        if (!q.evento[paso].equals(e)) return;
        cuenta++;
        if (cuenta >= q.meta[paso]) {
            cuenta = 0; paso++;
            if (paso >= q.evento.length) { completa(q); return; }
            s.sonido("paso", 0.9, 24); s.mensaje(q.nombre, objetivo(), 2.5);
        }
    }
    public String objetivo() {
        if (elegida < 0) return "";
        Inmersion q = INMERSIONES[elegida]; int r = q.meta[paso] - cuenta;
        switch (q.evento[paso]) {
            case "MEDUSA": return "GOLPEA MEDUSAS: " + r;
            case "ABATIBLE": return "DERRIBA CORALES: " + r;
            case "MOLINETE": return "GIRA LA HÉLICE: " + r;
            case "BLANCO": return "TOCA LAS BOYAS: " + r;
            case "ESCOTILLA": return "ENTRA A UNA ESCOTILLA: " + r;
            case "RAMPA": return "SUBE POR LA RAMPA: " + r;
            case "ORBITA": return "RECORRE LA ÓRBITA: " + r;
            case "BANCO": return "DERRIBA LOS 3 CORALES";
            case "LETRA": return "PASA POR LAS LETRAS: " + r;
            default: throw new IllegalStateException(q.evento[paso]);
        }
    }
    /** Evento que pide la inmersión actual, o null. */
    public String pide() { return elegida < 0 ? null : INMERSIONES[elegida].evento[paso]; }

    private void completa(Inmersion q) {
        long g = suma(q.puntos); int era = elegida; elegida = -1; hechas++; s.vibrar(60);
        if (rango < NECESITA.length && hechas >= NECESITA[rango]) {
            rango++; hechas = 0; f.chorro[0] = f.chorro[1] = true;
            if (rango % 2 == 0) { extra++; s.mensaje("ASCENSO: " + RANGOS[rango], "GANAS UNA BOLA EXTRA", 4); }
            else s.mensaje("ASCENSO: " + RANGOS[rango], "+" + n(g), 4);
            s.sonido("ascenso", 1, 24);
        } else { s.sonido("logro", 1, 24); s.mensaje("INMERSIÓN CUMPLIDA", "+" + n(g), 3.5); }
        if (era == INMERSIONES.length - 1) multibolas(2);
        candidata = opcion(az.nextInt(3));
    }
    private int opcion(int i) { return Math.min(INMERSIONES.length - 3, rango + (rango > 4 ? 1 : 0)) + i; }
    private void multibolas(int k) {
        int cabe = Math.min(k, 3 - enJuego()); if (cabe <= 0) return;
        porLanzar += cabe; tLanzar = 1.2; tSalva = Math.max(tSalva, 15);
        s.sonido("multibola", 1, 24); s.mensaje("¡MULTIBOLA!", "LA RAMPA PAGA EL TESORO", 4);
    }
    public double profundidad() {
        double t = rango >= NECESITA.length ? 1 : (double) hechas / NECESITA[rango];
        return Math.min(10935, 10935.0 / 8 * (rango + (rango >= 8 ? 0 : t)));
    }

    // ------------------------------------------------------------------ Oyente de la física
    @Override public void golpe(String t, int i, double v, double x) {
        double vol = Math.min(1, v / 160);
        switch (t) {
            case "medusa":
                suma(new int[]{500, 1000, 1500, 2500}[nivelMedusas]); jackpot += 100; s.sonido("medusa" + i, 0.9, x); s.destello("MEDUSA" + i); s.vibrar(8); evento("MEDUSA"); break;
            case "sling": suma(150); s.sonido("sling", 0.8, x); s.destello("SLING" + i); s.vibrar(8); break;
            case "abatible": {
                suma(2000); s.sonido("coral", 0.9, x); s.destello("ABATIBLE" + i); evento("ABATIBLE");
                boolean todos = true; for (boolean a : f.abatido) todos &= a;
                if (todos) { long g = suma(15000); tBanco = 1.2; f.chorro[f.chorro[0] ? 1 : 0] = true; s.sonido("paso", 0.8, x); s.mensaje("BANCO DE CORAL", "CHORRO LISTO  +" + n(g), 2); evento("BANCO"); }
                break; }
            case "blanco": {
                suma(2000); s.sonido("boya", 0.9, x); s.destello("BLANCO" + i); blanco[i] = true;
                if (elegida < 0) { candidata = opcion(i); s.mensaje(INMERSIONES[candidata].nombre, "SUBE LA RAMPA PARA INICIAR", 2.5); }
                evento("BLANCO");
                if (blanco[0] && blanco[1] && blanco[2]) {
                    Arrays.fill(blanco, false); if (multi < 4) multi++; tMulti = 45; s.sonido("multi", 0.9, x); s.mensaje("CAMPO ×" + MULTI[multi], "TODO VALE MÁS", 2.5);
                }
                break; }
            case "boca": s.sonido("riel", Math.max(0.3, vol), x); break;
            case "chorro": f.chorro[i] = false; s.sonido("chorro", 1, x); s.vibrar(30); s.mensaje("¡CHORRO!", "TE SALVASTE", 1.8); break;
            case "paleta": s.sonido("toque", vol * 0.6, x); break;
            case "goma": s.sonido("goma", vol * 0.6, x); break;
            case "bolas": s.sonido("bolas", vol, x); break;
            case "pared": s.sonido("pared", vol * 0.55, x); break;
            default: throw new IllegalStateException(t);
        }
    }
    @Override public void sensor(String id, Fisica.Bola b) {
        switch (id) {
            case "LETRA0": case "LETRA1": case "LETRA2": {
                int i = id.charAt(5) - '0'; suma(1500); s.sonido("letra", 0.8, b.x); s.destello(id); evento("LETRA");
                if (tiroVivo) {
                    if (i == tiro) { long g = suma(25000); s.sonido("logro", 0.9, b.x); s.mensaje("TIRO DE PRECISIÓN", "+" + n(g), 2.5); }
                    tiroVivo = false;
                }
                letra[i] = true;
                if (letra[0] && letra[1] && letra[2]) {
                    Arrays.fill(letra, false); long g = suma(10000); if (nivelMedusas < 3) nivelMedusas++; tMedusas = 60;
                    s.sonido("multi", 0.8, b.x); s.mensaje("MEDUSAS NIVEL " + (nivelMedusas + 1), "+" + n(g), 2.5);
                }
                break; }
            case "MOLINETE":
                if (b.vy < 0) { tMolinete = f.tiempo; tiroVivo = false; }
                giros = Math.max(giros, Math.abs(b.vy) / 9); break;
            case "ORBITA":
                if (b.vx > 0 && f.tiempo - tMolinete < 2) { tMolinete = -9; long g = suma(5000); s.sonido("orbita", 0.8, b.x); s.destello("F_ORBITA"); s.mensaje("ÓRBITA", "+" + n(g), 1.3); evento("ORBITA"); }
                break;
            case "FUERA_I": case "FUERA_D": suma(3000); s.sonido("carril", 0.6, b.x); break;
            case "DENTRO_I": case "DENTRO_D":
                suma(1000); s.sonido("carril", 0.7, b.x); s.destello(id);
                if (elegida >= 0) { oxigeno = Math.min(INMERSIONES[elegida].oxigeno, oxigeno + 10); s.mensaje("OXÍGENO +10 s", objetivo(), 1.4); }
                break;
            default: throw new IllegalStateException(id);
        }
    }
    /** Giros pendientes de la hélice y su ángulo; los consume girar(). */
    public double giros, anguloHelice;
    public void girar(double dt) {
        if (giros <= 0) return;
        double v = 2 + giros * 1.6, a = anguloHelice; anguloHelice += v * dt; giros = Math.max(0, giros - v * dt);
        for (int k = (int) a; k < (int) anguloHelice; k++) { suma(250); s.sonido("molinete", 0.6, 3); evento("MOLINETE"); }
        if (giros == 0) anguloHelice = Math.rint(anguloHelice);
    }

    @Override public void capturada(int e, Fisica.Bola b) {
        long g = suma(5000); s.sonido("atrapa", 0.9, b.x); s.destello("CORRIENTE" + e); s.vibrar(20);
        capturas.add(new double[]{1.1, 1 - e}); capturadas.add(b); jackpot += 2500;
        if (!multibola()) {
            trio++;
            if (trio >= 3) { trio = 0; multibolas(2); }
            else s.mensaje("CORRIENTE SUBMARINA", (3 - trio) + (trio == 2 ? " MÁS Y HAY MULTIBOLA" : " MÁS PARA MULTIBOLA"), 2);
        } else s.mensaje("CORRIENTE SUBMARINA", "+" + n(g), 1.5);
        evento("ESCOTILLA");
    }
    @Override public void enRampa(boolean completa, Fisica.Bola b) {
        if (!completa) return;
        s.sonido("cae", 0.6, b.x); s.destello("F_RAMPA");
        if (multibola()) { long g = suma(jackpot); s.sonido("tesoro", 1, b.x); s.mensaje("¡TESORO!", "+" + n(g), 3); jackpot = 25000; evento("RAMPA"); return; }
        long g = suma(7500);
        if (elegida < 0) {
            elegida = candidata; paso = cuenta = 0; oxigeno = INMERSIONES[elegida].oxigeno;
            s.sonido("inmersion", 1, 24); s.mensaje(INMERSIONES[elegida].nombre, objetivo(), 3.5);
        } else { s.mensaje("RAMPA", "+" + n(g), 1.3); evento("RAMPA"); }
    }
    @Override public void drenada(Fisica.Bola b) {
        if (!activa) return;
        if (tSalva > 0 && !f.falta) {
            porLanzar++; tLanzar = Math.max(tLanzar, 0.8); s.sonido("salvada", 0.9, 24); s.mensaje("BOLA A SALVO", "SIGUE JUGANDO", 2); return;
        }
        if (enJuego() > 0) { s.sonido("drena", 0.5, b.x); return; }
        s.sonido("drena", 1, b.x); s.vibrar(80);
        if (f.falta) { s.mensaje("BOLA PERDIDA", "SIN BONO POR FALTA", 2.4); }
        else { long g = bono * (rango + 1); puntos += g; s.mensaje("BONO " + n(bono) + " ×" + (rango + 1), "+" + n(g), 2.6); }
        elegida = -1; giros = 0; tFin = 2.8;
    }
    /** La bola salió del carril al campo: arranca el salvavidas de bola (una vez por bola). */
    public void vigilarLanzamiento() {
        if (salvadas != 0 || !activa) return;
        for (Fisica.Bola b : f.bolas) if (b.estado == Fisica.LIBRE && b.y < 26) { salvadas = 1; tSalva = 14; }
    }
}
