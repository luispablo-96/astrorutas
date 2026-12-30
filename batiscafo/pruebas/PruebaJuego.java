import co.batiscafo.pinball.*;
import java.io.*;
import java.util.*;

/** Pruebas de física y reglas sin Android: java -cp <clases> PruebaJuego assets/mesa.txt [partidas] */
public class PruebaJuego {
    static Mesa mesa(String r) throws Exception { try (InputStream i = new FileInputStream(r)) { return Mesa.leer(i); } }
    static void exige(boolean c, String m) { if (!c) throw new AssertionError(m); }
    static class Nada implements Reglas.Salida {
        boolean fin; Map<String, Integer> n = new TreeMap<>();
        public void sonido(String id, double v, double x) { n.merge(id, 1, Integer::sum); }
        public void mensaje(String a, String b, double s) { exige(a != null && b != null, "mensaje nulo"); }
        public void destello(String l) { } public void vibrar(int ms) { } public void finDeJuego() { fin = true; }
    }
    /** Jugador automático simple con reflejos imperfectos. */
    static double jugar(Mesa m, Reglas r, Nada s, Random az, double fps, double tope) {
        double t = 0, dt = 1 / fps; double[] hasta = new double[2]; double carga = -1;
        while (!s.fin && t < tope) {
            for (int i = 0; i < 2; i++) {
                Mesa.Paleta p = m.paletas.get(i); boolean ya = false;
                for (Fisica.Bola b : r.f.bolas) if (b.estado == 0 && b.vy > -10) {
                    double dx = (b.x - p.x) * (i == 0 ? 1 : -1), ty = p.y + b.vy * -0.03;
                    if (dx > 1.5 + az.nextDouble() * 3 && dx < 9.4 && b.y > ty - 3.4 + dx * .45 - (b.vy > 90 ? 1.5 : 0) && b.y < 90) ya = true;
                }
                if (ya && t > hasta[i] + 0.12) { r.paleta(i, true); hasta[i] = t + 0.16; }
                else if (t > hasta[i]) r.paleta(i, false);
            }
            if (r.esperandoLanzar()) { if (carga < 0) carga = t + .5; else if (t > carga) { r.lanzar(az.nextDouble()); carga = -1; } }
            r.avanzar(dt); r.vigilarLanzamiento(); r.girar(dt); t += dt;
            for (Fisica.Bola b : r.f.bolas) exige(b.x > 0.5 && b.x < 53.5 && b.y > 0.5 && b.y < 98, "bola fuera de la mesa " + b.x + "," + b.y);
        }
        return t;
    }
    public static void main(String[] a) throws Exception {
        Mesa m = mesa(a[0]); int N = a.length > 1 ? Integer.parseInt(a[1]) : 60;
        // 1) mismo resultado a 60 y 144 cuadros por segundo
        double[][] fin = new double[2][];
        for (int k = 0; k < 2; k++) { Reglas r = new Reglas(mesa(a[0]), new Nada(), 1); r.empezar(); r.lanzar(.6); double t = 0, dt = k == 0 ? 1 / 60.0 : 1 / 144.0;
            while (r.f.tiempo < 1.9995) { double falta = 2 - r.f.tiempo; r.f.avanzar(Math.min(dt, falta)); }
            Fisica.Bola b = r.f.bolas.get(0); fin[k] = new double[]{b.x, b.y}; }
        System.out.printf("60 fps %.4f,%.4f | 144 fps %.4f,%.4f%n", fin[0][0], fin[0][1], fin[1][0], fin[1][1]);
        exige(Math.hypot(fin[0][0] - fin[1][0], fin[0][1] - fin[1][1]) < 0.35, "la física depende de los fps");
        // 2) lanzador: potencia -> destino
        for (int c = 0; c <= 10; c++) { Nada s = new Nada(); Reglas r = new Reglas(mesa(a[0]), s, 1); r.empezar(); r.lanzar(c / 10.0);
            double my = 99; for (int i = 0; i < 2500 && r.f.bolas.size() > 0; i++) { r.f.avanzar(.001); my = Math.min(my, r.f.bolas.get(0).y); }
            Fisica.Bola b = r.f.bolas.get(0); System.out.printf("lanza %.1f: ymin %.1f letras %s molinete %.1f fin %.1f,%.1f%n", c / 10.0, my, s.n.get("letra"), r.giros, b.x, b.y); }
        // 3) partidas completas
        double tt = 0; long[] p = new long[N]; Map<String, Integer> tot = new TreeMap<>(); int rmax = 0; long ini = System.nanoTime();
        for (int k = 0; k < N; k++) { Nada s = new Nada(); Reglas r = new Reglas(mesa(a[0]), s, k); r.empezar(); double t = jugar(r.m, r, s, new Random(k), k % 2 == 0 ? 60 : 144, 3000);
            exige(s.fin, "partida " + k + " no termina"); tt += t; p[k] = r.puntos; rmax = Math.max(rmax, r.rango); for (Map.Entry<String, Integer> e : s.n.entrySet()) tot.merge(e.getKey(), e.getValue(), Integer::sum); }
        Arrays.sort(p); System.out.printf("%d partidas, media %.0f s, puntos p10 %d mediana %d p90 %d, rango máx %d, %.1f s de cálculo%n", N, tt / N, p[N / 10], p[N / 2], p[N * 9 / 10], rmax, (System.nanoTime() - ini) / 1e9);
        for (Map.Entry<String, Integer> e : tot.entrySet()) System.out.printf("%s=%.1f ", e.getKey(), e.getValue() / (double) N); System.out.println("\nBIEN");
    }
}
