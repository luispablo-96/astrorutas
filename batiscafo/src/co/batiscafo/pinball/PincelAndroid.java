package co.batiscafo.pinball;

import android.content.res.AssetManager;
import android.graphics.*;
import java.io.*;

final class PincelAndroid implements Pincel {
    Canvas c; int w, h;
    private final Bitmap[] img = new Bitmap[HOJAS.length]; private final int[] div = new int[HOJAS.length];
    private final Bitmap[] bolas = new Bitmap[4];
    private final Paint pi = new Paint(Paint.FILTER_BITMAP_FLAG), pf = new Paint(Paint.ANTI_ALIAS_FLAG), pt = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG), pb = new Paint();
    private final PorterDuffXfermode suma = new PorterDuffXfermode(PorterDuff.Mode.ADD);
    private final java.util.HashMap<Integer, ColorFilter> filtros = new java.util.HashMap<>();
    private final Typeface letra, titulo; private final Rect s = new Rect(); private final RectF d = new RectF();

    /** lado: lado menor de la pantalla en px; en pantallas pequeñas se cargan las imágenes a la mitad. */
    PincelAndroid(AssetManager a, int lado) throws IOException {
        for (int i = 0; i < HOJAS.length; i++) img[i] = leer(a, HOJAS[i] + ".webp", div[i] = lado < 800 ? 2 : 1, true);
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
    private final java.util.HashMap<Long, Shader> tonos = new java.util.HashMap<>();
    @Override public void degradado(float x, float y, float an, float al, float r, int c1, int c2) {
        long k = ((long) c1 * 31 + c2) * 1000003L ^ (long) (y * 8) << 32 ^ (long) (al * 8); Shader g = tonos.get(k);
        if (g == null) { if (tonos.size() > 200) tonos.clear(); tonos.put(k, g = new LinearGradient(0, y, 0, y + al, c1, c2, Shader.TileMode.CLAMP)); }
        pf.setStyle(Paint.Style.FILL); pf.setColor(0xff000000); pf.setShader(g); d.set(x, y, x + an, y + al); if (r <= 0) c.drawRect(d, pf); else c.drawRoundRect(d, r, r, pf); pf.setShader(null);
    }
    private final Paint pc = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private BitmapShader sc; private final Matrix mc = new Matrix(); private int deQuien = -1;
    @Override public void cartel(int k, float x, float y, float an, float al, float r) {
        if (deQuien != k) { sc = new BitmapShader(img[k], Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); pc.setShader(sc); deQuien = k; }
        float e = Math.max(an / img[k].getWidth(), al / img[k].getHeight()); mc.setScale(e, e); mc.postTranslate(x + (an - img[k].getWidth() * e) / 2, y + (al - img[k].getHeight() * e) / 2); sc.setLocalMatrix(mc);
        d.set(x, y, x + an, y + al); c.drawRoundRect(d, r, r, pc);
    }
    private final Paint pa = new Paint(Paint.FILTER_BITMAP_FLAG); private BitmapShader sa; private final Matrix ma = new Matrix();
    private final Path pab = new Path(); private float[] deBorde;
    @Override public void repetir(int k, float[] b, float lado, float dx, float dy, float alfa, int tinte) {
        if (sa == null) { sa = new BitmapShader(img[k], Shader.TileMode.REPEAT, Shader.TileMode.REPEAT); pa.setShader(sa); pa.setXfermode(suma); }      // siempre la misma imagen
        if (deBorde != b) { deBorde = b; pab.rewind(); pab.moveTo(b[0], b[1]); for (int i = 2; i < b.length; i += 2) pab.lineTo(b[i], b[i + 1]); pab.close(); }
        float e = lado / img[k].getWidth(); ma.setScale(e, e); ma.postTranslate(dx % lado, dy % lado); sa.setLocalMatrix(ma);
        ColorFilter f = filtros.get(tinte); if (f == null) filtros.put(tinte, f = new PorterDuffColorFilter(tinte, PorterDuff.Mode.MULTIPLY)); pa.setColorFilter(f); pa.setAlpha(Math.round(alfa * 255)); c.drawPath(pab, pa);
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
