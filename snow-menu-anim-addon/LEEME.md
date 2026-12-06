# Snow Menu Animations 2.0 — Fabric 1.21.1 (solo cliente)

Mod visual que anima los menus de Minecraft **sin mixins** (solo Fabric API: `ScreenEvents`), asi que es muy poco propenso a romperse.

## Que hace
- **Menu principal**: los botones entran escalonados desde los lados con rebote suave; fundido de entrada desde negro; viñeta, resplandor ambiente que respira, linea luminosa pulsante bajo el logo, destellos que aparecen alrededor del logo y particulas que suben por los lados.
- **Todos los botones**: transicion suave al pasar el raton (brillo, barra lateral, linea inferior que crece desde el centro, barrido de luz) y oscurecido al mantener pulsado.
- **Resto de menus** (un jugador, multijugador, opciones, pausa...): fundido rapido y botones que suben con escalonado corto.
- No se anima el chat, el inventario ni los carteles.

## Compilar en Windows
1. Instala JDK 21 y Gradle 8.x.
2. Doble clic en `compilar.bat` (hace `gradle build` y copia el jar a `../assets/snowmenuanim/snow-menu-anim-1.21.1.jar`).
3. En Snow Client > Ajustes deja activado **Animaciones del menu del juego** y pulsa Jugar con Fabric 1.21.1.

Requiere Fabric API (el launcher la instala si falta).

## Novedades 2.0
- **Todos los menus**: zoom de entrada, botones que entran alternando lados con fundido, particulas ambientales, estela del cursor y anillo al hacer clic.
- **Botones/sliders**: halo pulsante, esquinas tipo mira, onda luminosa al pulsar, ademas del brillo y barrido anteriores.
- **Campos de texto** (buscar, IP del servidor...): subrayado animado al tener el foco.
- **Un jugador / Multijugador / Opciones (listas)**: entrada en cascada, resplandor que sigue al raton, lineas de luz en cabecera y pie, subrayado animado del titulo.
- **Menu principal**: estrellas fugaces, puntos que orbitan el logo y destello diagonal sobre el logo.

## Novedades 2.1 (marca Snow)
- **Todos los menus**: emblema de la S + "SNOW CLIENT" arriba a la izquierda (el texto se oculta en ventanas muy estrechas).
- **Listas (Un jugador / Multijugador / Opciones...)**: marca de agua del emblema que respira, escarcha en los bordes superior e inferior, rombos con alas sobre las lineas de cabecera y pie, y destellos de cuatro puntas a los lados del titulo.
- Nueva textura del mod: `src/main/resources/assets/snow_menu_anim/textures/gui/emblem.png` (la genera `tools/make-menupack.py`).
- Se queda **sin** particulas (`PARTICLES = false`), igual que antes.

## Novedades 2.2 (mas animaciones de marca, interruptor `FX`)
- **Menu principal**: halo del logo que respira y 7 destellos de cuatro puntas que titilan alrededor del logo.
- **Todos los menus**: halo del emblema que respira, brillo que cruza "SNOW CLIENT", y brillo ocioso que recorre el borde superior de cada boton (escalonado).
- **Listas**: la S de fondo se balancea lentamente, cometas con cabeza de destello recorren cabecera y pie, y destellos titilan en los margenes (ventanas anchas).
- Todo esto se apaga con `FX = false` en `SnowMenuAnim.java`. No hay particulas que caigan (`PARTICLES` sigue en false).

## Novedades 2.3 (sonidos)
- Tick de cristal al pasar el raton por un boton y campanilla de bienvenida (una vez) al abrir el menu principal. Se apagan con `SOUNDS = false`.
- Los sonidos de clic y de avisos (toasts) van en el resource pack (`assets/menupack/sounds`), asi que tambien suenan en versiones sin el mod. Se regeneran con `python tools/make-sounds.py` (numpy + ffmpeg).

## Novedades 2.4
- Aurora boreal animada sobre la cabecera de las pantallas con lista (Multijugador, Un jugador...), como la del menu principal.
