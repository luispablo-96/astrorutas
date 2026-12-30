package co.batiscafo.pinball;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.*;
import android.util.Log;
import java.io.IOException;
import java.util.*;

final class SonidoAndroid {
    private final SoundPool sp; private final Map<String, Integer> ids = new HashMap<>(); private final Set<Integer> listos = Collections.synchronizedSet(new HashSet<Integer>());
    private final Map<String, Long> ultimo = new HashMap<>(); private final Map<String, MediaPlayer> pistas = new HashMap<>();
    private String quiere; private boolean suena, visible;

    SonidoAndroid(Context c) throws IOException {
        AudioAttributes at = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        sp = new SoundPool.Builder().setMaxStreams(14).setAudioAttributes(at).build();
        sp.setOnLoadCompleteListener((p, id, est) -> { if (est == 0) listos.add(id); });
        for (String n : c.getAssets().list("son")) {
            String k = n.substring(0, n.lastIndexOf('.'));
            try (AssetFileDescriptor f = c.getAssets().openFd("son/" + n)) {
                if (k.equals("musica") || k.equals("tension")) {
                    MediaPlayer m = new MediaPlayer(); m.setAudioAttributes(at); m.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength()); m.setLooping(true); m.setVolume(.42f, .42f); m.prepare(); pistas.put(k, m);
                } else ids.put(k, sp.load(f, 1));
            }
        }
    }
    void toca(String id, float v, float lado) {
        Integer k = ids.get(id); if (k == null) { Log.e("Batiscafo", "sonido desconocido: " + id); return; }
        long n = System.nanoTime(); Long u = ultimo.get(id); if (u != null && n - u < 28000000L) return;      // evita ráfagas iguales
        ultimo.put(id, n); if (!listos.contains(k)) return;
        float i = v * (lado > 0 ? 1 - lado * .55f : 1), d = v * (lado < 0 ? 1 + lado * .55f : 1), tono = id.equals("goma") || id.equals("pared") || id.equals("toque") ? .92f + (float) Math.random() * .16f : 1;
        sp.play(k, i, d, 1, 0, tono);
    }
    void musica(String n, boolean s) { quiere = n; suena = s; aplica(); }
    void visible(boolean v) { visible = v; aplica(); if (v) sp.autoResume(); else sp.autoPause(); }
    private void aplica() {
        for (Map.Entry<String, MediaPlayer> e : pistas.entrySet()) {
            boolean debe = visible && suena && e.getKey().equals(quiere); MediaPlayer m = e.getValue();
            if (debe && !m.isPlaying()) { if (e.getKey().equals("tension")) m.seekTo(0); m.start(); } else if (!debe && m.isPlaying()) m.pause();
        }
    }
    void cerrar() { sp.release(); for (MediaPlayer m : pistas.values()) m.release(); pistas.clear(); }
}
