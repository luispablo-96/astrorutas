package co.batiscafo.pinball;

/** Sombrea la bola de acero píxel a píxel: refleja la mesa y se esconde detrás de los objetos altos. */
public final class BolaCromada {
    private static final int EW = 162, EH = 291;            // reflejo de la mesa vista desde arriba (3 px por cm)
    private final int[] entorno = new int[EW * EH], lejos;
    private final byte[] alturas; private final int aw, ah;
    private final Mesa m; private final double ce, se;
    private int[] px = new int[0];
    public int n, x0, y0;                                   // resultado: lado y esquina en pantalla

    /** mesaPx: imagen de la mesa (mw*mh, cualquier tamaño); alt: alturas 0..255 = 0..6 cm. */
    public BolaCromada(Mesa m, int[] mesaPx, int mw, int mh, byte[] alt, int aw, int ah) {
        this.m = m; alturas = alt; this.aw = aw; this.ah = ah;
        double[] o = new double[3];
        for (int j = 0; j < EH; j++) for (int i = 0; i < EW; i++) {
            m.proyectar((i + .5) / 3, (j + .5) / 3, 0, o);
            int u = Math.max(0, Math.min(mw - 1, (int) (o[0] * mw / m.imgW))), v = Math.max(0, Math.min(mh - 1, (int) (o[1] * mh / m.imgH)));
            entorno[j * EW + i] = mesaPx[v * mw + u];
        }
        lejos = borroso(entorno, 9);                         // lo que está lejos se refleja difuso: sin parpadeo de píxeles
        ce = -m.cam[9]; se = -m.cam[10];                    // cámara: adelante = (0, cos, -sen) en (x, -y, h)
        if (Math.abs(ce * ce + se * se - 1) > 0.01) throw new IllegalStateException("cámara no normalizada");
    }

    /** esc: píxeles de pantalla por píxel de render; (ox, oy): esquina de la mesa en pantalla. */
    public int[] pintar(double bx, double by, double bh, double esc, double ox, double oy, boolean sombra) {
        double[] o = new double[3]; double R = m.radio, z = bh + R;
        m.proyectar(bx, by, z, o);
        double rp = R * m.cam[0] / o[2] * esc, cx = ox + o[0] * esc, cy = oy + o[1] * esc;
        n = (int) Math.ceil(rp * (sombra ? 3 : 2)) + 3; x0 = (int) Math.floor(cx - rp - 1); y0 = (int) Math.floor(cy - rp - 1);
        if (px.length < n * n) px = new int[n * n];
        double up1 = Math.abs(se), up2 = Math.abs(ce);      // arriba de la cámara = (0, sen, cos); hacia la cámara = (0, -cos, sen)
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            int k = j * n + i; px[k] = 0;
            double nx = (x0 + i + .5 - cx) / rp, ny = -(y0 + j + .5 - cy) / rp, d2 = nx * nx + ny * ny, d = Math.sqrt(d2), a = (1 - d) * rp + .5;
            double os = 0;                                  // sombra sobre el tablero, no sobre los objetos altos
            if (sombra && a < 1) {
                double q = Math.hypot(nx - .42, ny + .5) / 1.45; if (q < 1) os = Math.pow(1 - q * q, 1.4) * .88;
                if (os > 0 && altura(i, j, esc, ox, oy) > .5) os = 0;
            }
            if (a <= 0) { if (os > 0) px[k] = (int) (os * 255) << 24 | 0x00050e; continue; }
            double nz = d2 < 1 ? Math.sqrt(1 - d2) : 0;
            double alto = z + (ny * up2 + nz * up1) * R;
            if (altura(i, j, esc, ox, oy) > alto + .08) continue;
            double rx = 2 * nz * nx, ru = 2 * nz * ny, rb = 2 * nz * nz - 1;
            double rY = ru * up1 - rb * up2, rh = ru * up2 + rb * up1;
            double r, g, b;
            double cielo = brillo(rh, -.22, .1), pr = 0, pg = 0, pb = 0; r = g = b = 0;
            if (cielo < 1) {
                double t = z / Math.max(.05, -rh); int ex = (int) ((bx + rx * t) * 3), ey = (int) ((by - rY * t) * 3);
                double f = 1 / (1 + t * .035);
                if (ex < 0 || ey < 0 || ex >= EW || ey >= EH) { r = 40; g = 66; b = 88; }
                else { int c = (t > 4.5 ? lejos : entorno)[ey * EW + ex]; r = (c >> 16 & 255) * f * 1.5 + 26; g = (c >> 8 & 255) * f * 1.45 + 32; b = (c & 255) * f * 1.4 + 38; }
                pr = r; pg = g; pb = b;
            }
            if (cielo > 0) {
                double q = Math.max(0, Math.min(1, rh)); r = 112 + 118 * q; g = 142 + 100 * q; b = 164 + 88 * q;
                double l1 = rx * -.42 + rY * .45 + rh * .79, l2 = rx * .5 + rY * -.1 + rh * .86;     // dos focos
                double s1 = brillo(l1, .93, .965), s2 = brillo(l2, .955, .98) * .55;
                r += 220 * s1 + 120 * s2; g += 205 * s1 + 170 * s2; b += 180 * s1 + 190 * s2;
            }
            r = r * cielo + pr * (1 - cielo); g = g * cielo + pg * (1 - cielo); b = b * cielo + pb * (1 - cielo);
            double som = .66 + .34 * Math.min(1, nz * 1.7); r *= som; g *= som; b *= som;
            double al = Math.min(1, a), to = al + os * (1 - al); al /= to;
            px[k] = (int) (to * 255) << 24 | c(r * al) << 16 | c(g * al) << 8 | c(b * al);
        }
        return px;
    }
    private double altura(int i, int j, double esc, double ox, double oy) {
        int u = (int) ((x0 + i + .5 - ox) / esc * aw / m.imgW), v = (int) ((y0 + j + .5 - oy) / esc * ah / m.imgH);
        return u >= 0 && v >= 0 && u < aw && v < ah ? (alturas[v * aw + u] & 255) * 6.0 / 255 : 0;
    }
    private static int[] borroso(int[] s, int R) {
        int[] o = new int[s.length];
        for (int j = 0; j < EH; j++) for (int i = 0; i < EW; i++) {
            int r = 0, g = 0, b = 0, k = 0;
            for (int y = Math.max(0, j - R); y <= Math.min(EH - 1, j + R); y += 2) for (int x = Math.max(0, i - R); x <= Math.min(EW - 1, i + R); x += 2) { int c = s[y * EW + x]; r += c >> 16 & 255; g += c >> 8 & 255; b += c & 255; k++; }
            o[j * EW + i] = r / k << 16 | g / k << 8 | b / k;
        }
        return o;
    }
    private static double brillo(double v, double a, double b) { double t = (v - a) / (b - a); return t <= 0 ? 0 : t >= 1 ? 1 : t * t * (3 - 2 * t); }
    private static int c(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int) v; }
}
