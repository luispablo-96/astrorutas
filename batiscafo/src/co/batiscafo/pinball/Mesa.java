package co.batiscafo.pinball;

import java.io.*;
import java.util.*;

/** Geometría de la mesa, leída de assets/mesa.txt (generado por arte/mesa.py). Unidades: cm. */
public final class Mesa {
    public static final class Seg { public double x1, y1, x2, y2, r; public boolean goma; }
    public static final class Circ { public double x, y, r; }
    public static final class Paleta {
        public double x, y, largo, r1, r2, reposo, arriba;   // radianes
        public double ang, vel;                              // estado
        public boolean pulsada;
    }
    public static final class Sensor { public String id; public double x1, y1, x2, y2; }
    public static final class Escotilla { public double x, y, r, vx, vy; }
    public static final class Luz { public String id; public double x, y, r; public int color; public char forma; }

    public int imgW, imgH;
    public final double[] cam = new double[12];
    public double radio, lanzX, lanzY;
    public final List<Seg> segs = new ArrayList<>(), slings = new ArrayList<>(), abatibles = new ArrayList<>(), blancos = new ArrayList<>();
    public final List<Circ> postes = new ArrayList<>(), medusas = new ArrayList<>();
    public final List<Sensor> sensores = new ArrayList<>();
    public final List<Escotilla> escotillas = new ArrayList<>();
    public final List<Luz> luces = new ArrayList<>();
    public final List<Paleta> paletas = new ArrayList<>();
    public Seg compuerta, boca;
    public double[][] riel;          // x, y, h, s acumulada
    public final Map<String, Integer> indiceLuz = new HashMap<>();

    public static Mesa leer(InputStream in) throws IOException {
        Mesa m = new Mesa();
        List<double[]> riel = new ArrayList<>();
        BufferedReader b = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        for (String l; (l = b.readLine()) != null; ) {
            if (l.isEmpty() || l.charAt(0) == '#') continue;
            String[] t = l.split(" ");
            switch (t[0]) {
                case "imagen": m.imgW = (int) n(t, 1); m.imgH = (int) n(t, 2); break;
                case "camara": for (int i = 0; i < 12; i++) m.cam[i] = n(t, i + 1); break;
                case "bola": m.radio = n(t, 1); break;
                case "lanzador": m.lanzX = n(t, 1); m.lanzY = n(t, 2); break;
                case "seg": { Seg s = seg(t); s.r = n(t, 5); s.goma = t[6].equals("goma"); m.segs.add(s); break; }
                case "poste": case "medusa": {
                    Circ c = new Circ(); c.x = n(t, 1); c.y = n(t, 2); c.r = n(t, 3);
                    (t[0].equals("poste") ? m.postes : m.medusas).add(c); break; }
                case "compuerta": m.compuerta = seg(t); break;
                case "boca": m.boca = seg(t); break;
                case "sling": { Seg s = seg(t); s.r = n(t, 5); m.slings.add(s); break; }
                case "abatible": { Seg s = seg(t); s.r = 0.35; m.abatibles.add(s); break; }
                case "blanco": { Seg s = seg(t); s.r = 0.35; m.blancos.add(s); break; }
                case "sensor": { Sensor s = new Sensor(); s.id = t[1]; s.x1 = n(t, 2); s.y1 = n(t, 3); s.x2 = n(t, 4); s.y2 = n(t, 5); m.sensores.add(s); break; }
                case "escotilla": { Escotilla e = new Escotilla(); e.x = n(t, 1); e.y = n(t, 2); e.r = n(t, 3); e.vx = n(t, 4); e.vy = n(t, 5); m.escotillas.add(e); break; }
                case "riel": riel.add(new double[]{n(t, 1), n(t, 2), n(t, 3), 0}); break;
                case "paleta": {
                    Paleta p = new Paleta(); p.x = n(t, 1); p.y = n(t, 2); p.largo = n(t, 3); p.r1 = n(t, 4); p.r2 = n(t, 5);
                    p.reposo = Math.toRadians(n(t, 6)); p.arriba = Math.toRadians(n(t, 7)); p.ang = p.reposo; m.paletas.add(p); break; }
                case "luz": {
                    Luz z = new Luz(); z.id = t[1]; z.x = n(t, 2); z.y = n(t, 3); z.r = n(t, 4);
                    z.color = 0xff000000 | Integer.parseInt(t[5], 16); z.forma = t[6].charAt(0);
                    m.indiceLuz.put(z.id, m.luces.size()); m.luces.add(z); break; }
                default: throw new IOException("mesa.txt: línea desconocida: " + l);
            }
        }
        if (m.paletas.size() != 2 || m.compuerta == null || m.boca == null || riel.size() < 3) throw new IOException("mesa.txt incompleta");
        m.riel = suavizar(riel);
        return m;
    }
    private static double n(String[] t, int i) { return Double.parseDouble(t[i]); }
    private static Seg seg(String[] t) { Seg s = new Seg(); s.x1 = n(t, 1); s.y1 = n(t, 2); s.x2 = n(t, 3); s.y2 = n(t, 4); return s; }

    /** Catmull-Rom con longitud de arco acumulada. */
    static double[][] suavizar(List<double[]> p) {
        List<double[]> o = new ArrayList<>();
        int n = p.size();
        for (int i = 0; i < n - 1; i++) {
            double[] a = p.get(Math.max(0, i - 1)), b = p.get(i), c = p.get(i + 1), d = p.get(Math.min(n - 1, i + 2));
            for (int k = 0; k < 16; k++) {
                double t = k / 16.0; double[] q = new double[4];
                for (int j = 0; j < 3; j++)
                    q[j] = 0.5 * (2 * b[j] + (c[j] - a[j]) * t + (2 * a[j] - 5 * b[j] + 4 * c[j] - d[j]) * t * t + (3 * b[j] - a[j] - 3 * c[j] + d[j]) * t * t * t);
                o.add(q);
            }
        }
        o.add(p.get(n - 1).clone());
        for (int i = 1; i < o.size(); i++) {
            double[] a = o.get(i - 1), b = o.get(i);
            b[3] = a[3] + Math.sqrt(sq(b[0] - a[0]) + sq(b[1] - a[1]) + sq(b[2] - a[2]));
        }
        return o.toArray(new double[0][]);
    }
    static double sq(double v) { return v * v; }

    /** Proyecta (x, y, h) a píxeles del render; o[2] = profundidad en cm. */
    public void proyectar(double x, double y, double h, double[] o) {
        double[] c = cam; double Y = -y;
        double w = c[8] * x + c[9] * Y + c[10] * h + c[11];
        o[0] = (c[0] * x + c[1] * Y + c[2] * h + c[3]) / w;
        o[1] = (c[4] * x + c[5] * Y + c[6] * h + c[7]) / w;
        o[2] = w;
    }
    /** Píxeles del render por cm a la profundidad w. */
    public double escala(double w) { return (c0() / w); }
    private double c0() { return cam[0]; }
}
