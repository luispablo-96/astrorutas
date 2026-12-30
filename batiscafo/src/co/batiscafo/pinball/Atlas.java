package co.batiscafo.pinball;

import java.io.*;
import java.util.*;

/** Recortes de las hojas de imágenes (assets/atlas.txt). */
public final class Atlas {
    public static final class Pieza { public int img, sx, sy, w, h, dx, dy; }
    private final Map<String, Pieza> p = new HashMap<>();
    public static Atlas leer(InputStream in) throws IOException {
        Atlas a = new Atlas(); BufferedReader b = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        for (String l; (l = b.readLine()) != null; ) {
            if (l.isEmpty()) continue;
            String[] t = l.split(" "); Pieza q = new Pieza();
            q.img = t[1].equals("parches") ? Pincel.PARCHES : t[1].equals("luces") ? Pincel.LUCES : Pincel.RIEL;
            q.sx = Integer.parseInt(t[2]); q.sy = Integer.parseInt(t[3]); q.w = Integer.parseInt(t[4]); q.h = Integer.parseInt(t[5]); q.dx = Integer.parseInt(t[6]); q.dy = Integer.parseInt(t[7]);
            a.p.put(t[0], q);
        }
        return a;
    }
    public Pieza de(String n) { Pieza q = p.get(n); if (q == null) throw new IllegalStateException("falta en atlas: " + n); return q; }
}
