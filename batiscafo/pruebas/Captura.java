import co.batiscafo.pinball.*;
import java.awt.*; import java.awt.geom.*; import java.awt.image.*; import java.io.*; import java.util.*; import java.util.List; import javax.imageio.ImageIO;

/** Dibuja el juego en una imagen, sin Android. java Captura <assets> <carpeta con PNG> <salida> <ancho> <alto> <escena> */
public class Captura {
    static class P2D implements Pincel {
        final BufferedImage im; final Graphics2D g; final BufferedImage[] hoja = new BufferedImage[HOJAS.length]; final Font le, ti;
        P2D(String as, String png, int w, int h) throws Exception {
            im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB); g = im.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            for (int i = 0; i < HOJAS.length; i++) hoja[i] = ImageIO.read(new File(png, HOJAS[i] + ".png"));
            le = Font.createFont(0, new File(as, "letra.ttf")); ti = Font.createFont(0, new File(as, "titulo.ttf"));
        }
        public int ancho() { return im.getWidth(); } public int alto() { return im.getHeight(); }
        public void imagen(int k, int sx, int sy, int sw, int sh, float x, float y, float w, float h, float al, boolean su, int ti) {
            int X = Math.round(x), Y = Math.round(y), W = Math.max(1, Math.round(w)), H = Math.max(1, Math.round(h)); BufferedImage r = hoja[k].getSubimage(sx, sy, sw, sh);
            if (!su && ti == -1) { g.setComposite(AlphaComposite.getInstance(3, al)); g.drawImage(r, X, Y, W, H, null); g.setComposite(AlphaComposite.SrcOver); return; }
            BufferedImage t = new BufferedImage(W, H, 2); Graphics2D q = t.createGraphics(); q.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); q.drawImage(r, 0, 0, W, H, null);
            for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) { int a = X + i, b = Y + j; if (a < 0 || b < 0 || a >= im.getWidth() || b >= im.getHeight()) continue; int c = t.getRGB(i, j), d = im.getRGB(a, b), o = 0; for (int s = 0; s < 24; s += 8) o |= Math.min(255, (int) ((d >> s & 255) + (c >> s & 255) * al * (ti >> s & 255) / 255)) << s; im.setRGB(a, b, o); }
        }
        public void rect(float x, float y, float w, float h, float r, int c) { g.setColor(new Color(c, true)); g.fill(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r)); }
        public void degradado(float x, float y, float w, float h, float r, int a, int b) { g.setPaint(new GradientPaint(0, y, new Color(a, true), 0, y + h, new Color(b, true))); g.fill(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r)); }
        public void cartel(int k, float x, float y, float w, float h, float r) { float e = Math.max(w / hoja[k].getWidth(), h / hoja[k].getHeight()); float aw = hoja[k].getWidth() * e, ah = hoja[k].getHeight() * e; g.setPaint(new TexturePaint(hoja[k], new Rectangle2D.Float(x + (w - aw) / 2, y + (h - ah) / 2, aw, ah))); g.fill(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r)); }
        public void repetir(int k, float[] b, float lado, float dx, float dy, float al, int ti) { BufferedImage r = hoja[k]; int n = r.getWidth(); Path2D p = new Path2D.Float(); p.moveTo(b[0], b[1]); for (int i = 2; i < b.length; i += 2) p.lineTo(b[i], b[i + 1]); p.closePath(); Rectangle q = p.getBounds();
            for (int j = Math.max(0, q.y); j < q.y + q.height && j < im.getHeight(); j++) for (int i = Math.max(0, q.x); i < q.x + q.width && i < im.getWidth(); i++) { if (!p.contains(i + .5, j + .5)) continue; int c = r.getRGB(Math.floorMod((int) ((i - dx) * n / lado), n), Math.floorMod((int) ((j - dy) * n / lado), n)), d = im.getRGB(i, j), o = 0; for (int s = 0; s < 24; s += 8) o |= Math.min(255, (int) ((d >> s & 255) + (c >> s & 255) * al * (ti >> s & 255) / 255)) << s; im.setRGB(i, j, o); } }
        public void marco(float x, float y, float w, float h, float r, float gr, int c) { g.setColor(new Color(c, true)); g.setStroke(new BasicStroke(gr)); g.draw(new RoundRectangle2D.Float(x + gr / 2, y + gr / 2, w - gr, h - gr, 2 * r, 2 * r)); }
        public void texto(String s, float x, float y, float t, int c, int al, boolean tit) { Font f = (tit ? ti : le).deriveFont(t); if (f.canDisplayUpTo(s) >= 0) throw new RuntimeException("la fuente no tiene: " + s); float w = medir(s, t, tit); g.setFont(f); g.setColor(new Color(c, true)); g.drawString(s, x - (al < 0 ? 0 : al == 0 ? w / 2 : w), y); }
        public float medir(String s, float t, boolean tit) { return (float) (tit ? ti : le).deriveFont(t).getStringBounds(s, g.getFontRenderContext()).getWidth(); }
        public void bola(int k, int[] px, int n, int x, int y) { BufferedImage b = new BufferedImage(n, n, 2); b.setRGB(0, 0, n, n, px, 0, n); g.drawImage(b, x, y, null); }
    }
    static class Falsa implements Plataforma { Map<String, String> m = new HashMap<>(); Set<String> son = new TreeSet<>(); String act = "BUSCAR ACTUALIZACIÓN";
        public void toca(String i, float v, float l) { son.add(i); if (!new File(AS, "son/" + i + ".ogg").exists()) throw new RuntimeException("no existe el sonido " + i); } public void musica(String n, boolean s) { } public void vibrar(int ms) { }
        public int lee(String c, int d) { return m.containsKey(c) ? Integer.parseInt(m.get(c)) : d; } public void guarda(String c, int v) { m.put(c, "" + v); } public String leeTexto(String c) { return m.get(c); } public void guardaTexto(String c, String v) { m.put(c, v); }
        public String textoActualizacion() { return act; } public void pulsaActualizar() { } public String textoResolucion() { return "MÁXIMA 1440×3168"; } public void cambiaResolucion() { } public String textoFps() { return "MÁXIMO 144"; } public void cambiaFps() { } public String version() { return "1.3"; } public String motivoLimite() { return "AHORRO DE BATERÍA ACTIVO: EL EQUIPO LIMITA A 60 HZ"; } public String infoPantalla() { return "144 de 144 Hz  ·  2.1 ms"; } }
    static String AS;
    static Juego nuevo(P2D c, Falsa f, String png) throws Exception {
        Mesa m; try (InputStream i = new FileInputStream(AS + "/mesa.txt")) { m = Mesa.leer(i); } Atlas a; try (InputStream i = new FileInputStream(AS + "/atlas.txt")) { a = Atlas.leer(i); }
        BufferedImage b = c.hoja[0]; int w = b.getWidth(), h = b.getHeight(); BufferedImage z = ImageIO.read(new File(AS, "alturas.png")); byte[] al = new byte[z.getWidth() * z.getHeight()]; Raster r = z.getRaster(); for (int j = 0; j < z.getHeight(); j++) for (int i = 0; i < z.getWidth(); i++) al[j * z.getWidth() + i] = (byte) r.getSample(i, j, 0);
        return new Juego(m, a, new BolaCromada(m, b.getRGB(0, 0, w, h, null, 0, w), w, h, al, z.getWidth(), z.getHeight()), f, 5);
    }
    static void pulsa(Juego j, P2D c, float x, float y) { j.abajo(9, x, y); j.arriba(9, x, y); j.avanzar(.016); j.dibujar(c); }
    static Fisica.Bola pon(Juego j, double x, double y, double h, int est) { Fisica.Bola b = j.r.f.nueva(x, y); b.h = h; b.estado = est; return b; }
    public static void main(String[] a) throws Exception {
        AS = a[0]; P2D c = new P2D(AS, a[1], Integer.parseInt(a[3]), Integer.parseInt(a[4])); Falsa f = new Falsa(); if (a.length > 6) f.m.put("fps", "1"); f.m.put("records", "4120500:3;988000:1;320150:0"); Juego j = nuevo(c, f, a[1]); j.avanzar(.016); j.dibujar(c);
        switch (a[5]) {
            case "menu": for (int i = 0; i < 90; i++) j.avanzar(.016); break;
            case "limite": j.tecla("LANZAR", true); for (int i = 0; i < 300; i++) j.avanzar(.016); break;
            case "inicio": j.tecla("LANZAR", true); j.avanzar(.4); j.tecla("LANZAR", true); for (int i = 0; i < 38; i++) j.avanzar(.016); break;
            case "accion": j.tecla("LANZAR", true); j.avanzar(.1); j.r.f.bolas.clear(); j.r.puntos = 1284750; j.r.rango = 3; j.r.multi = 2; j.r.tMulti = 30; j.r.elegida = 9; j.r.oxigeno = 61; j.r.trio = 1; j.r.letra[0] = true; j.r.f.abatido[1] = true; j.r.nivelMedusas = 1; j.r.tMedusas = 50;
                for (int i = 0; i < 40; i++) { j.r.f.bolas.clear(); pon(j, 30, 57, 0, 2); j.avanzar(.016); } j.r.f.bolas.clear(); j.r.paleta(0, true); j.avanzar(.05); pon(j, 27, 25.6, 0, 0); j.destello("MEDUSA2"); j.r.puntos += 1000; for (int i = 0; i < 5; i++) j.avanzar(.016); j.r.f.bolas.clear();
                pon(j, 26.8, 25.2, 0, 0); pon(j, 25, 80, 0, 0); pon(j, 16, 47, 5, 1); break;
            case "fin": j.tecla("LANZAR", true); j.r.puntos = 5412300; j.r.rango = 4; j.r.hechas = 1; j.finDeJuego(); for (int i = 0; i < 70; i++) j.avanzar(.016); break;
            case "ayuda": case "ajustes": case "records": case "pausa": {
                String id = a[5]; if (id.equals("pausa")) { j.tecla("LANZAR", true); j.avanzar(.1); j.pausar(); } else { java.lang.reflect.Method q = Juego.class.getDeclaredMethod("pulsa", String.class); q.setAccessible(true); q.invoke(j, id); } for (int i = 0; i < 30; i++) j.avanzar(.016); break; }
            default: throw new IllegalArgumentException(a[5]);
        }
        j.dibujar(c); ImageIO.write(c.im, "png", new File(a[2]));
    }
}
