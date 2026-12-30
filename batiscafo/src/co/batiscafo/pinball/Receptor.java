package co.batiscafo.pinball;

import android.content.*;

public final class Receptor extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { Actualizador a = Actualizador.vivo; if (a != null) a.resultado(i); }
}
