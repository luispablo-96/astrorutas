import co.batiscafo.pinball.*;
import java.io.*;
import java.util.*;
/** Abanico de tiros: qué alcanza cada paleta según el instante en que se dispara. */
public class Tiros {
    public static void main(String[] a) throws Exception {
        for (int lado = 0; lado < 2; lado++) { StringBuilder o = new StringBuilder(); Map<String,Integer> c = new TreeMap<>();
            for (int ms = 0; ms < 1400; ms += 4) {
                Mesa m; try (InputStream i = new FileInputStream(a[0])) { m = Mesa.leer(i); }
                final String[] r = {null}; final double[] vm = {0};
                Fisica f = new Fisica(m, new Fisica.Oyente() {
                    public void golpe(String t, int i, double v, double x) { if (r[0] == null && !t.equals("paleta") && !t.equals("goma") && !t.equals("pared")) r[0] = t + i; }
                    public void sensor(String id, Fisica.Bola b) { if (r[0] == null && b.vy < 0 && !id.startsWith("DENTRO") && !id.startsWith("FUERA")) r[0] = id; }
                    public void capturada(int e, Fisica.Bola b) { if (r[0] == null) r[0] = "escotilla" + e; }
                    public void drenada(Fisica.Bola b) { if (r[0] == null) r[0] = "-"; } public void enRampa(boolean k, Fisica.Bola b) { if (r[0].startsWith("boca")) r[0] = k ? "RAMPA" : "rampa-corta"; } });
                Fisica.Bola b = f.nueva(lado == 0 ? 6.9 : 42.1, 72); 
                Mesa.Paleta p = m.paletas.get(lado); double px = 0; boolean dio = false;
                for (int k = 0; k < 4000 && f.bolas.size() > 0; k++) { if (k == ms) p.pulsada = true; if (k == ms + 250) p.pulsada = false; if (k == ms) px = b.x; f.avanzar(.001); if (k > ms && k < ms + 200) vm[0] = Math.max(vm[0], -b.vy); }
                String q = r[0] == null ? "nada" : r[0]; c.merge(q, 1, Integer::sum);
                if (ms % 20 == 0) o.append(String.format("%d:x%.1f v%.0f %s | ", ms, px, vm[0], q));
            }
            System.out.println("PALETA " + lado + "\n" + o + "\n" + c);
        } } }
