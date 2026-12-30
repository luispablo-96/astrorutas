package co.batiscafo.pinball;

/** Superficie de dibujo. En Android es un Canvas acelerado; en las pruebas, una imagen en memoria. */
public interface Pincel {
    int MESA = 0, PARCHES = 1, LUCES = 2, RIEL = 3, CARTEL = 4, AGUA = 5;
    String[] HOJAS = {"mesa", "parches", "luces", "riel", "cartel", "agua"};
    int ancho();
    int alto();
    /** Copia un recorte (en px del render) a la pantalla. suma: mezcla aditiva; tinte: 0xffffffff = sin tinte. */
    void imagen(int img, int sx, int sy, int sw, int sh, float x, float y, float w, float h, float alfa, boolean suma, int tinte);
    void rect(float x, float y, float w, float h, float radio, int color);
    /** Relleno vertical de arriba (c1) a abajo (c2). */
    void degradado(float x, float y, float w, float h, float radio, int c1, int c2);
    /** Imagen completa recortada para llenar el rectángulo, con esquinas redondas. */
    void cartel(int img, float x, float y, float w, float h, float radio);
    /** Mosaico sumado a lo que hay debajo; lado: tamaño de cada loseta; dx, dy: desplazamiento. */
    void repetir(int img, float x, float y, float w, float h, float lado, float dx, float dy, float alfa, int tinte);
    void marco(float x, float y, float w, float h, float radio, float grosor, int color);
    /** alinea: -1 izquierda, 0 centro, 1 derecha; y es la línea base. */
    void texto(String s, float x, float y, float tam, int color, int alinea, boolean titulo);
    float medir(String s, float tam, boolean titulo);
    /** Bola ya sombreada: n*n píxeles ARGB, pegada en píxeles enteros. */
    void bola(int cual, int[] px, int n, int x, int y);
}
