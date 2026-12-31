package co.batiscafo.pinball;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.util.Log;
import android.view.*;
import java.io.*;

public final class Principal extends Activity implements Plataforma {
    private Vista vista; private volatile SonidoAndroid sonido; private Actualizador act; private Vibrator vib; private SharedPreferences datos; private String version = "?";
    private volatile boolean visible; private volatile float maximo = 60; private volatile int tope = 60;
    // sonido, música y vibración van en su propio hilo para no robarle tiempo al dibujo
    private final HandlerThread hiloEfectos = new HandlerThread("efectos", android.os.Process.THREAD_PRIORITY_AUDIO); private Handler efectos;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); hiloEfectos.start(); efectos = new Handler(hiloEfectos.getLooper()); datos = getSharedPreferences("batiscafo", MODE_PRIVATE); vib = (Vibrator) getSystemService(VIBRATOR_SERVICE); act = new Actualizador(this); setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { Log.w("Batiscafo", e); }
        if (Build.VERSION.SDK_INT >= 28) { WindowManager.LayoutParams p = getWindow().getAttributes(); p.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30 ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; getWindow().setAttributes(p); }
        vista = new Vista(this); setContentView(vista); pantallaCompleta(); maximaFrecuencia(); vista.resolucion(datos.getInt("lado", 0)); vista.alCambiar = () -> runOnUiThread(this::margenes);
        vista.setOnApplyWindowInsetsListener((v, i) -> { margenes(); return i; });
        new Thread(this::cargar, "carga").start();
    }
    private void cargar() {
        try {
            Mesa m; Atlas at; try (InputStream i = getAssets().open("mesa.txt")) { m = Mesa.leer(i); } try (InputStream i = getAssets().open("atlas.txt")) { at = Atlas.leer(i); }
            Point t = new Point(); getWindowManager().getDefaultDisplay().getRealSize(t); PincelAndroid p = new PincelAndroid(getAssets(), Math.min(t.x, t.y));
            Bitmap c = PincelAndroid.leer(getAssets(), "mesa.webp", 4, false); int w = c.getWidth(), h = c.getHeight(); int[] px = new int[w * h]; c.getPixels(px, 0, w, 0, 0, w, h); c.recycle();
            Bitmap z = PincelAndroid.leer(getAssets(), "alturas.png", 1, false); int aw = z.getWidth(), ah = z.getHeight(); int[] q = new int[aw * ah]; z.getPixels(q, 0, aw, 0, 0, aw, ah); z.recycle(); byte[] alt = new byte[q.length]; for (int i = 0; i < q.length; i++) alt[i] = (byte) (q[i] & 255);
            SonidoAndroid s = new SonidoAndroid(this); BolaCromada bola = new BolaCromada(m, px, w, h, alt, aw, ah);
            runOnUiThread(() -> { if (isDestroyed()) { s.cerrar(); return; } sonido = s; efectos.post(() -> s.visible(visible));
                vista.hacer(() -> { vista.pincel = p; vista.juego = new Juego(m, at, bola, this, System.nanoTime()); }); margenes(); vista.activar(visible); });
        } catch (IOException e) { throw new RuntimeException("El APK está incompleto", e); }
    }
    /** Modos de la pantalla con la resolución que el usuario tiene en el sistema, uno por frecuencia, de mayor a menor. */
    @SuppressWarnings("deprecation") private java.util.List<Display.Mode> modos() {
        Display d = getWindowManager().getDefaultDisplay(); Display.Mode a = d.getMode(); java.util.TreeMap<Integer, Display.Mode> t = new java.util.TreeMap<>(java.util.Collections.reverseOrder()); t.put(Math.round(a.getRefreshRate()), a);
        for (Display.Mode m : d.getSupportedModes()) if (m.getPhysicalWidth() == a.getPhysicalWidth() && m.getPhysicalHeight() == a.getPhysicalHeight() && m.getRefreshRate() > 47) t.put(Math.round(m.getRefreshRate()), m);
        return new java.util.ArrayList<>(t.values());
    }
    /** FPS que se pueden elegir, de mayor a menor: los de la pantalla y, si solo ofrece rápidos, la mitad del máximo. */
    private java.util.List<Integer> opciones() {
        java.util.List<Integer> l = new java.util.ArrayList<>(); for (Display.Mode m : modos()) l.add(Math.round(m.getRefreshRate()));
        int mitad = l.get(0) / 2; if (mitad >= 45 && l.get(l.size() - 1) > mitad + 1) l.add(mitad); return l;
    }
    /** FPS elegidos en Ajustes si este equipo los tiene; si no, el máximo. */
    private int elegidos() { java.util.List<Integer> l = opciones(); int e = datos.getInt("hz", 0); return l.contains(e) ? e : l.get(0); }
    /** Pide a Android la frecuencia elegida (de fábrica, la máxima de este equipo). */
    private void maximaFrecuencia() {
        java.util.List<Display.Mode> l = modos(); int e = elegidos(); Display.Mode modo = l.get(0); float hz = e; tope = Math.round(modo.getRefreshRate());
        for (Display.Mode m : l) if (Math.round(m.getRefreshRate()) == e) { modo = m; hz = m.getRefreshRate(); }
        WindowManager.LayoutParams p = getWindow().getAttributes(); p.preferredDisplayModeId = modo.getModeId(); getWindow().setAttributes(p);
        if (Build.VERSION.SDK_INT >= 35) getWindow().setFrameRatePowerSavingsBalanced(false);
        maximo = vista.hercios = hz; vista.pedirFrecuencia(); avisos = 0; pedirXiaomi.run();
        Log.i("Batiscafo", "pantalla " + modo.getPhysicalWidth() + "x" + modo.getPhysicalHeight() + ": pide " + hz + " de " + opciones());
    }
    private static final boolean XIAOMI = java.util.Arrays.asList("xiaomi", "redmi", "poco").contains(Build.MANUFACTURER.toLowerCase(java.util.Locale.ROOT));
    private final Handler reloj = new Handler(Looper.getMainLooper()); private int avisos;
    /**
     * HyperOS y MIUI dejan en 60 Hz los juegos que no conocen y no hacen caso a las peticiones normales de Android. Su servicio de energía
     * acepta una frecuencia por aplicación con este mensaje. No está documentado por Xiaomi: si no lo atiende, no pasa nada.
     * Solo se pide para este juego, con los FPS elegidos en Ajustes, y no con el ahorro de batería puesto.
     */
    private final Runnable pedirXiaomi = new Runnable() {
        @Override public void run() {
            reloj.removeCallbacks(this); if (!XIAOMI || !visible) return;
            PowerManager e = (PowerManager) getSystemService(POWER_SERVICE);
            if (e == null || !e.isPowerSaveMode()) try {
                sendBroadcast(new Intent("com.xiaomi.joyose.OVERRIDE_GAME_FRESHRATE").setPackage("com.miui.powerkeeper").putExtra("override_pkg_name", getPackageName()).putExtra("override_freshrate", Math.round(maximo)));
                if (avisos < 3) reloj.postDelayed(vista::pedirFrecuencia, 400);
            } catch (RuntimeException x) { Log.w("Batiscafo", "el servicio de energía no aceptó la frecuencia: " + x); return; }
            reloj.postDelayed(this, avisos++ < 3 ? 2000 : 30000);      // el servicio lo olvida al reiniciarse
        }
    };
    @Override public String textoFps() { int e = elegidos(); return (e == opciones().get(0) ? "MÁXIMO " : "") + e; }
    @Override public void cambiaFps() {
        java.util.List<Integer> l = opciones(); int i = (l.indexOf(elegidos()) + 1) % l.size();
        datos.edit().putInt("hz", i == 0 ? 0 : l.get(i)).apply(); runOnUiThread(this::maximaFrecuencia);
    }
    private void margenes() {
        WindowInsets i = vista.getRootWindowInsets(); int a = 0, b = 0;
        if (i != null && Build.VERSION.SDK_INT >= 28 && i.getDisplayCutout() != null) { a = i.getDisplayCutout().getSafeInsetTop(); b = i.getDisplayCutout().getSafeInsetBottom(); }
        final int x = a, y = b; vista.hacer(() -> { if (vista.juego != null) vista.juego.margenes(x * vista.escala(), y * vista.escala()); });
    }
    @SuppressWarnings("deprecation") private void pantallaCompleta() {
        if (Build.VERSION.SDK_INT >= 30) { getWindow().setDecorFitsSystemWindows(false); WindowInsetsController c = vista.getWindowInsetsController(); if (c != null) { c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); c.hide(WindowInsets.Type.systemBars()); } }
        else vista.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) pantallaCompleta(); else pausar(); }
    private void pausar() { vista.hacer(() -> { if (vista.juego != null) vista.juego.pausar(); }); }
    @Override protected void onResume() { super.onResume(); visible = true; maximaFrecuencia(); efectos.post(() -> { if (sonido != null) sonido.visible(true); }); vista.activar(true); act.buscar(false); }
    @Override protected void onPause() { visible = false; reloj.removeCallbacksAndMessages(null); pausar(); efectos.post(() -> { if (sonido != null) sonido.visible(false); }); vista.activar(false); super.onPause(); }
    @Override protected void onDestroy() { if (Actualizador.vivo == act) Actualizador.vivo = null; vista.cerrar(); efectos.post(() -> { if (sonido != null) sonido.cerrar(); sonido = null; hiloEfectos.quit(); }); super.onDestroy(); }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { vista.hacer(() -> { if (vista.juego == null || !vista.juego.atras()) runOnUiThread(this::finish); }); }

    private static String accion(int k) {
        switch (k) {
            case KeyEvent.KEYCODE_Z: case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_BUTTON_L1: case KeyEvent.KEYCODE_SHIFT_LEFT: return "IZQ";
            case KeyEvent.KEYCODE_SLASH: case KeyEvent.KEYCODE_MINUS: case KeyEvent.KEYCODE_M: case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_BUTTON_R1: case KeyEvent.KEYCODE_SHIFT_RIGHT: return "DER";
            case KeyEvent.KEYCODE_SPACE: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_BUTTON_A: return "LANZAR";
            case KeyEvent.KEYCODE_X: case KeyEvent.KEYCODE_BUTTON_X: return "EMPUJA_D"; case KeyEvent.KEYCODE_PERIOD: case KeyEvent.KEYCODE_BUTTON_B: return "EMPUJA_I"; case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_BUTTON_Y: return "EMPUJA_A";
            default: return null;
        }
    }
    @Override public boolean onKeyDown(int k, KeyEvent e) { String a = accion(k); if (a == null || vista.juego == null) return super.onKeyDown(k, e); if (e.getRepeatCount() == 0) vista.hacer(() -> vista.juego.tecla(a, true)); return true; }
    @Override public boolean onKeyUp(int k, KeyEvent e) { String a = accion(k); if (a == null || vista.juego == null) return super.onKeyUp(k, e); vista.hacer(() -> vista.juego.tecla(a, false)); return true; }

    // ---- Plataforma
    @Override public void toca(String id, float v, float l) { efectos.post(() -> { if (sonido != null) sonido.toca(id, v, l); }); }
    @Override public void musica(String n, boolean s) { efectos.post(() -> { if (sonido != null) sonido.musica(n, s); }); }
    @SuppressWarnings("deprecation") @Override public void vibrar(int ms) { efectos.post(() -> { if (vib == null || !vib.hasVibrator()) return; if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)); else vib.vibrate(ms); }); }
    @Override public int lee(String c, int d) { return datos.getInt(c, d); }
    @Override public void guarda(String c, int v) { datos.edit().putInt(c, v).apply(); }
    @Override public String leeTexto(String c) { return datos.getString(c, null); }
    @Override public void guardaTexto(String c, String v) { datos.edit().putString(c, v).apply(); }
    @Override public String textoActualizacion() { return act.texto(); }
    @Override public void pulsaActualizar() { act.pulsar(); }
    @SuppressWarnings("deprecation") @Override public String infoPantalla() {
        return Math.round(getWindowManager().getDefaultDisplay().getRefreshRate()) + " de " + tope + " Hz  ·  " + String.format(java.util.Locale.ROOT, "%.1f de %.1f", vista.msTrabajo, vista.msDibujo) + " ms";
    }
    /** Por qué la pantalla va a menos hercios de los que puede, o null si va al máximo. */
    @SuppressWarnings("deprecation") @Override public String motivoLimite() {
        Display d = getWindowManager().getDefaultDisplay(); float mia = d.getRefreshRate(), real = d.getMode().getRefreshRate(); if (Math.round(maximo) <= 60 || mia > maximo - 3) return null;
        PowerManager e = (PowerManager) getSystemService(POWER_SERVICE); int hz = Math.round(mia);
        if (e != null && e.isPowerSaveMode()) return "AHORRO DE BATERÍA ACTIVO: EL EQUIPO LIMITA A " + hz + " HZ";
        if (e != null && Build.VERSION.SDK_INT >= 29 && e.getCurrentThermalStatus() >= PowerManager.THERMAL_STATUS_MODERATE) return "EQUIPO CALIENTE: LIMITA A " + hz + " HZ";
        if (real > mia + 3) return "ANDROID LIMITA ESTE JUEGO A " + hz + " HZ: REINICIA EL EQUIPO";
        if (XIAOMI) return "EL SISTEMA DE XIAOMI DEJA ESTE JUEGO EN " + hz + " HZ";
        return "EL EQUIPO LIMITA A " + hz + " HZ: REVISA AJUSTES > PANTALLA";
    }
    private static final int[] LADOS = {0, 1440, 1080, 720};
    private int[] pantalla() { Point t = new Point(); getWindowManager().getDefaultDisplay().getRealSize(t); return new int[]{t.x, t.y}; }
    private int lado() { int l = datos.getInt("lado", 0), m = Math.min(pantalla()[0], pantalla()[1]); return l < m ? l : 0; }
    @Override public String textoResolucion() {
        int[] p = pantalla(); int l = lado(), m = Math.min(p[0], p[1]); float k = l == 0 ? 1 : (float) l / m;
        return (l == 0 ? "MÁXIMA " : "") + Math.round(p[0] * k) + "×" + Math.round(p[1] * k);
    }
    @Override public void cambiaResolucion() {
        int m = Math.min(pantalla()[0], pantalla()[1]), l = lado(), i = 0; while (LADOS[i] != l) i++;
        do { i = (i + 1) % LADOS.length; } while (LADOS[i] >= m); final int n = LADOS[i]; datos.edit().putInt("lado", n).apply(); runOnUiThread(() -> vista.resolucion(n));
    }
    @Override public String version() { return version; }
}
