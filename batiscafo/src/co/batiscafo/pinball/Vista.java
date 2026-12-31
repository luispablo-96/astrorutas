package co.batiscafo.pinball;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.os.*;
import android.util.Log;
import android.view.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Superficie propia con su hilo de dibujo, sincronizada con cada refresco de la pantalla (60, 90, 120, 144 Hz...).
 * Pide la frecuencia con Surface.setFrameRate: sin eso, Android 15 deja muchos juegos en 60 Hz.
 * Todo lo que toca a Juego ocurre en este hilo.
 */
final class Vista extends SurfaceView implements SurfaceHolder.Callback, Choreographer.FrameCallback {
    volatile Juego juego; PincelAndroid pincel; volatile float hercios = 60; private int lado;     // lado menor pedido; 0 = resolución máxima del equipo
    private final HandlerThread hilo = new HandlerThread("dibujo", android.os.Process.THREAD_PRIORITY_DISPLAY); private final Handler h;
    private boolean lista, activa, corre; private volatile int ancho, alto; private long antes; volatile double msDibujo, msTrabajo; Runnable alCambiar;
    private Ritmo ritmo; private int insistencias, cuenta; private double suma;

    Vista(Context c) { super(c); setFocusable(true); setKeepScreenOn(true); hilo.start(); h = new Handler(hilo.getLooper()); getHolder().setFormat(PixelFormat.RGBX_8888); getHolder().addCallback(this); }

    /** Ejecuta en el hilo de dibujo, donde vive el juego. */
    void hacer(Runnable r) { h.post(r); }
    void activar(boolean si) { h.post(() -> { activa = si; arrancar(); }); }
    void cerrar() { h.post(() -> { activa = false; hilo.quit(); }); try { hilo.join(1500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    private void arrancar() { if (corre || !activa || !lista || juego == null) return; corre = true; antes = 0; insistencias = cuenta = 0; suma = 0; Choreographer.getInstance().postFrameCallback(this); }

    /** Dibuja a menos resolución y deja que la pantalla amplíe. 0 = máxima. (Hilo de interfaz.) */
    void resolucion(int l) { lado = l; aplicarTamano(getWidth(), getHeight()); }
    private void aplicarTamano(int w, int al) {
        if (w <= 0 || al <= 0) return;
        int m = Math.min(w, al);
        if (lado <= 0 || lado >= m) getHolder().setSizeFromLayout(); else getHolder().setFixedSize(Math.round(w * (float) lado / m), Math.round(al * (float) lado / m));
    }
    @Override protected void onSizeChanged(int w, int al, int w0, int al0) { super.onSizeChanged(w, al, w0, al0); post(() -> aplicarTamano(getWidth(), getHeight())); }
    float escala() { return getWidth() > 0 && ancho > 0 ? (float) ancho / getWidth() : 1; }

    @Override public void surfaceCreated(SurfaceHolder s) { }
    @Override public void surfaceChanged(SurfaceHolder s, int f, int w, int al) {
        pedirFrecuencia(); h.post(() -> { ancho = w; alto = al; lista = true; if (alCambiar != null) alCambiar.run(); arrancar(); });
    }
    @Override public void surfaceDestroyed(SurfaceHolder s) {      // no volver hasta que el hilo suelte la superficie
        CountDownLatch c = new CountDownLatch(1); if (!h.post(() -> { lista = false; c.countDown(); })) return;
        try { c.await(2, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
    void pedirFrecuencia() {
        if (Build.VERSION.SDK_INT >= 35) setRequestedFrameRate(hercios);
        frecuencia(hercios);
    }
    private void frecuencia(float hercios) {
        Surface s = getHolder().getSurface(); if (s == null || !s.isValid()) return;
        if (Build.VERSION.SDK_INT >= 31) s.setFrameRate(hercios, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT, Surface.CHANGE_FRAME_RATE_ALWAYS);
        else if (Build.VERSION.SDK_INT >= 30) s.setFrameRate(hercios, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);
    }

    @Override public void doFrame(long t) {
        if (!activa || !lista || juego == null) { corre = false; return; }
        Choreographer.getInstance().postFrameCallback(this);
        if (antes != 0 && t - antes < .75e9 / hercios) return;      // se eligieron menos FPS y la pantalla no bajó: se saltan refrescos
        double dt = antes == 0 ? 0 : Math.max(0, (t - antes) / 1e9); antes = t; long ini = System.nanoTime();
        insistir(dt); juego.avanzar(dt); long pausa;
        Surface s = getHolder().getSurface(); if (!s.isValid()) return;
        SurfaceHolder sh = getHolder(); boolean nuevo = Build.VERSION.SDK_INT >= 26; Canvas c; long ini1 = System.nanoTime(), trabajo = 0;      // el holder impide que la superficie cambie a medio dibujar
        try { c = nuevo ? sh.lockHardwareCanvas() : s.lockHardwareCanvas(); } catch (IllegalStateException | IllegalArgumentException e) { Log.w("Batiscafo", "superficie ocupada: " + e); return; }
        if (c == null) return;
        pausa = System.nanoTime() - ini1;
        try { pincel.c = c; pincel.w = ancho; pincel.h = alto; juego.dibujar(pincel); trabajo = System.nanoTime() - ini - pausa; } finally { if (nuevo) sh.unlockCanvasAndPost(c); else s.unlockCanvasAndPost(c); }
        long total = System.nanoTime() - ini; msDibujo += (total / 1e6 - msDibujo) * .05; msTrabajo += (trabajo / 1e6 - msTrabajo) * .05;      // total incluye esperas de la pantalla
        if (Build.VERSION.SDK_INT >= 31) { if (ritmo == null) ritmo = new Ritmo(getContext()); ritmo.informar(trabajo, total, hercios); }
    }
    /** Si el equipo sigue por debajo de lo pedido, vuelve a pedirlo unas pocas veces: algunos sistemas olvidan la primera petición. */
    private void insistir(double dt) {
        if (dt <= 0 || dt > .25) return;
        suma += dt; cuenta++; if (suma < 3) return;
        double fps = cuenta / suma; suma = 0; cuenta = 0;
        if (fps > hercios * .9 || insistencias >= 4) return;
        insistencias++; post(() -> { frecuencia(0); postDelayed(this::pedirFrecuencia, 120); });
    }

    /** Avisa a Android cuánto tarda cada cuadro y cuánto puede tardar, para que no baje la velocidad del procesador (Android 12+). */
    @android.annotation.TargetApi(31) private static final class Ritmo {
        private PerformanceHintManager.Session s; private long meta;
        Ritmo(Context c) {
            try { PerformanceHintManager m = c.getSystemService(PerformanceHintManager.class); if (m != null) s = m.createHintSession(new int[]{android.os.Process.myTid()}, meta = 8_000_000); }
            catch (RuntimeException e) { Log.w("Batiscafo", "sin sesión de rendimiento: " + e); }
        }
        void informar(long trabajo, long total, float hz) {      // las esperas no cuentan como exceso de trabajo: calentarían el equipo sin motivo
            if (s == null || total <= 0) return;
            try { long m = (long) (.8e9 / hz); if (m != meta) s.updateTargetWorkDuration(meta = m); s.reportActualWorkDuration(Math.max(trabajo, Math.min(total, meta))); }
            catch (RuntimeException e) { Log.w("Batiscafo", "sesión de rendimiento cerrada: " + e); s = null; }
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int i = e.getActionIndex(), id = e.getPointerId(i), a = e.getActionMasked(); float k = escala(), x = e.getX(i) * k, y = e.getY(i) * k;
        if (a == MotionEvent.ACTION_UP) performClick();
        if (a == MotionEvent.ACTION_MOVE) return true;
        h.post(() -> {
            if (juego == null) return;
            switch (a) {
                case MotionEvent.ACTION_DOWN: case MotionEvent.ACTION_POINTER_DOWN: juego.abajo(id, x, y); break;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_POINTER_UP: juego.arriba(id, x, y); break;
                case MotionEvent.ACTION_CANCEL: juego.soltarTodo(); break;
                default: break;
            }
        });
        return true;
    }
    @Override public boolean performClick() { return super.performClick(); }
}
