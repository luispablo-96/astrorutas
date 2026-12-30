package co.batiscafo.pinball;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;

/** Dibuja al ritmo de la pantalla (60, 90, 120, 144 Hz...): pide un cuadro nuevo en cada refresco. */
final class Vista extends View {
    Juego juego; PincelAndroid pincel; boolean activa; private long antes;
    Vista(Context c) { super(c); setFocusable(true); setKeepScreenOn(true); }
    @Override protected void onDraw(Canvas c) {
        if (juego == null) { c.drawColor(0xff020c14); return; }
        long n = System.nanoTime();
        double dt = antes == 0 ? 0 : (n - antes) / 1e9; antes = n;
        pincel.c = c; pincel.w = getWidth(); pincel.h = getHeight();
        juego.avanzar(dt); juego.dibujar(pincel);
        if (activa) postInvalidateOnAnimation(); else antes = 0;
    }
    void activar(boolean si) { activa = si; antes = 0; if (si) postInvalidateOnAnimation(); }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (juego == null) return true;
        int i = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: case MotionEvent.ACTION_POINTER_DOWN: juego.abajo(e.getPointerId(i), e.getX(i), e.getY(i)); break;
            case MotionEvent.ACTION_UP: performClick(); juego.arriba(e.getPointerId(i), e.getX(i), e.getY(i)); break;
            case MotionEvent.ACTION_POINTER_UP: juego.arriba(e.getPointerId(i), e.getX(i), e.getY(i)); break;
            case MotionEvent.ACTION_CANCEL: juego.soltarTodo(); break;
            default: break;
        }
        return true;
    }
    @Override public boolean performClick() { return super.performClick(); }
}
