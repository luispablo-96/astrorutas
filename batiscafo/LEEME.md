# Pinball de las profundidades

La carpeta, el paquete (`co.batiscafo.pinball`) y la dirección de `publicado/` conservan el nombre inicial, Batiscafo: si cambian, los juegos instalados dejan de recibir actualizaciones.

Pinball original de exploración abisal para Android 7.0 o superior. Mesa, gráficos, inmersiones, sonidos y música propios.

## Cómo está hecho

| Carpeta | Contenido |
|---|---|
| `src/` | Código Java, sin librerías externas. `Mesa`, `Fisica`, `Reglas` y `Juego` no dependen de Android, así se prueban en un PC. |
| `assets/` | Recursos que van en el APK. Los genera `arte/`, salvo las letras y las licencias. |
| `arte/` | `mesa.py` es la geometría única que usan la física y el render. `todo.sh` renderiza todo en 3D (Blender como módulo `bpy`): `lamina.py` hace el arte impreso, `tablero.py` le suma luces y rótulos, `render.py` la mesa y `cartel.py` la ilustración del marcador; `taller.py` tiene las piezas comunes, `empacar.py` arma las hojas de imágenes, `sonidos.py` sintetiza el audio. |
| `pruebas/` | Partidas automáticas, abanico de tiros y capturas de pantalla sin teléfono. |
| `publicado/` | APK y `version.json` que lee el actualizador. |

- **Física:** paso fijo de 1/1000 s, separada del dibujo. La bola se comporta igual a 60 o a 144 cuadros por segundo.
- **Pantalla:** resolución nativa o una menor (Ajustes), en vertical u horizontal. `Vista` dibuja en su propio hilo y pide la frecuencia más alta con `Surface.setFrameRate`. No declarar `appCategory="game"`: desde Android 15 limita la app a 60 Hz. La mesa está renderizada a 1728×2664.

## Publicar una versión

1. Subir el código y el nombre de versión:

```bash
ANDROID_SDK=/ruta/sdk FIRMA=/ruta/batiscafo.p12 FIRMA_CLAVE=/ruta/clave.txt ./construir.sh 4 1.3 "Qué cambió"
```

2. Llevar `publicado/` a la rama `main`. Los juegos instalados la encuentran al abrirse.

La firma **no está en el repositorio**. Hay que usar siempre la misma: con otra, Android rechaza la actualización.
El repositorio (o al menos el lugar donde está `publicado/`) debe ser público para que los teléfonos puedan leerlo.
