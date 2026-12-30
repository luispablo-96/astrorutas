package co.batiscafo.pinball;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import org.json.JSONObject;

/**
 * Busca versiones nuevas al abrir el juego, las baja (sola, si no hay datos medidos), comprueba tamaño y SHA-256,
 * y las instala desde el menú. Android además exige que la firma sea la misma.
 */
final class Actualizador {
    static final String BASE = "https://raw.githubusercontent.com/luispablo-96/astrorutas/main/batiscafo/publicado/";
    private static final long MAXIMO = 80L << 20;
    private enum E { NADA, BUSCANDO, AL_DIA, SIN_RED, HAY, BAJANDO, LISTA, INSTALANDO, ERROR }
    private final Activity a; private volatile E estado = E.NADA; private volatile String detalle = ""; private volatile int avance;
    private volatile boolean ocupado; private boolean instalarAlBajar; private JSONObject v; private File apk; private long ultima;
    static volatile Actualizador vivo;

    Actualizador(Activity a) { this.a = a; vivo = this; }

    String texto() {
        switch (estado) {
            case HAY: return "ACTUALIZAR A " + detalle;
            case BAJANDO: return "DESCARGANDO " + avance + " %";
            case LISTA: return permiso() ? "INSTALAR " + detalle : "DAR PERMISO PARA ACTUALIZAR";
            case INSTALANDO: return "INSTALANDO…";
            case ERROR: return "REINTENTAR ACTUALIZACIÓN";
            case BUSCANDO: return "BUSCANDO…";
            case AL_DIA: return "YA TIENES LA ÚLTIMA VERSIÓN";
            case SIN_RED: return "SIN CONEXIÓN. REINTENTAR";
            default: return "BUSCAR ACTUALIZACIÓN";
        }
    }

    private boolean permiso() { return Build.VERSION.SDK_INT < 26 || a.getPackageManager().canRequestPackageInstalls(); }
    private static int version(Activity a) throws Exception { return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode; }

    /** Al abrir o volver al juego, como mucho cada 10 minutos; o cuando se toca el botón (aMano). */
    synchronized void buscar(boolean aMano) {
        long t = android.os.SystemClock.elapsedRealtime();
        if (ocupado || estado == E.BAJANDO || estado == E.LISTA || estado == E.INSTALANDO || !aMano && ultima != 0 && t - ultima < 600000) return;
        ultima = t; ocupado = true; if (aMano) estado = E.BUSCANDO;
        new Thread(() -> {
            try {
                JSONObject j = new JSONObject(new String(bajar(BASE + "version.json", 65536, null), "UTF-8"));
                int cod = j.getInt("codigo"); long n = j.getLong("bytes"); String h = j.getString("sha256"), f = j.getString("apk");
                if (cod <= 0 || n <= 0 || n > MAXIMO || !h.matches("[0-9a-f]{64}") || !f.matches("[A-Za-z0-9._-]+\\.apk")) throw new IOException("version.json inválido");
                if (cod > version(a)) { v = j; detalle = j.getString("nombre"); estado = E.HAY; ocupado = false; if (!medida()) descargar(); }
                else { estado = aMano ? E.AL_DIA : E.NADA; File[] viejos = a.getCacheDir().listFiles((d, q) -> q.endsWith(".apk")); if (viejos != null) for (File q : viejos) q.delete(); }
            } catch (Exception e) { Log.w("Batiscafo", "sin actualización: " + e); if (estado != E.HAY && estado != E.LISTA) estado = aMano ? E.SIN_RED : E.NADA; }      // sin red o sin publicar: el juego sigue igual
            finally { ocupado = false; }
        }, "busca").start();
    }
    private boolean medida() { ConnectivityManager c = (ConnectivityManager) a.getSystemService(Activity.CONNECTIVITY_SERVICE); return c == null || c.isActiveNetworkMetered(); }

    void pulsar() {
        switch (estado) {
            case NADA: case AL_DIA: case SIN_RED: buscar(true); break;
            case HAY: case ERROR: instalarAlBajar = true; new Thread(this::descargar, "descarga").start(); break;
            case LISTA:
                if (permiso()) new Thread(this::instalar, "instala").start();
                else a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
                break;
            default: break;
        }
    }
    private synchronized void descargar() {
        if (v == null || estado == E.LISTA) return;
        estado = E.BAJANDO; avance = 0;
        try {
            long n = v.getLong("bytes"); File f = new File(a.getCacheDir(), "nueva.apk"); MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (OutputStream o = new FileOutputStream(f)) { bajar(BASE + v.getString("apk"), n, new Salida(o, md, n)); }
            StringBuilder h = new StringBuilder(); for (byte b : md.digest()) h.append(String.format("%02x", b));
            if (f.length() != n || !h.toString().equals(v.getString("sha256"))) { f.delete(); throw new IOException("la descarga no coincide con la huella publicada"); }
            apk = f; estado = E.LISTA; if (instalarAlBajar && permiso()) instalar();
        } catch (Exception e) { Log.w("Batiscafo", "descarga: " + e); estado = E.ERROR; }
    }
    private final class Salida { final OutputStream o; final MessageDigest m; final long n; long van; Salida(OutputStream o, MessageDigest m, long n) { this.o = o; this.m = m; this.n = n; }
        void pon(byte[] b, int k) throws IOException { o.write(b, 0, k); m.update(b, 0, k); van += k; avance = (int) (van * 100 / n); } }
    private static byte[] bajar(String u, long tope, Salida s) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection(); c.setConnectTimeout(12000); c.setReadTimeout(20000); c.setUseCaches(false);
        try (InputStream i = c.getInputStream()) {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            ByteArrayOutputStream m = new ByteArrayOutputStream(); byte[] b = new byte[65536]; long t = 0;
            for (int k; (k = i.read(b)) > 0; ) { t += k; if (t > tope) throw new IOException("archivo más grande de lo anunciado"); if (s != null) s.pon(b, k); else m.write(b, 0, k); }
            return m.toByteArray();
        } finally { c.disconnect(); }
    }
    private void instalar() {
        estado = E.INSTALANDO; PackageInstaller pi = a.getPackageManager().getPackageInstaller(); int id = -1;
        try {
            PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL); p.setAppPackageName(a.getPackageName()); p.setSize(apk.length());
            if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            id = pi.createSession(p);
            try (PackageInstaller.Session s = pi.openSession(id)) {
                try (InputStream i = new FileInputStream(apk); OutputStream o = s.openWrite("batiscafo", 0, apk.length())) { byte[] b = new byte[65536]; for (int k; (k = i.read(b)) > 0; ) o.write(b, 0, k); s.fsync(o); }
                PendingIntent r = PendingIntent.getBroadcast(a, id, new Intent(a, Receptor.class), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)); s.commit(r.getIntentSender());
            }
        } catch (Exception e) { Log.w("Batiscafo", "instalación: " + e); if (id >= 0) try { pi.abandonSession(id); } catch (RuntimeException x) { Log.w("Batiscafo", x.toString()); } estado = E.ERROR; }
    }
    /** Resultado que informa Android. */
    void resultado(Intent i) {
        int e = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (e == PackageInstaller.STATUS_PENDING_USER_ACTION) { Intent c = i.getParcelableExtra(Intent.EXTRA_INTENT); if (c != null) { estado = E.LISTA; a.startActivity(c); } }
        else if (e == PackageInstaller.STATUS_FAILURE_ABORTED) estado = E.LISTA;
        else if (e != PackageInstaller.STATUS_SUCCESS) { Log.w("Batiscafo", "instalador: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)); estado = E.ERROR; }
    }
}
