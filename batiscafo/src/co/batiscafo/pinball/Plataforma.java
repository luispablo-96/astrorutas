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
    /** null si no hay nada que mostrar. */
    String textoActualizacion();
    void pulsaActualizar();
    String version();
}
