package co.batiscafo.pinball;

/** Superficie de dibujo. En Android es un Canvas acelerado; en las pruebas, una imagen en memoria. */
public interface Pincel {
    int MESA = 0, PARCHES = 1, LUCES = 2, RIEL = 3;
    int ancho();
    int alto();
    /** Copia un recorte (en px del render) a la pantalla. suma: mezcla aditiva; tinte: 0xffffffff = sin tinte. */
    void imagen(int img, int sx, int sy, int sw, int sh, float x, float y, float w, float h, float alfa, boolean suma, int tinte);
    void rect(float x, float y, float w, float h, float radio, int color);
    void marco(float x, float y, float w, float h, float radio, float grosor, int color);
    /** alinea: -1 izquierda, 0 centro, 1 derecha; y es la línea base. */
    void texto(String s, float x, float y, float tam, int color, int alinea, boolean titulo);
    float medir(String s, float tam, boolean titulo);
    /** Bola ya sombreada: n*n píxeles ARGB, pegada en píxeles enteros. */
    void bola(int cual, int[] px, int n, int x, int y);
}
