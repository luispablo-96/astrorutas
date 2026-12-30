package co.batiscafo.pinball;

import android.content.res.AssetManager;
import android.graphics.*;
import java.io.*;

final class PincelAndroid implements Pincel {
    Canvas c; int w, h;
    private final Bitmap[] img = new Bitmap[4]; private final int[] div = new int[4];
    private final Bitmap[] bolas = new Bitmap[4];
    private final Paint pi = new Paint(Paint.FILTER_BITMAP_FLAG), pf = new Paint(Paint.ANTI_ALIAS_FLAG), pt = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG), pb = new Paint();
    private final PorterDuffXfermode suma = new PorterDuffXfermode(PorterDuff.Mode.ADD);
    private final java.util.HashMap<Integer, ColorFilter> filtros = new java.util.HashMap<>();
    private final Typeface letra, titulo; private final Rect s = new Rect(); private final RectF d = new RectF();

    /** lado: lado menor de la pantalla en px; en pantallas pequeñas se cargan las imágenes a la mitad. */
    PincelAndroid(AssetManager a, int lado) throws IOException {
        String[] n = {"mesa.webp", "parches.webp", "luces.webp", "riel.webp"};
        for (int i = 0; i < 4; i++) img[i] = leer(a, n[i], div[i] = lado < 800 ? 2 : 1, true);
        letra = Typeface.createFromAsset(a, "letra.ttf"); titulo = Typeface.createFromAsset(a, "titulo.ttf");
    }
    static Bitmap leer(AssetManager a, String n, int div, boolean gpu) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false; o.inSampleSize = div; if (gpu && android.os.Build.VERSION.SDK_INT >= 26) o.inPreferredConfig = Bitmap.Config.HARDWARE;   // vive en la GPU: no se copia al dibujar
        try (InputStream i = a.open(n)) { Bitmap b = BitmapFactory.decodeStream(i, null, o); if (b == null) throw new IOException("imagen dañada: " + n); return b; }
    }
    @Override public int ancho() { return w; }
    @Override public int alto() { return h; }
    @Override public void imagen(int k, int sx, int sy, int sw, int sh, float x, float y, float an, float al, float alfa, boolean su, int tinte) {
        int q = div[k]; s.set(sx / q, sy / q, (sx + sw) / q, (sy + sh) / q); d.set(x, y, x + an, y + al);
        pi.setAlpha(Math.round(alfa * 255)); pi.setXfermode(su ? suma : null);
        ColorFilter f = null; if (tinte != -1) { f = filtros.get(tinte); if (f == null) filtros.put(tinte, f = new PorterDuffColorFilter(tinte, PorterDuff.Mode.MULTIPLY)); }
        pi.setColorFilter(f); c.drawBitmap(img[k], s, d, pi);
    }
    @Override public void rect(float x, float y, float an, float al, float r, int color) {
        pf.setStyle(Paint.Style.FILL); pf.setColor(color); if (r <= 0) c.drawRect(x, y, x + an, y + al, pf); else { d.set(x, y, x + an, y + al); c.drawRoundRect(d, r, r, pf); }
    }
    @Override public void marco(float x, float y, float an, float al, float r, float g, int color) {
        pf.setStyle(Paint.Style.STROKE); pf.setStrokeWidth(g); pf.setColor(color); d.set(x + g / 2, y + g / 2, x + an - g / 2, y + al - g / 2); c.drawRoundRect(d, r, r, pf);
    }
    @Override public void texto(String t, float x, float y, float tam, int color, int al, boolean tit) {
        pt.setTypeface(tit ? titulo : letra); pt.setTextSize(tam); pt.setColor(color); pt.setTextAlign(al < 0 ? Paint.Align.LEFT : al == 0 ? Paint.Align.CENTER : Paint.Align.RIGHT); c.drawText(t, x, y, pt);
    }
    @Override public float medir(String t, float tam, boolean tit) { pt.setTypeface(tit ? titulo : letra); pt.setTextSize(tam); return pt.measureText(t); }
    @Override public void bola(int k, int[] px, int n, int x, int y) {
        if (k >= bolas.length) return;
        Bitmap b = bolas[k]; if (b == null || b.getWidth() < n) bolas[k] = b = Bitmap.createBitmap(n + 2, n + 2, Bitmap.Config.ARGB_8888);
        b.setPixels(px, 0, n, 0, 0, n, n); s.set(0, 0, n, n); d.set(x, y, x + n, y + n); c.drawBitmap(b, s, d, pb);
    }
}
