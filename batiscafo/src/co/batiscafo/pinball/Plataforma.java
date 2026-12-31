package co.batiscafo.pinball;

/** Lo que el juego necesita del teléfono. */
public interface Plataforma {
    void toca(String id, float volumen, float lado);          // lado: -1 izquierda, 1 derecha
    void musica(String nombre, boolean suena);
    void vibrar(int ms);
    int lee(String clave, int porDefecto);
    void guarda(String clave, int valor);
    String leeTexto(String clave);
    void guardaTexto(String clave, String valor);
    /** Texto del botón de actualizar: buscar, descargar o instalar, según el estado. */
    String textoActualizacion();
    void pulsaActualizar();
    String version();
    /** Resolución de dibujo elegida, y pasar a la siguiente (máxima del equipo o una menor). */
    String textoResolucion();
    void cambiaResolucion();
    /** FPS elegidos: el máximo del equipo o una de las otras frecuencias que ofrece su pantalla. */
    String textoFps();
    void cambiaFps();
    /** Frecuencia actual y máxima de la pantalla y tiempo de dibujo, para el contador. */
    String infoPantalla();
    /** Por qué la pantalla va a menos hercios de los que puede; null si va al máximo. */
    String motivoLimite();
}
