# Snow Cosmetics 1.0 — Fabric 1.21.1 (solo cliente)

Dibuja **dentro de Minecraft** lo que equipas en la pestaña Cosméticos de Snow Client.

| Cosmético | Dentro del juego |
|---|---|
| Capa **Snow Client** (S de hielo) | **Animada** (48 fotogramas, 8 por segundo). La dibuja Minecraft con su física y el elytra; el mod solo cambia la textura. |
| **Capas propias** (PNG que subes) | Se usan tal cual (si miden 22x17 se pasan solas al formato 64x32). |
| **Alas Negras, de Dragón y de Ángel** | 3D de verdad, pegadas al torso (siguen agacharse, nadar...) y aletean. No se dibujan con elytra puesto. |
| **Dragón Azul** (mascota) | 3D, a tu lado, con las 6 poses: Volando, De pie, Sentado, Dormido (con Zzz), Lanzando fuego y Jugando. |

**Menú dentro del juego: tecla `K`.** Eliges capa, alas, mascota y su pose, y se guarda al instante.
Lo que equipas en el launcher con el juego abierto también se actualiza solo (se revisa cada segundo).

## Cómo funciona (el "sistema")
1. El launcher ya escribe `config/snow-cosmetics.json` de la instancia al pulsar Jugar (y al equipar algo).
2. El mod lo lee y dibuja. Si cambias algo con la tecla `K`, lo guarda en ese mismo archivo y el launcher lo recoge al cerrar el juego.
3. Los modelos NO están reescritos a mano en Java: `tools/bake-cosmetics.js` lee los mismos `src/wings3d.js`, `src/dragon3d.js` y `src/cape-s-anim.js` del launcher y los guarda ya animados en `src/main/resources/assets/snow_cosmetics/`. Lo que ves en el launcher es lo que sale en el juego.

## Compilar en Windows
1. JDK 21 y Gradle 8.x instalados.
2. Doble clic en `compilar.bat` (hace `gradle build` y copia el jar a `../assets/snowcosmetics/snow-cosmetics-1.21.1.jar`).
3. Pulsa Jugar con **Fabric 1.21.1**: el launcher instala el mod (y Fabric API si falta).

Si Gradle da errores, pega el log completo para corregirlos (esta versión se escribió sin poder compilar contra Minecraft).

## Si cambias un modelo
Edita `src/wings3d.js` / `src/dragon3d.js` / `src/cape-s-anim.js` y ejecuta en la carpeta del launcher:
`npm i canvas` (una vez) y `node tools/bake-cosmetics.js`. Luego vuelve a compilar el mod.

## Añadir un cosmético nuevo
Ponlo en el catálogo del launcher (`src/cosmetics.js`) y en `Catalog.java`. Capa: su textura en `CapeManager`. Alas/mascota/sombrero/aura: dibújalo en `CosmeticsFeature`.

## Límites (a propósito, para que no se rompa)
- Solo **Fabric 1.21.1** (igual que los otros addons de Snow). Otras versiones necesitan su propia compilación: el render de Minecraft cambió mucho entre versiones.
- Solo **tú** ves tus cosméticos. Que otros jugadores los vean necesita un servidor que los sincronice.
- La mascota y las alas son parte de tu modelo: en primera persona no se ven (F5 para verlas); el menú `K` te muestra al jugador con la mascota al lado.
- Sombreros y auras: el launcher aún no tiene ninguno, así que no hay nada que dibujar todavía.

## Menú de cosméticos en los menús (v1.1)
- Botón **«Cosméticos»** arriba a la izquierda en: menú principal, Un jugador, Multijugador y menú de pausa (además de la tecla K).
- Solo muestra los cosméticos **comprados** en la Tienda de Snow Client (el launcher escribe la lista `owned` en config/snow-cosmetics.json al comprar y al pulsar Jugar). Si el archivo no trae `owned`, se muestran todos.
- Al cerrar el menú se vuelve a la pantalla de donde venías.
- IMPORTANTE: hay que recompilar el mod (compilar.bat) para que estos cambios entren en el juego.

## Cosméticos visibles para otros jugadores (v1.2)
- Necesita el servidor `snow-cosmetics-server/` (ver su LEEME.md) y `"cosmeticsApi"` en app-config.json.
- El mod dibuja la capa, las alas y la mascota de los demás jugadores con Snow Client (los consulta cada ~30 s). Lo que tú equipas se sube al servidor desde el launcher o desde el menú del juego.
- Sin `cosmeticsApi` todo sigue como antes (solo ves los tuyos).
- Código nuevo: `Remote.java`; cambios en `CosmeticsFeature.java`, `CapeManager.java`, `Config.java`. Sin compilar: pega el log si Gradle da errores.

## Versiones (v1.3)
- El mismo jar sirve para **Fabric 1.21 y 1.21.1** (la API de dibujo es idéntica).
- 1.20.5/1.20.6: NO sirve (el dibujo de vértices usa otra forma antes de 1.21).
- 1.21.2 en adelante: Minecraft cambió el sistema de render de jugadores (estados de render), hay que reescribir `CosmeticsFeature` y el mixin de la capa por grupo de versiones (1.21.2-1.21.4, 1.21.5-1.21.8, 1.21.9+...). Pendiente.

## Grupos de versiones (v1.5) — compilar con `compilar-cosmeticos.bat` (en la carpeta del launcher)
| Grupo | Minecraft | Estado |
|---|---|---|
| 1.19 | 1.19, 1.19.1, 1.19.2 | **Nuevo.** Java 17. Variantes `old-cape` (capa por `getCapeTexture`), `1.19.3` (pantalla con MatrixStack) y `1.19` (botones con constructor) + parches (`Identifier`, normales con `.next()`, `Matrix4f`/`Vec3f` de Minecraft). Sin vista previa del jugador en el menú K. Sin compilar |
| 1.19.3 | 1.19.3, 1.19.4 | **Nuevo.** Igual que 1.19 pero con JOML y `RotationAxis`. Sin compilar |
| 1.20 | 1.20, 1.20.1 | **Nuevo.** Java 17. Pantalla con `DrawContext` y fondo a mano (`variants/1.20`), capa por `getCapeTexture`. Sin compilar |
| 1.20.2 | 1.20.2 – 1.20.4 | **Nuevo.** Java 17. Misma fuente principal (ya existe `SkinTextures`) + parches de vértices y `drawEntity` clásico. Sin compilar |
| 1.20.5 | 1.20.5, 1.20.6 | Misma fuente con 2 arreglos automáticos (`Identifier`, `.next()` de vértices). Sin probar |
| 1.21 | 1.21, 1.21.1 | Fuente principal. Sin probar |
| 1.21.2 | 1.21.2 – 1.21.4 | Variante en `variants/1.21.2/` (render por "estado" + 2 mixins). Sin probar |
| 1.21.5 | 1.21.5 – 1.21.8 | **Nuevo.** Variante `variants/1.21.5/` (busca al jugador por `state.id`, sin mixins extra) + parches automáticos (textura con nombre, colores con alfa). Sin compilar |
| 1.21.9 | 1.21.9, 1.21.10 | **Nuevo.** Variante `variants/1.21.9/`: los "feature renderers" ya no escriben vértices, sino en una cola (`queue.submitCustom`); `SkinTextures` nuevo (`getSkin`); `KeyBinding.Category`. Sin compilar |
| 1.21.11 | 1.21.11 | **Nuevo.** La misma fuente de 1.21.9 + parche `RenderLayers.entityCutoutNoCull`. Sin compilar |
| 26.1 y siguientes | 26.x | Pendiente: Minecraft 26.1 no está ofuscado, no hay Yarn (hay que reescribir todo con los nombres de Mojang), Java 25, Gradle 9.4 y Loom 1.15 |

`node tools/build-cosmetics.js all` (o un grupo: `... 1.21.11`) busca solo las versiones de Yarn / Loader / Fabric API, compila cada grupo en `snow-cosmetics-addon/build-variants/<grupo>/` y copia los jar a `assets/snowcosmetics/`. Necesita Node 18+, JDK 21, **Gradle 9.2+** (los grupos 1.21.11 lo exigen; los demás aceptan 8.10+) e internet. Si un grupo falla, los demás se siguen compilando; pega el log del que falle.
`SNOW_PREPARE_ONLY=1 node tools/build-cosmetics.js 1.21.11` solo prepara la fuente (sin internet ni Gradle) para revisar los parches.
El launcher elige solo el jar de la versión de Minecraft que se juega.

## Logo de Snow Client junto al nombre (v1.6)
- Quien usa Snow Client lleva el logo pequeño delante del nombre en el **nametag** y en la **lista de jugadores (tab)**. El logo es un carácter de una fuente propia (`assets/snow_cosmetics/font/logo.json` + `textures/font/snow_logo.png`); `Badge.java` lo antepone y dos mixins (`PlayerNameBadgeMixin`, `PlayerListBadgeMixin`) lo aplican.
- Tú siempre lo llevas. Los demás jugadores solo lo muestran si el servidor de cosméticos (`cosmeticsApi` en app-config.json) los conoce: el mod pregunta cada ~30 s por todos los de la lista de jugadores. Sin `cosmeticsApi` solo lo ves tú.
- Para cambiar el logo reemplaza `snow_logo.png` (PNG con fondo transparente) y recompila.
- Sin compilar. En 1.21.9+ se usa `StyleSpriteSource.Font` y `GameProfile.name()` (parche `badge-new`); es lo más probable que falle al compilar.

## Mods del menú que ahora funcionan de verdad (solo Fabric 1.21/1.21.1, sin compilar)
- **Item Physics** (ItemEntityRendererMixin): ítems tumbados en el suelo, giran en el aire, flotan en el agua.
- **3D Skins** (Skins3D, Skins3DFeature, PlayerEntityRendererMixin): la 2ª capa es de cubitos con volumen; con armadura puesta se deja la capa plana.
- **Rescale** (Visuals, FramebufferMixin): resolución interna 50-100 %; con un menú abierto vuelve al 100 %.
- **Hit Color** (Visuals + OverlayTextureAccessor): color y opacidad del destello al golpear.
- **Motion Blur** (Visuals + shaders/post/snow_blur_1..10.json): mezcla cada fotograma con el anterior.
- **Mouse Tweaks** (MouseTweaks): rueda mueve 1 ítem (Shift = pila entera), Shift + clic arrastrando mueve slots.
- **Optical Aim** (OpticalAim): punto más cercano de la hitbox del rival más cercano a la mira.
- **Totem**: tamaño de la animación del tótem.
- **Viewmodel zurdo**, **Animations** (estilo 1.7/1.8/moderno, comer, capa quieta), **Saturation** en corazones, **Block Outline** (grosor y relleno), **Shulker Viewer** (rejilla), **Potion Effects** (ícono, color, ocultar en inventario), **No Shading** en la mano.

## Menú de Snow rediseñado (v2)
- Nuevo aspecto copiado del `snow-client-menu.html`: cristal oscuro con esquinas redondeadas, degradados, brillos del color de acento, nieve con destellos, iconos pixel-art por mod/emote/categoría, mosaicos con descripción, interruptores tipo píldora, barras de valor con perilla y cajón de opciones que se desliza.
- Archivos nuevos: `ui/Fx.java` (esquinas, degradados, brillos, texto espaciado) e `ui/Icons.java` (iconos 9x9). `ui/SnowMenu.java` está reescrito. Siguen sin usar ninguna clase de Minecraft (solo `Gfx.fill/text/width/preview`), así que valen para todos los grupos de versiones sin tocar nada más.
- Para recompilar: `compilar-cosmeticos.bat` como siempre.
- Añadir un icono: una entrada `def("nombre", 9 filas de 9 caracteres)` en `Icons.java` y, si es de un mod, su id en `Icons.forMod`.

## Optimización FPS (experimental)
- `Perf.tick` ahora refresca opciones respaldadas por configuración cada 100 ms, en vez de consultarlas en cada tick.
- La búsqueda de jugadores por nombre reutiliza un mapa y lo reconstruye al cambiar mundo/cantidad de jugadores o cada 250 ms, reduciendo asignaciones por tick.
- El render de cosméticos evita cálculos de distancia y preparación de modelos cuando no hay alas, sombrero o mascota equipados (la capa conserva su ruta de render independiente).
- `FPS-EXTREME-PRESET.json` es un perfil agresivo de distancias para `snow-perf.json`; úsalo como base y ajusta si los efectos/cosméticos quedan demasiado limitados.
- **No se garantiza 600 FPS.** Esta edición aún requiere compilación y benchmark en hardware real; no se pudo compilar aquí porque Gradle no está disponible en este entorno.
